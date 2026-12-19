package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.creative.auth.AuthService;
import io.mikaple.crythst.creative.core.message.Messages;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.JukeboxSongs;
import net.minecraft.world.level.block.Blocks;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Player-facing plot flags: enter/leave notices, greeting/farewell, titles,
 * music, feed/heal intervals, plot chat, exit denial and untrusted visits.
 *
 * <p>Movement checks run every tick so a denied exit is corrected before the
 * player can leave the plot. Notifications only run when the containing plot
 * actually changes.</p>
 */
public final class PlotPlayerRuntime {
    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Players who explicitly turned the default gamemode bypass off. */
    private static final Set<UUID> GAMEMODE_FORCE = new HashSet<>();

    private PlotPlayerRuntime() {
    }

    public static void tick(MinecraftServer server, Iterable<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            try {
                tick(server, player);
            } catch (RuntimeException ignored) {
                // A broken flag value must never stop the player tick.
            }
        }
    }

    private static void tick(MinecraftServer server, ServerPlayer player) {
        final State state = STATES.computeIfAbsent(player.getUUID(), ignored -> new State());
        final double previousX = player.getX();
        final double previousY = player.getY();
        final double previousZ = player.getZ();
        final ServerLevel level = player.level();
        final Plot plot = PlotManager.get(level).at(player.blockPosition()).orElse(null);
        final long currentId = plot == null ? -1 : plot.id();
        final Plot previous = state.plotId < 0 ? null
                : PlotManager.get(level).store().byId(state.plotId).orElse(null);
        final boolean changed = state.plotId != currentId;

        // A denied exit must be corrected before anything else happens.
        if (changed && previous != null && state.hadPosition
                && !PlotFlagRules.member(previous, player)
                && previous.booleanFlag("movement.plot.exit.deny")) {
            player.teleportTo(state.lastX, state.lastY, state.lastZ);
            return;
        }

        // access.plot.untrusted-visit.allow = false keeps non-members out.
        if (changed && plot != null && PlotFlagRules.visitDenied(plot, player)) {
            player.teleportTo(previousX, previousY, previousZ);
            return;
        }

        if (changed) {
            if (previous != null) {
                leave(server, player, previous);
            }
            if (plot != null) {
                enter(server, player, plot);
            }
            state.plotId = currentId;
            state.feedTicks = 0;
            state.healTicks = 0;
        }

        if (plot != null) {
            applyForcefield(player, plot);
            applyIntervals(player, plot, state);
            state.lastX = player.getX();
            state.lastY = player.getY();
            state.lastZ = player.getZ();
            state.hadPosition = true;
            if (!PlotFlagRules.member(plot, player)) {
                state.chat = false;
            }
        }
    }

    public static void clear(UUID uuid) {
        STATES.remove(uuid);
        GAMEMODE_FORCE.remove(uuid);
    }

    public static void clearAll() {
        STATES.clear();
        GAMEMODE_FORCE.clear();
    }

    /**
     * Toggles the player's opt-out from plot gamemode flags. Bypass is on by
     * default; turning it off makes later flag changes re-apply the gamemode.
     */
    public static boolean toggleGamemodeBypass(ServerPlayer player) {
        final UUID uuid = player.getUUID();
        if (GAMEMODE_FORCE.remove(uuid)) {
            return true;
        }
        GAMEMODE_FORCE.add(uuid);
        return false;
    }

    /** Whether plot gamemode flags may only apply on plot entry. */
    public static boolean gamemodeBypass(ServerPlayer player) {
        return !GAMEMODE_FORCE.contains(player.getUUID());
    }

    /** Toggles plot chat for the player, returning {@code true} when enabled. */
    public static boolean toggleChat(ServerPlayer player) {
        final State state = STATES.computeIfAbsent(player.getUUID(), ignored -> new State());
        final Plot plot = PlotManager.get(player.level()).at(player.blockPosition()).orElse(null);
        if (plot == null || !PlotFlagRules.member(plot, player)) {
            state.chat = false;
            return false;
        }
        state.chat = !state.chat;
        return state.chat;
    }

    public static boolean chatEnabled(ServerPlayer player) {
        final State state = STATES.get(player.getUUID());
        return state != null && state.chat;
    }

    /**
     * Routes a chat message to the sender's plot when plot chat is active.
     *
     * @return {@code false} to cancel the normal server broadcast
     */
    public static boolean allowChat(ServerPlayer sender, String message) {
        if (!chatEnabled(sender)) {
            return true;
        }
        final Plot plot = PlotManager.get(sender.level()).at(sender.blockPosition()).orElse(null);
        if (plot == null || !plot.booleanFlag("notify.plot.chat.allow")) {
            return true;
        }
        final Component formatted = io.mikaple.crythst.creative.core.chat.ChatFormat.formatComponent(
                sender.getScoreboardName(), message, AuthService.hoverLines(sender));
        for (ServerPlayer recipient : sender.level().getServer().getPlayerList().getPlayers()) {
            if (recipient.level() != sender.level()) {
                continue;
            }
            if (PlotFlagRules.member(plot, recipient)
                    && plot.contains(recipient.blockPosition())) {
                recipient.sendSystemMessage(formatted);
            }
        }
        return false;
    }

    private static void enter(MinecraftServer server, ServerPlayer player, Plot plot) {
        final String greeting = plot.flagValue("notify.plot.greeting");
        if (greeting != null && !greeting.isBlank()) {
            player.sendSystemMessage(Component.literal(expand(greeting, player, plot)));
        }
        if (!PlotFlagRules.member(plot, player)
                && plot.booleanFlag("notify.plot.enter")) {
            notifyOwner(server, plot, Messages.info(
                    player.getScoreboardName() + " entered plot #" + plot.id()));
        }
        if ("true".equals(plot.flagValue("notify.plot.titles.mode"))) {
            sendTitle(player, plot);
        }
        playMusic(player, plot);
    }

    private static void leave(MinecraftServer server, ServerPlayer player, Plot plot) {
        final String farewell = plot.flagValue("notify.plot.farewell");
        if (farewell != null && !farewell.isBlank()) {
            player.sendSystemMessage(Component.literal(expand(farewell, player, plot)));
        }
        if (!PlotFlagRules.member(plot, player)
                && plot.booleanFlag("notify.plot.leave")) {
            notifyOwner(server, plot, Messages.info(
                    player.getScoreboardName() + " left plot #" + plot.id()));
        }
    }

    private static void notifyOwner(MinecraftServer server, Plot plot, Component message) {
        if (plot.owner() == null) {
            return;
        }
        final ServerPlayer owner = server.getPlayerList().getPlayer(plot.owner());
        if (owner != null) {
            owner.sendSystemMessage(message);
        }
    }

    private static String expand(String text, ServerPlayer player, Plot plot) {
        return text.replace("%player%", player.getScoreboardName())
                .replace("%plot%", Long.toString(plot.id()));
    }

    private static void sendTitle(ServerPlayer player, Plot plot) {
        final String raw = plot.flagValue("notify.plot.title.text");
        if (raw == null || raw.isBlank()) {
            return;
        }
        final String[] parts = raw.split("[;|]", 2);
        if (!parts[0].isBlank()) {
            player.connection.send(new ClientboundSetTitleTextPacket(
                    Component.literal(parts[0].trim())));
        }
        if (parts.length > 1 && !parts[1].isBlank()) {
            player.connection.send(new ClientboundSetSubtitleTextPacket(
                    Component.literal(parts[1].trim())));
        }
    }

    private static void playMusic(ServerPlayer player, Plot plot) {
        final String track = plot.flagValue("notify.plot.music.track");
        if (track == null || track.isBlank() || track.equals("air") || track.equals("none")) {
            return;
        }
        final Identifier itemId = Identifier.tryParse(track);
        if (itemId == null) {
            return;
        }
        String path = itemId.getPath().toLowerCase(Locale.ROOT);
        if (path.startsWith("music_disc_")) {
            path = path.substring("music_disc_".length());
        }
        final ResourceKey<JukeboxSong> key = ResourceKey.create(Registries.JUKEBOX_SONG,
                Identifier.fromNamespaceAndPath(itemId.getNamespace(), path));
        player.level().registryAccess().lookupOrThrow(Registries.JUKEBOX_SONG).get(key)
                .ifPresent(song -> player.connection.send(new ClientboundSoundPacket(
                        song.value().soundEvent(), SoundSource.RECORDS,
                        player.getX(), player.getY(), player.getZ(), 1.0F, 1.0F,
                        player.getRandom().nextLong())));
    }

    private static void applyForcefield(ServerPlayer player, Plot plot) {
        if (PlotFlagRules.member(plot, player)
                || !plot.booleanFlag("movement.player.forcefield.allow")) {
            return;
        }
        final var bounds = plot.bounds();
        final double centerX = (bounds.west() + bounds.east()) / 2.0 + 0.5;
        final double centerZ = (bounds.north() + bounds.south()) / 2.0 + 0.5;
        final double dx = player.getX() - centerX;
        final double dz = player.getZ() - centerZ;
        final double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 0.001) {
            return;
        }
        player.push(dx / length * 0.35, 0.05, dz / length * 0.35);
        player.connection.send(
                new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
    }

    private static void applyIntervals(ServerPlayer player, Plot plot, State state) {
        final int[] feed = PlotFlagRules.parseTimed(plot.flagValue("player.feed.interval"));
        if (feed[0] > 0 && ++state.feedTicks >= feed[0] * 20) {
            state.feedTicks = 0;
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(10.0F);
        }
        final int[] heal = PlotFlagRules.parseTimed(plot.flagValue("player.heal.interval"));
        if (heal[0] > 0 && ++state.healTicks >= heal[0] * 20 && player.getHealth() < player.getMaxHealth()) {
            state.healTicks = 0;
            player.heal(Math.max(1.0F, heal[1]));
        }
    }

    private static final class State {
        private long plotId = -1L;
        private double lastX;
        private double lastY;
        private double lastZ;
        private boolean hadPosition;
        private int feedTicks;
        private int healTicks;
        private boolean chat;
    }
}

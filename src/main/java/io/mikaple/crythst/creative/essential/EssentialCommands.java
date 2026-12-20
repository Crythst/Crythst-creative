package io.mikaple.crythst.creative.essential;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.permission.NewPlayerCooldown;
import io.mikaple.crythst.creative.essential.EssentialStore.Home;
import io.mikaple.crythst.creative.essential.EssentialStore.StoredLocation;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelData;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Essential / EssentialsX-style player commands (no economy). */
public final class EssentialCommands {
    private static final int HOME_LIMIT = 10;
    private static final int TPA_TIMEOUT_SECONDS = 60;
    private static final SimpleCommandExceptionType NO_HOME =
            new SimpleCommandExceptionType(Component.literal("No such home"));
    private static final SimpleCommandExceptionType NO_WARP =
            new SimpleCommandExceptionType(Component.literal("No such warp"));
    private static final SimpleCommandExceptionType NO_REQUEST =
            new SimpleCommandExceptionType(Component.literal("No pending teleport request"));
    private static final SimpleCommandExceptionType NO_BACK =
            new SimpleCommandExceptionType(Component.literal("No previous location"));
    private static final SimpleCommandExceptionType NO_SPACE =
            new SimpleCommandExceptionType(Component.literal("Home limit reached"));
    private static final SimpleCommandExceptionType TELEPORT_FAILED =
            new SimpleCommandExceptionType(Component.literal("Could not teleport to that location"));
    private static final SimpleCommandExceptionType SET_SPAWN_FAILED =
            new SimpleCommandExceptionType(Component.literal("Could not set spawn"));

    private EssentialCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("spawn")
                .executes(EssentialCommands::spawn)
                .then(Commands.literal("set")
                        .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(
                                source, CreativePermissions.ESSENTIAL_ADMIN)))
                        .executes(EssentialCommands::setSpawn)));
        dispatcher.register(Commands.literal("setspawn")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(
                        source, CreativePermissions.ESSENTIAL_ADMIN)))
                .executes(EssentialCommands::setSpawn));
        dispatcher.register(Commands.literal("suicide").executes(EssentialCommands::suicide));
        dispatcher.register(Commands.literal("cooldown").executes(EssentialCommands::cooldown));

        dispatcher.register(Commands.literal("sethome")
                .executes(context -> setHome(context, "home"))
                .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                        .executes(context -> setHome(context,
                                net.minecraft.commands.arguments.StringArgument.getString(context, "name")))));
        dispatcher.register(Commands.literal("home")
                .executes(context -> home(context, "home"))
                .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                        .suggests(io.mikaple.crythst.creative.core.command.CommandSuggestions.serverOnly(EssentialCommands::suggestHomes))
                        .executes(context -> home(context,
                                net.minecraft.commands.arguments.StringArgument.getString(context, "name")))));
        dispatcher.register(Commands.literal("delhome")
                .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                        .suggests(io.mikaple.crythst.creative.core.command.CommandSuggestions.serverOnly(EssentialCommands::suggestHomes))
                        .executes(EssentialCommands::delHome)));
        dispatcher.register(Commands.literal("homes").executes(EssentialCommands::homes));

        dispatcher.register(Commands.literal("warp")
                .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                        .suggests(io.mikaple.crythst.creative.core.command.CommandSuggestions.serverOnly(EssentialCommands::suggestWarps))
                        .executes(EssentialCommands::warp)));
        dispatcher.register(Commands.literal("warps").executes(EssentialCommands::warps));
        dispatcher.register(Commands.literal("setwarp")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.ESSENTIAL_ADMIN)))
                .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                        .executes(EssentialCommands::setWarp)));
        dispatcher.register(Commands.literal("delwarp")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.ESSENTIAL_ADMIN)))
                .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                        .suggests(io.mikaple.crythst.creative.core.command.CommandSuggestions.serverOnly(EssentialCommands::suggestWarps))
                        .executes(EssentialCommands::delWarp)));

        dispatcher.register(Commands.literal("tpa")
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> requestTpa(context, false))));
        dispatcher.register(Commands.literal("tpahere")
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> requestTpa(context, true))));
        dispatcher.register(Commands.literal("tpaccept")
                .executes(context -> accept(context, null))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> accept(context,
                                EntityArgument.getPlayer(context, "player")))));
        dispatcher.register(Commands.literal("tpdeny").executes(EssentialCommands::deny));
        dispatcher.register(Commands.literal("back").executes(EssentialCommands::back));

        dispatcher.register(Commands.literal("heal")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.ESSENTIAL_ADMIN)))
                .executes(context -> heal(context, null))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> heal(context,
                                EntityArgument.getPlayer(context, "player")))));
        dispatcher.register(Commands.literal("feed")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.ESSENTIAL_ADMIN)))
                .executes(context -> feed(context, null))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> feed(context,
                                EntityArgument.getPlayer(context, "player")))));
        dispatcher.register(Commands.literal("speed")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.ESSENTIAL_ADMIN)))
                .then(Commands.literal("walk")
                        .then(Commands.argument("speed", net.minecraft.commands.arguments.IntegerArgument.integer(0, 10))
                                .executes(context -> speed(context, false))))
                .then(Commands.literal("fly")
                        .then(Commands.argument("speed", net.minecraft.commands.arguments.IntegerArgument.integer(0, 10))
                                .executes(context -> speed(context, true)))));
        dispatcher.register(Commands.literal("repair")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.ESSENTIAL_ADMIN)))
                .executes(EssentialCommands::repair));
        dispatcher.register(Commands.literal("hat").executes(EssentialCommands::hat));
        dispatcher.register(Commands.literal("afk")
                .executes(EssentialCommands::afk)
                .then(Commands.argument("reason", net.minecraft.commands.arguments.StringArgument.greedyString())
                        .executes(EssentialCommands::afk)));
        dispatcher.register(Commands.literal("near")
                .executes(context -> near(context, 100))
                .then(Commands.argument("radius", net.minecraft.commands.arguments.IntegerArgument.integer(1, 1000))
                        .executes(context -> near(context,
                                net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "radius")))));
    }

    private static int spawn(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final MinecraftServer server = player.level().getServer();
        if (server == null) {
            throw TELEPORT_FAILED.create();
        }
        final LevelData.RespawnData spawn = server.getRespawnData();
        final ServerLevel level = server.getLevel(spawn.dimension());
        if (level == null) {
            throw TELEPORT_FAILED.create();
        }
        EssentialRuntime.recordBack(player);
        player.teleportTo(level, spawn.pos().getX() + 0.5, spawn.pos().getY(),
                spawn.pos().getZ() + 0.5, java.util.Set.of(), spawn.yaw(), spawn.pitch(), false);
        Messages.send(player, Messages.success("Teleported to spawn"));
        return 1;
    }

    private static int setSpawn(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final MinecraftServer server = player.level().getServer();
        if (server == null) {
            throw SET_SPAWN_FAILED.create();
        }
        final ServerLevel level = player.level();
        final LevelData.RespawnData spawn = LevelData.RespawnData.of(
                level.dimension(), player.blockPosition(),
                player.getYRot(), player.getXRot());
        server.setRespawnData(spawn);
        Messages.send(player, Messages.success("Spawn set to "
                + spawn.pos().getX() + ", " + spawn.pos().getY() + ", " + spawn.pos().getZ()
                + " in " + spawn.dimension().identifier()));
        return 1;
    }

    private static int suicide(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        Messages.send(player, Messages.info("You killed yourself"));
        EssentialRuntime.suicide(player);
        return 1;
    }

    private static int cooldown(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final int hours = CreativeConfigs.get().newPlayerCooldownHours;
        final long playtime = NewPlayerCooldown.playtimeTicks(player);
        final long required = NewPlayerCooldown.requiredTicks(hours);
        final boolean bypass = NewPlayerCooldown.bypasses(player);
        final boolean restricted = NewPlayerCooldown.restricted(player);
        final StringBuilder text = new StringBuilder()
                .append("Overworld cooldown: ").append(restricted ? "ACTIVE" : "inactive")
                .append(" | dimension ").append(player.level().dimension().identifier())
                .append(" | playtime ").append(formatTicks(playtime))
                .append(" / ").append(hours).append("h")
                .append(" | operator bypass ").append(bypass ? "yes" : "no");
        if (restricted) {
            text.append(" | remaining ").append(formatTicks(Math.max(0L, required - playtime)));
        }
        Messages.send(player, Messages.info(text.toString()));
        return 1;
    }

    private static String formatTicks(long ticks) {
        final long totalSeconds = Math.max(0L, ticks) / 20L;
        final long h = totalSeconds / 3600L;
        final long m = (totalSeconds % 3600L) / 60L;
        final long s = totalSeconds % 60L;
        return h + "h" + m + "m" + s + "s";
    }

    private static int setHome(CommandContext<CommandSourceStack> context, String name)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        if (!EssentialStore.setHome(player.getUUID().toString(), name,
                StoredLocation.of(player), HOME_LIMIT)) {
            throw NO_SPACE.create();
        }
        Messages.send(player, Messages.success("Home '" + name.toLowerCase(Locale.ROOT)
                + "' set"));
        return 1;
    }

    private static int home(CommandContext<CommandSourceStack> context, String name)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final StoredLocation location = EssentialStore.home(player.getUUID().toString(), name)
                .orElseThrow(NO_HOME::create);
        if (!EssentialRuntime.teleport(player, location)) {
            throw TELEPORT_FAILED.create();
        }
        Messages.send(player, Messages.success("Welcome home"));
        return 1;
    }

    private static int delHome(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final String name = net.minecraft.commands.arguments.StringArgument.getString(context, "name");
        if (!EssentialStore.removeHome(player.getUUID().toString(), name)) {
            throw NO_HOME.create();
        }
        Messages.send(player, Messages.success("Home '" + name.toLowerCase(Locale.ROOT)
                + "' removed"));
        return 1;
    }

    private static int homes(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final List<Home> homes = EssentialStore.homes(player.getUUID().toString());
        if (homes.isEmpty()) {
            Messages.send(player, Messages.info("You have no homes"));
            return 1;
        }
        Messages.send(player, Messages.info("Homes: " + String.join(", ",
                homes.stream().map(Home::name).toList())));
        return 1;
    }

    private static int warp(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final String name = net.minecraft.commands.arguments.StringArgument.getString(context, "name");
        final StoredLocation location = EssentialStore.warp(name).orElseThrow(NO_WARP::create);
        if (!EssentialRuntime.teleport(player, location)) {
            throw TELEPORT_FAILED.create();
        }
        Messages.send(player, Messages.success("Warped to '" + name.toLowerCase(Locale.ROOT)
                + "'"));
        return 1;
    }

    private static int warps(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        if (EssentialStore.warps().isEmpty()) {
            Messages.send(player, Messages.info("No warps are set"));
            return 1;
        }
        Messages.send(player, Messages.info("Warps: "
                + String.join(", ", EssentialStore.warps().keySet())));
        return 1;
    }

    private static int setWarp(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final String name = net.minecraft.commands.arguments.StringArgument.getString(context, "name");
        EssentialStore.setWarp(name, StoredLocation.of(player));
        Messages.send(player, Messages.success("Warp '" + name.toLowerCase(Locale.ROOT)
                + "' set"));
        return 1;
    }

    private static int delWarp(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final String name = net.minecraft.commands.arguments.StringArgument.getString(context, "name");
        if (!EssentialStore.removeWarp(name)) {
            throw NO_WARP.create();
        }
        Messages.send(player, Messages.success("Warp '" + name.toLowerCase(Locale.ROOT)
                + "' removed"));
        return 1;
    }

    private static int requestTpa(CommandContext<CommandSourceStack> context, boolean here)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerPlayer target = EntityArgument.getPlayer(context, "player");
        if (target == player) {
            Messages.send(player, Messages.error("You cannot teleport to yourself"));
            return 0;
        }
        EssentialRuntime.request(player, target, here, TPA_TIMEOUT_SECONDS);
        Messages.send(player, Messages.success("Teleport request sent to "
                + target.getScoreboardName()));
        Messages.send(target, Messages.info(player.getScoreboardName()
                + (here ? " wants you to teleport to them" : " wants to teleport to you")
                + " — /tpaccept or /tpdeny"));
        return 1;
    }

    private static int accept(CommandContext<CommandSourceStack> context, ServerPlayer requester)
            throws CommandSyntaxException {
        final ServerPlayer target = CommandSupport.player(context);
        final var request = EssentialRuntime.requestFor(target).orElseThrow(NO_REQUEST::create);
        if (requester != null && !request.requester().equals(requester.getUUID())) {
            throw NO_REQUEST.create();
        }
        final ServerPlayer source = target.level().getServer().getPlayerList()
                .getPlayer(request.requester());
        if (source == null) {
            EssentialRuntime.clearRequest(target);
            throw TELEPORT_FAILED.create();
        }
        final boolean ok;
        if (request.here()) {
            ok = EssentialRuntime.teleport(target, StoredLocation.of(source));
        } else {
            ok = EssentialRuntime.teleport(source, StoredLocation.of(target));
        }
        EssentialRuntime.clearRequest(target);
        if (!ok) {
            throw TELEPORT_FAILED.create();
        }
        Messages.send(target, Messages.success("Teleport request accepted"));
        if (source != target) {
            Messages.send(source, Messages.success("Teleport request accepted by "
                    + target.getScoreboardName()));
        }
        return 1;
    }

    private static int deny(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final var request = EssentialRuntime.requestFor(player).orElseThrow(NO_REQUEST::create);
        EssentialRuntime.deny(player);
        Messages.send(player, Messages.success("Teleport request denied"));
        final ServerPlayer source = player.level().getServer().getPlayerList()
                .getPlayer(request.requester());
        if (source != null) {
            Messages.send(source, Messages.info(player.getScoreboardName()
                    + " denied your teleport request"));
        }
        return 1;
    }

    private static int back(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final StoredLocation location = EssentialRuntime.back(player).orElseThrow(NO_BACK::create);
        if (!EssentialRuntime.teleport(player, location)) {
            throw TELEPORT_FAILED.create();
        }
        Messages.send(player, Messages.success("Teleported back"));
        return 1;
    }

    private static int heal(CommandContext<CommandSourceStack> context, ServerPlayer target)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerPlayer healed = target == null ? player : target;
        healed.setHealth(healed.getMaxHealth());
        healed.setRemainingFireTicks(0);
        Messages.send(player, Messages.success("Healed " + healed.getScoreboardName()));
        if (healed != player) {
            Messages.send(healed, Messages.success("You were healed"));
        }
        return 1;
    }

    private static int feed(CommandContext<CommandSourceStack> context, ServerPlayer target)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerPlayer fed = target == null ? player : target;
        fed.getFoodData().setFoodLevel(20);
        fed.getFoodData().setSaturation(10.0F);
        Messages.send(player, Messages.success("Fed " + fed.getScoreboardName()));
        if (fed != player) {
            Messages.send(fed, Messages.success("You were fed"));
        }
        return 1;
    }

    private static int speed(CommandContext<CommandSourceStack> context, boolean flying)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final int speed = net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "speed");
        if (flying) {
            player.getAbilities().setFlyingSpeed(0.05F * speed);
        } else {
            player.getAbilities().setWalkingSpeed(0.1F * speed);
        }
        player.onUpdateAbilities();
        Messages.send(player, Messages.success((flying ? "Fly" : "Walk")
                + " speed set to " + speed));
        return 1;
    }

    private static int repair(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || !stack.isDamageableItem()) {
            Messages.send(player, Messages.error("Hold a damageable item to repair"));
            return 0;
        }
        stack.setDamageValue(0);
        Messages.send(player, Messages.success("Item repaired"));
        return 1;
    }

    private static int hat(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        final ItemStack hand = player.getMainHandItem();
        if (hand.isEmpty()) {
            Messages.send(player, Messages.error("Hold an item to wear"));
            return 0;
        }
        player.setItemSlot(EquipmentSlot.HEAD, hand.copy());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, head);
        Messages.send(player, Messages.success("Item placed on your head"));
        return 1;
    }

    private static int afk(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final boolean nowAfk = EssentialRuntime.toggleAfk(player);
        final MinecraftServer server = player.level().getServer();
        if (server == null) {
            return 0;
        }
        final String reason = commandTail(context);
        final String suffix = nowAfk && !reason.isBlank() ? " (" + reason + ")" : "";
        server.getPlayerList().broadcastSystemMessage(Messages.info(
                player.getScoreboardName()
                        + (nowAfk ? " is now AFK" : " is no longer AFK") + suffix), false);
        return 1;
    }

    private static String commandTail(CommandContext<CommandSourceStack> context) {
        try {
            return net.minecraft.commands.arguments.StringArgument.getString(context, "reason");
        } catch (IllegalArgumentException ignored) {
            return "";
        }
    }

    private static int near(CommandContext<CommandSourceStack> context, int radius)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final List<String> nearby = new ArrayList<>();
        for (ServerPlayer other : player.level().getServer().getPlayerList().getPlayers()) {
            if (other == player || other.level() != player.level()) {
                continue;
            }
            final double distance = other.distanceTo(player);
            if (distance <= radius) {
                nearby.add(other.getScoreboardName() + " (" + Math.round(distance) + "m)");
            }
        }
        if (nearby.isEmpty()) {
            Messages.send(player, Messages.info("No players within " + radius + "m"));
        } else {
            Messages.send(player, Messages.info("Nearby: " + String.join(", ", nearby)));
        }
        return 1;
    }

    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions>
    suggestHomes(MinecraftServer server,
                 CommandContext<? extends SuggestionContext> context,
                 com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        if (!(context.getSource().entity() instanceof ServerPlayer player)) {
            return builder.buildFuture();
        }
        return SuggestionContext.suggest(
                EssentialStore.homes(player.getUUID().toString()).stream()
                        .map(Home::name).toList(), builder);
    }

    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions>
    suggestWarps(MinecraftServer server,
                 CommandContext<? extends SuggestionContext> context,
                 com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        return SuggestionContext.suggest(EssentialStore.warps().keySet(), builder);
    }
}

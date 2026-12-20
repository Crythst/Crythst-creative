package io.mikaple.crythst.creative.essential;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.command.CommandSuggestions;
import io.mikaple.crythst.creative.core.message.Messages;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.PatternStringArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

/**
 * Player-friendly {@code /tp <player>}, {@code /tp <x> <y> <z> [world]} and
 * {@code /tptoggle}.
 */
public final class TeleportCommands {
    private static final PatternStringArgument TOKEN_ARGUMENT = new PatternStringArgument(
            Pattern.compile("\\S+"),
            Optional.of(Component.literal("Expected a value")));

    private TeleportCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("tptoggle").executes(TeleportCommands::toggle));
    }

    /**
     * Replaces the vanilla bare {@code /tp} root with the player-facing syntax
     * ({@code /tp <player>} and {@code /tp <x> <y> <z> [world]}). The original
     * vanilla command remains available through {@code /minecraft:tp}.
     */
    public static void registerRoot(CommandDispatcher<CommandSourceStack> dispatcher) {
        removeRootChild(dispatcher, "tp");

        final RequiredArgumentBuilder<CommandSourceStack, String> world =
                Commands.argument("world", TOKEN_ARGUMENT.toBrigadier())
                        .suggests(CommandSuggestions.serverOnly(TeleportCommands::suggestWorlds))
                        .executes(context -> executeCoordinates(context,
                                StringArgument.getString(context, "world")));
        final RequiredArgumentBuilder<CommandSourceStack, String> z =
                Commands.argument("z", TOKEN_ARGUMENT.toBrigadier())
                        .suggests(CommandSuggestions.serverOnly(TeleportCommands::suggestCoordinate))
                        .executes(context -> executeCoordinates(context, null))
                        .then(world);
        final RequiredArgumentBuilder<CommandSourceStack, String> y =
                Commands.argument("y", TOKEN_ARGUMENT.toBrigadier())
                        .suggests(CommandSuggestions.serverOnly(TeleportCommands::suggestCoordinate))
                        .then(z);
        final RequiredArgumentBuilder<CommandSourceStack, String> x =
                Commands.argument("x", TOKEN_ARGUMENT.toBrigadier())
                        .suggests(CommandSuggestions.serverOnly(TeleportCommands::suggestTargets))
                        .executes(TeleportCommands::executePlayer)
                        .then(y);

        dispatcher.register(Commands.literal("tp").then(x));
    }

    private static void removeRootChild(CommandDispatcher<CommandSourceStack> dispatcher,
                                        String name) {
        final RootCommandNode<CommandSourceStack> root = dispatcher.getRoot();
        try {
            for (String fieldName : List.of("children", "literals", "arguments")) {
                final Field field = CommandNode.class.getDeclaredField(fieldName);
                field.setAccessible(true);
                final Map<?, ?> map = (Map<?, ?>) field.get(root);
                if (map != null) {
                    map.remove(name);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            throw new IllegalStateException("Could not replace vanilla /" + name, error);
        }
    }

    private static int executePlayer(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        teleportToPlayer(player, StringArgument.getString(context, "x"));
        return 1;
    }

    private static int executeCoordinates(CommandContext<CommandSourceStack> context,
                                          String worldName) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final String x = StringArgument.getString(context, "x");
        final String y = StringArgument.getString(context, "y");
        final String z = StringArgument.getString(context, "z");
        if (!teleportToCoordinateTokens(player, x, y, z, worldName)) {
            Messages.send(player, Messages.error("Invalid coordinates: "
                    + x + " " + y + " " + z));
        }
        return 1;
    }

    private static CompletableFuture<Suggestions> suggestTargets(MinecraftServer server,
                                                                 CommandContext<? extends SuggestionContext> context,
                                                                 SuggestionsBuilder builder) {
        final Set<String> suggestions = new LinkedHashSet<>(
                context.getSource().onlinePlayerNames());
        suggestions.add("~");
        return SuggestionContext.suggest(new ArrayList<>(suggestions), builder);
    }

    private static CompletableFuture<Suggestions> suggestCoordinate(MinecraftServer server,
                                                                    CommandContext<? extends SuggestionContext> context,
                                                                    SuggestionsBuilder builder) {
        return SuggestionContext.suggest(List.of("~"), builder);
    }

    private static CompletableFuture<Suggestions> suggestWorlds(MinecraftServer server,
                                                                CommandContext<? extends SuggestionContext> context,
                                                                SuggestionsBuilder builder) {
        final Set<String> suggestions = new LinkedHashSet<>(List.of(
                "overworld", "nether", "end", "plot"));
        if (server != null) {
            for (ResourceKey<Level> key : server.levelKeys()) {
                suggestions.add(key.identifier().toString());
            }
        }
        return SuggestionContext.suggest(new ArrayList<>(suggestions), builder);
    }

    private static int toggle(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final boolean allowed = EssentialStore.toggleTp(player.getUUID().toString());
        Messages.send(player, allowed
                ? Messages.success("Other players can now /tp to you")
                : Messages.info("Other players can no longer /tp to you"));
        return 1;
    }

    /**
     * Intercepts player-friendly bare {@code /tp} forms before vanilla
     * permission handling. Other forms such as {@code /tp <target> <x> <y> <z>}
     * for operators are left to vanilla.
     *
     * @return {@code true} when the command was handled
     */
    public static boolean tryHandle(CommandSourceStack source, String raw) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return false;
        }
        final String command = strip(raw);
        if (command.isEmpty()) {
            return false;
        }
        final String[] parts = command.split("\\s+");
        final String root = parts[0].toLowerCase(Locale.ROOT);
        // Only occupy the bare /tp forms. /minecraft:tp, /teleport and
        // /minecraft:teleport stay on the vanilla command path.
        if (root.indexOf(':') >= 0 || !root.equals("tp")) {
            return false;
        }
        if (parts.length == 2) {
            return teleportToPlayer(player, parts[1]);
        }
        if (parts.length == 4 || parts.length == 5) {
            return teleportToCoordinateTokens(player, parts[1], parts[2], parts[3],
                    parts.length == 5 ? parts[4] : null);
        }
        return false;
    }

    private static boolean teleportToPlayer(ServerPlayer player, String targetName) {
        if (targetName.startsWith("@")) {
            return false;
        }
        final MinecraftServer server = player.level().getServer();
        if (server == null) {
            return false;
        }
        final ServerPlayer target = server.getPlayerList().getPlayerByName(targetName);
        if (target == null) {
            Messages.send(player, Messages.error("Player not found: " + targetName));
            return true;
        }
        if (target == player) {
            Messages.send(player, Messages.error("You cannot teleport to yourself"));
            return true;
        }
        if (!EssentialStore.tpAllowed(target.getUUID().toString())) {
            Messages.send(player, Messages.info(target.getScoreboardName()
                    + " has disabled /tp"));
            return true;
        }
        if (!EssentialRuntime.teleport(player, EssentialStore.StoredLocation.of(target))) {
            Messages.send(player, Messages.error("Could not teleport to "
                    + target.getScoreboardName()));
            return true;
        }
        Messages.send(player, Messages.success("Teleported to "
                + target.getScoreboardName()));
        return true;
    }

    private static boolean teleportToCoordinateTokens(ServerPlayer player,
                                                      String xToken, String yToken,
                                                      String zToken, String worldName) {
        final Double x = parseCoordinate(xToken, player.getX());
        final Double y = parseCoordinate(yToken, player.getY());
        final Double z = parseCoordinate(zToken, player.getZ());
        if (x == null || y == null || z == null) {
            // Not a coordinate form (for example an operator's
            // /tp <target> <x> <y> <z>); leave it to the vanilla command.
            return false;
        }
        return teleportToCoordinates(player, x, y, z, worldName);
    }

    private static boolean teleportToCoordinates(ServerPlayer player,
                                                 double x, double y, double z,
                                                 String worldName) {
        final MinecraftServer server = player.level().getServer();
        if (server == null) {
            return false;
        }
        ResourceKey<Level> dimension = player.level().dimension();
        if (worldName != null) {
            final Optional<ResourceKey<Level>> resolved = dimensionKey(worldName);
            if (resolved.isEmpty()) {
                Messages.send(player, Messages.error("Unknown world: " + worldName));
                return true;
            }
            dimension = resolved.get();
        }
        if (server.getLevel(dimension) == null) {
            Messages.send(player, Messages.error("World not loaded: "
                    + (worldName == null ? dimension.identifier() : worldName)));
            return true;
        }
        final EssentialStore.StoredLocation location = new EssentialStore.StoredLocation(
                dimension.identifier().toString(), x, y, z,
                player.getYRot(), player.getXRot());
        if (!EssentialRuntime.teleport(player, location)) {
            Messages.send(player, Messages.error("Could not teleport to "
                    + formatCoordinates(x, y, z)));
            return true;
        }
        Messages.send(player, Messages.success("Teleported to "
                + formatCoordinates(x, y, z)
                + (worldName == null ? "" : " in " + dimension.identifier())));
        return true;
    }

    private static String formatCoordinates(double x, double y, double z) {
        return formatNumber(x) + ", " + formatNumber(y) + ", " + formatNumber(z);
    }

    private static String formatNumber(double value) {
        if (value == Math.rint(value) && Math.abs(value) < 1.0E15) {
            return Long.toString((long) value);
        }
        return Double.toString(value);
    }

    /** Parses an absolute coordinate or a {@code ~} / {@code ~offset} value. */
    static Double parseCoordinate(String token, double base) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        if (token.equals("~")) {
            return base;
        }
        try {
            if (token.startsWith("~")) {
                final double offset = Double.parseDouble(token.substring(1));
                if (!Double.isFinite(offset)) {
                    return null;
                }
                return base + offset;
            }
            final double value = Double.parseDouble(token);
            return Double.isFinite(value) ? value : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** Resolves a world alias or dimension id to a level key. */
    static Optional<ResourceKey<Level>> dimensionKey(String world) {
        if (world == null) {
            return Optional.empty();
        }
        final String normalized = world.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            return Optional.empty();
        }
        final String rawId = switch (normalized) {
            case "overworld", "world" -> "minecraft:overworld";
            case "nether", "the_nether", "world_nether", "nether_world" ->
                    "minecraft:the_nether";
            case "end", "the_end", "world_the_end", "end_world" ->
                    "minecraft:the_end";
            case "plot", "plots", "plotworld", "plot_world" ->
                    "crythst_creative:plot";
            default -> normalized.contains(":")
                    ? normalized : "minecraft:" + normalized;
        };
        final Identifier id = Identifier.tryParse(rawId);
        if (id == null) {
            return Optional.empty();
        }
        return Optional.of(ResourceKey.create(Registries.DIMENSION, id));
    }

    private static String strip(String raw) {
        String value = raw == null ? "" : raw.trim();
        while (value.startsWith("/")) {
            value = value.substring(1).trim();
        }
        return value;
    }
}

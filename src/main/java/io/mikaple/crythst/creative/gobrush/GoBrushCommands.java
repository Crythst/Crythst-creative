package io.mikaple.crythst.creative.gobrush;

import io.mikaple.crythst.creative.core.command.CommandSuggestions;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * GoBrush-compatible {@code /gb} command surface.
 *
 * <p>GoBrush has no {@code /brush sphere ...} syntax upstream; its brushes are
 * grayscale heightmaps. The shared {@code /brush} command remains available for
 * WorldEdit/FAVS-style brushes.</p>
 */
public final class GoBrushCommands {
    private GoBrushCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("gobrush")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.BRUSH)
                        && CreativeDimensions.isEnabled(source.getLevel())))
                .executes(GoBrushCommands::info)
                .then(Commands.literal("info").executes(GoBrushCommands::info))
                .then(Commands.literal("size")
                        .then(Commands.argument("size", net.minecraft.commands.arguments.IntegerArgument.integer(5, 305))
                                .executes(context -> setSize(context,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "size")))))
                .then(Commands.literal("intensity")
                        .then(Commands.argument("intensity", net.minecraft.commands.arguments.IntegerArgument.integer(1, 10))
                                .executes(context -> setIntensity(context,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "intensity")))))
                .then(Commands.literal("brush")
                        .executes(GoBrushCommands::listBrushes)
                        .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                                .suggests(CommandSuggestions.serverOnly((server, context, builder) -> {
                                    for (String name : HeightmapRegistry.names()) {
                                        builder.suggest(name);
                                    }
                                    return builder.buildFuture();
                                }))
                                .executes(context -> setBrush(context,
                                        net.minecraft.commands.arguments.StringArgument.getString(context, "name")))))
                .then(Commands.literal("preset")
                        .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                                .suggests(CommandSuggestions.serverOnly((server, context, builder) -> {
                                    for (String name : HeightmapRegistry.names()) {
                                        builder.suggest(name);
                                    }
                                    return builder.buildFuture();
                                }))
                                .executes(context -> setBrush(context,
                                        net.minecraft.commands.arguments.StringArgument.getString(context, "name")))))
                .then(Commands.literal("list").executes(GoBrushCommands::listBrushes))
                .then(Commands.literal("next").executes(context -> cycleBrush(context, 1)))
                .then(Commands.literal("prev").executes(context -> cycleBrush(context, -1)))
                .then(Commands.literal("reset").executes(GoBrushCommands::reset))
                .then(Commands.literal("on").executes(context -> setEnabled(context, true)))
                .then(Commands.literal("off").executes(context -> setEnabled(context, false)))
                .then(Commands.literal("toggle").executes(GoBrushCommands::toggle))
                .then(Commands.literal("direction")
                        .then(Commands.literal("up").executes(context -> setDirection(context, true)))
                        .then(Commands.literal("down").executes(context -> setDirection(context, false))))
                .then(Commands.literal("flat")
                        .then(Commands.literal("on").executes(context -> setFlat(context, true)))
                        .then(Commands.literal("off").executes(context -> setFlat(context, false))))
                .then(Commands.literal("3d")
                        .then(Commands.literal("on").executes(context -> setThreeD(context, true)))
                        .then(Commands.literal("off").executes(context -> setThreeD(context, false))))
                .then(Commands.literal("rotate")
                        .then(Commands.literal("on").executes(context -> setAutoRotate(context, true)))
                        .then(Commands.literal("off").executes(context -> setAutoRotate(context, false))))
                .then(Commands.literal("reload").executes(GoBrushCommands::reload))
                .then(Commands.literal("export")
                        .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(GoBrushCommands::export)))
                .then(Commands.literal("help").executes(GoBrushCommands::help));

        dispatcher.register(root);
        final var gobrush = dispatcher.getRoot().getChild("gobrush");
        final var gb = Commands.literal("gb")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.BRUSH)
                        && CreativeDimensions.isEnabled(source.getLevel())))
                .redirect(gobrush);
        if (gobrush.getCommand() != null) {
            gb.executes(gobrush.getCommand());
        }
        dispatcher.register(gb);
    }

    private static int setSize(CommandContext<CommandSourceStack> context, int requested)
            throws CommandSyntaxException {
        int size = Math.clamp(requested, GoBrushSettings.MIN_SIZE, GoBrushSettings.MAX_SIZE);
        if (size % 2 == 0) {
            size++;
        }
        final CreativeSession session = CommandSupport.session(context);
        session.setGoBrush(session.goBrush().withSize(size));
        Messages.send(CommandSupport.player(context),
                Messages.success("GoBrush size: " + size));
        return 1;
    }

    private static int setIntensity(CommandContext<CommandSourceStack> context, int value)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        session.setGoBrush(session.goBrush().withIntensity(
                Math.clamp(value, 1, GoBrushSettings.MAX_INTENSITY)));
        Messages.send(CommandSupport.player(context),
                Messages.success("GoBrush intensity: " + session.goBrush().intensity()));
        return 1;
    }

    private static int setBrush(CommandContext<CommandSourceStack> context, String name)
            throws CommandSyntaxException {
        String cleaned = name.trim().toLowerCase(Locale.ROOT);
        final int dot = cleaned.lastIndexOf('.');
        if (dot > 0) {
            cleaned = cleaned.substring(0, dot);
        }
        if (HeightmapRegistry.find(cleaned).isEmpty()) {
            Messages.send(CommandSupport.player(context),
                    Messages.error("Unknown heightmap: " + name));
            return 0;
        }
        final CreativeSession session = CommandSupport.session(context);
        session.setGoBrush(session.goBrush().withBrush(cleaned));
        Messages.send(CommandSupport.player(context),
                Messages.success("GoBrush heightmap: " + cleaned));
        return 1;
    }

    private static int toggle(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final CreativeSession session = CommandSupport.session(context);
        return setEnabled(context, !session.goBrush().enabled());
    }

    private static int setEnabled(CommandContext<CommandSourceStack> context, boolean enabled)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final CreativeSession session = CommandSupport.session(context);
        session.setGoBrush(session.goBrush().withEnabled(enabled));
        if (enabled) {
            boolean hasFlint = false;
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                if (player.getInventory().getItem(slot).is(Items.FLINT)) {
                    hasFlint = true;
                    break;
                }
            }
            if (!hasFlint) {
                player.getInventory().add(new ItemStack(Items.FLINT));
            }
        }
        Messages.send(player, Messages.success("GoBrush " + (enabled ? "enabled" : "disabled")
                + " (right-click with flint)"));
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        session.setGoBrush(GoBrushSettings.DEFAULT);
        Messages.send(CommandSupport.player(context), Messages.success("GoBrush settings reset"));
        return 1;
    }

    private static int listBrushes(CommandContext<CommandSourceStack> context) {
        final Component text = Component.literal("GoBrush heightmaps ("
                + HeightmapRegistry.names().size() + "): "
                + String.join(", ", HeightmapRegistry.names()));
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, text);
        } else {
            context.getSource().sendSuccess(() -> text, false);
        }
        return 1;
    }

    private static int cycleBrush(CommandContext<CommandSourceStack> context, int step)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        final var names = HeightmapRegistry.names();
        if (names.isEmpty()) {
            Messages.send(CommandSupport.player(context),
                    Messages.error("No GoBrush heightmaps are available"));
            return 0;
        }
        final String current = session.goBrush().brush();
        int index = -1;
        for (int i = 0; i < names.size(); i++) {
            if (names.get(i).equalsIgnoreCase(current)) {
                index = i;
                break;
            }
        }
        index = Math.floorMod(index + step, names.size());
        final String next = names.get(index);
        session.setGoBrush(session.goBrush().withBrush(next));
        Messages.send(CommandSupport.player(context),
                Messages.success("GoBrush heightmap: " + next));
        return 1;
    }

    private static int setDirection(CommandContext<CommandSourceStack> context, boolean up)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        session.setGoBrush(session.goBrush().withDirectionUp(up));
        Messages.send(CommandSupport.player(context),
                Messages.success("GoBrush direction: " + (up ? "up" : "down")));
        return 1;
    }

    private static int setFlat(CommandContext<CommandSourceStack> context, boolean value)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        session.setGoBrush(session.goBrush().withFlat(value));
        Messages.send(CommandSupport.player(context),
                Messages.success("GoBrush flat mode: " + value));
        return 1;
    }

    private static int setThreeD(CommandContext<CommandSourceStack> context, boolean value)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        session.setGoBrush(session.goBrush().withThreeD(value));
        Messages.send(CommandSupport.player(context),
                Messages.success("GoBrush 3D mode: " + value
                        + " (currently applied as 2D on the server)"));
        return 1;
    }

    private static int setAutoRotate(CommandContext<CommandSourceStack> context, boolean value)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        session.setGoBrush(session.goBrush().withAutoRotate(value));
        Messages.send(CommandSupport.player(context),
                Messages.success("GoBrush auto-rotate: " + value));
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        HeightmapRegistry.reload();
        Messages.send(CommandSupport.player(context),
                Messages.success("Reloaded " + HeightmapRegistry.names().size()
                        + " GoBrush heightmaps"));
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        final GoBrushSettings settings = session.goBrush();
        final ServerPlayer player = CommandSupport.player(context);
        Messages.send(player, Messages.info("GoBrush enabled=" + settings.enabled()
                + " size=" + settings.size()
                + " intensity=" + settings.intensity()
                + " brush=" + settings.brush()
                + " direction=" + (settings.directionUp() ? "up" : "down")));
        Messages.send(player, Messages.info("Heightmaps: "
                + String.join(", ", HeightmapRegistry.names())));
        return 1;
    }

    private static int export(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        CommandSupport.require(context.getSource(), CreativePermissions.BRUSH + ".export");
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final String rawName = net.minecraft.commands.arguments.StringArgument.getString(context, "name");
        if (!rawName.matches("[A-Za-z0-9_.-]+")) {
            Messages.send(player, Messages.error("Invalid heightmap name"));
            return 0;
        }
        final String name = rawName.toLowerCase(Locale.ROOT).endsWith(".png")
                ? rawName.substring(0, rawName.length() - 4) : rawName;
        final int width = Math.min(500, selection.sizeX());
        final int height = Math.min(500, selection.sizeZ());
        final int[] values = new int[width * height];
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        final ServerLevel level = CommandSupport.level(context);
        for (int z = 0; z < height; z++) {
            for (int x = 0; x < width; x++) {
                final int worldX = selection.minX() + x;
                final int worldZ = selection.minZ() + z;
                final int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, worldX, worldZ);
                values[z * width + x] = y;
                min = Math.min(min, y);
                max = Math.max(max, y);
            }
        }
        final int range = Math.max(1, max - min);
        final BufferedImage image = new BufferedImage(width, height,
                BufferedImage.TYPE_BYTE_GRAY);
        for (int z = 0; z < height; z++) {
            for (int x = 0; x < width; x++) {
                final int grey = (int) Math.round(
                        (values[z * width + x] - min) * 255.0 / range);
                image.getRaster().setSample(x, z, 0, grey);
            }
        }
        try {
            final Path directory = HeightmapRegistry.directory();
            Files.createDirectories(directory);
            final Path target = directory.resolve(name + ".png");
            ImageIO.write(image, "png", target.toFile());
            HeightmapRegistry.reload();
            Messages.send(player, Messages.success("Exported heightmap to " + target));
            return 1;
        } catch (IOException error) {
            Messages.send(player, Messages.error("Could not write heightmap: "
                    + error.getMessage()));
            return 0;
        }
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        final Component text = Component.literal("""
                /gb size <5-305> | intensity <1-10> | brush|preset <name>
                /gb list | next | prev | reset | on | off | toggle
                /gb direction up|down | flat on|off | 3d on|off | rotate on|off
                /gb info | reload | export <name>
                Right-click with flint to apply. Heightmaps live in
                config/crythst/creative/gobrush (PNG/JPG); built-ins are procedural.
                """);
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, text);
        } else {
            context.getSource().sendSuccess(() -> text, false);
        }
        return 1;
    }
}

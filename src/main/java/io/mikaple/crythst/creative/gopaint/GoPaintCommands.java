package io.mikaple.crythst.creative.gopaint;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.brush.BrushRegistry;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.command.CommandSuggestions;
import io.mikaple.crythst.creative.core.command.CreativeTokenArgument;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** goPaint-compatible command surface using the shared brush settings. */
public final class GoPaintCommands {
    private static final Map<String, Preset> PRESETS = createPresets();
    private static final Map<String, String> SURFACE_VARIANTS = Map.of(
            "rock", "surface-rock",
            "smooth", "surface-smooth",
            "melt", "surface-melt");
    private static final List<String> PRESET_NAMES = List.of(
            "surface-rock", "surface-smooth", "surface-melt",
            "blob", "disc", "patch", "erase");

    private GoPaintCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        registerPresetAliases();
        final var root = Commands.literal("gopaint")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.GOPAINT)
                        && CreativeDimensions.isEnabled(source.getLevel())))
                .executes(GoPaintCommands::info)
                .then(Commands.literal("info").executes(GoPaintCommands::info))
                .then(Commands.literal("status").executes(GoPaintCommands::info))
                .then(Commands.literal("help").executes(GoPaintCommands::help))
                .then(Commands.literal("presets").executes(GoPaintCommands::presets))
                .then(Commands.literal("reset").executes(GoPaintCommands::reset))
                .then(Commands.literal("surface")
                        .executes(GoPaintCommands::toggleSurface)
                        .then(Commands.literal("on")
                                .executes(context -> surface(context, true)))
                        .then(Commands.literal("off")
                                .executes(context -> surface(context, false)))
                        .then(Commands.literal("rock")
                                .executes(context -> surfaceVariant(context, "rock")))
                        .then(Commands.literal("smooth")
                                .executes(context -> surfaceVariant(context, "smooth")))
                        .then(Commands.literal("melt")
                                .executes(context -> surfaceVariant(context, "melt")))
                        .then(Commands.argument("enabled", net.minecraft.commands.arguments.BooleanArgument.bool())
                                .executes(context -> surface(context,
                                        net.minecraft.commands.arguments.BooleanArgument.getBool(context, "enabled")))))
                .then(Commands.literal("brush")
                        .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                                .suggests(CommandSuggestions.serverOnly((server, context, builder) -> {
                                    final Set<String> names = new LinkedHashSet<>(PRESET_NAMES);
                                    names.addAll(BrushRegistry.names());
                                    for (String name : names) {
                                        builder.suggest(name);
                                    }
                                    return builder.buildFuture();
                                }))
                                .executes(GoPaintCommands::brush)))
                .then(Commands.literal("size")
                        .then(Commands.argument("radius", net.minecraft.commands.arguments.DoubleArgument.doubleArg(0.5))
                                .executes(GoPaintCommands::size)))
                .then(Commands.literal("pattern")
                        .then(Commands.argument("pattern", CreativeTokenArgument.token())
                                .suggests(CommandSuggestions.serverOnly(CommandSuggestions::pattern))
                                .executes(GoPaintCommands::pattern)))
                .then(Commands.literal("mask")
                        .then(Commands.literal("clear").executes(GoPaintCommands::clearMask))
                        .then(Commands.literal("off").executes(GoPaintCommands::clearMask))
                        .then(Commands.argument("mask", CreativeTokenArgument.token())
                                .suggests(CommandSuggestions.serverOnly(CommandSuggestions::mask))
                                .executes(GoPaintCommands::mask)))
                .then(Commands.literal("undo")
                        .executes(context -> undo(context, 1))
                        .then(Commands.argument("count", net.minecraft.commands.arguments.IntegerArgument.integer(1, 100))
                                .executes(context -> undo(context,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "count")))))
                .then(Commands.literal("redo")
                        .executes(context -> redo(context, 1))
                        .then(Commands.argument("count", net.minecraft.commands.arguments.IntegerArgument.integer(1, 100))
                                .executes(context -> redo(context,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "count")))));
        final var node = dispatcher.register(root);
        for (String alias : List.of("gp", "paint", "//gp", "//gopaint", "//paint")) {
            final var aliasNode = Commands.literal(alias)
                    .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                            CreativePermissions.GOPAINT)
                            && CreativeDimensions.isEnabled(source.getLevel())))
                    .redirect(node);
            if (node.getCommand() != null) {
                aliasNode.executes(node.getCommand());
            }
            dispatcher.register(aliasNode);
        }
    }

    /** Registers goPaint preset aliases against the shared brush registry. */
    static void registerPresetAliases() {
        for (Map.Entry<String, Preset> entry : PRESETS.entrySet()) {
            final Preset preset = entry.getValue();
            BrushRegistry.find(preset.brush()).ifPresent(brush ->
                    BrushRegistry.register(brush,
                            "gopaint:" + entry.getKey(),
                            "gp:" + entry.getKey()));
        }
    }

    static Map<String, String> surfaceVariants() {
        return SURFACE_VARIANTS;
    }

    private static Map<String, Preset> createPresets() {
        final Map<String, Preset> presets = new LinkedHashMap<>();
        final Preset rock = new Preset("boulder", 4.0, 1.0, null, true);
        final Preset smooth = new Preset("erodeblend", 4.0, 2.0, null, true);
        final Preset melt = new Preset("melt", 4.0, 3.0, null, true);
        registerPreset(presets, rock, "surface-rock", "surface", "rock");
        registerPreset(presets, smooth, "surface-smooth", "smooth");
        registerPreset(presets, melt, "surface-melt", "melt");
        registerPreset(presets, new Preset("sphere", 4.0, 1.0, null, false), "blob");
        registerPreset(presets, new Preset("cylinder", 4.0, 1.0, null, false), "disc");
        registerPreset(presets, new Preset("over", 3.0, 1.0, null, false), "patch");
        registerPreset(presets, new Preset("erode", 4.0, 2.0, null, false), "erase");
        return presets;
    }

    private static void registerPreset(Map<String, Preset> presets, Preset preset,
                                       String... names) {
        for (String name : names) {
            presets.put(name, preset);
        }
    }

    private static Preset resolvePreset(String name) {
        if (name == null) {
            return null;
        }
        final String key = name.trim().toLowerCase(Locale.ROOT);
        Preset preset = PRESETS.get(key);
        if (preset != null) {
            return preset;
        }
        for (String prefix : List.of("gopaint:", "gp:")) {
            if (key.startsWith(prefix)) {
                preset = PRESETS.get(key.substring(prefix.length()));
                if (preset != null) {
                    return preset;
                }
            }
        }
        final String variant = SURFACE_VARIANTS.get(key);
        return variant == null ? null : PRESETS.get(variant);
    }

    private static void applyPreset(CreativeSession session, Preset preset) {
        final CreativeSession.BrushSettings old = session.brush();
        final String pattern = preset.pattern() != null ? preset.pattern() : old.pattern();
        session.setBrush(new CreativeSession.BrushSettings(preset.brush(), preset.radius(),
                preset.height(), old.size(), pattern, old.mask(), old.performer()));
        if (preset.surface()) {
            session.setPrimaryMask("#surface");
        }
    }

    private static int info(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings brush = session.brush();
        Messages.send(CommandSupport.player(context), Messages.info(
                "goPaint surface=" + "#surface".equals(session.primaryMask())
                        + " brush=" + brush.brushType()
                        + " radius=" + brush.radius()
                        + " height=" + brush.height()
                        + " pattern=" + brush.pattern()
                        + " mask=" + brush.mask()
                        + " undo=" + session.undoCount()
                        + " redo=" + session.redoCount()));
        return 1;
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        final Component text = Component.literal("""
                /gopaint surface [on|off|rock|smooth|melt]
                /gopaint brush <name|preset> | size <radius>
                /gopaint pattern <pattern> | mask <mask> | mask clear
                /gopaint presets | status | reset
                /gopaint undo [count] | redo [count]
                Aliases: /gp, /paint, //gp, //gopaint, //paint
                """);
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, text);
        } else {
            context.getSource().sendSuccess(() -> text, false);
        }
        return 1;
    }

    private static int presets(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        Messages.send(player, Messages.info("goPaint surface variants: rock, smooth, melt"));
        Messages.send(player, Messages.info("goPaint presets: "
                + String.join(", ", PRESET_NAMES)));
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        session.setBrush(CreativeSession.BrushSettings.DEFAULT);
        session.setPrimaryMask(null);
        session.setBrushItem(null);
        Messages.send(CommandSupport.player(context),
                Messages.success("goPaint brush, mask and binding reset"));
        return 1;
    }

    private static int toggleSurface(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        return surface(context, !"#surface".equals(session.primaryMask()));
    }

    private static int surfaceVariant(CommandContext<CommandSourceStack> context, String variant)
            throws CommandSyntaxException {
        final Preset preset = PRESETS.get(SURFACE_VARIANTS.get(variant));
        if (preset == null) {
            Messages.send(CommandSupport.player(context),
                    Messages.error("Unknown surface variant: " + variant));
            return 0;
        }
        final CreativeSession session = CommandSupport.session(context);
        applyPreset(session, preset);
        session.setPrimaryMask("#surface");
        Messages.send(CommandSupport.player(context), Messages.success(
                "goPaint surface " + variant + " (brush=" + preset.brush()
                        + ", mask=#surface)"));
        return 1;
    }

    private static int mask(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final String text = CreativeTokenArgument.getToken(context, "mask");
        io.mikaple.crythst.creative.core.mask.BlockMask.parse(text,
                CommandSupport.blocks(context));
        CommandSupport.session(context).setPrimaryMask(text);
        Messages.send(CommandSupport.player(context),
                Messages.success("goPaint mask: " + text));
        return 1;
    }

    private static int clearMask(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        session.setPrimaryMask(null);
        final CreativeSession.BrushSettings old = session.brush();
        if (old.mask() != null) {
            session.setBrush(new CreativeSession.BrushSettings(old.brushType(), old.radius(),
                    old.height(), old.size(), old.pattern(), null, old.performer()));
        }
        Messages.send(CommandSupport.player(context),
                Messages.success("goPaint mask cleared"));
        return 1;
    }

    private static int surface(CommandContext<CommandSourceStack> context, boolean enabled)
            throws CommandSyntaxException {
        CommandSupport.session(context).setPrimaryMask(enabled ? "#surface" : null);
        Messages.send(CommandSupport.player(context),
                Messages.success("goPaint surface mode: " + enabled));
        return 1;
    }

    private static int brush(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final String name = net.minecraft.commands.arguments.StringArgument.getString(context, "name");
        final CreativeSession session = CommandSupport.session(context);
        final Preset preset = resolvePreset(name);
        if (preset != null) {
            applyPreset(session, preset);
            Messages.send(CommandSupport.player(context), Messages.success(
                    "goPaint preset: " + name.toLowerCase(Locale.ROOT)
                            + " (brush=" + preset.brush()
                            + ", radius=" + preset.radius()
                            + (preset.surface() ? ", mask=#surface" : "") + ")"));
            return 1;
        }
        final String id = BrushRegistry.find(name).map(brush -> brush.id()).orElse(null);
        if (id == null) {
            Messages.send(CommandSupport.player(context),
                    Messages.error("Unknown brush or preset: " + name));
            return 0;
        }
        final CreativeSession.BrushSettings old = session.brush();
        session.setBrush(new CreativeSession.BrushSettings(id, old.radius(), old.height(),
                old.size(), old.pattern(), old.mask(), old.performer()));
        Messages.send(CommandSupport.player(context),
                Messages.success("goPaint brush: " + id));
        return 1;
    }

    private static int size(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final double radius = net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "radius");
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings old = session.brush();
        session.setBrush(new CreativeSession.BrushSettings(old.brushType(), radius,
                old.height(), old.size(), old.pattern(), old.mask(), old.performer()));
        Messages.send(CommandSupport.player(context),
                Messages.success("goPaint radius: " + radius));
        return 1;
    }

    private static int pattern(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final String text = CreativeTokenArgument.getToken(context, "pattern");
        BlockPattern.parse(text, CommandSupport.blocks(context));
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings old = session.brush();
        session.setBrush(new CreativeSession.BrushSettings(old.brushType(), old.radius(),
                old.height(), old.size(), text, old.mask(), old.performer()));
        Messages.send(CommandSupport.player(context),
                Messages.success("goPaint pattern: " + text));
        return 1;
    }

    private static int undo(CommandContext<CommandSourceStack> context, int count)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final CreativeSession session = CommandSupport.session(context);
        int undone = 0;
        for (int i = 0; i < count; i++) {
            final var entry = session.popUndo();
            if (entry == null) {
                break;
            }
            if (!entry.dimension().equals(player.level().dimension())) {
                session.pushUndo(entry);
                break;
            }
            EditEngine.undo(session, player.level(), entry);
            session.pushRedo(entry);
            undone++;
        }
        if (undone == 0) {
            Messages.send(player, Messages.error("Nothing to undo"));
            return 0;
        }
        Messages.send(player, Messages.success("Undid " + undone + " goPaint edit(s)"));
        return undone;
    }

    private static int redo(CommandContext<CommandSourceStack> context, int count)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final CreativeSession session = CommandSupport.session(context);
        int redone = 0;
        for (int i = 0; i < count; i++) {
            final var entry = session.popRedo();
            if (entry == null) {
                break;
            }
            if (!entry.dimension().equals(player.level().dimension())) {
                session.pushRedo(entry);
                break;
            }
            EditEngine.redo(session, player.level(), entry);
            session.pushUndo(entry);
            redone++;
        }
        if (redone == 0) {
            Messages.send(player, Messages.error("Nothing to redo"));
            return 0;
        }
        Messages.send(player, Messages.success("Redid " + redone + " goPaint edit(s)"));
        return redone;
    }

    private record Preset(String brush, double radius, double height,
                          String pattern, boolean surface) {
    }
}

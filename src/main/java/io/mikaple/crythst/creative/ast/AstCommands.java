package io.mikaple.crythst.creative.ast;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.core.Rotations;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Server-side port of the common Armor Stand Tools operations. */
public final class AstCommands {
    private static final SimpleCommandExceptionType NO_STAND = new SimpleCommandExceptionType(
            Component.literal("No armor stand within 8 blocks"));
    private static final SimpleCommandExceptionType BAD_PART = new SimpleCommandExceptionType(
            Component.literal("Pose part must be head, body, left_arm, right_arm, left_leg or right_leg"));
    private static final SimpleCommandExceptionType BAD_SLOT = new SimpleCommandExceptionType(
            Component.literal("Slot must be head, chest, legs, feet, mainhand or offhand"));
    private static final SimpleCommandExceptionType BAD_PRESET_NAME = new SimpleCommandExceptionType(
            Component.literal("Preset name must be 1-32 letters, digits, '.', '_' or '-'"));
    private static final SimpleCommandExceptionType NO_PRESET = new SimpleCommandExceptionType(
            Component.literal("No saved armor stand preset with that name"));
    private static final Map<UUID, StandData> CLIPBOARD = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<String, StandData>> PRESETS = new ConcurrentHashMap<>();
    private static final Set<UUID> LOCKED = ConcurrentHashMap.newKeySet();
    private static final int DEFAULT_LIST_RADIUS = 16;
    private static final int MAX_LIST_RADIUS = 64;

    private AstCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        register(dispatcher, null);
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher,
                                CommandBuildContext buildContext) {
        final var root = Commands.literal("ast")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source, CreativePermissions.AST)))
                .executes(AstCommands::help)
                .then(Commands.literal("help").executes(AstCommands::help))
                .then(Commands.literal("info")
                        .executes(AstCommands::info))
                .then(Commands.literal("list")
                        .executes(context -> list(context, DEFAULT_LIST_RADIUS))
                        .then(Commands.argument("radius",
                                        net.minecraft.commands.arguments.IntegerArgument.integer(1, MAX_LIST_RADIUS))
                                .executes(context -> list(context,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "radius")))))
                .then(Commands.literal("spawn")
                        .executes(AstCommands::spawn))
                .then(Commands.literal("remove")
                        .executes(AstCommands::remove))
                .then(Commands.literal("delete").executes(AstCommands::remove))
                .then(Commands.literal("del").executes(AstCommands::remove))
                .then(Commands.literal("name")
                        .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.greedyString())
                                .executes(AstCommands::name)))
                .then(Commands.literal("pose")
                        .then(Commands.argument("part", net.minecraft.commands.arguments.StringArgument.word())
                                .then(Commands.argument("x", net.minecraft.commands.arguments.DoubleArgument.doubleArg())
                                        .then(Commands.argument("y", net.minecraft.commands.arguments.DoubleArgument.doubleArg())
                                                .then(Commands.argument("z", net.minecraft.commands.arguments.DoubleArgument.doubleArg())
                                                        .executes(AstCommands::pose))))))
                .then(Commands.literal("head")
                        .executes(context -> lookPart(context, "head"))
                        .then(poseArguments("head")))
                .then(Commands.literal("body")
                        .executes(context -> lookPart(context, "body"))
                        .then(poseArguments("body")))
                .then(Commands.literal("reset").executes(AstCommands::reset))
                .then(Commands.literal("mirror").executes(AstCommands::mirror))
                .then(Commands.literal("item")
                        .then(Commands.argument("slot", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(AstCommands::item)))
                .then(equipNode(buildContext))
                .then(Commands.literal("flag")
                        .then(Commands.argument("flag", net.minecraft.commands.arguments.StringArgument.word())
                                .then(Commands.argument("value", net.minecraft.commands.arguments.BooleanArgument.bool())
                                        .executes(AstCommands::flag))))
                .then(Commands.literal("copy").executes(AstCommands::copy))
                .then(Commands.literal("paste").executes(AstCommands::paste))
                .then(Commands.literal("move")
                        .then(Commands.argument("x", net.minecraft.commands.arguments.DoubleArgument.doubleArg())
                                .then(Commands.argument("y", net.minecraft.commands.arguments.DoubleArgument.doubleArg())
                                        .then(Commands.argument("z", net.minecraft.commands.arguments.DoubleArgument.doubleArg())
                                                .executes(AstCommands::move)))))
                .then(Commands.literal("tphere").executes(AstCommands::tphere))
                .then(Commands.literal("rotate")
                        .then(Commands.argument("yaw", net.minecraft.commands.arguments.DoubleArgument.doubleArg())
                                .executes(AstCommands::rotate)))
                .then(Commands.literal("ride").executes(AstCommands::ride))
                .then(Commands.literal("dismount").executes(AstCommands::dismount))
                .then(Commands.literal("lock").executes(AstCommands::lock))
                .then(Commands.literal("unlock").executes(AstCommands::unlock))
                .then(Commands.literal("presets").executes(AstCommands::listPresets))
                .then(presetNode("preset"))
                .then(presetNode("roster"));

        final var node = dispatcher.register(root);
        for (String alias : List.of("armorstand", "armorstandtools", "as")) {
            dispatcher.register(Commands.literal(alias)
                    .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                            CreativePermissions.AST)))
                    .redirect(node));
        }
    }

    private static LiteralArgumentBuilder<CommandSourceStack> presetNode(String name) {
        return Commands.literal(name)
                .then(Commands.literal("save")
                        .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(AstCommands::savePreset)))
                .then(Commands.literal("load")
                        .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(AstCommands::loadPreset)))
                .then(Commands.literal("delete")
                        .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(AstCommands::deletePreset)))
                .then(Commands.literal("list").executes(AstCommands::listPresets));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> equipNode(
            CommandBuildContext buildContext) {
        final var slot = Commands.argument("slot", net.minecraft.commands.arguments.StringArgument.word())
                .executes(AstCommands::equipHeld);
        if (buildContext != null) {
            slot.then(Commands.argument("item", ItemArgument.item())
                    .executes(AstCommands::equipItem));
        }
        return Commands.literal("equip").then(slot);
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Double> poseArguments(String part) {
        return Commands.argument("x", net.minecraft.commands.arguments.DoubleArgument.doubleArg())
                .then(Commands.argument("y", net.minecraft.commands.arguments.DoubleArgument.doubleArg())
                        .then(Commands.argument("z", net.minecraft.commands.arguments.DoubleArgument.doubleArg())
                                .executes(context -> posePart(context, part))));
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        send(context, """
                /ast spawn | remove | info | list [radius]
                /ast name <name>
                /ast pose <head|body|left_arm|right_arm|left_leg|right_leg> <x> <y> <z>
                /ast head [x y z] | body [x y z] | mirror | reset
                /ast item <head|chest|legs|feet|mainhand|offhand>
                /ast equip <slot> [item]
                /ast flag <invulnerable|gravity|visible|small|arms|baseplate|marker> <true|false>
                /ast copy | paste | move <x> <y> <z> | tphere | rotate <yaw>
                /ast ride | dismount | lock | unlock
                /ast preset save|load|delete <name> | preset list
                """);
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ArmorStand stand = target(player);
        final StringBuilder text = new StringBuilder("Armor stand ")
                .append(stand.getUUID()).append('\n')
                .append("name=").append(stand.getCustomName() == null ? "-" : stand.getCustomName().getString())
                .append(" small=").append(hasFlag(stand, ArmorStand.CLIENT_FLAG_SMALL))
                .append(" arms=").append(hasFlag(stand, ArmorStand.CLIENT_FLAG_SHOW_ARMS))
                .append(" baseplate=").append(!hasFlag(stand, ArmorStand.CLIENT_FLAG_NO_BASEPLATE))
                .append(" marker=").append(hasFlag(stand, ArmorStand.CLIENT_FLAG_MARKER))
                .append(" locked=").append(LOCKED.contains(stand.getUUID()));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HAND && slot != EquipmentSlot.MAINHAND
                    || slot.getType() == EquipmentSlot.Type.ANIMAL_ARMOR) {
                continue;
            }
            final ItemStack stack = stand.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                text.append('\n').append(slot.getName()).append('=')
                        .append(stack.getHoverName().getString());
            }
        }
        send(context, text.toString());
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context, int radius)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final List<ArmorStand> stands = nearby(player, radius);
        if (stands.isEmpty()) {
            send(context, "No armor stands within " + radius + " blocks");
            return 0;
        }
        final StringBuilder text = new StringBuilder("Armor stands within ")
                .append(radius).append(" blocks:");
        final int limit = Math.min(stands.size(), 20);
        for (int i = 0; i < limit; i++) {
            final ArmorStand stand = stands.get(i);
            final String name = stand.getCustomName() == null
                    ? "(unnamed)" : stand.getCustomName().getString();
            text.append('\n').append(i + 1).append(". ").append(name)
                    .append(" @ ").append(Math.round(stand.getX())).append(", ")
                    .append(Math.round(stand.getY())).append(", ")
                    .append(Math.round(stand.getZ()))
                    .append(" d=").append(String.format(Locale.ROOT, "%.1f",
                            Math.sqrt(stand.distanceToSqr(player))))
                    .append(LOCKED.contains(stand.getUUID()) ? " [locked]" : "");
        }
        if (stands.size() > limit) {
            text.append("\n... and ").append(stands.size() - limit).append(" more");
        }
        send(context, text.toString());
        return stands.size();
    }

    private static int spawn(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        spawn(player, player.getX(), player.getY(), player.getZ(), player.getYRot());
        send(context, "Spawned armor stand");
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        LOCKED.remove(stand.getUUID());
        stand.discard();
        send(context, "Removed armor stand");
        return 1;
    }

    private static int name(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        final String name = net.minecraft.commands.arguments.StringArgument.getString(context, "name");
        if (name.isBlank() || name.equals("-")) {
            stand.setCustomName(null);
            stand.setCustomNameVisible(false);
        } else {
            stand.setCustomName(Component.literal(name));
            stand.setCustomNameVisible(true);
        }
        send(context, "Armor stand name updated");
        return 1;
    }

    private static int pose(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return posePart(context, net.minecraft.commands.arguments.StringArgument.getString(context, "part"));
    }

    private static int posePart(CommandContext<CommandSourceStack> context, String part)
            throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        final Rotations rotation = new Rotations(
                (float) net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "x"),
                (float) net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "y"),
                (float) net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "z"));
        applyPose(stand, part, rotation);
        send(context, "Pose updated: " + part);
        return 1;
    }

    private static int lookPart(CommandContext<CommandSourceStack> context, String part)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ArmorStand stand = target(player);
        final Rotations rotation = new Rotations(player.getXRot(),
                wrap(player.getYRot() - stand.getYRot()), 0.0f);
        applyPose(stand, part, rotation);
        send(context, "Pose updated: " + part + " (following your view)");
        return 1;
    }

    private static void applyPose(ArmorStand stand, String part, Rotations rotation)
            throws CommandSyntaxException {
        switch (part.toLowerCase(Locale.ROOT)) {
            case "head" -> stand.setHeadPose(rotation);
            case "body" -> stand.setBodyPose(rotation);
            case "left_arm", "leftarm" -> stand.setLeftArmPose(rotation);
            case "right_arm", "rightarm" -> stand.setRightArmPose(rotation);
            case "left_leg", "leftleg" -> stand.setLeftLegPose(rotation);
            case "right_leg", "rightleg" -> stand.setRightLegPose(rotation);
            default -> throw BAD_PART.create();
        }
    }

    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        target(CommandSupport.player(context)).setArmorStandPose(ArmorStand.ArmorStandPose.DEFAULT);
        send(context, "Armor stand pose reset");
        return 1;
    }

    private static int mirror(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        stand.setArmorStandPose(mirrorPose(stand.getArmorStandPose()));
        send(context, "Mirrored armor stand pose");
        return 1;
    }

    static ArmorStand.ArmorStandPose mirrorPose(ArmorStand.ArmorStandPose pose) {
        return new ArmorStand.ArmorStandPose(
                mirrorRotations(pose.head()),
                mirrorRotations(pose.body()),
                mirrorRotations(pose.rightArm()),
                mirrorRotations(pose.leftArm()),
                mirrorRotations(pose.rightLeg()),
                mirrorRotations(pose.leftLeg()));
    }

    static Rotations mirrorRotations(Rotations rotation) {
        return new Rotations(rotation.x(), wrap(-rotation.y()), wrap(-rotation.z()));
    }

    private static float wrap(float degrees) {
        float wrapped = degrees % 360.0f;
        if (wrapped >= 180.0f) {
            wrapped -= 360.0f;
        } else if (wrapped < -180.0f) {
            wrapped += 360.0f;
        }
        return wrapped;
    }

    private static int item(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ArmorStand stand = target(player);
        final EquipmentSlot slot = slot(net.minecraft.commands.arguments.StringArgument.getString(context, "slot"));
        stand.setItemSlot(slot, player.getMainHandItem().copy());
        send(context, "Set " + slot.getName() + " from held item");
        return 1;
    }

    private static int equipHeld(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ArmorStand stand = target(player);
        final EquipmentSlot slot = slot(net.minecraft.commands.arguments.StringArgument.getString(context, "slot"));
        stand.setItemSlot(slot, player.getMainHandItem().copy());
        send(context, "Equipped " + slot.getName() + " from held item");
        return 1;
    }

    private static int equipItem(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        final EquipmentSlot slot = slot(net.minecraft.commands.arguments.StringArgument.getString(context, "slot"));
        final ItemInput input = ItemArgument.getItem(context, "item");
        final ItemStack stack = input.createItemStack(1);
        stand.setItemSlot(slot, stack);
        send(context, "Equipped " + slot.getName() + ": " + stack.getHoverName().getString());
        return 1;
    }

    private static int flag(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        final String flag = net.minecraft.commands.arguments.StringArgument.getString(context, "flag").toLowerCase(Locale.ROOT);
        final boolean value = net.minecraft.commands.arguments.BooleanArgument.getBool(context, "value");
        switch (flag) {
            case "invulnerable" -> stand.setPermanentlyInvulnerable(value);
            case "gravity" -> stand.setNoGravity(!value);
            case "visible" -> stand.setInvisible(!value);
            case "small" -> setFlag(stand, ArmorStand.CLIENT_FLAG_SMALL, value);
            case "arms" -> setFlag(stand, ArmorStand.CLIENT_FLAG_SHOW_ARMS, value);
            case "baseplate" -> setFlag(stand, ArmorStand.CLIENT_FLAG_NO_BASEPLATE, !value);
            case "marker" -> setFlag(stand, ArmorStand.CLIENT_FLAG_MARKER, value);
            default -> throw new SimpleCommandExceptionType(
                    Component.literal("Unknown armor stand flag: " + flag)).create();
        }
        send(context, "Armor stand " + flag + " = " + value);
        return 1;
    }

    private static int copy(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        CLIPBOARD.put(CommandSupport.player(context).getUUID(), StandData.of(stand));
        send(context, "Copied armor stand");
        return 1;
    }

    private static int paste(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final StandData data = CLIPBOARD.get(player.getUUID());
        if (data == null) {
            throw new SimpleCommandExceptionType(Component.literal(
                    "No copied armor stand; use /ast copy first")).create();
        }
        final ArmorStand stand = spawn(player, player.getX(), player.getY(), player.getZ(),
                data.yaw());
        data.apply(stand);
        send(context, "Pasted armor stand");
        return 1;
    }

    private static int savePreset(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final String name = presetName(context);
        final ArmorStand stand = target(player);
        PRESETS.computeIfAbsent(player.getUUID(), ignored -> new ConcurrentHashMap<>())
                .put(name, StandData.of(stand));
        send(context, "Saved armor stand preset '" + name + "'");
        return 1;
    }

    private static int loadPreset(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final String name = presetName(context);
        final Map<String, StandData> presets = PRESETS.get(player.getUUID());
        final StandData data = presets == null ? null : presets.get(name);
        if (data == null) {
            throw NO_PRESET.create();
        }
        final ArmorStand stand = spawn(player, player.getX(), player.getY(), player.getZ(),
                data.yaw());
        data.apply(stand);
        send(context, "Loaded armor stand preset '" + name + "'");
        return 1;
    }

    private static int deletePreset(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final String name = presetName(context);
        final Map<String, StandData> presets = PRESETS.get(player.getUUID());
        if (presets == null || presets.remove(name) == null) {
            throw NO_PRESET.create();
        }
        send(context, "Deleted armor stand preset '" + name + "'");
        return 1;
    }

    private static int listPresets(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Map<String, StandData> presets = PRESETS.get(player.getUUID());
        if (presets == null || presets.isEmpty()) {
            Messages.send(player, Messages.info("No saved armor stand presets"));
            return 0;
        }
        final List<String> names = new ArrayList<>(presets.keySet());
        names.sort(String::compareTo);
        Messages.send(player, Messages.info("Armor stand presets: "
                + String.join(", ", names)));
        return names.size();
    }

    private static String presetName(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final String name = net.minecraft.commands.arguments.StringArgument.getString(context, "name")
                .trim().toLowerCase(Locale.ROOT);
        if (!name.matches("[a-z0-9_.-]{1,32}")) {
            throw BAD_PRESET_NAME.create();
        }
        return name;
    }

    private static int ride(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ArmorStand stand = target(player);
        if (player.getVehicle() == stand) {
            player.stopRiding();
            send(context, "Stopped riding armor stand");
            return 1;
        }
        if (!player.startRiding(stand, true, true)) {
            send(context, "Could not ride that armor stand");
            return 0;
        }
        send(context, "Riding armor stand");
        return 1;
    }

    private static int dismount(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        if (!player.isPassenger()) {
            send(context, "You are not riding anything");
            return 0;
        }
        player.stopRiding();
        send(context, "Dismounted");
        return 1;
    }

    private static int lock(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        stand.setPermanentlyInvulnerable(true);
        stand.setNoGravity(true);
        LOCKED.add(stand.getUUID());
        send(context, "Locked armor stand");
        return 1;
    }

    private static int unlock(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        stand.setPermanentlyInvulnerable(false);
        stand.setNoGravity(false);
        LOCKED.remove(stand.getUUID());
        send(context, "Unlocked armor stand");
        return 1;
    }

    private static int move(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        stand.teleportTo(stand.getX() + net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "x"),
                stand.getY() + net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "y"),
                stand.getZ() + net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "z"));
        send(context, "Moved armor stand");
        return 1;
    }

    private static int tphere(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ArmorStand stand = target(player);
        stand.teleportTo(player.getX(), player.getY(), player.getZ());
        send(context, "Teleported armor stand");
        return 1;
    }

    private static int rotate(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        final float yaw = (float) net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "yaw");
        stand.setYRot(yaw);
        stand.setYHeadRot(yaw);
        send(context, "Rotated armor stand to " + yaw);
        return 1;
    }

    private static ArmorStand spawn(ServerPlayer player, double x, double y, double z, float yaw) {
        final ServerLevel level = player.level();
        final ArmorStand stand = new ArmorStand(level, x, y, z);
        stand.setYRot(yaw);
        stand.setYHeadRot(yaw);
        level.addFreshEntity(stand);
        return stand;
    }

    private static List<ArmorStand> nearby(ServerPlayer player, double radius) {
        final List<ArmorStand> stands = new ArrayList<>(player.level().getEntitiesOfClass(
                ArmorStand.class, player.getBoundingBox().inflate(radius),
                stand -> stand.isAlive() && !stand.isRemoved()));
        stands.sort(Comparator.comparingDouble(stand -> stand.distanceToSqr(player)));
        return stands;
    }

    private static ArmorStand target(ServerPlayer player) throws CommandSyntaxException {
        final List<ArmorStand> stands = nearby(player, 8.0);
        if (stands.isEmpty()) {
            throw NO_STAND.create();
        }
        return stands.getFirst();
    }

    private static EquipmentSlot slot(String name) throws CommandSyntaxException {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "head" -> EquipmentSlot.HEAD;
            case "chest" -> EquipmentSlot.CHEST;
            case "legs" -> EquipmentSlot.LEGS;
            case "feet" -> EquipmentSlot.FEET;
            case "mainhand", "main" -> EquipmentSlot.MAINHAND;
            case "offhand", "off" -> EquipmentSlot.OFFHAND;
            default -> throw BAD_SLOT.create();
        };
    }

    private static boolean hasFlag(ArmorStand stand, int bit) {
        return (stand.getEntityData().get(ArmorStand.DATA_CLIENT_FLAGS) & bit) != 0;
    }

    private static void setFlag(ArmorStand stand, int bit, boolean value) {
        byte flags = stand.getEntityData().get(ArmorStand.DATA_CLIENT_FLAGS);
        flags = (byte) (value ? flags | bit : flags & ~bit);
        stand.getEntityData().set(ArmorStand.DATA_CLIENT_FLAGS, flags);
    }

    private static void send(CommandContext<CommandSourceStack> context, String message) {
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, Messages.success(message));
        } else {
            context.getSource().sendSuccess(() -> Component.literal(message), false);
        }
    }

    private record StandData(ArmorStand.ArmorStandPose pose,
                             Map<EquipmentSlot, ItemStack> equipment,
                             boolean invulnerable, boolean noGravity, boolean invisible,
                             byte clientFlags, Component customName, float yaw) {
        static StandData of(ArmorStand stand) {
            final Map<EquipmentSlot, ItemStack> equipment = new EnumMap<>(EquipmentSlot.class);
            for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND,
                    EquipmentSlot.OFFHAND)) {
                equipment.put(slot, stand.getItemBySlot(slot).copy());
            }
            return new StandData(stand.getArmorStandPose(), equipment,
                    stand.isPermanentlyInvulnerable(), stand.isNoGravity(),
                    stand.isInvisible(), stand.getEntityData().get(ArmorStand.DATA_CLIENT_FLAGS),
                    stand.getCustomName(), stand.getYRot());
        }

        void apply(ArmorStand stand) {
            stand.setArmorStandPose(pose);
            equipment.forEach((slot, stack) -> stand.setItemSlot(slot, stack.copy()));
            stand.setPermanentlyInvulnerable(invulnerable);
            stand.setNoGravity(noGravity);
            stand.setInvisible(invisible);
            stand.getEntityData().set(ArmorStand.DATA_CLIENT_FLAGS, clientFlags);
            stand.setCustomName(customName);
            stand.setCustomNameVisible(customName != null);
            stand.setYRot(yaw);
            stand.setYHeadRot(yaw);
        }
    }
}

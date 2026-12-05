package io.mikaple.crythst.creative.ast;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Rotations;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private static final Map<UUID, StandData> CLIPBOARD = new ConcurrentHashMap<>();

    private AstCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        final var root = Commands.literal("ast")
                .requires(source -> CreativePermissions.allowed(source, CreativePermissions.AST))
                .executes(AstCommands::help)
                .then(Commands.literal("help").executes(AstCommands::help))
                .then(Commands.literal("info")
                        .executes(AstCommands::info))
                .then(Commands.literal("spawn")
                        .executes(AstCommands::spawn))
                .then(Commands.literal("remove")
                        .executes(AstCommands::remove))
                .then(Commands.literal("delete").executes(AstCommands::remove))
                .then(Commands.literal("del").executes(AstCommands::remove))
                .then(Commands.literal("name")
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(AstCommands::name)))
                .then(Commands.literal("pose")
                        .then(Commands.argument("part", StringArgumentType.word())
                                .then(Commands.argument("x", DoubleArgumentType.doubleArg())
                                        .then(Commands.argument("y", DoubleArgumentType.doubleArg())
                                                .then(Commands.argument("z", DoubleArgumentType.doubleArg())
                                                        .executes(AstCommands::pose))))))
                .then(Commands.literal("reset").executes(AstCommands::reset))
                .then(Commands.literal("item")
                        .then(Commands.argument("slot", StringArgumentType.word())
                                .executes(AstCommands::item)))
                .then(Commands.literal("flag")
                        .then(Commands.argument("flag", StringArgumentType.word())
                                .then(Commands.argument("value", BoolArgumentType.bool())
                                        .executes(AstCommands::flag))))
                .then(Commands.literal("copy").executes(AstCommands::copy))
                .then(Commands.literal("paste").executes(AstCommands::paste))
                .then(Commands.literal("move")
                        .then(Commands.argument("x", DoubleArgumentType.doubleArg())
                                .then(Commands.argument("y", DoubleArgumentType.doubleArg())
                                        .then(Commands.argument("z", DoubleArgumentType.doubleArg())
                                                .executes(AstCommands::move)))))
                .then(Commands.literal("tphere").executes(AstCommands::tphere))
                .then(Commands.literal("rotate")
                        .then(Commands.argument("yaw", DoubleArgumentType.doubleArg())
                                .executes(AstCommands::rotate)));

        final var node = dispatcher.register(root);
        for (String alias : List.of("armorstand", "armorstandtools", "as")) {
            dispatcher.register(Commands.literal(alias)
                    .requires(source -> CreativePermissions.allowed(source,
                            CreativePermissions.AST))
                    .redirect(node));
        }
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        send(context, """
                /ast spawn | remove | info
                /ast name <name>
                /ast pose <head|body|left_arm|right_arm|left_leg|right_leg> <x> <y> <z>
                /ast reset
                /ast item <head|chest|legs|feet|mainhand|offhand>
                /ast flag <invulnerable|gravity|visible|small|arms|baseplate|marker> <true|false>
                /ast copy | paste
                /ast move <x> <y> <z> | tphere | rotate <yaw>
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
                .append(" marker=").append(hasFlag(stand, ArmorStand.CLIENT_FLAG_MARKER));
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

    private static int spawn(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        spawn(player, player.getX(), player.getY(), player.getZ(), player.getYRot());
        send(context, "Spawned armor stand");
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        stand.discard();
        send(context, "Removed armor stand");
        return 1;
    }

    private static int name(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        final String name = StringArgumentType.getString(context, "name");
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
        final ArmorStand stand = target(CommandSupport.player(context));
        final String part = StringArgumentType.getString(context, "part").toLowerCase(Locale.ROOT);
        final Rotations rotation = new Rotations(
                (float) DoubleArgumentType.getDouble(context, "x"),
                (float) DoubleArgumentType.getDouble(context, "y"),
                (float) DoubleArgumentType.getDouble(context, "z"));
        switch (part) {
            case "head" -> stand.setHeadPose(rotation);
            case "body" -> stand.setBodyPose(rotation);
            case "left_arm", "leftarm" -> stand.setLeftArmPose(rotation);
            case "right_arm", "rightarm" -> stand.setRightArmPose(rotation);
            case "left_leg", "leftleg" -> stand.setLeftLegPose(rotation);
            case "right_leg", "rightleg" -> stand.setRightLegPose(rotation);
            default -> throw BAD_PART.create();
        }
        send(context, "Pose updated: " + part);
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        target(CommandSupport.player(context)).setArmorStandPose(ArmorStand.ArmorStandPose.DEFAULT);
        send(context, "Armor stand pose reset");
        return 1;
    }

    private static int item(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ArmorStand stand = target(player);
        final EquipmentSlot slot = slot(StringArgumentType.getString(context, "slot"));
        stand.setItemSlot(slot, player.getMainHandItem().copy());
        send(context, "Set " + slot.getName() + " from held item");
        return 1;
    }

    private static int flag(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        final String flag = StringArgumentType.getString(context, "flag").toLowerCase(Locale.ROOT);
        final boolean value = BoolArgumentType.getBool(context, "value");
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

    private static int move(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ArmorStand stand = target(CommandSupport.player(context));
        stand.teleportTo(stand.getX() + DoubleArgumentType.getDouble(context, "x"),
                stand.getY() + DoubleArgumentType.getDouble(context, "y"),
                stand.getZ() + DoubleArgumentType.getDouble(context, "z"));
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
        final float yaw = (float) DoubleArgumentType.getDouble(context, "yaw");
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

    private static ArmorStand target(ServerPlayer player) throws CommandSyntaxException {
        final List<ArmorStand> stands = new ArrayList<>(player.level().getEntitiesOfClass(
                ArmorStand.class, player.getBoundingBox().inflate(8.0),
                stand -> stand.isAlive() && !stand.isRemoved()));
        if (stands.isEmpty()) {
            throw NO_STAND.create();
        }
        stands.sort(Comparator.comparingDouble(stand -> stand.distanceToSqr(player)));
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
            equipment.forEach(stand::setItemSlot);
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

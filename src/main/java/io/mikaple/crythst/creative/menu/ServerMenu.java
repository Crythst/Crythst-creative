package io.mikaple.crythst.creative.menu;

import io.mikaple.crythst.creative.core.display.LegacyText;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.essential.EssentialRuntime;
import io.mikaple.crythst.creative.essential.EssentialStore;
import io.mikaple.crythst.creative.essential.PlayerEntityCollision;
import io.mikaple.crythst.creative.essential.UtilityCommandGate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.GameType;

import java.util.List;

/** Read-only server-side chest menu with the server's own compact layout. */
final class ServerMenu extends ChestMenu {
    static final int SIZE = 45;

    ServerMenu(int containerId, Inventory inventory, ServerPlayer viewer) {
        super(MenuType.GENERIC_9x5, containerId, inventory, build(viewer), 5);
    }

    private static SimpleContainer build(ServerPlayer player) {
        final SimpleContainer container = new SimpleContainer(SIZE);
        for (int i = 0; i < SIZE; i++) {
            container.setItem(i, filler());
        }
        container.setItem(4, item(Items.NETHER_STAR, "&b&l✦ Crythst 快捷菜单 ✦",
                "&7点击下方按钮快速操作", "&8菜单会自动关闭"));
        container.setItem(10, item(Items.GRASS_BLOCK, "&a创造模式",
                "&7切换到创造模式"));
        container.setItem(12, item(Items.ENDER_EYE, "&d旁观模式",
                "&7切换到旁观模式"));
        container.setItem(14, item(Items.FEATHER, "&f飞行开关",
                "&7当前：" + (player.getAbilities().mayfly ? "&a开启" : "&c关闭"),
                "&7点击切换个人飞行"));
        container.setItem(16, item(Items.SLIME_BALL, "&e实体碰撞",
                "&7当前：" + (PlayerEntityCollision.enabled(player) ? "&a开启" : "&c关闭"),
                "&7点击切换玩家与实体碰撞"));
        container.setItem(19, item(Items.ENDER_PEARL, "&d传送开关",
                "&7当前：" + (EssentialStore.tpAllowed(player.getUUID().toString())
                        ? "&a允许 /tp" : "&c禁止 /tp"),
                "&7点击切换他人能否 /tp 到你"));
        container.setItem(21, item(Items.TOTEM_OF_UNDYING, "&6上帝模式",
                "&7当前：" + (EssentialRuntime.isGod(player) ? "&a开启" : "&c关闭"),
                "&7点击切换无敌状态"));
        container.setItem(23, item(Items.RECOVERY_COMPASS, "&b返回上一位置",
                "&7回到上一个传送点或死亡点"));
        container.setItem(25, item(Items.COMPASS, "&b回到出生点",
                "&7传送到世界出生点"));
        container.setItem(28, item(Items.SUNFLOWER, "&e白天",
                "&7将时间设置为白天"));
        container.setItem(30, item(Items.CLOCK, "&9夜晚",
                "&7将时间设置为夜晚"));
        container.setItem(32, item(Items.BUCKET, "&f晴天",
                "&7停止降雨"));
        container.setItem(34, item(Items.WATER_BUCKET, "&b降雨",
                "&7开始降雨"));
        container.setItem(37, item(Items.BOOK, "&a我的家",
                "&7传送到你的默认家"));
        container.setItem(39, item(Items.MAP, "&a地皮列表",
                "&7查看你拥有的地皮"));
        container.setItem(41, item(Items.PLAYER_HEAD, "&d附近玩家",
                "&7查看附近在线玩家"));
        container.setItem(43, item(Items.BARRIER, "&c关闭菜单",
                "&7关闭当前界面"));
        return container;
    }

    private static ItemStack filler() {
        final ItemStack stack = new ItemStack(Items.STAINED_GLASS_PANE.gray());
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
        return stack;
    }

    private static ItemStack item(Item item, String name, String... lore) {
        final ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, LegacyText.parse(name).plainCopy());
        if (lore.length > 0) {
            stack.set(DataComponents.LORE, new ItemLore(
                    java.util.Arrays.stream(lore).map(LegacyText::parse).toList()));
        }
        return stack;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return false;
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player player) {
        // The menu is read-only. Handle functional slots without calling super,
        // so no item can be taken, moved or duplicated through the GUI.
        if (slotId >= 0 && slotId < SIZE && player instanceof ServerPlayer serverPlayer) {
            handle(serverPlayer, slotId);
        }
    }

    private static void handle(ServerPlayer player, int slot) {
        switch (slot) {
            case 10 -> {
                if (!CreativePermissions.allowed(player, CreativePermissions.GAMEMODE)) {
                    Messages.send(player, Messages.error("You do not have permission to change game mode"));
                } else {
                    player.setGameMode(GameType.CREATIVE);
                    Messages.send(player, Messages.success("Creative mode"));
                }
            }
            case 12 -> {
                if (!CreativePermissions.allowed(player, CreativePermissions.GAMEMODE)) {
                    Messages.send(player, Messages.error("You do not have permission to change game mode"));
                } else {
                    player.setGameMode(GameType.SPECTATOR);
                    Messages.send(player, Messages.info("Spectator mode"));
                }
            }
            case 14 -> {
                final var abilities = player.getAbilities();
                abilities.mayfly = !abilities.mayfly;
                abilities.flying = abilities.mayfly;
                player.onUpdateAbilities();
                Messages.send(player, abilities.mayfly
                        ? Messages.success("Flight enabled") : Messages.info("Flight disabled"));
            }
            case 16 -> {
                final boolean enabled = PlayerEntityCollision.toggle(player);
                Messages.send(player, enabled
                        ? Messages.success("Player-entity collision enabled")
                        : Messages.info("Player-entity collision disabled"));
            }
            case 19 -> {
                final boolean allowed = EssentialStore.toggleTp(player.getUUID().toString());
                Messages.send(player, allowed
                        ? Messages.success("Other players can now /tp to you")
                        : Messages.info("Other players can no longer /tp to you"));
            }
            case 21 -> {
                final boolean enabled = EssentialRuntime.toggleGod(player);
                Messages.send(player, enabled
                        ? Messages.success("God mode enabled")
                        : Messages.info("God mode disabled"));
            }
            case 23 -> UtilityCommandGate.performElevated(player, "back");
            case 25 -> UtilityCommandGate.performElevated(player, "spawn");
            case 28 -> UtilityCommandGate.performElevated(player, "time set day");
            case 30 -> UtilityCommandGate.performElevated(player, "time set night");
            case 32 -> UtilityCommandGate.performElevated(player, "weather clear");
            case 34 -> UtilityCommandGate.performElevated(player, "weather rain");
            case 37 -> UtilityCommandGate.performElevated(player, "home");
            case 39 -> UtilityCommandGate.performElevated(player, "plot list");
            case 41 -> UtilityCommandGate.performElevated(player, "near");
            case 43 -> {
            }
            default -> {
                return;
            }
        }
        player.closeContainer();
    }
}

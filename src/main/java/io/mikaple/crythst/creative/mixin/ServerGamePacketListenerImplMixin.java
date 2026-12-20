package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.auth.AuthConfigs;
import io.mikaple.crythst.creative.auth.AuthService;
import io.mikaple.crythst.creative.core.command.CommandGate;
import io.mikaple.crythst.creative.core.command.CommandSpamFilter;
import io.mikaple.crythst.creative.core.permission.NewPlayerCooldown;
import io.mikaple.crythst.creative.axiom.AxiomModule;
import io.mikaple.crythst.creative.axiom.AxiomNoClip;
import io.mikaple.crythst.creative.menu.MenuCommands;
import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotFlagRules;
import io.mikaple.crythst.creative.plot.PlotPermissions;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets Axiom's no-clip capability move through blocks.
 *
 * <p>Vanilla's server movement handler teleports a player back when the new
 * position collides with blocks, which makes client-side no-clip unusable.
 * AxiomPaper handles this through {@code PlayerFailMoveEvent}; Fabric has no
 * equivalent event, so the movement checks are skipped for an active Axiom
 * player who is flying, matching the Paper plugin's bypass condition.</p>
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "shouldCheckPlayerMovement", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$allowAxiomNoClipSpeed(boolean fallFlying,
                                                      CallbackInfoReturnable<Boolean> callback) {
        if (axiomNoClip(player)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "isEntityCollidingWithAnythingNew", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$allowAxiomNoClipCollision(LevelReader level, Entity entity,
                                                           AABB box, double x, double y,
                                                           double z,
                                                           CallbackInfoReturnable<Boolean> callback) {
        if (entity instanceof ServerPlayer serverPlayer && axiomNoClip(serverPlayer)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "performUnsignedChatCommand", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$interceptUnsignedCommand(String command,
                                                           CallbackInfo callback) {
        CommandSpamFilter.recordCommand(command);
        if (player != null && CommandGate.intercept(
                player.level().getServer().getCommands(),
                player.createCommandSourceStack(), command)) {
            callback.cancel();
        }
    }

    @Inject(method = "performSignedChatCommand", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$interceptSignedCommand(
            net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket packet,
            net.minecraft.network.chat.LastSeenMessages lastSeen,
            CallbackInfo callback) {
        CommandSpamFilter.recordCommand(packet.command());
        if (player != null && CommandGate.intercept(
                player.level().getServer().getCommands(),
                player.createCommandSourceStack(), packet.command())) {
            callback.cancel();
        }
    }

    @Inject(method = "detectCommandRateSpam", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$onlyChatCommandsTriggerSpamKick(
            CallbackInfo callback) {
        if (!CommandSpamFilter.consumeShouldCheck()) {
            callback.cancel();
        }
    }

    @Inject(method = "handleMovePlayer", at = @At("HEAD"))
    private void crythstCreative$syncAxiomNoClip(
            net.minecraft.network.protocol.game.ServerboundMovePlayerPacket packet,
            CallbackInfo callback) {
        if (player != null) {
            player.noPhysics = player.isSpectator() || axiomNoClip(player);
        }
    }

    @Inject(method = "handleMovePlayer", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedMove(
            net.minecraft.network.protocol.game.ServerboundMovePlayerPacket packet,
            CallbackInfo callback) {
        if (player != null && !AuthService.isAuthenticated(player)
                && !AuthConfigs.get().allowMovement) {
            callback.cancel();
        }
    }

    @Inject(method = "handleMoveVehicle", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedVehicle(
            net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket packet,
            CallbackInfo callback) {
        if (player != null && !AuthService.isAuthenticated(player)
                && !AuthConfigs.get().allowMovement) {
            callback.cancel();
        }
    }

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$openMenuOnShiftF(
            net.minecraft.network.protocol.game.ServerboundPlayerActionPacket packet,
            CallbackInfo callback) {
        if (player != null && AuthService.isAuthenticated(player)
                && player.isShiftKeyDown()
                && packet.getAction()
                == net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND) {
            MenuCommands.open(player);
            callback.cancel();
        }
    }

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedAction(
            net.minecraft.network.protocol.game.ServerboundPlayerActionPacket packet,
            CallbackInfo callback) {
        if (player == null) {
            return;
        }
        if (!AuthService.isAuthenticated(player)) {
            callback.cancel();
            return;
        }
        if (NewPlayerCooldown.restricted(player) && blocksInOverworldCooldown(packet.getAction())) {
            resyncBlocks(packet.getSequence(), packet.getPos());
            callback.cancel();
        }
    }

    /**
     * Rejected client actions were predicted locally. Acknowledge the sequence
     * and send the authoritative block state back so the client does not keep
     * a ghost block.
     */
    private void resyncBlocks(int sequence, BlockPos... positions) {
        final ServerPlayer target = player;
        if (target == null) {
            return;
        }
        final ServerLevel level = target.level();
        final Runnable task = () -> {
            if (target.connection == null) {
                return;
            }
            if (sequence >= 0) {
                target.connection.ackBlockChangesUpTo(sequence);
            }
            for (BlockPos pos : positions) {
                if (pos != null) {
                    target.connection.send(new ClientboundBlockUpdatePacket(level, pos));
                }
            }
        };
        final var server = level.getServer();
        if (server != null && !server.isSameThread()) {
            server.execute(task);
        } else {
            task.run();
        }
    }

    private static boolean blocksInOverworldCooldown(
            net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action action) {
        return action == net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK
                || action == net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK
                || action == net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK
                || action == net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.CHANGE_DESTROY_DIRECTION
                || action == net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.STAB;
    }

    @Inject(method = "handleUseItemOn", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedUseOn(
            net.minecraft.network.protocol.game.ServerboundUseItemOnPacket packet,
            CallbackInfo callback) {
        if (player != null && (!AuthService.isAuthenticated(player)
                || NewPlayerCooldown.restricted(player))) {
            if (NewPlayerCooldown.restricted(player)) {
                final BlockHitResult hit = packet.hitResult();
                final BlockPos clicked = hit.getBlockPos();
                resyncBlocks(packet.sequence(), clicked, clicked.relative(hit.getDirection()));
            }
            callback.cancel();
        }
    }

    @Inject(method = "handleUseItem", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedUse(
            net.minecraft.network.protocol.game.ServerboundUseItemPacket packet,
            CallbackInfo callback) {
        if (player != null && (!AuthService.isAuthenticated(player)
                || NewPlayerCooldown.restricted(player))) {
            if (NewPlayerCooldown.restricted(player)) {
                resyncBlocks(packet.sequence());
            }
            callback.cancel();
        }
    }

    @Inject(method = "handleInteract", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedInteract(
            net.minecraft.network.protocol.game.ServerboundInteractPacket packet,
            CallbackInfo callback) {
        if (player != null && (!AuthService.isAuthenticated(player)
                || NewPlayerCooldown.restricted(player))) {
            callback.cancel();
        }
    }

    @Inject(method = "handleContainerClick", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedContainerClick(
            net.minecraft.network.protocol.game.ServerboundContainerClickPacket packet,
            CallbackInfo callback) {
        if (player != null && !AuthService.isAuthenticated(player)
                && AuthConfigs.get().protectInventoryBeforeLogin) {
            callback.cancel();
        }
    }

    @Inject(method = "handleContainerButtonClick", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedContainerButton(
            net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket packet,
            CallbackInfo callback) {
        if (player != null && !AuthService.isAuthenticated(player)
                && AuthConfigs.get().protectInventoryBeforeLogin) {
            callback.cancel();
        }
    }

    @Inject(method = "handlePlaceRecipe", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedRecipe(
            net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket packet,
            CallbackInfo callback) {
        if (player != null && !AuthService.isAuthenticated(player)
                && AuthConfigs.get().protectInventoryBeforeLogin) {
            callback.cancel();
        }
    }

    @Inject(method = "handleSetCarriedItem", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedHotbar(
            net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket packet,
            CallbackInfo callback) {
        if (player != null && !AuthService.isAuthenticated(player)
                && AuthConfigs.get().protectInventoryBeforeLogin) {
            callback.cancel();
        }
    }

    @Inject(method = "handleEditBook", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedBook(
            net.minecraft.network.protocol.game.ServerboundEditBookPacket packet,
            CallbackInfo callback) {
        if (player != null && !AuthService.isAuthenticated(player)
                && AuthConfigs.get().protectInventoryBeforeLogin) {
            callback.cancel();
        }
    }

    @Inject(method = "handleSignUpdate", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedSign(
            net.minecraft.network.protocol.game.ServerboundSignUpdatePacket packet,
            CallbackInfo callback) {
        if (player != null && !AuthService.isAuthenticated(player)
                && AuthConfigs.get().protectInventoryBeforeLogin) {
            callback.cancel();
        }
    }

    @Inject(method = "handleRenameItem", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedRename(
            net.minecraft.network.protocol.game.ServerboundRenameItemPacket packet,
            CallbackInfo callback) {
        if (player != null && !AuthService.isAuthenticated(player)
                && AuthConfigs.get().protectInventoryBeforeLogin) {
            callback.cancel();
        }
    }

    @Inject(method = "handleSetBeaconPacket", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedBeacon(
            net.minecraft.network.protocol.game.ServerboundSetBeaconPacket packet,
            CallbackInfo callback) {
        if (player != null && !AuthService.isAuthenticated(player)
                && AuthConfigs.get().protectInventoryBeforeLogin) {
            callback.cancel();
        }
    }

    @Inject(method = "handlePlayerCommand", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedPlayerCommand(
            net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket packet,
            CallbackInfo callback) {
        if (player != null && !AuthService.isAuthenticated(player)) {
            callback.cancel();
        }
    }

    @Inject(method = "handleClientCommand", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockUnauthenticatedClientCommand(
            net.minecraft.network.protocol.game.ServerboundClientCommandPacket packet,
            CallbackInfo callback) {
        if (player != null && !AuthService.isAuthenticated(player)) {
            callback.cancel();
        }
    }

    @Inject(method = "handleSetCreativeModeSlot", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$preventCreativeNbtCopy(ServerboundSetCreativeModeSlotPacket packet,
                                                       CallbackInfo callback) {
        final ServerPlayer serverPlayer = player;
        if (serverPlayer == null) {
            return;
        }
        if (!AuthService.isAuthenticated(serverPlayer)) {
            callback.cancel();
            return;
        }
        if (PlotPermissions.canBypass(serverPlayer)) {
            return;
        }
        final Plot plot = PlotFlagRules.at(serverPlayer.level(), serverPlayer.blockPosition());
        if (plot == null || PlotFlagRules.member(plot, serverPlayer)
                || !plot.booleanFlag("item.creative-copy.prevent")) {
            return;
        }
        final ItemStack stack = packet.itemStack();
        if (stack != null && !stack.getComponentsPatch().isEmpty()) {
            callback.cancel();
        }
    }

    private static boolean axiomNoClip(ServerPlayer player) {
        return AxiomNoClip.enabled(player);
    }
}

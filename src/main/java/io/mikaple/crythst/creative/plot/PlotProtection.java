package io.mikaple.crythst.creative.plot;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Enforces the core plot flags without a chunk generator.
 *
 * <p>Only claimed regions are affected. Everything else is untouched. The
 * checks are intentionally narrow and flag-driven; new flag enforcement should
 * extend this class rather than adding another event listener.</p>
 */
public final class PlotProtection {
    private PlotProtection() {
    }

    public static InteractionResult useBlock(Player player, Level level, InteractionHand hand,
                                             BlockHitResult hit) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        final Plot plot = PlotManager.get(serverPlayer.level())
                .at(hit.getBlockPos()).orElse(null);
        if (plot == null) {
            return InteractionResult.PASS;
        }
        if (plot.isDenied(serverPlayer.getUUID())) {
            return InteractionResult.FAIL;
        }
        if (plot.canBuild(serverPlayer.getUUID())) {
            return InteractionResult.PASS;
        }
        if (serverPlayer.getMainHandItem().getItem() instanceof BlockItem) {
            if (plot.booleanFlag("world.blocks.trusted_only")
                    || !plot.booleanFlag("world.blocks.place")) {
                return InteractionResult.FAIL;
            }
        }
        final BlockState state = serverPlayer.level().getBlockState(hit.getBlockPos());
        final boolean container = state.hasBlockEntity();
        final boolean allowed = container
                ? plot.booleanFlag("interaction.containers.open")
                : plot.booleanFlag("interaction.blocks.use");
        return allowed ? InteractionResult.PASS : InteractionResult.FAIL;
    }

    public static InteractionResult attackBlock(Player player, Level level, InteractionHand hand,
                                                BlockPos pos, net.minecraft.core.Direction direction) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        final Plot plot = PlotManager.get(serverPlayer.level()).at(pos).orElse(null);
        if (plot == null) {
            return InteractionResult.PASS;
        }
        if (plot.isDenied(serverPlayer.getUUID())) {
            return InteractionResult.FAIL;
        }
        if (!plot.booleanFlag("world.blocks.break")) {
            return InteractionResult.FAIL;
        }
        if (plot.booleanFlag("world.blocks.trusted_only")
                && !plot.canBuild(serverPlayer.getUUID())) {
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    public static boolean beforeBlockBreak(Level level, Player player, BlockPos pos,
                                           BlockState state,
                                           @org.jetbrains.annotations.Nullable
                                           net.minecraft.world.level.block.entity.BlockEntity blockEntity) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return true;
        }
        final Plot plot = PlotManager.get(serverPlayer.level()).at(pos).orElse(null);
        if (plot == null) {
            return true;
        }
        if (plot.isDenied(serverPlayer.getUUID())) {
            return false;
        }
        if (!plot.booleanFlag("world.blocks.break")) {
            return false;
        }
        return !plot.booleanFlag("world.blocks.trusted_only")
                || plot.canBuild(serverPlayer.getUUID());
    }

    public static InteractionResult attackEntity(Player player, Level level, InteractionHand hand,
                                                 Entity entity, EntityHitResult hitResult) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        if (!(entity instanceof Player target)) {
            return InteractionResult.PASS;
        }
        final Plot plot = PlotManager.get(serverPlayer.level())
                .at(target.blockPosition()).orElse(null);
        if (plot == null) {
            return InteractionResult.PASS;
        }
        if (plot.isDenied(serverPlayer.getUUID())) {
            return InteractionResult.FAIL;
        }
        return plot.booleanFlag("damage.players.pvp")
                ? InteractionResult.PASS : InteractionResult.FAIL;
    }

    public static void register() {
        UseBlockCallback.EVENT.register(PlotProtection::useBlock);
        AttackBlockCallback.EVENT.register(PlotProtection::attackBlock);
        AttackEntityCallback.EVENT.register(PlotProtection::attackEntity);
        PlayerBlockBreakEvents.BEFORE.register(PlotProtection::beforeBlockBreak);
    }
}

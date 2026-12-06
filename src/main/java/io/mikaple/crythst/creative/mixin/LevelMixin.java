package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.HeadlessPistonBoundary;
import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotFlagRules;
import io.mikaple.crythst.creative.plot.PlotInfrastructureGuard;
import io.mikaple.crythst.creative.plot.PlotManager;
import io.mikaple.crythst.creative.plot.PlotPermissions;
import io.mikaple.crythst.creative.plot.PlotWorld;
import io.mikaple.crythst.creative.plot.PlotPrecipitationGuard;
import io.mikaple.crythst.creative.plot.PlotWriteGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stops non-command block removal on plot roads and boundary walls.
 *
 * <p>Mobs, explosions, fire and unauthorised players all funnel through
 * {@link Level#setBlock}. Command edits set a thread-local bypass so admins can
 * still modify plot infrastructure.</p>
 */
@Mixin(Level.class)
public abstract class LevelMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD"), cancellable = true)
    private void crythstCreative$protectPlotInfrastructure(BlockPos pos, BlockState state,
                                                           int flags, int recursion,
                                                           CallbackInfoReturnable<Boolean> callback) {
        final Level level = (Level) (Object) this;
        if (level.isClientSide() || PlotInfrastructureGuard.isBypassed()) {
            return;
        }
        // Vanilla precipitation places snow layers and freezes water; the
        // guard lets plot flags stop that without blocking player placement.
        if (PlotPrecipitationGuard.blocks(level, pos, state)) {
            callback.setReturnValue(false);
            return;
        }
        // Ignition only covers newly created fire blocks, so existing fire can
        // still update its age/extinguish state.
        if (state.getBlock() instanceof BaseFireBlock
                && !(level.getBlockState(pos).getBlock() instanceof BaseFireBlock)
                && PlotFlagRules.disabled(level, pos, "world.fire.ignite.allow")) {
            callback.setReturnValue(false);
            return;
        }
        if (state.getBlock() instanceof net.minecraft.world.level.block.NetherPortalBlock
                && !(level.getBlockState(pos).getBlock()
                instanceof net.minecraft.world.level.block.NetherPortalBlock)
                && PlotFlagRules.disabled(level, pos, "world.portal.create.deny")) {
            callback.setReturnValue(false);
            return;
        }
        // Growth features (trees, mushrooms, bonemeal) may only write inside
        // the plot they started in, matching PlotSquared's StructureGrowEvent.
        if (PlotWriteGuard.shouldBlock(level, pos)) {
            callback.setReturnValue(false);
            return;
        }
        if (PlotWorld.isInfrastructure(level, pos)
                && !(level instanceof ServerLevel server
                && HeadlessPistonBoundary.allows(server, pos))) {
            callback.setReturnValue(false);
        }
    }

    /**
     * Mirrors PlotSquared's {@code EntityChangeBlockEvent} checks for
     * block-destruction paths that do not go through a player break event
     * (withers, ravagers, other mob abilities).
     */
    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z",
            at = @At("HEAD"), cancellable = true)
    private void crythstCreative$guardEntityBlockDestruction(BlockPos pos, boolean drop,
                                                             Entity entity, int recursion,
                                                             CallbackInfoReturnable<Boolean> callback) {
        final Level level = (Level) (Object) this;
        if (level.isClientSide() || !(level instanceof ServerLevel server)
                || !PlotWorld.isPlotWorld(server)
                || PlotInfrastructureGuard.isBypassed()) {
            return;
        }
        if (HeadlessPistonBoundary.allows(server, pos)) {
            return;
        }
        final Plot target = PlotManager.get(server).at(pos).orElse(null);
        if (entity == null) {
            return; // system/explosion paths are handled by their own guards
        }
        if (entity instanceof ServerPlayer player) {
            if (PlotPermissions.canBypass(player)) {
                return;
            }
            if (target == null || !PlotPermissions.canBuild(player, target)) {
                callback.setReturnValue(false);
            }
            return;
        }
        if (target == null) {
            callback.setReturnValue(false);
            return;
        }
        final Plot source = PlotManager.get(server).at(entity.blockPosition()).orElse(null);
        if (source == null || source.id() != target.id()) {
            callback.setReturnValue(false);
            return;
        }
        final String flag = entity instanceof Mob
                ? "build.mob.break.allow"
                : entity instanceof Projectile
                ? "build.projectile.change-block.allow"
                : "build.entity.change-block.allow";
        if (!target.booleanFlag(flag)) {
            callback.setReturnValue(false);
        }
    }
}

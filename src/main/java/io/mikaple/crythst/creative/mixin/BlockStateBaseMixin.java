package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotFlagRules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CoralBlock;
import net.minecraft.world.level.block.CoralFanBlock;
import net.minecraft.world.level.block.CoralPlantBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MyceliumBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SpreadingSnowyBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Routes the scheduled and random block ticks that PlotSquared exposes as
 * world flags (growth, decay, fire, physics, drying, oxidation, snow/ice).
 *
 * <p>The tick is cancelled before the block implementation runs, so no state
 * changes are produced. Blocks without a matching flag keep vanilla
 * behaviour.</p>
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBaseMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$guardRandomTick(ServerLevel level, BlockPos pos,
                                                 RandomSource random, CallbackInfo callback) {
        final String flag = flagFor(((BlockBehaviour.BlockStateBase) (Object) this).getBlock());
        if (flag != null && PlotFlagRules.disabled(level, pos, flag)) {
            callback.cancel();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$guardScheduledTick(ServerLevel level, BlockPos pos,
                                                    RandomSource random, CallbackInfo callback) {
        final String flag = flagFor(((BlockBehaviour.BlockStateBase) (Object) this).getBlock());
        if (flag != null && PlotFlagRules.disabled(level, pos, flag)) {
            callback.cancel();
        }
    }

    private static String flagFor(Block block) {
        if (block instanceof FireBlock) {
            return "world.fire.burn.allow";
        }
        if (block instanceof FallingBlock) {
            return "world.physics.allow";
        }
        if (block instanceof FarmlandBlock) {
            return "world.soil.dry.allow";
        }
        if (block instanceof CoralBlock || block instanceof CoralPlantBlock
                || block instanceof CoralFanBlock) {
            return "world.coral.dry.allow";
        }
        if (block instanceof WeatheringCopper) {
            return "world.copper.oxidize.allow";
        }
        if (block instanceof SnowLayerBlock) {
            return "world.snow.melt.allow";
        }
        if (block instanceof IceBlock) {
            return "world.ice.melt.allow";
        }
        if (block instanceof LeavesBlock) {
            return "world.decay.leaf.allow";
        }
        if (block instanceof VineBlock) {
            return "world.growth.vine.allow";
        }
        if (block instanceof KelpBlock) {
            return "world.growth.kelp.allow";
        }
        if (block instanceof CropBlock || block instanceof StemBlock
                || block instanceof NetherWartBlock || block instanceof CocoaBlock
                || block instanceof SaplingBlock) {
            return "world.growth.crop.allow";
        }
        if (block instanceof MyceliumBlock) {
            return "world.growth.mycelium.allow";
        }
        if (block instanceof SpreadingSnowyBlock) {
            return "world.growth.grass.allow";
        }
        return null;
    }
}

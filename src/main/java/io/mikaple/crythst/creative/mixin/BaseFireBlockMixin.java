package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotWorld;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Allows lighting Nether portals in the plot world.
 *
 * <p>Vanilla {@code BaseFireBlock#onPlace} only attempts portal formation in
 * the overworld and Nether. The plot world is a custom dimension whose type is
 * overworld-like, so the vanilla dimension check has to include it explicitly.
 * Travel through those portals is still blocked by
 * {@link NetherPortalTravelMixin}.</p>
 */
@Mixin(BaseFireBlock.class)
public abstract class BaseFireBlockMixin {
    @Redirect(
            method = "onPlace",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/BaseFireBlock;inPortalDimension(Lnet/minecraft/world/level/Level;)Z"))
    private static boolean crythstCreative$allowPlotPortalFire(Level level) {
        return PlotWorld.allowsPortalCreation(level);
    }
}

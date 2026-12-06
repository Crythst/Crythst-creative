package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotFlagRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

/** Enforces {@code movement.teleport.deny-group} for plugin and vanilla teleports. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerTeleportMixin {
    @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$denyPlotTeleport(double x, double y, double z,
                                                  CallbackInfo callback) {
        final ServerPlayer player = (ServerPlayer) (Object) this;
        if (player.level() instanceof ServerLevel level
                && PlotFlagRules.teleportDenied(level, new Vec3(x, y, z), player)) {
            callback.cancel();
        }
    }

    @Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FFZ)Z",
            at = @At("HEAD"), cancellable = true)
    private void crythstCreative$denyPlotTeleport(ServerLevel level, double x, double y,
                                                  double z, Set<Relative> relatives,
                                                  float yRot, float xRot, boolean resetCamera,
                                                  CallbackInfoReturnable<Boolean> callback) {
        final ServerPlayer player = (ServerPlayer) (Object) this;
        if (PlotFlagRules.teleportDenied(level, new Vec3(x, y, z), player)) {
            callback.setReturnValue(false);
        }
    }
}

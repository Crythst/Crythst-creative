package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.core.config.CreativeConfig;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import io.mikaple.crythst.creative.core.display.ServerDisplay;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.status.ServerStatus;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Overrides the server-list description with the configured MOTD component. */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerStatusMixin {
    @Inject(method = "buildServerStatus", at = @At("RETURN"), cancellable = true)
    private void crythstCreative$customMotd(CallbackInfoReturnable<ServerStatus> callback) {
        final CreativeConfig config = CreativeConfigs.get();
        if (!config.motdEnabled) {
            return;
        }
        final ServerStatus original = callback.getReturnValue();
        final Component description = ServerDisplay.motd(config, (MinecraftServer) (Object) this);
        callback.setReturnValue(new ServerStatus(description, original.players(),
                original.version(), original.favicon(), original.enforcesSecureChat(),
                original.contact()));
    }
}

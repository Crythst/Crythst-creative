package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.permission.VanillaPermissions;
import net.minecraft.network.protocol.game.ServerboundChangeGameModePacket;
import net.minecraft.server.commands.GameModeCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Allows F3+F4 gamemode switching for default creative players. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class GameModeChangeMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleChangeGameMode", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$allowDefaultGameMode(ServerboundChangeGameModePacket packet,
                                                      CallbackInfo callback) {
        if (VanillaPermissions.allows(player)
                && CreativePermissions.allowed(player, CreativePermissions.GAMEMODE)) {
            GameModeCommand.setGameMode(player, packet.mode());
            callback.cancel();
        }
    }
}

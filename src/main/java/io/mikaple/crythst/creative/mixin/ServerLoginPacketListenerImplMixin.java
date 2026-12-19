package io.mikaple.crythst.creative.mixin;

import com.mojang.authlib.GameProfile;
import io.mikaple.crythst.creative.auth.AuthService;
import io.mikaple.crythst.creative.auth.AuthStore;
import io.mikaple.crythst.creative.auth.PremiumSkinService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import net.minecraft.util.crypto.SessionKeys;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Per-account premium authentication during login.
 *
 * <p>On an offline-mode server, a normal join skips online authentication.
 * When the account has premium login enabled (and has not just fallen back to
 * offline once), the login listener is switched to the vanilla online
 * authentication path for that connection only. A failed attempt records the
 * one-time offline fallback for the next join.</p>
 */
@Mixin(ServerLoginPacketListenerImpl.class)
public abstract class ServerLoginPacketListenerImplMixin {
    @Shadow
    private String requestedUsername;

    @Shadow
    private MinecraftServer server;

    @Shadow
    private GameProfile resolvedUserProfile;

    @Unique
    private boolean crythstCreative$premiumAttempt;

    @Redirect(method = "handleHello",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/MinecraftServer;usesAuthentication()Z"))
    private boolean crythstCreative$usePremiumAuthentication(MinecraftServer server) {
        if (server.usesAuthentication()) {
            return true;
        }
        if (requestedUsername != null) {
            PremiumSkinService.prefetch(server, requestedUsername);
        }
        if (requestedUsername != null && AuthService.shouldForcePremium(requestedUsername)) {
            crythstCreative$premiumAttempt = true;
            return true;
        }
        return false;
    }

    @ModifyVariable(method = "verifyLoginAndFinishConnectionSetup",
            at = @At("HEAD"), argsOnly = true)
    private GameProfile crythstCreative$attachPremiumSkin(GameProfile profile) {
        final GameProfile resolved = PremiumSkinService.apply(server, profile);
        if (resolved != profile) {
            resolvedUserProfile = resolved;
        }
        return resolved;
    }

    @Inject(method = "applyConnectionEncryption", at = @At("HEAD"))
    private void crythstCreative$markPremiumSuccess(GameProfile profile, SessionKeys keys,
                                                    CallbackInfo callback) {
        if (crythstCreative$premiumAttempt) {
            crythstCreative$premiumAttempt = false;
            AuthService.markPremiumSuccess(profile.name());
        }
    }

    @Inject(method = "disconnect", at = @At("HEAD"))
    private void crythstCreative$markPremiumFailure(Component reason, CallbackInfo callback) {
        if (requestedUsername == null) {
            return;
        }
        if (crythstCreative$premiumAttempt) {
            crythstCreative$premiumAttempt = false;
            AuthService.markPremiumFailure(requestedUsername);
        } else {
            AuthStore.clearPremiumSuccess(requestedUsername);
        }
    }
}

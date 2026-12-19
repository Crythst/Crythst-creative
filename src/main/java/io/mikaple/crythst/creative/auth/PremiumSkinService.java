package io.mikaple.crythst.creative.auth;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import io.mikaple.crythst.creative.CrythstCreative;
import net.minecraft.server.MinecraftServer;

import java.util.Optional;

/**
 * Loads Mojang skin/cape textures for accounts with premium login enabled.
 *
 * <p>Vanilla online-mode authentication already puts a signed {@code textures}
 * property on the resolved profile. On an offline-mode server with per-account
 * premium login, the one-time offline fallback path still uses an offline
 * UUID, and login-form offline players have no textures at all. For those
 * accounts we resolve their Mojang profile by name and attach its signed
 * {@code textures} property while keeping the connection's actual UUID.</p>
 */
public final class PremiumSkinService {
    private static final String TEXTURES = "textures";

    private PremiumSkinService() {
    }

    /**
     * Warms Minecraft's cached profile resolver on the login network thread so
     * the server-thread verification step does not block on HTTP.
     */
    public static void prefetch(MinecraftServer server, String playerName) {
        if (server == null || playerName == null || playerName.isBlank()
                || !AuthStore.isPremium(playerName)) {
            return;
        }
        try {
            server.services().profileResolver().fetchByName(playerName);
        } catch (RuntimeException error) {
            CrythstCreative.LOGGER.debug("Could not prefetch premium profile for {}",
                    playerName, error);
        }
    }

    /** Returns a profile with Mojang textures attached when available. */
    public static GameProfile apply(MinecraftServer server, GameProfile profile) {
        if (server == null || profile == null || profile.name() == null
                || !AuthStore.isPremium(profile.name())) {
            return profile;
        }
        final Property existing = firstTextures(profile);
        if (existing != null) {
            return profile;
        }
        try {
            final Optional<GameProfile> resolved =
                    server.services().profileResolver().fetchByName(profile.name());
            if (resolved.isEmpty()) {
                return profile;
            }
            final Property textures = firstTextures(resolved.get());
            if (textures == null) {
                return profile;
            }
            return withTextures(profile, textures);
        } catch (RuntimeException error) {
            CrythstCreative.LOGGER.warn("Could not load premium skin for {}",
                    profile.name(), error);
            return profile;
        }
    }

    /** Package-visible pure helper used by tests. */
    static GameProfile withTextures(GameProfile profile, Property textures) {
        if (profile == null || textures == null || firstTextures(profile) != null) {
            return profile;
        }
        final ImmutableMultimap.Builder<String, Property> builder = ImmutableMultimap.builder();
        profile.properties().entries().forEach(entry ->
                builder.put(entry.getKey(), entry.getValue()));
        builder.put(TEXTURES, textures);
        return new GameProfile(profile.id(), profile.name(),
                new PropertyMap(builder.build()));
    }

    private static Property firstTextures(GameProfile profile) {
        for (Property property : profile.properties().get(TEXTURES)) {
            if (property != null && property.value() != null) {
                return property;
            }
        }
        return null;
    }
}

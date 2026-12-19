package io.mikaple.crythst.creative.auth;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PremiumSkinServiceTest {
    @Test
    void attachesMojangTexturesWhileKeepingProfileIdentity() {
        final UUID offlineId = UUID.nameUUIDFromBytes("Steve".getBytes());
        final GameProfile offline = new GameProfile(offlineId, "Steve");
        final Property textures = new Property("textures", "encoded-textures", "signature");

        final GameProfile skinned = PremiumSkinService.withTextures(offline, textures);

        assertEquals(offlineId, skinned.id());
        assertEquals("Steve", skinned.name());
        final Property attached = skinned.properties().get("textures").iterator().next();
        assertEquals("encoded-textures", attached.value());
        assertEquals("signature", attached.signature());
    }

    @Test
    void preservesExistingPropertiesAndDoesNotReplaceTextures() {
        final Property other = new Property("other", "value");
        final Property textures = new Property("textures", "existing");
        final GameProfile profile = new GameProfile(UUID.randomUUID(), "Alex",
                new PropertyMap(ImmutableMultimap.of("other", other, "textures", textures)));

        assertSame(profile, PremiumSkinService.withTextures(profile,
                new Property("textures", "new")));
        assertTrue(profile.properties().containsKey("other"));
        final Property attached = profile.properties().get("textures").iterator().next();
        assertEquals("existing", attached.value());
    }

    @Test
    void addsTexturesNextToOtherProperties() {
        final Property other = new Property("other", "value");
        final GameProfile profile = new GameProfile(UUID.randomUUID(), "Alex",
                new PropertyMap(ImmutableMultimap.of("other", other)));

        final GameProfile skinned = PremiumSkinService.withTextures(profile,
                new Property("textures", "encoded"));

        assertTrue(skinned.properties().containsKey("other"));
        assertTrue(skinned.properties().containsKey("textures"));
        assertFalse(skinned.properties().get("other").isEmpty());
    }
}

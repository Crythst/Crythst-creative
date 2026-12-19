package io.mikaple.crythst.creative.core.permission;

import io.mikaple.crythst.creative.core.config.CreativeConfig;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NewPlayerCooldownTest {
    private static final long HOUR_TICKS = 20L * 3600L;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void defaultsToFiftyHoursAndSanitisesNegativeValues() {
        final CreativeConfig config = new CreativeConfig().sanitise();
        assertTrue(config.defaultOverworldSuperflat);
        assertEquals(50, config.newPlayerCooldownHours);
        assertTrue(config.defaultVanillaPermissions);
        assertTrue(config.defaultPermissions.contains("crythst.creative.worldedit"));
        assertTrue(config.defaultPermissions.contains("crythst.creative.plot.claim"));
        assertTrue(config.defaultPermissions.contains("crythst.creative.gamemode"));
        config.newPlayerCooldownHours = -5;
        config.sanitise();
        assertEquals(0, config.newPlayerCooldownHours);
        assertEquals(50, new CreativeConfig().copy().newPlayerCooldownHours);
    }

    @Test
    void cooldownBoundaryIsFiftyHours() {
        assertEquals(50 * HOUR_TICKS, NewPlayerCooldown.requiredTicks(50));
        assertTrue(NewPlayerCooldown.isCoolingDown(0, 50));
        assertTrue(NewPlayerCooldown.isCoolingDown(50 * HOUR_TICKS - 1, 50));
        assertFalse(NewPlayerCooldown.isCoolingDown(50 * HOUR_TICKS, 50));
        assertFalse(NewPlayerCooldown.isCoolingDown(100 * HOUR_TICKS, 50));
        assertFalse(NewPlayerCooldown.isCoolingDown(0, 0));
    }

    @Test
    void overworldIsTheRestrictedDimension() {
        final ResourceKey<Level> overworld = ResourceKey.create(Registries.DIMENSION,
                Identifier.fromNamespaceAndPath("minecraft", "overworld"));
        final ResourceKey<Level> plot = ResourceKey.create(Registries.DIMENSION,
                Identifier.fromNamespaceAndPath("crythst_creative", "plot"));
        assertTrue(NewPlayerCooldown.isOverworld(overworld));
        assertFalse(NewPlayerCooldown.isOverworld(plot));
        assertFalse(NewPlayerCooldown.isOverworld(null));
    }
}

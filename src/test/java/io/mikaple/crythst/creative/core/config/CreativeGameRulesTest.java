package io.mikaple.crythst.creative.core.config;

import net.minecraft.SharedConstants;
import net.minecraft.commands.Commands;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.gamerules.GameRules;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreativeGameRulesTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void keepInventoryIsEnabledByDefault() {
        final CreativeConfig config = new CreativeConfig().sanitise();
        assertTrue(config.defaultKeepInventory);
        final GameRules rules = new GameRules(Commands.createValidationContext().enabledFeatures());
        assertFalse(rules.get(GameRules.KEEP_INVENTORY));
        CreativeGameRules.applyDefaults(rules, config, null);
        assertTrue(rules.get(GameRules.KEEP_INVENTORY));
    }

    @Test
    void defaultCanBeDisabledByConfig() {
        final CreativeConfig config = new CreativeConfig().sanitise();
        config.defaultKeepInventory = false;
        final GameRules rules = new GameRules(Commands.createValidationContext().enabledFeatures());
        CreativeGameRules.applyDefaults(rules, config, null);
        assertFalse(rules.get(GameRules.KEEP_INVENTORY));
    }
}

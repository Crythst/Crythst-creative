package io.mikaple.crythst.creative.servux;

import io.mikaple.crythst.creative.core.config.CreativeConfig;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServuxPermissionsTest {
    @Test
    void mapsServuxIdentifiersToCrythstNodes() {
        assertEquals("crythst.creative.servux.structure_bounding_boxes.data_provider",
                ServuxModule.nodeFor(Identifier.parse(
                        "servux:structure_bounding_boxes.data_provider")));
        assertEquals("crythst.creative.servux.litematic_data.paste",
                ServuxModule.nodeFor(Identifier.parse("servux:litematic_data.paste")));
        assertEquals("crythst.creative.servux.hud_data.logger.tps",
                ServuxModule.nodeFor(Identifier.parse("servux:hud_data.logger.tps")));
    }

    @Test
    void defaultPermissionsGrantProvidersButNotSensitiveServuxNodes() {
        final CreativeConfig config = new CreativeConfig().sanitise();
        assertTrue(config.defaultPermissions.contains(
                "crythst.creative.servux.structure_bounding_boxes.data_provider"));
        assertTrue(config.defaultPermissions.contains(
                "crythst.creative.servux.litematic_data.paste"));
        assertTrue(config.defaultPermissions.contains(
                "crythst.creative.servux.hud_data.seed"));
        assertFalse(config.defaultPermissions.contains("crythst.creative.servux.main.admin"));
        assertFalse(config.defaultPermissions.contains(
                "crythst.creative.servux.entity_data.nbt_allow_player_inventory"));
        assertFalse(config.defaultPermissions.contains(
                "crythst.creative.servux.entity_data.nbt_query_override"));
        assertFalse(config.defaultPermissions.contains("crythst.creative.servux.command.*"));
    }
}

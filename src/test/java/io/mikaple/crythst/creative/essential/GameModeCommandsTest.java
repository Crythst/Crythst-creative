package io.mikaple.crythst.creative.essential;

import io.mikaple.crythst.creative.core.config.CreativeConfig;
import net.minecraft.world.level.GameType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;

class GameModeCommandsTest {
    @Test
    void parsesFullNamesAndShorthand() {
        assertEquals(GameType.CREATIVE, GameModeCommands.parseMode("creative"));
        assertEquals(GameType.CREATIVE, GameModeCommands.parseMode("c"));
        assertEquals(GameType.SURVIVAL, GameModeCommands.parseMode("survival"));
        assertEquals(GameType.SURVIVAL, GameModeCommands.parseMode("s"));
        assertEquals(GameType.ADVENTURE, GameModeCommands.parseMode("adventure"));
        assertEquals(GameType.ADVENTURE, GameModeCommands.parseMode("a"));
        assertEquals(GameType.SPECTATOR, GameModeCommands.parseMode("spectator"));
        assertEquals(GameType.SPECTATOR, GameModeCommands.parseMode("sp"));
        assertEquals(GameType.SPECTATOR, GameModeCommands.parseMode("spec"));
        assertNull(GameModeCommands.parseMode("unknown"));
    }

    @Test
    void gamemodePermissionIsGrantedByDefault() {
        assertTrue(new CreativeConfig().sanitise().defaultPermissions.contains(
                "crythst.creative.gamemode"));
    }
}

package io.mikaple.crythst.creative.core.command;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandSpamFilterTest {
    @Test
    void parsesRootsWithSlashesAndNamespaces() {
        assertEquals("msg", CommandSpamFilter.rootOf("/msg Steve hello"));
        assertEquals("set", CommandSpamFilter.rootOf("//set stone"));
        assertEquals("me", CommandSpamFilter.rootOf("/minecraft:me waves"));
        assertEquals("plot", CommandSpamFilter.rootOf("  /PLOT auto "));
        assertEquals("", CommandSpamFilter.rootOf("  "));
    }

    @Test
    void onlyChatLikeCommandsKeepCommandSpamDetection() {
        for (String root : new String[]{"me", "say", "msg", "tell", "w", "whisper",
                "r", "reply", "teammsg", "tm", "tellraw"}) {
            assertTrue(CommandSpamFilter.isChatLikeRoot(root), root);
        }
        for (String root : new String[]{"set", "plot", "gamemode", "weather", "time",
                "tp", "gmc", "resize", "menu", "spawn"}) {
            assertFalse(CommandSpamFilter.isChatLikeRoot(root), root);
        }
    }

    @Test
    void normalCommandsSkipSpamCheckAndChatCommandsKeepIt() {
        CommandSpamFilter.recordCommand("/plot auto");
        assertFalse(CommandSpamFilter.consumeShouldCheck());

        CommandSpamFilter.recordCommand("//set stone");
        assertFalse(CommandSpamFilter.consumeShouldCheck());

        CommandSpamFilter.recordCommand("/msg Steve hi");
        assertTrue(CommandSpamFilter.consumeShouldCheck());

        CommandSpamFilter.recordCommand("/minecraft:say hello");
        assertTrue(CommandSpamFilter.consumeShouldCheck());

        // No command recorded: preserve vanilla behavior.
        assertTrue(CommandSpamFilter.consumeShouldCheck());
    }
}

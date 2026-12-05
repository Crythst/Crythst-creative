package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.StringReader;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CreativeTokenArgumentTest {
    @Test
    void acceptsNamespacesStatesAndLegacyIds() throws Exception {
        assertEquals("minecraft:oak_stairs[half=top]",
                CreativeTokenArgument.token().parse(new StringReader(
                        "minecraft:oak_stairs[half=top] radius")));
        assertEquals("1:5", CreativeTokenArgument.token().parse(new StringReader("1:5 3")));
        assertEquals("#minecraft:planks", CreativeTokenArgument.token().parse(
                new StringReader("#minecraft:planks")));
    }
}

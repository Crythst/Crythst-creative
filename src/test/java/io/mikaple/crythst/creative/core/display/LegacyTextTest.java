package io.mikaple.crythst.creative.core.display;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegacyTextTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void parsesLegacyColorsAndPlaceholders() {
        final var component = LegacyText.parseLines(List.of(
                "&bHello {player}", "&7TPS &a{tps}"),
                Map.of("player", "Steve", "tps", "20.0"));
        assertEquals("Hello Steve\nTPS 20.0", component.getString());
        assertTrue(component.getSiblings().size() >= 2);
    }

    @Test
    void parsesHexColorsAndResets() {
        final var component = LegacyText.parse("&l&#ff8800Hi&r there");
        assertEquals("Hi there", component.getString());
        assertEquals("#FF8800", component.getSiblings().get(0)
                .getStyle().getColor().toString());
    }
}

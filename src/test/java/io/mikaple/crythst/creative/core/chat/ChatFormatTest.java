package io.mikaple.crythst.creative.core.chat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChatFormatTest {
    @Test
    void formatsPlayerChatWithGreaterThanSeparator() {
        assertEquals("Steve > hello", ChatFormat.format("Steve", "hello"));
        assertEquals("Alex > 你好", ChatFormat.format("Alex", "你好"));
        assertEquals(" > ", ChatFormat.format(null, null));
    }

    @Test
    void componentHasClickEventsAndExpectedColors() {
        final var component = ChatFormat.formatComponent("Steve", "hello");
        assertEquals("Steve > hello", component.getString());
        assertEquals(0xA8C0CC, component.getStyle().getColor().getValue());
        final var click = component.getStyle().getClickEvent();
        assertEquals("/tp Steve",
                ((net.minecraft.network.chat.ClickEvent.SuggestCommand) click).command());
    }

    @Test
    void hoverLinesReplaceDefaultHoverText() {
        final var component = ChatFormat.formatComponent("Steve", "hello",
                java.util.List.of("World: minecraft:overworld", "Version: 26.4.1",
                        "Premium login: disabled"));
        final var hover = (net.minecraft.network.chat.HoverEvent.ShowText)
                component.getStyle().getHoverEvent();
        assertEquals("World: minecraft:overworld\nVersion: 26.4.1\nPremium login: disabled",
                hover.value().getString());
    }
}

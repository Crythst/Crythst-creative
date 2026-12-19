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
}

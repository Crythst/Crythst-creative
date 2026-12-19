package io.mikaple.crythst.creative.core.chat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        assertNull(component.getStyle().getClickEvent(),
                "unstyled root must not carry a click event");
        assertNull(component.getStyle().getHoverEvent(),
                "unstyled root must not carry a hover event");

        final var name = component.getSiblings().getFirst();
        assertEquals("Steve", name.getString());
        assertEquals(0xA8C0CC, name.getStyle().getColor().getValue());
        final var click = name.getStyle().getClickEvent();
        assertEquals("/tp Steve", ((ClickEvent.SuggestCommand) click).command());
        assertNotNull(name.getStyle().getHoverEvent());

        final var separator = component.getSiblings().stream()
                .filter(child -> child.getString().equals(">"))
                .findFirst().orElseThrow();
        assertEquals(0xAAAAAA, separator.getStyle().getColor().getValue());
        assertEquals("hello",
                ((ClickEvent.CopyToClipboard) separator.getStyle().getClickEvent())
                        .value());
        assertNotNull(separator.getStyle().getHoverEvent());

        final var message = component.getSiblings().getLast();
        assertEquals("hello", message.getString());
        assertEquals(0xFFFFFF, message.getStyle().getColor().getValue());
        assertNull(message.getStyle().getClickEvent(),
                "message body must not have its own click event");
        assertNull(message.getStyle().getHoverEvent(),
                "message body must not have its own hover event");
        assertTrue(component.getSiblings().stream()
                .filter(child -> child != message)
                .allMatch(child -> !"hello".equals(child.getString())));
    }

    @Test
    void hoverLinesReplaceDefaultHoverText() {
        final var component = ChatFormat.formatComponent("Steve", "hello",
                java.util.List.of("World: minecraft:overworld", "Version: 26.4.1",
                        "Premium login: disabled"));
        final var name = component.getSiblings().getFirst();
        final HoverEvent.ShowText hover = (HoverEvent.ShowText)
                name.getStyle().getHoverEvent();
        assertEquals("World: minecraft:overworld\nVersion: 26.4.1\nPremium login: disabled",
                hover.value().getString());
    }
}

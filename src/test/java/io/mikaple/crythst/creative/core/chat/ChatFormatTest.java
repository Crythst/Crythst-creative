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
}

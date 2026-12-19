package io.mikaple.crythst.creative.servux;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServuxLedgerLoggingTest {
    @Test
    void tracksNestedServuxTaskWindow() {
        final Object outer = new Object();
        final Object inner = new Object();
        ServuxLedgerLogging.beginTick();
        assertFalse(ServuxLedgerLogging.isActive());
        ServuxLedgerLogging.enterTask(outer);
        assertTrue(ServuxLedgerLogging.isActive());
        assertEquals("Servux", ServuxLedgerLogging.current().source());
        ServuxLedgerLogging.enterTask(inner);
        assertEquals(inner, ServuxLedgerLogging.current().task());
        ServuxLedgerLogging.exitTask(inner);
        assertEquals(outer, ServuxLedgerLogging.current().task());
        ServuxLedgerLogging.endTick();
        assertFalse(ServuxLedgerLogging.isActive());
    }
}

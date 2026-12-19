package io.mikaple.crythst.creative.core.compat;

import io.mikaple.crythst.creative.core.config.CreativeConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LedgerCompatTest {
    @Test
    void optionalLedgerBridgeIsInertWhenModIsAbsent() {
        assertFalse(LedgerCompat.available());
        LedgerCompat.logBlockChanges(null, null, java.util.List.of());
        assertTrue(new CreativeConfig().ledgerLogging);
    }
}

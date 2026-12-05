package io.mikaple.crythst.creative.axiom;

import com.github.luben.zstd.Zstd;
import io.mikaple.crythst.creative.axiom.protocol.AxiomZstd;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class AxiomZstdTest {
    @Test
    void tunnelPayloadRoundTrips() throws Exception {
        final byte[] data = "axiom tunnel payload".repeat(100).getBytes();
        final byte[] compressed = Zstd.compress(data);
        assertArrayEquals(data, AxiomZstd.decompress(compressed, data.length));
    }
}

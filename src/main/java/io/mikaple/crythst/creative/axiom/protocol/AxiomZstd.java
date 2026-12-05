package io.mikaple.crythst.creative.axiom.protocol;

import com.github.luben.zstd.Zstd;
import com.github.luben.zstd.ZstdDictDecompress;
import io.mikaple.crythst.creative.CrythstCreative;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

/** zstd helpers for Axiom tunnel payloads and block-entity dictionaries. */
public final class AxiomZstd {
    private static volatile ZstdDictDecompress dictionary;

    private AxiomZstd() {
    }

    public static byte[] decompress(byte[] data, int originalSize) throws IOException {
        try {
            final byte[] result = Zstd.decompress(data, originalSize);
            if (result == null || result.length != originalSize) {
                throw new IOException("zstd decompressed to an unexpected length");
            }
            return result;
        } catch (RuntimeException error) {
            throw new IOException("zstd decompression failed", error);
        }
    }

    public static byte[] decompressBlockEntity(byte[] data, int originalSize) throws IOException {
        try {
            final byte[] result = Zstd.decompress(data, dictionary(), originalSize);
            if (result == null || result.length != originalSize) {
                throw new IOException("block-entity zstd decompressed to an unexpected length");
            }
            return result;
        } catch (RuntimeException error) {
            throw new IOException("block-entity zstd decompression failed", error);
        }
    }

    private static ZstdDictDecompress dictionary() throws IOException {
        ZstdDictDecompress current = dictionary;
        if (current == null) {
            synchronized (AxiomZstd.class) {
                current = dictionary;
                if (current == null) {
                    try (InputStream input = AxiomZstd.class.getResourceAsStream(
                            "/zstd_dictionaries/block_entities_v1.dict")) {
                        if (input == null) {
                            throw new IOException("missing block_entities_v1.dict");
                        }
                        current = new ZstdDictDecompress(input.readAllBytes());
                        dictionary = current;
                    } catch (IOException error) {
                        throw error;
                    } catch (RuntimeException error) {
                        throw new IOException("could not load the zstd dictionary", error);
                    }
                    CrythstCreative.LOGGER.info("Loaded Axiom block-entity zstd dictionary");
                }
            }
        }
        return Objects.requireNonNull(current, "dictionary");
    }
}

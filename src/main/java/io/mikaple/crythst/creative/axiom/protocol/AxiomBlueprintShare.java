package io.mikaple.crythst.creative.axiom.protocol;

import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.axiom.AxiomModule;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory Axiom blueprint sharing.
 *
 * <p>The wire payload from {@code upload_blueprint} is kept verbatim so
 * {@code response_blueprint} can return exactly what the client expects. The
 * header/thumbnail prefix is cached for manifests.</p>
 */
public final class AxiomBlueprintShare {
    private static final Map<String, Entry> BLUEPRINTS = new ConcurrentHashMap<>();

    private AxiomBlueprintShare() {
    }

    public static void upload(ServerPlayer player, byte[] data) {
        if (!AxiomPermissions.allowed(player, "axiom.blueprint.upload")) {
            return;
        }
        if (!AxiomClientProtocol.isVanilla(player)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Axiom+ViaVersion: blueprint sharing is not supported on a mismatched client version"));
            return;
        }
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            String path = buffer.readUtf().replace('\\', '/');
            if (!path.endsWith(".bp") || path.contains("..")) {
                return;
            }
            if (!path.startsWith("/")) {
                path = "/" + path;
            }
            final byte[] raw = new byte[buffer.readableBytes()];
            buffer.readBytes(raw);
            final byte[] header = headerPrefix(raw);
            if (header == null) {
                return;
            }
            BLUEPRINTS.put(path, new Entry(raw, header));
            sendManifest(player.level().getServer());
        } catch (RuntimeException error) {
            CrythstCreative.LOGGER.warn("Axiom blueprint upload failed", error);
        }
    }

    public static void request(ServerPlayer player, byte[] data) {
        if (!AxiomPermissions.allowed(player, "axiom.blueprint.request")) {
            return;
        }
        if (!AxiomClientProtocol.isVanilla(player)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Axiom+ViaVersion: blueprint sharing is not supported on a mismatched client version"));
            return;
        }
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            final String path = buffer.readUtf();
            final Entry entry = BLUEPRINTS.get(path);
            if (entry == null) {
                return;
            }
            final FriendlyByteBuf response = new FriendlyByteBuf(Unpooled.buffer());
            response.writeUtf(path);
            response.writeBytes(entry.raw);
            AxiomActions.send(player, AxiomPayloads.RawS2C.RESPONSE_BLUEPRINT, response);
        } catch (RuntimeException error) {
            CrythstCreative.LOGGER.warn("Axiom blueprint request failed", error);
        }
    }

    public static void sendManifest(MinecraftServer server) {
        if (BLUEPRINTS.isEmpty()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!AxiomModuleAccess.active(player) || !AxiomClientProtocol.isVanilla(player)) {
                continue;
            }
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
            buffer.writeBoolean(true);
            for (Map.Entry<String, Entry> entry : BLUEPRINTS.entrySet()) {
                buffer.writeUtf(entry.getKey());
                buffer.writeBytes(entry.getValue().header);
            }
            buffer.writeUtf("");
            AxiomActions.send(player, AxiomPayloads.RawS2C.BLUEPRINT_MANIFEST, buffer);
        }
    }

    public static void clear() {
        BLUEPRINTS.clear();
    }

    private static byte[] headerPrefix(byte[] raw) {
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(raw));
            buffer.readVarInt(); // header version
            buffer.readUtf(); // name
            buffer.readUtf(); // author
            final int tags = buffer.readVarInt();
            for (int i = 0; i < tags; i++) {
                buffer.readUtf();
            }
            buffer.readInt(); // block count
            buffer.readBoolean(); // contains air
            buffer.readByteArray(); // thumbnail
            final byte[] header = new byte[buffer.readerIndex()];
            System.arraycopy(raw, 0, header, 0, header.length);
            return header;
        } catch (RuntimeException error) {
            return null;
        }
    }

    private record Entry(byte[] raw, byte[] header) {
    }

    /** Avoids a public dependency cycle between protocol and module. */
    private static final class AxiomModuleAccess {
        private static boolean active(ServerPlayer player) {
            return AxiomModule.isActive(player);
        }
    }
}

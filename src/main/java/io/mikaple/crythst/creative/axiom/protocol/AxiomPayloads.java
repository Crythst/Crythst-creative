package io.mikaple.crythst.creative.axiom.protocol;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Minimal Axiom 6.x wire payloads.
 *
 * <p>Only the handshake/enable/goodbye path is implemented so far. Block
 * buffers, tunnel payloads and blueprint transfer are deliberately not listed
 * as supported until their handlers exist; the client will not send them.</p>
 */
public final class AxiomPayloads {
    private static final String NAMESPACE = "axiom";

    public static final class HelloC2S implements CustomPacketPayload {
        public static final Type<HelloC2S> TYPE = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "hello"));
        public static final StreamCodec<RegistryFriendlyByteBuf, HelloC2S> CODEC =
                StreamCodec.of(
                        (buffer, payload) -> {
                            buffer.writeVarInt(payload.apiVersion());
                            buffer.writeVarInt(payload.dataVersion());
                            buffer.writeVarInt(payload.protocolVersion());
                            buffer.writeLong(payload.handshakeId());
                        },
                        buffer -> new HelloC2S(buffer.readVarInt(), buffer.readVarInt(),
                                buffer.readVarInt(), buffer.readLong()));

        private final int apiVersion;
        private final int dataVersion;
        private final int protocolVersion;
        private final long handshakeId;

        public HelloC2S(int apiVersion, int dataVersion, int protocolVersion, long handshakeId) {
            this.apiVersion = apiVersion;
            this.dataVersion = dataVersion;
            this.protocolVersion = protocolVersion;
            this.handshakeId = handshakeId;
        }

        public int apiVersion() {
            return apiVersion;
        }

        public int dataVersion() {
            return dataVersion;
        }

        public int protocolVersion() {
            return protocolVersion;
        }

        public long handshakeId() {
            return handshakeId;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record HelloS2C(long handshakeId) implements CustomPacketPayload {
        public static final Type<HelloS2C> TYPE = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "hello"));
        public static final StreamCodec<RegistryFriendlyByteBuf, HelloS2C> CODEC =
                StreamCodec.of((buffer, payload) -> buffer.writeLong(payload.handshakeId()),
                        buffer -> new HelloS2C(buffer.readLong()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** New 6.x enable payload: boolean + formatVersion + ServerConfig. */
    public record EnableS2C(boolean enabled, int blueprintVersion, int tunnelSplitSize,
                            int maximumTunnelPacketSize, List<Identifier> supportedPackets)
            implements CustomPacketPayload {
        public static final Type<EnableS2C> TYPE = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "enable"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EnableS2C> CODEC =
                StreamCodec.of(AxiomPayloads::writeEnable, AxiomPayloads::readEnable);

        public EnableS2C {
            supportedPackets = supportedPackets == null ? List.of() : List.copyOf(supportedPackets);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record GoodbyeS2C(String reason) implements CustomPacketPayload {
        public static final Type<GoodbyeS2C> TYPE = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "goodbye"));
        public static final StreamCodec<RegistryFriendlyByteBuf, GoodbyeS2C> CODEC =
                StreamCodec.of((buffer, payload) -> buffer.writeUtf(payload.reason()),
                        buffer -> new GoodbyeS2C(buffer.readUtf()));

        public GoodbyeS2C {
            reason = reason == null ? "" : reason;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Raw serverbound payload used by set_buffer and the tunnel envelope. */
    public record RawC2S(Type<RawC2S> payloadType, byte[] data) implements CustomPacketPayload {
        public static final Type<RawC2S> SET_BUFFER = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "set_buffer"));
        public static final Type<RawC2S> TUNNEL = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "tunnel"));
        public static final Type<RawC2S> SET_BLOCK = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "set_block"));
        public static final Type<RawC2S> SET_GAMEMODE = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "set_gamemode"));
        public static final Type<RawC2S> SET_FLY_SPEED = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "set_fly_speed"));
        public static final Type<RawC2S> TELEPORT = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "teleport"));
        public static final Type<RawC2S> SET_WORLD_TIME = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "set_world_time"));
        public static final Type<RawC2S> SET_NO_PHYSICAL_TRIGGER = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "set_no_physical_trigger"));
        public static final Type<RawC2S> SET_WORLD_PROPERTY = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "set_world_property"));
        public static final Type<RawC2S> REQUEST_CHUNK_DATA = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "request_chunk_data"));
        public static final Type<RawC2S> REQUEST_ENTITY_DATA = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "request_entity_data"));
        public static final Type<RawC2S> SPAWN_ENTITY = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "spawn_entity"));
        public static final Type<RawC2S> MANIPULATE_ENTITY = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "manipulate_entity"));
        public static final Type<RawC2S> DELETE_ENTITY = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "delete_entity"));
        public static final Type<RawC2S> MARKER_NBT_REQUEST = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "marker_nbt_request"));
        public static final Type<RawC2S> ANNOTATION_UPDATE = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "annotation_update"));
        public static final Type<RawC2S> UPLOAD_BLUEPRINT = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "upload_blueprint"));
        public static final Type<RawC2S> REQUEST_BLUEPRINT = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "request_blueprint"));
        public static final Type<RawC2S> TICK_BLOCKS = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "tick_blocks"));
        public static final Type<RawC2S> FIX_AREA = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "fix_area"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RawC2S> SET_BUFFER_CODEC =
                codec(SET_BUFFER);
        public static final StreamCodec<RegistryFriendlyByteBuf, RawC2S> TUNNEL_CODEC =
                codec(TUNNEL);

        public static StreamCodec<RegistryFriendlyByteBuf, RawC2S> codec(Type<RawC2S> type) {
            return StreamCodec.of((buffer, payload) -> buffer.writeBytes(payload.data()),
                    buffer -> {
                        final byte[] data = new byte[buffer.readableBytes()];
                        buffer.readBytes(data);
                        return new RawC2S(type, data);
                    });
        }

        public RawC2S {
            data = data == null ? new byte[0] : data.clone();
        }

        @Override
        public byte[] data() {
            return data.clone();
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return payloadType;
        }
    }

    /** Raw server-to-client response payload. */
    public record RawS2C(Type<RawS2C> payloadType, byte[] data) implements CustomPacketPayload {
        public static final Type<RawS2C> RESTRICTIONS = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "restrictions"));
        public static final Type<RawS2C> UPDATE_DISPATCH = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "update_available_dispatch_sends"));
        public static final Type<RawS2C> RESPONSE_CHUNK_DATA = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "response_chunk_data"));
        public static final Type<RawS2C> RESPONSE_ENTITY_DATA = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "response_entity_data"));
        public static final Type<RawS2C> RESPONSE_BLUEPRINT = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "response_blueprint"));
        public static final Type<RawS2C> BLUEPRINT_MANIFEST = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "blueprint_manifest"));
        public static final Type<RawS2C> ACK_WORLD_PROPERTIES = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "ack_world_properties"));
        public static final Type<RawS2C> SET_WORLD_PROPERTY = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "set_world_property"));
        public static final Type<RawS2C> REGISTER_WORLD_PROPERTIES = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "register_world_properties"));
        public static final Type<RawS2C> MARKER_DATA = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "marker_data"));
        public static final Type<RawS2C> MARKER_NBT_RESPONSE = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "marker_nbt_response"));
        public static final Type<RawS2C> ANNOTATION_UPDATE = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "annotation_update"));
        public static final Type<RawS2C> ADD_SERVER_HEIGHTMAP = new Type<>(
                Identifier.fromNamespaceAndPath(NAMESPACE, "add_server_heightmap"));

        public static StreamCodec<RegistryFriendlyByteBuf, RawS2C> codec(Type<RawS2C> type) {
            return StreamCodec.of((buffer, payload) -> buffer.writeBytes(payload.data()),
                    buffer -> {
                        final byte[] data = new byte[buffer.readableBytes()];
                        buffer.readBytes(data);
                        return new RawS2C(type, data);
                    });
        }

        public RawS2C {
            data = data == null ? new byte[0] : data.clone();
        }

        @Override
        public byte[] data() {
            return data.clone();
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return payloadType;
        }
    }

    private AxiomPayloads() {
    }

    private static void writeEnable(RegistryFriendlyByteBuf buffer, EnableS2C payload) {
        buffer.writeBoolean(payload.enabled());
        if (!payload.enabled()) {
            return;
        }
        buffer.writeByte(0); // ServerConfig format version
        buffer.writeVarInt(payload.blueprintVersion());
        buffer.writeInt(payload.tunnelSplitSize());
        buffer.writeInt(payload.maximumTunnelPacketSize());
        buffer.writeVarInt(0); // blocks with custom data
        buffer.writeVarInt(0); // ignore-rotation set
        buffer.writeVarInt(payload.supportedPackets().size());
        for (Identifier id : payload.supportedPackets()) {
            buffer.writeIdentifier(id);
        }
    }

    private static EnableS2C readEnable(RegistryFriendlyByteBuf buffer) {
        final boolean enabled = buffer.readBoolean();
        if (!enabled) {
            return new EnableS2C(false, 0, 0, 0, List.of());
        }
        buffer.readByte();
        final int blueprint = buffer.readVarInt();
        final int split = buffer.readInt();
        final int maximum = buffer.readInt();
        final int customBlocks = buffer.readVarInt();
        for (int i = 0; i < customBlocks; i++) {
            buffer.readIdentifier();
        }
        final int ignored = buffer.readVarInt();
        for (int i = 0; i < ignored; i++) {
            buffer.readIdentifier();
        }
        final int count = buffer.readVarInt();
        final List<Identifier> ids = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            ids.add(buffer.readIdentifier());
        }
        return new EnableS2C(true, blueprint, split, maximum, ids);
    }
}

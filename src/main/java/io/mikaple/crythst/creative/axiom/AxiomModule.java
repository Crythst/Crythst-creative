package io.mikaple.crythst.creative.axiom;

import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.axiom.protocol.AxiomActions;
import io.mikaple.crythst.creative.axiom.protocol.AxiomClientProtocol;
import io.mikaple.crythst.creative.axiom.protocol.AxiomViaVersion;
import io.mikaple.crythst.creative.axiom.protocol.AxiomAnnotationActions;
import io.mikaple.crythst.creative.axiom.protocol.AxiomBlockActions;
import io.mikaple.crythst.creative.axiom.protocol.AxiomBufferHandler;
import io.mikaple.crythst.creative.axiom.protocol.AxiomBlueprintShare;
import io.mikaple.crythst.creative.axiom.protocol.AxiomChunkResponse;
import io.mikaple.crythst.creative.axiom.protocol.AxiomEntityActions;
import io.mikaple.crythst.creative.axiom.protocol.AxiomMarkerActions;
import io.mikaple.crythst.creative.axiom.protocol.AxiomPayloads;
import io.mikaple.crythst.creative.axiom.protocol.AxiomTunnel;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import io.mikaple.crythst.creative.core.CreativeModule;
import io.mikaple.crythst.creative.core.permission.VanillaPermissions;
import io.mikaple.crythst.creative.axiom.protocol.AxiomPermissions;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Minimal Axiom 6.x server protocol bridge: handshake, enable and goodbye.
 *
 * <p>This is the protocol foundation only. Block buffers, tunnel payloads,
 * blueprints and entity/world-property packets are not advertised as supported
 * until their handlers are implemented, so the client will not send them.</p>
 */
public final class AxiomModule implements CreativeModule {
    private static final Map<UUID, Long> PENDING = new ConcurrentHashMap<>();
    private static final Set<UUID> ACTIVE = ConcurrentHashMap.newKeySet();
    private static int ticker;
    private static int dispatchTicker;

    @Override
    public String id() {
        return "axiom";
    }

    @Override
    public void initialize() {
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT
                && FabricLoader.getInstance().isModLoaded("axiom")) {
            // The Axiom client jar also contains a server-side implementation
            // (used by integrated servers). Running our receiver as well would
            // create two pending handshakes and make the client reply to the
            // wrong id. Let Axiom handle its own integrated server.
            CrythstCreative.LOGGER.info(
                    "Axiom mod present; skipping the Crythst Axiom server bridge");
            return;
        }
        PayloadTypeRegistry.serverboundPlay().register(AxiomPayloads.HelloC2S.TYPE,
                AxiomPayloads.HelloC2S.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(AxiomPayloads.HelloS2C.TYPE,
                AxiomPayloads.HelloS2C.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(AxiomPayloads.EnableS2C.TYPE,
                AxiomPayloads.EnableS2C.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(AxiomPayloads.GoodbyeS2C.TYPE,
                AxiomPayloads.GoodbyeS2C.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(
                AxiomPayloads.RawC2S.SET_BUFFER, AxiomPayloads.RawC2S.SET_BUFFER_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(
                AxiomPayloads.RawC2S.TUNNEL, AxiomPayloads.RawC2S.TUNNEL_CODEC);

        ServerPlayNetworking.registerGlobalReceiver(AxiomPayloads.HelloC2S.TYPE,
                (payload, context) -> handleHello(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(AxiomPayloads.RawC2S.SET_BUFFER,
                (payload, context) -> {
                    if (ACTIVE.contains(context.player().getUUID())) {
                        AxiomBufferHandler.handle(context.player(), payload.data());
                    }
                });
        ServerPlayNetworking.registerGlobalReceiver(AxiomPayloads.RawC2S.TUNNEL,
                (payload, context) -> {
                    if (ACTIVE.contains(context.player().getUUID())) {
                        AxiomTunnel.handle(context.player(), payload.data());
                    }
                });
        registerC2S(AxiomPayloads.RawC2S.SET_BLOCK, AxiomActions::setBlock);
        registerC2S(AxiomPayloads.RawC2S.SET_GAMEMODE, AxiomActions::setGamemode);
        registerC2S(AxiomPayloads.RawC2S.SET_FLY_SPEED, AxiomActions::setFlySpeed);
        registerC2S(AxiomPayloads.RawC2S.TELEPORT, AxiomActions::teleport);
        registerC2S(AxiomPayloads.RawC2S.SET_WORLD_TIME, AxiomActions::setWorldTime);
        registerC2S(AxiomPayloads.RawC2S.SET_NO_PHYSICAL_TRIGGER,
                AxiomActions::setNoPhysicalTrigger);
        registerC2S(AxiomPayloads.RawC2S.SET_WORLD_PROPERTY, AxiomActions::setWorldProperty);
        registerC2S(AxiomPayloads.RawC2S.REQUEST_CHUNK_DATA, AxiomChunkResponse::handle);
        registerC2S(AxiomPayloads.RawC2S.REQUEST_ENTITY_DATA, AxiomEntityActions::requestData);
        registerC2S(AxiomPayloads.RawC2S.SPAWN_ENTITY, AxiomEntityActions::spawn);
        registerC2S(AxiomPayloads.RawC2S.MANIPULATE_ENTITY, AxiomEntityActions::manipulate);
        registerC2S(AxiomPayloads.RawC2S.DELETE_ENTITY, AxiomEntityActions::delete);
        registerC2S(AxiomPayloads.RawC2S.UPLOAD_BLUEPRINT, AxiomBlueprintShare::upload);
        registerC2S(AxiomPayloads.RawC2S.REQUEST_BLUEPRINT, AxiomBlueprintShare::request);
        registerC2S(AxiomPayloads.RawC2S.MARKER_NBT_REQUEST, AxiomMarkerActions::request);
        registerC2S(AxiomPayloads.RawC2S.ANNOTATION_UPDATE, AxiomAnnotationActions::update);
        registerC2S(AxiomPayloads.RawC2S.TICK_BLOCKS, AxiomBlockActions::tickBlocks);
        registerC2S(AxiomPayloads.RawC2S.FIX_AREA, AxiomBlockActions::fixArea);
        for (var type : java.util.List.of(
                AxiomPayloads.RawS2C.RESTRICTIONS,
                AxiomPayloads.RawS2C.UPDATE_DISPATCH,
                AxiomPayloads.RawS2C.RESPONSE_CHUNK_DATA,
                AxiomPayloads.RawS2C.RESPONSE_ENTITY_DATA,
                AxiomPayloads.RawS2C.RESPONSE_BLUEPRINT,
                AxiomPayloads.RawS2C.BLUEPRINT_MANIFEST,
                AxiomPayloads.RawS2C.ACK_WORLD_PROPERTIES,
                AxiomPayloads.RawS2C.SET_WORLD_PROPERTY,
                AxiomPayloads.RawS2C.REGISTER_WORLD_PROPERTIES,
                AxiomPayloads.RawS2C.MARKER_DATA,
                AxiomPayloads.RawS2C.MARKER_NBT_RESPONSE,
                AxiomPayloads.RawS2C.ANNOTATION_UPDATE,
                AxiomPayloads.RawS2C.ADD_SERVER_HEIGHTMAP)) {
            PayloadTypeRegistry.clientboundPlay().register(type,
                    AxiomPayloads.RawS2C.codec(type));
        }
        ServerTickEvents.END_SERVER_TICK.register(server -> tick(server.getPlayerList()
                .getPlayers()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            PENDING.remove(handler.player.getUUID());
            ACTIVE.remove(handler.player.getUUID());
            AxiomTunnel.clear(handler.player.getUUID());
            AxiomActions.clear(handler.player.getUUID());
            AxiomClientProtocol.clear(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PENDING.clear();
            ACTIVE.clear();
            AxiomTunnel.clearAll();
            AxiomBlueprintShare.clear();
            AxiomClientProtocol.clearAll();
            ticker = 0;
            dispatchTicker = 0;
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, selection) ->
                AxiomCommands.register(dispatcher));
    }

    private static void registerC2S(net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<AxiomPayloads.RawC2S> type,
                                    java.util.function.BiConsumer<ServerPlayer, byte[]> handler) {
        PayloadTypeRegistry.serverboundPlay().register(type,
                AxiomPayloads.RawC2S.codec(type));
        ServerPlayNetworking.registerGlobalReceiver(type, (payload, context) -> {
            if (ACTIVE.contains(context.player().getUUID())) {
                handler.accept(context.player(), payload.data());
            }
        });
    }

    private static void tick(List<ServerPlayer> players) {
        final AxiomConfig config = AxiomConfigs.get();
        if (!config.enabled) {
            return;
        }
        // Axiom clients stop sending edits when their dispatch budget hits
        // zero. AxiomPaper replenishes it every tick; we top it up once per
        // second, which is enough for normal building while keeping traffic low.
        if (++dispatchTicker % 20 == 0) {
            for (ServerPlayer player : players) {
                if (ACTIVE.contains(player.getUUID())) {
                    AxiomActions.sendDispatch(player, 1024, 20480);
                }
            }
        }
        for (ServerPlayer player : players) {
            if (ACTIVE.contains(player.getUUID()) || PENDING.containsKey(player.getUUID())
                    || !ServerPlayNetworking.canSend(player, AxiomPayloads.HelloS2C.TYPE)) {
                continue;
            }
            sendHandshake(player);
        }
    }

    private static void sendHandshake(ServerPlayer player) {
        AxiomClientProtocol.clear(player.getUUID());
        final long handshakeId = ThreadLocalRandom.current().nextLong();
        PENDING.put(player.getUUID(), handshakeId);
        CrythstCreative.LOGGER.info("Sending Axiom handshake {} to {}",
                handshakeId, player.getScoreboardName());
        ServerPlayNetworking.send(player, new AxiomPayloads.HelloS2C(handshakeId));
    }

    /** Clears pending/active state and sends a fresh handshake. */
    public static boolean forceHandshake(ServerPlayer player) {
        if (player == null || !AxiomConfigs.get().enabled
                || !ServerPlayNetworking.canSend(player, AxiomPayloads.HelloS2C.TYPE)
                || !canUse(player)) {
            return false;
        }
        PENDING.remove(player.getUUID());
        ACTIVE.remove(player.getUUID());
        sendHandshake(player);
        return true;
    }

    /** Whether the player satisfies the configured Axiom permission gate. */
    public static boolean canUseAxiom(ServerPlayer player) {
        return player != null && AxiomConfigs.get().enabled && canUse(player);
    }

    /** Whether the client advertises the Axiom hello channel. */
    public static boolean hasAxiomClient(ServerPlayer player) {
        return player != null
                && ServerPlayNetworking.canSend(player, AxiomPayloads.HelloS2C.TYPE);
    }

    private static void handleHello(ServerPlayer player, AxiomPayloads.HelloC2S hello) {
        final AxiomConfig config = AxiomConfigs.get();
        if (!config.enabled) {
            return;
        }
        if (!canUse(player)) {
            // Complete the handshake anyway and send empty restrictions. The
            // client then knows explicitly that it has no capabilities instead
            // of guessing or retrying the handshake forever.
            CrythstCreative.LOGGER.info(
                    "Axiom handshake for {} is restricted (missing axiom.use permission)",
                    player.getScoreboardName());
        }
        CrythstCreative.LOGGER.info(
                "Axiom hello from {}: api={}, data={}, protocol={}, handshake={}",
                player.getScoreboardName(), hello.apiVersion(), hello.dataVersion(),
                hello.protocolVersion(), hello.handshakeId());
        if (hello.apiVersion() != config.apiVersion) {
            goodbye(player, "Unsupported Axiom API: " + hello.apiVersion()
                    + " (expected " + config.apiVersion + ")");
            return;
        }
        final Long expected = PENDING.remove(player.getUUID());
        if (expected == null || expected.longValue() != hello.handshakeId()) {
            goodbye(player, "Invalid or expired Axiom handshake (server expected "
                    + expected + ", client sent " + hello.handshakeId() + ")");
            return;
        }
        if (hello.protocolVersion() != SharedConstants.getProtocolVersion()) {
            if (!config.supportViaVersion
                    || !FabricLoader.getInstance().isModLoaded("viaversion")
                    || !AxiomViaVersion.prepare(player, hello.protocolVersion())) {
                goodbye(player, "Protocol mismatch: client " + hello.protocolVersion()
                        + ", server " + SharedConstants.getProtocolVersion());
                return;
            }
            CrythstCreative.LOGGER.warn(
                    "Axiom ViaVersion active for {}: client protocol {}, server protocol {}; "
                            + "using ViaVersion block mappings", player.getScoreboardName(),
                    hello.protocolVersion(), SharedConstants.getProtocolVersion());
        } else {
            AxiomClientProtocol.set(player, SharedConstants.getProtocolVersion(), null, 0);
        }
        if (hello.dataVersion() != SharedConstants.getCurrentVersion().dataVersion().version()) {
            // Axiom only requires the protocol version to match; data version
            // is informational for its datafixers. Do not fail the handshake.
            CrythstCreative.LOGGER.warn(
                    "Axiom data version differs for {}: client {}, server {}",
                    player.getScoreboardName(), hello.dataVersion(),
                    SharedConstants.getCurrentVersion().dataVersion().version());
        }
        ACTIVE.add(player.getUUID());
        ServerPlayNetworking.send(player, new AxiomPayloads.EnableS2C(true,
                config.blueprintVersion, config.tunnelSplitSize,
                config.maximumTunnelPacketSize, List.of(
                        AxiomPayloads.RawC2S.SET_BUFFER.id(),
                        AxiomPayloads.RawC2S.TUNNEL.id(),
                        AxiomPayloads.RawC2S.SET_BLOCK.id(),
                        AxiomPayloads.RawC2S.SET_GAMEMODE.id(),
                        AxiomPayloads.RawC2S.SET_FLY_SPEED.id(),
                        AxiomPayloads.RawC2S.TELEPORT.id(),
                        AxiomPayloads.RawC2S.SET_WORLD_TIME.id(),
                        AxiomPayloads.RawC2S.SET_NO_PHYSICAL_TRIGGER.id(),
                        AxiomPayloads.RawC2S.SET_WORLD_PROPERTY.id(),
                        AxiomPayloads.RawC2S.REQUEST_CHUNK_DATA.id(),
                        AxiomPayloads.RawC2S.REQUEST_ENTITY_DATA.id(),
                        AxiomPayloads.RawC2S.SPAWN_ENTITY.id(),
                        AxiomPayloads.RawC2S.MANIPULATE_ENTITY.id(),
                        AxiomPayloads.RawC2S.DELETE_ENTITY.id(),
                        AxiomPayloads.RawC2S.UPLOAD_BLUEPRINT.id(),
                        AxiomPayloads.RawC2S.REQUEST_BLUEPRINT.id(),
                        AxiomPayloads.RawC2S.MARKER_NBT_REQUEST.id(),
                        AxiomPayloads.RawC2S.ANNOTATION_UPDATE.id(),
                        AxiomPayloads.RawC2S.TICK_BLOCKS.id(),
                        AxiomPayloads.RawC2S.FIX_AREA.id())));
        AxiomActions.sendRestrictions(player);
        VanillaPermissions.sync(player);
        AxiomBlueprintShare.sendManifest(player.level().getServer());
        CrythstCreative.LOGGER.info("Axiom handshake completed for {}", player.getScoreboardName());
    }

    private static void goodbye(ServerPlayer player, String reason) {
        if (ServerPlayNetworking.canSend(player, AxiomPayloads.GoodbyeS2C.TYPE)) {
            ServerPlayNetworking.send(player, new AxiomPayloads.GoodbyeS2C(reason));
        }
        PENDING.remove(player.getUUID());
        ACTIVE.remove(player.getUUID());
        AxiomClientProtocol.clear(player.getUUID());
        CrythstCreative.LOGGER.info("Axiom rejected {}: {}", player.getScoreboardName(), reason);
    }

    private static boolean canUse(ServerPlayer player) {
        final AxiomConfig config = AxiomConfigs.get();
        return !config.requirePermission || AxiomPermissions.allowed(player, "axiom.use");
    }

    /** Visible for diagnostics. */
    public static boolean isActive(ServerPlayer player) {
        return ACTIVE.contains(player.getUUID());
    }
}

package io.mikaple.crythst.creative.axiom;

import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.axiom.protocol.AxiomBufferHandler;
import io.mikaple.crythst.creative.axiom.protocol.AxiomPayloads;
import io.mikaple.crythst.creative.axiom.protocol.AxiomTunnel;
import io.mikaple.crythst.creative.core.CreativeModule;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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

    @Override
    public String id() {
        return "axiom";
    }

    @Override
    public void initialize() {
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
        ServerTickEvents.END_SERVER_TICK.register(server -> tick(server.getPlayerList()
                .getPlayers()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            PENDING.remove(handler.player.getUUID());
            ACTIVE.remove(handler.player.getUUID());
            AxiomTunnel.clear(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PENDING.clear();
            ACTIVE.clear();
            AxiomTunnel.clearAll();
            ticker = 0;
        });
    }

    private static void tick(List<ServerPlayer> players) {
        final AxiomConfig config = AxiomConfigs.get();
        if (!config.enabled || ++ticker % config.handshakeIntervalTicks != 0) {
            return;
        }
        for (ServerPlayer player : players) {
            if (ACTIVE.contains(player.getUUID()) || !canUse(player)
                    || !ServerPlayNetworking.canSend(player, AxiomPayloads.HelloS2C.TYPE)) {
                continue;
            }
            final long handshakeId = ThreadLocalRandom.current().nextLong();
            PENDING.put(player.getUUID(), handshakeId);
            ServerPlayNetworking.send(player, new AxiomPayloads.HelloS2C(handshakeId));
        }
    }

    private static void handleHello(ServerPlayer player, AxiomPayloads.HelloC2S hello) {
        final AxiomConfig config = AxiomConfigs.get();
        if (!config.enabled) {
            return;
        }
        if (!canUse(player)) {
            goodbye(player, "Missing axiom.use permission");
            return;
        }
        if (hello.apiVersion() != config.apiVersion) {
            goodbye(player, "Unsupported Axiom API: " + hello.apiVersion()
                    + " (expected " + config.apiVersion + ")");
            return;
        }
        final Long expected = PENDING.remove(player.getUUID());
        if (expected == null || expected.longValue() != hello.handshakeId()) {
            goodbye(player, "Invalid or expired Axiom handshake");
            return;
        }
        if (hello.protocolVersion() != SharedConstants.getProtocolVersion()) {
            goodbye(player, "Protocol mismatch: client " + hello.protocolVersion()
                    + ", server " + SharedConstants.getProtocolVersion());
            return;
        }
        if (hello.dataVersion() != SharedConstants.getCurrentVersion().dataVersion().version()) {
            goodbye(player, "Data version mismatch: client " + hello.dataVersion()
                    + ", server " + SharedConstants.getCurrentVersion().dataVersion().version());
            return;
        }
        ACTIVE.add(player.getUUID());
        ServerPlayNetworking.send(player, new AxiomPayloads.EnableS2C(true,
                config.blueprintVersion, config.tunnelSplitSize,
                config.maximumTunnelPacketSize, List.of(
                        AxiomPayloads.RawC2S.SET_BUFFER.id(),
                        AxiomPayloads.RawC2S.TUNNEL.id())));
        CrythstCreative.LOGGER.info("Axiom handshake completed for {}", player.getScoreboardName());
    }

    private static void goodbye(ServerPlayer player, String reason) {
        if (ServerPlayNetworking.canSend(player, AxiomPayloads.GoodbyeS2C.TYPE)) {
            ServerPlayNetworking.send(player, new AxiomPayloads.GoodbyeS2C(reason));
        }
        PENDING.remove(player.getUUID());
        ACTIVE.remove(player.getUUID());
        CrythstCreative.LOGGER.info("Axiom rejected {}: {}", player.getScoreboardName(), reason);
    }

    private static boolean canUse(ServerPlayer player) {
        final AxiomConfig config = AxiomConfigs.get();
        return !config.requirePermission || CreativePermissions.allowed(player, "axiom.use");
    }

    /** Visible for diagnostics. */
    public static boolean isActive(ServerPlayer player) {
        return ACTIVE.contains(player.getUUID());
    }
}

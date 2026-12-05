package io.mikaple.crythst.creative.axiom.protocol;

import io.mikaple.crythst.creative.axiom.AxiomModule;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** Relays Axiom annotation updates to other active Axiom clients. */
public final class AxiomAnnotationActions {
    private AxiomAnnotationActions() {
    }

    public static void update(ServerPlayer player, byte[] data) {
        if (!CreativePermissions.allowed(player, "axiom.annotation.create")) {
            return;
        }
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            final int length = Math.min(256, Math.max(0, buffer.readVarInt()));
            for (int i = 0; i < length; i++) {
                // Consume annotation actions conservatively; the relay below
                // sends the original payload unchanged.
                buffer.readByte();
                final int remaining = buffer.readableBytes();
                if (remaining <= 0) {
                    break;
                }
                // Actions are variable length; without a full schema parser it
                // is safer to stop consuming and relay the original bytes.
                buffer.readerIndex(buffer.writerIndex());
            }
        } catch (RuntimeException ignored) {
        }
        // Send the exact original payload to every active client.
        for (ServerPlayer target : player.level().getServer().getPlayerList().getPlayers()) {
            if (AxiomModule.isActive(target)) {
                AxiomActions.send(target, AxiomPayloads.RawS2C.ANNOTATION_UPDATE, data);
            }
        }
    }
}

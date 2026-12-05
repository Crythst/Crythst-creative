package io.mikaple.crythst.creative.axiom.protocol;

import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.netty.buffer.Unpooled;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.item.component.CustomData;

/** Minimal Axiom marker NBT request (markers are opt-in on the client side). */
public final class AxiomMarkerActions {
    private AxiomMarkerActions() {
    }

    public static void request(ServerPlayer player, byte[] data) {
        if (!CreativePermissions.allowed(player, "axiom.entity.requestdata")) {
            return;
        }
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            final java.util.UUID uuid = buffer.readUUID();
            buffer.readVarInt(); // reason
            if (!(player.level().getEntity(uuid) instanceof Marker marker)) {
                return;
            }
            final CustomData custom = marker.get(DataComponents.CUSTOM_DATA);
            final CompoundTag tag = custom == null ? new CompoundTag() : custom.copyTag();
            final FriendlyByteBuf response = new FriendlyByteBuf(Unpooled.buffer());
            response.writeUUID(uuid);
            response.writeNbt(tag);
            AxiomActions.send(player, AxiomPayloads.RawS2C.MARKER_NBT_RESPONSE, response);
        } catch (RuntimeException ignored) {
        }
    }
}

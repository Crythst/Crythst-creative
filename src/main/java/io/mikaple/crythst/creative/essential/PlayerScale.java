package io.mikaple.crythst.creative.essential;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Resizes players through the vanilla scale attribute (no Pehkui dependency). */
public final class PlayerScale {
    public static final double DEFAULT = 1.0D;
    public static final double MIN = 0.5D;
    public static final double MAX = 5.0D;

    private PlayerScale() {
    }

    public static void applyStored(ServerPlayer player) {
        final String key = player.getUUID().toString();
        if (EssentialStore.hasResizeScale(key)) {
            apply(player, EssentialStore.resizeScale(key), false);
        }
    }

    public static boolean apply(ServerPlayer player, double scale, boolean save) {
        final AttributeInstance attribute = player.getAttribute(Attributes.SCALE);
        if (attribute == null) {
            return false;
        }
        attribute.setBaseValue(Math.clamp(scale, MIN, MAX));
        player.refreshDimensions();
        if (save) {
            EssentialStore.setResizeScale(player.getUUID().toString(),
                    Math.clamp(scale, MIN, MAX));
        }
        return true;
    }

    public static double current(ServerPlayer player) {
        final AttributeInstance attribute = player.getAttribute(Attributes.SCALE);
        return attribute == null ? player.getScale() : attribute.getValue();
    }
}

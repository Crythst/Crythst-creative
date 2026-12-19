package io.mikaple.crythst.creative.core.config;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.gamerules.GameRules;

/** Applies the creative server's default game rules. */
public final class CreativeGameRules {
    private CreativeGameRules() {
    }

    /** Enables keep-inventory on start unless the config turns the default off. */
    public static void applyDefaults(MinecraftServer server) {
        applyDefaults(server.getGameRules(), CreativeConfigs.get(), server);
    }

    public static void applyDefaults(GameRules rules, CreativeConfig config,
                                     MinecraftServer server) {
        if (rules == null || config == null || !config.defaultKeepInventory) {
            return;
        }
        if (!Boolean.TRUE.equals(rules.get(GameRules.KEEP_INVENTORY))) {
            rules.set(GameRules.KEEP_INVENTORY, true, server);
        }
    }
}

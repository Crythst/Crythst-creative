package io.mikaple.crythst.creative;

import io.mikaple.crythst.creative.core.CreativeModules;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Crythst Creative entry point.
 *
 * <p>The mod is a creative-building suite layered on Crythst's world-edit
 * primitives. Keep this class small: every feature registers itself through
 * the module registry so server-only, client-only and optional modules can be
 * enabled independently.</p>
 */
public final class CrythstCreative implements ModInitializer {
    public static final String MOD_ID = "crythst_creative";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        CreativeModules.initialize();
        LOGGER.info("Crythst Creative initialized");
    }
}

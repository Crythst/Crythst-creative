package io.mikaple.crythst.creative.core.compat;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Runtime check for the optional {@code crythst_quasar} add-on.
 *
 * <p>Quasar now owns the physics modules; blueprint/schematic APIs live in
 * Crythst core. Keep references to Quasar-only physics types behind
 * {@link #available()} checks so the mod still loads without Quasar.</p>
 */
public final class QuasarSupport {
    public static final String MOD_ID = "crythst_quasar";
    private static final boolean AVAILABLE = detect();

    private QuasarSupport() {
    }

    public static boolean available() {
        return AVAILABLE;
    }

    private static boolean detect() {
        if (FabricLoader.getInstance().isModLoaded(MOD_ID)) {
            return true;
        }
        // Unit tests and some custom launch setups do not expose the mod list;
        // fall back to the presence of Quasar's API classes.
        try {
            Class.forName("io.mikaple.crythst.api.physics.boundary.RegionBoundaries", false,
                    QuasarSupport.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError ignored) {
            return false;
        }
    }
}

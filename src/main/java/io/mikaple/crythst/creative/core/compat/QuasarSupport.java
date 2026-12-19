package io.mikaple.crythst.creative.core.compat;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Runtime check for the optional {@code crythst_quasar} add-on.
 *
 * <p>Keep references to Quasar-only types behind {@link #available()} checks
 * (or in dedicated adapter classes) so the mod still loads without Quasar.</p>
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
            Class.forName("io.mikaple.crythst.api.blueprint.Blueprint", false,
                    QuasarSupport.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError ignored) {
            return false;
        }
    }
}

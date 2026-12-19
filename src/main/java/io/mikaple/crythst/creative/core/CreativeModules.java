package io.mikaple.crythst.creative.core;

import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.core.chat.ChatFormatModule;
import io.mikaple.crythst.creative.core.display.TabListModule;
import io.mikaple.crythst.creative.core.permission.VanillaPermissionsModule;
import io.mikaple.crythst.creative.arceon.ArceonModule;
import io.mikaple.crythst.creative.auth.AuthModule;
import io.mikaple.crythst.creative.ast.AstModule;
import io.mikaple.crythst.creative.axiom.AxiomModule;
import io.mikaple.crythst.creative.blueprint.BlueprintModule;
import io.mikaple.crythst.creative.brush.BrushModule;
import io.mikaple.crythst.creative.favs.FavsModule;
import io.mikaple.crythst.creative.ezedits.EzEditsModule;
import io.mikaple.crythst.creative.gobrush.GoBrushModule;
import io.mikaple.crythst.creative.gopaint.GoPaintModule;
import io.mikaple.crythst.creative.essential.EssentialModule;
import io.mikaple.crythst.creative.gsit.GSitModule;
import io.mikaple.crythst.creative.menu.MenuModule;
import io.mikaple.crythst.creative.plot.PlotModule;
import io.mikaple.crythst.creative.plot.tick.PlotTickModule;
import io.mikaple.crythst.creative.servux.ServuxModule;
import io.mikaple.crythst.creative.worldedit.WorldEditModule;

import java.util.ArrayList;
import java.util.List;

/**
 * Ordered feature-module registry.
 *
 * <p>Every port (WorldEdit, Axiom, GoBrush, VoxelSniper, PlotSquared) is a
 * module that only contributes commands, listeners and data on top of the
 * shared core. Modules are initialized once and must not depend on one another
 * directly; shared behaviour lives in {@code core}.</p>
 */
public final class CreativeModules {
    private static final List<CreativeModule> MODULES = List.of(
            new WorldEditModule(),
            new BrushModule(),
            new FavsModule(),
            new GoBrushModule(),
            new BlueprintModule(),
            new AxiomModule(),
            new AstModule(),
            new ArceonModule(),
            new EzEditsModule(),
            new GoPaintModule(),
            new AuthModule(),
            new PlotModule(),
            new PlotTickModule(),
            new EssentialModule(),
            new GSitModule(),
            new MenuModule(),
            new ServuxModule(),
            new ChatFormatModule(),
            new TabListModule(),
            new VanillaPermissionsModule()
    );
    private static final List<CreativeModule> INITIALIZED = new ArrayList<>();
    private static boolean initialized;

    private CreativeModules() {
    }

    public static synchronized void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        for (CreativeModule module : MODULES) {
            try {
                module.initialize();
                INITIALIZED.add(module);
                CrythstCreative.LOGGER.info("Creative module enabled: {}", module.id());
            } catch (RuntimeException error) {
                CrythstCreative.LOGGER.error("Creative module failed: {}", module.id(), error);
            }
        }
    }

    public static synchronized List<CreativeModule> initialized() {
        return List.copyOf(INITIALIZED);
    }
}

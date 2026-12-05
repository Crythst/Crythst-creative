package io.mikaple.crythst.creative.arceon;

import io.mikaple.crythst.creative.brush.BrushRegistry;
import io.mikaple.crythst.creative.brush.CropBrush;
import io.mikaple.crythst.creative.brush.RevolveBrush;
import io.mikaple.crythst.creative.brush.VineBrush;
import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/** Arceon-style building tools. */
public final class ArceonModule implements CreativeModule {
    @Override
    public String id() {
        return "arceon";
    }

    @Override
    public void initialize() {
        BrushRegistry.register(new VineBrush(), "vine", "vines");
        BrushRegistry.register(new CropBrush(), "crop", "crops");
        BrushRegistry.register(new RevolveBrush(), "revolve", "rev");
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, selection) ->
                ArceonCommands.register(dispatcher));
    }
}

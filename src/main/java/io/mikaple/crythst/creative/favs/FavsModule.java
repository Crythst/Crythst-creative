package io.mikaple.crythst.creative.favs;

import io.mikaple.crythst.creative.brush.BrushRegistry;
import io.mikaple.crythst.creative.brush.TreeBrush;
import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/** FastAsyncVoxelSniper-compatible command aliases over the shared brush core. */
public final class FavsModule implements CreativeModule {
    @Override
    public String id() {
        return "favs";
    }

    @Override
    public void initialize() {
        // Registered here rather than in BrushRegistry so FAVS owns its brush
        // catalog while still sharing the common brush engine.
        BrushRegistry.register(new TreeBrush(), "tree", "voxel-tree", "sniper-tree");
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                FavsCommands.register(dispatcher));
    }
}

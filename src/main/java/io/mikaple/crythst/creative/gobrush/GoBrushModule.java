package io.mikaple.crythst.creative.gobrush;

import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

/** GoBrush-compatible heightmap brush module. */
public final class GoBrushModule implements CreativeModule {
    @Override
    public String id() {
        return "gobrush";
    }

    @Override
    public void initialize() {
        HeightmapRegistry.ensureLoaded();
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                GoBrushCommands.register(dispatcher));
        UseBlockCallback.EVENT.register(GoBrushListener::useBlock);
    }
}

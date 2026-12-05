package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

/** Registers brush commands and the brush-use listener. */
public final class BrushModule implements CreativeModule {
    @Override
    public String id() {
        return "brush";
    }

    @Override
    public void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                BrushCommands.register(dispatcher));
        UseBlockCallback.EVENT.register(BrushListener::useBlock);
    }
}

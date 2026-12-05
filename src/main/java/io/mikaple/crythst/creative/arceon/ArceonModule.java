package io.mikaple.crythst.creative.arceon;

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
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, selection) ->
                ArceonCommands.register(dispatcher));
    }
}

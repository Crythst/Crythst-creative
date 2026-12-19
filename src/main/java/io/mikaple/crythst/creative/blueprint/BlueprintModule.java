package io.mikaple.crythst.creative.blueprint;

import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/** Multi-format blueprint/schematic commands. */
public final class BlueprintModule implements CreativeModule {
    @Override
    public String id() {
        return "blueprint";
    }

    @Override
    public void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                BlueprintCommands.register(dispatcher));
    }
}

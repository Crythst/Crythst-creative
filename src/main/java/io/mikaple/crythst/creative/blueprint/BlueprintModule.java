package io.mikaple.crythst.creative.blueprint;

import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.core.CreativeModule;
import io.mikaple.crythst.creative.core.compat.QuasarSupport;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/** Multi-format blueprint/schematic commands. */
public final class BlueprintModule implements CreativeModule {
    @Override
    public String id() {
        return "blueprint";
    }

    @Override
    public void initialize() {
        if (!QuasarSupport.available()) {
            CrythstCreative.LOGGER.info(
                    "Crythst-quasar not installed; blueprint/schematic commands disabled");
            return;
        }
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                BlueprintCommands.register(dispatcher));
    }
}

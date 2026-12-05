package io.mikaple.crythst.creative.ezedits;

import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/** ezEdits-style selection tools. */
public final class EzEditsModule implements CreativeModule {
    @Override
    public String id() {
        return "ezedits";
    }

    @Override
    public void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, selection) ->
                EzEditsCommands.register(dispatcher));
    }
}

package io.mikaple.crythst.creative.menu;

import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/** Server-side compact menu command and Shift+F opener. */
public final class MenuModule implements CreativeModule {
    @Override
    public String id() {
        return "menu";
    }

    @Override
    public void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, selection) ->
                MenuCommands.register(dispatcher));
    }
}

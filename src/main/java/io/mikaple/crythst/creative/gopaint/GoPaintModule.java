package io.mikaple.crythst.creative.gopaint;

import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/** goPaint-style surface painting controls over the shared brush engine. */
public final class GoPaintModule implements CreativeModule {
    @Override
    public String id() {
        return "gopaint";
    }

    @Override
    public void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, selection) ->
                GoPaintCommands.register(dispatcher));
    }
}

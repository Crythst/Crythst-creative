package io.mikaple.crythst.creative.ast;

import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/** Armor Stand Tools command surface. */
public final class AstModule implements CreativeModule {
    @Override
    public String id() {
        return "ast";
    }

    @Override
    public void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, selection) ->
                AstCommands.register(dispatcher, registry));
    }
}

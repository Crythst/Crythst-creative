package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.core.command.CommandGate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shared interception for server-side prefixed command execution (console,
 * command blocks, menu helpers and elevated command dispatch).
 */
@Mixin(Commands.class)
public abstract class CommandsMixin {
    @Inject(method = "performPrefixedCommand", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$interceptPrefixedCommand(CommandSourceStack source,
                                                          String command,
                                                          CallbackInfo callback) {
        if (CommandGate.intercept((Commands) (Object) this, source, command)) {
            callback.cancel();
        }
    }
}

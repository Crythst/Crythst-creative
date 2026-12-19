package io.mikaple.crythst.creative.mixin;

import com.mojang.brigadier.tree.CommandNode;
import io.mikaple.crythst.creative.core.command.CommandTreeAugmenter;
import net.minecraft.commands.SuggestionBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Map;

/** Sends the replaced vanilla command nodes in the per-player command tree. */
@Mixin(SuggestionBox.class)
public abstract class SuggestionBoxMixin {
    @Redirect(
            method = "toPacket",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/commands/SuggestionBox;fillUsableCommands(Lcom/mojang/brigadier/tree/CommandNode;Lcom/mojang/brigadier/tree/CommandNode;Ljava/lang/Object;Ljava/util/Map;)V"))
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void crythstCreative$fillUsableCommands(CommandNode root,
                                                           CommandNode output,
                                                           Object source,
                                                           Map map) {
        CommandTreeAugmenter.fillUsableCommands(root, output, source, map);
    }
}

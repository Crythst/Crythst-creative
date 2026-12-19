package io.mikaple.crythst.creative.core.chat;

import io.mikaple.crythst.creative.core.CreativeModule;
import io.mikaple.crythst.creative.auth.AuthService;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.network.chat.Component;

/**
 * Changes public player chat from vanilla {@code <name> message} to
 * {@code name > message}.
 */
public final class ChatFormatModule implements CreativeModule {
    @Override
    public String id() {
        return "chat-format";
    }

    @Override
    public void initialize() {
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> {
            if (sender.level().getServer() == null) {
                return true;
            }
            final Component formatted = ChatFormat.formatComponent(
                    sender.getScoreboardName(), message.signedContent(),
                    AuthService.hoverLines(sender));
            sender.level().getServer().getPlayerList().broadcastSystemMessage(formatted, false);
            return false;
        });
    }
}

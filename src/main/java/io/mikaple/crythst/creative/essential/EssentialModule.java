package io.mikaple.crythst.creative.essential;

import io.mikaple.crythst.creative.core.CreativeModule;
import io.mikaple.crythst.creative.core.command.ReplacedVanillaCommands;
import io.mikaple.crythst.creative.core.config.CreativeGameRules;
import io.mikaple.crythst.creative.core.message.Messages;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;

/** Essentials-style utility commands (no economy). */
public final class EssentialModule implements CreativeModule {
    @Override
    public String id() {
        return "essential";
    }

    @Override
    public void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, selection) -> {
            EssentialCommands.register(dispatcher);
            TeleportCommands.register(dispatcher);
            CollisionCommands.register(dispatcher);
            ResizeCommands.register(dispatcher);
            SocialCommands.register(dispatcher);
            ExtraUtilityCommands.register(dispatcher);
            GameModeCommands.register(dispatcher);
            ReplacedVanillaCommands.registerAliases(dispatcher);
            TeleportCommands.registerRoot(dispatcher);
        });

        ServerLifecycleEvents.SERVER_STARTED.register(CreativeGameRules::applyDefaults);

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer player) {
                EssentialRuntime.recordDeath(player);
            }
        });

        int[] ticker = {0};
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++ticker[0] % 20 == 0) {
                EssentialRuntime.tick(server);
            }
        });

        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> {
            if (EssentialRuntime.isAfk(sender)) {
                EssentialRuntime.toggleAfk(sender);
                if (sender.level().getServer() != null) {
                    sender.level().getServer().getPlayerList().broadcastSystemMessage(
                            Messages.info(sender.getScoreboardName()
                                    + " is no longer AFK"), false);
                }
            }
            return true;
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            PlayerEntityCollision.onJoin(handler.player);
            PlayerScale.applyStored(handler.player);
            EssentialRuntime.loadGod(handler.player);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
                PlayerScale.applyStored(newPlayer));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            EssentialRuntime.clear(handler.player.getUUID());
            UtilityCommandGate.clear(handler.player.getUUID());
            PlayerEntityCollision.clear(handler.player.getUUID());
            SocialCommands.clear(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            EssentialStore.clear();
            EssentialRuntime.clearAll();
            UtilityCommandGate.clearAll();
            PlayerEntityCollision.clearAll();
            SocialCommands.clearAll();
        });
    }
}

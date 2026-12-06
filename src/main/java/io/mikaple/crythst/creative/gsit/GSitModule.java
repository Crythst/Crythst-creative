package io.mikaple.crythst.creative.gsit;

import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** GSit-style right-click seats plus /sit, /lay and /spin. */
public final class GSitModule implements CreativeModule {
    @Override
    public String id() {
        return "gsit";
    }

    @Override
    public void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, selection) ->
                GSitCommands.register(dispatcher));

        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
                    || hand != InteractionHand.MAIN_HAND
                    || serverPlayer.isShiftKeyDown()
                    || serverPlayer.getVehicle() != null
                    || !serverPlayer.getMainHandItem().isEmpty()
                    || hit.getDirection() != Direction.UP
                    || serverPlayer.isSpectator()) {
                return InteractionResult.PASS;
            }
            final BlockState state = level.getBlockState(hit.getBlockPos());
            if (!(state.getBlock() instanceof StairBlock)
                    && !(state.getBlock() instanceof SlabBlock)) {
                return InteractionResult.PASS;
            }
            final double top = state.getShape(level, hit.getBlockPos())
                    .max(Direction.Axis.Y);
            if (top <= 0.0) {
                return InteractionResult.PASS;
            }
            final Vec3 seat = new Vec3(hit.getBlockPos().getX() + 0.5,
                    hit.getBlockPos().getY() + top,
                    hit.getBlockPos().getZ() + 0.5);
            return GSitRuntime.seatAt(serverPlayer, seat, GSitRuntime.Mode.SIT)
                    ? InteractionResult.SUCCESS : InteractionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(server ->
                GSitRuntime.tick(server.getPlayerList().getPlayers()));

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer player) {
                GSitRuntime.clear(player.getUUID());
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                GSitRuntime.clear(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> GSitRuntime.clearAll());
    }
}

package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;

import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Enforces the core plot flags without a chunk generator.
 *
 * <p>Only claimed regions are affected. Everything else is untouched. The
 * checks are intentionally narrow and flag-driven; new flag enforcement should
 * extend this class rather than adding another event listener.</p>
 */
public final class PlotProtection {
    private PlotProtection() {
    }

    /** Whether Axiom/command-style edits may change this position for the player. */
    public static boolean canModifyBlock(ServerPlayer player, Level level, BlockPos pos) {
        if (PlotPermissions.canBypass(player)) {
            return true;
        }
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) {
            return true;
        }
        if (PlotWorld.isPlotWorld(server) && PlotWorld.isInfrastructure(server, pos)) {
            return false;
        }
        final Plot plot = PlotManager.get(server).at(pos).orElse(null);
        if (plot == null) {
            return !PlotWorld.isPlotWorld(server);
        }
        return plot.booleanFlag("world.worldedit.allow")
                && plot.canBuild(player.getUUID(), player.getScoreboardName());
    }

    public static InteractionResult useBlock(Player player, Level level, InteractionHand hand,
                                             BlockHitResult hit) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
                || !CreativeDimensions.isEnabled(serverPlayer.level())) {
            return InteractionResult.PASS;
        }
        if (PlotWorld.isInfrastructure(serverPlayer.level(), hit.getBlockPos())
                && !PlotPermissions.canBypass(serverPlayer)) {
            return InteractionResult.FAIL;
        }
        final Plot plot = PlotManager.get(serverPlayer.level())
                .at(hit.getBlockPos()).orElse(null);
        if (plot == null) {
            return PlotWorld.isPlotWorld(serverPlayer.level())
                    ? InteractionResult.FAIL : InteractionResult.PASS;
        }
        if (PlotPermissions.canBypass(serverPlayer)) {
            return InteractionResult.PASS;
        }
        if (plot.isDenied(serverPlayer.getUUID(), serverPlayer.getScoreboardName())) {
            return InteractionResult.FAIL;
        }
        if (plot.canBuild(serverPlayer.getUUID(), serverPlayer.getScoreboardName())) {
            return InteractionResult.PASS;
        }
        if (serverPlayer.getMainHandItem().getItem() instanceof BlockItem blockItem) {
            return plot.allowsBlock("build.block.place.allowlist",
                    blockItem.getBlock().defaultBlockState())
                    ? InteractionResult.PASS : InteractionResult.FAIL;
        }
        final BlockState state = serverPlayer.level().getBlockState(hit.getBlockPos());
        if (plot.allowsBlock("interact.block.use.allowlist", state)
                || plot.booleanFlag("interact.device.allow")
                || (state.getBlock() instanceof net.minecraft.world.level.block.SignBlock
                && plot.booleanFlag("interact.sign.edit.allow"))) {
            return InteractionResult.PASS;
        }
        return InteractionResult.FAIL;
    }

    public static InteractionResult attackBlock(Player player, Level level, InteractionHand hand,
                                                BlockPos pos, net.minecraft.core.Direction direction) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
                || !CreativeDimensions.isEnabled(serverPlayer.level())) {
            return InteractionResult.PASS;
        }
        if (PlotWorld.isInfrastructure(serverPlayer.level(), pos)
                && !PlotPermissions.canBypass(serverPlayer)) {
            return InteractionResult.FAIL;
        }
        final Plot plot = PlotManager.get(serverPlayer.level()).at(pos).orElse(null);
        if (plot == null) {
            return PlotWorld.isPlotWorld(serverPlayer.level())
                    ? InteractionResult.FAIL : InteractionResult.PASS;
        }
        if (PlotPermissions.canBypass(serverPlayer) || plot.canBuild(serverPlayer.getUUID(), serverPlayer.getScoreboardName())) {
            return InteractionResult.PASS;
        }
        if (plot.isDenied(serverPlayer.getUUID(), serverPlayer.getScoreboardName())) {
            return InteractionResult.FAIL;
        }
        final BlockState state = serverPlayer.level().getBlockState(pos);
        return plot.allowsBlock("build.block.break.allowlist", state)
                ? InteractionResult.PASS : InteractionResult.FAIL;
    }

    public static boolean beforeBlockBreak(Level level, Player player, BlockPos pos,
                                           BlockState state,
                                           @org.jetbrains.annotations.Nullable
                                           net.minecraft.world.level.block.entity.BlockEntity blockEntity) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
                || !CreativeDimensions.isEnabled(serverPlayer.level())) {
            return true;
        }
        if (PlotWorld.isInfrastructure(serverPlayer.level(), pos)
                && !PlotPermissions.canBypass(serverPlayer)) {
            return false;
        }
        final Plot plot = PlotManager.get(serverPlayer.level()).at(pos).orElse(null);
        if (plot == null) {
            return !PlotWorld.isPlotWorld(serverPlayer.level());
        }
        if (PlotPermissions.canBypass(serverPlayer) || plot.canBuild(serverPlayer.getUUID(), serverPlayer.getScoreboardName())) {
            return true;
        }
        if (plot.isDenied(serverPlayer.getUUID(), serverPlayer.getScoreboardName())) {
            return false;
        }
        return plot.allowsBlock("build.block.break.allowlist", state);
    }

    public static InteractionResult attackEntity(Player player, Level level, InteractionHand hand,
                                                 Entity entity, EntityHitResult hitResult) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
                || !CreativeDimensions.isEnabled(serverPlayer.level())) {
            return InteractionResult.PASS;
        }
        final Plot plot = PlotManager.get(serverPlayer.level())
                .at(entity.blockPosition()).orElse(null);
        if (plot == null) {
            return PlotWorld.isPlotWorld(serverPlayer.level())
                    ? InteractionResult.FAIL : InteractionResult.PASS;
        }
        if (PlotPermissions.canBypass(serverPlayer)) {
            return InteractionResult.PASS;
        }
        if (plot.isDenied(serverPlayer.getUUID(), serverPlayer.getScoreboardName())) {
            return InteractionResult.FAIL;
        }
        if (plot.canBuild(serverPlayer.getUUID(), serverPlayer.getScoreboardName())) {
            return InteractionResult.PASS;
        }
        if (entity instanceof Player) {
            return plot.booleanFlag("damage.player-vs-player.allow")
                    ? InteractionResult.PASS : InteractionResult.FAIL;
        }
        final String flag = damageFlag(entity);
        if (flag == null) {
            return InteractionResult.PASS;
        }
        return plot.booleanFlag(flag) ? InteractionResult.PASS : InteractionResult.FAIL;
    }

    /** PlotSquared right-click entity flag for this entity, or {@code null}. */
    private static String interactFlag(Entity entity) {
        if (entity instanceof Player) {
            return "interact.entity.player.allow";
        }
        if (entity instanceof Interaction) {
            return "interact.entity.interaction.allow";
        }
        if (entity instanceof VehicleEntity) {
            return "interact.entity.vehicle.allow";
        }
        if (entity instanceof AbstractVillager) {
            return "interact.entity.villager.allow";
        }
        if (entity instanceof TamableAnimal tame && tame.isTame()) {
            return "interact.entity.tamed.allow";
        }
        if (entity instanceof OwnableEntity ownable && ownable.getOwner() != null) {
            return "interact.entity.tamed.allow";
        }
        if (entity instanceof Animal) {
            return "interact.entity.animal.allow";
        }
        if (entity instanceof Enemy) {
            return "interact.entity.hostile.allow";
        }
        if (entity instanceof ArmorStand || entity instanceof HangingEntity) {
            return "interact.misc.allow";
        }
        return null;
    }

    /** PlotSquared attack flag for this entity, or {@code null}. */
    private static String damageFlag(Entity entity) {
        if (entity instanceof TamableAnimal tame && tame.isTame()) {
            return "damage.entity.tamed.allow";
        }
        if (entity instanceof OwnableEntity ownable && ownable.getOwner() != null) {
            return "damage.entity.tamed.allow";
        }
        if (entity instanceof Enemy) {
            return "damage.entity.hostile.allow";
        }
        if (entity instanceof Animal) {
            return "damage.entity.animal.allow";
        }
        if (entity instanceof Mob) {
            return "damage.player-vs-mob.allow";
        }
        return null;
    }

    public static InteractionResult useEntity(Player player, Level level, InteractionHand hand,
                                              Entity entity, EntityHitResult hitResult) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
                || !CreativeDimensions.isEnabled(serverPlayer.level())) {
            return InteractionResult.PASS;
        }
        final Plot plot = PlotManager.get(serverPlayer.level())
                .at(entity.blockPosition()).orElse(null);
        if (plot == null) {
            return PlotWorld.isPlotWorld(serverPlayer.level())
                    ? InteractionResult.FAIL : InteractionResult.PASS;
        }
        if (PlotPermissions.canBypass(serverPlayer)) {
            return InteractionResult.PASS;
        }
        if (plot.isDenied(serverPlayer.getUUID(), serverPlayer.getScoreboardName())) {
            return InteractionResult.FAIL;
        }
        if (plot.canBuild(serverPlayer.getUUID(), serverPlayer.getScoreboardName())) {
            return InteractionResult.PASS;
        }
        final String flag = interactFlag(entity);
        if (flag == null) {
            return InteractionResult.PASS;
        }
        return plot.booleanFlag(flag) ? InteractionResult.PASS : InteractionResult.FAIL;
    }

    public static void register() {
        UseBlockCallback.EVENT.register(PlotProtection::useBlock);
        UseEntityCallback.EVENT.register(PlotProtection::useEntity);
        AttackBlockCallback.EVENT.register(PlotProtection::attackBlock);
        AttackEntityCallback.EVENT.register(PlotProtection::attackEntity);
        PlayerBlockBreakEvents.BEFORE.register(PlotProtection::beforeBlockBreak);
    }
}

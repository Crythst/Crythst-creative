package io.mikaple.crythst.creative.worldedit;

import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import io.mikaple.crythst.creative.core.session.CreativeSessions;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Wooden-axe selection shared by WorldEdit and plot commands.
 *
 * <p>Left click sets corner one, right click sets corner two. The event is
 * consumed so the axe never breaks blocks.</p>
 */
public final class SelectionWand {
    private SelectionWand() {
    }

    public static InteractionResult useBlock(Player player, Level level, InteractionHand hand,
                                             BlockHitResult hit) {
        if (!isWand(player, hand) || level.isClientSide()) {
            return InteractionResult.PASS;
        }
        select(player, hit.getBlockPos(), false);
        return InteractionResult.SUCCESS;
    }

    public static InteractionResult attackBlock(Player player, Level level, InteractionHand hand,
                                                BlockPos pos, Direction direction) {
        if (!isWand(player, hand) || level.isClientSide()) {
            return InteractionResult.PASS;
        }
        select(player, pos, true);
        return InteractionResult.SUCCESS;
    }

    private static boolean isWand(Player player, InteractionHand hand) {
        return player.getItemInHand(hand).is(Items.WOODEN_AXE);
    }

    private static void select(Player player, BlockPos pos, boolean first) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) {
            return;
        }
        if (!CreativeDimensions.isEnabled(serverPlayer.level())) {
            Messages.send(serverPlayer, Messages.error(
                    "Creative tools are disabled in this dimension by default"));
            return;
        }
        final CreativeSession session = CreativeSessions.get(serverPlayer);
        final Selection current = session.selection();
        final Selection next;
        if (first) {
            next = current == null || !current.dimension().equals(serverPlayer.level().dimension())
                    ? Selection.of(serverPlayer.level().dimension(), pos, pos)
                    : current.withFirst(pos);
            Messages.send(serverPlayer, Messages.info("Position 1: " + format(pos)));
        } else {
            next = current == null || !current.dimension().equals(serverPlayer.level().dimension())
                    ? Selection.of(serverPlayer.level().dimension(), pos, pos)
                    : current.withSecond(pos);
            Messages.send(serverPlayer, Messages.info("Position 2: " + format(pos)));
        }
        session.setSelection(next);
    }

    private static String format(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
}

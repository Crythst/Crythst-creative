package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import io.mikaple.crythst.creative.core.session.CreativeSessions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Right-click applies the equipped brush when the held item is the item the
 * brush was bound to. This mirrors WorldEdit's item-bound brush without
 * storing custom NBT on the item.
 */
public final class BrushListener {
    private BrushListener() {
    }

    public static InteractionResult useBlock(Player player, Level level, InteractionHand hand,
                                             BlockHitResult hit) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        final CreativeSession session = CreativeSessions.get(serverPlayer);
        if (session.brush().brushType() == null || session.brushItem() == null) {
            return InteractionResult.PASS;
        }
        final ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(session.brushItem())) {
            return InteractionResult.PASS;
        }
        try {
            final var result = BrushEngine.use(serverPlayer, serverPlayer.level(),
                    hit.getBlockPos());
            Messages.send(serverPlayer, Messages.success(result.summary()));
            return InteractionResult.SUCCESS;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException error) {
            Messages.send(serverPlayer, Messages.error(error.getMessage()));
            return InteractionResult.FAIL;
        }
    }
}

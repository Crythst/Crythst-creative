package io.mikaple.crythst.creative.gobrush;

import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.session.CreativeSessions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/** Flint right-click applies the enabled GoBrush heightmap. */
public final class GoBrushListener {
    private GoBrushListener() {
    }

    public static InteractionResult useBlock(Player player, Level level, InteractionHand hand,
                                             BlockHitResult hit) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        if (!player.getItemInHand(hand).is(Items.FLINT)) {
            return InteractionResult.PASS;
        }
        final var session = CreativeSessions.get(serverPlayer);
        if (!session.goBrush().enabled()) {
            return InteractionResult.PASS;
        }
        try {
            final var result = GoBrushEngine.apply(serverPlayer, serverPlayer.level(),
                    hit.getBlockPos());
            Messages.send(serverPlayer, Messages.success(result.summary()));
            return InteractionResult.SUCCESS;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException error) {
            Messages.send(serverPlayer, Messages.error(error.getMessage()));
            return InteractionResult.FAIL;
        }
    }
}

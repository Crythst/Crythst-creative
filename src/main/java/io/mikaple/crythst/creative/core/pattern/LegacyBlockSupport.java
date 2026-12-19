package io.mikaple.crythst.creative.core.pattern;

import io.mikaple.crythst.api.blueprint.LegacyBlockMapper;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Quasar-backed legacy numeric block-id mapper; loaded only when Quasar exists. */
final class LegacyBlockSupport {
    private LegacyBlockSupport() {
    }

    static BlockState parse(HolderLookup<Block> blocks, int id, int data) {
        return LegacyBlockMapper.classic().map(blocks, id, data);
    }
}

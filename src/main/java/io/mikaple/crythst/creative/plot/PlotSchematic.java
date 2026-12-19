package io.mikaple.crythst.creative.plot;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/** Quasar-independent view of a plot-generation schematic. */
public interface PlotSchematic {
    int sizeX();

    int sizeY();

    int sizeZ();

    int minX();

    int minY();

    int minZ();

    BlockState stateAt(int x, int y, int z);

    CompoundTag blockEntityAt(int x, int y, int z);
}

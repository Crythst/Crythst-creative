package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.blueprint.Blueprint;
import io.mikaple.crythst.api.blueprint.BlueprintReader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.nio.file.Path;

/** Adapts a Crythst-core blueprint to the plot generator's internal view. */
final class QuasarPlotSchematic implements PlotSchematic {
    private final Blueprint blueprint;

    private QuasarPlotSchematic(Blueprint blueprint) {
        this.blueprint = blueprint;
    }

    static PlotSchematic read(Path path) throws IOException {
        return new QuasarPlotSchematic(BlueprintReader.read(path, BuiltInRegistries.BLOCK));
    }

    @Override
    public int sizeX() {
        return blueprint.sizeX();
    }

    @Override
    public int sizeY() {
        return blueprint.sizeY();
    }

    @Override
    public int sizeZ() {
        return blueprint.sizeZ();
    }

    @Override
    public int minX() {
        return blueprint.minX();
    }

    @Override
    public int minY() {
        return blueprint.minY();
    }

    @Override
    public int minZ() {
        return blueprint.minZ();
    }

    @Override
    public BlockState stateAt(int x, int y, int z) {
        return blueprint.stateAt(x, y, z);
    }

    @Override
    public CompoundTag blockEntityAt(int x, int y, int z) {
        return blueprint.blockEntityAt(x, y, z);
    }
}

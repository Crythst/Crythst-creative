package io.mikaple.crythst.creative.plot;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.api.world.WorldEditOptions;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import io.mikaple.crythst.integration.minecraft.world.WorldEditor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Claim sign support.
 *
 * <p>Signs are optional and off by default, matching PlotSquared. The typed
 * config exposes {@code plotWorld.createSigns} and {@code plotWorld.signMaterial};
 * for PlotSquared parity this helper also accepts the snake_case keys
 * {@code create_signs} / {@code sign_material} in either a {@code plot} or
 * {@code plotWorld} JSON section. The values can also be overridden with the
 * {@code crythst.creative.plot.createSigns} and
 * {@code crythst.creative.plot.signMaterial} system properties.</p>
 */
public final class PlotSignService {
    public static final String DEFAULT_SIGN_MATERIAL = "minecraft:oak_wall_sign";

    private PlotSignService() {
    }

    /** Whether a claim sign should be created for new plots. */
    public static boolean createSignsEnabled() {
        final String property = System.getProperty("crythst.creative.plot.createSigns");
        if (property != null) {
            return Boolean.parseBoolean(property);
        }
        final JsonObject plot = section();
        final JsonElement raw = first(plot, "create_signs", "createSigns");
        if (raw == null || raw.isJsonNull()) {
            return CreativeConfigs.get().plotWorld.createSigns;
        }
        try {
            return raw.getAsBoolean();
        } catch (RuntimeException ignored) {
            return "true".equalsIgnoreCase(raw.getAsString());
        }
    }

    /** Configured sign block id, defaulting to an oak wall sign. */
    public static String signMaterial() {
        final String property = System.getProperty("crythst.creative.plot.signMaterial");
        if (property != null && !property.isBlank()) {
            return property.trim();
        }
        final JsonObject plot = section();
        final JsonElement raw = first(plot, "sign_material", "signMaterial");
        if (raw == null || raw.isJsonNull() || raw.getAsString().isBlank()) {
            final String configured = CreativeConfigs.get().plotWorld.signMaterial;
            return configured == null || configured.isBlank()
                    ? DEFAULT_SIGN_MATERIAL : configured.trim();
        }
        return raw.getAsString().trim();
    }

    /**
     * Places a claim sign on the plot boundary, outside the wall, facing away
     * from the plot. Returns {@code true} when a sign block was written.
     */
    public static boolean placeClaimSign(ServerLevel level, Plot plot) {
        if (!createSignsEnabled() || !PlotWorld.isPlotWorld(level)) {
            return false;
        }
        final Placement placement = choosePlacement(level, plot);
        if (placement == null) {
            return false;
        }
        BlockState state = PlotWorld.blockState(signMaterial());
        if (state.getBlock() instanceof WallSignBlock) {
            state = state.setValue(WallSignBlock.FACING, placement.facing());
        } else if (state.getBlock() instanceof StandingSignBlock) {
            state = state.setValue(StandingSignBlock.ROTATION,
                    Math.floorMod(placement.facing().get2DDataValue() * 4 + 8, 16));
        } else {
            // A plain sign item/block was configured; fall back to the vanilla
            // wall sign so the claim marker still has a sensible shape.
            state = PlotWorld.blockState(DEFAULT_SIGN_MATERIAL)
                    .setValue(WallSignBlock.FACING, placement.facing());
        }

        final SignBlockEntity sign = new SignBlockEntity(placement.pos(), state);
        final SignText text = sign.getText(SignTextSlot.FRONT).asMutable()
                .setLine(0, Component.literal("Plot #" + plot.id()))
                .setLine(1, Component.literal(plot.ownerName()))
                .setLine(2, Component.literal(plot.alias() == null ? "" : plot.alias()))
                .setLine(3, Component.literal(""))
                .asImmutable();
        sign.setText(text, SignTextSlot.FRONT);
        final CompoundTag tag = sign.saveWithFullMetadata(level.registryAccess());

        final BlockChange change = BlockChange.of(placement.pos(), state, tag, null);
        PlotInfrastructureGuard.bypass(() -> new WorldEditor(level,
                WorldEditOptions.defaults()).apply(List.of(change)));
        return true;
    }

    private static Placement choosePlacement(ServerLevel level, Plot plot) {
        final var settings = PlotWorld.settings();
        final var bounds = plot.bounds();
        final int x = (bounds.west() + bounds.east()) / 2;
        final int z = (bounds.north() + bounds.south()) / 2;
        final int y = Math.max(settings.roadHeight,
                Math.min(settings.plotHeight, settings.wallHeight));

        final List<Placement> candidates = List.of(
                new Placement(new BlockPos(x, y, bounds.north() - 2), Direction.NORTH),
                new Placement(new BlockPos(x, y, bounds.south() + 2), Direction.SOUTH),
                new Placement(new BlockPos(bounds.west() - 2, y, z), Direction.WEST),
                new Placement(new BlockPos(bounds.east() + 2, y, z), Direction.EAST));
        for (Placement candidate : candidates) {
            if (PlotWorld.kindAtWorld(candidate.pos().getX(), candidate.pos().getZ(),
                    PlotWorld.settings()) != PlotWorld.Kind.ROAD) {
                continue;
            }
            if (level.isOutsideBuildHeight(candidate.pos())) {
                continue;
            }
            return candidate;
        }
        return null;
    }

    private static JsonObject section() {
        try {
            final Path path = CreativeConfigs.path();
            if (!Files.isRegularFile(path)) {
                return new JsonObject();
            }
            try (Reader reader = Files.newBufferedReader(path)) {
                final JsonElement rootElement = JsonParser.parseReader(reader);
                if (rootElement == null || !rootElement.isJsonObject()) {
                    return new JsonObject();
                }
                final JsonObject root = rootElement.getAsJsonObject();
                if (root.has("plot") && root.get("plot").isJsonObject()) {
                    return root.getAsJsonObject("plot");
                }
                if (root.has("plotWorld") && root.get("plotWorld").isJsonObject()) {
                    return root.getAsJsonObject("plotWorld");
                }
            }
        } catch (Exception ignored) {
        }
        return new JsonObject();
    }

    private static JsonElement first(JsonObject object, String... keys) {
        for (String key : keys) {
            if (object.has(key)) {
                return object.get(key);
            }
        }
        return null;
    }

    private record Placement(BlockPos pos, Direction facing) {
    }
}

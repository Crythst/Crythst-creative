package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.world.RegionBounds;
import io.mikaple.crythst.creative.plot.flag.PlotFlag;
import io.mikaple.crythst.creative.plot.flag.PlotFlagRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Plot metadata stored independently of world generation.
 *
 * <p>A plot is simply a claimed cuboid plus owner/trust/deny lists and flags.
 * Roads, walls, plot grids and chunk generators are deliberately out of scope
 * until Crythst's world-generation API is ready.</p>
 */
public final class Plot {
    private final long id;
    private final ResourceKey<Level> dimension;
    private RegionBounds bounds;
    private UUID owner;
    private String ownerName;
    // UUID -> last known player name. Names are also authoritative so an
    // offline-mode UUID change does not silently drop owner/member access.
    private final Map<UUID, String> trusted = new LinkedHashMap<>();
    private final Map<UUID, String> denied = new LinkedHashMap<>();
    private final Map<String, String> flags = new LinkedHashMap<>();
    /**
     * Original cells covered by a merged plot, ordered west-to-east then
     * north-to-south. Empty for a normal single-cell plot.
     */
    private final List<CellRef> mergedCells = new ArrayList<>();
    private String alias;

    public Plot(long id, ResourceKey<Level> dimension, RegionBounds bounds,
                UUID owner, String ownerName) {
        this.id = id;
        this.dimension = Objects.requireNonNull(dimension, "dimension");
        this.bounds = normaliseBounds(dimension, Objects.requireNonNull(bounds, "bounds"));
        this.owner = Objects.requireNonNull(owner, "owner");
        this.ownerName = ownerName == null ? "" : ownerName;
    }

    private static RegionBounds normaliseBounds(ResourceKey<Level> dimension,
                                                RegionBounds bounds) {
        // Plot-world plots are full-height columns; drop Y from old saved data.
        return PlotWorld.isPlotDimension(dimension) && bounds.hasYRange()
                ? RegionBounds.xzOnly(bounds.west(), bounds.north(),
                        bounds.east(), bounds.south())
                : bounds;
    }

    /** One original plot cell covered by a merged plot. */
    public record CellRef(int x, int z) {
    }

    public long id() {
        return id;
    }

    public ResourceKey<Level> dimension() {
        return dimension;
    }

    public RegionBounds bounds() {
        return bounds;
    }

    /** Updates the stored bounds, used when plots are merged or unmerged. */
    public void setBounds(RegionBounds bounds) {
        this.bounds = normaliseBounds(dimension, Objects.requireNonNull(bounds, "bounds"));
    }

    public List<CellRef> mergedCells() {
        return List.copyOf(mergedCells);
    }

    /** Stores the original cells of a merged plot; an empty list means unmerged. */
    public void setMergedCells(java.util.Collection<CellRef> cells) {
        mergedCells.clear();
        if (cells != null) {
            for (CellRef cell : cells) {
                if (cell != null && !mergedCells.contains(cell)) {
                    mergedCells.add(cell);
                }
            }
        }
    }

    /**
     * Copies access and flag metadata from another plot into this plot. Used
     * when adjacent plots are merged into the plot the player is standing in.
     * Existing values on this plot win; the other plot only fills gaps.
     */
    public void absorb(Plot other) {
        Objects.requireNonNull(other, "other");
        if (!dimension.equals(other.dimension)) {
            throw new IllegalArgumentException("cannot merge plots in different dimensions");
        }
        other.trusted.forEach(trusted::putIfAbsent);
        other.denied.forEach(denied::putIfAbsent);
        other.flags.forEach(flags::putIfAbsent);
        if (alias == null && other.alias != null) {
            alias = other.alias;
        }
    }

    /** Copies member lists and flags onto a freshly split plot. */
    public void copyMetadataTo(Plot target) {
        Objects.requireNonNull(target, "target");
        trusted.forEach(target.trusted::putIfAbsent);
        denied.forEach(target.denied::putIfAbsent);
        target.flags.putAll(flags);
    }

    public UUID owner() {
        return owner;
    }

    public String ownerName() {
        return ownerName;
    }

    public void setOwner(UUID owner, String ownerName) {
        this.owner = Objects.requireNonNull(owner, "owner");
        this.ownerName = ownerName == null ? "" : ownerName;
    }

    public String alias() {
        return alias;
    }

    public void setAlias(String alias) {
        this.alias = alias == null || alias.isBlank() ? null : alias.trim();
    }

    public Set<UUID> trusted() {
        return Set.copyOf(trusted.keySet());
    }

    public Set<UUID> denied() {
        return Set.copyOf(denied.keySet());
    }

    public boolean isOwner(UUID uuid) {
        return owner.equals(uuid);
    }

    /** Owner check by UUID or by name, for offline-mode UUID changes. */
    public boolean isOwner(UUID uuid, String name) {
        return isOwner(uuid) || sameName(ownerName, name);
    }

    public boolean isTrusted(UUID uuid) {
        return trusted.containsKey(uuid);
    }

    public boolean isTrusted(UUID uuid, String name) {
        return isTrusted(uuid) || containsName(trusted, name);
    }

    public boolean isDenied(UUID uuid) {
        return denied.containsKey(uuid);
    }

    public boolean isDenied(UUID uuid, String name) {
        return isDenied(uuid) || containsName(denied, name);
    }

    public boolean canBuild(UUID uuid) {
        return isOwner(uuid) || isTrusted(uuid);
    }

    public boolean canBuild(UUID uuid, String name) {
        return isOwner(uuid, name) || isTrusted(uuid, name);
    }

    /** Whether a block-list flag (for example {@code build.block.break.allowlist}) allows this state. */
    public boolean allowsBlock(String flagName, net.minecraft.world.level.block.state.BlockState state) {
        final String value = flagValue(flagName);
        if (value == null || value.isBlank()) {
            return false;
        }
        final String blockId = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .getKey(state.getBlock()).toString();
        for (String token : value.split(",")) {
            final String entry = token.trim();
            if (entry.isEmpty()) {
                continue;
            }
            if (entry.startsWith("#")) {
                final net.minecraft.resources.Identifier id =
                        net.minecraft.resources.Identifier.tryParse(entry.substring(1));
                if (id != null && state.typeHolder().is(
                        net.minecraft.tags.TagKey.create(
                                net.minecraft.core.registries.Registries.BLOCK, id))) {
                    return true;
                }
            } else if (entry.equals(blockId)) {
                return true;
            }
        }
        return false;
    }

    public void trust(UUID uuid) {
        trust(uuid, trusted.getOrDefault(uuid, ""));
    }

    public void trust(UUID uuid, String name) {
        removeName(denied, name);
        denied.remove(uuid);
        trusted.put(uuid, cleanName(name));
    }

    public void untrust(UUID uuid) {
        trusted.remove(uuid);
    }

    public void untrust(UUID uuid, String name) {
        trusted.remove(uuid);
        removeName(trusted, name);
    }

    public void deny(UUID uuid) {
        deny(uuid, denied.getOrDefault(uuid, ""));
    }

    public void deny(UUID uuid, String name) {
        removeName(trusted, name);
        trusted.remove(uuid);
        denied.put(uuid, cleanName(name));
    }

    public void undeny(UUID uuid) {
        denied.remove(uuid);
    }

    public void undeny(UUID uuid, String name) {
        denied.remove(uuid);
        removeName(denied, name);
    }

    private static String cleanName(String name) {
        return name == null ? "" : name.trim();
    }

    private static boolean sameName(String first, String second) {
        if (first == null || second == null) {
            return false;
        }
        final String trimmedFirst = first.trim();
        final String trimmedSecond = second.trim();
        return !trimmedFirst.isEmpty() && !trimmedSecond.isEmpty()
                && trimmedFirst.equalsIgnoreCase(trimmedSecond);
    }

    private static boolean containsName(Map<UUID, String> entries, String name) {
        if (name == null || name.isBlank()) {
            return false;
        }
        for (String stored : entries.values()) {
            if (sameName(stored, name)) {
                return true;
            }
        }
        return false;
    }

    private static void removeName(Map<UUID, String> entries, String name) {
        if (name == null || name.isBlank()) {
            return;
        }
        entries.entrySet().removeIf(entry -> sameName(entry.getValue(), name));
    }

    public boolean contains(BlockPos pos) {
        return bounds.contains(pos);
    }

    public boolean intersects(RegionBounds other) {
        return bounds.intersects(other);
    }

    /** Stored override, or the registry default when absent. */
    public String flagValue(String flagName) {
        final PlotFlag flag = PlotFlagRegistry.resolve(flagName).orElse(null);
        if (flag == null) {
            return null;
        }
        final String override = flags.get(flag.id());
        if (override != null) {
            return override;
        }
        if (PlotWorld.isPlotDimension(dimension)) {
            final String areaDefault = PlotWorld.settings().defaultFlags.get(flag.id());
            if (areaDefault != null) {
                try {
                    return flag.coerce(areaDefault);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        return flag.defaultValue();
    }

    public boolean booleanFlag(String flagName) {
        final String value = flagValue(flagName);
        return value != null && Boolean.parseBoolean(value);
    }

    public int intFlag(String flagName) {
        final String value = flagValue(flagName);
        if (value == null) {
            return 0;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    public Map<String, String> flags() {
        return Map.copyOf(flags);
    }

    /** Sets a flag using either its canonical id or an old alias. */
    public Optional<String> setFlag(String flagName, String rawValue) {
        final PlotFlag flag = PlotFlagRegistry.resolve(flagName).orElse(null);
        if (flag == null) {
            return Optional.empty();
        }
        String value = flag.coerce(rawValue);
        // Legacy negative flags are inverted when written through their alias.
        if (flag.id().equals("world.physics.allow") && flagName.equalsIgnoreCase("disable-physics")) {
            value = Boolean.toString(!Boolean.parseBoolean(value));
        } else if (flag.id().equals("world.worldedit.allow")
                && flagName.equalsIgnoreCase("no-worldedit")) {
            value = Boolean.toString(!Boolean.parseBoolean(value));
        }
        flags.put(flag.id(), value);
        return Optional.of(flag.id());
    }

    public boolean removeFlag(String flagName) {
        final PlotFlag flag = PlotFlagRegistry.resolve(flagName).orElse(null);
        return flag != null && flags.remove(flag.id()) != null;
    }

    public void clearFlags() {
        flags.clear();
    }

    public BlockPos center() {
        final int x = (bounds.west() + bounds.east()) / 2;
        final int z = (bounds.north() + bounds.south()) / 2;
        final int y = PlotWorld.isPlotDimension(dimension)
                ? PlotWorld.settings().plotHeight + 1
                : bounds.hasYRange() ? bounds.maxY() + 1 : 64;
        return new BlockPos(x, y, z);
    }

    public CompoundTag toTag() {
        final CompoundTag tag = new CompoundTag();
        tag.putLong("Id", id);
        tag.putString("Dimension", dimension.identifier().toString());
        tag.put("Bounds", bounds.toTag());
        tag.putString("Owner", owner.toString());
        tag.putString("OwnerName", ownerName);
        if (alias != null) {
            tag.putString("Alias", alias);
        }
        final ListTag trustedList = new ListTag();
        final ListTag trustedNames = new ListTag();
        for (Map.Entry<UUID, String> entry : trusted.entrySet()) {
            trustedList.add(StringTag.valueOf(entry.getKey().toString()));
            trustedNames.add(StringTag.valueOf(cleanName(entry.getValue())));
        }
        tag.put("Trusted", trustedList);
        tag.put("TrustedNames", trustedNames);
        final ListTag deniedList = new ListTag();
        final ListTag deniedNames = new ListTag();
        for (Map.Entry<UUID, String> entry : denied.entrySet()) {
            deniedList.add(StringTag.valueOf(entry.getKey().toString()));
            deniedNames.add(StringTag.valueOf(cleanName(entry.getValue())));
        }
        tag.put("Denied", deniedList);
        tag.put("DeniedNames", deniedNames);
        final CompoundTag flagTag = new CompoundTag();
        flags.forEach(flagTag::putString);
        tag.put("Flags", flagTag);
        if (!mergedCells.isEmpty()) {
            final ListTag cellList = new ListTag();
            for (CellRef cell : mergedCells) {
                final CompoundTag cellTag = new CompoundTag();
                cellTag.putInt("X", cell.x());
                cellTag.putInt("Z", cell.z());
                cellList.add(cellTag);
            }
            tag.put("MergedCells", cellList);
        }
        return tag;
    }

    public static Plot fromTag(CompoundTag tag) {
        final Identifier dimensionId = Identifier.tryParse(tag.getStringOr("Dimension", ""));
        if (dimensionId == null) {
            throw new IllegalArgumentException("plot has no valid Dimension");
        }
        final UUID owner;
        try {
            owner = UUID.fromString(tag.getStringOr("Owner", ""));
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("plot has no valid Owner");
        }
        final Plot plot = new Plot(
                tag.getLongOr("Id", 0L),
                ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, dimensionId),
                RegionBounds.fromTag(tag.getCompoundOrEmpty("Bounds")),
                owner,
                tag.getStringOr("OwnerName", ""));
        plot.setAlias(tag.getStringOr("Alias", ""));
        final ListTag trustedTags = tag.getListOrEmpty("Trusted");
        final ListTag trustedNameTags = tag.getListOrEmpty("TrustedNames");
        for (int i = 0; i < trustedTags.size(); i++) {
            final String value = trustedTags.getString(i).orElse("");
            try {
                plot.trusted.put(UUID.fromString(value), i < trustedNameTags.size()
                        ? trustedNameTags.getString(i).orElse("") : "");
            } catch (IllegalArgumentException ignored) {
            }
        }
        final ListTag deniedTags = tag.getListOrEmpty("Denied");
        final ListTag deniedNameTags = tag.getListOrEmpty("DeniedNames");
        for (int i = 0; i < deniedTags.size(); i++) {
            final String value = deniedTags.getString(i).orElse("");
            try {
                plot.denied.put(UUID.fromString(value), i < deniedNameTags.size()
                        ? deniedNameTags.getString(i).orElse("") : "");
            } catch (IllegalArgumentException ignored) {
            }
        }
        final CompoundTag flagTag = tag.getCompoundOrEmpty("Flags");
        for (String key : flagTag.keySet()) {
            flagTag.getString(key).ifPresent(value -> {
                final PlotFlag flag = PlotFlagRegistry.resolve(key).orElse(null);
                if (flag != null) {
                    try {
                        plot.flags.put(flag.id(), flag.coerce(value));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            });
        }
        final ListTag cellTags = tag.getListOrEmpty("MergedCells");
        for (int i = 0; i < cellTags.size(); i++) {
            final CompoundTag cellTag = cellTags.getCompoundOrEmpty(i);
            plot.mergedCells.add(new CellRef(cellTag.getIntOr("X", 0),
                    cellTag.getIntOr("Z", 0)));
        }
        return plot;
    }

    public String describe() {
        return "#" + id + (alias == null ? "" : " (" + alias + ")")
                + " owner=" + ownerName + " bounds=" + bounds.describe();
    }
}

package io.mikaple.crythst.creative.core.session;

import io.mikaple.crythst.creative.core.history.HistoryEntry;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.api.blueprint.Blueprint;
import io.mikaple.crythst.creative.gobrush.GoBrushSettings;
import io.mikaple.crythst.creative.worldedit.Clipboard;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;

/**
 * Per-player creative state.
 *
 * <p>Server-thread only. This object exists so WorldEdit, Axiom, GoBrush and
 * VoxelSniper never duplicate "selected region / clipboard / undo / brush"
 * bookkeeping.</p>
 */
public final class CreativeSession {
    public static final int MAX_HISTORY = 25;

    private final UUID playerId;
    private Selection selection;
    private Clipboard clipboard;
    private Blueprint blueprint;
    private final Deque<HistoryEntry> undo = new ArrayDeque<>();
    private final Deque<HistoryEntry> redo = new ArrayDeque<>();
    private BrushSettings brush = BrushSettings.DEFAULT;
    private GoBrushSettings goBrush = GoBrushSettings.DEFAULT;
    private net.minecraft.world.item.Item brushItem;
    private String primaryMask;
    private String voxelList;
    private int blockLimit = 1_000_000;
    private boolean fastMode;
    private boolean placeAtPlayer;

    public CreativeSession(UUID playerId) {
        this.playerId = playerId;
    }

    public UUID playerId() {
        return playerId;
    }

    public @Nullable Selection selection() {
        return selection;
    }

    public void setSelection(Selection selection) {
        this.selection = selection;
    }

    public @Nullable Clipboard clipboard() {
        return clipboard;
    }

    public void setClipboard(Clipboard clipboard) {
        this.clipboard = clipboard;
    }

    public @Nullable Blueprint blueprint() {
        return blueprint;
    }

    public void setBlueprint(@Nullable Blueprint blueprint) {
        this.blueprint = blueprint;
    }

    public void record(HistoryEntry entry) {
        undo.push(entry);
        while (undo.size() > MAX_HISTORY) {
            undo.removeLast();
        }
        redo.clear();
    }

    public @Nullable HistoryEntry popUndo() {
        return undo.poll();
    }

    public @Nullable HistoryEntry popRedo() {
        return redo.poll();
    }

    public void pushRedo(HistoryEntry entry) {
        redo.push(entry);
    }

    public void pushUndo(HistoryEntry entry) {
        undo.push(entry);
    }

    public int undoCount() {
        return undo.size();
    }

    public int redoCount() {
        return redo.size();
    }

    public BrushSettings brush() {
        return brush;
    }

    public void setBrush(BrushSettings brush) {
        this.brush = brush == null ? BrushSettings.DEFAULT : brush;
    }

    public GoBrushSettings goBrush() {
        return goBrush;
    }

    public void setGoBrush(GoBrushSettings goBrush) {
        this.goBrush = goBrush == null ? GoBrushSettings.DEFAULT : goBrush;
    }

    public @Nullable net.minecraft.world.item.Item brushItem() {
        return brushItem;
    }

    public void setBrushItem(@Nullable net.minecraft.world.item.Item brushItem) {
        this.brushItem = brushItem;
    }

    public @Nullable String primaryMask() {
        return primaryMask;
    }

    public void setPrimaryMask(@Nullable String primaryMask) {
        this.primaryMask = primaryMask;
    }

    public @Nullable String voxelList() {
        return voxelList;
    }

    public void setVoxelList(@Nullable String voxelList) {
        this.voxelList = voxelList;
    }

    public int blockLimit() {
        return blockLimit;
    }

    public void setBlockLimit(int blockLimit) {
        this.blockLimit = Math.max(1, blockLimit);
    }

    public boolean fastMode() {
        return fastMode;
    }

    public void setFastMode(boolean fastMode) {
        this.fastMode = fastMode;
    }

    public boolean placeAtPlayer() {
        return placeAtPlayer;
    }

    public void setPlaceAtPlayer(boolean placeAtPlayer) {
        this.placeAtPlayer = placeAtPlayer;
    }

    /** Mutable brush configuration shared by every brush provider. */
    public record BrushSettings(
            @Nullable String brushType,
            double radius,
            double height,
            int size,
            @Nullable String pattern,
            @Nullable String mask,
            @Nullable String performer
    ) {
        public BrushSettings(String brushType, double radius, double height, int size,
                             @Nullable String pattern, @Nullable String mask) {
            this(brushType, radius, height, size, pattern, mask, null);
        }

        public static final BrushSettings DEFAULT =
                new BrushSettings(null, 3.0, 1.0, 1, null, null, null);
    }
}

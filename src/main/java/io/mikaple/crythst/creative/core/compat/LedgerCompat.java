package io.mikaple.crythst.creative.core.compat;

import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.core.history.HistoryChange;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Optional Ledger integration.
 *
 * <p>Ledger logs vanilla placement/commands through its own mixins, but bulk
 * edits made by {@code EditEngine} and optional Servux tasks bypass those
 * entry points. When Ledger is installed we submit each block change through
 * Ledger's public {@code LedgerApi#logAction} using its {@code ActionFactory},
 * so creative edits are searchable and rollback-able with normal Ledger
 * commands. All Ledger types are accessed reflectively to keep Ledger optional
 * and out of the compile classpath.</p>
 */
public final class LedgerCompat {
    public static final String MOD_ID = "ledger";
    private static final boolean AVAILABLE = FabricLoader.getInstance().isModLoaded(MOD_ID);
    private static volatile Bridge bridge;
    private static volatile boolean warned;

    private LedgerCompat() {
    }

    public static boolean available() {
        return AVAILABLE;
    }

    /** Logs a batch of creative edits to Ledger when the mod is present. */
    public static void logBlockChanges(ServerLevel level, @Nullable ServerPlayer actor,
                                       List<HistoryChange> changes) {
        logBlockChanges(level, actor, actor == null ? "Crythst Creative" : "player", changes);
    }

    /** Logs a batch of edits with an explicit Ledger source label. */
    public static void logBlockChanges(ServerLevel level, @Nullable ServerPlayer actor,
                                       String source, List<HistoryChange> changes) {
        if (!AVAILABLE || level == null || changes == null || changes.isEmpty()) {
            return;
        }
        final Bridge active = bridge();
        if (active == null) {
            return;
        }
        for (HistoryChange change : changes) {
            if (change.changed() && !change.before().equals(change.after())) {
                active.log(level, actor, source, change.pos(),
                        change.before(), change.after());
            }
        }
    }

    /** Logs one block change (used for Servux task writes). */
    public static void logBlockChange(ServerLevel level, @Nullable ServerPlayer actor,
                                      String source, BlockPos pos,
                                      BlockState before, BlockState after) {
        if (!AVAILABLE || level == null || pos == null || before == null || after == null
                || before.equals(after)) {
            return;
        }
        final Bridge active = bridge();
        if (active != null) {
            active.log(level, actor, source, pos, before, after);
        }
    }

    private static @Nullable Bridge bridge() {
        if (!AVAILABLE) {
            return null;
        }
        Bridge current = bridge;
        if (current != null) {
            return current;
        }
        synchronized (LedgerCompat.class) {
            current = bridge;
            if (current == null) {
                try {
                    current = Bridge.create();
                    bridge = current;
                } catch (Throwable error) {
                    warn(error);
                    return null;
                }
            }
        }
        return current;
    }

    private static void warn(Throwable error) {
        if (!warned) {
            warned = true;
            CrythstCreative.LOGGER.warn(
                    "Ledger is installed but creative edit logging could not be enabled",
                    error);
        }
    }

    private static final class Bridge {
        private final Object factory;
        private final Method blockChange;
        private final Object api;
        private final Method logAction;
        private final Class<?> actionType;

        private Bridge(Object factory, Method blockChange, Object api, Method logAction,
                       Class<?> actionType) {
            this.factory = factory;
            this.blockChange = blockChange;
            this.api = api;
            this.logAction = logAction;
            this.actionType = actionType;
        }

        static Bridge create() throws Exception {
            final ClassLoader loader = LedgerCompat.class.getClassLoader();
            final Class<?> factoryClass = Class.forName(
                    "com.github.quiltservertools.ledger.actionutils.ActionFactory",
                    true, loader);
            final Object factory = factoryClass.getField("INSTANCE").get(null);
            final Method blockChange = factoryClass.getMethod("blockChangeAction",
                    Level.class, BlockPos.class, BlockState.class, BlockState.class,
                    BlockEntity.class, String.class, Player.class);
            final Class<?> ledgerClass = Class.forName(
                    "com.github.quiltservertools.ledger.Ledger", true, loader);
            final Object api = ledgerClass.getMethod("getApi").invoke(null);
            final Class<?> actionType = Class.forName(
                    "com.github.quiltservertools.ledger.actions.ActionType", true, loader);
            final Method logAction = api.getClass().getMethod("logAction", actionType);
            return new Bridge(factory, blockChange, api, logAction, actionType);
        }

        void log(ServerLevel level, @Nullable ServerPlayer actor, String source,
                 BlockPos pos, BlockState before, BlockState after) {
            try {
                final BlockEntity blockEntity = level.getBlockEntity(pos);
                final Object action = blockChange.invoke(factory, level, pos,
                        before, after, blockEntity,
                        source == null || source.isBlank() ? "Crythst Creative" : source,
                        actor);
                logAction.invoke(api, action);
            } catch (Throwable error) {
                warn(error);
            }
        }
    }
}

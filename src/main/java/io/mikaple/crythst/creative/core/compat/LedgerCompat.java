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
 * edits made by {@code EditEngine} bypass those entry points. When Ledger is
 * installed we submit each block change through Ledger's public
 * {@code LedgerApi#logAction} using its {@code ActionFactory}, so creative
 * edits are searchable and rollback-able with normal Ledger commands. All
 * Ledger types are accessed reflectively to keep Ledger optional and out of
 * the compile classpath.</p>
 */
public final class LedgerCompat {
    public static final String MOD_ID = "ledger";
    private static final boolean AVAILABLE = FabricLoader.getInstance().isModLoaded(MOD_ID);
    private static boolean warned;

    private LedgerCompat() {
    }

    public static boolean available() {
        return AVAILABLE;
    }

    /** Logs creative block edits to Ledger when the mod is present. */
    public static void logBlockChanges(ServerLevel level, @Nullable ServerPlayer actor,
                                       List<HistoryChange> changes) {
        if (!AVAILABLE || changes == null || changes.isEmpty()) {
            return;
        }
        try {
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
            final Class<?> actionTypeClass = Class.forName(
                    "com.github.quiltservertools.ledger.actions.ActionType", true, loader);
            final Method logAction = api.getClass().getMethod("logAction", actionTypeClass);
            final String source = actor == null ? "Crythst Creative"
                    : actor.getScoreboardName();
            for (HistoryChange change : changes) {
                if (!change.changed() || change.before().equals(change.after())) {
                    continue;
                }
                final BlockEntity blockEntity = level.getBlockEntity(change.pos());
                final Object action = blockChange.invoke(factory, level, change.pos(),
                        change.before(), change.after(), blockEntity, source, actor);
                logAction.invoke(api, action);
            }
        } catch (Throwable error) {
            if (!warned) {
                warned = true;
                CrythstCreative.LOGGER.warn(
                        "Ledger is installed but creative edit logging could not be enabled",
                        error);
            }
        }
    }
}

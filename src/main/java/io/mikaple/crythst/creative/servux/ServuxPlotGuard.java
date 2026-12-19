package io.mikaple.crythst.creative.servux;

import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.auth.AuthService;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.plot.PlotProtection;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Guards Servux world-modifying tasks with the plot permission system.
 *
 * <p>Servux Litematica tasks write blocks directly through {@code ServerLevel}
 * and chunk containers, bypassing the per-block Fabric interaction events that
 * {@link PlotProtection} normally intercepts. This guard runs immediately
 * before Servux's own tick-end task scheduler and rejects any task whose target
 * boxes are not entirely inside plots the task owner may build on (or roads,
 * other players' plots, unclaimed land in the plot world). The Servux classes
 * are only accessed reflectively so Servux stays an optional dependency.</p>
 */
public final class ServuxPlotGuard {
    private static final String MOD_ID = "servux";
    private static final String SCHEDULER_CLASS =
            "fi.dy.masa.servux.scheduler.TaskScheduler";
    private static final String TASK_CLASS =
            "fi.dy.masa.servux.scheduler.ITask";
    private static final String DATA_PROVIDER_NODE =
            "crythst.creative.servux.litematic_data.data_provider";
    private static final String PASTE_NODE =
            "crythst.creative.servux.litematic_data.paste";
    private static final String FILL_NODE =
            "crythst.creative.servux.litematic_data.task.fill";
    private static final String DELETE_NODE =
            "crythst.creative.servux.litematic_data.task.delete";
    /** Tasks whose target boxes were already checked successfully. */
    private static final Set<Object> VALIDATED = Collections.synchronizedSet(
            Collections.newSetFromMap(new WeakHashMap<>()));
    private static boolean warned;

    private ServuxPlotGuard() {
    }

    /** Runs before Servux's task scheduler at the end of a server tick. */
    public static void guardTasks(MinecraftServer server) {
        if (server == null || !FabricLoader.getInstance().isModLoaded(MOD_ID)) {
            return;
        }
        try {
            final ClassLoader loader = ServuxPlotGuard.class.getClassLoader();
            final Class<?> schedulerClass = Class.forName(SCHEDULER_CLASS, false, loader);
            final Object scheduler = schedulerClass.getMethod("getInstance").invoke(null);
            final List<?> tasks;
            synchronized (scheduler) {
                tasks = List.copyOf((List<?>) schedulerClass
                        .getMethod("getAllTasks").invoke(scheduler));
            }
            if (tasks.isEmpty()) {
                return;
            }
            Method removeTask = null;
            final Class<?> taskClass = Class.forName(TASK_CLASS, false, loader);
            for (Object task : tasks) {
                if (task == null) {
                    continue;
                }
                Decision decision;
                try {
                    decision = inspect(task, new HashSet<>());
                } catch (Throwable error) {
                    // Fail closed: an unreadable Servux task must not be
                    // allowed to modify the world unchecked.
                    warnOnce(error);
                    decision = new Decision(false, taskPlayer(task));
                }
                if (decision.allowed()) {
                    continue;
                }
                if (removeTask == null) {
                    removeTask = schedulerClass.getMethod("removeTask", taskClass);
                }
                synchronized (scheduler) {
                    removeTask.invoke(scheduler, task);
                }
                if (decision.player() != null) {
                    Messages.send(decision.player(), Messages.error(
                            "Servux action blocked by plot protection"));
                    CrythstCreative.LOGGER.info(
                            "Blocked unauthorized Servux task {} for {}",
                            task.getClass().getSimpleName(),
                            decision.player().getScoreboardName());
                }
            }
        } catch (ClassNotFoundException error) {
            warnOnce(error);
        } catch (Throwable error) {
            warnOnce(error);
        }
    }

    public static void clear() {
        VALIDATED.clear();
    }

    private static Decision inspect(Object task, Set<Object> visited) throws Exception {
        if (!visited.add(task)) {
            return new Decision(true, null);
        }
        final ServerPlayer player = taskPlayer(task);
        if (player != null && !AuthService.isAuthenticated(player)) {
            return new Decision(false, player);
        }
        // A delayed task wraps the actual task; validate the inner task too.
        final Object inner = fieldValue(task, "task");
        if (inner != null && inner != task) {
            final Decision innerDecision = inspect(inner, visited);
            if (!innerDecision.allowed()) {
                return new Decision(false, player != null ? player : innerDecision.player());
            }
        }
        final Object boxes = fieldValue(task, "boxesInChunks");
        if (boxes == null) {
            return new Decision(true, player);
        }
        if (player == null) {
            return new Decision(false, null);
        }
        final String node = requiredNode(task.getClass().getName());
        if (!CreativePermissions.allowed(player, DATA_PROVIDER_NODE)
                || !CreativePermissions.allowed(player, node)) {
            return new Decision(false, player);
        }
        if (VALIDATED.contains(task)) {
            return new Decision(true, player);
        }
        final ServerLevel level = taskLevel(task, player);
        final Method values = boxes.getClass().getMethod("values");
        final Collection<?> list = (Collection<?>) values.invoke(boxes);
        boolean checkedAny = false;
        for (Object box : list) {
            if (box == null) {
                continue;
            }
            final int minX = (int) box.getClass().getMethod("minX").invoke(box);
            final int minZ = (int) box.getClass().getMethod("minZ").invoke(box);
            final int maxX = (int) box.getClass().getMethod("maxX").invoke(box);
            final int maxZ = (int) box.getClass().getMethod("maxZ").invoke(box);
            if (!PlotProtection.canModifyRegion(player, level, minX, minZ, maxX, maxZ)) {
                return new Decision(false, player);
            }
            checkedAny = true;
        }
        if (checkedAny) {
            VALIDATED.add(task);
        }
        return new Decision(true, player);
    }

    private static String requiredNode(String className) {
        if (className.contains("TaskPasteSchematic")) {
            return PASTE_NODE;
        }
        if (className.endsWith("TaskDeleteArea")) {
            return DELETE_NODE;
        }
        if (className.endsWith("TaskFillArea")) {
            return FILL_NODE;
        }
        return DATA_PROVIDER_NODE;
    }

    private static ServerPlayer taskPlayer(Object task) {
        try {
            final Object context = fieldValue(task, "context");
            if (context == null) {
                return null;
            }
            final Object player = context.getClass().getMethod("player").invoke(context);
            return player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static ServerLevel taskLevel(Object task, ServerPlayer fallback) {
        try {
            final Object context = fieldValue(task, "context");
            if (context != null) {
                final Object level = context.getClass().getMethod("level").invoke(context);
                if (level instanceof ServerLevel serverLevel) {
                    return serverLevel;
                }
            }
        } catch (Throwable ignored) {
        }
        return fallback.level();
    }

    private static Object fieldValue(Object target, String name) throws Exception {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                final Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException ignored) {
            }
        }
        return null;
    }

    private static void warnOnce(Throwable error) {
        if (!warned) {
            warned = true;
            CrythstCreative.LOGGER.warn(
                    "Could not verify Servux task plot permissions; task was blocked", error);
        }
    }

    private record Decision(boolean allowed, ServerPlayer player) {
    }
}

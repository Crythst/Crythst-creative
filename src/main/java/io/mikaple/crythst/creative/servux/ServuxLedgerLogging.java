package io.mikaple.crythst.creative.servux;

import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Tracks the currently executing Servux task on the server thread so block
 * writes performed directly by Servux can be attributed in Ledger.
 *
 * <p>The optional Servux task mixins call into this class only while
 * {@code TaskScheduler.runTasks} is executing a task. When no Servux task is
 * active the Ledger chunk hook is a cheap no-op.</p>
 */
public final class ServuxLedgerLogging {
    private static final ThreadLocal<Deque<Entry>> ACTIVE =
            ThreadLocal.withInitial(ArrayDeque::new);

    private ServuxLedgerLogging() {
    }

    public static void beginTick() {
        ACTIVE.get().clear();
    }

    public static void endTick() {
        ACTIVE.get().clear();
    }

    public static void enterTask(Object task) {
        if (task == null) {
            return;
        }
        ACTIVE.get().push(entry(task));
    }

    public static void exitTask(Object task) {
        final Deque<Entry> stack = ACTIVE.get();
        if (stack.isEmpty()) {
            return;
        }
        if (stack.peek().task() == task) {
            stack.pop();
        } else {
            stack.removeIf(entry -> entry.task() == task);
        }
        if (stack.isEmpty()) {
            ACTIVE.remove();
        }
    }

    public static boolean isActive() {
        return !ACTIVE.get().isEmpty();
    }

    public static Entry current() {
        return ACTIVE.get().peek();
    }

    private static Entry entry(Object task) {
        ServerPlayer player = null;
        String operation = "";
        try {
            final Object context = fieldValue(task, "context");
            if (context != null) {
                final Object value = context.getClass().getMethod("player").invoke(context);
                if (value instanceof ServerPlayer serverPlayer) {
                    player = serverPlayer;
                }
                try {
                    final Method name = context.getClass().getMethod("name");
                    final Object label = name.invoke(context);
                    if (label instanceof String text && !text.isBlank()) {
                        operation = text;
                    }
                } catch (NoSuchMethodException ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        final String source = operation.isBlank()
                ? "Servux" : "Servux " + operation;
        return new Entry(task, player, source);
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

    public record Entry(Object task, ServerPlayer player, String source) {
    }
}

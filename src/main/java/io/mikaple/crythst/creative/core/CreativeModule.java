package io.mikaple.crythst.creative.core;

/**
 * A feature module that plugs into the shared creative core.
 *
 * <p>Implementations register commands/listeners and must be safe to call once
 * during mod initialization. Long-running or world-specific state belongs in a
 * per-server or per-player service, not in the module singleton.</p>
 */
public interface CreativeModule {
    /** Stable module id used in logs and diagnostics, for example {@code worldedit}. */
    String id();

    /** Registers commands and events. Called once on the main thread. */
    void initialize();
}

package io.mikaple.crythst.creative.axiom;

/** Axiom server protocol config, loaded through Crythst's ConfigFile API. */
public final class AxiomConfig {
    public boolean enabled = true;
    public boolean requirePermission = true;
    public boolean defaultPermissions = true;
    public int apiVersion = 10;
    public int blueprintVersion = 2;
    public int tunnelSplitSize = 31_000;
    public int maximumTunnelPacketSize = 2_097_152;
    public int handshakeIntervalTicks = 20;
    /** Accept clients translated by ViaVersion using its block-state/NBT mappings. */
    public boolean supportViaVersion = true;

    public AxiomConfig sanitise() {
        apiVersion = Math.max(1, apiVersion);
        blueprintVersion = Math.max(1, blueprintVersion);
        tunnelSplitSize = Math.max(2, tunnelSplitSize);
        maximumTunnelPacketSize = Math.max(1024, maximumTunnelPacketSize);
        handshakeIntervalTicks = Math.max(20, handshakeIntervalTicks);
        return this;
    }
}

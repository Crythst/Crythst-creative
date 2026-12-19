package io.mikaple.crythst.creative.servux;

import io.mikaple.crythst.api.perm.Perms;
import io.mikaple.crythst.api.perm.Subject;
import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.auth.AuthService;
import io.mikaple.crythst.creative.core.CreativeModule;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionEvents;
import net.fabricmc.fabric.api.permission.v1.PermissionNode;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/**
 * Bridges Servux's Fabric Permission API checks into Crythst permissions.
 *
 * <p>Servux asks Fabric Permission API for identifiers such as
 * {@code servux:structure_bounding_boxes.data_provider}. Those are mapped to
 * {@code crythst.creative.servux.<path>} nodes so they can be granted or denied
 * through the normal Crythst permission system. The optional Servux mod itself
 * remains a separate runtime mod; this bridge only activates when it makes
 * permission requests.</p>
 */
public final class ServuxModule implements CreativeModule {
    private static final String NAMESPACE = "servux";
    private static final String ROOT = CreativePermissions.SERVUX + ".";

    @Override
    public String id() {
        return "servux";
    }

    @Override
    public void initialize() {
        PermissionEvents.ON_REQUEST.register(new PermissionEvents.OnRequest() {
            @Override
            public <T> T handlePermissionRequest(PermissionContext context,
                                                 PermissionNode<T> node) {
                if (!NAMESPACE.equals(node.key().getNamespace())) {
                    return null;
                }
                final boolean allowed = allowed(context, nodeFor(node.key()));
                try {
                    return node.cast(allowed);
                } catch (ClassCastException ignored) {
                    return null;
                }
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ServuxPlotGuard.clear());
        CrythstCreative.LOGGER.info(
                "Servux permission bridge enabled (nodes under crythst.creative.servux)");
    }

    /** Converts a Servux permission identifier to a Crythst node. */
    public static String nodeFor(Identifier identifier) {
        final String path = identifier.getPath().replace('/', '.');
        return ROOT + path;
    }

    private static boolean allowed(PermissionContext context, String node) {
        final Entity entity = context.get(PermissionContext.ENTITY);
        if (entity instanceof ServerPlayer player) {
            return playerAllowed(player, node);
        }
        final CommandSourceStack source = context.get(PermissionContext.COMMAND_SOURCE_STACK);
        if (source != null) {
            final ServerPlayer sourcePlayer = source.getPlayer();
            if (sourcePlayer != null) {
                return playerAllowed(sourcePlayer, node);
            }
            return CreativePermissions.allowed(source, node);
        }
        final UUID uuid = context.uuid();
        if (uuid == null || uuid.equals(new UUID(0L, 0L))) {
            // Console/system/command source without a player identity.
            return true;
        }
        final MinecraftServer server = context.get(PermissionContext.SERVER);
        if (server != null) {
            final ServerPlayer online = server.getPlayerList().getPlayer(uuid);
            if (online != null) {
                return playerAllowed(online, node);
            }
        }
        return CreativePermissions.defaultAllowed(node) || Perms.has(Subject.user(uuid), node);
    }

    private static boolean playerAllowed(ServerPlayer player, String node) {
        if (!AuthService.isAuthenticated(player)) {
            return false;
        }
        return CreativePermissions.allowed(player, node);
    }
}

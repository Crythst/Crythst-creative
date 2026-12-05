package io.mikaple.crythst.creative.plot;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlotPermissionsTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void operatorsBypassPlotProtection() {
        assertTrue(PlotPermissions.canBypass(LevelBasedPermissionSet.GAMEMASTER));
        assertTrue(PlotPermissions.canBypass(LevelBasedPermissionSet.ADMIN));
        assertTrue(PlotPermissions.canBypass(LevelBasedPermissionSet.OWNER));
    }

    @Test
    void regularPlayersDoNotBypassPlotProtection() {
        assertFalse(PlotPermissions.canBypass(LevelBasedPermissionSet.MODERATOR));
        assertFalse(PlotPermissions.canBypass(
                net.minecraft.server.permissions.PermissionSet.NO_PERMISSIONS));
    }
}

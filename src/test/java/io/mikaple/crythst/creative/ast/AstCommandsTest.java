package io.mikaple.crythst.creative.ast;

import net.minecraft.core.Rotations;
import net.minecraft.server.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AstCommandsTest {
    private static final float EPSILON = 1.0e-4f;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void mirrorReversesYawAndRoll() {
        final Rotations mirrored = AstCommands.mirrorRotations(
                new Rotations(15.0f, 30.0f, 45.0f));

        assertEquals(15.0f, mirrored.x(), EPSILON);
        assertEquals(-30.0f, mirrored.y(), EPSILON);
        assertEquals(-45.0f, mirrored.z(), EPSILON);
    }

    @Test
    void mirrorSwapsLeftAndRightLimbs() {
        final Rotations left = new Rotations(10.0f, 20.0f, 30.0f);
        final Rotations right = new Rotations(-10.0f, -20.0f, -30.0f);
        final Rotations zero = new Rotations(0.0f, 0.0f, 0.0f);
        final ArmorStand.ArmorStandPose pose = new ArmorStand.ArmorStandPose(
                zero, zero, left, right,
                new Rotations(5.0f, 6.0f, 7.0f), new Rotations(8.0f, 9.0f, 10.0f));

        final ArmorStand.ArmorStandPose mirrored = AstCommands.mirrorPose(pose);

        assertEquals(AstCommands.mirrorRotations(right), mirrored.leftArm());
        assertEquals(AstCommands.mirrorRotations(left), mirrored.rightArm());
        assertEquals(AstCommands.mirrorRotations(new Rotations(8.0f, 9.0f, 10.0f)),
                mirrored.leftLeg());
        assertEquals(AstCommands.mirrorRotations(new Rotations(5.0f, 6.0f, 7.0f)),
                mirrored.rightLeg());
    }
}

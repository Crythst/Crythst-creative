package io.mikaple.crythst.creative.brush;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Registry shared by GoBrush-style and VoxelSniper-style commands. */
public final class BrushRegistry {
    private static final Map<String, Brush> BRUSHES = new LinkedHashMap<>();

    static {
        register(new SphereBrush(false), "sphere", "ball", "b", "sniper-ball");
        register(new SphereBrush(true), "hsphere", "hollow-sphere");
        register(new CylinderBrush(false), "cylinder", "cyl", "c", "disc", "d", "sniper-disc");
        register(new CylinderBrush(true), "hcylinder", "hcyl", "hollow-cylinder");
        register(new CubeBrush(false), "cube", "cuboid", "v", "voxel", "sniper-voxel");
        register(new CubeBrush(true), "hcube", "hollow-cube");
        register(new SingleBrush(), "single", "snipe", "s", "point");
        register(new ConeBrush(), "cone", "sniper-cone");
        register(new OverlayBrush(false), "over", "overlay");
        register(new OverlayBrush(true), "under", "underlay");
        register(new ErodeBrush(false), "e", "erode");
        register(new ErodeBrush(true), "melt");
        register(new SplatterBrush(), "splatter", "sb", "sd", "sv", "svd", "sover");
        register(new DrainBrush(), "drain", "dr");
        register(new SnowBrush(), "snow");
        // Arceon-style aliases and extra shapes.
        register(new ErodeBrush(false), "erodeblend", "erode-blend");
        register(new SpikeBrush(), "spike");
        register(new BoulderBrush(), "boulder", "rock");
    }

    private BrushRegistry() {
    }

    public static void register(Brush brush, String... aliases) {
        BRUSHES.put(brush.id().toLowerCase(Locale.ROOT), brush);
        for (String alias : aliases) {
            BRUSHES.put(alias.toLowerCase(Locale.ROOT), brush);
        }
    }

    public static Optional<Brush> find(String name) {
        return name == null ? Optional.empty()
                : Optional.ofNullable(BRUSHES.get(name.trim().toLowerCase(Locale.ROOT)));
    }

    public static List<String> names() {
        return BRUSHES.keySet().stream().sorted().toList();
    }
}

package io.mikaple.crythst.creative.plot.flag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * PlotSquared-compatible flag catalog with clearer canonical names.
 *
 * <p>Old names are aliases, not separate flags: {@code use} and
 * {@code interaction.blocks.use} read/write the same value. Canonical names
 * answer three questions directly: <em>what area</em> (interaction, damage,
 * world, entities, movement, environment, notification, plot), <em>what
 * action</em>, and <em>what subject</em>.</p>
 */
public final class PlotFlagRegistry {
    private static final Map<String, PlotFlag> BY_ID = new LinkedHashMap<>();
    private static final Map<String, PlotFlag> BY_ALIAS = new LinkedHashMap<>();

    static {
        // Interaction ---------------------------------------------------
        add(PlotFlag.bool("interaction.blocks.use",
                "Players may use doors, buttons, levers, pressure plates and similar blocks",
                true, "interaction", "use"));
        add(PlotFlag.bool("interaction.containers.open",
                "Players may open chests, barrels, furnaces, hoppers and other containers",
                true, "interaction", "tile-interact", "container-interact"));
        add(PlotFlag.bool("interaction.entities.animals",
                "Players may feed, leash, breed and interact with animals",
                true, "interaction", "animal-interact"));
        add(PlotFlag.bool("interaction.entities.players",
                "Players may interact with other players (trading, leashes, name tags)",
                true, "interaction", "player-interact"));
        add(PlotFlag.bool("interaction.vehicles.use",
                "Players may enter and control boats, minecarts and other vehicles",
                true, "interaction", "vehicle-use"));
        add(PlotFlag.bool("interaction.vehicles.place",
                "Players may place boats, minecarts and other vehicles",
                true, "interaction", "vehicle-place"));
        add(PlotFlag.bool("interaction.vehicles.break",
                "Players may break boats, minecarts and other vehicles",
                true, "interaction", "vehicle-break"));
        add(PlotFlag.bool("interaction.misc",
                "Players may use miscellaneous interactable blocks not covered above",
                true, "interaction", "misc-interact"));
        add(PlotFlag.bool("interaction.projectiles.change",
                "Players may change projectile state (for example put arrows into cauldrons)",
                true, "interaction", "projectile-change"));

        // Damage --------------------------------------------------------
        add(PlotFlag.bool("damage.players.pvp",
                "Players may damage other players on this plot",
                false, "damage", "pvp"));
        add(PlotFlag.bool("damage.players.take",
                "Players may take damage from any source on this plot",
                true, "damage", "damage"));
        add(PlotFlag.bool("damage.fall",
                "Players take fall damage on this plot",
                true, "damage", "fall-damage"));
        add(PlotFlag.bool("damage.fire",
                "Players take fire and lava damage on this plot",
                true, "damage", "fire-damage"));
        add(PlotFlag.bool("damage.drowning",
                "Players take drowning damage on this plot",
                true, "damage", "drowning"));
        add(PlotFlag.bool("damage.invincible",
                "Players are invincible on this plot (overrides the damage flags)",
                false, "damage", "invincible"));

        // World / blocks ------------------------------------------------
        add(PlotFlag.bool("world.blocks.trusted_only",
                "Only the owner and trusted players may place or break blocks (recommended)",
                true, "world", "build", "protection"));
        add(PlotFlag.bool("world.blocks.place",
                "Blocks may be placed on this plot (subject to trusted-only protection)",
                true, "world", "place"));
        add(PlotFlag.bool("world.blocks.break",
                "Blocks may be broken on this plot (subject to trusted-only protection)",
                true, "world", "break"));
        add(PlotFlag.bool("world.explosions",
                "Explosions may destroy blocks and damage entities on this plot",
                false, "world", "explosive", "explosion"));
        add(PlotFlag.bool("world.fire.ignite",
                "Fire and lava may ignite blocks on this plot",
                false, "world", "block-ignition", "ignite"));
        add(PlotFlag.bool("world.fire.spread",
                "Fire may spread between blocks on this plot",
                false, "world", "block-burn", "fire-spread"));
        add(PlotFlag.bool("world.fluids.flow",
                "Water and lava may flow into or across this plot",
                false, "world", "liquid-flow", "flow"));
        add(PlotFlag.bool("world.redstone",
                "Redstone components may change state on this plot",
                true, "world", "redstone"));
        add(PlotFlag.bool("world.pistons",
                "Pistons may push and pull blocks on this plot",
                true, "world", "pistons"));
        add(PlotFlag.bool("world.growth.crops",
                "Crops may grow on this plot",
                true, "world", "crop-grow"));
        add(PlotFlag.bool("world.growth.grass",
                "Grass and flowers may spread on this plot",
                true, "world", "grass-grow"));
        add(PlotFlag.bool("world.growth.vines",
                "Vines may grow on this plot",
                true, "world", "vine-grow"));
        add(PlotFlag.bool("world.decay.leaves",
                "Leaves may decay on this plot",
                true, "world", "leaf-decay"));
        add(PlotFlag.bool("world.decay.soil",
                "Farmland may dry out on this plot",
                true, "world", "soil-dry"));
        add(PlotFlag.bool("world.decay.coral",
                "Coral may dry out on this plot",
                true, "world", "coral-dry"));
        add(PlotFlag.bool("world.oxidize.copper",
                "Copper may oxidize on this plot",
                true, "world", "copper-oxidation"));
        add(PlotFlag.bool("world.weather.snow_form",
                "Snow may form on this plot",
                true, "world", "snow-form"));
        add(PlotFlag.bool("world.weather.snow_melt",
                "Snow may melt on this plot",
                true, "world", "snow-melt"));
        add(PlotFlag.bool("world.weather.ice_form",
                "Ice may form on this plot",
                true, "world", "ice-form"));
        add(PlotFlag.bool("world.weather.ice_melt",
                "Ice may melt on this plot",
                true, "world", "ice-melt"));

        // Entities ------------------------------------------------------
        add(PlotFlag.bool("entities.hostile.spawn",
                "Hostile mobs may spawn on this plot",
                false, "entities", "hostile", "hostile-spawn"));
        add(PlotFlag.bool("entities.passive.spawn",
                "Passive animals may spawn on this plot",
                true, "entities", "animal-spawn", "passive-spawn"));
        add(PlotFlag.bool("entities.mobs.place",
                "Players may place mobs (spawn eggs, spawners) on this plot",
                true, "entities", "mob-place"));
        add(PlotFlag.bool("entities.mobs.break",
                "Players may remove mobs on this plot",
                true, "entities", "mob-break"));
        add(PlotFlag.bool("entities.mobs.interact",
                "Players may interact with mobs on this plot",
                true, "entities", "mob-interact"));

        // Movement / player state ---------------------------------------
        add(PlotFlag.bool("movement.flight",
                "Players may fly on this plot",
                false, "movement", "flight", "fly"));
        add(PlotFlag.enumeration("movement.gamemode",
                "Game mode forced while inside this plot (none = do not force)",
                "none", List.of("none", "survival", "creative", "adventure", "spectator"),
                "movement", "gamemode"));
        add(PlotFlag.enumeration("environment.time",
                "Time forced while inside this plot (none = do not force)",
                "none", List.of("none", "day", "noon", "sunset", "night", "midnight", "sunrise"),
                "environment", "time"));
        add(PlotFlag.enumeration("environment.weather",
                "Weather forced while inside this plot (none = do not force)",
                "none", List.of("none", "clear", "rain", "thunder"),
                "environment", "weather"));

        // Notifications / plot management -------------------------------
        add(PlotFlag.bool("notification.enter",
                "Notify the plot owner when a player enters",
                false, "notification", "notify-enter"));
        add(PlotFlag.bool("notification.leave",
                "Notify the plot owner when a player leaves",
                false, "notification", "notify-leave"));
        add(PlotFlag.bool("visibility.info",
                "Hide plot information from other players",
                false, "visibility", "hide-info"));
        add(PlotFlag.bool("plot.keep_inventory",
                "Players keep their inventory when dying on this plot",
                false, "plot", "keep-inventory"));
        add(PlotFlag.bool("plot.keep_interact",
                "Players keep their interaction state when leaving this plot",
                false, "plot", "keep-interact"));
        add(PlotFlag.bool("plot.force_home",
                "Players are sent to the plot home when entering the plot",
                false, "plot", "force-home"));
        add(PlotFlag.bool("plot.chat",
                "Players may chat while inside this plot",
                true, "plot", "chat"));
        add(PlotFlag.string("plot.music",
                "Music track played while inside this plot (empty = none)",
                "", "plot", "music"));
        add(PlotFlag.bool("plot.titles",
                "Show plot titles on enter",
                true, "plot", "titles"));
        add(PlotFlag.bool("plot.spawn",
                "Allow natural mob spawning on this plot",
                true, "plot", "spawn"));
    }

    private PlotFlagRegistry() {
    }

    private static void add(PlotFlag flag) {
        if (BY_ID.putIfAbsent(flag.id(), flag) != null) {
            throw new IllegalStateException("duplicate plot flag id: " + flag.id());
        }
        for (String alias : flag.aliases()) {
            final PlotFlag previous = BY_ALIAS.putIfAbsent(alias, flag);
            if (previous != null && previous != flag) {
                throw new IllegalStateException("plot flag alias collision: " + alias);
            }
        }
    }

    public static Optional<PlotFlag> resolve(String name) {
        if (name == null) {
            return Optional.empty();
        }
        final String key = name.trim().toLowerCase(Locale.ROOT);
        final PlotFlag canonical = BY_ID.get(key);
        return Optional.ofNullable(canonical != null ? canonical : BY_ALIAS.get(key));
    }

    public static List<PlotFlag> all() {
        return List.copyOf(BY_ID.values());
    }

    public static Map<String, List<PlotFlag>> byCategory() {
        final Map<String, List<PlotFlag>> categories = new LinkedHashMap<>();
        for (PlotFlag flag : BY_ID.values()) {
            categories.computeIfAbsent(flag.category(), ignored -> new ArrayList<>()).add(flag);
        }
        return Collections.unmodifiableMap(categories);
    }

    public static Set<String> canonicalNames() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(BY_ID.keySet()));
    }

    /** Suggested flag names for Brigadier completion, canonical first. */
    public static List<String> suggestionNames() {
        final List<String> names = new ArrayList<>(BY_ID.keySet());
        names.addAll(BY_ALIAS.keySet());
        names.sort(String::compareTo);
        return names;
    }
}

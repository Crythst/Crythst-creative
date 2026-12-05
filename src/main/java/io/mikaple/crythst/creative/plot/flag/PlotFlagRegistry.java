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
 * PlotSquared 7.x-compatible plot flag catalog with clearer canonical names.
 *
 * <p>Old PlotSquared ids are aliases, not separate flags: {@code break},
 * {@code place} and {@code use} are block allowlists (hence the
 * {@code .allowlist} suffix), {@code explosive} is not a real id, and
 * {@code hostile} was split into attack/interact/cap flags.</p>
 */
public final class PlotFlagRegistry {
    private static final Map<String, PlotFlag> BY_ID = new LinkedHashMap<>();
    private static final Map<String, PlotFlag> BY_ALIAS = new LinkedHashMap<>();

    static {
        // Interaction / build / item -----------------------------------
        add(PlotFlag.blockList("build.block.break.allowlist",
                "Blocks that non-members may break; empty means none", "build", "break"));
        add(PlotFlag.blockList("build.block.place.allowlist",
                "Blocks that non-members may place; empty means none", "build", "place"));
        add(PlotFlag.blockList("interact.block.use.allowlist",
                "Blocks that non-members may right-click; empty means none", "interact", "use"));
        add(PlotFlag.bool("interact.device.allow",
                "Non-members may use buttons, levers, doors and pressure plates",
                false, "interact", "device-interact"));
        add(PlotFlag.bool("interact.misc.allow",
                "Non-members may interact with armour stands, paintings, item frames and other misc entities",
                false, "interact", "misc-interact", "hanging-interact"));
        add(PlotFlag.bool("interact.sculk-sensor.allow",
                "Non-members may trigger sculk sensors",
                false, "interact", "sculk-sensor-interact"));
        add(PlotFlag.bool("interact.entity.interaction.allow",
                "Non-members may interact with Minecraft interaction entities",
                false, "interact", "interaction-interact"));
        add(PlotFlag.bool("interact.entity.animal.allow",
                "Non-members may interact with animals",
                false, "interact", "animal-interact"));
        add(PlotFlag.bool("interact.entity.hostile.allow",
                "Non-members may interact with hostile mobs",
                false, "interact", "hostile-interact"));
        add(PlotFlag.bool("interact.entity.tamed.allow",
                "Non-members may interact with tamed entities",
                false, "interact", "tamed-interact"));
        add(PlotFlag.bool("interact.entity.villager.allow",
                "Non-members may interact with villagers",
                false, "interact", "villager-interact"));
        add(PlotFlag.bool("interact.entity.player.allow",
                "Non-members may right-click players (this is not PvP)",
                false, "interact", "player-interact"));
        add(PlotFlag.bool("interact.entity.vehicle.allow",
                "Non-members may enter or use vehicles",
                false, "interact", "vehicle-use"));
        add(PlotFlag.bool("interact.sign.edit.allow",
                "Non-members may edit signs",
                false, "interact", "edit-sign"));
        add(PlotFlag.bool("interact.lectern.take-book.allow",
                "Non-members may take books from lecterns",
                false, "interact", "lectern-read-book"));
        add(PlotFlag.bool("interact.fishing.allow",
                "Non-members may fish inside the plot",
                false, "interact", "fishing"));
        add(PlotFlag.bool("interact.projectile.shoot.allow",
                "Non-members may shoot projectiles inside the plot",
                false, "interact", "projectiles"));
        add(PlotFlag.bool("build.entity.hanging.break.allow",
                "Non-members may break paintings and item frames",
                false, "build", "hanging-break"));
        add(PlotFlag.bool("build.entity.hanging.place.allow",
                "Non-members may place paintings and item frames",
                false, "build", "hanging-place"));
        add(PlotFlag.bool("build.entity.vehicle.break.allow",
                "Non-members may break vehicles",
                false, "build", "vehicle-break"));
        add(PlotFlag.bool("build.entity.vehicle.place.allow",
                "Non-members may place vehicles",
                false, "build", "vehicle-place"));
        add(PlotFlag.bool("build.entity.misc.break.allow",
                "Non-members may break armour stands and other misc entities",
                false, "build", "misc-break"));
        add(PlotFlag.bool("build.entity.misc.place.allow",
                "Non-members may place armour stands and other misc entities",
                false, "build", "misc-place"));
        add(PlotFlag.bool("build.mob.break.allow",
                "Mobs may break blocks on this plot",
                false, "build", "mob-break"));
        add(PlotFlag.bool("build.mob.place.allow",
                "Mobs may place blocks on this plot",
                false, "build", "mob-place"));
        add(PlotFlag.bool("build.entity.change-block.allow",
                "Entities may change blocks when no more specific flag applies",
                false, "build", "entity-change-block"));
        add(PlotFlag.bool("build.projectile.change-block.allow",
                "Projectiles may change blocks",
                false, "build", "projectile-change-block"));
        add(PlotFlag.bool("build.block.instabreak.allow",
                "Survival players may break blocks instantly",
                false, "build", "instabreak"));
        add(PlotFlag.bool("item.block.drop.allow",
                "Broken blocks drop items",
                true, "item", "tile-drop"));
        add(PlotFlag.bool("item.player.drop.allow",
                "Players may drop items",
                true, "item", "item-drop"));
        add(PlotFlag.bool("item.pickup.members-only",
                "Only members may pick up dropped items",
                false, "item", "drop-protection"));
        add(PlotFlag.bool("player.death.keep-inventory",
                "Players keep their inventory when dying",
                false, "player", "keep-inventory"));
        add(PlotFlag.bool("item.creative-copy.prevent",
                "Prevent non-members from copying item NBT in creative",
                false, "item", "prevent-creative-copy"));
        add(PlotFlag.bool("interact.wind-charge.allow",
                "Non-members may use wind charges",
                false, "interact", "wind-charge"));

        // Damage / combat ----------------------------------------------
        add(PlotFlag.bool("damage.entity.animal.allow",
                "Non-members may attack animals",
                false, "damage", "animal-attack"));
        add(PlotFlag.bool("damage.entity.hostile.allow",
                "Non-members may attack hostile mobs",
                false, "damage", "hostile-attack"));
        add(PlotFlag.bool("damage.entity.tamed.allow",
                "Non-members may attack tamed entities",
                false, "damage", "tamed-attack"));
        add(PlotFlag.bool("damage.player-vs-player.allow",
                "Players may damage other players",
                false, "damage", "pvp"));
        add(PlotFlag.bool("damage.player-vs-mob.allow",
                "Players may attack mobs (not other players)",
                false, "damage", "pve"));
        add(PlotFlag.bool("damage.player.receive.deny",
                "Players are immune to all damage on this plot",
                false, "damage", "invincible"));
        add(PlotFlag.bool("damage.explosion.block.allow",
                "Explosions may destroy blocks",
                false, "damage", "explosion", "explosive"));

        // World / environment -----------------------------------------
        add(PlotFlag.enumeration("world.weather.mode",
                "Forced visual weather (off = inherit world weather)",
                "off", List.of("off", "clear", "rain", "reset"), "world", "weather"));
        add(PlotFlag.longValue("world.time.value",
                "Forced visual time; Long.MIN_VALUE means disabled",
                Long.MIN_VALUE, "world", "time"));
        add(PlotFlag.bool("world.beacon-effects.allow",
                "Beacon effects work on this plot",
                true, "world", "beacon-effects"));
        add(PlotFlag.bool("world.redstone.allow",
                "Redstone works on this plot",
                true, "world", "redstone"));
        add(PlotFlag.bool("world.physics.allow",
                "Block physics work on this plot (old disable-physics is inverted)",
                false, "world", "disable-physics"));
        add(PlotFlag.enumeration("world.liquid.flow.mode",
                "Liquid flow policy (default = inherit world)",
                "default", List.of("true", "false", "default"), "world", "liquid-flow"));
        add(PlotFlag.bool("world.fire.burn.allow",
                "Blocks may burn",
                false, "world", "block-burn", "fire-spread"));
        add(PlotFlag.bool("world.fire.ignite.allow",
                "Blocks may be ignited",
                true, "world", "block-ignition"));
        add(PlotFlag.bool("world.growth.grass.allow",
                "Grass may grow", true, "world", "grass-grow"));
        add(PlotFlag.bool("world.growth.vine.allow",
                "Vines may grow", true, "world", "vine-grow"));
        add(PlotFlag.bool("world.growth.mycelium.allow",
                "Mycelium may spread", true, "world", "mycel-grow"));
        add(PlotFlag.bool("world.growth.crop.allow",
                "Crops may grow", true, "world", "crop-grow"));
        add(PlotFlag.bool("world.growth.kelp.allow",
                "Kelp may grow", true, "world", "kelp-grow"));
        add(PlotFlag.bool("world.decay.leaf.allow",
                "Leaves may decay", true, "world", "leaf-decay"));
        add(PlotFlag.bool("world.snow.form.allow",
                "Snow may form", false, "world", "snow-form"));
        add(PlotFlag.bool("world.snow.melt.allow",
                "Snow may melt", true, "world", "snow-melt"));
        add(PlotFlag.bool("world.ice.form.allow",
                "Ice may form", false, "world", "ice-form"));
        add(PlotFlag.bool("world.ice.melt.allow",
                "Ice may melt", false, "world", "ice-melt"));
        add(PlotFlag.bool("world.soil.dry.allow",
                "Farmland may dry out", false, "world", "soil-dry"));
        add(PlotFlag.bool("world.coral.dry.allow",
                "Coral may dry out", false, "world", "coral-dry"));
        add(PlotFlag.bool("world.copper.oxidize.allow",
                "Copper may oxidize", false, "world", "copper-oxide", "copper-oxidation"));
        add(PlotFlag.bool("world.concrete.harden.allow",
                "Concrete powder may harden", true, "world", "concrete-harden"));
        add(PlotFlag.bool("world.effect.weaving-cobweb.allow",
                "Weaving effect may place cobwebs on death", false, "world",
                "weaving-death-place"));
        add(PlotFlag.bool("world.worldedit.allow",
                "WorldEdit/FAWE may modify this plot (old no-worldedit is inverted)",
                true, "world", "no-worldedit"));
        add(PlotFlag.bool("world.portal.create.deny",
                "Players may not create portals", false, "world", "deny-portals"));

        // Entity caps --------------------------------------------------
        add(PlotFlag.integer("entity.cap.animal",
                "Maximum animals (Integer.MAX_VALUE = unlimited)",
                Integer.MAX_VALUE, "entity", "animal-cap"));
        add(PlotFlag.integer("entity.cap.total",
                "Maximum total entities (Integer.MAX_VALUE = unlimited)",
                Integer.MAX_VALUE, "entity", "entity-cap"));
        add(PlotFlag.integer("entity.cap.hostile",
                "Maximum hostile mobs (Integer.MAX_VALUE = unlimited)",
                Integer.MAX_VALUE, "entity", "hostile-cap"));
        add(PlotFlag.integer("entity.cap.misc",
                "Maximum misc entities (Integer.MAX_VALUE = unlimited)",
                Integer.MAX_VALUE, "entity", "misc-cap"));
        add(PlotFlag.integer("entity.cap.mob",
                "Maximum mobs (Integer.MAX_VALUE = unlimited)",
                Integer.MAX_VALUE, "entity", "mob-cap"));
        add(PlotFlag.integer("entity.cap.vehicle",
                "Maximum vehicles (Integer.MAX_VALUE = unlimited)",
                Integer.MAX_VALUE, "entity", "vehicle-cap"));

        // Movement / access -------------------------------------------
        add(PlotFlag.enumeration("movement.flight.mode",
                "Flight policy (default = inherit world)",
                "default", List.of("true", "false", "default"), "movement", "fly"));
        add(PlotFlag.bool("movement.player.forcefield.allow",
                "Members' forcefield pushes non-members away", false, "movement",
                "forcefield"));
        add(PlotFlag.bool("movement.plot.exit.deny",
                "Players may not leave the plot", false, "movement", "deny-exit"));
        add(PlotFlag.enumeration("movement.teleport.deny-group",
                "Group that may not teleport into the plot",
                "none", List.of("none", "members", "trusted", "nonmembers", "nontrusted",
                        "nonowners"), "movement", "deny-teleport"));
        add(PlotFlag.bool("movement.portal.travel.deny",
                "Players may not travel through portals from this plot", false,
                "movement", "deny-portal-travel"));

        // Notifications / visual --------------------------------------
        add(PlotFlag.bool("notify.plot.enter",
                "Notify the owner when someone enters", false, "notify", "notify-enter"));
        add(PlotFlag.bool("notify.plot.leave",
                "Notify the owner when someone leaves", false, "notify", "notify-leave"));
        add(PlotFlag.string("notify.plot.greeting",
                "Message shown when entering the plot", "", "notify", "greeting"));
        add(PlotFlag.string("notify.plot.farewell",
                "Message shown when leaving the plot", "", "notify", "farewell"));
        add(PlotFlag.bool("notify.plot.chat.allow",
                "Plot chat is enabled", true, "notify", "chat"));
        add(PlotFlag.enumeration("notify.plot.titles.mode",
                "Whether to show enter titles (none = inherit world)",
                "none", List.of("none", "true", "false"), "notify", "titles"));
        add(PlotFlag.string("notify.plot.title.text",
                "Title and subtitle text shown on enter", "", "notify", "plot-title",
                "title"));
        add(PlotFlag.bool("notify.plot.info.hide",
                "Hide plot information from other players", false, "notify", "hide-info"));
        add(PlotFlag.string("notify.plot.music.track",
                "Music disc item played inside the plot (air = none)", "air", "notify",
                "music"));

        // Plot management / player ------------------------------------
        add(PlotFlag.string("plot.meta.description",
                "Plot description", "", "plot", "description"));
        add(PlotFlag.doubleValue("plot.economy.price",
                "Plot purchase price; 0 means not purchasable", 0.0, "plot", "price"));
        add(PlotFlag.bool("plot.owner.server",
                "Treat the server as the plot owner", false, "plot", "server-plot"));
        add(PlotFlag.mixed("plot.expiry.keep",
                "Keep the plot forever (true), normal expiry (false), or a custom duration",
                "false", "plot", "keep"));
        add(PlotFlag.internal("plot.state.done",
                "Internal completed-state marker", PlotFlagType.STRING, "", "plot"));
        add(PlotFlag.internal("plot.debug.analysis",
                "Internal analysis data", PlotFlagType.STRING, "", "plot"));
        add(PlotFlag.stringList("plot.command.blocklist",
                "Commands blocked inside this plot", "plot", "blocked-cmds"));
        add(PlotFlag.enumeration("player.gamemode.owner",
                "Game mode for the owner and members",
                "default", List.of("survival", "creative", "adventure", "spectator", "default"),
                "player", "gamemode"));
        add(PlotFlag.enumeration("player.gamemode.guest",
                "Game mode for guests",
                "default", List.of("survival", "creative", "adventure", "spectator", "default"),
                "player", "guest-gamemode"));
        add(PlotFlag.timed("player.feed.interval",
                "Feed interval (0 0 = disabled)", "0 0", "player", "feed"));
        add(PlotFlag.timed("player.heal.interval",
                "Heal interval (0 0 = disabled)", "0 0", "player", "heal"));
        add(PlotFlag.bool("access.plot.untrusted-visit.allow",
                "Allow untrusted players to visit the plot", true, "access",
                "untrusted-visit"));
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

    /** All user-visible flags. */
    public static List<PlotFlag> all() {
        return BY_ID.values().stream().filter(flag -> !flag.isInternal()).toList();
    }

    /** All flags including internal ones. */
    public static List<PlotFlag> allIncludingInternal() {
        return List.copyOf(BY_ID.values());
    }

    public static Map<String, List<PlotFlag>> byCategory() {
        final Map<String, List<PlotFlag>> categories = new LinkedHashMap<>();
        for (PlotFlag flag : BY_ID.values()) {
            if (!flag.isInternal()) {
                categories.computeIfAbsent(flag.category(), ignored -> new ArrayList<>()).add(flag);
            }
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

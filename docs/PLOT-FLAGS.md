# Plot flag names

Canonical names follow `domain.subject.action` and state the real type and
semantics. Every flag has translation keys under
`crythst_creative.plot.flag.<id>` and
`crythst_creative.plot.flag.<id>.desc` in `en_us` and `zh_cn`. `/plot flag
list` paginates eight flags per page and includes a hover description. Old PlotSquared 7.x ids are aliases. `break`, `place` and `use` are
**block allowlists**, not booleans; that is why the canonical names end in
`.allowlist`.

Use:

```text
/plot flag list
/plot flag list build
/plot flag list build 2
/plot flag info pvp
/plot flag set damage.player-vs-player.allow true
/plot flag set build.block.place.allowlist stone,dirt,#planks
```

## Interaction / build / item

| Canonical | Old names | Type | Default | Meaning |
| --- | --- | --- | --- | --- |
| `build.block.break.allowlist` | `break` | block list | empty | Blocks non-members may break. |
| `build.block.place.allowlist` | `place` | block list | empty | Blocks non-members may place. |
| `interact.block.use.allowlist` | `use` | block list | empty | Blocks non-members may right-click. |
| `interact.device.allow` | `device-interact` | bool | false | Buttons, levers, doors, plates. |
| `interact.misc.allow` | `misc-interact`, `hanging-interact` | bool | false | Armour stands, paintings, frames, misc entities. |
| `interact.sculk-sensor.allow` | `sculk-sensor-interact` | bool | false | Trigger sculk sensors. |
| `interact.entity.interaction.allow` | `interaction-interact` | bool | false | Minecraft interaction entities. |
| `interact.entity.animal.allow` | `animal-interact` | bool | false | Animals. |
| `interact.entity.hostile.allow` | `hostile-interact` | bool | false | Hostile mobs. |
| `interact.entity.tamed.allow` | `tamed-interact` | bool | false | Tamed entities. |
| `interact.entity.villager.allow` | `villager-interact` | bool | false | Villagers. |
| `interact.entity.player.allow` | `player-interact` | bool | false | Right-click players (not PvP). |
| `interact.entity.vehicle.allow` | `vehicle-use` | bool | false | Enter/use vehicles. |
| `interact.sign.edit.allow` | `edit-sign` | bool | false | Edit signs. |
| `interact.lectern.take-book.allow` | `lectern-read-book` | bool | false | Take books from lecterns. |
| `interact.fishing.allow` | `fishing` | bool | false | Fish inside the plot. |
| `interact.projectile.shoot.allow` | `projectiles` | bool | false | Shoot projectiles. |
| `build.entity.hanging.break.allow` | `hanging-break` | bool | false | Break paintings/item frames. |
| `build.entity.hanging.place.allow` | `hanging-place` | bool | false | Place paintings/item frames. |
| `build.entity.vehicle.break.allow` | `vehicle-break` | bool | false | Break vehicles. |
| `build.entity.vehicle.place.allow` | `vehicle-place` | bool | false | Place vehicles. |
| `build.entity.misc.break.allow` | `misc-break` | bool | false | Break misc entities. |
| `build.entity.misc.place.allow` | `misc-place` | bool | false | Place misc entities. |
| `build.mob.break.allow` | `mob-break` | bool | false | Mobs break blocks. |
| `build.mob.place.allow` | `mob-place` | bool | false | Mobs place blocks. |
| `build.entity.change-block.allow` | `entity-change-block` | bool | false | Fallback for entity block changes. |
| `build.projectile.change-block.allow` | `projectile-change-block` | bool | false | Projectiles change blocks. |
| `build.block.instabreak.allow` | `instabreak` | bool | false | Survival instant break. |
| `item.block.drop.allow` | `tile-drop` | bool | true | Broken blocks drop items. |
| `item.player.drop.allow` | `item-drop` | bool | true | Players may drop items. |
| `item.pickup.members-only` | `drop-protection` | bool | false | Only members pick up items. |
| `player.death.keep-inventory` | `keep-inventory` | bool | false | Keep inventory on death. |
| `item.creative-copy.prevent` | `prevent-creative-copy` | bool | false | Prevent NBT copying. |
| `interact.wind-charge.allow` | `wind-charge` | bool | false | Use wind charges. |

## Damage / combat

| Canonical | Old names | Type | Default | Meaning |
| --- | --- | --- | --- | --- |
| `damage.entity.animal.allow` | `animal-attack` | bool | false | Non-members attack animals. |
| `damage.entity.hostile.allow` | `hostile-attack` | bool | false | Non-members attack hostile mobs. |
| `damage.entity.tamed.allow` | `tamed-attack` | bool | false | Non-members attack tamed entities. |
| `damage.player-vs-player.allow` | `pvp` | bool | false | Player-vs-player damage. |
| `damage.player-vs-mob.allow` | `pve` | bool | false | Players attack mobs (not players). |
| `damage.player.receive.deny` | `invincible` | bool | false | Players are immune to damage. |
| `damage.explosion.block.allow` | `explosion`, `explosive` | bool | false | Explosions destroy blocks. |

## World / environment

| Canonical | Old names | Type | Default | Meaning |
| --- | --- | --- | --- | --- |
| `world.weather.mode` | `weather` | enum off/clear/rain/reset | off | Forced visual weather. |
| `world.time.value` | `time` | long | `Long.MIN_VALUE` | Forced visual time. |
| `world.beacon-effects.allow` | `beacon-effects` | bool | true | Beacon effects. |
| `world.redstone.allow` | `redstone` | bool | true | Redstone. |
| `world.physics.allow` | `disable-physics` | bool | false | Block physics (old value inverted). |
| `world.liquid.flow.mode` | `liquid-flow` | enum true/false/default | default | Liquid flow. |
| `world.fire.burn.allow` | `block-burn`, `fire-spread` | bool | false | Blocks burn. |
| `world.fire.ignite.allow` | `block-ignition` | bool | true | Blocks ignite. |
| `world.growth.grass.allow` | `grass-grow` | bool | true | Grass growth. |
| `world.growth.vine.allow` | `vine-grow` | bool | true | Vine growth. |
| `world.growth.mycelium.allow` | `mycel-grow` | bool | true | Mycelium spread. |
| `world.growth.crop.allow` | `crop-grow` | bool | true | Crop growth. |
| `world.growth.kelp.allow` | `kelp-grow` | bool | true | Kelp growth. |
| `world.decay.leaf.allow` | `leaf-decay` | bool | true | Leaf decay. |
| `world.snow.form.allow` | `snow-form` | bool | false | Snow forms. |
| `world.snow.melt.allow` | `snow-melt` | bool | true | Snow melts. |
| `world.ice.form.allow` | `ice-form` | bool | false | Ice forms. |
| `world.ice.melt.allow` | `ice-melt` | bool | false | Ice melts. |
| `world.soil.dry.allow` | `soil-dry` | bool | false | Farmland dries. |
| `world.coral.dry.allow` | `coral-dry` | bool | false | Coral dries. |
| `world.copper.oxidize.allow` | `copper-oxide`, `copper-oxidation` | bool | false | Copper oxidizes. |
| `world.concrete.harden.allow` | `concrete-harden` | bool | true | Concrete hardens. |
| `world.effect.weaving-cobweb.allow` | `weaving-death-place` | bool | false | Weaving cobwebs. |
| `world.worldedit.allow` | `no-worldedit` | bool | true | WorldEdit allowed (old value inverted). |
| `world.portal.create.deny` | `deny-portals` | bool | false | Deny portal creation. |

## Entity caps

| Canonical | Old names | Type | Default |
| --- | --- | --- | --- |
| `entity.cap.animal` | `animal-cap` | int | `Integer.MAX_VALUE` |
| `entity.cap.total` | `entity-cap` | int | `Integer.MAX_VALUE` |
| `entity.cap.hostile` | `hostile-cap` | int | `Integer.MAX_VALUE` |
| `entity.cap.misc` | `misc-cap` | int | `Integer.MAX_VALUE` |
| `entity.cap.mob` | `mob-cap` | int | `Integer.MAX_VALUE` |
| `entity.cap.vehicle` | `vehicle-cap` | int | `Integer.MAX_VALUE` |

## Movement / access

| Canonical | Old names | Type | Default |
| --- | --- | --- | --- |
| `movement.flight.mode` | `fly` | enum true/false/default | default |
| `movement.player.forcefield.allow` | `forcefield` | bool | false |
| `movement.plot.exit.deny` | `deny-exit` | bool | false |
| `movement.teleport.deny-group` | `deny-teleport` | enum none/members/trusted/nonmembers/nontrusted/nonowners | none |
| `movement.portal.travel.deny` | `deny-portal-travel` | bool | false |

## Notifications / plot management

| Canonical | Old names | Type | Default |
| --- | --- | --- | --- |
| `notify.plot.enter` | `notify-enter` | bool | false |
| `notify.plot.leave` | `notify-leave` | bool | false |
| `notify.plot.greeting` | `greeting` | string | empty |
| `notify.plot.farewell` | `farewell` | string | empty |
| `notify.plot.chat.allow` | `chat` | bool | true |
| `notify.plot.titles.mode` | `titles` | enum none/true/false | none |
| `notify.plot.title.text` | `plot-title`, `title` | string | empty |
| `notify.plot.info.hide` | `hide-info` | bool | false |
| `notify.plot.music.track` | `music` | item | air |
| `plot.meta.description` | `description` | string | empty |
| `plot.economy.price` | `price` | double | 0 |
| `plot.owner.server` | `server-plot` | bool | false |
| `plot.expiry.keep` | `keep` | mixed | false |
| `plot.command.blocklist` | `blocked-cmds` | string list | empty |
| `player.gamemode.owner` | `gamemode` | enum | default |
| `player.gamemode.guest` | `guest-gamemode` | enum | default |
| `player.feed.interval` | `feed` | timed | `0 0` |
| `player.heal.interval` | `heal` | timed | `0 0` |
| `access.plot.untrusted-visit.allow` | `untrusted-visit` | bool | true |

## Removed / non-existent old names

- `damage` is not a real PlotSquared id; use `damage.player.receive.deny`,
  `damage.player-vs-player.allow`, `damage.player-vs-mob.allow` or the
  `damage.entity.*` flags.
- `hostile` is not a flag; it was split into `damage.entity.hostile.allow`,
  `interact.entity.hostile.allow` and `entity.cap.hostile`.
- `tile-interact` is not a flag; block interaction is
  `interact.block.use.allowlist` / `interact.device.allow`, and
  `tile-drop` is `item.block.drop.allow`.
- `explosive` is accepted as an alias for `explosion`, but the real flag is
  `damage.explosion.block.allow`.
- `no-worldedit` and `disable-physics` are inverted on migration:
  `no-worldedit=false` becomes `world.worldedit.allow=true`.

## Runtime enforcement

The following flags are enforced by server hooks and mixins, not only stored:

| Flag | Hook |
| --- | --- |
| `world.physics.allow` | falling-block tick |
| `world.redstone.allow` | signal queries inside the plot return 0 |
| `world.liquid.flow.mode` | liquid spread (`false` freezes, `true` allows, `default` keeps the boundary rule) |
| `world.fire.burn.allow` | fire block tick (burning and spread) |
| `world.fire.ignite.allow` | new fire block placement |
| `world.growth.grass.allow` / `mycelium.allow` | spreading block ticks |
| `world.growth.vine.allow` | vine random tick |
| `world.growth.crop.allow` | crops, stems, nether wart, cocoa and saplings |
| `world.growth.kelp.allow` | kelp growth |
| `world.decay.leaf.allow` | leaf decay random tick |
| `world.snow.form.allow` / `melt.allow` | precipitation pass and snow-layer random tick |
| `world.ice.form.allow` / `melt.allow` | precipitation pass and ice random tick |
| `world.soil.dry.allow` | farmland random/scheduled tick |
| `world.coral.dry.allow` | coral block/plant/fan ticks |
| `world.copper.oxidize.allow` | weathering-copper random tick |
| `world.concrete.harden.allow` | concrete-powder shape update |
| `damage.explosion.block.allow` | explosion block list (same-plot only) |
| `entity.cap.*` | `ServerLevel#addFreshEntity` |
| `movement.plot.exit.deny` | per-tick movement correction for non-members |
| `movement.teleport.deny-group` | `ServerPlayer#teleportTo` |
| `plot.command.blocklist` | `Commands#performPrefixedCommand` |
| `notify.plot.enter` / `leave` / `greeting` / `farewell` | plot transition tick |
| `notify.plot.titles.mode` / `title.text` | client title packets on entry |
| `notify.plot.music.track` | jukebox-song sound packet on entry |
| `notify.plot.chat.allow` | `/plot chat` routing through `ServerMessageEvents` |
| `player.feed.interval` / `heal.interval` | per-tick intervals while inside the plot |
| `access.plot.untrusted-visit.allow` | entry correction for non-members |
| `damage.player-vs-player.allow` / `damage.player-vs-mob.allow` | entity attack callbacks |
| `damage.entity.animal/hostile/tamed.allow` | entity attack callbacks |
| `damage.player.receive.deny` | `ServerPlayer#hurtServer` |
| `player.death.keep-inventory` | death loot drop |
| `interact.entity.*` / `interact.misc.allow` | entity use callback |
| `interact.sign.edit.allow` | sign block use |
| `item.block.drop.allow` | `Block#popResource` |
| `world.beacon-effects.allow` | beacon effect pass |
| `movement.player.forcefield.allow` | outward push for non-members |
| `world.portal.create.deny` | nether portal block creation |
| `movement.portal.travel.deny` | nether portal destination lookup |
| `world.effect.weaving-cobweb.allow` | Weaving death cobwebs |
| `interact.sculk-sensor.allow` | sculk sensor activation/resonance |
| `interact.lectern.take-book.allow` | lectern take-book button |
| `interact.fishing.allow` | fishing rod use |
| `interact.projectile.shoot.allow` | bow/crossbow/trident/throwables |
| `interact.wind-charge.allow` | wind charge use |
| `build.entity.hanging/vehicle/misc.break.allow` | entity attack callbacks |
| `build.entity.hanging/vehicle/misc.place.allow` | entity placement items |
| `build.mob.break.allow` | mob block destruction |
| `build.projectile.change-block.allow` | projectile block destruction |
| `item.player.drop.allow` | `ServerPlayer#drop` |
| `item.pickup.members-only` | `ItemEntity#playerTouch` |
| `item.creative-copy.prevent` | creative inventory NBT packets |
| `notify.plot.info.hide` | `/plot info` redaction |
| `plot.meta.description` | `/plot info` description |

Plot-world spawn behaviour is configured in `config/crythst/creative.json`:

```json
"plotWorld": {
  "naturalMobSpawning": false,
  "mobSpawnerSpawning": true
}
```

`naturalMobSpawning = false` suppresses natural spawning and patrol/phantom/
trader custom spawners. `mobSpawnerSpawning` controls spawner blocks.

## Admin-only flags

Balance-sensitive flags require `crythst.creative.plot.flag.admin` (or OP /
`crythst.creative.plot.bypass`). Ordinary plot owners cannot change them:

- `player.death.keep-inventory`
- `player.feed.interval`, `player.heal.interval`
- `player.gamemode.owner`
- `movement.player.forcefield.allow`
- `movement.plot.exit.deny`, `movement.teleport.deny-group`,
  `movement.portal.travel.deny`
- `damage.player.receive.deny`
- `entity.cap.*`

`/plot flag clear` keeps admin-only overrides when run by an ordinary owner.
The permission is **not** in `defaultPermissions`; add it explicitly to a
trusted permission group if needed.

`movement.flight.mode` and `player.gamemode.guest` stay available to plot
owners, but players can opt out of the lock themselves:

```text
/fly [on|off|status]      toggle your own flight
/plot gamemode bypass     ignore plot gamemode flags until toggled off
```

`movement.flight.mode = false` is applied once when the player enters the
plot: flight is switched off at that moment. `/fly on` is still allowed
afterwards, so the command always controls the player's own flight.

`player.gamemode.guest` is also applied once on entry. Gamemode bypass is on
by default: later flag edits do not re-lock players already inside. Run
`/plot gamemode bypass` to turn the bypass off (strict re-application) or back
on. `/plot gamemode status` prints the current state.


## Plot-world portals

Nether portals and End portals can be built and lit inside plots in the plot
world, but entering them never teleports entities out of the plot world.
This is enforced independently of dimension allowlists and portal flags; the
`movement.portal.travel.deny` flag still controls claimed plots in other
dimensions.

# Plot flag names

Canonical names answer **area → action → subject**. Old PlotSquared names are
kept as aliases. `/plot flag info <name>` prints the description, type,
default, allowed values and aliases; `/plot flag list [category]` prints the
catalog.

## Interaction

| Canonical | Old names | Meaning |
| --- | --- | --- |
| `interaction.blocks.use` | `use` | Doors, buttons, levers, plates. |
| `interaction.containers.open` | `tile-interact`, `container-interact` | Chests, furnaces, hoppers. |
| `interaction.entities.animals` | `animal-interact` | Feed/leash/breed animals. |
| `interaction.entities.players` | `player-interact` | Interact with players. |
| `interaction.vehicles.use` | `vehicle-use` | Enter/control vehicles. |
| `interaction.vehicles.place` | `vehicle-place` | Place vehicles. |
| `interaction.vehicles.break` | `vehicle-break` | Break vehicles. |
| `interaction.misc` | `misc-interact` | Other interactable blocks. |
| `interaction.projectiles.change` | `projectile-change` | Change projectile state. |

## Damage

| Canonical | Old names | Meaning |
| --- | --- | --- |
| `damage.players.pvp` | `pvp` | Player-vs-player damage. |
| `damage.players.take` | `damage` | Players take damage at all. |
| `damage.fall` | `fall-damage` | Fall damage. |
| `damage.fire` | `fire-damage` | Fire/lava damage. |
| `damage.drowning` | `drowning` | Drowning damage. |
| `damage.invincible` | `invincible` | Overrides all damage flags. |

## World / blocks

| Canonical | Old names | Meaning |
| --- | --- | --- |
| `world.blocks.trusted_only` | `build`, `protection` | Only owner/trusted may build. |
| `world.blocks.place` | `place` | Placement allowed. |
| `world.blocks.break` | `break` | Breaking allowed. |
| `world.explosions` | `explosive`, `explosion` | Explosions destroy blocks. |
| `world.fire.ignite` | `block-ignition`, `ignite` | Fire/lava ignition. |
| `world.fire.spread` | `block-burn`, `fire-spread` | Fire spread. |
| `world.fluids.flow` | `liquid-flow`, `flow` | Liquid flow. |
| `world.redstone` | `redstone` | Redstone changes. |
| `world.pistons` | `pistons` | Pistons move blocks. |
| `world.growth.crops` | `crop-grow` | Crop growth. |
| `world.growth.grass` | `grass-grow` | Grass/flower spread. |
| `world.growth.vines` | `vine-grow` | Vine growth. |
| `world.decay.leaves` | `leaf-decay` | Leaf decay. |
| `world.decay.soil` | `soil-dry` | Farmland drying. |
| `world.decay.coral` | `coral-dry` | Coral drying. |
| `world.oxidize.copper` | `copper-oxidation` | Copper oxidation. |
| `world.weather.snow_form` | `snow-form` | Snow forms. |
| `world.weather.snow_melt` | `snow-melt` | Snow melts. |
| `world.weather.ice_form` | `ice-form` | Ice forms. |
| `world.weather.ice_melt` | `ice-melt` | Ice melts. |

## Entities

| Canonical | Old names | Meaning |
| --- | --- | --- |
| `entities.hostile.spawn` | `hostile`, `hostile-spawn` | Hostile mobs spawn. |
| `entities.passive.spawn` | `animal-spawn`, `passive-spawn` | Passive animals spawn. |
| `entities.mobs.place` | `mob-place` | Place mobs. |
| `entities.mobs.break` | `mob-break` | Remove mobs. |
| `entities.mobs.interact` | `mob-interact` | Interact with mobs. |

## Movement / environment / notifications / plot

| Canonical | Old names | Meaning |
| --- | --- | --- |
| `movement.flight` | `flight`, `fly` | Flight allowed. |
| `movement.gamemode` | `gamemode` | Forced gamemode (`none` = off). |
| `environment.time` | `time` | Forced time (`none` = off). |
| `environment.weather` | `weather` | Forced weather (`none` = off). |
| `notification.enter` | `notify-enter` | Notify owner on enter. |
| `notification.leave` | `notify-leave` | Notify owner on leave. |
| `visibility.info` | `hide-info` | Hide plot info. |
| `plot.keep_inventory` | `keep-inventory` | Keep inventory on death. |
| `plot.keep_interact` | `keep-interact` | Keep interaction state. |
| `plot.force_home` | `force-home` | Force home on enter. |
| `plot.chat` | `chat` | Chat allowed. |
| `plot.music` | `music` | Music track. |
| `plot.titles` | `titles` | Show titles. |
| `plot.spawn` | `spawn` | Natural mob spawning. |

## Why the renames

- `use` did not say **what** could be used; `interaction.blocks.use` does.
- `damage` and `pvp` were easy to confuse; canonical names separate
  player-vs-player from all damage.
- `tile-interact` exposed a Bukkit term; `interaction.containers.open` states
  the actual action.
- `explosive` read like an item; `world.explosions` states the event.
- `hostile` read like an entity type; `entities.hostile.spawn` states the
  action.
- `build`/`protection` were not flags at all; `world.blocks.trusted_only`
  states the policy.

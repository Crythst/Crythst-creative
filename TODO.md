# Crythst Creative TODO

Status: `0.1.0-dev.19` is usable for the core command surface, but the plugin
ports are not feature-complete. This file tracks the remaining gaps.

Legend: `[x]` implemented, `[ ]` not implemented, `[~]` partial/simplified.

## Per-plot region tick

- [x] mirror each claimed plot to a persistent Crythst `WorldRegion`
- [x] `/plot tick on|off|interval|rate|freeze|step|sprint|now`
- [x] sync regions on server start and remove them on plot deletion
- [ ] expose region tick settings in plot info/UI
- [ ] area-wide tick presets

## PlotSquared

- [x] `/plot merge` and `/plot unmerge`
- [x] claim sign support (`plotWorld.createSigns`, `plotWorld.signMaterial`,
      facing, text)
- [x] `/plot set` remaining components:
  - [x] `air`
  - [x] `main`
  - [x] `middle`
  - [x] `outline`
  - [x] `border`
  - [x] `biome` (chunk-section based)
- [x] `/plot schematic save|saveall|paste|list`
- [ ] `/plot createroadschematic`
- [ ] `/plot regenallroads`
- [ ] `/plot area create|info|list|tp|regen`
- [ ] `/plot condense`
- [ ] `/plot trim`
- [ ] `/plot purge`
- [~] claimed-wall/sign updates after merge/unlink (walls rebuilt, signs not moved)
- [ ] area/road flag inheritance in all runtime paths
- [x] event-driven flags:
  - [x] `world.physics.allow` / legacy `disable-physics`
  - [x] `world.redstone.allow`
  - [x] `world.liquid.flow.mode`
  - [x] fire burn/ignite
  - [x] grass/vine/mycelium/crop/kelp growth
  - [x] leaf decay
  - [x] snow/ice form/melt
  - [x] soil dry / coral dry / copper oxidation / concrete hardening
  - [x] explosion block damage beyond the basic filter
  - [x] entity caps (`entity.cap.*`)
  - [x] `movement.plot.exit.deny`
  - [x] `movement.teleport.deny-group`
  - [x] plot chat / titles / music / feed / heal
- [x] `naturalMobSpawning` / `mobSpawnerSpawning` config flags
- [x] damage/combat flags: PvP, PvE, animal/hostile/tamed attack, `invincible`
- [x] entity interaction flags and `interact.sign.edit.allow`
- [x] `item.block.drop.allow`, `player.death.keep-inventory`
- [x] `world.beacon-effects.allow`
- [x] `movement.player.forcefield.allow`
- [x] `world.portal.create.deny` / `movement.portal.travel.deny`
- [x] `world.effect.weaving-cobweb.allow`
- [x] `interact.sculk-sensor.allow` / `interact.lectern.take-book.allow`
- [x] `interact.fishing.allow` / `interact.projectile.shoot.allow` /
      `interact.wind-charge.allow`
- [x] `build.entity.hanging/vehicle/misc.break/place.allow`
- [x] `build.mob.break.allow` / `build.projectile.change-block.allow`
- [x] `item.player.drop.allow` / `item.pickup.members-only`
- [x] `item.creative-copy.prevent`
- [x] `notify.plot.info.hide` / `plot.meta.description` (shown by `/plot info`)
- [x] balance-sensitive flags are admin-only (`crythst.creative.plot.flag.admin`),
      never granted by `defaultPermissions`; economy is intentionally not implemented
- [x] `/fly [on|off|status]` always available; flight flag applies on entry only
- [x] `/plot gamemode bypass` defaults to on; gamemode flag applies once on entry
- [x] `movement.flight.mode` / `player.gamemode.guest` are owner-configurable
- [ ] world border flags
- [~] `build.block.instabreak.allow` — deliberately skipped (creative balance)
- [ ] `build.mob.place.allow` / `build.entity.change-block.place`
- [ ] full PlotSquared `/plot setup` flow (datapack world remains the default)

## Arceon

Implemented core:

- [x] `//colorreplace`
- [x] `//typereplace` (simplified)
- [x] `//wax`
- [x] `//fixconnect`
- [x] `//smear` (simplified directional copy)
- [x] `//roof` (simplified)
- [x] `//spike` (simplified)
- [x] `//dashes` (simplified)
- [x] `#cc` / `#color` / `#type`
- [x] `//arcbrush` / `//ab`
- [x] `spike`, `boulder`, `erodeblend` brush entries

Still missing:

- [ ] full `cube` brush parameters/flags
- [ ] full `erodeblend` algorithm and types
- [x] `vine` brush
- [x] `crop` brush
- [x] `revolve` brush/tool
- [~] full `spike` brush options and `-n` (multi-spike `size`)
- [x] `arch` tool
- [~] `resize` tool (uniform scale)
- [x] `rope` tool
- [x] `shadow` tool
- [x] smooth snow tool (`//smoothsnow`, `//ss`)
- [x] road tool
- [ ] loft tool
- [ ] terrain command / Terragen
- [~] river tool (simplified winding carve)
- [x] text tool / `//font` (built-in font)
- [ ] wave function collapse (`//wfc`)
- [ ] full wax/fixconnect behavior
- [ ] masks:
  - [x] `#arcangle`
  - [x] `#prox`
  - [x] `#prox3D`
  - [x] `#above`
  - [x] `#below`
  - [x] `#y`
  - [ ] noise masks (`#noise`, turbulence, electric, crack, cell, voronoi, fractal)
  - [ ] y-gradient mask
- [ ] patterns:
  - [x] `#blend` (including weighted)
  - [ ] `#invert`
  - [ ] `#dp` double plant
  - [ ] noise patterns (turbulence, electric, voronoi, fractal, cell)

## ezEdits

Implemented core:

- [x] `//ezsmooth` (simplified)
- [x] `//eznoise`
- [x] `//ezinflate`
- [x] `//ezdeflate`
- [x] `//eznoisegen heightmap` (simplified)
- [x] `//ezsurface rockify` (simplified)
- [x] `//eztexture axisgradient`
- [x] `//ezbrush` / `//ezbr`

Still missing:

- [ ] full `//ezsmooth` radii/iterations/bias profile
- [ ] `//ezsmoothblocks` / slab+stair smoothing
- [x] `//eznoisegen terrain` and advanced modes (simplified)
- [x] `//ezsurface`:
  - [x] `fuzzify`
  - [x] `voronoify`
  - [x] `noisify`
- [x] `//eztexture` remaining modes:
  - [x] ambient
  - [x] blend
  - [x] blocklight
  - [x] cells
  - [x] curvature
  - [x] noise (preset library still missing)
- [x] deformation commands:
  - [x] cylindrify
  - [x] spherify
- [~] spline command family:
  - [x] 2D splines (single two-point stroke)
  - [ ] 3D splines
  - [ ] braid/chainlink/fishnet/noodle variants
- [ ] structures / placement / array / scatter
- [ ] flowfields
- [ ] palettes and palette gradients
- [ ] noise preset library
- [ ] ezEdits masks and patterns

## goPaint

Implemented core:

- [x] `/gopaint` / `/gp` / `/paint`
- [x] `surface on|off`
- [x] `brush <name>`
- [x] `size <radius>`
- [x] `pattern <pattern>`
- [x] `mask <mask>`

Still missing:

- [ ] inventory/GUI editor
- [~] native goPaint brush list (presets/aliases, no full catalog)
- [x] surface-mode variants (`on|off|rock|smooth|melt`)
- [~] goPaint mask/pattern presets (brush presets only)
- [~] command parity with goPaint (undo/redo/reset/status added)

## Armor Stand Tools

Implemented core:

- [x] `/ast`, `/armorstand`, `/armorstandtools`
- [x] `spawn`, `remove`, `info`, `name`
- [x] `pose`, `reset`, `item`, `flag`
- [x] `copy`, `paste`, `move`, `tphere`, `rotate`

Still missing:

- [ ] GUI editor
- [ ] visual pose/equipment editor
- [~] saved armor-stand presets (in-memory per player)
- [~] ride/lock and remaining AST menu features (flag based)
- [ ] exact NBT/entity parity with AST

## FAWE / WorldEdit

- [x] `//smooth` (conservative, mask support)
- [~] `//fill` (pocket flood-fill)
- [x] `//fall`
- [x] `//transform` (rotate/flip/mask+pattern)
- [ ] full selector support
- [ ] remaining masks/patterns
- [ ] remaining brush types and flags

## FAVS

- [~] clone/stencil brushes (`/vs clone`, `/vs stencil`)
- [x] tree brushes (`/vs tree`, `tree` brush)
- [x] entity brushes (`/vs entity`)
- [ ] remaining VoxelSniper command families

## GoBrush

- [~] full heightmap preset catalog (procedural presets added)
- [x] `/gb preset|list|next|prev|reset|on|off`
- [ ] remaining configuration parity

## Axiom

- [ ] chunk response beyond loaded chunks
- [x] `axiom:tick_blocks`
- [~] `axiom:fix_area` (wire format unverified)
- [ ] real world-property registry
- [ ] persistent blueprint sharing
- [ ] persistent annotations/markers
- [ ] real Axiom client integration test
- [ ] full client permission/restriction edge cases

## Essential

Implemented:

- [x] `/spawn`, `/sethome`, `/home`, `/delhome`, `/homes`
- [x] `/warp`, `/warps`, `/setwarp`, `/delwarp`
- [x] `/tpa`, `/tpahere`, `/tpaccept`, `/tpdeny`
- [x] `/back`
- [x] `/heal`, `/feed`, `/speed`, `/repair`, `/hat`, `/afk`, `/near`
- [x] open `/weather` and `/time` for players with a 2-minute cooldown
- [x] persistent homes/warps in `config/crythst/essential.json`
- [x] direct `/msg`/`/tell`/`/w`/`/whisper` and `/r`/`/reply`
- [x] `/god`, `/keepinv`, `/tpo`, `/tphere`, `/tpall`, `/top`
- [x] `/resize` and `/resizeplayers` via vanilla scale attribute
- [x] AuthMe-aligned login (sessions, timeout, password policy, logout,
      unregister, `/authme` admin; no 2FA/TOTP)
- [x] compact server menu (`/menu`, `/cd`, `/playermenu`, Shift+F)
- [x] Servux Fabric permission bridge and optional Ledger edit logging

Still missing:

- [ ] kits, mail, nicknames, economy (economy intentionally skipped)
- [ ] teleport warmups/cooldowns beyond weather/time
- [ ] per-command cooldown configuration

## GSit

Implemented:

- [x] right-click stairs/slabs with an empty hand to sit
- [x] `/sit`, `/lay`, `/spin` (GSit spin-attack pose)
- [x] sneak to stand up; spin stops on sneak
- [x] re-apply sit/lay pose every tick like GSit
- [x] fake-player NPC skin/equipment render layer for lay/spin
- [x] fake client-side bed for lay
- [x] lay seat offset matches GSit

Still missing:

- [ ] crawl/bellyflop/ride players
- [ ] sitting on any block/edge detection
- [ ] NPC interaction/animation parity for every client version

## Physics / plot bounds

- [x] constrain dynamic Crythst bodies to their plot
- [x] config `plotPhysicsBounds`
- [x] native swept `RegionBoundaries` API (no tunneling, loose boxes + structures)

## Infrastructure / quality

- [ ] more integration tests against a real client
- [ ] full command-tree regression coverage for every module
- [ ] release automation (tag + jar + notes)
- [ ] document every command and flag in `docs/`

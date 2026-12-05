# Crythst Creative TODO

Status: `0.1.0-dev.13` is usable for the core command surface, but the plugin
ports are not feature-complete. This file tracks the remaining gaps.

Legend: `[x]` implemented, `[ ]` not implemented, `[~]` partial/simplified.

## Per-plot region tick

- [x] mirror each claimed plot to a persistent Crythst `WorldRegion`
- [x] `/plot tick on|off|interval|rate|freeze|step|sprint|now`
- [x] sync regions on server start and remove them on plot deletion
- [ ] expose region tick settings in plot info/UI
- [ ] area-wide tick presets

## PlotSquared

- [ ] `/plot merge` and `/plot unmerge`
- [ ] claim sign support (`plot.create_signs`, sign material, facing, text)
- [ ] `/plot set` remaining components:
  - [ ] `air`
  - [ ] `main`
  - [ ] `middle`
  - [ ] `outline`
  - [ ] `border`
  - [ ] `biome`
- [ ] `/plot schematic save|saveall|paste|list`
- [ ] `/plot createroadschematic`
- [ ] `/plot regenallroads`
- [ ] `/plot area create|info|list|tp|regen`
- [ ] `/plot condense`
- [ ] `/plot trim`
- [ ] `/plot purge`
- [ ] claimed-wall/sign updates after merge/unlink
- [ ] area/road flag inheritance in all runtime paths
- [ ] event-driven flags:
  - [ ] `world.physics.allow` / legacy `disable-physics`
  - [ ] `world.redstone.allow`
  - [ ] `world.liquid.flow.mode`
  - [ ] fire burn/ignite
  - [ ] grass/vine/mycelium/crop/kelp growth
  - [ ] leaf decay
  - [ ] snow/ice form/melt
  - [ ] soil dry / coral dry / copper oxidation / concrete hardening
  - [ ] explosion block damage beyond the basic filter
  - [ ] entity caps (`entity.cap.*`)
  - [ ] `movement.plot.exit.deny`
  - [ ] `movement.teleport.deny-group`
  - [ ] `plot.command.blocklist`
  - [ ] plot chat / titles / music / feed / heal
- [ ] `naturalMobSpawning` / `mobSpawnerSpawning` config flags
- [ ] world border flags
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
- [ ] `vine` brush
- [ ] `crop` brush
- [ ] `revolve` brush/tool
- [ ] full `spike` brush options and `-n`
- [ ] `arch` tool
- [ ] `resize` tool
- [ ] `rope` tool
- [ ] `shadow` tool
- [ ] smooth snow tool (`//smoothsnow`, `//ss`)
- [ ] road tool
- [ ] loft tool
- [ ] terrain command / Terragen
- [ ] river tool
- [ ] text tool / `//font`
- [ ] wave function collapse (`//wfc`)
- [ ] full wax/fixconnect behavior
- [ ] masks:
  - [ ] `#arcangle`
  - [ ] `#prox`
  - [ ] `#prox3D`
  - [ ] `#above`
  - [ ] `#below`
  - [ ] `#y`
  - [ ] noise masks (`#noise`, turbulence, electric, crack, cell, voronoi, fractal)
  - [ ] y-gradient mask
- [ ] patterns:
  - [ ] `#blend`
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
- [ ] `//eznoisegen terrain` and advanced modes
- [ ] full `//ezsurface`:
  - [ ] `fuzzify`
  - [ ] `voronoify`
  - [ ] `noisify`
- [ ] `//eztexture` remaining modes:
  - [ ] ambient
  - [ ] blend
  - [ ] blocklight
  - [ ] cells
  - [ ] curvature
  - [ ] noise and other presets
- [ ] deformation commands:
  - [ ] cylindrify
  - [ ] spherify
- [ ] spline command family:
  - [ ] 2D splines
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
- [ ] native goPaint brush list
- [ ] full surface-mode variants
- [ ] goPaint mask/pattern presets
- [ ] exact command and permission parity with goPaint

## Armor Stand Tools

Implemented core:

- [x] `/ast`, `/armorstand`, `/armorstandtools`
- [x] `spawn`, `remove`, `info`, `name`
- [x] `pose`, `reset`, `item`, `flag`
- [x] `copy`, `paste`, `move`, `tphere`, `rotate`

Still missing:

- [ ] GUI editor
- [ ] visual pose/equipment editor
- [ ] saved armor-stand presets
- [ ] ride/lock and remaining AST menu features
- [ ] exact NBT/entity parity with AST

## FAWE / WorldEdit

- [ ] `//smooth`
- [ ] `//fill`
- [ ] `//fall`
- [ ] `//transform`
- [ ] full selector support
- [ ] remaining masks/patterns
- [ ] remaining brush types and flags

## FAVS

- [ ] clone/stencil brushes
- [ ] tree brushes
- [ ] entity brushes
- [ ] remaining VoxelSniper command families

## GoBrush

- [ ] full heightmap preset catalog
- [ ] remaining configuration parity

## Axiom

- [ ] chunk response beyond loaded chunks
- [ ] `axiom:tick_blocks`
- [ ] `axiom:fix_area`
- [ ] real world-property registry
- [ ] persistent blueprint sharing
- [ ] persistent annotations/markers
- [ ] real Axiom client integration test
- [ ] full client permission/restriction edge cases

## Infrastructure / quality

- [ ] more integration tests against a real client
- [ ] full command-tree regression coverage for every module
- [ ] release automation (tag + jar + notes)
- [ ] document every command and flag in `docs/`

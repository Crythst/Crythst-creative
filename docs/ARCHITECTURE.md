# Architecture

## Goal

One Fabric 26.3 mod that reimplements the useful parts of WorldEdit/FAWE,
VoxelSniper/FAVS, GoBrush, Axiom's server component and PlotSquared, with no
duplicated block-writing, selection, clipboard or brush code.

## Layers

```text
feature modules        worldedit/  brush/  plot/  axiom/ (planned)
        |                  |         |       |
        v                  v         v       v
shared core            selection  pattern  mask  shape  history  session
        |
        v
Crythst integration    WorldEditor -> WorldEditBackend -> vanilla/native
```

### `core`

| Package | Responsibility |
| --- | --- |
| `core.selection` | One immutable cuboid selection type. |
| `core.pattern` | Weighted block pattern parser (`70%stone,30%dirt`). |
| `core.mask` | Mask grammar (`air`, `solid`, `#tag`, `!`, `&`, `|`, parentheses). |
| `core.shape` | Cuboid/sphere/cylinder/cone/line/walls/faces generators. |
| `core.edit` | The only bulk-write path. Captures before/after state and records undo. |
| `core.history` | Reversible `HistoryChange`/`HistoryEntry` entries. |
| `core.session` | Per-player selection, clipboard, undo/redo, brush settings. |
| `core.command` | Player/selection/pattern/mask/permission plumbing. |
| `core.permission` | `crythst.creative.*` nodes with vanilla op fallback. |

### Feature modules

- `worldedit`: command syntax and shape choice; delegates to `core`.
- `brush`: brush registry plus item-bound brush use; shape classes are shared
  by GoBrush and VoxelSniper aliases.
- `blueprint`: `//schematic` multi-format load (Sponge v1/v2/v3, MCEdit,
  Litematica, Axiom `.bp`, vanilla, Crythst volume) and write (Sponge v3,
  vanilla, Axiom `.bp`).
- `gobrush`: GoBrush-compatible heightmap brushes; built-ins are procedural,
  user PNG/JPG files live in `config/crythst/creative/gobrush`.
- `favs`: VoxelSniper-compatible `/v`, `/vr`, `/vh`, `/vc`, `/vl`, `/performer`,
  `/d`, `/u`; brushes are the shared brush registry plus aliases.
- `plot`: plot metadata, the PlotSquared 7.x flag catalog, protection, and a
  Crythst-backed plot-grid world (`PlotWorldGenerator`).
- `axiom`: 6.x handshake/enable/goodbye foundation; future block/tunnel/
  blueprint handlers must call `core.edit`, not `ServerLevel#setBlock`.

### Dimension policy

`core.config.CreativeDimensions` gates every creative command and brush. The
config is `config/crythst/creative.json`, loaded through Crythst's `ConfigFile`
API. Default `enabledDimensions` is `["minecraft:overworld",
"crythst_creative:plot"]`; the Nether and End are disabled until the server
owner runs `/creative dimensions add ...` or edits the file.

## Non-negotiable rules

1. No feature module calls `ServerLevel#setBlock` for bulk edits. Use
   `EditEngine` so undo, limits, block entities and the Crythst backend stay
   consistent.
2. No second pattern/mask parser. Add syntax to `core.pattern`/`core.mask`.
3. No second brush bookkeeping. Add a `Brush` implementation and register it.
4. Commands only parse arguments; business logic lives in services.
5. Dedicated-server overworld generation is replaced in `MinecraftServer`
   load time with the vanilla `minecraft:flat` generator (3 layers of white
   concrete, 1 layer of white stained glass, plains biome, no structures or
   lakes); this is guarded to run only on the dedicated server and uses no
   client-side worldgen changes.
6. Plot generation uses Crythst's worldgen API: register one
   `WorldGenFactory` (`crythst_creative:plots`) and use `crythst:simple` in the
   dimension datapack. Do not add a second chunk generator.
7. Plot `merge`/`unmerge` are still deliberately unimplemented (road removal
   and rebuild need their own design).

## Axiom plan

The MIT Axiom Paper Plugin is the behavioural reference. The Fabric port reuses
`core` for buffer application, blueprint paste and permission checks. The
Axiom client jar is All Rights Reserved and must not be a compile dependency or
a source of copied code. See `docs/AXIOM.md` for the implemented handshake and
the remaining phases.

## Additional plugin ports

- **Armor Stand Tools** (`ast`): `/ast` command tree for spawning, poses,
  equipment, flags, copy/paste and movement of nearby armor stands.
- **Arceon** (`arceon`): `/arceon`, `//wiki`, `//suggest`, `//colorreplace`,
  `//typereplace`, `//wax`, `//fixconnect`, `//smear`, `//roof`, `//spike`,
  `//dashes`, `//arcbrush`/`//ab`, plus `#cc`/`#color`/`#type` masks and
  patterns. The full Arceon brush/tool catalog is still being ported.
- **ezEdits** (`ezedits`): `//ezsmooth`, `//eznoise`, `//ezinflate`,
  `//ezdeflate`, `//eznoisegen heightmap`, `//ezsurface rockify` and
  `//eztexture axisgradient` over the shared selection/edit engine, with
  `//ezbrush`/`//ezbr` as the ezEdits brush entry point;
  additional ezEdits commands can use the same core. The shared brush
  registry also exposes `spike`, `boulder` and `erodeblend`.
- **goPaint** (`gopaint`): `/gopaint`/`/gp` controls over the shared brush
  settings, including surface mode (`#surface` mask), brush selection, radius
  and pattern, plus `/gopaint mask` and `//gp` aliases; the shared brush
  registry also exposes `spike`, `boulder` and `erodeblend`.

All new permission roots are under `crythst.creative.<module>` and fall back to
gamemaster/OP.

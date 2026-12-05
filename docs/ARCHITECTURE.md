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
- `plot`: plot metadata, flag registry, protection; **no world generation**.
- `axiom` (planned): server protocol bridge; must call `core.edit`, not
  `ServerLevel#setBlock`.

## Non-negotiable rules

1. No feature module calls `ServerLevel#setBlock` for bulk edits. Use
   `EditEngine` so undo, limits, block entities and the Crythst backend stay
   consistent.
2. No second pattern/mask parser. Add syntax to `core.pattern`/`core.mask`.
3. No second brush bookkeeping. Add a `Brush` implementation and register it.
4. Commands only parse arguments; business logic lives in services.
5. Plot generation is explicitly deferred until Crythst exposes its worldgen
   API. `/plot auto`, `setup`, `merge`, `unmerge` return that message.

## Axiom plan

The MIT Axiom Paper Plugin is the behavioural reference. The Fabric port will
reuse `core` for buffer application, blueprint paste and permission checks.
The Axiom client jar is All Rights Reserved and must not be a compile
dependency or a source of copied code.

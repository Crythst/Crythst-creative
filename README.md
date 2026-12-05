# Crythst Creative

Creative building suite for **Minecraft Fabric 26.3**, built on
[Crythst](../Crythst) (`crythst-lib`). It ports the useful parts of
WorldEdit/FAWE, VoxelSniper/FAVS, GoBrush, Axiom's server component and
PlotSquared into one mod with a shared core.

## Status

Early foundation. Implemented now:

- shared selection, weighted block patterns, masks, shapes, history, brush and
  edit pipeline (`core/*`);
- WorldEdit-style commands (`//set`, `//replace`, `//walls`, `//faces`,
  `//sphere`, `//cyl`, `//copy`, `//paste`, `//undo`, `//redo`, `//pos1/2`, ...);
- GoBrush/FAVS-style brushes (`/brush sphere stone 4`, `/brush mask ...`);
- plot claims, members, flags and protection on existing terrain
  (`/plot claim`, `/plot flag ...`).

Explicitly not implemented yet:

- plot world generation, plot grids, roads, walls, `/plot auto` and
  `/plot setup` — Crythst's world-generation API is still in progress;
- the Axiom server protocol (handshake, block buffers, blueprints);
- schematic file save/load beyond the in-memory clipboard.

## Build

The project depends on the sibling Crythst checkout's built development jar:

```sh
(cd ../Crythst && ./gradlew build -x test)
./gradlew build
```

Override the jar with `-Pcrythst_jar=/absolute/path/crythst-26.3-0.1.0.jar`.
Gradle itself must run on JDK 25 (see `gradle/gradle-daemon-jvm.properties`).

## Design rule

Every port shares `core/`: one selection type, one pattern parser, one mask
parser, one shape generator, one edit/history path, one command/permission
layer. A feature module only adds syntax and semantics; it must not add a
second block writer or duplicate brush bookkeeping. See `docs/ARCHITECTURE.md`.

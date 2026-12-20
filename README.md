# Crythst Creative

Creative building suite for **Minecraft Fabric 26.4.1**, built on
[Crythst](../Crythst) (`crythst-lib`). It ports the useful parts of
WorldEdit/FAWE, VoxelSniper/FAVS, GoBrush, Axiom's server component and
PlotSquared into one mod with a shared core.

## Status

Implemented:

- shared selection, weighted block patterns, masks, shapes, history, brush and
  edit pipeline (`core/*`);
- WorldEdit-style commands (`//set`, `//replace`, `//walls`, `//faces`,
  `//sphere`, `//cyl`, `//copy`, `//paste`, `//undo`, `//redo`, `//pos1/2`,
  `//smooth`, `//fill`, `//fall`, `//transform`, ...);
- WorldEdit/FAVS-style brushes (`/brush`, `/b`, `/v`, `/vr`, `/vh`, `/vc`,
  `/vl`, `/performer`, `/d`, `/u`);
- GoBrush-style heightmap brushes with procedural presets
  (`/gb size|intensity|brush|preset|list|next|prev|reset|on|off`);
- default player-facing permissions for WorldEdit/FAWE, brushes, plot claim,
  AST, Arceon, ezEdits and goPaint while admin/bypass nodes stay restricted;
- default vanilla client permissions for F3+F4 gamemode switching and the
  debug stick, while server-side plot protection still applies; new players
  keep all default permissions immediately, but overworld building and
  interaction (client actions and creative edit commands) are locked during a
  50-hour `PLAY_TIME` cooling-off period and unlock automatically afterwards;
- dedicated-server overworld generation uses a server-side superflat preset:
  3 layers of white concrete and 1 top layer of white stained glass, with
  vanilla structures disabled (client world generation and integrated
  singleplayer are unchanged);
- Armor Stand Tools (`/ast`, presets/equip/ride/lock/mirror), Arceon tools
  (arch/resize/rope/shadow/river/revolve/text/road/smoothsnow), ezEdits
  texture/surface/noisegen/deformation/spline and goPaint
  surface-painting commands on top of the shared edit engine;
- FAVS extras: `/vs clone`, `/vs stencil`, `/vs tree`, `/vs entity`;
- Essentials-style utilities: `/spawn`, `/setspawn` (or `/spawn set`), `/suicide`, homes, warps, `/tp <player>` and
  `/tp <x> <y> <z> [world]` + `/tptoggle`, `/tpa`, `/back`,
  `/heal`, `/feed`, `/speed`, `/repair`, `/hat`, `/afk`, `/near`, direct
  `/msg`/`/tell`/`/w`/`/whisper` + `/r`/`/reply`, `/god`, `/keepinv`, `/tpo`,
  `/tphere`, `/tpall` and `/top`; `/gamemode <mode> [player]` and shortcuts
  `/gmc` (creative), `/gms` (survival), `/gma` (adventure), `/gmsp`/`/gmspec`
  (spectator), with `crythst.creative.gamemode` granted by default (no economy
  or kits);
- ResizePlayers-style `/resize <scale> [player|all]` and
  `/resizeplayers info [player]` using the vanilla player scale attribute
  (no Pehkui dependency), persisted per player;
- chat renders as `name > message`: the name is light blue-gray and clicking it
  suggests `/tp <name>`; the message body is white; clicking the gray `>`
  copies the message; hovering the name shows world, version and premium login
  status;
- vanilla command-rate spam kicks only apply to chat-like commands (`/me`,
  `/say`, `/msg`, `/tell`, `/w`, `/whisper`, `/r`, `/teammsg`, `/tellraw`,
  etc.), so creative building commands no longer trigger `disconnect.spam`;
- replaced vanilla commands (`/gamemode`, `/weather`, `/time`, `/tp`, `/msg`,
  `/tell`, `/w`) are sent in the per-player command tree for eligible players;
  `/tp` uses its own custom tree, while the original commands remain available
  via `/minecraft:<command>` with vanilla OP permissions;
- keep-inventory is enabled by default when the server starts
  (`defaultKeepInventory` in `creative.json`), on top of the per-player
  `/keepinv` toggle;
- AuthMe-aligned offline login without 2FA/TOTP: `/register`/`/reg`,
  `/login`/`/l`/`/log`, `/changepassword`/`/cpd`, `/logout`, `/unregister`
  and admin `/authme reload|version|accounts|unregister|changepassword`;
  login timeout/reminders, IP-bound sessions, password length/unsafe-password
  policy, registration-per-IP limit, wrong-password handling (error and retry
  by default, optional immediate kick), login command injection blocking and
  all core unauthenticated packet restrictions are configurable in
  `config/crythst/auth-settings.json`; `/premium` enables
  per-account Mojang login with a one-attempt offline fallback after a failed
  premium join, and loads Mojang skin/cape textures for premium-enabled accounts;
- compact server-side menu (`/menu`, `/cd`, `/playermenu`, or Shift+F) with a
  read-only 5-row chest layout and direct actions for gamemode, flight,
  collision, teleport toggle, god mode, back/spawn/time/weather, homes, plots
  and nearby players;
- optional Servux permission bridge: `servux:<path>` checks map to
  `crythst.creative.servux.<path>` Crythst permission nodes (basic data
  providers are default-granted; admin, command and sensitive NBT nodes are
  restricted), with Servux Litematica paste/fill/delete tasks checked against
  plot build permissions/regions before they can write;
- optional Ledger integration: when Ledger is installed, bulk edits made by the
  shared edit engine and permitted Servux Litematica paste/fill/delete tasks
  are submitted through `LedgerApi#logAction` (Servux actions are attributed to
  the requesting player as `Servux <operation>`) so they can be searched and
  rolled back with normal Ledger commands (`ledgerLogging` in `creative.json`,
  enabled by default);
- `/collision [on|off|status]` toggles player/entity collision per player
  (disabled by default); Axiom no-clip is enforced server-side while flying;
- TAB list header/footer with live online count, ping, TPS/MSPT and world, plus
  a styled server-list MOTD (both configurable in `creative.json`);
  per-player cooldown (`openWeatherTimeCommands`, `weatherTimeCooldownSeconds`);
- GSit-style seating: right-click stairs/slabs to sit, plus `/sit`, `/lay`
  and `/spin` with a fake-player NPC render layer for lay/spin;
- `/fly [on|off|status]` always controls personal flight; plot flight and
  gamemode flags switch once on entry, with gamemode bypass enabled by default
  and `/plot gamemode bypass` to opt out or enforce strict re-application;
- plot claims, members and the full PlotSquared 7.x flag catalog with clearer
  canonical names, `en_us`/`zh_cn` translation keys and paginated
  `/plot flag list [category] [page]`;
- a PlotSquared Classic-layout plot world (`crythst_creative:plot`) using
  Crythst's worldgen abstraction (`crythst:simple` + `crythst_creative:plots`),
  with 256×256 plots, 5-wide pale-oak/gray-concrete roads, Y=90, forest biome,
  quartz claimed walls, plus `/plot world`, `/plot auto` and `/plot claim`;
  players default to 5 plots, with a 1-plot limit until 20h total playtime;
- plot world-property flags: forced time, weather, game mode and flight, with
  restoration on leave;
- plot worlds suppress vanilla biome decoration/structures (trees, grass, ores,
  villages) and natural/custom mob spawning, so only the configured plot
  terrain and optional generation schematics appear;
- `/plot merge`/`/plot unmerge`, optional claim signs, `/plot set` components
  (floor/wall/road/all/air/main/middle/outline/border/biome) and
  `/plot schematic list|save|saveall|paste`;
- Crythst physics bodies are constrained to their plot through Crythst's
  native swept region-boundary API (loose boxes and structures);
- claimed plot boundaries switch to the configured claimed-wall block; roads
  and boundary walls are protected from unauthorised players, mobs and
  explosions, and pistons, TNT, trees, liquids and other cross-boundary effects
  are confined to their plot;
- dimension allowlist: overworld and the plot world are enabled by default; the
  Nether and End are opt-in and are **not generated** by default
  (`/creative dimensions add minecraft:the_nether`);
- config through Crythst's `ConfigFile` API
  (`config/crythst/creative.json`).

Not implemented yet:

- Axiom server protocol with optional ViaVersion client-version translation
  (block state registries, paletted containers and NBT): handshake, tunnel,
  `set_buffer`/`set_block`, player
  actions, chunk/entity data, entity spawn/manipulate/delete, restrictions,
  in-memory blueprint sharing, marker NBT, annotation relay and
  `tick_blocks` are implemented; `fix_area` exists but its exact wire format
  is unverified, and the world-property registry is still missing;
- Axiom blueprint upload/request; file-based `//schematic` read/write is available.

## Build

The project requires the sibling Crythst built jar, which now contains the
blueprint/schematic core. Crythst-quasar supplies the optional physics API: its
development jar is needed to compile plot physics bounds, while the published
mod declares it as a soft dependency and degrades gracefully when it is not
installed at runtime.

```sh
(cd ../Crythst && ./glasew jar)
(cd ../Crythst-quasar && ./glasew jar)
./glasew build
```

Override the jars with `-Pcrythst_jar=/absolute/path/crythst-26.4.1-0.1.0.jar` and
`-Pquasar_jar=/absolute/path/crythst-quasar-26.4.1-0.1.0-dev.1.jar`. Pass
`-Pquasar_runtime=false` to run the dev server/client without Quasar.
ViaVersion is an optional runtime integration for Axiom (compiled with the
ViaVersion API as `compileOnly`).
The bundled `gradle/glasew/glasew` binary is used by `./glasew` and `./gradlew`; JDK 25 is required.

## First commands

```text
/creative wand
/creative pos1 | pos2 | hpos1 | hpos2 | sel
/creative set stone          (also //set)
/creative replace dirt stone  (also //replace)
/creative sphere stone 4
/creative copy | paste | undo | redo
/brush sphere stone 3        (also /b sphere)
/gb size 15 | /gb brush mountain | /gb toggle
/plot world | /plot auto | /plot claim
/plot tick [query] | rate <rps> | freeze | unfreeze | step <time> | sprint <time>
/subtick [query] | step [count] | autostep | autostop | autodelay [seconds] | breakpoint [on|off|clear|status]
/plot flag list | /plot flag info pvp
//schematic list | info <file> | load <file> | paste [pos] | save <name> [sponge|vanilla|axiom]
/creative dimensions
```

Plugin command surfaces:

```text
/ast | /armorstand | /armorstandtools
/arceon | /arc
//brush spike|boulder|erodeblend ...
//colorreplace <from> <to> | //typereplace <from> <to>
//wax | //fixconnect | //smear <amount> [direction]
//roof <pattern> <width> [height] | //spike <pattern> <s1> <s2>
//dashes <pattern> <dash> <gap>
#cc[lime] / #color[lime] / #type[stone] masks and patterns
//ezsmooth [radius] | //eznoise <pattern>
//ezinflate <radius> | //ezdeflate <radius>
//eznoisegen heightmap <pattern> [height]
//ezsurface rockify <pattern>
//eztexture axisgradient <mask> <palette> [x|y|z]
//ezbrush ... | //ezbr ...   (ezEdits brush entry)
/gopaint | /gp surface <true|false> | /gp brush <name> | /gp size <radius>
/gopaint mask <mask>
```

Plugin-style aliases are registered as well: `/worldedit`, `/fawe`,
`/fastasyncworldedit`, `/plotme`, `/plotsquared`, `/voxelsniper`, `/voxel`,
`//brush`, `//mask`, `//gmask` and `//pattern`.

`/p` is the short form of `/plot` (bare `/p` shows info), so `/p h`,
`/p v <player>`, `/p f list`, `/p s floor stone`, `/p t <player>` etc. work.
`/p home` (and `/plot home`) finds your plot across loaded worlds and works
from any dimension, including dimensions outside the creative allowlist;
`/p home <number>` / `/plot home <number>` selects your Nth owned plot
(1-based).
Other PlotSquared aliases such as `/p l`, `/p d`, `/p owner`, `/p del` are
also available.

## Design rule

Every port shares `core/`: one selection type, one pattern parser, one mask
parser, one shape generator, one edit/history path, one command/permission
layer. A feature module only adds syntax and semantics; it must not add a
second block writer or duplicate brush bookkeeping. See
`docs/ARCHITECTURE.md` and `docs/PLOT-FLAGS.md`. Remaining plugin gaps are
tracked in [TODO.md](TODO.md).

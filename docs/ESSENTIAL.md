# Essential utilities

Implemented without an economy system.

## Commands

| Command | Notes |
| --- | --- |
| `/register <password> <confirm>` / `/reg` | create an offline password account |
| `/login <password>` / `/l` / `/log` | log in with the password |
| `/logout` | end the current session |
| `/unregister <password>` | confirm the password and remove your account |
| `/changepassword <old> <new>` / `/cpd` | change the password |
| `/premium [on|off]` | enable/disable per-account premium login |
| `/authme reload|version|accounts [player]|unregister <player>|changepassword <player> <password>` | admin (`crythst.creative.auth.admin`) |
| `/spawn` | teleport to the world respawn point |
| `/setspawn` / `/spawn set` | set the world respawn point to your current position and rotation (requires `crythst.creative.essential.admin`) |
| `/suicide` | kill yourself through the normal death path (also works with god mode or plot damage-deny flags enabled) |
| `/cooldown` | show your own overworld cooldown status, playtime and operator bypass state |
| `/sethome [name]` / `/home [name]` / `/delhome <name>` / `/homes` | up to 10 homes, persisted |
| `/warp <name>` / `/warps` | public warps |
| `/setwarp <name>` / `/delwarp <name>` | require `crythst.creative.essential.admin` |
| `/tp <player>` | teleport to another player if they allow it |
| `/tp <x> <y> <z> [world]` | teleport to coordinates; world is optional and accepts dimension ids or aliases such as `overworld`, `nether`, `end` and `plot` |
| `/tptoggle` | allow or deny other players using `/tp` to reach you |
| `/tpa <player>` / `/tpahere <player>` | 60-second requests |
| `/tpaccept [player]` / `/tpdeny` | accept or reject |
| `/back` | previous location or death location |
| `/heal [player]` / `/feed [player]` | admin |
| `/speed walk|fly <0-10>` | admin |
| `/repair` | admin; repairs the held item |
| `/hat` | wear the held item |
| `/afk [reason]` | clears automatically on chat |
| `/collision [on|off|status]` | toggle player/entity collision; disabled by default |
| `/near [radius]` | nearby players |
| `/msg <player> <message>` / `/tell` / `/w` / `/whisper` | private message (intercepted before vanilla) |
| `/r <message>` / `/reply <message>` | reply to the last private conversation (180 s) |
| `/god [on|off]` / `/god <player>` | damage immunity, persisted; other-player form needs admin |
| `/keepinv [on|off]` | keep inventory on death, persisted; vanilla keep-inventory is also enabled by default via `defaultKeepInventory` |
| `/tpo <player>` / `/tphere <player>` / `/tpall` | admin teleport to/target/all players |
| `/top` | teleport to the surface at your current X/Z |
| `/resize <scale>` / `/resize <scale> <player>` / `/resize <scale> all` | scale 0.5–5.0 via vanilla `Attributes.SCALE`, persisted |
| `/resizeplayers info [player]` | show scale, height and interaction ranges |
| `/gamemode <mode> [player]` | change own game mode; targeting others requires admin |
| `/gmc` / `/gms` / `/gma` / `/gmsp` / `/gmspec` | shortcuts for creative / survival / adventure / spectator |
| `/menu` / `/cd` / `/playermenu` (or Shift+F) | compact read-only server menu |

## Login and premium login

Unauthenticated players cannot move, interact, click containers, edit
books/signs, use items, change hotbar slots, swap hands or run other commands.
Only the configured login/registration commands are available, mirroring
AuthMe's `allowChat`, `allowMovement` and `allowedCommands` behavior.

`/register` creates a salted PBKDF2 password account and logs the player in;
`/login` authenticates an existing account. Accounts are stored in
`config/crythst/auth.json` (including registered name case, registration IP,
last login IP/time, and session state). The AuthMe-aligned settings live in
`config/crythst/auth-settings.json`:

```json
{
  "registrationEnabled": true,
  "allowChat": false,
  "allowMovement": false,
  "allowedCommands": ["login", "log", "l", "register", "reg", "changepassword", "cpd"],
  "loginTimeoutSeconds": 30,
  "reminderIntervalSeconds": 5,
  "kickOnWrongPassword": false,
  "maxRegPerIp": 10,
  "minPasswordLength": 5,
  "maxPasswordLength": 30,
  "unsafePasswords": ["123456", "password", "qwerty", "12345", "54321", "123456789", "help"],
  "sessionEnabled": true,
  "sessionTimeoutMinutes": 10,
  "preventOtherCase": true,
  "protectInventoryBeforeLogin": true,
  "applyBlindEffect": false,
  "useWelcomeMessage": true,
  "welcomeMessage": "Welcome, {player}!"
}
```

Sessions automatically restore a login only from the same IP within the
configured timeout. Wrong passwords report an error and allow retrying; set
`"kickOnWrongPassword": true` only if an immediate disconnect is wanted.
Login reminders repeat until timeout; if the timeout expires the connection is
disconnected. Telegram/2FA, TOTP, captcha and email recovery are intentionally
not implemented.

After logging in, `/premium` enables per-account premium login. On the next
connection the server uses the vanilla Mojang authentication handshake for that
player only, so a successful premium login needs no `/login` command. If
premium authentication fails once, the next connection automatically falls back
to offline login for one attempt (where `/login` or `/register` is accepted),
then premium authentication is tried again.

Accounts with premium login enabled also load their Mojang skin and cape
textures on join (including the one-attempt offline fallback session); the
connection's UUID is kept unchanged when an offline UUID is in use.

Chat name hover shows the current dimension/world, server version and premium
login status. The message text is white; the `>` separator is gray; clicking
the name suggests `/tp <name>`, and clicking the `>` copies the message.

Vanilla's `disconnect.spam` command-rate kick is only applied to chat-like
commands (`/me`, `/say`, `/msg`, `/tell`, `/w`, `/whisper`, `/r`/`/reply`,
`/teammsg`/`/tm`, `/tellraw`, `/broadcast`). Creative commands such as
`//set`, `/plot`, `/gamemode`, `/weather`, `/time`, `/tp`, `/gmc` and `/menu`
do not increment the command spam counter and will not kick players for rapid
use. Normal chat-spam protection is unchanged.

## New-player cooling-off period

Default creative permissions and fake vanilla client permissions are always
active; the cooling-off period only restricts the overworld. For the first 50
hours of cumulative `PLAY_TIME`, new players cannot break blocks, use items,
place blocks, attack or interact with blocks/entities in the overworld, and
creative edit commands such as WorldEdit/brushes/Axiom do not modify overworld
blocks. Everything unrelated to overworld building/interaction, including
commands, chat, movement, inventories and building in the plot world, keeps
working normally. After the playtime threshold is reached, overworld building
and interaction unlock automatically. Only server operators bypass the
restriction; ordinary Crythst permission nodes (including
`crythst.creative.plot.bypass` or wildcard grants) do not bypass the
overworld cooling-off period. Configure the duration with
`"newPlayerCooldownHours": 50` in `creative.json` (`0` disables it).

## Command tree

The replaced vanilla commands (`/gamemode`, `/weather`, `/time`, `/tp`,
`/msg`, `/tell`, `/w`, plus the `/whisper` alias) are included in the
per-player command tree sent to clients where the player is allowed to use
the player-facing replacement. `/tp` sends its own tree for
`/tp <player>` and `/tp <x> <y> <z> [world]`; the vanilla `/teleport` redirect
subtree is not sent to clients. The vanilla parse tree keeps its original OP
requirements, so the untouched commands remain available through
`/minecraft:gamemode`, `/minecraft:weather`, `/minecraft:time`,
`/minecraft:tp`, `/minecraft:teleport` and `/minecraft:msg`.

Homes, warps and `/tptoggle` preferences are stored in
`config/crythst/essential.json` and keep their dimension, position and
rotation. `/tp <player>` works for normal players and respects the target's
`/tptoggle` (default allowed).

## Weather and time

`/weather` and `/time` are opened to normal players by intercepting
`Commands#performPrefixedCommand`, elevating only that command's source and
applying a per-player cooldown. The original vanilla commands remain available
through the explicit namespace:

```text
/minecraft:weather ...
/minecraft:time ...
/minecraft:tp ...
/minecraft:teleport ...
```

The bare `/tp <player>` form is the player-friendly toggle-aware command;
`/tp <x> <y> <z> [world]` teleports to coordinates in the current world or an
optional target world (`overworld`/`world`, `nether`, `end`, `plot`, or any
loaded dimension id such as `crythst_creative:plot`). Relative `~` and
`~offset` coordinates are also accepted. Use `/minecraft:tp` or `/teleport` for
the untouched vanilla command. Vanilla keep-inventory (`/gamerule keepInventory`)
is enabled when the server starts by default; disable it with
`"defaultKeepInventory": false` if desired.

```json
"openWeatherTimeCommands": true,
"weatherTimeCooldownSeconds": 120,
"defaultKeepInventory": true
```

`/time query` has no cooldown. Staff with
`crythst.creative.essential.admin` bypass the cooldown.

## GSit

- Right-click the top of stairs or slabs with an empty hand to sit.
- `/sit` and `/lay` toggle a marker-armour-stand seat; the sit/lay pose is re-applied every tick so `Player#updatePlayerPose` cannot reset it.
- Lay and spin use a GSit-style fake-player render layer: the real player is hidden, a packet-only NPC shows the sleeping/spin-attack pose, equipment and skin are copied, and a temporary client-side bed is used for lay.
- `/spin` toggles the GSit spin-attack pose (`Pose.SPIN_ATTACK`); `/spin stop` stops.
- Sneak stands up and stops spinning.

Seats are in-memory and are removed on disconnect, death or server stop.

## Game mode

`/gamemode survival|creative|adventure|spectator` is open to normal players
for their own mode; the mode shorthands `s|c|a|sp|spec` are also accepted.
Changing another player's mode requires `crythst.creative.essential.admin`.
The shortcuts `/gmc`, `/gms`, `/gma`, `/gmsp` and `/gmspec` work for the
executing player and also accept an admin-only optional player argument.
Self game mode changes require `crythst.creative.gamemode`, which is in
`defaultPermissions` by default; F3+F4 and the menu buttons use the same
permission. Explicit `/minecraft:gamemode` remains the untouched vanilla
OP-only command.

## Resize

`/resize <scale>` applies the vanilla `minecraft:scale` player attribute and
refreshes hitboxes; no Pehkui installation is required. Values are clamped to
0.5–5.0, persisted per UUID in `config/crythst/essential.json`, and reapplied
on join and respawn. `/resizeplayers info [player]` reports scale, current
height and block/entity interaction ranges.

## Menu

The menu is opened with `/menu`, `/cd`, `/playermenu` or Shift+F (offhand key
while sneaking). It uses its own 5-row layout (not the zakocraft PlayerMenu
arrangement): gamemodes, flight, player/entity collision, `/tp` toggle, god
mode, back/spawn, day/night, clear/rain, homes, plot list, nearby players and
close. The container is virtual and read-only, so items cannot be taken,
duplicated or moved; every action runs through normal server command or state
helpers.

## Optional Servux and Ledger integration

Servux permission requests are bridged through Fabric Permission API:
`servux:<path>` identifiers map to `crythst.creative.servux.<path>`. Default
config grants basic data providers (`structure_bounding_boxes`, `litematic_data`,
`hud_data`, `entity_data`, `tweaks_data` and HUD sub-nodes), while
`servux:main.admin`, `servux:command.*`, NBT override/inventory and ender-item
permissions remain restricted. Servux permission checks also require the player
to be logged in.

Servux Litematica paste/fill/delete tasks write blocks directly, so they are
guarded against plot escalation: before Servux's task scheduler runs, every
task target box (including delayed paste tasks) is checked with
`PlotProtection.canModifyRegion`. A task is cancelled with a plot-protection
message if any part touches unclaimed plot-world area/roads, another player's
plot, a plot with `world.worldedit.allow=false`, or a plot the player cannot
build on; operators and `crythst.creative.plot.bypass` holders retain bypass.
Servux `easy_place` still goes through normal block-placement plot events.
Servux is not bundled; install its Fabric mod separately.

When Ledger 1.3.26+ is installed, changes produced by `EditEngine` are logged
via Ledger's `ActionFactory`/`LedgerApi#logAction` (reflectively, so Ledger
stays optional). Servux task writes (Litematica paste/fill/delete block
changes) are logged too, attributed to the requesting player with a
`Servux <operation>` source label. Set `"ledgerLogging": false` in
`config/crythst/creative.json` to disable creative/Servux edit logging.
Undo/redo also log their changes.

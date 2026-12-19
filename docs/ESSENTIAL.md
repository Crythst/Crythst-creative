# Essential utilities

Implemented without an economy system.

## Commands

| Command | Notes |
| --- | --- |
| `/register <password> <confirm>` / `/reg` | create an offline password account |
| `/login <password>` / `/l` | log in with the password |
| `/changepassword <old> <new>` / `/cpd` | change the password |
| `/premium [on|off]` | enable/disable per-account premium login |
| `/spawn` | world respawn point |
| `/sethome [name]` / `/home [name]` / `/delhome <name>` / `/homes` | up to 10 homes, persisted |
| `/warp <name>` / `/warps` | public warps |
| `/setwarp <name>` / `/delwarp <name>` | require `crythst.creative.essential.admin` |
| `/tp <player>` | teleport to another player if they allow it |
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

## Login and premium login

Unauthenticated players cannot move, interact, chat or run other commands.
`/register` creates a salted PBKDF2 password account and logs the player in;
`/login` authenticates an existing account. Accounts are stored in
`config/crythst/auth.json`.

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
login status. The `>` separator is gray; clicking the name suggests
`/tp <name>`, and clicking the message copies it.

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

The bare `/tp <player>` form is the player-friendly toggle-aware command; use
`/minecraft:tp` or `/teleport` for the untouched vanilla command.

```json
"openWeatherTimeCommands": true,
"weatherTimeCooldownSeconds": 120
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

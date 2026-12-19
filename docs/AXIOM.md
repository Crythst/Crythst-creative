# Axiom server bridge

Status: **handshake, tunnel, set_buffer/set_block, player actions, chunk/entity data, entity spawn/manipulate/delete, restrictions, blueprint upload/request, marker NBT and annotation relay**.

The mod registers these `axiom:*` payloads:

| Channel | Direction | Implemented |
| --- | --- | --- |
| `axiom:hello` | S→C `long handshakeId` | yes |
| `axiom:hello` | C→S API/data/protocol + handshakeId | yes |
| `axiom:enable` | S→C new 6.x ServerConfig | yes |
| `axiom:goodbye` | S→C reason | yes |
| `axiom:tunnel` | C→S | yes |
| `axiom:set_buffer` | C→S | yes |
| `axiom:set_block` | C→S | yes |
| `axiom:request_chunk_data` | C→S | no |
| `axiom:upload_blueprint` / `axiom:request_blueprint` | C→S | yes (in-memory sharing) |
| `axiom:response_blueprint` / `axiom:blueprint_manifest` | S→C | yes |
| entities (`spawn`/`manipulate`/`delete`/`request_entity_data`) | C→S | yes |
| `axiom:request_chunk_data` | C→S | yes (loaded chunks) |
| player actions (`set_gamemode`/`set_fly_speed`/`teleport`/`set_world_time`/`set_no_physical_trigger`) | C→S | yes |
| `axiom:set_world_property` | C→S/S→C | ack only, no property registry |
| `axiom:marker_nbt_request` | C→S | yes |
| `axiom:annotation_update` | C→S/S→C | relay only, no persistence |
| `axiom:tick_blocks` / `axiom:fix_area` | C→S | no |

The handshake follows Axiom 6.x:

1. Server sends `axiom:hello` with a random non-zero `long` once per
   `handshake_interval_ticks` to players with `axiom.use` (or op).
2. Client replies with API 10, data version, protocol version and the same
   `handshakeId`.
3. Server validates and sends `axiom:enable` with the new `ServerConfig`
   format: format byte 0, blueprint version 2, tunnel split size, maximum
   tunnel packet size, empty custom-data/rotation lists, and an explicit list of
   supported serverbound packets.
4. The supported list contains `axiom:set_buffer` and `axiom:tunnel`. The
   client tunnels block buffers; the server decodes the paletted sections,
   applies changes through the shared `EditEngine`, and handles the shared
   Axiom zstd block-entity dictionary.

Config: `config/crythst/axiom.json` through Crythst's `ConfigFile` API.

```json
{
  "enabled": true,
  "requirePermission": true,
  "defaultPermissions": true,
  "apiVersion": 10,
  "blueprintVersion": 2,
  "tunnelSplitSize": 31000,
  "maximumTunnelPacketSize": 2097152,
  "handshakeIntervalTicks": 20,
  "supportViaVersion": true
}
```

## Next

- real Axiom 6.1.5 client integration test;
- persistent blueprint sharing and full annotation/marker/world-property state;
- chunk/response fragmentation for very large requests;
- `axiom:tick_blocks` / `axiom:fix_area`.

Do not copy the Axiom client jar (All Rights Reserved) or GPL PlotSquared
integration code from the MIT Paper plugin.

## Handshake troubleshooting

The server only keeps **one** pending handshake id per player. Earlier builds
sent a new `axiom:hello` every 20 ticks while a reply was still pending, which
made the client reply to an older id and fail with `Invalid or expired Axiom
handshake`. That is fixed: a new hello is sent only when no reply is pending.

Useful log lines:

```text
Sending Axiom handshake <id> to <player>
Axiom hello from <player>: api=10, data=..., protocol=..., handshake=<id>
Axiom handshake completed for <player>
Axiom rejected <player>: ...
```

- No `Sending Axiom handshake` line: the client is not advertising the
  `axiom:hello` channel (`ServerPlayNetworking.canSend` is false), or the Axiom
  module/config is disabled.
- `Invalid or expired Axiom handshake`: restart the server/client after
  updating, because an old build may still have a pending id.
- `Protocol mismatch`: client and server protocol versions differ and ViaVersion
  is not loaded (or has no protocol path). Install ViaVersion on the server (Fabric
  mod id `viaversion`) or disable `supportViaVersion` intentionally.

## ViaVersion / ViaBackwards / ViaRewind

ViaVersion support is optional and only activates when the `viaversion` mod is
loaded and `supportViaVersion` is true (default). The handshake accepts the
client protocol and builds the client-version block-state registry through
ViaVersion's protocol path:

- protocol path steps without block-state mapping data (for example
  26.4.1 <-> 26.4) are treated as identity block-state steps instead of
  rejecting the handshake;
- `axiom:set_buffer` / `tunnel` paletted sections are decoded with the client
  palette format and block-state IDs, then mapped to server block states;
- `axiom:set_block` maps client block-state IDs to server states;
- paletted containers and NBT in `request_chunk_data`, entity data, entity
  spawn/manipulate and marker responses are converted between client and server
  formats;
- block-entity NBT in set_buffer is converted using the client NBT format.

Blueprint upload/request and blueprint manifests are disabled for mismatched
client versions because `.bp` data is version-specific. ViaVersion is a soft
runtime dependency (`suggests` in `fabric.mod.json`) and compiled as
`compileOnly`, so the mod still loads without ViaVersion.
- Data-version mismatch is now only a warning; it no longer fails the
  handshake.

## No-clip

Axiom's no-clip capability is client-driven, but vanilla still collides and
teleports a player back when the received position intersects blocks.
`ServerGamePacketListenerImplMixin` and `PlayerNoClipMixin` enforce no-clip on
the server by applying `noPhysics` and skipping movement-collision/speed checks
for an active Axiom player with `axiom.capability.no_clip` who is flying (and
not riding, fall-flying, sleeping or swimming), matching the Axiom client's
no-clip conditions. The Axiom handshake must be complete. Player/entity
collision is separately controlled by `/collision` and is disabled by default.

## Permissions and retry

Server operators are detected directly from the server OP list
(`PlayerList.isOp`) as well as through the permission set, so a player opped
in-game can use Axiom without editing `permissions.json`.

The client-facing wire name for the default permission root is `axiom.*`
(Axiom's internal name); `axiom.default` is the server-side permission node.
`axiom.default` is a curated subset, matching AxiomPaper: it grants `use`,
chunk/build/editor/player/world/capability/tool/builder-tool nodes but not
`axiom.entity.*`, `axiom.blueprint.*`, `axiom.annotation.*` or
`axiom.build_dangerous.*`. Non-OP players receive this subset by default
(`defaultPermissions: true`). Set `defaultPermissions` to `false` if the
server wants explicit-only permission nodes. `axiom.all` / `axiom.*` and OP
grant everything.

Axiom block edits are filtered through plot protection: default users cannot
edit another player's plot, unclaimed plots, roads or boundary walls. Operators
and `crythst.creative.plot.bypass` keep full access.

Every Axiom client gets one handshake, even when it lacks `axiom.use`. Such a
client receives empty restrictions (with `axiom.all` denied) so it can disable
its tools instead of guessing; the server does not retry the handshake until
the player reconnects or asks for a retry. After being opped or granted the
node, use:

```text
/axiomhandshake
/axiomhandshake <player>
```

The command clears pending/active handshake state and sends a fresh
`axiom:hello`. The single-player form can be used by the player themselves;
targeting another player requires OP or `axiom.all`.


## Piston desync

For piston retraction, vanilla queues the piston block event before the
structure resolver runs. When a plot boundary cancels the move, the client can
still render the pull animation. `PistonStructureResolverMixin` now re-sends
the authoritative block states for the piston and nearby moved blocks, so the
client snaps back immediately instead of showing a ghost pull.

## Default vanilla client permissions

By default the server sends a fake `ClientboundEntityEventPacket` with event
id 26 (GAMEMASTER) to each player. This makes the vanilla client enable the
F3+F4 gamemode switcher and the debug stick. The packet only changes the
client's local permission set; it does not make the player an operator.

Server-side support is implemented separately:

- `GameModeChangeMixin` accepts F3+F4 gamemode changes for players covered by
  the default permission setting.
- `DebugStickItemMixin` allows debug-stick use for those players, but still
  runs every change through plot protection (`canModifyBlock`), so it cannot
  modify other plots, roads or boundary walls.

Disable this with `defaultVanillaPermissions=false` in
`config/crythst/creative.json`.

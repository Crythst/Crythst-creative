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
  "apiVersion": 10,
  "blueprintVersion": 2,
  "tunnelSplitSize": 31000,
  "maximumTunnelPacketSize": 2097152,
  "handshakeIntervalTicks": 20
}
```

## Next

- real Axiom 6.1.5 client integration test;
- persistent blueprint sharing and full annotation/marker/world-property state;
- chunk/response fragmentation for very large requests;
- `axiom:tick_blocks` / `axiom:fix_area`.

Do not copy the Axiom client jar (All Rights Reserved) or GPL PlotSquared
integration code from the MIT Paper plugin.

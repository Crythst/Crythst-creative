# Blueprints and schematics

## Read (multi-format)

`//schematic load <file>` uses Crythst's content-based `BlueprintReader`:

- Sponge Schematic v1/v2/v3 (`.schem`, `.schematic`)
- legacy MCEdit numeric-ID `.schematic`
- Litematica `.litematic`
- Axiom `.bp`
- vanilla structure NBT `.nbt`
- Crythst volume NBT

The extension is not trusted; the format is detected from the payload.

```text
//schematic list
//schematic info <file>
//schematic load <file>
//schematic paste [pos]
//schematic place <file> [pos]
//schematic clear
```

Loaded blueprints live in the player session; `//schematic paste` uses the shared
`EditEngine`, so undo/redo, block entities and the active Crythst world-edit
backend all work.

## Write

```text
//schematic save <name>              # Sponge v3 .schem
//schematic save <name> vanilla      # vanilla structure .nbt
//schematic save <name> axiom        # Axiom .bp
```

The selection is captured with `RegionSnapshot` (states + block-entity NBT).
Writers normalize the minimum corner to `0,0,0`. Axiom `.bp` uses the public
Axiom header/block-region layout and the vanilla paletted-container codec; no
Axiom client code is used.

Axiom `upload_blueprint`/`request_blueprint` sharing is not implemented yet.

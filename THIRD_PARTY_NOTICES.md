# Third-party notices

Crythst Creative is a clean-room reimplementation for Fabric 26.4.1. Behaviour
and command names are inspired by the projects below; source code is not
copied unless explicitly noted.

| Project | License | Use in this repository |
| --- | --- | --- |
| Crythst | MIT | Runtime dependency; world-edit backend, regions and permissions. |
| WorldEdit / FastAsyncWorldEdit | GPL-3.0 | Command/brush behaviour reference only. No source copied. |
| VoxelSniper / FastAsyncVoxelSniper | GPL-3.0 | Brush behaviour reference only. No source copied. |
| PlotSquared | GPL-3.0 | Plot/flags/semantics reference only. No source copied. |
| GoBrush | GPL-3.0 (verify upstream) | Brush behaviour reference only. No source copied. |
| Axiom Paper Plugin | MIT | Server protocol/behaviour reference; `zstd_dictionaries/block_entities_v1.dict` is copied as an MIT-licensed data asset. |
| Axiom client | All Rights Reserved | Not bundled, not decompiled into this repository. Optional client counterpart only. |
| zstd-jni | BSD-2-Clause | Jar-in-jar compression runtime for Axiom payloads. |

If a future change adapts Axiom Paper Plugin code, keep the MIT copyright
notice and mark the adapted files. Do not copy GPL code from WorldEdit,
FAWE, VoxelSniper, PlotSquared or GoBrush into this MIT project.

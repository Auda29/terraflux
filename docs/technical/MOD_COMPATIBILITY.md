# Mod Compatibility and Known Limits

## Tested / Designed Baseline
- **Minecraft `1.21.1` · Fabric Loader `0.20.1` · Fabric API `0.116.19+1.21.1` · Java `21`**

## Rendering & Optimization Mods (Sodium / Lithium / Iris)
- Client foliage and summer dry-grass tinting use a registered Fabric `ColorResolver`
  (`ClientClimateState.BIOME_TEMPERATURE`) and immutable snapshots read purely through
  `BlockAndTintGetter` — no off-thread `ClientLevel` calls from chunk meshing workers.
- Custom simulation blocks (`leaf_pile`, `thin_ice`, `thick_ice`, `meltwater`,
  `charred_ground`) use standard vanilla block models and `BlockRenderLayerMap` render
  layers (`cutoutMipped` / `translucent`) without custom OpenGL block renderers.
- **Alpha caveat:** Runtime playtesting with Sodium/Iris shaders is scheduled for Phase 5.

## Known Alpha Limits
- Climate simulation currently runs only in `minecraft:overworld` (Nether/End untouched).
- Flat roof collapse only targets wooden roofs in `#terraflux:collapsible_roofs`
  (`#minecraft:planks`, `#minecraft:wooden_slabs`), leaving stone/brick structures intact.
- Cross-loader saves (Fabric ↔ NeoForge) and newer Minecraft versions are planned for Phase 6.

# Current status and roadmap

**0.1.0-alpha.5** is implemented for Minecraft Java 1.21.1 on Fabric.
[Release notes and verification](../releases/0.1.0-alpha.5.md) · [Player guide](../players/PLAYER_GUIDE.md)

## Implemented milestones

| Milestone | Scope |
|---|---|
| Alpha 1 | Phases 0–4 introduced the calendar, wind, foliage, layered snow, roofs, avalanches, ice, seasonal water, drought, wildfire and regrowth. |
| Alpha 2 | Seasonal precipitation and circular sampling improved. Runoff switched to tracked vanilla `minecraft:water` sources. Old `terraflux:meltwater` blocks remain registered for gradual cleanup. |
| Alpha 3 | Calibrated seasons, protected full snow blocks, slab avalanches, roof support checks, snow-free ice, enclosed ponds, river flooding and wildfire safeguards. Updated foliage and fog, configuration validation, release checks, bilingual commands, packaging and website. |
| Alpha 4 | Adjusted altitude cooling, foliage, avalanches, basins and dry storms. Added tracking limits, strict reloads, freeze support, survival help, safer release workflows and larger mobile controls. |
| Alpha 5 | Added localized Overworld actionbar season notices, staggered section dirtying, 11 permanent Fabric GameTests and fixes for leaf-pile grass survival, 2×2/1×3 water wells, multi-tier basins, Frost Walker/piston ice preservation, canopy shade and entity lifting on snow. |

## Next steps

- **Phase 5 (`0.1.0-beta.1`)** — Live survival and multiplayer checks remain
  open. Test season transitions, loaded slopes, farms near rivers and upgrades
  from older saves. Verify Sodium and Iris with shaders and profile tick times
  under heavy loads.
- **Phase 6 (`0.2.0` — Optional Volcano & Geothermal Module)** — Planned
  natural-disaster module building on TerraFlux's existing snowmelt, drought,
  layered-pile, wildfire and calendar systems: dormant mountain peaks, early
  geothermal snowmelt, steaming streams, tremors, gray ashfall evacuation
  warnings, budgeted lava flows with river quenching, basalt cooling and a
  100-day eruption cycle. See [Volcano & geothermal module plan](VOLCANO_MODULE_PLAN.md).
- **Phase 7** — Plan a shared module, NeoForge support and newer Minecraft
  targets after the Fabric baseline has been playtested.

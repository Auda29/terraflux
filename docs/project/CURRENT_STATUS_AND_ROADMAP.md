# Current status and roadmap

**0.1.0-beta.2** is implemented for Minecraft Java 1.21.1 on Fabric.
[Release notes and verification](../releases/0.1.0-beta.2.md) · [Player guide](../players/PLAYER_GUIDE.md)

## Implemented milestones

| Milestone | Scope |
|---|---|
| Alpha 1 | Phases 0–4 introduced the calendar, wind, foliage, layered snow, roofs, avalanches, ice, seasonal water, drought, wildfire and regrowth. |
| Alpha 2 | Seasonal precipitation and circular sampling improved. Runoff switched to tracked vanilla `minecraft:water` sources. Old `terraflux:meltwater` blocks remain registered for gradual cleanup. |
| Alpha 3 | Calibrated seasons, protected full snow blocks, slab avalanches, roof support checks, snow-free ice, enclosed ponds, river flooding and wildfire safeguards. Updated foliage and fog, configuration validation, release checks, bilingual commands, packaging and website. |
| Alpha 4 | Adjusted altitude cooling, foliage, avalanches, basins and dry storms. Added tracking limits, strict reloads, freeze support, survival help, safer release workflows and larger mobile controls. |
| Alpha 5 | Added localized Overworld actionbar season notices, staggered section dirtying, 11 permanent Fabric GameTests and fixes for leaf-pile grass survival, 2×2/1×3 water wells, multi-tier basins, Frost Walker/piston ice preservation, canopy shade and entity lifting on snow. |
| Beta 1 | Completed three live Dedicated Server & Multiplayer Client playtest cycles (with Lithium, Sodium & Iris). Fixed dry summer thunderstorm rain/cauldron/leaf-drip suppression, added dual thin-ice refreeze protection & translucent `thin_ice.png`, added custom sound events & EN/DE subtitles, tuned blizzard fog (`3.3–22` blocks), added sheltered `/terraflux inspect`, solid overhang/bridge thaw, narrow-river runoff and 15 permanent GameTests. |
| Beta 2 | Added shader-independent blizzard warnings, roof and ice hints, three translucent ice stages and protection for freshly burned ground during time jumps. Improved command feedback and made all 16 Fabric GameTests and website checks mandatory in build and release workflows. |

## Next steps

- **Phase 5 (Beta validation)** — After the Mesa `llvmpipe` playtests and MSPT
  profiling, three Google Colab audits paired a dedicated Lithium server with
  one Sodium/Iris client on an NVIDIA Tesla T4. Tests ran without shaders and
  with Complementary Reimagined r5.3 HIGH, which can override blizzard fog
  distance. See [mod compatibility](../technical/MOD_COMPATIBILITY.md) for
  workarounds. Other shader packs, sustained load with many concurrent players
  and a continuous 48-day survival run remain open.
- **Phase 6 (`0.2.0` — Optional Volcano & Geothermal Module)** — Planned
  natural-disaster module building on TerraFlux's existing snowmelt, drought,
  layered-pile, wildfire and calendar systems: dormant mountain peaks, early
  geothermal snowmelt, steaming streams, tremors, gray ashfall evacuation
  warnings, budgeted lava flows with river quenching, basalt cooling and a
  100-day eruption cycle. See [Volcano & geothermal module plan](VOLCANO_MODULE_PLAN.md).
- **Phase 7** — Plan a shared module, NeoForge support and newer Minecraft
  targets after the Fabric baseline has been playtested.

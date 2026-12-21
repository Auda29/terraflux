# Player Guide

*Every season leaves a mark.*

TerraFlux simulates six interconnected systems across the Overworld (`12` in-game days per season by default, `48` days per year).

## Surviving the Four Seasons

### Autumn
- **Altitude cooling:** Higher elevations cool first, turning mountain forests yellow, orange, and russet before valleys.
- **Leaf cycle:** Deciduous trees (`#terraflux:deciduous_leaves`) shed their leaves into bare winter trunks; evergreens (spruce, jungle) stay green.
- **Leaf piles:** Fallen leaves blow downwind and accumulate against walls. Deep leaf piles (`>= 6` layers) cushion falls cleanly.

### Winter
- **Growth halt:** Crops, saplings, and stems pause natural growth below freezing — stock food before winter!
- **Snow loads & roofs:** Snow stacks past 8 layers (up to 24). Unsupported **wooden** flat roofs (`#terraflux:collapsible_roofs`) creak at 6–7 layers and collapse in the center at 8 layers. Build steep stair roofs, add interior pillars, or use stone/brick roofs. Steep roofs slide snow off the eaves.
- **Blizzards:** Heavy cold windstorms bring dense fog, frost (leather armor protects!), and `2×` faster hunger drain when exposed to the sky. Line paths with torches or campfires to keep them snow-free.
- **Frozen water:** Lakes freeze from the shore inward (`thin_ice` cracks if you sprint and breaks into water; mature `thick_ice` turns rivers into fast boat highways).
- **Avalanches:** On mountain slopes, snow piles `>= 2` layers taller than their downhill neighbor slide downward — and a single thrown snowball can trigger a loaded slope. **Tree trunks stop avalanches**: clear-cutting the forest behind your house removes your protection!

### Spring
- **Shadow-preserving melt:** Direct angled sunlight melts snow quickly while shadows behind buildings and pillars keep snow intact.
- **Meltwater & floods:** Melted snow pools downhill into valleys (turning avalanche piles into ponds) and can flood low-lying river farms, washing away un-diked crops.
- **Regrowth:** Deciduous trees regrow their leaves from valleys up to mountain peaks, provided their trunks still stand.

### Summer
- **Drought:** Shallow puddles dry up while deep ponds survive. Dry grass turns yellow outside watered margins (`4` blocks around water).
- **Wildfires:** Summer lightning ignites dry yellow grass and spreads rapidly with the wind until stopped by water or moist banks — leaving dark `charred_ground`.
- **Forest regeneration:** Native saplings sprout naturally on `charred_ground` and grow `3.5×` faster, restoring the forest before autumn returns.

## Commands

| Command | Permission | Description |
|---|---|---|
| `/terraflux status` | Everyone | Shows current year, season, day, wind, and local temperature |
| `/terraflux temp` | Everyone | Detailed temperature breakdown (biome, season, altitude, weather, heat) |
| `/terraflux inspect` | Everyone | Chunk diagnostics (dormant leaves, blizzard, avalanche/hydrology queues, moisture, sunlight) |
| `/terraflux season set <spring\|summer\|autumn\|winter>` | OP (2) | Jumps smoothly to the start of a season |
| `/terraflux wind set <angle> <speed>` | OP (2) | Sets a manual wind override (`angle` 0–360°, `speed` 0.0–1.0) |
| `/terraflux wind auto` | OP (2) | Returns wind to automatic simulation |

## Configuration (`config/terraflux.json`)

Generated automatically on first launch. Key options:
- `seasonLengthDays` (default `12`)
- `roofCollapseEnabled` (default `true`), `flatRoofBreakLayers` (`8`), `roofSupportRadius` (`1`)
- `avalancheDiffThreshold` (`2`), `avalancheBudgetPerTick` (`96`)
- `snowToMeltwaterRatio` (`2`), `waterMoistureRadius` (`4`)
- `charredGrowthMultiplier` (`3.5`)

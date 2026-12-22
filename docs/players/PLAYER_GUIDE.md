# Player guide for TerraFlux 0.1.0-alpha.3

Back up your world before testing. The Overworld year lasts 48 Minecraft days by
default. Each season lasts 12 days. The calendar and the season command use the
same temperature curve. Temperate lowlands generally thaw at the start of spring,
turn hot by summer and freeze by winter. Mountains cool earlier and thaw later.
Use `/terraflux temp` to see how your biome, elevation, weather and heat sources
change the result. These are Minecraft temperature units.

## Surviving the seasons

### Autumn

Watch the high slopes for the first color changes. As the year cools,
deciduous trees shed leaves while evergreens keep their foliage. Wind piles
leaves against obstacles. Six or more layers cushion falls. Leave the trunks
standing if you want the canopy to return in spring.

### Winter

- Store food before frost. Natural crop, stem and sapling growth pauses below
  0.15. During precipitation, temperatures below 0.05 and wind above 0.65
  can produce blizzards. Seek cover to avoid frost and doubled exhaustion.
  Leather helps against freezing.
- Flat wooden roofs can creak at 6–7 layers and collapse at 8. Support planks
  and upper or double wooden slabs with sturdy walls or pillars within three
  blocks along a cardinal direction. Upright stair roofs shed snow downhill
  from three layers when a landing is available. Keep entrances clear.
- Drifts can reach 24 layers. A slope can release a slab on its own at 16
  layers. A snowball hit or a nearby slide can disturb four or more layers.
  Each transfer moves 4–8 layers to lower ground with enough room. Standing
  trunks can block it. A snowball adds no snow.
- Full snow blocks you place are protected from seasonal movement and melt.
  Ordinary snow layers still participate. Seasonal snow can cover leaf piles
  and protects grass beneath it.
- Lakes freeze from shore inward. Thin and thick ice stay snow-free. Sneak
  across thin ice. Repeated footsteps crack it, and sprinting or landing from
  a fall of at least one block breaks it immediately. Sustained cold thickens it.

### Spring

Sunlit snow melts before shaded snow, including beneath tree canopies. Nearby
block heat can vaporize snow without runoff. Natural thaw pools by column until
the snow clears. Runoff follows lower ground. Four melted layers can supply one
tracked vanilla `minecraft:water` source at a suitable outlet. Enclosed hollows
can fill into ponds. Near connected river water, low banks can flood and crops
can wash away. Build farms above the bank. Open flat ground does not collect
a source just because snow melted there.

Meltwater flows like vanilla water. TerraFlux keeps track of its sources through
freezing and thawing and excludes them from infinite-source formation. Removing
a source with a bucket clears its tracking. Legacy `terraflux:meltwater` blocks
gradually disappear as old areas receive random ticks.

### Summer

Above 0.95, dry grass yellows away from water. Shallow meltwater evaporates
faster than deep, broad pools. Small, exposed, one-block-deep enclosed pools
of up to four ordinary sources can also dry out. Check irrigation regularly.

Lightning can ignite dry ground. With `doFireTick` enabled, wind can carry fire
to vegetation and wooden builds. Rain and nearby water protect exposed ground
and damp tree roots can protect the canopy. Scorched soil can recover to grass
or sprout spaced, biome-appropriate saplings. Saplings on charred ground get
3.5 times the usual growth chance by default.

## Commands

| Command | Permission | Result |
|---|---|---|
| `/terraflux` or `/terraflux status` | Everyone | Overworld year, season, day and wind. Local temperature appears only in the Overworld. |
| `/terraflux temp` | Everyone | Local temperature breakdown and climate band in the Overworld |
| `/terraflux inspect` | Everyone | Local foliage, moisture, sunlight and blizzard readings, queue lengths and Overworld counts of tracked meltwater sources and seasonal full snow blocks |
| `/terraflux season set <season>` | Level 2 | Jump to the start of `spring`, `summer`, `autumn` or `winter`. Aliases include `fruehling`, `sommer`, `herbst` and `fall`. |
| `/terraflux wind set <angle> <speed>` | Level 2 | Set wind direction (0–360°, 0° east) and speed (0–1) |
| `/terraflux wind auto` | Level 2 | Resume automatic wind |
| `/terraflux reload` | Level 2 | Validate settings and send refreshed climate data to connected clients on success |

## Configuration

Edit `config/terraflux.json` in the game or server directory, then run
`/terraflux reload`. A missing file is created with defaults. Valid settings
are saved with missing values filled in and numbers limited to supported ranges.
Malformed JSON or invalid field types leave the file untouched and the previous
valid settings active (defaults on first startup). Check the log, fix the file
and retry.

| System | Defaults |
|---|---|
| Calendar | `seasonLengthDays = 12`, `seasonalAmplitude = 0.75`, `altitudeLapseRate = 0.015` |
| Blizzard | `blizzardTempThreshold = 0.05`, `blizzardWindThreshold = 0.65`, `blizzardHungerMultiplier = 2.0` |
| Roofs | `roofCollapseEnabled = true`, `flatRoofBreakLayers = 8`, `roofSupportRadius = 3` |
| Avalanches | `avalancheDiffThreshold = 2` (surface difference in layers), `avalancheBudgetPerTick = 16` (checks) |
| Water | `snowToMeltwaterRatio = 4`, `waterMoistureRadius = 4` (set radius to 0 to disable moisture protection) |
| Regrowth | `charredGrowthMultiplier = 3.5` |
| Climate updates | `syncIntervalTicks = 100` (20–24,000 ticks) |

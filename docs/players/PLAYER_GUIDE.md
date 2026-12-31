# Player guide for TerraFlux 0.1.0-beta.2

Back up your world before testing. The Overworld year lasts 48 Minecraft days by
default. Each season lasts 12 days. The calendar and the season command use the
same temperature curve. Temperate lowlands generally thaw at the start of spring,
turn hot by summer and freeze by winter. Mountains cool earlier and thaw later.
Use `/terraflux temp` to see how your biome, elevation, weather and heat sources
change the result. These are Minecraft temperature units.

## Surviving the seasons

### Autumn

Watch the high slopes for the first color changes. As the year cools,
deciduous trees shed leaves while evergreens keep their foliage. Wind carries falling
leaves through the air and piles them against obstacles. Six or more layers cushion falls. Leave the trunks
standing if you want the canopy to return in spring.

### Winter

- Store food before frost. Natural crop, stem and sapling growth pauses below
  0.15. During precipitation, temperatures below 0.05 and wind above 0.65
  can produce blizzards. Seek cover to avoid frost and doubled exhaustion.
  Leather armor protects against both frost and extra blizzard exhaustion.
- Flat wooden roofs can creak at 6–7 layers and collapse at 8. Support planks
  and upper or double wooden slabs directly underneath or within three blocks
  north, south, east or west by default. Pillars, fences and walls can all
  provide support. The roof hint shows the current `roofSupportRadius`.
  Steep roofs made from upright stairs stay snow-free.
- Drifts can reach 24 layers. A slope can release a slab on its own at 16
  layers. A snowball hit or a nearby slide can disturb four or more layers.
  A downhill slide moves 4–8 layers at a time and can spread a little onto
  level ground. Standing trunks can block it. A snowball adds no snow.
- Full snow blocks you place are protected from seasonal movement and melt.
  Ordinary snow layers still participate. Seasonal snow can cover leaf piles
  and protects grass beneath it.
- Lakes freeze from shore inward. Thin and thick ice stay snow-free. Intact
  thin ice has pale veins. Sneak across it. Repeated footsteps crack it.
  Sprinting or landing without sneaking after a fall of at least one block
  breaks it immediately. Hold sneak through the landing to keep the ice intact.
  Broken or mined holes stay open for at least 8 seconds
  and will not refreeze over surfacing players or boats. Sustained cold thickens it.

### Spring

Shade from walls and trees significantly slows the thaw. Nearby
block heat can vaporize snow without runoff. Natural thaw pools by column until
the snow clears. Runoff follows lower ground. Four melted layers can supply one
tracked vanilla `minecraft:water` source at a suitable outlet. Enclosed hollows
can fill into ponds. On open flat ground, the water drains away.

**Size your pond one level at a time.** Each enclosed basin level can have up
to 32 connected cells. With enough runoff, 8×4 = 32 cells fill up. Connect a
33rd open cell and the local search stops to limit processing time. The water
drains away.

**Keep farms above low banks.** Bank flooding follows a separate rule.
Runoff can flood low banks along rivers and
other connected bodies of water, washing away crops. An isolated 2×2 irrigation basin is too
small to trigger river flooding, but larger pools and channels can qualify.
The check counts connected, untracked surface sources. Eight sources or a
span of four blocks along either axis is enough, even in a player-built pond.

Meltwater flows like vanilla water. TerraFlux keeps track of its sources through
freezing and thawing and excludes them from infinite-source formation. Removing
a source with a bucket clears its tracking. Legacy `terraflux:meltwater` blocks
gradually disappear as old areas receive random ticks.

### Summer

Above 0.95, dry grass yellows away from water. Shallow meltwater evaporates
faster than deep, broad pools. Only tiny natural 1–2 block puddles in soil/stone
dry out completely — open 2×2 infinite wells and 1×3 trenches stay protected.

Lightning during dry summer thunderstorms can start wildfires. With
`doFireTick` enabled, wind can carry fire to vegetation and wooden builds. Rain and nearby water protect exposed ground
and damp tree roots can protect the canopy. Scorched soil can recover to grass
or sprout spaced, biome-appropriate saplings. Saplings on charred ground get
3.5 times the usual growth chance by default.

## Commands

| Command | Permission | Result |
|---|---|---|
| `/terraflux` or `/terraflux status` | Everyone | Overworld year, season, day and wind. Players also see temperature and climate band in loaded Overworld areas. |
| `/terraflux help` | Everyone | Four seasonal survival tips and player commands |
| `/terraflux temp` | Everyone | Local temperature breakdown and climate band in the Overworld |
| `/terraflux inspect` | Everyone | Chunk, temperature band, leaf phase, dormant leaves, moisture and sunlight. The second line shows local blizzard intensity with `(sheltered)` under cover or `(leather armor)` when protected by leather outdoors, queues and Overworld counts against tracking limits. |
| `/terraflux season set <season>` | Level 2 | Jump to the start of `spring`, `summer`, `autumn` or `winter`. Aliases include `frühling`, `fruehling`, `sommer`, `herbst` and `fall`. |
| `/terraflux wind set <angle> <speed>` | Level 2 | Set wind direction (0–360°, 0° east) and speed (0–1) |
| `/terraflux wind auto` | Level 2 | Resume automatic wind |
| `/terraflux reload` | Level 2 | Validate settings and send refreshed climate data to connected clients on success. A change to `seasonLengthDays` also triggers a calendar notice. |

Local readings need the surrounding chunks to be loaded. The drought band
appears only in summer above 0.95. At the same temperature in other seasons,
the band reads **Hot**. Leaf phase depends on the calendar and temperature.
Cold trees can start shedding in autumn, and even cold peaks can regrow by
late spring.

## Configuration

Edit `config/terraflux.json` in the game or server directory, then run
`/terraflux reload`. A missing file is created with defaults. Valid settings
take effect even on read-only storage. TerraFlux fills missing values, limits
numbers to supported ranges and writes back only when the file differs.
Changing `seasonLengthDays` recalculates the calendar from world time.
Restoring the old value restores the previous calendar.

Use exact key names and lowercase `true` or `false`. Unknown keys (including
`roofCollapseEnable`), duplicate keys, invalid types and malformed JSON leave
the file untouched and the previous settings active (defaults on first startup).
Check the log for the path and offending key, fix the file and retry.

| System | Defaults |
|---|---|
| Calendar | `seasonLengthDays = 12`, `seasonalAmplitude = 0.75`, `altitudeLapseRate = 0.010`, `seasonAnnouncementEnabled = true` (season changes only) |
| Survival hints | `survivalHintsEnabled = true` (blizzard warnings and all-clears, plus one roof hint and one thin ice hint per player per server session) |
| Blizzard | `blizzardTempThreshold = 0.05`, `blizzardWindThreshold = 0.65`, `blizzardHungerMultiplier = 2.0` |
| Roofs | `roofCollapseEnabled = true`, `flatRoofBreakLayers = 8`, `roofSupportRadius = 3` |
| Avalanches | `avalancheDiffThreshold = 2` (surface difference in layers), `avalancheBudgetPerTick = 16` (checks) |
| Water | `snowToMeltwaterRatio = 4`, `waterMoistureRadius = 4` (set radius to 0 to disable moisture protection) |
| Regrowth | `charredGrowthMultiplier = 3.5` |
| Climate updates | `syncIntervalTicks = 100` (20–24,000 ticks) |

## Playing with shaders

Three multiplayer playtests used Lithium 0.15.4 on the server and Sodium 0.8.13
with Iris 1.8.14-beta.1 on the client without shaders. A separate gallery run
used Complementary Reimagined r5.3 HIGH on an NVIDIA Tesla T4. External shader
packs can override blizzard fog. Even when you can see far ahead, frost damage,
wind-driven snow particles and the action bar warning (if enabled) remain active.
Other shader packs, sustained high player counts and a full 48-day survival
run remain untested. See [mod compatibility](../technical/MOD_COMPATIBILITY.md).

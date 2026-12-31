# Mod compatibility and known limits

TerraFlux 0.1.0-beta.2 builds against Minecraft Java 1.21.1, Fabric Loader
0.20.1, Fabric API 0.116.19+1.21.1 and Java 21. Install the same build and
matching Fabric API on the server and each client. Climate simulation runs in
`minecraft:overworld`. Back up saves before upgrading.

## Rendering and mixins

- Foliage and dry grass use Fabric block color providers, a registered
  `ColorResolver` and climate snapshots for chunk meshing. Cherry and azalea
  leaves retain their own models. Simulation blocks use standard block models.
- There are zero `@Redirect` annotations. Server and client precipitation
  calls use MixinExtras `@WrapOperation`. Other hooks use injections and
  targeted value modifiers. Mods changing the same weather, growth, fluid,
  fire or fog logic may interact with these hooks.

### Tested configurations and open checks

Three live playtest cycles paired a dedicated server running **Lithium 0.15.4**
with a multiplayer client using **Sodium 0.8.13** and **Iris 1.8.14-beta.1**
on Mesa `llvmpipe` without shaders. A separate gallery run tested
**Complementary Reimagined r5.3 HIGH** in Iris on an **NVIDIA Tesla T4**.

**Blizzard fog (B-01).** External shader packs can override vanilla fog
distance. Complementary HIGH can leave distant terrain visible in a blizzard.
To restore vanilla visibility limits during blizzards, temporarily
disable your shader pack or adjust its fog settings.
Frost damage, wind-driven snow particles and the action bar warning (when
enabled) remain active. Other shader packs, sustained high player counts
and a continuous 48-day survival run remain untested.

## Server settings and gameplay limits

The [player guide](../players/PLAYER_GUIDE.md#configuration) lists all 17
settings. Existing configurations default to `survivalHintsEnabled = true`.
It controls blizzard warnings and all-clears, plus one roof hint and one
thin ice hint per player per server session. `seasonAnnouncementEnabled = true`
controls season changes in the action bar only.

- An enclosed basin can fill up to 32 connected cells per level. With enough
  runoff, 8×4 = 32 cells fill up. Connecting a 33rd open cell stops the local
  search to bound processing time and the water drains away. Bank flooding
  uses a separate threshold of 8 connected, untracked surface sources or a
  span of 4 blocks along either horizontal axis.
- Sprinting or landing without sneaking after a fall of at least one block
  breaks thin ice immediately. Holding sneak through landing protects the ice.

## Overworld tracking limits

All three stores fail closed at capacity. New work that needs a record stops
until space becomes available. Existing entries stay tracked. Use
`/terraflux inspect` for current counts and limits.

| Store | Limit | Effect when full |
|---|---:|---|
| `DormantFoliageData` | 262,144 leaves | Leaves stay on the tree when regrowth cannot be recorded. |
| `SnowpackData` | 262,144 full blocks | Snow columns cannot expand into new tracked full blocks. |
| `MeltwaterData` | 16,384 sources | Runoff cannot place a new tracked water source. |

## World data and packs

- Runoff places real `minecraft:water` sources. `MeltwaterData` tracks their
  positions through seasonal ice transitions for evaporation and excludes them
  from vanilla infinite-water source counts. Bucketing or replacing a source
  clears tracking. Legacy `terraflux:meltwater` remains registered to load old
  worlds and drains gradually on random ticks.
- `SnowpackData` records full `minecraft:snow_block` positions created by the
  simulation. Player-built and other untracked full blocks are protected.
  Ordinary `minecraft:snow` layers remain seasonal. Thin and thick ice are in
  the vanilla `snow_layer_cannot_survive_on` tag.
- By default `#terraflux:collapsible_roofs` covers planks and wooden slabs.
  Bottom slabs are excluded. Upright stairs stay snow-free. Datapacks
  can change the roof and `#terraflux:avalanche_stoppers` tags.
- NeoForge, newer Minecraft versions and cross-loader saves remain future work.

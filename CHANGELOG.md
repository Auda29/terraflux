# Changelog

All notable changes to TerraFlux are documented in this file.

## [0.1.0-beta.2] - 2026-12-31

- Added localized blizzard warnings and all-clears, stronger wind-driven snow
  streaks, and roof and thin ice hints that appear once per player per server
  session. `survivalHintsEnabled` controls these messages independently of
  season announcements.
- Kept thin ice translucent through all three stages and added a distinct
  sound and subtitle for the final fracture before it breaks.
- Protected freshly burned ground from turning to grass too soon during
  summer catch-up and time jumps. A new Fabric GameTest covers this fix.
- Updated `/terraflux inspect` to distinguish shelter from leather armor.
  Changing the season length via `/terraflux reload` now reports the new date
  in chat without repeating the season announcement. `/terraflux help` now
  lists the 32-cell limit for hollows.
- Aligned the bilingual wiki and guides on runoff, sneaking on ice, survival
  hints and shader fog. Build and release workflows now require all 16 Fabric
  GameTests and automated website checks.

See the [Beta 2 release notes](docs/releases/0.1.0-beta.2.md) for verification
and remaining open checks.

## [0.1.0-beta.1] - 2026-12-30

First Beta release following three live Dedicated-Server & Multiplayer-Client
playtest and fix cycles (with Lithium, Sodium, and Iris).

- Suppressed rain streaks, splashes, cauldron filling, and under-canopy leaf
  water drips (`LeavesBlockMixin`) during dry summer thunderstorms (and winter
  snowfall for leaf drips) with unified server/client ambient temperature checks.
- Prevented `thin_ice` from refreezing over broken or manually mined openings
  for 160 ticks (8 s) and whenever a non-spectator `LivingEntity` or `Boat` is
  in or surfacing beneath the hole.
- Added a distinct translucent `thin_ice.png` texture (stage 0) and refined
  `leaf_pile.png` into a natural earthy autumn leaf-litter palette.
- Added localized custom sound events & subtitles (`block.roof.creak`,
  `block.thin_ice.crack`, `block.leaf_pile.cushion`) with `56/56` EN/DE keys.
- Adjusted blizzard fog visibility (`3.3–22` blocks), added sheltered blizzard
  reporting in `/terraflux inspect`, extended `WinterSimulation.beneathCover`
  for solid overhangs/bridges (0-gap and up to 3 blocks thick), handled vertical
  runoff onto narrow river channels, and expanded permanent Fabric GameTests to
  15 tests.

See the [Beta 1 release notes](docs/releases/0.1.0-beta.1.md) for full
verification and remaining open checks.

## [0.1.0-alpha.5] - 2026-12-22

- Added localized Overworld actionbar season announcements (`seasonAnnouncementEnabled`)
  without login spam, and replaced full `LevelRenderer.allChanged()` rebuilds with
  staggered 8-column `setSectionDirty` updates.
- Added 11 permanent Fabric GameTests (`./gradlew --no-daemon runGametest`) isolated
  from the production JAR covering roofs, avalanches, basins, dry-storm lightning,
  ice, ground cover and season transitions.
- Fixed grass and mycelium survival under `leaf_pile` and snow, protected 2×2 wells
  and 1×3 raw-dirt trenches from summer drying, and improved multi-tier basin filling,
  shaded melt accumulation and tree-canopy shade.
- Preserved `MeltwaterData` across Frost Walker `frosted_ice` (including mining) and
  piston immunity (`PushReaction.BLOCK`), thawed bridge-covered `thick_ice`, lifted
  entities on deepening snow, fixed client `/tick freeze` particle growth, tuned
  jungle winter foliage and added cherry/jungle regeneration.
- Improved console `/terraflux inspect`, ambient drought band calculation, monotonic
  year progression on `/terraflux season set` and coarse-pointer 44 px touch targets.

See the [Alpha 5 release notes](docs/releases/0.1.0-alpha.5.md) for verification and open checks.

## [0.1.0-alpha.4] - 2026-12-22

- Adjusted mountain temperatures and leaf timing. Added wind-driven leaf
  particles, snow-free stair roofs and avalanche movement onto level ground.
- Fixed runoff in enclosed basins and lightning ignition during dry summer
  storms. Full tracking stores now preserve existing entries.
- Added bilingual survival help and climate bands, split inspection into local
  and world readings, and guarded commands against loading chunks.
- Rejected unknown and duplicate settings and nonstandard booleans. Valid
  read-only configurations remain active. Simulation respects `/tick freeze`.
- Pinned external CI actions, isolated release permissions and tied uploads
  to the planned JAR digest. Improved mobile navigation and FAQ controls.

See the [Alpha 4 release notes](docs/releases/0.1.0-alpha.4.md) for verification and open checks.

## [0.1.0-alpha.3] - 2026-12-22

- Calibrated seasons and improved snow accumulation, wooden roof checks,
  downhill slab avalanches, player snow protection and thin ice breakage.
  Refined tracked vanilla water pooling, river flooding and wildfire safeguards.
- Smoothed foliage colors and blizzard fog, varied ground models and improved
  moisture tinting, canopy thaw and snow placement.
- Added strict, non-destructive config validation and bounded moisture checks.
  Switched precipitation hooks to MixinExtras wrappers. Platform publishing
  reads the requested tag and verifies the exact release JAR and checksum.
- Localized commands in English and German. Added bare `/terraflux` status,
  `/terraflux reload`, dimension notices and tracked snow and water counts.
  Packaged the MIT license, icon and project links. Updated both website
  languages, mobile navigation, installation instructions and player guide.

### Verification

The local build, remapping and 63 unit tests passed. Live gameplay, multiplayer
and Sodium/Iris checks remain unrun. See the [release notes](docs/releases/0.1.0-alpha.3.md).

## [0.1.0-alpha.2] - 2026-12-21

Visual & simulation polish pass based on the first in-game playtest screenshots.

### Changed & Fixed
- **Winter Precipitation:** Freezing Overworld precipitation now renders and sounds as
  snowfall instead of rain (`LevelRendererMixin` + `PrecipitationMixin`) and lays down a
  contiguous snow blanket in temperate biomes instead of sparse 1×1 confetti.
- **Circular Simulation Radius:** Replaced small square sampling boxes with circular
  simulation-distance-scaled discs in `WinterSimulation` (`48..96` blocks) and
  `FoliageSimulation` (`5`-chunk disc).
- **Real Vanilla Water Meltwater:** Upgraded `HydrologyScheduler` from blocky 2px
  `terraflux:meltwater` tiles to tracked vanilla `minecraft:water` sources (`MeltwaterData`,
  `FlowingFluidMixin` anti-infinite-source guard, `MeltwaterRemovalMixin`) with downhill
  basin/river pooling, no 1×1 flat-grass puddles, full boat/swimming/shader water support,
  and legacy `MeltwaterBlock` gradual cleanup.
- **Autumn Colors & Leaf Piles:** Brightened autumn foliage palette (gold → orange → warm
  red) with 4×4 crown-scale tree-to-tree variation; added opaque 16×16 `leaf_pile.png`
  pixel-art texture; added spring/summer `leaf_pile` decomposition.
- **Summer Drought & Cleanup:** Lowered summer drought threshold (`> 0.95`) so temperate
  forests yellow outside watered margins, sped up summer snow melt, and expanded summer
  catch-up to clear multi-layer snow columns and old leaf piles.

## [0.1.0-alpha.1] - 2026-12-21

Initial playable Alpha for **Minecraft 1.21.1 (Fabric)** implementing the complete
four-season interconnected simulation loop across six loader-agnostic core systems.

### Added
- **Season & Altitude Climate:** Continuous 4-season calendar (default 12 in-game days/season),
  deterministic O(1) altitude-lapse temperature model, Overworld `SavedData` persistence,
  and S2C client synchronization.
- **Autumn & Foliage Cycle:** Worker-safe client foliage color blending (`BlockColor` +
  registered `ColorResolver`) shifting mountains from top down while keeping evergreens
  (`#terraflux:evergreen_leaves`) green; deciduous leaf shedding into bare winter trunks
  with trunk-anchored spring regrowth (`DormantFoliageData`); `terraflux:leaf_pile` (1–8
  stackable layers) with wind drifting and deep-pile fall-damage cushioning (`>= 6` layers).
- **Winter, Roofs, Blizzards & Avalanches:** Natural crop/sapling/stem growth halt in freezing
  temperatures; vanilla snow stacking up to 24 layers (`snow_block` + `snow`); wind-driven
  snow drifting; wood-only flat roof snow-load warnings (6–7 layers) and unsupported-interior
  collapse (8 layers, `#terraflux:collapsible_roofs`); downhill stair roof snow slides;
  budgeted `AvalancheScheduler` (`diff >= 2` downhill, `#terraflux:avalanche_stoppers` tree
  blocking, snowball `+1` trigger); blizzard weather (sky-light-scaled & day/night-tinted
  client fog, angled snow particles, server frost with leather-armor parity, 2× exhaustion).
- **Spring Thermal, Ice & Meltwater Floods:** O(1) block-light heat sources melting snow to
  vapor without winter floods; angled 3D sun-vector DDA shadow raycasting preserving building
  shadows in snow; shore-in freezing (`terraflux:thin_ice` with sprint/fall cracking →
  `terraflux:thick_ice` boat highways → spring thaw); volumetric `terraflux:meltwater` (1–8)
  with budgeted downhill pooling, river bank flooding (washing away riverside crops), and
  summer evaporation.
- **Summer Drought, Wind Wildfires & Regeneration:** Water moisture radius (`4` blocks)
  keeping shoreline grass green and fire-resistant; thread-safe client dry-grass yellowing;
  summer lightning & wind-aligned wildfire spread converting burned soil to
  `terraflux:charred_ground`; natural sapling sprouting, `3.5×` accelerated growth on charred
  ground, soil recovery to grass, and amortized chunk climate catch-up.
- **Admin & Debug Commands:** `/terraflux status`, `/terraflux temp`, `/terraflux inspect`,
  `/terraflux season set <spring|summer|autumn|winter>`, `/terraflux wind set <angle> <speed>`,
  `/terraflux wind auto`.

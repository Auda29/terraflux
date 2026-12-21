# TerraFlux

[Website (DE)](https://auda29.github.io/terraflux/) · [Website (EN)](https://auda29.github.io/terraflux/en.html) · [Downloads](https://github.com/Auda29/terraflux/releases/latest) · [Documentation](docs/README.md) · [Changelog](CHANGELOG.md)

*Every season leaves a mark.*

TerraFlux brings a dynamic, interconnected four-season physics simulation to Minecraft's
Overworld using a strict Vanilla+ aesthetic. Instead of isolated seasonal effects, six
coupled systems — temperature, wind, layer physics, thermal shadows, hydrology, and
ecology — drive a living yearly cycle where every action has consequences:

- **Autumn:** Higher elevations cool first, rolling autumn colors down mountainsides.
  Deciduous trees shed into bare winter trunks while evergreens stay green. Wind piles
  fallen leaves behind walls deep enough to cushion a roof jump.
- **Winter:** Crops stop growing. Snow stacks past 8 layers (up to 24), drifts with the
  wind, collapses unsupported wooden flat roofs at 8 layers, and slides off steep stair
  roofs. Lakes freeze from the shore in (`thin_ice` cracks when sprinting, `thick_ice`
  turns rivers into boat highways). Mountain slopes trigger budgeted avalanches when a
  snow pile exceeds its downhill neighbor by 2 layers — unless standing tree trunks stop them.
- **Spring:** Angled sunlight melts exposed snow first, preserving crisp building and
  pillar shadows. Melted snow becomes volumetric meltwater that pools into avalanche ponds
  and floods low-lying river farms. Deciduous forests regrow their leaves from the valley up.
- **Summer:** Shallow ponds dry up while deep avalanche ponds survive. Dry grass turns
  yellow outside watered margins, lightning sparks wind-driven wildfires stopped by water,
  and burned `charred_ground` rapidly regenerates a new forest by autumn.

## Downloads and release status

The current release is **0.1.0-alpha.2** (Visual & Simulation Polish Alpha), built by the
[GitHub release workflow](.github/workflows/release.yml). Verify downloads against the
release's `SHA256SUMS.txt`.

| Minecraft | Loader | Filename | Java | Status |
|---|---|---|---|---|
| 1.21.1 | Fabric | `terraflux-0.1.0-alpha.2+mc1.21.1.jar` | 21+ | Alpha |
| 1.21.1 | NeoForge | *(planned — Phase 6)* | 21+ | Planned |
| 1.21.x / 26.x | Fabric & NeoForge | *(planned — Phase 6)* | 21+ / 25+ | Planned |

See the [0.1.0-alpha.2 release notes](docs/releases/0.1.0-alpha.2.md) for current scope,
verification status, and playtest instructions.

## Start playing

1. Follow the [installation guide](docs/players/INSTALLATION.md) for **Minecraft 1.21.1**
   and **Fabric** (requires Fabric Loader `>=0.16.0` and Fabric API). Install TerraFlux on
   both the server and every client in multiplayer.
2. Back up existing saves before testing an Alpha build.
3. Read the [short player guide](docs/players/PLAYER_GUIDE.md) for survival tips,
   commands (`/terraflux status`, `/terraflux temp`, `/terraflux inspect`, `/terraflux season set`),
   and configuration options in `config/terraflux.json`.

## Compatibility and feedback

- **Target:** Minecraft `1.21.1` on **Fabric** (Java `21+`).
- **Rendering:** Built on standard `BlockColor` + registered `ColorResolver` and vanilla
  tinted block models for **Sodium / Lithium / Iris** compatibility (in-game runtime
  playtesting with shaders is still open for `0.1.0-alpha.1`).
- See [Mod compatibility and known limits](docs/technical/MOD_COMPATIBILITY.md).
- Report bugs through the [issue tracker](https://github.com/Auda29/terraflux/issues/new/choose)
  with exact versions, reproduction steps, and `logs/latest.log`.

## Inspirations and credits

TerraFlux is inspired by the concept animation *"I added seasons to Minecraft"* shared by
[@mynekraft01](https://www.instagram.com/reel/DhLIueRyz5T/).
See [CREDITS.md](CREDITS.md) for full references and rights notice.

## Development and publication

- [Documentation index](docs/README.md)
- [Master architecture plan](docs/PLAN.md)
- [Current status and roadmap](docs/project/CURRENT_STATUS_AND_ROADMAP.md)
- [Release CI workflow](docs/releases/RELEASE_CI.md)
- [Platform publication setup (Modrinth & CurseForge)](docs/technical/PLATFORM_PUBLICATION.md)

## License and modpacks

TerraFlux is licensed under the [MIT License](LICENSE). You may use, modify, and
redistribute the project — including in modpacks — while retaining the copyright and
license notice.

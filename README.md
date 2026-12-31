# TerraFlux

[Website (DE)](https://auda29.github.io/terraflux/) · [Website (EN)](https://auda29.github.io/terraflux/en.html) · [Technik-Wiki (DE)](https://auda29.github.io/terraflux/wiki.html) · [Technical Wiki (EN)](https://auda29.github.io/terraflux/wiki-en.html) · [Download Beta 2](https://github.com/Auda29/terraflux/releases/tag/v0.1.0-beta.2) · [All releases](https://github.com/Auda29/terraflux/releases) · [Documentation](docs/README.md) · [Changelog](CHANGELOG.md)

*Every season leaves a mark.*

TerraFlux links the seasons in Minecraft’s Overworld. A drift that slides down a
mountainside in winter can feed a pond in spring and slow a wildfire in summer.

- **Autumn** cools the mountains first. Wind carries falling leaves from deciduous
  trees and piles them against walls. Deep piles cushion falls.
- **Winter** slows farming as frost pauses crop growth and lakes freeze.
  Sprinting breaks thin ice immediately. Leather armor protects against
  blizzard frost and extra exhaustion.
  Unsupported flat wooden roofs can collapse under eight snow layers. On slopes,
  16 layers can slide spontaneously. A snowball can trigger a slide from four
  layers. Trunks can block the path. Player-built full snow blocks are protected.
- **Spring** thaws sunny slopes first. Runoff collects as tracked vanilla
  `minecraft:water` sources in enclosed basins and can flood low banks along rivers
  and other connected bodies of water. Crops can wash away. Old
  `terraflux:meltwater` blocks gradually disappear.
- **Summer** dries shallow pools faster than deep ones. Lightning during dry
  thunderstorms can start wind-driven wildfires. Rain and damp banks limit spread,
  and scorched soil can support new saplings.

## Downloads and release status

**0.1.0-beta.2** targets Minecraft Java 1.21.1 on Fabric with Java 21+.
[Get the release](https://github.com/Auda29/terraflux/releases/tag/v0.1.0-beta.2)
and check `terraflux-0.1.0-beta.2+mc1.21.1.jar` against `SHA256SUMS.txt`.
Verified across three live Dedicated Server and Multiplayer Client playtest
cycles with Lithium 0.15.4, Sodium 0.8.13 and Iris 1.8.14-beta.1 without shaders.
A separate gallery run used **Complementary Reimagined r5.3 HIGH** on an
NVIDIA Tesla T4. External shader packs can override blizzard fog. Frost
damage, snow particles and the action bar warning (when enabled) remain active.
Other shader packs, continuous 48-day survival runs and sustained high
player counts remain untested. See the [release notes](docs/releases/0.1.0-beta.2.md).

## Start playing

1. Follow the [installation guide](docs/players/INSTALLATION.md) for **Minecraft 1.21.1**
   and **Fabric** (requires Fabric Loader `>=0.16.0` and Fabric API). Install TerraFlux on
   both the server and every client in multiplayer.
2. Back up existing saves before upgrading to a Beta build.
3. Run `/terraflux help` for survival tips or open the [player guide](docs/players/PLAYER_GUIDE.md).
   Use `/terraflux` or `/terraflux status` for the calendar, wind and local
   climate band. Try `/terraflux temp` and `/terraflux inspect` in the Overworld.
4. Operators (level 2) can apply edits to `config/terraflux.json`
   with `/terraflux reload` and change seasons with `/terraflux season set winter`.
   Unknown or duplicate keys cause a reload to fail. Valid read-only settings
   still take effect.

## Compatibility and feedback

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

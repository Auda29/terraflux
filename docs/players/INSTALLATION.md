# Installation and dependencies

## Requirements (0.1.0-alpha.5)

| Target | Required versions |
|---|---|
| Minecraft | Java Edition `1.21.1` |
| Java | Java `21+` |
| Mod Loader | Fabric Loader `>= 0.16.0` (build uses `0.20.1`) |
| Required Dependency | **Fabric API** for `1.21.1` (build uses `0.116.19+1.21.1`) |

## Singleplayer & Multiplayer

1. Install **Fabric Loader** for Minecraft `1.21.1`.
2. Download **Fabric API** (`1.21.1`) and [`terraflux-0.1.0-alpha.5+mc1.21.1.jar`](https://github.com/Auda29/terraflux/releases/tag/v0.1.0-alpha.5).
3. Save `SHA256SUMS.txt` from the same release beside the JAR. Run the following in that directory to verify it.
   ```bash
   sha256sum -c SHA256SUMS.txt
   ```
4. Place both JAR files into your `.minecraft/mods` folder.
5. **Multiplayer:** Install TerraFlux and Fabric API on **both the server and every player client** (TerraFlux registers custom simulation blocks and syncs climate/wind state to clients).
6. Back up existing worlds and `config/terraflux.json` before testing. Remove older TerraFlux JARs from the mods folder.
7. Run `/terraflux help` in the Overworld. If you are upgrading, check your saved `altitudeLapseRate`. Existing values are preserved. Set it to `0.010` to use the Alpha 4 default.

## Reporting a problem

When opening an issue on GitHub:
- Include the exact TerraFlux JAR filename, Minecraft/Fabric Loader/Fabric API/Java versions, and relevant performance/shader mods (Sodium, Lithium, Iris).
- Paste the output of `/terraflux status`, `/terraflux temp`, and `/terraflux inspect`.
- Attach `logs/latest.log` (and `crash-reports/crash-*.txt` if present) after removing any private paths, server IPs, or tokens.

# Installation and dependencies

## Requirements (0.1.0-alpha.1)

| Target | Required versions |
|---|---|
| Minecraft | Java Edition `1.21.1` |
| Java | Java `21+` |
| Mod Loader | Fabric Loader `>= 0.16.0` (tested with `0.20.1`) |
| Required Dependency | **Fabric API** for `1.21.1` (tested with `0.116.19+1.21.1`) |

## Singleplayer & Multiplayer

1. Install **Fabric Loader** for Minecraft `1.21.1`.
2. Download **Fabric API** (`1.21.1`) and `terraflux-0.1.0-alpha.1+mc1.21.1.jar`.
3. Optionally verify the SHA-256 hash against the release's `SHA256SUMS.txt`:
   ```bash
   sha256sum -c SHA256SUMS.txt
   ```
4. Place both JAR files into your `.minecraft/mods` folder.
5. **Multiplayer:** Install TerraFlux and Fabric API on **both the server and every player client** (TerraFlux registers custom simulation blocks and syncs climate/wind state to clients).
6. Back up existing worlds before testing an Alpha release.

## Reporting a problem

When opening an issue on GitHub:
- Include the exact TerraFlux JAR filename, Minecraft/Fabric Loader/Fabric API/Java versions, and relevant performance/shader mods (Sodium, Lithium, Iris).
- Paste the output of `/terraflux status`, `/terraflux temp`, and `/terraflux inspect`.
- Attach `logs/latest.log` (and `crash-reports/crash-*.txt` if present) after removing any private paths, server IPs, or tokens.

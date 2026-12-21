# Platform Publication (Modrinth & CurseForge)

TerraFlux never builds separate binaries for Modrinth or CurseForge:
`.github/workflows/publish-platforms.yml` always downloads the exact verified JAR and
`SHA256SUMS.txt` from an existing GitHub Release and checks the SHA-256 checksum before
uploading.

## Required Repository Configuration

Before running `publish-platforms.yml` with `publish: true`:

1. Create the **TerraFlux** projects on Modrinth and CurseForge (check slug availability first).
2. Add GitHub **Repository Variables**:
   - `MODRINTH_PROJECT_ID`
   - `CURSEFORGE_PROJECT_ID`
3. Add GitHub **Repository Secrets**:
   - `MODRINTH_TOKEN`
   - `CURSEFORGE_TOKEN`
4. Run **Actions → Plan or publish platform versions** first with `publish: false` to verify
   the plan, then re-run with `publish: true` (or flip `publish: true` in `release.yml`
   once ready for automated tag publishing).

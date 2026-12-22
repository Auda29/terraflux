# Platform Publication (Modrinth & CurseForge)

Both platforms use the same JAR from GitHub Releases. The platform workflow
verifies the file against `SHA256SUMS.txt` and checks that its digest matches
the one recorded in the publication plan.

## Required Repository Configuration

Configure at least one platform before running `publish-platforms.yml` with `publish: true`. Each selected platform needs both its project ID and its token.

1. Create the **TerraFlux** project on each selected platform (check slug availability first).
2. Add GitHub **Repository Variables**:
   - `MODRINTH_PROJECT_ID`
   - `CURSEFORGE_PROJECT_ID`
3. Add GitHub **Repository Secrets**:
   - `MODRINTH_TOKEN`
   - `CURSEFORGE_TOKEN`
4. Run **Actions → Plan or publish platform versions** first with `publish: false` to verify
   the plan, then re-run with `publish: true`.

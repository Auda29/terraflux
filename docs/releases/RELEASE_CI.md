# Release CI and Local Checks

TerraFlux uses three GitHub Actions workflows modeled on a verify-before-publish pipeline:

1. **`.github/workflows/build.yml`** (Push & PR):
   - Builds with Temurin Java 21 via `./gradlew --no-daemon build`.
   - Produces `dist/terraflux-<version>+mc1.21.1.jar` and `dist/SHA256SUMS.txt`.
2. **`.github/workflows/release.yml`** (Tag `v[0-9]*` or manual dry-run):
   - Validates the semver/prerelease tag, runs full `./gradlew --no-daemon build`, generates
     `SHA256SUMS.txt`, and publishes a GitHub Release using `docs/releases/<version>.md`
     (auto-marking `-alpha` / `-beta` tags as prereleases).
   - Calls `publish-platforms.yml` in `plan` (dry-run) mode by default until platform
     projects and tokens are approved.
3. **`.github/workflows/publish-platforms.yml`** (Manual or workflow-call):
   - Downloads the exact already-published GitHub Release JARs and verifies `SHA256SUMS.txt`
     before uploading anything to Modrinth or CurseForge.

## Local Verification Commands
```bash
./gradlew --no-daemon build
git diff --check
```

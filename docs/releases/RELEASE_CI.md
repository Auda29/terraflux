# Release CI and Local Checks

TerraFlux uses three GitHub Actions workflows modeled on a verify-before-publish pipeline:

1. **`.github/workflows/build.yml`** (Push & PR):
   - Builds with Temurin Java 21 via `./gradlew --no-daemon build`.
   - Produces `dist/terraflux-<version>+mc1.21.1.jar` and `dist/SHA256SUMS.txt`.
2. **`.github/workflows/release.yml`** (Tag `v[0-9]*` or manual dry-run):
   - A read-only job validates the release tag and Minecraft version, runs
     `./gradlew --no-daemon build` and stages the JAR with `SHA256SUMS.txt`.
     Tag pushes must match `mod_version`. Manual runs stop after artifact upload.
   - On tag pushes, a separate job with write access verifies the downloaded
     artifact and creates a GitHub Release using `docs/releases/<version>.md`
     when available. Hyphenated versions become prereleases.
   - The local platform workflow then runs with `publish: false`.
3. **`.github/workflows/publish-platforms.yml`** (Manual or workflow-call):
   - The plan verifies the published JAR and exports its SHA-256 digest.
     Uploads require a matching digest and a complete project ID and token pair
     for at least one platform. Alpha builds use the alpha channel. Other
     prereleases, including release candidates, use beta.

## Local Verification Commands
```bash
./gradlew --no-daemon build
git diff --check
```

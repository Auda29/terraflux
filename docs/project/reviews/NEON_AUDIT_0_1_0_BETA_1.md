# Neon-Audit Tracking — TerraFlux `0.1.0-beta.1` (3-Round Closed Loop)

> Closed-loop 4-criteria evaluation and improvement log (`neon-audit` + `neon-orchestrator` + live Google Colab NVIDIA T4 In-Game Reviews).

## Scoreboard Progress (Final — 3 Rounds Completed)

| Criterion | Baseline R0 (`f1cfb45`) | Round 1 (`1ae0bbcb`) | Round 2 (`648a5af5`) | Round 3 (`d055ae95`) | Total Delta (R0 → R3) |
| :--- | ---: | ---: | ---: | ---: | ---: |
| **Visuals & Aesthetics** | `8.3` | `8.8` | `8.9` | **`9.1`** | **`+0.8`** |
| **Gameplay & Features** | `8.4` | `8.6` | `9.1` | **`9.2`** | **`+0.8`** |
| **Tech & Safety** | `8.5` | `8.8` | `9.0` | **`9.1`** | **`+0.6`** |
| **Public Presence & UX** | `8.4` | `8.3` | `8.9` | **`9.1`** | **`+0.7`** |
| **Overall (Average)** | **`8.4`** | **`8.6`** | **`9.0`** | **`9.1`** | **`+0.7`** |

### Final Disposition & Stop Rule (Round 3 Completed)
- **Open Bugs:** `0 P0 · 0 P1 · 1 P2 (externally bounded: B-01) · 0 P3`
- **Verified Fixed (9/9 actionable bugs):** `B-02` (R1), `B-03`, `B-04`, `B-05`, `B-06` (`P1`), `B-07`, `B-08` (R2), `B-09`, `B-10`, plus `release.yml` docs check & `/terraflux help` spring note (R3).
- **Mitigated (externally bounded):** `B-01` (`P2`) — external shaderpack fog override under Iris + Complementary Reimagined r5.3 HIGH; mitigated via shader-independent blizzard actionbar warning, amplified close-range wind-driven snow streaks, unchanged server frost damage, and explicit Wiki + `MOD_COMPATIBILITY.md` workaround.
- **Verified Local Checkpoint (`0.1.0-beta.1` base `f1cfb45`, uncommitted):**
  - JAR: `build/libs/terraflux-0.1.0-beta.1.jar` (`SHA-256: d055ae95075f76859786b4cb5b811f18e7b09231f01e19396afe9695d8fb8373`, `0` GameTest classes)
  - Automated Checks: `83/83` JUnit tests, `16/16` Fabric GameTests, `python3 .github/scripts/check_docs.py` (`4` pages, `128` local refs, `36` anchors, `0` landing `<code>` tags), `64/64` EN/DE lang parity, `0` `@Redirect`/`@Overwrite`, pure-Java `dev.terraflux.core.*`, `0` Gradle daemons.
  - Cold-Eye Reports (live NVIDIA Tesla T4 on Colab):
    - R0: `build/reports/neon-audit-r0/AUDIT_REPORT.md`
    - R1: `build/reports/neon-audit-r1/AUDIT_REPORT.md` (`120` screenshots)
    - R2: `build/reports/neon-audit-r2/AUDIT_REPORT.md`
    - R3: `build/reports/neon-audit-r3/AUDIT_REPORT.md` (`18` screenshots)
- **Bucket C (Deliberately Parked / Future Beta/0.2.0):**
  - Continuous 48-day human blind survival playtest & multi-player concurrency stress benchmarking.
  - Testing additional external shader packs beyond Complementary Reimagined r5.3 HIGH (and optional subtle HUD danger indicator).
  - Minor polish noted in R3 (`command.terraflux.help.spring` DE `"Zellen"` vs `"Äcker"`, automated integration test for mid-year reload + next season change, Wiki shader before/after comparison shots).

---

## Round 3 — Phase 2 Triage & Buckets (from R2 `9.0/10`, `0 P0 / 0 P1 / 1 P2 / 2 P3`)

### Finding Triage
- **Verified Fixed in R2:** `B-06` (`P1`), `B-07` (`P2`), `B-08` (`P2`), `B-03` (`P2`), `B-04` (`P3`), `B-05` (`P3`).
- **Confirmed (`B-09`, `P3`):** `actionbar.terraflux.hint.roof(.one)` clips at `640×480` GUI scale 2 (`320` GUI px).
- **Confirmed (`B-10`, `P3`):** `/terraflux reload` changing `seasonLengthDays` triggers a redundant mid-season actionbar (`Spring begins — Day 7`) overlapping chat instead of reporting the recalculated season & day directly in chat.
- **Confirmed (CI Process Gap):** `.github/workflows/release.yml` omits `python3 .github/scripts/check_docs.py` before packaging.
- **Externally Bounded (`B-01`, `P2`, mitigated):** External shader fog calculation; add explicit player tip in Wiki & Compatibility docs.

### Round 3 Execution Buckets (Final Polish Round)
- **Bucket A (All remaining actionable findings):**
  1. `B-09` (`P3`): Shorten EN/DE `actionbar.terraflux.hint.roof(.one)` (and verify ALL `actionbar.terraflux.*` strings) to fit comfortably inside `320` Minecraft default-font GUI pixels (`640×480` GUI 2).
  2. `B-10` (`P3`): Report the exact recalculated season & day directly in `command.terraflux.reload.calendar` and sync `lastAnnouncedSeason` silently on reload (`TerraFluxMod.syncAnnouncedSeason`) so no redundant/overlapping mid-season actionbar fires.
  3. Release CI parity: Add `python3 .github/scripts/check_docs.py` to `.github/workflows/release.yml`.
  4. Small UX polish: Mention the 32-cell basin limit in `command.terraflux.help.spring` (EN/DE) and add the shader-fog toggle tip to `wiki.html`, `wiki-en.html`, and `MOD_COMPATIBILITY.md`.
- **Bucket C (Parked):** External shader fog parity (`B-01`), multi-player stress & 48-day human survival run.

---

## Round 2 — Phase 2 Triage & Buckets (from R1 `8.6/10`, `0 P0 / 1 P1 / 4 P2 / 2 P3`)

### Finding Triage
- **Verified Fixed in R1:** `B-02` (`P2`) — `1,472/1,472` fresh `CHARRED_GROUND` survived jump + restart; old burn recovered in autumn.
- **Confirmed (`B-06`, `P1`):** `SurvivalNotices` / `RoofPhysics` hardcodes `"3 blocks"` in `actionbar.terraflux.hint.roof` even when `roofSupportRadius=1`, leading to a reproduced roof collapse.
- **Confirmed (`B-07`, `P2`):** `SurvivalNotices.tick` `nextChange` cooldown leaves stale `"Sheltered from the blizzard"` on screen while a player re-enters active frost damage.
- **Confirmed (`B-08`, `P2`):** `seasonAnnouncementEnabled=false` silently suppresses survival warnings/hints, contradicting Wiki's calendar-only description.
- **Confirmed (`B-01`, `P2`, mitigated):** Actionbar works under Complementary HIGH, but visual blizzard intensity can be strengthened with closer wind-driven snowfall bursts that remain visible regardless of shader fog overrides.
- **Confirmed (`B-03`, `P2`; `B-04`, `P3`; `B-05`, `P3`):** 32-cell basin limit, sneak-landing priority, and unified GPU/shader compatibility matrix across `MOD_COMPATIBILITY.md`, `wiki.html`, `wiki-en.html`, `PLAYER_GUIDE.md`.

### Round 2 Execution Buckets
- **Bucket A (Mandatory `P1` + `P2`/`P3` Fixes):**
  1. `B-06` (`P1`): Parameterize `actionbar.terraflux.hint.roof` with live `config.roofSupportRadius` (proper singular `1 block` vs plural `%s blocks` + cardinal axes N/S/E/W).
  2. `B-07` (`P2`): Immediately override stale sheltered notice when re-entering exposed blizzard danger (`exposed && !warned` bypasses shelter cooldown while still respecting season-announcement priority); add deterministic unit tests.
  3. `B-08` (`P2`): Add independent `survivalHintsEnabled` (default `true`) config toggle so `seasonAnnouncementEnabled` controls only season changes while `survivalHintsEnabled` controls blizzard exposure/shelter warnings and one-time roof/ice hints.
  4. `B-03`/`B-04`/`B-05`: Document 32-cell basin limit (8×4 vs 33 example), sneak-landing priority, `survivalHintsEnabled`, and unified T4 + Complementary HIGH + B-01 shader-fog caveat across `wiki.html`, `wiki-en.html`, `PLAYER_GUIDE.md`, and `MOD_COMPATIBILITY.md`.
- **Bucket B (High-ROI Score Levers):**
  5. `B-01` Visuals Lever: Enhance close-range wind-driven blizzard snow streaks in `ClientClimateState.tickBlizzard` so exposed blizzards remain unmistakably intense even when external shaderpacks override fog distance.
  6. Gameplay/UX Lever: Clarify active blizzard protection reason (`sheltered` / `leather` / `warm`) in `/terraflux inspect`, plus reload calendar-shift note when `seasonLengthDays` changes.
  7. Tech/CI Lever: Add mandatory `./gradlew --no-daemon runGametest` to `.github/workflows/build.yml` and `release.yml`, plus automated `docs/` link/anchor/landing-purity check in `build.yml`.

---

## Round 1 — Phase 2 Triage & Buckets (from R0 `8.4/10`, `0 P0 / 0 P1 / 3 P2 / 2 P3`)

### Finding Triage
- **Confirmed (`B-01`, `P2`):** `FogRendererMixin.java` vs. Iris + Complementary Reimagined r5.3 HIGH — shader overrides vanilla fog distance (`on22.png`), leaving 36-block markers visible at Blizzard `1.00` while frost still hurts.
- **Confirmed (`B-02`, `P2`):** `WinterSimulation.java:202` + `ChunkClimateData.java:20` — chunk catch-up converts `1,472/1,472` freshly placed `CHARRED_GROUND` directly to `GRASS_BLOCK` after a season/time jump, skipping sapling regrowth.
- **Confirmed (`B-03`, `P2`):** `HydrologyScheduler.java:215–232` — 32-cell enclosed basin cap is safe and deliberate, but undocumented in Wiki/Player Guide and invisible in `/terraflux inspect`.
- **Confirmed (`B-04`, `P3`):** `IceLoadRule.java:8` — sneaking takes deliberate priority over fall impact (`IceLoadRuleTest.java:11`), but docs omit the "without sneaking" qualification.
- **Confirmed (`B-05`, `P3`):** `docs/technical/MOD_COMPATIBILITY.md:17–21` — still claims GPU & shaders are completely untested, out of sync with `README.md` and `wiki.html`/`wiki-en.html`.

### Execution Buckets
- **Round 1 — Bucket A/B (Visuals + Gameplay + Tech Core Levers):**
  1. **Shader-independent Blizzard Warning & First-Encounter Survival Hints (`B-01`, Visuals Lever #1, Gameplay Lever #1):** Localized actionbar warning on entering exposed blizzard (`Blizzard — seek shelter or wear leather armor` / `Schneesturm — such Deckung oder trag Lederrüstung`) + shelter transition notice, plus non-spammy one-time-per-session actionbar hints on first roof creak and first thin-ice crack (respecting `seasonAnnouncementEnabled`).
  2. **Cohesive 3-Stage Translucent `thin_ice` Textures & Escalated Stage-2 Subtitle (Visuals Lever #2):** Custom 16×16 translucent RGBA `thin_ice_1.png` and `thin_ice_2.png` extending `thin_ice.png` with high-contrast darker fracture cores & branching cracks (readable both without shaders and under Complementary HIGH without opacity pop) + distinct stage-2 sound/subtitle (`block.thin_ice.fracture`: `"Thin ice about to break"` / `"Dünnes Eis bricht gleich"`).
  3. **Protect Fresh `CHARRED_GROUND` from Retroactive Catch-Up (`B-02`, Tech Lever #1):** Never wipe `CHARRED_GROUND` during Summer catch-up or in chunks where charred ground was freshly created; add deterministic permanent Fabric GameTest reproducing B-02.
- **Round 2 — Planned Bucket A/B (Tech CI + Inspect Clarity + Public/Docs B-03/B-04/B-05):**
  - Mandatory `runGametest` in CI/release workflows + automated docs link/anchor/DE-EN check.
  - Enhanced `/terraflux inspect` (active frost protection cause + hollow basin cell info) + calendar-shift note on `seasonLengthDays` reload.
  - `B-03`, `B-04`, `B-05` fixes + No-Shader vs. Complementary-HIGH visual comparison in Wiki/Mod Compatibility.
- **Bucket C (Deliberately Parked):**
  - Unattended 48-day human blind survival run; high-concurrency multi-player server stress; physical speaker audio evaluation.

# Cold-Eyes 5-Säulen-Review — TerraFlux `0.1.0-alpha.3` (Runde 2)

- **Prüfstand:** `v0.1.0-alpha.3` (Commit `358ae95`)
- **Methodik:** 10 frische, streng lesende Cold-Eyes-Subagents — **1 Subagent je Säule × 2 Modelle** (`5 × gpt-6.3-astra` auf `high` + `5 × gemini-4-neon` auf `high`), ohne Kenntnis der Alpha-2-Scores.
- **Vergleichsbasis:** [COLD_EYES_0_1_0_ALPHA_2.md](./COLD_EYES_0_1_0_ALPHA_2.md)

---

## Scoreboard (`0.1.0-alpha.2` → `0.1.0-alpha.3`)

| Kriterium | Astra `alpha.2` | Astra `alpha.3` | Neon `alpha.2` | Neon `alpha.3` | Funde `alpha.3` (Astra / Neon) |
|---|---:|---:|---:|---:|---|
| **1. Visuelles / Optik** | 7.6 | **7.1** (`-0.5`) | 6.4 | **6.8** (`+0.4`) | `0B · 2M · 8m · 4N` / `0B · 5M · 7m · 5N` |
| **2. Gameplay & Features** | 5.8 | **6.7** (`+0.9`) | 5.8 | **7.2** (`+1.4`) | `0B · 4M · 9m · 2N` / `0B · 5M · 6m · 3N` |
| **3. Technik & Safety** | 6.6 | **7.6** (`+1.0`) | 7.2 | **8.4** (`+1.2`) | `0B · 2M · 8m · 2N` / `0B · 2M · 5m · 2N` |
| **4. Öffentliches Auftreten & UX** | 6.3 | **8.3** (`+2.0`) | 6.2 | **8.2** (`+2.0`) | `0B · 1M · 8m · 2N` / `0B · 2M · 7m · 4N` |
| **5. Spieltest & Authentizität** | 5.8 | **6.6** (`+0.8`) | 6.4 | **5.6** (`-0.8`) | `0B · 3M · 7m · 2N` / `2B · 4M · 4m · 2N` |
| **Gesamtschnitt** | **6.4** | **7.3 / 10** (`+0.9`) | **6.4** | **7.2 / 10** (`+0.8`) | **2 Blocker gesamt** (`0B·12M·40m·12N` / `2B·18M·29m·16N`) |

---

## Konsolidierte Top-Funde für `0.1.0-alpha.4`

### 1. Gameplay-Kreislauf & Spieltest (`P2` + `P5`)
- **[Blocker B1] Natürliche Sommer-Blitz-Waldbrände durch `rainedOn` blockiert (`Neon P5 B1`, `Astra P2 M2`, `Astra P5 M1`, `Neon P2 M5`):** Vanilla spawnt Blitze nur bei Gewitter mit Regen → `WildfireScheduler.rainedOn` blockiert `lightning()` und löscht Blitzfeuer nach 8 Ticks. Zudem fehlt Akazien-Regeneration in Savannen und Bergab-Ausbreitung über Vegetation.
- **[Blocker B2] Geschlossene Mehrzellen-Becken bleiben trocken (`Neon P5 B2`, `Astra P2 M1`, `Astra P5 M2`):** `solidSides == 4` erlaubt nur 1×1-Löcher; 2×2-Senken können keine erste Wasserquelle bilden. Gleichzeitig löst ein künstliches 2×2-Bewässerungsbecken mit 4 Quellen bereits Fluss-Hochwasser aus (`Astra P2 m8`, `P4 m7`).
- **`PrecipitationMixin` stapelt 9. Lage auf `SNOW[8]` (`Neon P2 M1`):** Bricht das 8-Lagen-Terrain-Cap und versteinert 24-Lagen-Säulen dauerhaft (4. Blockebene außerhalb `SnowColumns.fromTop`).
- **Destruktive FIFO-Eviction an globalen Caps (`Astra P2 M4`, `Astra P3 M1`, `Neon P2 M3`):** Überschreiten von `DormantFoliageData`/`SnowpackData`/`MeltwaterData` verdrängt lebende Weltblöcke → auf Fail-Closed umstellen.
- **Kühle-Biom-Verdunstung, Drift-Grasmauern & gefrorenes Schmelzwasser (`Neon P2 M2/M4/N2/N3`, `Astra P2 M3`):** Schmelzwasser verdunstet unter `0.95` nie; Grashalme/Blumen zählen als Winddrift-Mauern; Abbau von gefrorenem Schmelzwasser ohne Silk Touch löscht den Tracking-Eintrag; Zäune/Mauern gelten nicht als Dachstützen.
- **Saison- & Höhen-Feintuning (`Neon P5 M1–M4`, `Neon P2 N1`):** `altitudeLapseRate` zu steil für `windswept_forest` Y=110 (43 Frosttage, Hochsommerschnee); Herbstfarben/Laubfall zu spät an Tag 1–4; Winter-Grünwerden schon ab Wintertag 8 (`0.90`); Lawinen stoppen hart am Hangfuß (`drop == 0`) und an Grashalmen; tropische Dschungel frieren im Winterregen ein.

### 2. Visuelles & Optik (`P1`)
- **Fallendes Herbstlaub als farbiger Redstone-Staub (`Astra P1 M1`, `Neon P1 M3`):** `DustParticleOptions` besitzt keine Blatt-Schwerkraft und ignoriert Wind → eigenen `terraflux:falling_leaf`-Partikel mit Schwerkraft, Wind-Drift & Sprite (und `ParticleTypes.CHERRY_LEAVES` für Kirschen) implementieren.
- **Schwebender Schnee auf aufrechten Treppen (`Astra P1 M2`, `Neon P1 M1`):** Flache 16×16-Schneeschicht schwebt 8 px über der unteren Treppenstufe → Sonder-Support in `RoofPhysics.supportsSnow` entfernen, sodass steile Treppendächer schneefrei bleiben.
- **Blizzard-Nebel-Flackern an Laternen & Glasdach-Whiteout (`Neon P1 M2`):** `HeatModel.thermalBonus` aus `tickBlizzard` entfernen und `MOTION_BLOCKING`-Dachprüfung gegen Indoor-Whiteout unter Glas ergänzen.
- **ARGB-Alpha-Kontrakt & Kleinteile (`Neon P1 M4/N2/N3/N5`):** `0xFF000000` Alpha in `FoliageColorModel.blend` & `TerraFluxClient` bewahren; `Blocks.VINE` registrieren; Kanten von `leaf_pile.png` glätten; leeres Verzeichnis `assets/minecraft/models/block/` entfernen; Biom-Niederschlags-Check pro Schneeflocken-Spawnpunkt.

### 3. Technik, Safety & CI (`P3`)
- **Config-Safety (`Astra P4 M1`, `Astra P3 M2/m3/m4`, `Neon P3 m1`):** Unbekannte JSON-Schlüssel & Duplikate beim Parsen ablehnen; valide Read-Only-Configs beim Start/Reload anwenden; `Files.createTempFile` nutzen.
- **Laufzeit-Safety (`Astra P3 m2`, `Neon P3 m2/m3/N2`):** `/tick freeze`-Check (`server.tickRateManager().runsNormally()`), `ClientClimateState` Payload-Sanitization + `volatile syncedConfig`, `TerraFluxWorldData` NBT-Normalisierung, `LocalClimate.loaded` in `/terraflux` & `/terraflux temp`.
- **CI Supply-Chain (`Neon P3 M1/M2/m4/m5`, `Astra P3 m5/m6/m7`):** Alle Actions auf volle Commit-SHAs pinnen; `release.yml` in Read-Only-Build + `contents: write`-Publish trennen mit `MC_VER`-Validierung, `env:`-Übergabe, `set -euo pipefail`, `persist-credentials: false`; `publish-platforms.yml` mit Digest-Bindung zwischen `plan` und `upload`, `-rc` als `beta`, `timeout-minutes` & Secret-Preflight.

### 4. Öffentliches Auftreten & UX (`P4`)
- **Commands (`Astra P4 m2–m5`, `Neon P4 m1–m3`, `Neon P5 m4`):** `greedyString()` für `/terraflux season set frühling`, Klimaband in `/terraflux` (`Dürre` nur im Sommer), `/terraflux help`, zweizeiliges `/terraflux inspect`, konsistentes `[TerraFlux]`-Präfix.
- **Website & Doku (`Neon P4 M2/m4–m7/N1/N2/N4`, `Astra P4 m1/m6–m8`):** `44 px` mobile Tap-Targets in `site.css`, `lang`-Attribute & `aria-hidden` auf Pfeilen, `og:image:alt`/`og:locale`, präzise Aussagen zu Schatten/Gewässern/Core-Mappings, einfache `LICENSE` im JAR, korrigierte Daten in `CHANGELOG.md` & `0.1.0-alpha.3.md`, neue Release-Notes `0.1.0-alpha.4.md`.

# Cold-Eyes 5-Säulen-Review — TerraFlux `0.1.0-alpha.2`

- **Prüfstand:** `v0.1.0-alpha.2` (Commit `38d3a50`)
- **Methodik:** 10 unabhängige, streng lesende Cold-Eyes-Subagents — **1 Subagent je Säule × 2 Modelle** (`5 × gpt-6.3-astra` auf `high` + `5 × gemini-4-neon` auf `high`).
- **Zweck:** Ehrliche Baseline vor der Umsetzung von `0.1.0-alpha.3` und Vorher/Nachher-Vergleich.

---

## Scoreboard

| Kriterium | Astra `0.1.0-alpha.2` | Neon `0.1.0-alpha.2` | Funde `0.1.0-alpha.2` (Astra / Neon) |
|---|---:|---:|---|
| **1. Visuelles / Optik** | **7.6** | **6.4** | `0B · 1M · 10m · 3N` / `0B · 6M · 6m · 3N` |
| **2. Gameplay & Features** | **5.8** | **5.8** | `0B · 10M · 12m · 0N` / `3B · 5M · 5m · 3N` |
| **3. Technik & Safety** | **6.6** | **7.2** | `0B · 5M · 10m · 2N` / `0B · 4M · 7m · 4N` |
| **4. Öffentliches Auftreten & UX** | **6.3** | **6.2** | `0B · 5M · 13m · 4N` / `0B · 8M · 6m · 3N` |
| **5. Spieltest & Authentizität (Extra)** | **5.8** | **6.4** | `0B · 8M · 9m · 2N` / `0B · 4M · 5m · 3N` |
| **Gesamtschnitt** | **6.4 / 10** | **6.4 / 10** | **3 Blocker gesamt** (`0B·29M·54m·11N` / `3B·27M·29m·16N`) |

---

## Konsolidierte Befunde nach Säule

### Säule 1 — Visuelles / Optik (`Astra 7.6` · `Neon 6.4`)
- **Schwebender Schnee über unteren Holz-Slabs (`Astra M1`, `Neon P5 m5`):** `SnowLayerMixin` / `RoofPhysics.supportsSnow` erlaubt Schnee auf unteren Slabs, Vanilla rendert `Blocks.SNOW` jedoch erst am oberen Blockanfang (8 px Luftspalt).
- **Vor-gefärbte Blätter im Herbst (`Neon M1`, `Astra m4`):** `azalea_leaves`, `flowering_azalea_leaves` und `cherry_leaves` haben bereits grüne/rosa Basistexturen und werden durch multiplikatives Herbst-Tinting matschig braun/dunkel.
- **Herbstlaub-Partikel falsch gefärbt (`Neon M2`, `Astra m5`):** `ParticleTypes.FALLING_DUST` ruft die 3-Arg-`BlockColors.getColor` mit `null` Pos/View auf → abfallende Herbstblätter erscheinen sommergrün oder weiß.
- **Blizzard-Nebel-Qualität (`Neon M3/M4`, `Astra m6/m7`):** Harte Sprünge ohne Glättung (Licht/Regen/Türschwelle), Überschreiben von `Blindness`/`Darkness`, `FogShape.CYLINDER`-Loch am Zenit, Auslösung in trockenen Hochgebirgsbiomen (`!biome.hasPrecipitation()`).
- **Sommer-Feuchtezone & Übergänge (`Neon M5/M6`, `Astra m1/m2/m3`):** `Moisture.nearby` ignoriert Wasserpflanzen/Waterlogged-Blöcke und scant ungecacht pro Quad; 1-Frame-Farbsprung Winter→Frühling; `allChanged()` feuert auch im Nether/End; `4×4`-Kronenhash teilt Baumkronen entlang gerader Weltachsen; unrotierte `leaf_pile`-/`charred_ground`-Blockstates; `LARGE_FERN` fehlt in der Sommerdürre; `LeafPileBlock.noOcclusion()` verhindert Face-Culling bei 8 Lagen.

### Säule 2 — Gameplay & Features (`Astra 5.8` · `Neon 5.8`)
- **[Blocker B1] Winddrift verhindert Dacheinsturz (`Neon B1`, `Astra P5 M2`):** In `WinterSimulation` überwiegt `2/3` `drift()` (bis 5 Blöcke Sprung) gegenüber `1/3` Schnee-Aufbau — flache Holzdächer werden schneller abgeweht als sie 8 Lagen erreichen. Zusätzlich wertet `RoofPhysics` Brücken/Balkone ohne Innenraum-Check als Dach (`Astra M8`).
- **[Blocker B2] Lawinen verschieben nur 1 Schneelage (`Neon B2`, `Astra P5 M1`):** `AvalancheRule`/`AvalancheScheduler` rutscht bei Schneeball-Auslösung nur 1/8-Block pro Schritt ab statt eine echte verschüttende Schneemasse auszulösen.
- **[Blocker B3] Schnee auf `thin_ice` & `thick_ice` (`Neon B3`, `Astra M10`):** Beide Blöcke fehlen in `#minecraft:snow_layer_cannot_survive_on`, sodass Schnee gefrorene Seen/Flüsse bedeckt und Eis-Reifung, `thin_ice`-Einbruch und Boot-Highways bricht.
- **Spieler-Schneeblöcke werden abgebaut (`Astra M1`, `P3 M1`, `P5 M6`):** `SnowColumns` behandelt gesetzte `minecraft:snow_block` (bis 3 hoch) als saisonalen Schnee.
- **Wiesen-Erstickung im Winter (`Astra M2`):** Vanilla `SpreadingSnowyDirtBlock` macht Gras unter `>= 2` Schneelagen zu Erde und entzieht Sommerdürre/Waldbrand die Grundlage.
- **Spätwinter-Tau umgeht Frühlings-Hydrologie (`Astra M3`, `P5 M2`):** Flachland-Schnee taut ~1,7 Tage vor Frühling ohne Runoff; zurückwachsende Kronen verbergen Boden-Schnee/Eis vor `WORLD_SURFACE` (`Astra M4`).
- **Hydrologie & Flussufer (`Astra M5/M6`, `P5 M3/M4/M5`):** Überschüssiges Schmelzwasser über 2 Quellen pro Schritt geht verloren; Bewässerungs-Wasserquellen werden als Fluss fehlinterpretiert; 8-Lagen-Drifts auf flachem Gras umgehen den Pfützen-Schutz.
- **Waldbrand, Regeneration, Dünneis, Blizzards & Caps (`Neon M1–M5`, `Astra M7/M9`):** `WildfireScheduler` breitet sich im Sommerregen aus und ignoriert vertikale Feuchte-Schutzsäulen (`Astra M9`); `CharredGroundBlock` lässt ~34 % dicht an dicht Eichen ohne Abstand/Biomfilter wachsen; `ThinIceBlock` bricht beim Sprinten/Sprint-Springen nicht zuverlässig; Blizzard-Schwelle `< -0.15` schließt Meereshöhen-Plains aus; globale Caps in `DormantFoliageData`/`MeltwaterData` ohne Chunk-Eviction können Welt-Simulation einfrieren.

### Säule 3 — Technik & Safety (`Astra 6.6` · `Neon 7.2`)
- **CI/Release-Sicherheit (`Astra M4/M5`, `Neon M1`):** Unvalidierte `${{ inputs.tag }}`-Interpolation in Shell-Code von `.github/workflows/publish-platforms.yml`, Wildcard-Upload nicht an die in `SHA256SUMS.txt` geprüfte Datei gebunden, unpinned `Kir-Antipov/mc-publish@v3.3`, unnötiges `secrets: inherit` bei Dry-Run (`publish: false`).
- **Exklusive `@Redirect`-Mixins (`Neon M2`, `Astra m7`):** 4 `@Redirect`s in `PrecipitationMixin` und `LevelRendererMixin` kollidieren mit anderen Wetter-/Season-Mods → auf MixinExtras `@WrapOperation` umstellen.
- **Destruktives & unvalidiertes Config-Loading (`Astra M2`, `Neon M3`, `P4 M2/M7`):** JSON-Syntaxfehler überschreibt `config/terraflux.json` mit Defaults; fehlende Bounds-Validierung/Finite-Prüfung erlaubt negative Erschöpfung, `Day 1/0` oder TPS-Hänger; atomares Schreiben über Temp-Datei fehlt.
- **Ungecachter `Moisture.nearby()`-Hotpath (`Astra M3`, `Neon M4`):** `FireBlockMixin` ruft bis zu 147–591 Block-Reads pro Kandidat ohne Tick-Cache/Budget auf; auch der Client-Gras-Tint scant ungecacht.

### Säule 4 — Öffentliches Auftreten & UX (`Astra 6.3` · `Neon 6.2`)
- **JAR-Packaging & Mod-Metadaten (`Astra M5`, `Neon M1/M2`):** `LICENSE` fehlt in der Release-JAR (`build.gradle`); `icon.png` und `contact`-URLs fehlen in `fabric.mod.json`.
- **Veraltete Alpha-1-Doku & Links (`Astra M1/M4`, `Neon M3/M4/M6`):** `INSTALLATION.md`, `README.md` und Bug-Template referenzieren `alpha.1` bzw. `/releases/latest` (funktioniert bei `--prerelease` nicht); Website & `MOD_COMPATIBILITY.md` bewerben noch den abgelösten `terraflux:meltwater`-Block; `PLAYER_GUIDE.md` nennt alte Config-Defaults.
- **Website & In-Game-UX (`Astra M3`, `Neon M5/M7/M8`):** Mobile Navbar bricht unter ~520 px über; Sprachumschalter mappt DE↔EN-Section-Hashes falsch; fehlende In-Game-Screenshots/OG-Card; `/terraflux`-Command-Ausgaben sind hartkodiert Englisch trotz `de_de.json`; fehlende Overworld-Hinweise bei `/status` & `/temp` und kein `/terraflux reload`.

### Säule 5 — Spieltest & Authentizität (`Astra 5.8` · `Neon 6.4`)
- **Phasenverschobene `/terraflux season set`-Grenzen (`Neon M1`):** `autumn` startet sommergrün (`+0.53`), `summer` ohne gelbes Gras, `winter` im Flachland noch über Frostgrenze, `spring` noch gefroren.
- **Headline-Wintermechaniken nicht verlässlich erlebbar (`Neon M2`, `Astra M1`):** Flachdach-Einsturz und Lawinen-Auslösung scheitern im normalen Survival an B1/B2.
- **Laubhaufen blockieren Winter-Schnee (`Neon M3`):** 1–7 Lagen `leaf_pile` verhindern Schneefall auf dem Waldboden und erzeugen Konfetti-Muster.
- **Verifikations- & Doku-Ehrlichkeit (`Astra M8`, `Neon M4`):** Release-Notes `0.1.0-alpha.2.md` ließen den Hinweis auf ausstehende In-Game-/Sodium-Verifikation weg und enthielten Alpha-1-Reste in verlinkten Docs.

---

## Umsetzungsplan für `0.1.0-alpha.3` (via `$neon-orchestrator`)

1. **Slice A — Gameplay-Blocker & Überlebenszyklus:** B1 (Dach-Aufbau vs. Winddrift + Innenraum-Dachprüfung), B2 (echte Lawinen-Masse + Schneeball-Auslösung), B3 (`thin_ice`/`thick_ice` schneefrei), geschützte Spieler-`snow_block`s (Tracked-Snow oder 8-Lagen-Schnee), Gras-Erstickungsschutz unter saisonalem Schnee, saubere Saison-Phasen & Spätwinter-Runoff, Laubhaufen-Überdeckung im Winter, Kronen-Unterschicht-Tau, `ThinIceBlock`-Sprintbruch, Sommerregen-Löschung & vertikale Feuchte-Schutzsäule bei Waldbränden, `CharredGround`-Abstand/Biom-Setzlinge, Meereshöhen-Plains-Blizzards, verbesserte Fluss-/Becken-Hydrologie & Cap-Eviction.
2. **Slice B — Visuelles & Rendering-Polish:** Kein schwebender Schnee auf unteren Slabs, saubere Herbst-Tints für Azalea/Cherry & korrekt gefärbte Herbstlaub-Partikel, geglätteter Blizzard-Nebel (`FogShape.SPHERE`, Blindness/Darkness-Respekt, `hasPrecipitation()`-Check), sanfter Winter→Frühling-Farbübergang, kein `allChanged()` im Nether/End, weicheres Kronen-Rauschen, rotierte `leaf_pile`/`charred_ground`-Modelle, `LARGE_FERN` & waterlogged Feuchtezone, `LeafPileBlock`-Occlusion bei 8 Lagen.
3. **Slice C — Technik, Safety & CI-Härtung:** MixinExtras `@WrapOperation` statt `@Redirect`, sicheres/atomares `TerraFluxConfigManager`-Laden ohne Überschreiben bei JSON-Fehler + `TerraFluxConfig.sanitize()`, gecachter/budgetierter `Moisture`-Lookup, gehärtetes `publish-platforms.yml` & `release.yml` (Tag-Validierung über `env:`, SHA-Pinned Actions, exaktes verifiziertes JAR, kein `secrets: inherit` bei Dry-Run).
4. **Slice D — Public UX, Packaging, Doku & `0.1.0-alpha.3` Release:** `LICENSE` in JAR, `icon.png` + `contact` in `fabric.mod.json`, lokalisierte `/terraflux`-Ausgaben (`en_us`/`de_de`) + `/terraflux reload` + Overworld-Guard, mobile Navbar & DE↔EN-Hash-Fix auf GitHub Pages, bereinigte Alpha-3-Doku/Installation/Website/Changelog/Release-Notes & frischer Build + Release `v0.1.0-alpha.3`.

# Cold-Eyes 5-Säulen-Review — TerraFlux `0.1.0-alpha.4` (Runde 3)

- **Prüfstand:** `v0.1.0-alpha.4` (Commit `197b072`)
- **Methodik:** 10 frische, streng lesende Cold-Eyes-Subagents — **1 Subagent je Säule × 2 Modelle** (`5 × gpt-6.3-astra` auf `high` + `5 × gemini-4-neon` auf `high`), ohne Kenntnis früherer Scores.
- **Vorherige Runden:** [Alpha 2](./COLD_EYES_0_1_0_ALPHA_2.md) · [Alpha 3](./COLD_EYES_0_1_0_ALPHA_3.md)

---

## Scoreboard (`0.1.0-alpha.2` → `0.1.0-alpha.3` → `0.1.0-alpha.4`)

| Kriterium | Astra `a2` → `a3` → **`a4`** | Neon `a2` → `a3` → **`a4`** | Funde `alpha.4` (Astra / Neon) |
|---|---:|---:|---|
| **1. Visuelles / Optik** | 7.6 → 7.1 → **`8.3`** | 6.4 → 6.8 → **`7.6`** | `0B · 1M · 5m · 2N` / `0B · 2M · 5m · 5N` |
| **2. Gameplay & Features** | 5.8 → 6.7 → **`7.6`** | 5.8 → 7.2 → **`7.8`** | `0B · 4M · 7m · 1N` / `0B · 2M · 5m · 3N` |
| **3. Technik & Safety** | 6.6 → 7.6 → **`8.5`** | 7.2 → 8.4 → **`8.9`** | `0B · 1M · 5m · 1N` / `0B · 1M · 3m · 2N` |
| **4. Öffentliches Auftreten & UX** | 6.3 → 8.3 → **`8.8`** | 6.2 → 8.2 → **`8.8`** | `0B · 0M · 4m · 3N` / `0B · 0M · 4m · 4N` |
| **5. Spieltest & Authentizität** | 5.8 → 6.6 → **`7.3`** | 6.4 → 5.6 → **`7.6`** | `0B · 2M · 5m · 2N` / `0B · 2M · 3m · 2N` |
| **Gesamtschnitt** | 6.4 → 7.3 → **`8.1 / 10`** | 6.4 → 7.2 → **`8.1 / 10`** | **0 Blocker gesamt** (`0B·8M·26m·9N` / `0B·7M·20m·16N`) |

---

## Verbleibende Top-Funde (Beta-Vorbereitungspaket)

1. **Stutter-freies Re-Meshing statt `LevelRenderer.allChanged()` (`Astra P1 M1`, `Neon P1 M1`):** Periodische Farbschritte sollen geladene Render-Sections gezielt/gestaffelt als dirty markieren statt VBOs komplett zu verwerfen.
2. **Client `/tick freeze`-Guard (`Neon P3 M1`):** `ClientClimateState.tickBlizzard` muss `!level.tickRateManager().runsNormally()` prüfen, um unbegrenztes Wachstum von `ParticleEngine.particlesToAdd` im Blizzard zu verhindern.
3. **`LeafPileBlock` & `MYCELIUM` Gras-Schutz (`Neon P2 M1`, `Neon P5 M2`):** `SpreadingSnowyDirtBlockMixin` muss `GRASS_BLOCK` und `MYCELIUM` auch unter `LeafPileBlock.INSTANCE` schützen.
4. **Mehrzellen-Schmelzwasserbecken & Schatten-Budget (`Astra P5 M1/M2`, `Neon P5 M1`):** Getrackte Becken-Quellen beim Abfluss traversierbar machen, verzögertes Overflow-Retry statt sofortigem Verwerfen, und Schnee-Akkumulation unter stehenden Säulen nicht vorzeitig ablaufen lassen.
5. **Spielerbrunnen, Frostläufer, Kolben, Baumkronen-Schatten, Überbautes Dickeis & Entity-Anhebung (`Astra P2 M1–M4`, `Astra P3 M1`, `Neon P2 M2`, `Neon P3 m3`):** `IceCycle.dryPuddle` schützt 2×2-Unendlichbrunnen; `FROSTED_ICE` + `PushReaction.BLOCK` erhalten `MeltwaterData`; `BlockTags.LEAVES` werfen Schmelzschatten; `THICK_ICE` taut auch unter Brücken temperaturabhängig auf; `Block.pushEntitiesUp` bei wachsendem Schnee.
6. **Dschungel-Winterrot & Biom-Regeneration (`Neon P1 M2`, `Neon P2 m5`, `Neon P5 m1`):** Dschungel-Ranken/Eichenbüsche im Winter nicht knallrot färben; `CHERRY_GROVE` und `BiomeTags.IS_JUNGLE` in `CharredGroundBlock.sprout` ergänzen.
7. **Beta-UX & GameTests:** Actionbar-Saisonmeldung (`seasonAnnouncementEnabled`), permanente Fabric-GameTests im Repo (`runGametest`), Konsolen-taugliches `/terraflux inspect`, `ambient`-Dürreband, konsistenter Jahresoffset bei `season set` und `@media (pointer: coarse)` 44-px-Tap-Targets.

# System 7: Vulkanismus & Geothermie (`0.2.0` — Konzept & Architektur)

> Optionales Naturkatastrophen-Modul für TerraFlux nach Abschluss von `0.1.0-beta.1`.
> Inspiriert von mehrstufigen, lesbaren Vulkanausbrüchen im Vanilla-Stil – aufgebaut auf den bestehenden Jahreszeiten-, Hydrologie-, Wärme- und Waldbrand-Systemen von TerraFlux.

---

## 1. Einordnung & Leitprinzipien

* **Ziel-Milestone:** `0.2.0` (Phase 6 — erst nach Live-Spieltest und Abschluss der `0.1.0-beta.1`-Jahreszeiten-Basis).
* **Optional & Upgrade-sicher:**
  * Vollständig über Config steuerbar (`volcanoesEnabled`, Standard für `0.2.0` noch vor Release im Spieltest abzustimmen; jederzeit ohne Welt-Neustart umschaltbar).
  * **Kein neues Biom nötig:** Schlafende Vulkane werden deterministisch an geeigneten hohen Berggipfeln erkannt und in `VolcanoData` (`SavedData`) registriert. Bestehende `0.1.x`-Welten können ohne neue Chunks aktualisiert werden.
* **Vanilla-First:** Keine künstlichen Schutzmaschinen oder Spezial-Items. Nur minimal nötige Simulations-Elemente (`terraflux:ash_pile` analog `terraflux:leaf_pile`, sowie ballistische Magma-Bomben während des Ausbruchs).
* **Lesbarkeit & Fairness:** Ein Ausbruch trifft Spieler niemals unangekündigt. Mehrere Tage Vorzeichen (frühe Schneeschmelze → dampfende Bäche & dürres Gras → Beben & Rauchsäule → grauer Ascheregen) geben ein klares Zeitfenster zum Evakuieren oder Umleiten.
* **Architektur-Treue:**
  * `dev.terraflux.core.volcano.*` bleibt **100 % reines Java** (Zustandsautomat, Geothermie-Gradient, Ausbreitungs-/Quench-Logik, Timing-Kalibrierung).
  * `dev.terraflux.fabric.volcano.*` übernimmt Chunk-Scan, `SavedData`, budgetierte Block-Ticks, S2C-Sync und Client-Effekte.

---

## 2. Wiederverwendung bestehender TerraFlux-Systeme

Rund 60 % der benötigten Grundmechaniken existieren bereits in TerraFlux und werden direkt gekoppelt statt dupliziert:

| Vulkan-Effekt | Bestehendes TerraFlux-System | Erweiterung in `0.2.0` |
| :--- | :--- | :--- |
| Frühe Gipfel-Schneeschmelze | `TemperatureModel`, `SnowColumns`, `HydrologyScheduler` | Geothermischer `volcanoHeatBonus(x, y, z)` hebt die lokale Temperatur am Gipfel an |
| Dampfende Bäche & Trockenheit | `SnowColumns` (Vapor-Partikel), `HydrologyScheduler` (Sommer-Verdunstung) | Geothermie-Override forciert schnelle Verdunstung + aufsteigende Dampfwolken |
| Gelbes, vertrocknetes Gras am Dorf | `FoliageColorModel.dryGrass`, Client-`BlockColor` | S2C-Sync des aktiven Geothermie-Radius mischt lokalen Trockenheitsfaktor bei |
| Geschichteter Ascheregen | `LeafPileBlock` (1–8 Schichten, Windverwehung) | Neuer Block `terraflux:ash_pile` (graue 1–8-Schichten, weht leicht mit dem Wind, wäscht bei Regen ab) |
| Wald- & Holzdachbrände vor der Lava | `WildfireScheduler`, `#terraflux:collapsible_roofs` | Hitzefront & Funkenflug triggern Zündungen im Windschatten vor der Lavafront (respektiert `doFireTick`) |
| 100-Tage-Zyklus (~33 h Spielzeit) | `SeasonClock`, `TerraFluxWorldData` | Pro Vulkan persistierter Phasen-Zähler im Welt-Kalender (~2 TerraFlux-Jahre pro Ausbruch) |

---

## 3. Der 6-Phasen-Vulkanzyklus (Default: 100 Minecraft-Tage)

Jeder registrierte Vulkan besitzt einen eigenen Zyklus-Versatz, damit nicht alle Vulkane der Welt am selben Tag ausbrechen.

| Phase | Zeitraum (Default) | Welt- & Sichtbare Effekte | Spieler-Signal |
| :--- | :--- | :--- | :--- |
| **1. `DORMANT`** | Tag `0–88` | Ruhiger Gipfel, vereinzelte dünne Rauchfahnen am Schlot. Alte Basalt-Ränder werden über Wochen langsam wieder von Schnee/Gras eingerahmt. | Normalzustand |
| **2. `GEOTHERMAL_THAW`** | Tag `89–92` | `volcanoHeatBonus` steigt am Gipfel; Gipfelschnee taut frühzeitig und speist Schmelzwasserbäche ins Tal. | „Sommer kommt am Berg zu früh“ |
| **3. `PREHEAT_DROUGHT`** | Tag `93–95` | Bäche verdampfen unter starken Dampfwolken; umliegendes Gras trocknet gelb aus; leichte Hitzepartikel am Hang. | Wasser verschwindet, Gras wird gelb |
| **4. `UNREST_TREMORS`** | Tag `96–97` | Periodisches Erdbeben (Client-Kamerawackeln + tiefes Grollen), `minecraft:magma_block` bricht am Gipfel auf, hohe dunkle Rauchsäule steigt senkrecht in den Himmel. | Akustische & visuelle Warnung |
| **5. `ASHFALL_WARNING`** | Tag `98–99` | Grauer Ascheregen fällt im Umfeld und legt `terraflux:ash_pile`-Schichten über Dorf und Wald; optionale lokalisierte Actionbar-Warnung. | **Evakuierungsfenster** (1–2 Ingame-Tage) |
| **6. `ERUPTION` → `COOLING`** | Tag `100` (~1–2 Tage aktiv, danach Abkühlung) | Krater-Ausbruch mit Aschewolke, **Lavasee** im Gipfelkrater, budgetierte **Lavaströme** bergab, ballistische **Magma-Bomben**, Wald-/Dachbrände vor der Front, **Fluss-Quenching** mit massiven Dampfwolken zu neuem Gestein. Beim Abkühlen erstarren die Lavabahnen zu **schwarzem Basalt** (`minecraft:basalt`) mit langsam auskühlenden Magma-Adern. | Katastrophe + bleibende Landschafts-Narbe |

---

## 4. Kern-Mechaniken im Detail

### 4.1 Gipfel-Erkennung & Persistenz (`VolcanoData`)
* **Kandidaten:** Hohe Gipfel in geeigneten Berg-Biomen (`jagged_peaks`, `frozen_peaks`, `stony_peaks`, `snowy_slopes`, `windswept_hills`) mit Gipfelhöhe `Y >= 120`.
* **Mindestabstand:** `volcanoMinSpacingChunks` (Default: `48` Chunks = `768` Blöcke), damit Vulkane seltene, prägnante Landmarken bleiben.
* **Speicherschutz (Fail-Closed):** `VolcanoData` in `SavedData` mit hartem Cap (z. B. `64` Vulkane pro Oberwelt). Ist das Cap erreicht, werden keine neuen Vulkane registriert; bestehende Einträge werden niemals überschrieben.
* **Lazy Catch-up:** Wird ein Vulkan-Chunk lange nicht geladen, überspringt der Vulkan zerstörerische Live-Phasen sauber bzw. rechnet den Zyklus-Zähler konsistent weiter, ohne beim Chunk-Load einen TPS-Spike auszulösen.

### 4.2 Budgetierter Lavastrom & Fluss-Quenching (`VolcanoLavaScheduler`)
* **Kein unkontrolliertes Vanilla-Lava-Chaos:** Die Eruption speist einen explizit begrenzten, hangabwärts gerichteten Strom (fester Maximalradius `volcanoMaxFlowRadius`, z. B. `72` Blöcke, festes Tick-Budget `volcanoLavaBudgetPerTick`, z. B. `12` Schritte/Tick, `LocalClimate.loaded`-Chunk-Grenzschutz).
* **Lava vs. Schnee:** Trifft Lava auf `Blocks.SNOW` oder `SnowpackData`-Blöcke, schmilzt sie diese sofort unter Dampfpartikeln weg.
* **Vorlaufende Hitzefront:** In einem kleinen Vorlauf-Abstand vor der Lavafront werden trockenes Gras, Laub und ungeschützte Holzdächer entzündet (gefiltert über `doFireTick` und Windrichtung).
* **Fluss-Quenching & Landbildung:** Trifft eine simulierte Lavazelle auf `minecraft:water`, erzeugt sie einen kräftigen Dampf-Burst, stoppt diesen Zweig der Queue und platziert gekühltes Gestein (`minecraft:basalt` / `minecraft:blackstone` / `minecraft:cobblestone`), sodass Flüsse die Lava sichtbar ausbremsen und neues Uferland entsteht.
* **Basalt-Abkühlung:** Alle vom Vulkan platzierten Hang-Lavazellen werden getrackt (mit hartem Cap). In der `COOLING`-Phase erstarren sie schrittweise von unten nach oben zu `minecraft:basalt` (vereinzelt vorübergehend `minecraft:magma_block`), während der **Gipfelkrater** als offener Lavasee bestehen bleibt.

### 4.3 Ballistische Magma-Bomben
* Während der Hauptphase von `ERUPTION` schleudert der Krater in gedrosselten Intervallen (z. B. 1 Bombe alle 2–4 Sekunden, nur bei anwesenden Spielern im Radius) glühende Magma-Projektile mit Rauch-/Funkenspur ab.
* Beim Aufschlag entstehen Explosions-Partikel (ohne große Terrain-Krater), kurzzeitiges Feuer/Magma und ggf. Zündung von trockenem Gras/Holz — begrenzt auf den Vulkan-Radius und konfigurierbar über `volcanoBombsEnabled`.

### 4.4 Grauer Ascheregen (`terraflux:ash_pile`)
* Eigener Block `terraflux:ash_pile` (`1–8` Schichten, angelehnt an `LeafPileBlock`), grau getönt, nicht schädigend für Gras-Überleben bei dünnen Lagen bzw. langsam abwaschbar bei Regen.
* Client-seitig graue fallende Aschepartikel (ähnlich `FallingLeafParticle` + leicht abgedunkelter Nebel im Asche-Radius, respektiert `/tick freeze`, Innenräume und Blindheit/Dunkelheit).

---

## 5. Geplante Config-Parameter & Commands

### Config (`config/terraflux.json`, alle strikt validiert & geclampt)
| Parameter | Default | Bedeutung |
| :--- | :--- | :--- |
| `volcanoesEnabled` | `true` (oder opt-in je nach Beta-Feedback) | Master-Schalter für System 7 |
| `volcanoCycleDays` | `100` | Tage pro Zyklus (~33,3 h bei 20 min/Tag) |
| `volcanoMinSpacingChunks` | `48` | Mindestabstand zwischen zwei Vulkanen |
| `volcanoMaxFlowRadius` | `72` | Maximaler Lavastrom-Radius ab Krater |
| `volcanoLavaBudgetPerTick` | `12` | Max. Lava-/Abkühlungs-Operationen pro Tick |
| `volcanoBombsEnabled` | `true` | Ballistische Magma-Bomben während der Eruption |
| `volcanoAshEnabled` | `true` | Ascheregen & `terraflux:ash_pile`-Schichten |

### Commands (lokalisiert EN + DE)
* `/terraflux volcano list` (OP 2) — Listet registrierte Vulkane, Distanz, Phase und Resttage bis zum nächsten Ausbruch.
* `/terraflux volcano inspect` (alle Spieler) — Zeigt Zustand & geothermischen Einfluss des nächsten Vulkans.
* `/terraflux volcano phase <dormant|thaw|drought|unrest|ashfall|eruption|cooling>` (OP 2) — Setzt die Phase des nächstgelegenen Vulkans für Tests/Showcases.
* `/terraflux volcano register` (OP 2) — Registriert den aktuellen Berggipfel manuell als Vulkan (hilfreich für Spieltests & Creative-Setups).

---

## 6. Geplante Umsetzungs-Slices für `0.2.0`

1. **Slice 1 — Core-Zustandsautomat, Geothermie & `VolcanoData`:**
   * `dev.terraflux.core.volcano.*` (Phasen-Automat, 100-Tage-Takt, radialer Wärme-/Trockenheits-Gradient, Unit-Tests).
   * `VolcanoData` (Fail-Closed Cap), Gipfel-Erkennung, Kopplung an `TemperatureModel` & `HydrologyScheduler` (frühe Schneeschmelze + Dampf).
2. **Slice 2 — Unrest, Ascheblock & Client-Atmosphäre:**
   * `terraflux:ash_pile` (Block, Textur, Modelle, Regen-Abwasch), Ascheregen-Partikel, Client-Tremor (Kamerawackeln + Groll-Sound), hohe Krater-Rauchsäule, Magma-Risse am Gipfel, Trockengras-Sync.
3. **Slice 3 — Eruption, Lavastrom, Magma-Bomben & Fluss-Quenching:**
   * `VolcanoLavaScheduler` (budgetierter Hangfluss, Schnee-Schmelze, Wald-/Dachbrand-Kopplung, Fluss-Quenching zu neuem Basalt/Gestein, Abkühlung zu schwarzem Basalt + Gipfel-Lavasee) und Magma-Bomben-Projektile.
4. **Slice 4 — Commands, Config, Permanent GameTests & Docs:**
   * Lokalisierte `/terraflux volcano ...`-Befehle, Config-Validierung, permanente Fabric GameTests (u. a. Quenching am Fluss, Abkühlung zu Basalt, Fail-Closed-Caps, `/tick freeze`), Website & Spieler-Guide.

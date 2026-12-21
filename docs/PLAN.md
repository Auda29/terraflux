# TerraFlux – Master-Plan & Architektur-Spezifikation

> *Every season leaves a mark.*

**Basis-Stack (v1):** Minecraft `1.21.1` · Java `21` · **Fabric** (mit **Mojang Official Mappings** + Parchment)
**Erweiterbarkeit:** Strikte Trennung in einen loader-unabhängigen `core`-Kern und eine dünne `fabric`-Anbindung, um später ohne Rewrite auf **MultiLoader (Fabric + NeoForge)** und neuere Minecraft-Versionen zu erweitern.

---

## 1. Projekt- & Modul-Architektur

### Warum Mojang Mappings auf Fabric?
NeoForge nutzt nativ Mojang Mappings, und auch neuere Minecraft-Versionen orientieren sich direkt an den offiziellen Namen. Wenn wir auf Fabric von Tag 1 an `loom.officialMojangMappings()` verwenden, entfällt beim späteren MultiLoader-Split jegliches Umbenennen von Klassen und Methoden.

### Verzeichnis- & Package-Struktur
```text
src/main/java/dev/terraflux/
├── core/                       # 100 % loader-unabhängig (reine Simulation & Interfaces)
│   ├── config/                 # Balancing-Werte, Feature-Toggles, Performance-Budgets
│   ├── platform/               # Dünne Adapter (WorldAccess, NetworkBridge, PlatformHooks)
│   ├── season/                 # System 1: Kalender, Jahreszeiten-Zyklus, Höhen-Temperatur
│   ├── weather/                # System 2: Globales Windfeld, Blizzards, Trockengewitter
│   ├── layers/                 # System 3: Laub-/Schnee-Schichten, Verwehung, Lawinen, Dachlast
│   ├── thermal/                # System 4: Wärmequellen & schräge Sonnenschatten-Schmelze
│   ├── hydrology/              # System 5: Schmelzwasser, Überschwemmung, Eis-Reifung, Trockenheit
│   └── ecology/                # System 6: Laubzyklus, Trockengras, Wind-Feuer, Asche-Regeneration
└── fabric/                     # Dünne Fabric-Schicht (Entrypoints, Mixins, Client, Persistence)
    ├── block/                  # Custom Blocks (LeafPile, Meltwater, ThinIce, CharredGround, ...)
    ├── data/                   # SavedData & Chunk-Attachments (Timestamps, Leaf-Anchors, Feuchte)
    ├── command/                # Debug- & Admin-Commands (/terraflux ...)
    ├── network/                # S2C-Payloads (SeasonState, WindVector, ChunkVisualSync)
    ├── mixin/                  # Minimale, gezielte Mixins
    └── client/                 # BlockColor-Blending, Blizzard-Nebel/Overlay, Partikel & Sounds
```

### Grundprinzipien für Performance & Kompatibilität
* **Budgetierte Queues statt Kaskaden-Spikes:** Lawinen, Windverwehungen, Schmelzwasser und Waldbrände laufen über zentrale Server-Tick-Queues mit festen Budgets (z. B. max. `N` Block-Operationen pro Tick).
* **Vanilla-/Shader-Kompatibilität:** Standard-`BlockColor`-Provider und reguläre Block-Models sorgen für volle Kompatibilität mit **Sodium, Lithium und Iris**.
* **Lazy Catch-up für entladene Chunks:** Jeder Chunk speichert `lastSimulatedTick`. Beim Nachladen werden verpasste Jahreszeiten-Effekte (Laubzustand, Schnee-/Schmelzbilanz, Eis, Bodenerholung) leichtgewichtig nachgezogen.

---

## 2. Die 6 gekoppelten Basissysteme (alle 34 Mechaniken)

### System 1: Temperatur & Jahreszeiten (`core/season`)
Deckt ab: *Höhen-Temperatur (1), Jahreszeiten-Gradient Berg↔Tal (2, D)*

* **Welt-Kalender (`SeasonState` in `SavedData`):**
  * Kontinuierlicher Zyklus `yearProgress ∈ [0.0, 1.0)` (`0.00` Frühling · `0.25` Sommer · `0.50` Herbst · `0.75` Winter).
  * Konfigurierbare Dauer: Default **12 Ingame-Tage pro Jahreszeit** (48 Tage/Jahr).
* **Deterministische Temperaturformel (O(1), kein Speicher-Overhead):**
  ```text
  T(x, y, z, t) = biomeBaseTemp(x, z)
                + seasonalCurve(t)
                - altitudeLapseRate * max(0, y - seaLevel)
                + weatherOffset(t)
                + thermalBonus(x, y, z)
  ```
  * Durch `- altitudeLapseRate * max(0, y - seaLevel)` beginnt der Herbst automatisch oben am Berg und rollt ins Tal – und im Frühling taut es automatisch zuerst im Tal, während der Berg länger weiß bleibt.

---

### System 2: Wind & Wetter (`core/weather`)
Deckt ab: *Globale Windrichtung, Blizzards (12), Trockengewitter (25)*

* **Globales Windfeld (`WindState`):**
  * 2D-Einheitsvektor `(wx, wz)` + Stärke `speed ∈ [0.0, 1.0]`.
  * Ändert Richtung nur langsam über Tage hinweg (per glattem Noise), damit Schneeverwehungen, Laubhaufen und Waldbrände klare, lesbare Richtungen bilden.
  * S2C-Sync an alle Clients für schrägen Schneefall, wehende Blätter und Feuerpartikel.
* **Blizzard (Wintersturm):**
  * Aktiv bei Niederschlag + `localTemp < blizzardThreshold` + starkem Wind (`speed > 0.65`).
  * **Client:** Dichter grauer Nebel, schräge Wind-Schneepartikel, Vanilla-Pulverschnee-Eisrand am Bildschirm.
  * **Server:** Spieler ohne Schutz (Dach/Wärmequelle) erhalten Kälte-/Frost-Effekt (blaue Herzen via `ticksFrozen`) sowie **2× schnelleren Hunger-/Erschöpfungsverbrauch** (`exhaustion * 2.0`).

---

### System 3: Schichtenphysik für Laub & Schnee (`core/layers`)
Deckt ab: *Laubfall (4), Laubverwehung (5), Fallschutz (6), Schneeakkumulation > 8 (8), Dachlast (9), Steildach-Lawine (10), Schneeverwehung (11), Lawinen-Instabilität & Kettenreaktion (17, 18), Schneeball-Trigger (19), Baum-Lawinenschutz (20)*

* **Laubhaufen (`terraflux:leaf_pile` & `terraflux:leaf_block`):**
  * 1–8 Schichten analog `SnowLayerBlock`, stapelbar über volle Laubblöcke.
  * Wind transportiert Schichten in Windrichtung; vor/hinter Wänden und Zäunen stauen sie sich zu tiefen Haufen.
  * **Fallschutz:** Landet ein Entity auf einer Laub-Säule mit Gesamthöhe ≥ 6 Schichten, wird der Fallschaden stark gedämpft bzw. negiert + Laub-Partikel-Burst.
* **Schneesäulen > 8 Schichten (bis 24+ Schichten, im Reel bis 19):**
  * Keine neuen BlockStates nötig: Volle `minecraft:snow_block` werden gestapelt, obenauf liegt ein `minecraft:snow` (1–8 Schichten).
  * `getSnowColumnLayers(world, x, z)` berechnet die Gesamthöhe in `1/8`-Einheiten.
* **Schneeverwehung (Luv / Lee):**
  * Identische Wind-Transportlogik wie bei Laub: Windzugewandte freie Flächen (Luv) werden bis aufs blanke Gras abgetragen; im Windschatten von Gebäuden/Wänden (Lee) türmt sich der Schnee bis zur Dachkante auf.
* **Dachlast & Dachneigung:**
  * **Flachdächer (nur Holz – `#terraflux:collapsible_roofs`: Holzbretter, Holz-Slabs, etc.):**
    * Stein-, Ziegel- oder Metalldächer brechen **nicht** ein (belohnt stabileres Bauen).
    * Zählt nur, wenn darunter Luft ist **und** kein tragender Stützblock (Wand/Pfeiler) direkt darunter oder innerhalb der Stützweite (`R = 1`) steht → **nur das ungestützte Mittelfeld** bricht ein, Außenwände und Randblöcke bleiben stehen!
    * **Schicht 6–7:** Warnsignale (Knarz-Sound + rieselnde Partikel).
    * **Schicht 8:** Einsturz als `FallingBlock` inkl. aufliegendem Schnee.
  * **Steildächer (Treppen/schräge Dächer):**
    * Sammeln Schnee bis zu einem Schwellwert (z. B. 3–4 Schichten), dann rutscht der Schnee schwallartig an der Traufe ab und häuft sich direkt darunter (kann Türen blockieren).
* **Lawinen-Engine (`AvalancheScheduler`):**
  * **Stabilitätsregel:** Ist `layers(x, z) - layers(nx, nz) >= 2` für einen tieferliegenden Nachbarn `(nx, nz)`, rutscht **1 Schicht** von `(x, z)` nach `(nx, nz)`. Beide Säulen und ihre Nachbarn werden erneut in die Queue eingereiht.
  * **Lawinenschutz:** Blöcke mit `#minecraft:logs` (sowohl Fichten als auch kahle Laubstämme!) blockieren den Transfer und dämpfen die Instabilität im direkten Umkreis (`R = 1–2`).
  * **Schneeball-Trigger:** Ein auf Schnee einschlagender Schneeball fügt `+1` Schicht hinzu und stößt eine Stabilitätsprüfung an – auf einem gespannten Hang (`12→13→…→19`) löst die normale `diff >= 2`-Regel automatisch die gesamte Lawine aus.
  * **Performance:** Budgetiert auf z. B. `96` Transfers/Tick → kein TPS-Einbruch und gleichzeitig eine visuell eindrucksvolle, rollende Lawinenwelle mit Partikeln & Grollen.

---

### System 4: Wärme & Sonneneinstrahlung (`core/thermal`)
Deckt ab: *Wärmequellen/Fackeln (13), schräge Sonnenschatten-Schmelze (21), tiefenabhängige Schmelzdauer (F)*

* **Wärmequellen (Fackeln, Laternen, Lagerfeuer, Lava, brennende Öfen):**
  * Erhöhen `thermalBonus` im Umkreis (z. B. Radius 2–3 Blöcke für Fackeln).
  * Verhindern Schneeakkumulation und schmelzen umliegenden Schnee (Fackel-Schmelze verdunstet direkt als Partikel, erzeugt im Winter kein Schmelzwasser).
* **Schräge Sonnenschatten-Schmelze (Frühling):**
  * Vanilla-`SKY_LIGHT` fällt nur senkrecht – daher berechnen wir aus `world.getTimeOfDay()` einen echten **3D-Sonnenvektor** `(sx, sy, sz)` (inkl. leichtem Süd-Versatz für klare Schatten).
  * Ein kurzer **DDA-Voxel-Raycast** (max. 20 Blöcke Richtung Sonne, leicht gecacht) prüft, ob ein Schneeblock direktes Sonnenlicht erhält:
    * **Direkt beschienen:** Hohe Schmelzrate.
    * **Im Schatten:** Minimaler/verzögerter Schmelzfortschritt → exakte Schatten-Silhouetten von Gebäuden, Säulen und Bergen bleiben als Schnee liegen.
  * Da schichtweise abgebaut wird, tauen dicke Lawinenhaufen automatisch deutlich später weg als dünner Normalschnee.

---

### System 5: Wasserhaushalt & Eis (`core/hydrology`)
Deckt ab: *Gewässerfrost Ufer→Mitte (14), dünnes Eis + Sprinten (15), dickes Eis + Boot-Highway (16), Eis-Reifung/Tauwetter (E), Schmelzwasser (22), Überschwemmungen + Ernteschaden (23), volumenabhängiges Austrocknen & Flusspegel (24, G)*

* **Eis-Lebenszyklus:**
  * **Frieren vom Ufer zur Mitte:** Wasser friert bei Frost zuerst, wenn mindestens 1 horizontaler Nachbar ein solider Block oder bereits Eis ist.
  * **Reifungsstufen:**
    1. `terraflux:thin_ice`: Hält langsames Gehen/Schleichen aus. Bei **Sprinten** oder Sprunglandung steigen Risse (`CRACKS = 0..2` + Knack-Sound), danach bricht es zu Wasser auf.
    2. `terraflux:thick_ice` (oder Übergang über normales Eis): Entsteht bei anhaltender Kälte, hat erhöhte Boots-Gleitfähigkeit (wie `packed_ice`) für schnelle Fluss-Highways.
  * **Frühlings-Tauwetter:** Reift rückwärts `thick_ice → thin_ice → water`.
* **Volumenerhaltendes Schmelzwasser (`terraflux:meltwater`, Level `1..8`):**
  * Jede geschmolzene Schneeschicht im Frühling erzeugt (konfigurierbar, z. B. `2 Schneeschichten = 1 Meltwater-Level`) flüssiges `meltwater`.
  * Über eine budgetierte **Hydrology-Queue** fließt `meltwater` bergab, füllt Senken zu echten Teichen (z. B. Lawinenteich rund ums Haus) und fließt in angrenzende Flüsse ab.
  * **Überschwemmungen:** Mündet genügend Schmelzwasser in einen Fluss, steigt der lokale Pegel temporär über das Ufer (`meltwater`-Layer) – angrenzende Felder werden überflutet, wodurch Vanilla-Crops ausgespült werden (Weizen/Samen droppen als Items).
* **Sommer-Trockenheit (volumenabhängig):**
  * Hohe Sommertemperaturen lassen `meltwater` (und sehr flache, kleine Wasserflächen) schrittweise verdunsten:
    * **Kleine/flache Teiche** verschwinden komplett.
    * **Flussränder** sinken leicht ab (trockenes Sandufer wird sichtbar).
    * **Tiefe Becken** (z. B. ein massiver Lawinenteich mit hohem Füllstand) verlieren nur einen Teil ihres Volumens und überleben den Sommer.

---

### System 6: Vegetation, Boden & Feuer (`core/ecology`)
Deckt ab: *Laubverfärbung (3), Immergrün vs. Laubbaum (A), kahle Bäume im Winter (B), Laub-Neuaustrieb im Frühling (C), Wachstumsstopp im Winter (7), Trockengras + Feuchte-Schutzzone (24, H), Wind-Waldbrände (25), verkohlter Boden + Waldregeneration + Bodenerholung (26, I)*

* **Pflanzenwachstum im Winter:**
  * Mixin in `CropBlock` / `SaplingBlock` / `StemBlock`: Bei lokaler Temperatur unter Frostgrenze pausiert natürliches Wachstum (Knochenmehl optional konfigurierbar).
* **Laub-Lebenszyklus (Laubbaum vs. Nadelbaum):**
  * Block-Tags `#terraflux:deciduous_leaves` (Eiche, Birke, Schwarzeiche, Akazie, Kirsche, Mangrove) vs. `#terraflux:evergreen_leaves` (Fichte, Tropenholz).
  * **Herbst:** Client-seitiges `BlockColor`-Blending (Grün → Gelb → Orange → Rot/Braun) basierend auf lokaler Temperatur.
  * **Winter (Laubverlust):** Laubbäume werfen Partikel ab und entfernen ihre Laubblöcke. Die relativen Koordinaten der entfernten Blätter werden kompakt pro Chunk gespeichert (`DormantFoliageAttachment`, gebunden an den zugehörigen Baumstamm). Fichten behalten ihre Nadeln!
  * **Frühling (Neuaustrieb):** Steigt die Temperatur wieder, wachsen die gespeicherten Blätter schrittweise nach – **nur sofern der zugehörige Stamm noch existiert** (gefällte Bäume erzeugen keine schwebenden Blätter!).
* **Feuchtigkeits-Schutzzone & Sommer-Trockengras:**
  * Gras und Vegetation innerhalb eines Feuchte-Radius (z. B. 4–5 Blöcke) um Wasser / `meltwater` bleiben grün und schwer entflammbar.
  * Trockenes Gras außerhalb dieses Radius färbt sich über Client-Colormap **gelb** und wird im Sommer brennbar.
* **Wind-Waldbrände:**
  * Sommer-Blitze entzünden trockenes gelbes Gras & Vegetation.
  * Feuer breitet sich als **Flächenbrand über Gras, Bäume und ungeschütztes Holz** bevorzugt in Windrichtung aus (Feuer-Spread-Mixin gewichtet Nachbarn über das Skalarprodukt mit dem Windvektor).
  * Wasser, `meltwater` und die feuchte Uferzone stoppen das Feuer zuverlässig.
* **Verkohlter Boden & Waldregeneration:**
  * Verbranntes Gras/Erde wandelt sich in `terraflux:charred_ground` um.
  * Auf `charred_ground` spawnen im Spätsommer automatisch biompassende Setzlinge und wachsen **3–4× schneller** als auf normalem Boden.
  * Mit der Zeit (bzw. bei Regen/Baumwachstum) regeneriert sich `charred_ground` wieder zu normalem `minecraft:grass_block`.

---

## 3. Entwicklungs-Roadmap (vertikale, spielbare Meilensteine)

### Phase 0 – Fundament & Dev-Setup
* Gradle-Projekt mit Fabric Loom (`1.21.1`, Java 21, Mojang Mappings + Parchment).
* Basis-Package-Struktur (`core/` + `fabric/`), JSON/TOML-Config, World-`SavedData` & Chunk-Attachment-Infrastruktur.
* Debug- & Test-Commands: `/terraflux season set <spring|summer|fall|winter>`, `/terraflux wind set <angle> <speed>`, `/terraflux temp`, `/terraflux debug overlay`.
* **Done-Kriterium:** Mod startet sauber im Client & Dedicated Server, Commands & Config funktionieren, Unit-Tests für `core/` laufen über `./gradlew test`.

### Phase 1 – Jahreszeiten, Wind & Herbst-Loop
* `SeasonState`, Höhen-Temperaturformel, `WindState` + S2C-Networking.
* Laubverfärbung (`BlockColor`) nach lokaler Temperatur + immergrüne Nadelbaum-Ausnahme.
* `DormantFoliageAttachment`: Laubabwurf (kahle Bäume) im Spätherbst + Neuaustrieb im Frühling.
* `terraflux:leaf_pile` + Windverwehung hinter Hindernissen + Fallschutz-Mechanik.
* **Done-Kriterium:** Ein Berg verfärbt sich sichtbar von oben nach unten, Laub fällt, sammelt sich hinter Wänden, fängt Stürze ab und wächst beim Wechsel auf Frühling wieder nach.

### Phase 2 – Winter & Lawinen-Engine (Core-Highlight)
* Wachstumsstopp für Feldfrüchte/Setzlinge im Winter.
* Schneesäulen > 8 Schichten (`snow_block` + `snow`), Schneeverwehung (Luv blank / Lee hoch).
* `AvalancheScheduler`: `diff >= 2`-Regel, budgetierte Queue, Baumstamm-Stopper (`#minecraft:logs`), Schneeball-Trigger (`+1` Schicht).
* Flachdach-Einsturz bei Schicht 8 (mit Stützweiten-Check + Vorwarnung bei 6–7) & Steildach-Abrutschen.
* Blizzard-Wetter (Nebel, schräge Partikel, Frostherzen, 2× Hungerverbrauch).
* **Done-Kriterium:** Ein verschneiter Berghang baut sich über Stürme zu einem instabilen Profil (`12..19`) auf, ein Schneeball löst eine ruckelfreie Lawine aus, Bäume stoppen sie, eine gerodete Schneise begräbt ein Haus.

### Phase 3 – Wärme, Eis & Frühlings-Hydrologie
* Wärmequellen (Fackeln schmelzen Schnee & halten Wege frei).
* Gewässerfrost Ufer→Mitte, `terraflux:thin_ice` (Risse beim Sprinten), `terraflux:thick_ice` (Boot-Highway) + Auftauen.
* Schräge Sonnenschatten-Schmelze via 3D-Sonnenvektor-Raycast.
* `terraflux:meltwater` (Level 1–8), bergab fließende Simulation, Flusspegel-Überschwemmung (spült Crops weg) & Lawinenteich.
* **Done-Kriterium:** Im Frühling bleiben exakte Gebäudeschatten als Schnee liegen, Schmelzwasser lässt Flüsse über Felder treten, und der Lawinenhaufen am Haus wird zum Teich.

### Phase 4 – Sommer, Waldbrand & geschlossener Kreislauf
* Volumenabhängige Sommer-Verdunstung (kleine Teiche weg, Fluss sinkt leicht, tiefer Lawinenteich überlebt).
* Feuchtigkeits-Schutzzone um Wasser + gelbes Trockengras.
* Gewitter-Blitze + windgetriebener Flächenbrand (gestoppt von Wasser/Feuchte).
* `terraflux:charred_ground` + automatische, beschleunigte Waldregeneration + Bodenerholung zurück zu Gras.
* **Done-Kriterium:** Der komplette 4-Jahreszeiten-Kreislauf aus dem Reel läuft einmal vollständig ohne Eingriff durch und landet im nächsten Herbst wieder bei einem neuen Wald.

### Phase 5 – Chunk-Catch-up, Balancing & Polish
* Lazy Catch-up beim Laden alter Chunks (`lastSimulatedTick`).
* Performance-Profiling (TPS-Messung bei großem Lawinen- & Schmelzwasser-Stress).
* Komfort-Configs (z. B. `roofCollapseEnabled`, `wildfireDestroysPlayerBlocks`, `seasonLengthDays`, `avalancheBudgetPerTick`).
* Sound-Design & Partikel-Feinschliff, Dedicated-Server-/Multiplayer-Test.

### Phase 6 (Zukunft) – MultiLoader & neuere Minecraft-Versionen
* `core/` in ein echtes `common/`-Gradle-Subprojekt auslagern.
* Dünnes `neoforge/`-Subprojekt anbinden (da bereits Mojang Mappings genutzt werden, minimaler Aufwand).
* Portierung auf neuere Minecraft-Versionen (z. B. 1.21.4+ / 26.x).

---

## 4. Konfigurierbare Balancing-Defaults (Startwerte)

| Parameter | Startwert (Vorschlag) | Zweck |
| :--- | :--- | :--- |
| `seasonLengthDays` | `12` Ingame-Tage | 1 Jahr = 48 Tage (~16 h Spielzeit) |
| `altitudeLapseRate` | `0.015` / Block über `Y=63` | Deutlicher Berg-Tal-Gradient |
| `flatRoofBreakLayers` | `8` Schichten | Wie im Reel; Vorwarnung ab `6` |
| `roofSupportRadius` | `1` Block | Nur ungestütztes Mittelfeld bricht ein |
| `avalancheDiffThreshold` | `2` Schichten | Exakte Reel-Regel |
| `avalancheBudgetPerTick` | `96` Transfers | Konstante 20 TPS auch bei Großlawinen |
| `snowToMeltwaterRatio` | `2` Schichten → `1` Level | Realistische Teiche ohne Welt-Sintflut |
| `waterMoistureRadius` | `4` Blöcke | Grüner, feuerfester Rand an Teichen/Flüssen |
| `charredGrowthMultiplier` | `3.5×` | Schnelle Waldregeneration bis zum Herbst |

---

## 5. Festgelegte Rahmenbedingungen
1. **Java 21 lokal:** `openjdk-21-jdk-headless` (`21.0.13.1`) ist installiert; Gradle ist ressourcenschonend konfiguriert (`-Xmx2G`, max. 2 Worker, kurzer Daemon-Idle-Timeout).
2. **Dach-Einsturz-Material:** Nur **Holz-Flachdächer** (`#terraflux:collapsible_roofs`: Bretter/Holz-Slabs) brechen bei 8 Schneeschichten im ungestützten Mittelfeld ein; Stein-/Ziegeldächer bleiben stabil.
3. **Vanilla-Stil:** Strikter Vanilla-Ansatz ohne eigene Bau-/Schutz-Items oder Zusatzwerkzeuge – nur die notwendigen Welt-Simulationsblöcke (`leaf_pile`, `meltwater`, `thin_ice`, `thick_ice`, `charred_ground`).

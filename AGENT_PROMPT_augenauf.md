# Auftrag: Android-Wecker-App „Augenauf“ – für Menschen mit Sehschwäche

Du bist ein Coding-Agent (Claude Code / OpenCode o. ä.). Baue die unten beschriebene Android-App **vollständig ohne physisches Gerät, ohne Emulator-Pflicht und ohne ADB**. Gebaut wird ausschließlich über **GitHub Actions**. Der Nutzer installiert die APK selbst auf seinem Telefon (Pixel, aktuelles Android).

Arbeite in Meilensteinen (Abschnitt 11). Jeder Meilenstein endet mit einem grünen CI-Lauf und einer installierbaren APK. Frag nach, bevor du Annahmen triffst, die schwer rückgängig zu machen sind.

---

## 0. Repo & Rahmen

- Lege ein **neues GitHub-Repo** an: `RideMyByte/augenauf` (öffentlich). Nutze `gh repo create`.
- **Lizenz: AGPL-3.0** (`LICENSE` mit vollem Lizenztext, SPDX-Header `AGPL-3.0-or-later` in Quelldateien, Hinweis in README und im „Über“-Screen der App inkl. Link zum Quellcode).
- App-Name: **Augenauf**, `applicationId`: `de.ridemybyte.augenauf`
- Sprache: Kotlin, UI: Jetpack Compose (Material 3). Single-Module-App (`:app`), manuelle DI ist okay.
- App-UI auf Deutsch (`values/strings.xml`), Englisch optional später.
- README auf Deutsch: Zweck, Screenshots (aus Screenshot-Tests), Installationsweg, alle Berechtigungen mit Begründung.

### Versionen – SELBST VERIFIZIEREN
Recherchestand 29.11.2026 (Referenz: Googles `android/nowinandroid`-Repo, Stand Okt. 2026; Media3-Release-Notes; Git-Tags der Actions). **Prüfe vor dem Festschreiben selbst, ob es neuere stabile Versionen gibt und ob die Kombination zusammenpasst. Rate keine Versionen.**

| Komponente | Recherchierter Stand |
|---|---|
| Android Gradle Plugin | 9.3.2 – AGP 9 bringt eingebautes Kotlin mit → **kein** `org.jetbrains.kotlin.android`-Plugin anwenden, nur `org.jetbrains.kotlin.plugin.compose` |
| Gradle Wrapper | 9.7.1 |
| Kotlin | 2.3.0 |
| compileSdk / targetSdk | 37 / 36 |
| minSdk | 33 (Android 13, nötig für mehrstufige Taschenlampen-Helligkeit; Nutzer hat aktuelles Pixel). Wenn du niedriger gehst, Torch-Dimmen sauber per Versionsprüfung kapseln. |
| Media3 (ExoPlayer) | 1.11.1 |
| GitHub Actions | `actions/checkout@v7`, `actions/setup-java@v6`, `gradle/actions/setup-gradle@v6`, `actions/upload-artifact@v7` |

Gradle-Wrapper-Dateien (`gradlew`, `gradle/wrapper/gradle-wrapper.jar`) gehören ins Repo.

---

## 1. Build ohne Gerät (CI)

Workflow `.github/workflows/build.yml`:
1. Trigger: push, pull_request, `workflow_dispatch`, Tags `v*`.
2. JDK 17 (Temurin), Gradle-Cache über `setup-gradle`.
3. `./gradlew lint testDebugUnitTest assembleDebug assembleRelease`
4. **Signieren mit festem Keystore** aus GitHub-Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). Grund: Ohne festen Schlüssel signiert jeder Runner anders → Updates lassen sich nicht über die alte Version installieren. README erklärt einmalige Keystore-Erzeugung per `keytool` und das Eintragen der Secrets. Fehlen Secrets: Release-Signierung überspringen, nicht fehlschlagen.
5. APK als Artifact; bei Tag `v*` zusätzlich GitHub Release mit APK (für Update-Apps wie Obtainium).
6. `versionCode` aus `github.run_number`.

### Testen ohne Gerät
- **JVM-Unit-Tests** für die gesamte Logik: Muster-/Intervallberechnung (alle Modi), Sommerzeitwechsel, Wochentage, Feiertage, Zustandsautomat, Lautstärke-, Licht- und Farbkurven, HA-Rampen-Zeitplan, Statistik-Aggregation.
- **Screenshot-Tests** der Compose-Screens (z. B. Roborazzi + Robolectric, Version prüfen) als CI-Artifact. Pflicht: Alarm-Screen in Font-Scale 1.0 / 1.5 / 2.0 und in mehreren Dringlichkeitsstufen (Farbverlauf, s. 3.8).
- In der App: Button **„Probealarm in 1 Minute“** (mit verkürztem Muster), damit der Nutzer ohne ADB auf dem Gerät testen kann.

---

## 2. Kernkonzept: Aufstehzeit + Muster statt 30 Einzelwecker

Der Nutzer legt **Aufstehzeiten** an. Jede Aufstehzeit hat ein **Muster**:

```
Aufstehzeit (Soll):     08:00
Vorlauf:                30 min        → erster Weckreiz 07:30
Intervall-Modus:        linear | verdichtend | frei
Lautstärkekurve:        leise → laut, bei Soll-Zeit 100 %  (linear / exponentiell / Stufen)
Quelle je Phase:        z. B. Vorlauf = Radio, ab Soll-Zeit = lauter Piepton
Nach Soll-Zeit:         Snooze erlaubt? max. N mal, Intervall X min, volle Lautstärke
Wochentage:             frei wählbar
Ausnahmen:              „Morgen aussetzen“, Feiertage NRW überspringen (offline berechnet)
Licht:                  HA-Lampe / Display / Taschenlampen-LED – je einzeln an/aus, mit eigener Startzeit
Wichtiger Tag:          ja/nein → Beenden nur per NFC
```

### 2.1 Intervall-Modi
1. **Linear:** fester Abstand, z. B. alle 10 min.
2. **Verdichtend (Standard):** Abstände werden zur Soll-Zeit hin kürzer. Parameter: erster Abstand, Faktor (z. B. 0,7), Mindestabstand (z. B. 3 min). Auf ganze Minuten runden, Duplikate entfernen, letzter Reiz immer exakt zur Soll-Zeit. Beispiel, das ungefähr herauskommen soll: `07:30, 07:40, 07:45, 07:50, 07:53, 07:56, 08:00`.
3. **Frei:** Nutzer gibt die Zeitpunkte als Liste relativ zur Soll-Zeit ein (z. B. −30, −20, −15, −10, −7, −4, 0).

Im Editor eine **große Vorschau** der berechneten Uhrzeiten als Zeitleiste, inkl. Lautstärke und Farbe je Reiz.

### 2.2 Sonstiges
- Mehrere Muster als Vorlagen („Arbeitstag“, „Frühschicht“, „Wochenende“).
- Intern ist genau **ein** System-Alarm aktiv: der nächste Weckreiz. Nach jedem Reiz plant die App den nächsten.
- Datenhaltung: Room oder DataStore + kotlinx.serialization (wähle, begründe kurz). **Export/Import als JSON**.

### 2.3 Zustandsautomat einer Weckung
`GEPLANT → VORLAUF_KLINGELT → VORLAUF_SCHLUMMERT → … → SOLL_KLINGELT → (SNOOZE_NACH_SOLL)* → BEENDET → WACH_CHECK → ERLEDIGT`
Als reine Kotlin-Klasse ohne Android-Abhängigkeiten, vollständig unit-getestet.

---

## 3. Barrierefreiheit (wichtigstes Feature)

Der Nutzer hat ca. −6 Dioptrien und sieht morgens ohne Brille weder die Uhrzeit noch, ob er „Schlummern“ oder „Beenden“ trifft.

1. **Unterschiedliche Gesten, nicht nur unterschiedliche Positionen:**
   - Schlummern = irgendwo auf den großen oberen Bereich tippen (≈ 70 % des Bildschirms) – oder Lautstärketaste.
   - Beenden = langes Drücken (≈ 2 s) oder Wischen auf eigener Fläche unten, mit Füllanimation + Vibration.
   - Konfigurierbar, aber diese Defaults.
2. **Sprachausgabe (TTS) nach jeder Aktion**, z. B. „Geschlummert. Es ist 7 Uhr 40. Nächster Wecker 7 Uhr 45. Aufstehen um 8.“ bzw. „Wecker beendet. Es ist 8 Uhr 2.“ Abschaltbar, eigene Lautstärke.
3. **Unterschiedliche Vibrationsmuster:** Schlummern kurz-kurz, Beenden lang.
4. **Riesige Uhrzeit** (volle Bildschirmbreite), maximaler Kontrast, keine dünnen Schriften.
5. Physische Bedienung: Lautstärketasten = Schlummern (konfigurierbar); optional „Handy umdrehen = Schlummern“.
6. TalkBack-tauglich: contentDescriptions, große Touch-Ziele, Test mit Font-Scale 2.0.
7. **Beenden vor der Soll-Zeit** nur mit deutlicher Bestätigung (zweiter Schritt, gesprochen + groß: „Wirklich beenden? Es ist erst 7:40 – Aufstehen 8:00“). Default: beendet nur den Vorlauf, der Soll-Wecker bleibt aktiv (Option: alles beenden).
8. **Hintergrundfarbe nach Dringlichkeit:**
   - Verlauf **Grün (erster Reiz) → Gelb → Rot (Soll-Zeit erreicht)**, berechnet aus der Position zwischen erstem Reiz und Soll-Zeit. Nach der Soll-Zeit: Rot, optional langsam pulsierend.
   - Farbe nie alleiniger Informationsträger: zusätzlich **Helligkeit/Sättigung** steigend und ein großer Text „noch 15 min“ / „JETZT AUFSTEHEN“.
   - **Alternative Farbskalen** für Rot-Grün-Schwäche (z. B. Blau → Orange) wählbar.
   - **Blendschutz:** Helligkeit des Hintergrunds an die Display-Lichtrampe (Abschnitt 6.2) koppeln; zu Beginn gedämpft, nie schlagartig grell.
   - Uhrzeit-Textfarbe passt sich für ausreichenden Kontrast an (Kontrastverhältnis berechnen, Unit-Test).

---

## 4. Wichtige Tage: Beenden nur per NFC

- Nutzer registriert einen oder mehrere NFC-Tags (UID speichern).
- „Wichtiger Tag“ aktiv → Beenden nur durch Scan eines registrierten Tags; Schlummern weiterhin per Tippen.
- `NfcAdapter.enableReaderMode` im Vordergrund des Alarm-Screens.
- **Notausstieg** (Tag verloren, NFC aus): z. B. 60 s gedrückt halten + gesprochene Warnung oder lange Zahlenfolge. Pflicht.
- NFC beim Planen deaktiviert → Warnung am Vorabend (zusammen mit der Einschlaf-Erinnerung, 8.2).

---

## 5. Weckton-Quellen

- **Piepen** (synthetisch oder mitgelieferte Datei), **Melodie** (mitgelieferte freie Sounds mit kompatibler Lizenz + eigene Datei über den Dateiauswahldialog), **Internetradio**, **HA-Media-Player** (Abschnitt 7.2).
- Radio über Media3/ExoPlayer mit Audio-Attributen `USAGE_ALARM` (Alarm-Lautstärkekanal, kommt durch „Nicht stören“).
- **Senderauswahl über die offene Radio-Browser-API** (radio-browser.info, Endpunkt `/json/stations/search`, Wiedergabe über das Feld `url_resolved`; Server-Mirror laut API-Doku dynamisch ermitteln, sinnvollen User-Agent senden). **Keine Stream-URLs fest einbauen, die du nicht selbst verifiziert hast.** WDR 2 (inkl. Regionalvarianten wie Ruhrgebiet), WDR 4, WDR 5 sollen über die Suche auffindbar sein; zusätzlich manuelle URL-Eingabe. Favoriten lokal speichern.
- **Pflicht-Fallback:** Liefert der Stream nicht binnen ~10 s Ton oder bricht ab → sofort lokaler Piepton/Melodie. Ein Wecker darf nie still bleiben.
- Fade-in entsprechend Lautstärkekurve.

---

## 6. Licht-Wecken (alle Quellen einzeln optional)

Jede Lichtquelle hat eigene Einstellungen: an/aus, Startzeit relativ zur Soll-Zeit (Standard −20 min), Zielhelligkeit, Kurve (linear/exponentiell, da Helligkeit logarithmisch wahrgenommen wird).

### 6.1 Home-Assistant-Lampe
- Einstellungen: HA-URL (lokal, z. B. `http://192.168.x.x:8123`), Long-Lived Access Token, Auswahl einer oder mehrerer dimmbarer Lampen (Liste über `GET /api/states`, gefiltert auf `light.*`).
- Steuerung: `POST /api/services/light/turn_on`, Header `Authorization: Bearer <token>`, JSON `{"entity_id": "...", "brightness_pct": N, "transition": S}`.
- **Rampe in Stufen** (z. B. alle 30–60 s ein Aufruf mit kurzer Transition), weil nicht jede Lampe/Integration lange Übergänge unterstützt. Option: „ein Aufruf mit langer Transition“.
- Optional Farbtemperatur warm → neutral, wenn die Lampe es kann.
- **Nur zu Hause:** vorher `GET /api/` mit kurzem Timeout. Nicht erreichbar → still überspringen, Wecker läuft normal. Keine SSID-Abfrage (bräuchte Standortberechtigung).
- Beim Beenden optional: Lampe so lassen / auf Wert X / aus.

### 6.2 Display als Lichtquelle (optional)
- Alarm-Screen (und optional ein „Dämmerungs-Screen“ schon vor dem ersten Ton) setzt per `WindowManager.LayoutParams.screenBrightness` die Fensterhelligkeit und füllt den Bildschirm mit warmweißer Fläche, die langsam heller wird. Keine `WRITE_SETTINGS`-Berechtigung nötig.
- Bildschirm muss dabei an bleiben (`FLAG_KEEP_SCREEN_ON` bzw. `setShowWhenLocked`/`setTurnScreenOn`).
- Mit der Dringlichkeitsfarbe (3.8) kombinieren: Licht-Phase = warmweiß, ab erstem Ton Übergang in die Dringlichkeitsfarbe.

### 6.3 Taschenlampen-LED (optional)
- Ab Android 13 mehrstufig per `CameraManager.turnOnTorchWithStrengthLevel()`. Unterstützung **zur Laufzeit prüfen**: `CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL > 1`. Sonst Fallback: nur ein/aus (dann erst zur Soll-Zeit oder gar nicht – Nutzer wählt).
- Keine Kameraberechtigung nötig (laut AOSP-Doku); selbst verifizieren.
- Hinweis in der UI: Die LED sitzt auf der Rückseite → nur sinnvoll, wenn das Handy umgedreht oder im Ständer liegt. Optional automatisch nur aktivieren, wenn der Lagesensor „Display nach unten“ meldet.
- Wärme/Akku beachten: maximale Leuchtdauer begrenzen (z. B. 30 min), beim Beenden immer ausschalten, auch nach Absturz/Neustart des Services.

---

## 7. Home-Assistant-Integration (gemeinsam)

### 7.1 Verbindung
- Eine HA-Verbindung für Licht und Media Player. „Verbindung testen“-Button.
- Token sicher speichern (Android-Keystore-basierte Verschlüsselung; prüfe die aktuell empfohlene Lösung, da einzelne AndroidX-Security-Bibliotheken als veraltet gelten können).
- Cleartext-HTTP nur für private IP-Bereiche/`.local` per Network-Security-Config.

### 7.2 Media Player (optional)
- Auswahl eines `media_player.*` (z. B. Lautsprecher im Schlafzimmer).
- Radio-Stream oder Ton dort abspielen (`media_player.play_media` mit Stream-URL; Lautstärke per `media_player.volume_set` entsprechend der Lautstärkekurve). Exakte Service-Parameter in der HA-Doku verifizieren.
- **Sicherheitsnetz:** Das Handy bleibt immer der Wecker. Mindestens ab der Soll-Zeit klingelt zusätzlich das Handy selbst (abschaltbar nur für Vorlauf-Reize). Ist HA nicht erreichbar oder meldet der Player nicht `playing` binnen ~15 s → sofort Handy-Ton.
- Beim Schlummern/Beenden: HA-Player pausieren/stoppen.

### 7.3 Später optional
- Beim Beenden HA-Script/Szene auslösen; nächste Weckzeit per Webhook an HA melden.

---

## 8. Kernfunktionen rund ums Wecken

### 8.1 Wach-Check
- X Minuten nach dem Beenden (Standard 5 min, einstellbar, pro Muster an/aus) großer Screen „Bist du wach?“ mit TTS.
- Bestätigung per langem Drücken (gleiche Geste wie Beenden). Ohne Bestätigung binnen 60 s → Weckton erneut, volle Lautstärke.
- Bei „Wichtiger Tag“ optional Bestätigung per NFC.

### 8.2 Einschlaf-Erinnerung
- Abends Benachrichtigung „Zeit fürs Bett“, berechnet aus der **nächsten Soll-Aufstehzeit** minus gewünschter Schlafdauer (Standard 8 h) minus Einschlafpuffer (Standard 20 min). Beides einstellbar.
- Bezugspunkt einstellbar: Soll-Zeit oder erster Weckreiz.
- Enthält: nächste Aufstehzeit groß, Muster-Name, Warnungen (NFC aus, HA nicht erreichbar, Berechtigung fehlt, Akku niedrig).
- Aktionen: „Morgen aussetzen“, „Später erinnern (15 min)“.

### 8.3 Statistik (ohne Sensoren)
- Lokal gespeichert, nur aus Weck-Ereignissen: Anzahl Schlummern, Zeitpunkt des Beendens relativ zur Soll-Zeit, Wach-Check bestanden/nicht, verpasste Reaktionen, abends Zeitpunkt der Einschlaf-Erinnerung und ob sie weggeklickt wurde.
- Ansichten: Woche/Monat, Durchschnitt Schlummern pro Morgen, Trend „pünktlich aufgestanden“. Große, kontrastreiche Diagramme, Werte zusätzlich als Text.
- Export als CSV (zusammen mit dem JSON-Backup).
- **Keine Schlafanalyse:** Keine Bewegungs- oder Mikrofonaufzeichnung in der Nacht. Nicht implementieren, nicht vorbereiten.

### 8.4 Widget
- Großes Homescreen-Widget: nächste Aufstehzeit, Knopf „Morgen aussetzen“.

---

## 9. Zuverlässigkeit (kritisch)

Verifiziere die aktuellen Android-Vorgaben selbst in der offiziellen Doku. Stand der Recherche:
- Planen mit `AlarmManager.setAlarmClock()`.
- Berechtigung `USE_EXACT_ALARM` (für Wecker-/Kalender-Apps vorgesehen, bei Installation gewährt); zusätzlich `canScheduleExactAlarms()` prüfen.
- Alarm-Screen per Notification mit **Full-Screen-Intent**; seit Android 14 ist `USE_FULL_SCREEN_INTENT` auf Anruf- und Wecker-Apps beschränkt → `NotificationManager.canUseFullScreenIntent()` prüfen, sonst `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`.
- Foreground-Service mit korrektem `foregroundServiceType` während des Klingelns (prüfen, welcher Typ für Wecker korrekt ist).
- Neu planen nach `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`.
- `POST_NOTIFICATIONS` anfragen.
- **Einrichtungs-Check-Screen („Ampel“)**: grün/rot für exakte Alarme, Full-Screen-Intent, Benachrichtigungen, Akku-Optimierung, NFC, HA-Erreichbarkeit, Torch-Dimmbarkeit – jeweils mit Knopf direkt in die Einstellung.
- Keine Reaktion für 5 min → Eskalation: volle Lautstärke, lokaler Piepton, unabhängig von der gewählten Quelle.
- Fehler in optionalen Modulen (Radio, HA, LED, TTS) dürfen den Weckton nie verhindern – jedes Modul in eigenem try/catch mit Fallback, unit-getestet.

---

## 10. Abgrenzung (nicht bauen)

- Schlafanalyse, Bewegungs-/Mikrofonaufzeichnung, Schlafphasen, Smart-Wake.
- Tracking, Analytics, Werbung, Google-Play-Services-Zwang.
- Netzwerkzugriffe außer Radio-Browser, Radio-Streams und HA.

---

## 11. Meilensteine

1. **M1 – Gerüst & CI:** Repo, AGPL-Lizenz, Gradle-Setup, Compose-Startscreen, Workflow baut signierte APK, Release bei Tag, README-Grundgerüst.
2. **M2 – Kernlogik:** Datenmodell, alle Intervall-Modi, Planer, Zustandsautomat, Lautstärke-/Farb-/Lichtkurven – vollständig unit-getestet.
3. **M3 – Alarm funktioniert:** `setAlarmClock`, Full-Screen-Alarm-Screen mit Gesten, TTS, Vibration, Dringlichkeitsfarbe, lokaler Piepton, Probealarm, Einrichtungs-Check, Neu-Planen nach Boot, Wach-Check. → **erste nutzbare Version**.
4. **M4 – Muster-Editor** mit Vorschau-Zeitleiste, Vorlagen, Feiertage, Export/Import.
5. **M5 – Radio** über Radio-Browser + Fallback.
6. **M6 – Licht:** Display-Rampe und Taschenlampen-LED.
7. **M7 – Home Assistant:** Lampe + Media Player inkl. Sicherheitsnetz.
8. **M8 – NFC** für wichtige Tage inkl. Notausstieg.
9. **M9 – Einschlaf-Erinnerung, Statistik, Widget.**

Nach jedem Meilenstein: kurze Zusammenfassung, **konkrete Test-Checkliste für das Gerät** und Link zur APK.

## 12. Regeln für dich als Agent

- Keine Versionen, URLs, API-Endpunkte, Service-Parameter oder Berechtigungsnamen aus dem Gedächtnis übernehmen, ohne sie zu prüfen (offizielle Doku, Maven-Metadaten, Release-Notes). Was du nicht prüfen kannst → `docs/OFFENE_FRAGEN.md`.
- Kleine, nachvollziehbare Commits. CI nach jedem Push grün.
- Alle mitgelieferten Sounds/Assets mit AGPL-kompatibler Lizenz, Quelle in `docs/ASSETS.md`.

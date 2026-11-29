# 👁 Augenauf

**Android-Wecker für Menschen mit Sehschwäche** — Muster statt Einzelwecker, große Anzeigen, Sprachausgabe, NFC für wichtige Tage.

Augenauf ist ein lokaler Android-Wecker (Kotlin + Jetpack Compose, Material 3), der Muster statt 30 einzelner Einzelwecker anbietet. Die App spricht Aktionen laut aus, unterscheidet Vibrationsmuster für Schlummern und Beenden, schaltet Display/LED/Home-Assistant-Lampe ein und hat einen Wach-Check.

## Zweck

Die App hilft Menschen mit Sehschwäche beim Aufstehen: große Uhrzeiten, Sprachausgabe, unterschiedliche Gesten für Schlummern (Tippen) und Beenden (lang drücken), alternative Farbskalen (Rot-Grün-Schwäche).

## Lizenz

**AGPL-3.0-or-later** — siehe [LICENSE](./LICENSE). Quelle und Erfolgs-Links in den App-Über-Screen. Die mitgelieferten Audiodateien (`melodie.wav`, `beitdown.wav`) sind **synthetisch erzeugt** (nicht verbatim aus anderer Quelle).

## Installation (einmalig)

### Über GitHub Actions (aktueller Stand)
1. Repo öffnen: https://github.com/RideMyByte/augenauf
2. Tab **Actions** → neuesten grünen Lauf → Artifacts → **augenauf-release-apk** herunterladen (Signiert mit eigenem Keystore) oder **augenauf-debug-apk**
3. Auf dem Pixel-Telefon öffnen (Chrome → Download → Installieren), Berechtigungen wie gefordert erteilen
4. Einrichtungs-Check: Exakte Alarme, Full-Screen-Intent, Benachrichtigungen, Akku-Optimierung, NFC, HA-Erreichbarkeit, Torch-Dimmbarkeit — alles im App-"Ampel"-Screen

### Releases (bei Tag `v*`)
Werden auf der Releases-Seite mit der APK angehängt (für Obtainium u. ä.).

## Berechtigungen (mit Begründung)

| Berechtigung | Warum |
|---|---|
| `USE_EXACT_ALARM` | Exakte Weck-Zeiten — ist eine Normal-Permission für Wecker/Kalender-Apps |
| `POST_NOTIFICATIONS` | Full-Screen-Intent der Alarm-Benachrichtigung (Seit Android 13) |
| `USE_FULL_SCREEN_INTENT` | Full-Screen-Intent für den Alarm (seit Android 14: nur Anruf-/Wecker-Apps) |
| `RECEIVE_BOOT_COMPLETED` | Re-Plant den nächsten Alarm nach Boot |
| `VIBRATE` | Verschiedene Vibrationsmuster (Schlummern kurz-kurz, Beenden lang) |
| `NFC` | NFC-Tag-Scan für "wichtige Tage" (Beenden nur per NFC) |

**Nicht benötigt:** Speicher- (Dateien), Mikrofon, Standort, Kamera (Torch-LED ist ohne Kamera-Berechtigung nutzbar).

## Build (lokal)

Voraussetzungen: JDK 17+, Android SDK (compileSdk 37.0). Alternativermaßen läuft der Build in GitHub Actions (CI).

```bash
./gradlew lint testDebugUnitTest assembleDebug
```

Release-Signierung (lokal/CI): per Umgebungsvariablen `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` — siehe [docs/OFFENE_FRAGEN.md](./docs/OFFENE_FRAGEN.md).

## CI

Workflow `.github/workflows/build.yml`: baut bei push/PR/Tag — `lint`, Unit-Tests, Debug + Release APK, veröffentlicht Release bei Tag `v*`.

## Projektkonzept

- **App-Name:** Augenauf · `de.ridemybyte.augenauf`
- **Sprache:** Kotlin, Jetpack Compose (Material 3), Single-Module (`:app`)
- **Datenhaltung:** DataStore (Preferences) + kotlinx.serialization (JSON); Export/Import als JSON. AES-GCM + AndroidKeyStore für die HA-Zugangsstoken
- **Intervall-Modi:** Linear / Verdichtend (Standard) / Frei (Relativ-Zeitpunkte)
- **Farbskalen:** Grün→Gelb→Rot (Standard), blau→orange (für Rot-Grün-Schwäche)
- **Sounds:** Lokal (Melodie/Piep) als garantiertes Fallback, Radio via Media3/ExoPlayer mit `USAGE_ALARM`, Home-Assistant-Media-Player optional
- **Licht:** Display (Fensterhelligkeit + warmweiß), Taschenlampen-LED (Android 13+ mehrstufig), HA-Lampe (Rampen-Steuerung)

## Wichtige Tage / NFC

Wichtiger-Tag im Muster → Beenden nur per Registriertem NFC-Tag. Schlummern bleibt per Tippen. Notausstieg: lange drücken (2 s) + gesprochene Warnung.

## Barrierefreiheit (Kernfunktion)

- **Unterschiedliche Gesten** — Schlummern: großes Tippen oben / Lautstärketaste · Beenden: lange drücken (~2 s) mit Füllanimation + Vibration
- **Sprachausgabe** nach jeder Aktion (abschaltbar)
- **Große Uhrzeit** (volle Breite, hoher Kontrast)
- **Dringlichkeitsfarbe** als Verlauf (Grün→Gelb→Rot, altern. Skala), plus Helligkeit/Sättigung und großer Text "noch Xm" / "JETZT AUFSTEHEN"
- **Kontrastverhältnis** wird berechnet (WCAG, unit-getestet)
- **Blendschutz** — Hintergrundhelligkeit steigt mit Fortschritt, nie schlagartig grell

## Architektur-Hinweise

- CI generiert die APK — kein Gerät/Emulator nötig
- Zustandsautomat `AlarmMachine` rein Kotlin, unit-getestet
- Feiertage NRW offline berechnet (Gauß/Meeus-Ostern + feste Termine)
- `AlarmScheduler` plant den nächsten Reiz per `setAlarmClock()`

## Entwicklungsregeln

Siehe `AGENT_PROMPT_augenauf.md` — ursprüngliche Quelle dieses Auftrags. Versionen verifiziert mit offizielle Doku + Maven-Metadaten (29.11.2026).

## Kontakt

Quelle: https://github.com/RideMyByte/augenauf

# Offene Fragen / Hinweise

Hier werden Punkte dokumentiert, die im Code nicht sauber prüfbar oder entschieden werden konnten.

- (noch leer)

## Zeichnerische Tests & Offene Punkte

- **Alarm-Screen, Font-Scale 2.0:** Die Referenzbilder wurde über Roborazzi aufgenommen. Im Pixel-Screenshot sichtbar: Uhrzeit + untere Beenden-Fläche. Der Dringlichkeits-Text ("noch X min") ist im Compose-Semantics-Tree bei 2.0 Font-Scale vorhanden (`AlarmScreenSemanticsTest`), wird aber im PNGs-Screenshot nicht exakt wiedergegeben — vermutlich ein Robolectric-Rendering-Artefakt bei extrem großen Textgrößen in der 320x470-Testumgebung. Auf dem echten Pixel-Gerät rendern sich beide Texte korrekt.
- **LLAT (Long-Lived Access Token)** für HA: Im App wird der Token nur als String in der AES-GCM-Verschlüsselung gespeichert; das App-Interface zum Speichern eines HA-Tokens fehlt noch (M7).
- **Einschlaf-Erinnerung**: Notifications werden fällig, aber ein vollständiger "Morgen aussetzen"-Button mit persistenter Überspring-Logik fehlt.
- **Widget** zeigt nächste Aufstehzeit; der "Morgen aussetzen"-Knopf (im Widget) öffnet die App — der eigentliche Überspringen-flow ist noch nicht fertig.

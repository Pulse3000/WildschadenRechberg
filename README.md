# Wildschaden Rechberg (Android · Kotlin · Jetpack Compose · Material 3)

Saubere, direkt kompilierbare Android-Neuimplementierung in Kotlin auf Basis der Referenz-APK **`Wildschaden Rechberg (1).apk`** (100 % nativ mit Jetpack Compose, Room, CameraX & OSMDroid – keine WebView).

## Funktionsumfang
1. **Übersicht (`HomeScreen`)**: Hero-Banner für Rechberg & Umgebung, 4 Live-KPI-Karten (`Gesamt`, `Offen`, `In Bearbeitung`, `Erledigt`), eingebettete interaktive OSMDroid-Revierkarte mit animiertem Pin-Drop (`MarkerImpactRippleOverlay`), letzte Schäden, Wildart-Auswertung, Direktbenachrichtigung an Jagdpächter/Behörde und Schnellzugriff auf alle Werkzeuge.
2. **Neuen Wildschaden melden (`NeuerSchadenScreen`)**:
   - **Entwurfsspeicherung in Room (`DamageReportDraft`)** mit Wiederherstellungs-Banner.
   - **CameraX Live-Sucher (`CameraXDirectCaptureCard`)** direkt im Formular (Blitzlicht, 1x/2x/3x Zoom, Kamerawechsel, Verschluss-Animation) + Galerie-Import.
   - **Multimodale KI-Bilderkennung (`WildlifeDamageAnalyzer`)**: Klassifiziert Tierart, Schadensart, Schweregrad und Spurenbild per Gemini API (mit lokalem Offline-Heuristik-Fallback ohne API-Key).
   - **Geodaten & Spracheingabe**: GPS-Abruf, Spracheingabe (`de-DE`), Inline-Offline-Karte und Übernahme der GPS-Perimeter-Vermessung.
   - **BJagdG-Kostenschätzung**: Automatische Berechnung für Grünland (`Gering`/`Mittel`/`Schwer`) und Ackerfrüchte (`Mais`, `Weizen`, `Kartoffeln`, `Raps`, `Gerste`, `Zuckerrüben`).
3. **GPS-Schadensradius ablaufen (`SchadensradiusTrackerScreen`)**: Live-GPS-Tracking, manueller Eckpunkt-Modus und **Demo-Lauf-Simulation (~480 m²)** im Revier Rechberg; berechnet Polygonfläche (`m²` & Ar `a`), mittleren/maximalen Schadensradius und Umfang inkl. Zwischenablage-Messprotokoll.
4. **Revierkarte & Offline-Kacheln (`MapScreen`, `OfflineSyncScreen`, `OsmCacheManager`)**: Persistenter 350-MB-Kachelspeicher unter `filesDir/osmdroid/tiles`, Vorab-Download der gesamten Gemarkung Rechberg (Zoom 13–16) für Funklöcher sowie Revier-Netzwerkdiagnose.
5. **Wildschadensliste & Pächter-Kanban (`WildschaedenListScreen`, `PaechterKanbanScreen`, `DamageDetailDialog`)**: Volltextsuche, Status-Filter, CSV-Export per `FileProvider`, Status-Workflow (`Neu` → `In Bearbeitung` → `Erledigt`) und Nachkontrollen-Historie.
6. **KI-Revierexperte „Hubertus“ (`ChatScreen`, `ChatViewModel`)**: SSE-Streaming über Gemini mit automatischem **Offline-Expertenmodus** zu Trittsiegeln, Schwarzwild vs. Dachs, § 29 BJagdG (7-Tage-Meldefrist) und Jagd-/Schonzeiten BW.
7. **Sichtungen, Abschussliste, Checklisten, Statistiken & Admin-Einstellungen**: Vollständige Revier-Dokumentation mit Room-SQLite und DataStore-Einstellungen (Großschadens-Eskalationsschwelle, Koordinator-Kontakt).

## Lokale Konfiguration (`local.properties`)
Geheime API-Schlüssel werden **niemals** im Quellcode gespeichert. Kopiere [`local.properties.example`](local.properties.example) nach `local.properties` (bereits in `.gitignore` ausgeschlossen) und trage optional deine Schlüssel ein:

```properties
sdk.dir=/Pfad/zum/Android/Sdk
GEMINI_API_KEY=YOUR_GEMINI_API_KEY
GEMINI_MODEL=gemini-3.5-flash
OPENWEATHERMAP_API_KEY=YOUR_OPENWEATHERMAP_API_KEY
```

> **Offline-Fähigkeit ohne API-Keys:** Sowohl die KI-Fotoerkennung, der KI-Experte „Hubertus“ als auch die Wettererfassung (automatischer Fallback auf Open-Meteo) funktionieren ohne eingetragene API-Keys sofort lokal bzw. schlüsselfrei.

## Build & Tests ausführen
```bash
./gradlew assembleDebug testDebugUnitTest lintDebug
```
Das kompilierte Debug-APK liegt anschließend unter `app/build/outputs/apk/debug/app-debug.apk`.

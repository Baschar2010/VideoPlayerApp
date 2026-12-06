# Testdokumentation

**Stand:** 6. Dezember 2026 · **Version:** 1.0.2 (VersionCode 3)

Dieses Dokument trennt sauber zwischen dem, was **tatsächlich automatisiert geprüft wurde**, und dem, was **auf echter Hardware noch aussteht**. Es werden keine nicht durchgeführten Tests als bestanden behauptet.

---

## 1. Testumgebung

| Punkt | Wert |
|---|---|
| Betriebssystem | Windows (Build-Umgebung) |
| JDK | Temurin 21 |
| Android SDK | Plattform 36, Build-Tools 36.0.0 |
| Gradle | 8.14.3 (Wrapper) |
| Android Gradle Plugin | 8.13.2 |
| Kotlin | 2.0.21, KSP 2.0.21-1.0.28 |
| Einheitentests | JUnit 4.13.2, Robolectric 4.14.1, Room-Testing 2.6.1, Coroutines-Test 1.9.0 |
| Gerät/Emulator | **nicht vorhanden** |

Es war **kein Android-Gerät** angeschlossen und **kein Emulator** installiert. Daher fanden keine instrumentierten Tests (`connectedAndroidTest`) und keine manuellen Hardwaretests statt.

---

## 2. Ausgeführte Befehle und Ergebnisse

```bash
./gradlew testDebugUnitTest
# 45 Tests, 45 bestanden

./gradlew assembleDebug
# BUILD SUCCESSFUL

./gradlew assembleRelease
# BUILD SUCCESSFUL (R8 + Ressourcen-Shrinking)

apksigner verify --verbose app/build/outputs/apk/release/app-release.apk
# Verifies: true (v1, v2, v3)
```

**Release-Artefakt**

| Eigenschaft | Wert |
|---|---|
| Datei | `app-release.apk` |
| Größe | 3.648.997 Bytes |
| SHA-256 | `c62fca877acb087bb5b89890c13aa1360a5cb66b97a66bbc04a8fa906b1d9b24` |
| Signatur | v1 (JAR), v2, v3 |
| Zertifikat SHA-256 | `c0eeaa593a6cf60f376eb7c30d6fcb4ef5f3970a475790694e0edf3bc8638c85` |
| Paket | `com.baschar.videoplayer` |
| versionName / versionCode | `1.0.2` / `3` |
| minSdk / targetSdk / compileSdk | 21 / 35 / 36 |

> Die Prüfsumme gilt nur für genau dieses Build-Artefakt. Jeder neue Build kann eine andere Prüfsumme haben; nach Änderungen muss sie neu berechnet und dokumentiert werden.

---

## 3. Automatisierte Tests (45/45 bestanden)

### 3.1 AppVersionTest (6 Tests)

Prüft den reinen Versionsparser und -vergleich:

- Tags mit/ohne `v`-Präfix (`v1.2.3`, `V1.2.3`, `1.2.3`).
- Fehlende Komponenten (`v2` → 2.0.0, `2.1` → 2.1.0).
- Pre-Release-/Build-Suffixe (`1.2.3-beta.1`, `1.2.3+42`).
- Ungültige Eingaben (`null`, leer, `latest`, zu viele Komponenten, `1..3`, `1.2.3-`).
- Numerischer statt lexikografischer Vergleich (`1.10.0 > 1.9.9`).
- `toString`-Formatierung.

**Dabei gefundener und behobener Fehler:** Die ursprüngliche Regex akzeptierte `1.2.3-` als gültig. Die Regel wurde verschärft.

### 3.2 UpdatePromptPolicyTest (5 Tests)

Prüft die Entscheidung, ob automatisch erinnert wird:

- Neue, ungesehene Version ⇒ Hinweis.
- Gleiche oder ältere Version ⇒ kein Hinweis.
- Bereits gesehene Version ⇒ kein erneuter Hinweis.
- Aktives Snooze unterdrückt bis zum Ablauf.
- Snooze für eine andere Version blockiert eine neuere Version nicht.

### 3.3 ReleaseInfoTest (7 Tests)

Prüft Release-JSON, Prüfsummen und URL-Sicherheit:

- Round-Trip aller Felder über `toJson`/`fromJson`.
- Ablehnung von fehlendem/ungültigem JSON.
- Filterung ungültiger SHA-256-Werte.
- Normalisierung von Groß-/Kleinschreibung.
- Host-Allowlist für Assets (eigene Repo-URLs ja, fremde Hosts/Repos/HTTP nein).
- Release-Seiten-Validierung nur für das eigene Repository.
- Extraktion der Prüfsumme aus dem Release-Text (`SHA256: …`, `Prüfsumme = …`).

### 3.4 PlaybackRulesTest (8 Tests)

Prüft die reine Wiedergabelogik:

- Repeat-Zyklus ALL → ONE → OFF → ALL.
- Vorwärts mit Wrap bei Repeat ALL.
- Stopp am Ende bei Repeat OFF.
- Wrap bei manuellem Weiter in Repeat ONE.
- Rückwärts inklusive Verhalten am Anfang.
- Leere/ungültige Indizes.
- Fehler-Skip zum nächsten nicht fehlgeschlagenen Eintrag.
- Stopp, wenn alle Einträge fehlgeschlagen sind.

### 3.5 FormattersTest (5 Tests)

- Dauerformatierung (`0:00`, `1:05`, `59:59`, `1:00:00`, `2:03:04`).
- Playlist-Gesamtdauer (`0 Min.`, `< 1 Min.`, Stunden/Minuten).
- Repeat-Beschriftungen.
- Entfernen der Prüfsummenzeile aus angezeigten Release-Notizen.
- Fallback bei leeren Notizen.

### 3.6 PlaylistRepositoryTest (9 Tests, Robolectric + echtes Room/SQLite)

- Hinzufügen mehrerer URIs inkl. Titel, Dauer und stabiler Reihenfolge.
- Duplikate über mehrere Aufrufe werden ignoriert.
- Duplikate innerhalb einer Auswahl werden dedupliziert.
- **Zweite Mehrfachauswahl:** Bestehende Einträge bleiben unverändert und in ihrer Reihenfolge; ein Duplikat wird erkannt; neue Videos werden in Auswahlreihenfolge angehängt und nicht überschrieben.
- Verschieben (0 → 2) inkl. Normalisierung von `sortOrder`.
- Ungültige Verschiebeindizes verändern nichts.
- Entfernen und Leeren betreffen nur die Playlist.
- Fehlerflags setzen/löschen.
- Unique-Index auf Datenbankebene lehnt Duplikate ab.

### 3.7 PlaybackStateStoreTest (5 Tests, Robolectric)

- Leerer Speicher liefert sichere Standardwerte; der Standard-Repeat ist ausdrücklich `Player.REPEAT_MODE_ALL` (2).
- Speichern/Laden über eine neue Instanz (Persistenz).
- Ungültige gespeicherte Werte werden begrenzt (negative IDs/Positionen, Repeat außerhalb 0–2, Volume > 1).
- **Migration:** Ein aus 1.0.0 stammender, nicht selbst gewählter Wert „Aus“ wird auf „Alle“ angehoben.
- **Migration:** Ein ausdrücklich vom Nutzer gewählter Wert „Aus“ bleibt erhalten.

**Dabei gefundener und behobener Fehler (1.0.1):** In 1.0.0 war `DEFAULT_REPEAT_MODE` fälschlich `0` (OFF) statt `2` (ALL), und `setRepeatMode` hatte einen vertauschten `coerceIn`-Bereich. Beides ist korrigiert und durch Regressionstests abgesichert.

---

## 4. Build-Prüfungen

| Prüfung | Ergebnis |
|---|---|
| `assembleDebug` | erfolgreich |
| `assembleRelease` (R8, Shrinking) | erfolgreich |
| Unit-Tests im Release-Kontext (`testDebugUnitTest`) | 45/45 |
| APK-Signatur v1/v2/v3 | verifiziert |
| `aapt2 dump badging` | Paket, Version, min/target/compileSdk und Berechtigungen korrekt |
| Room-Schemaexport | `app/schemas/com.baschar.videoplayer.data.AppDatabase/1.json` vorhanden |
| Keine Secrets im Projektverzeichnis | `local.properties`, `*.jks`, `CREDENTIALS.txt` sind gitignoriert |

**Berechtigungen in der APK** (laut `aapt2`): `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, `REQUEST_INSTALL_PACKAGES`, `RECEIVE_BOOT_COMPLETED` (durch WorkManager), plus die interne `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. **Keine** Speicher-/Medienberechtigungen.

---

## 5. Nicht durchgeführt ( Hardware/Emulator )

Die folgenden Punkte sind **nicht getestet** und werden hier ausdrücklich als offen geführt:

### 5.1 Wiedergabe

- [ ] Video aus Galerie/Dateispeicher tatsächlich abspielen.
- [ ] Galerie-Button öffnet den Picker direkt im Mehrfachauswahlmodus (ohne zusätzliche Berechtigungsabfrage).
- [ ] Mehrere Videos gleichzeitig auswählen und Reihenfolge prüfen.
- [ ] Automatischer Übergang zum nächsten Video am Ende.
- [ ] Repeat ALL/ONE/OFF auf einem echten Gerät.
- [ ] Seek-Leiste, Lautstärke, Stummschaltung.
- [ ] Verhalten bei beschädigter/nicht mehr lesbarer Datei.
- [ ] Verhalten bei Codecs, die das Gerät nicht unterstützt.
- [ ] Thumbnail-Erzeugung bei verschiedenen Formaten/Anbietern.

### 5.2 Hintergrund und System

- [ ] Wiedergabe bei App-Wechsel.
- [ ] Wiedergabe bei Bildschirm-aus.
- [ ] Wiedergabe bei gesperrtem Bildschirm.
- [ ] Benachrichtigungssteuerung (Play/Pause/Vor/Zurück).
- [ ] Lock-Screen-Steuerung.
- [ ] Bluetooth-Medientasten und Headset.
- [ ] Eingehender Anruf / Audio-Fokus-Verlust und -Wiedererlangung.
- [ ] Kopfhörer abstecken ⇒ Pause.
- [ ] Prozess-Kill durch System und Wiederaufnahme.
- [ ] Verhalten nach Geräteneustart (Persistenz, kein ungewollter Autostart).
- [ ] `onPlaybackResumption` über System-Mediensteuerung.

### 5.3 Update-System

- [ ] Prüfung gegen ein echtes, neueres Release.
- [ ] Anzeige von Version, Datum und Änderungen.
- [ ] „Später“ und erneutes Erscheinen nach 24 h.
- [ ] Download mit Fortschritt.
- [ ] SHA-256-Abgleich (Erfolg und Manipulation).
- [ ] Signaturvergleich (Erfolg und fremde Signatur).
- [ ] Start des Android-Paketinstallers über FileProvider.
- [ ] Verhalten bei fehlendem Netz, Timeout, HTTP-Fehler, fremdem Redirect.
- [ ] Kritische Markierung `[CRITICAL]`/`[SECURITY]`.

### 5.4 Kompatibilität

- [ ] Android 5.0/5.1 (API 21/22).
- [ ] Android 6–8 (API 23–27).
- [ ] Android 9–12 (API 28–32).
- [ ] Android 13–15 (API 33–35), insbesondere Benachrichtigungsberechtigung.
- [ ] Android 16 (API 36) Laufzeitverhalten.
- [ ] Verschiedene Hersteller (Samsung, Xiaomi, Pixel, Huawei …) und deren Energiesparmaßnahmen.
- [ ] Tablets, Foldables, Hoch-/Querformat.
- [ ] Bedienung mit TalkBack und großen Schriftgrößen.

### 5.5 Installation

- [ ] Installation der Release-APK auf einem Gerät.
- [ ] Update von 1.0.1 auf 1.0.2 mit gleichem Schlüssel; neue Galerie-Mehrfachauswahl prüfen.
- [ ] Erwartetes Scheitern eines Updates mit anderem Schlüssel (Debug → Release).
- [ ] Deinstallation und Datenverlustverhalten.

---

## 6. Manuelle Test-Checkliste für ein echtes Gerät

### Vorbereitung

1. Release-APK installieren (Installation aus unbekannten Quellen erlauben).
2. Zwei bis drei eigene Videos unterschiedlicher Formate bereitlegen (z. B. MP4/H.264, MKV, WebM).
3. Optional: defekte Datei oder Datei mit entzogenem Zugriff.
4. Bluetooth-Kopfhörer und ein zweites Gerät für Anruf-Test.

### Wiedergabe

- [ ] App starten, Videos über den System-Picker hinzufügen.
- [ ] Galerie-Button: Mehrfachauswahl ist sofort möglich, mehrere Videos markieren und mit einem Klick hinzufügen.
- [ ] Prüfen: Titel, Dauer, Vorschaubild, Nummerierung.
- [ ] Abspielen, pausieren, fortsetzen.
- [ ] Vor/Zurück innerhalb der Playlist.
- [ ] Ans Ende springen und automatischen Übergang beobachten.
- [ ] Repeat ALL: nach letztem Video beginnt das erste.
- [ ] Repeat ONE: dasselbe Video startet erneut, ohne Doppelstart.
- [ ] Repeat OFF: Wiedergabe stoppt am Ende.
- [ ] Datei während der Wiedergabe unlesbar machen (z. B. löschen) ⇒ Fehlerhinweis und Skip.
- [ ] App schließen und neu öffnen ⇒ letztes Video/Position wiederhergestellt.

### Hintergrund

- [ ] Home-Taste ⇒ Wiedergabe läuft weiter, Benachrichtigung sichtbar.
- [ ] Bildschirm sperren ⇒ Wiedergabe läuft weiter, Lock-Screen-Steuerung funktioniert.
- [ ] Benachrichtigung: Play/Pause, Vor, Zurück.
- [ ] Bluetooth-Kopfhörer: Play/Pause/Vor/Zurück.
- [ ] Anruf annehmen ⇒ Pause; Anruf beenden ⇒ plausibles Verhalten.
- [ ] Kopfhörer abstecken ⇒ Pause.
- [ ] Gerät neu starten ⇒ Playlist und Einstellungen erhalten, keine ungewollte Wiedergabe.

### Updates

- [ ] Einstellungen ⇒ „Jetzt prüfen“ mit aktueller Version ⇒ keine falsche Update-Meldung.
- [ ] Mit einem neueren Release: Banner/Dialog erscheint.
- [ ] „Später“ ⇒ Dialog weg, nach 24 h erneut (oder Snooze-Wert prüfen).
- [ ] „Ansehen“ ⇒ offizielle GitHub-Seite öffnet sich.
- [ ] Download ⇒ Fortschritt, danach Prüfung.
- [ ] Manipulierte APK/Prüfsumme ⇒ Installation wird verweigert.
- [ ] Gültige APK ⇒ Android-Installer erscheint, Installation nach Bestätigung.

### Recht/Datenschutz

- [ ] Datenschutz-Dialog vollständig lesbar.
- [ ] Lizenzdialog vollständig lesbar.
- [ ] Keine unerwarteten Berechtigungsdialoge.
- [ ] Flugmodus: App bleibt nutzbar, Update-Prüfung meldet verständlich einen Fehler.

---

## 7. Bekannte Testlücken und Risiken

- **Keine Hardware-Validierung** der Media3-Session-Integration. Die APIs sind implementiert, aber Lock-Screen/Bluetooth/Anruf-Verhalten kann herstellerabhängig sein.
- **Update-Installation** ist der riskanteste ungetestete Pfad: FileProvider, Installer-Intent und Signaturvergleich sind implementiert, aber nicht auf einem Gerät durchlaufen.
- **Android 5/6** sind wegen Media3 1.4.1 nominell unterstützt, aber nicht auf alten Geräten geprüft.
- **Akku-Optimierung** mancher Hersteller kann Hintergrunddienste beenden; das ist ein Android-/Herstellerproblem, keine zugesicherte Eigenschaft der App.
- **Codec-Unterstützung** hängt vom Gerät ab; die App kann nicht mehr Codecs bereitstellen, als das System hat.
- **Update-Ende-zu-Ende** erfordert ein neueres Release als die installierte Version; ein Test gegen dieselbe Version würde nur „kein Update“ prüfen.

---

## 8. Wie Tests reproduziert werden

```powershell
$env:JAVA_HOME="C:\Pfad\zu\jdk-21"
$env:ANDROID_HOME="C:\Pfad\zu\Android\Sdk"
cd VideoPlayerApp

# Alle Unit-/Robolectric-Tests
.\gradlew.bat testDebugUnitTest --console=plain

# Debug-APK
.\gradlew.bat assembleDebug --console=plain

# Release-APK (Signaturwerte über Umgebung oder local.properties)
.\gradlew.bat assembleRelease --console=plain

# Signatur prüfen
& "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat" verify --verbose `
  app\build\outputs\apk\release\app-release.apk

# SHA-256
(Get-FileHash app\build\outputs\apk\release\app-release.apk -Algorithm SHA256).Hash.ToLower()
```

HTML-Testbericht: `app/build/reports/tests/testDebugUnitTest/index.html`.

---

## 9. Teststatus auf einen Blick

| Kategorie | Status |
|---|---|
| Reine Logik (Version, Update-Policy, Playback-Regeln, Formatierung) | ✅ automatisiert |
| Room-Playlist und Persistenz | ✅ automatisiert (Robolectric) |
| Build Debug/Release, R8, Signatur | ✅ ausgeführt |
| Instrumentierte UI-Tests | ⛔ nicht ausgeführt (kein Gerät) |
| Wiedergabe auf Hardware | ⛔ nicht ausgeführt |
| Hintergrund/Lock-Screen/Bluetooth/Anruf | ⛔ nicht ausgeführt |
| Update-Download/-Installation | ⛔ nicht ausgeführt |
| Mehrere Android-Versionen/Hersteller | ⛔ nicht ausgeführt |

**Ehrliche Gesamtaussage:** Die Kernlogik und die Datenhaltung sind automatisiert getestet, und die App baut als signierte Release-APK. Die hardwarenahen Funktionen (Wiedergabe im Hintergrund, Benachrichtigung, Lock-Screen, Bluetooth, Update-Installation) sind implementiert, aber **nicht auf einem echten Gerät verifiziert**.

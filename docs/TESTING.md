# Testdokumentation

**Stand:** 9. Dezember 2026 · **Version:** 1.1.0 (VersionCode 4)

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
# 69 Tests, 69 bestanden

./gradlew assembleDebug
# BUILD SUCCESSFUL

./gradlew assembleRelease
# BUILD SUCCESSFUL (R8 + Ressourcen-Shrinking)

apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
# Verifies: true (v1, v2, v3)
```

**Release-Artefakt**

| Eigenschaft | Wert |
|---|---|
| Datei | `VideoPlayerApp-v1.1.0.apk` |
| Größe | 3.875.771 Bytes |
| SHA-256 | `95733b2d11c3cdb4878c0e8e2c8822aac4c16fe84a07ea5335ec49ea46d5a9be` |
| Signatur | v1 (JAR), v2, v3 |
| Zertifikat SHA-256 | `c0eeaa593a6cf60f376eb7c30d6fcb4ef5f3970a475790694e0edf3bc8638c85` |
| Paket | `com.baschar.videoplayer` |
| versionName / versionCode | `1.1.0` / `4` |
| minSdk / targetSdk / compileSdk | 21 / 35 / 36 |

> Die Prüfsumme gilt nur für genau dieses Build-Artefakt. Jeder neue Build kann eine andere Prüfsumme haben; nach Änderungen muss sie neu berechnet und dokumentiert werden.

---

## 3. Automatisierte Tests (69/69 bestanden)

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

### 3.4 PlaybackRulesTest (11 Tests)

Prüft die reine Wiedergabelogik:

- Repeat-Zyklus ALL → ONE → OFF → ALL.
- Vorwärts mit Wrap bei Repeat ALL.
- Stopp am Ende bei Repeat OFF.
- Wrap bei manuellem Weiter in Repeat ONE.
- Rückwärts inklusive Verhalten am Anfang.
- Leere/ungültige Indizes.
- Fehler-Skip zum nächsten nicht fehlgeschlagenen Eintrag.
- Stopp, wenn alle Einträge fehlgeschlagen sind.
- **Wiederholungsanzahl pro Video:** 1× wiederholt nicht; 2/5/10 wiederholen bis zur konfigurierten Anzahl und dann nicht mehr; negative Werte verhalten sich wie 1×; `0` wiederholt unendlich.

### 3.5 FormattersTest (5 Tests)

- Dauerformatierung (`0:00`, `1:05`, `59:59`, `1:00:00`, `2:03:04`).
- Playlist-Gesamtdauer (`0 Min.`, `< 1 Min.`, Stunden/Minuten).
- Repeat-Beschriftungen.
- Entfernen der Prüfsummenzeile aus angezeigten Release-Notizen.
- Fallback bei leeren Notizen.

### 3.6 PlaylistRepositoryTest (19 Tests, Robolectric + echtes Room/SQLite)

- Standard-Playlist wird beim ersten Start angelegt und eine vorhandene Auswahl beibehalten.
- Hinzufügen mehrerer URIs inkl. Titel, Dauer und stabiler Reihenfolge.
- Duplikate in derselben Playlist werden ignoriert, auch innerhalb einer Auswahl.
- **Zweite Mehrfachauswahl:** Bestehende Einträge bleiben unverändert und in ihrer Reihenfolge; Duplikate werden erkannt; neue Videos werden in Auswahlreihenfolge angehängt.
- **Mehrere Playlists:** dasselbe Video darf in verschiedenen Playlists liegen, aber nicht doppelt in einer.
- Verschieben (0 → 2) inkl. Normalisierung von `sortOrder`; playlist-scoped.
- **Verschieben zwischen Playlists** hängt an und lehnt Duplikate bzw. die eigene Playlist ab.
- Ungültige Verschiebeindizes verändern nichts.
- Entfernen und Leeren betreffen nur die gewählte Playlist.
- Playlist erstellen/umbenennen/löschen; die letzte Playlist kann nicht gelöscht werden; leere Namen werden abgelehnt; Löschen entfernt keine anderen Playlist-Inhalte.
- **Wiederholungsanzahl pro Video:** Standard 1, setzen von 0/2–10, Begrenzung auf 0–10, bleibt beim Verschieben erhalten und ist pro Video getrennt.
- **Wiedergabeposition pro Video:** wird gespeichert, negative Werte werden auf 0 begrenzt.
- Fehlerflags setzen/löschen.
- Unique-Index auf Datenbankebene lehnt Duplikate pro Playlist ab, erlaubt sie aber über Playlists hinweg.

### 3.7 PlaybackStateStoreTest (9 Tests, Robolectric)

- Leerer Speicher liefert sichere Standardwerte; der Standard-Repeat ist ausdrücklich `Player.REPEAT_MODE_ALL` (2).
- Speichern/Laden über eine neue Instanz (Persistenz inkl. Geschwindigkeit und Shuffle).
- **Getrennte Zustände pro Playlist:** Position, Lautstärke, Geschwindigkeit und Shuffle überschreiben sich nicht gegenseitig.
- **Aktive Playlist-ID** wird gespeichert, überlebt eine neue Instanz und ignoriert ungültige IDs.
- Laden ohne explizite ID verwendet die gespeicherte aktive Playlist.
- Ungültige gespeicherte Werte werden begrenzt (negative IDs/Positionen, Repeat außerhalb 0–2, Volume > 1, Geschwindigkeit außerhalb 0,5–2).
- **Migration:** Ein aus 1.0.0 stammender, nicht selbst gewählter Wert „Aus“ wird auf „Alle“ angehoben.
- **Migration:** Ein ausdrücklich vom Nutzer gewählter Wert „Aus“ bleibt erhalten, auch playlist-spezifisch.

**Dabei gefundener und behobener Fehler (1.0.1):** In 1.0.0 war `DEFAULT_REPEAT_MODE` fälschlich `0` (OFF) statt `2` (ALL), und `setRepeatMode` hatte einen vertauschten `coerceIn`-Bereich. Beides ist korrigiert und durch Regressionstests abgesichert.

### 3.8 LibraryVideoTest (5 Tests, reine Logik)

- Sortierung nach Name (case-insensitiv), Datum, Größe und Dauer, jeweils auf-/absteigend.
- Suche ist case-insensitiv und trimmt Leerzeichen.
- Favoritenfilter, kombiniert mit der Suche.
- Filter/Sortierung verändern die Eingabeliste nicht.

### 3.9 MigrationTest (2 Tests, echte v1-SQLite → Room v2)

- Erzeugt eine echte 1.0.x-Datenbank (Tabelle `videos`, alter globaler Unique-Index, `room_master_table`, `user_version = 1`) mit zwei Einträgen und öffnet sie über `MIGRATION_1_2`.
- Prüft: eine Playlist „Meine Playlist“ mit ID 1; alle IDs, Reihenfolgen, Titel, Dauern, Zeitstempel und Fehlertexte bleiben erhalten; neue Spalten erhalten sichere Standardwerte (`playCount = 1`, `positionMs = 0`, `sizeBytes = 0`, `missing = 0`).
- Prüft: migrierte Zeilen sind schreibbar; derselbe URI ist in einer zweiten Playlist erlaubt, in derselben Playlist weiterhin gesperrt.

---

## 4. Build-Prüfungen

| Prüfung | Ergebnis |
|---|---|
| `assembleDebug` | erfolgreich |
| `assembleRelease` (R8, Shrinking) | erfolgreich |
| Unit-Tests im Release-Kontext (`testDebugUnitTest`) | 69/69 |
| APK-Signatur v1/v2/v3 | verifiziert |
| `aapt dump badging` | Paket, Version `1.1.0`/`4`, min/target/compileSdk und Berechtigungen korrekt |
| Room-Schemaexport | `app/schemas/com.baschar.videoplayer.data.AppDatabase/1.json` und `2.json` vorhanden |
| Keine Secrets im Projektverzeichnis | `local.properties`, `*.jks`, `CREDENTIALS.txt` sind gitignoriert |

**Berechtigungen in der APK** (laut `aapt`): `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, `REQUEST_INSTALL_PACKAGES`, `READ_MEDIA_VIDEO` (Android 13+), `READ_EXTERNAL_STORAGE` (nur bis API 32) sowie `RECEIVE_BOOT_COMPLETED` (durch WorkManager) und die interne `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. Die Medienberechtigungen sind **nur lesend** und werden erst beim Öffnen der In-App-Galerie angefragt.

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
- [ ] **In-App-Galerie:** Medienberechtigung erteilen/verweigern, große Vorschaubilder, Vorschau-Wiedergabe vor der Auswahl, Mehrfachauswahl und Ein-Klick-Übernahme.
- [ ] **Wiederholungsanzahl pro Video:** 1×, 2×, 5×, 10×, eigene Zahl und unendlich auf einem Gerät; Verhalten am letzten Video und bei automatischen Übergängen; manuelles Überspringen zählt nicht.
- [ ] **Playlists:** erstellen, umbenennen, wechseln, löschen; letzte Playlist geschützt; Videos zwischen Playlists verschieben; Neustart stellt die aktive Playlist wieder her.
- [ ] **Vollbild/PiP:** Vollbild öffnen/schließen, PiP starten, Rückkehr zur App.
- [ ] **Gesten:** Doppeltipp links/rechts, vertikales Wischen für Helligkeit/Lautstärke.
- [ ] **Geschwindigkeit/Shuffle/Untertitel:** 0,5×–2×, eingebettete und externe Untertitel.
- [ ] **Bibliothek:** Suche, alle Sortierungen, Favoriten, zuletzt gespielt, Prüfung fehlender Dateien.
- [ ] **Design:** Hell/Dunkel/System inkl. Neustart-Persistenz und Hoch-/Querformat.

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
- [ ] Android 13–15 (API 33–35), insbesondere Benachrichtigungs- und Medienberechtigung.
- [ ] Android 16 (API 36) Laufzeitverhalten.
- [ ] Verschiedene Hersteller (Samsung, Xiaomi, Pixel, Huawei …) und deren Energiesparmaßnahmen.
- [ ] Tablets, Foldables, Hoch-/Querformat.
- [ ] Bedienung mit TalkBack und großen Schriftgrößen.

### 5.5 Installation

- [ ] Installation der Release-APK auf einem Gerät.
- [ ] **Update von 1.0.2 auf 1.1.0** mit gleichem Schlüssel: bestehende Playlist bleibt erhalten, erscheint als „Meine Playlist“, neue Felder funktionieren.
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

- [ ] App starten, Videos über Galerie, Photo Picker oder Dateien hinzufügen.
- [ ] Galerie: Medienberechtigung erteilen, große Vorschaubilder und Vorschau-Wiedergabe prüfen, mehrere Videos markieren und mit einem Klick hinzufügen.
- [ ] Galerie: Medienberechtigung verweigern ⇒ Photo Picker und Dateiauswahl funktionieren weiterhin.
- [ ] Prüfen: Titel, Dauer, Dateigröße, Vorschaubild, Nummerierung.
- [ ] Playlist erstellen, umbenennen, wechseln; Video in eine andere Playlist verschieben; App neu starten ⇒ aktive Playlist und deren Position wiederhergestellt.
- [ ] Letzte Playlist zu löschen versuchen ⇒ wird verständlich verweigert.
- [ ] Abspielen, pausieren, fortsetzen.
- [ ] Vor/Zurück innerhalb der Playlist.
- [ ] Ans Ende springen und automatischen Übergang beobachten.
- [ ] **Wiederholungsanzahl:** einem Video 2×, einem anderen unendlich zuweisen; prüfen, dass nur dieses Video entsprechend oft startet und die Playlist danach weiterläuft.
- [ ] **Eigene Zahl** (z. B. 7) eingeben und prüfen, dass sie gespeichert und angewendet wird.
- [ ] Repeat ALL: nach letztem Video beginnt das erste.
- [ ] Repeat ONE: dasselbe Video startet erneut, ohne Doppelstart.
- [ ] Repeat OFF: Wiedergabe stoppt am Ende.
- [ ] Vollbild öffnen/schließen; Doppeltipp-Seek; Helligkeit/Lautstärke wischen.
- [ ] PiP starten und zur App zurückkehren.
- [ ] Geschwindigkeit 0,5×/1,5×/2×; Shuffle; eingebetteten und externen Untertitel wählen.
- [ ] Suche und alle Sortierungen; Favorit setzen; „zuletzt gespielt“ prüfen.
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
- **Neue Oberflächenfunktionen** (Galerie-Vorschau, PiP, Gesten, Untertitel, Wiederholungsanzahl) sind nicht auf Hardware durchlaufen; insbesondere die Interaktion zwischen Galerie-Vorschau und Hintergrunddienst ist nur logisch geprüft.
- **Wiederholungsanzahl pro Video** nutzt abgeschlossene automatische Übergänge; das Verhalten bei sehr kurzen Videos, Codec-Fehlern oder herstellerspezifischem Auto-Advance ist nicht auf Hardware verifiziert.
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
| Room-Playlists, Migration 1→2, pro Playlist getrennte Zustände | ✅ automatisiert (Robolectric) |
| Bibliotheksfilter und -sortierung | ✅ automatisiert |
| Build Debug/Release, R8, Signatur | ✅ ausgeführt |
| Instrumentierte UI-Tests | ⛔ nicht ausgeführt (kein Gerät) |
| Wiedergabe auf Hardware | ⛔ nicht ausgeführt |
| Galerie, PiP, Gesten, Untertitel, Wiederholungsanzahl/PiP auf Hardware | ⛔ nicht ausgeführt |
| Hintergrund/Lock-Screen/Bluetooth/Anruf | ⛔ nicht ausgeführt |
| Update-Download/-Installation | ⛔ nicht ausgeführt |
| Mehrere Android-Versionen/Hersteller | ⛔ nicht ausgeführt |

**Ehrliche Gesamtaussage:** Die Kernlogik, die Datenhaltung, die Migration von 1.0.x und die neue Wiederholungsanzahl-Logik sind automatisiert getestet, und die App baut als signierte Release-APK. Die hardwarenahen Funktionen (Wiedergabe im Hintergrund, Benachrichtigung, Lock-Screen, Bluetooth, Galerie-Vorschau, PiP, Gesten, Untertitel, Update-Installation) sind implementiert, aber **nicht auf einem echten Gerät verifiziert**.

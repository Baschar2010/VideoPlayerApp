# VideoPlayerApp

Ein moderner, werbefreier Video-Player für **deine eigenen Videos** – mit Galerie-Vorschau, beliebig vielen Playlists, Wiederholungsanzahl pro Video, automatischer Endlosschleife, echter Hintergrundwiedergabe und einem sicheren In-App-Update-System über offizielle GitHub-Releases.

Entwickelt mit Kotlin, Jetpack Compose, Media3/ExoPlayer und Room. Keine Cloud, kein Konto, keine Werbung, keine Tracker, keine kostenpflichtigen Dienste.

> **Aktuelle Version:** 1.1.0 (VersionCode 4) · **Release:** v1.1.0 · 9. Dezember 2026
>
> **Wichtig zur Ehrlichkeit:** Die App wurde vollständig gebaut und mit 69 automatisierten Unit-/Datenbanktests geprüft (inklusive Migration von 1.0.x). Ein Test auf einem echten Android-Gerät oder Emulator war in dieser Umgebung **nicht möglich** (kein Gerät, kein Emulator installiert). Neue Hardware-Funktionen wie PiP, Gesten, Galerie-Vorschau und die Wiederholungsanzahl sind daher logisch getestet, aber nicht auf einem Gerät verifiziert. Details und die vollständige Testmatrix stehen in [docs/TESTING.md](docs/TESTING.md).

---

## Inhalt

- [Funktionen](#funktionen)
- [Installation](#installation)
- [Kompatibilität](#kompatibilität)
- [Datenschutz](#datenschutz)
- [Update-System](#update-system)
- [Architektur](#architektur)
- [Selbst bauen](#selbst-bauen)
- [Tests](#tests)
- [Bekannte Einschränkungen](#bekannte-einschränkungen)
- [Entwicklungsphasen](#entwicklungsphasen)
- [Rechtliches und Lizenz](#rechtliches-und-lizenz)

---

## Funktionen

### Wiedergabe

- Wiedergabe von Videos aus der Galerie bzw. dem Android-Dateispeicher über das **Storage Access Framework** (`content://`-URIs).
- Es werden **keine Videos kopiert, verschoben oder gelöscht**. Die App speichert nur Lesezugriffe auf die vom Nutzer ausgewählten Dateien.
- Eigene Compose-Oberfläche mit Video-Fläche, aktuellem Titel, Positionsanzeige und Dauer; **helles, dunkles oder systemgesteuertes Design**.
- Play/Pause, vorheriges/nächstes Video, Seek-Leiste mit Zeitangaben, Lautstärkeregler und Stummschaltung.
- **Wiederholungsmodi** Alle / Eins / Aus; Standard ist **Alle**.
- **Wiederholungen pro Video:** Für jedes einzelne Video lässt sich festlegen, wie oft es gespielt wird – **1× (aus), 2×, 5×, 10×, eine eigene Zahl bis 10 oder unendlich**. Die Einstellung gilt nur für dieses Video; danach geht die Playlist normal weiter.
- **Vollbild** und **Picture-in-Picture (PiP)**.
- **Wiedergabegeschwindigkeit** 0,5× bis 2×.
- **Untertitel:** eingebettete Untertitelspuren und externe `.srt`/`.vtt`/`.ass`-Dateien.
- **Gesten im Vollbild:** Doppeltippen links/rechts springt zurück/vor; vertikales Wischen regelt Helligkeit oder Lautstärke.
- **Shuffle** und Wiederholung für die gesamte Playlist.
- Automatische Endlosschleife über die native Media3-Playlist – ohne doppelte Starts.
- Fehlerbehandlung: Eine beschädigte oder nicht mehr lesbare Datei stoppt nicht die gesamte Playlist; die App springt zum nächsten funktionsfähigen Video und markiert das Problem in der Playlist.

### Galerie und Bibliothek

- **Große Vorschaubilder** aus der Gerätegalerie (`MediaStore.Video`).
- **Große Vorschau mit Wiedergabe**, bevor Videos übernommen werden.
- **Klare Mehrfachauswahl** mit sichtbaren Markierungen; alle ausgewählten Videos werden mit einem Klick hinzugefügt.
- Mehrfachauswahl kann gezielt in die aktive oder eine andere vorhandene Playlist hinzugefügt werden.
- **Suche** nach Titel sowie Sortierung nach **Name, Datum, Größe und Dauer** (auf-/absteigend).
- **Favoriten** und **zuletzt gespielt** (lokal, ohne Cloud). Favoriten werden zusätzlich als eigene Playlist „Favoriten“ geführt und können direkt abgespielt werden.
- Erkennung **fehlender bzw. verschobener Dateien** als reine Prüfung – es wird nichts automatisch gelöscht.
- Wenn die Medienberechtigung verweigert wird, stehen der Android Photo Picker und der SAF-Dateiauswahldialog als Fallback bereit.

### Playlists

- **Unbegrenzt viele Playlists:** erstellen, benennen, umbenennen, löschen und wechseln.
- Beim Start wird die zuletzt aktive Playlist wiederhergestellt; jede Playlist behält ihre eigene Wiedergabeposition, Lautstärke, Geschwindigkeit und Wiederholungseinstellung.
- Videos zwischen Playlists verschieben; Reihenfolge innerhalb einer Playlist ändern (nach oben/nach unten), dauerhaft gespeichert.
- Entfernen einzelner Einträge oder komplettes Leeren einer Playlist – die Originaldateien bleiben unberührt.
- **Die letzte verbleibende Playlist kann nicht gelöscht werden**, damit die App nie ohne Ablage dasteht.
- Aktuelles Video wird hervorgehoben, inklusive Nummer, Titel, Dauer, Dateigröße und Fehlerhinweis.
- Anzahl und Gesamtdauer der Playlist; keine künstliche Begrenzung.
- Vorschaubilder werden lokal aus den Videos erzeugt (Coil + VideoFrameDecoder).

### Hintergrund und Systemsteuerung

- Ein einziger ExoPlayer lebt im `PlaybackService` (Media3 `MediaSessionService`); die Oberfläche verbindet sich nur über einen `MediaController`.
- Wiedergabe überlebt App-Wechsel, Activity-Neuerstellung, Bildschirm-aus und – solange der Prozess läuft – das Entfernen der Aufgabe.
- Medienbenachrichtigung mit Play/Pause, Zurück/Weiter und Titel.
- Lock-Screen- und Bluetooth-Mediensteuerung über die MediaSession.
- Audio-Fokus: Unterbrechungen durch Anrufe/andere Apps werden von ExoPlayer korrekt behandelt; bei Kopfhörer-Abstecken wird pausiert.
- `onPlaybackResumption`: Systeme können die letzte Wiedergabe über Medienknöpfe fortsetzen, ohne dass die App heimlich im Hintergrund startet.
- Persistenz von Playlists, aktivem Eintrag, individueller Position pro Video, Wiederholungsmodus, Lautstärke, Geschwindigkeit und Wiedergabezustand über App- und Geräteneustarts.

### Updates

- Prüfung ausschließlich gegen die offizielle GitHub-Release-API von `Baschar2010/VideoPlayerApp`.
- Tägliche Hintergrundprüfung (WorkManager) und zusätzliche Prüfung beim App-Öffnen (höchstens alle 12 Stunden).
- Vergleich der installierten mit der neuen Version, Anzeige von Datum und Änderungen.
- Hinweis **„Ein neues Update ist verfügbar!“**, plus **„Update ansehen“** und **„Später“**.
- Keine wiederholten nervigen Hinweise: gesehene Versionen werden gespeichert, „Später“ gilt 24 Stunden.
- Kritische Sicherheitsupdates können im Release mit `[CRITICAL]` oder `[SECURITY]` markiert werden und werden rot hervorgehoben.
- Download nur von erlaubten offiziellen GitHub-Hosts; **SHA-256-Prüfsumme** und **APK-Signaturzertifikat** werden vor der Installation geprüft.
- Installation nur nach ausdrücklichem Tippen über Androids normalen Paketinstaller. **Keine stille Installation, kein Umgehen von Android-Sicherheitsmechanismen.**

### Recht und Transparenz

- In-App-Zusammenfassungen zu Datenschutz, Berechtigungen, Open-Source-Lizenzen und Urheberrecht.
- Vollständige Dokumente im Repository: [PRIVACY.md](PRIVACY.md), [SECURITY.md](SECURITY.md), [COPYRIGHT.md](COPYRIGHT.md), [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
- Keine Werbe-SDKs, keine Analyse-SDKs, keine Cloud-Anbindung außer der Update-Prüfung.

---

## Installation

1. Öffne die [Releases](https://github.com/Baschar2010/VideoPlayerApp/releases/latest).
2. Lade `VideoPlayerApp-v1.1.0.apk` und die zugehörige `.sha256`-Datei herunter.
3. Prüfe optional die Prüfsumme (Windows PowerShell):

   ```powershell
   Get-FileHash .\VideoPlayerApp-v1.1.0.apk -Algorithm SHA256
   ```

   Sie muss mit dem Inhalt der `.sha256`-Datei übereinstimmen.
4. Erlaube auf dem Gerät die Installation aus der gewählten Quelle (Android fragt automatisch danach).
5. Installiere die APK.

**Signaturhinweis:** Release-APKs sind mit dem offiziellen Projektschlüssel signiert (Zertifikat-SHA-256: `c0eeaa593a6cf60f376eb7c30d6fcb4ef5f3970a475790694e0edf3bc8638c85`). Eine mit anderem Schlüssel signierte Version (z. B. ein lokaler Debug-Build) kann eine Release-Installation nicht aktualisieren – Android lehnt das aus Sicherheitsgründen ab. Vor einem Wechsel muss die App einmal deinstalliert werden; dabei gehen Playlist und Einstellungen verloren.

**Updates:** Die App prüft selbstständig auf neue offizielle Releases. Ein Update wird nur angeboten, wenn die veröffentlichte Version echt neuer ist, die APK zur App-Paketkennung `com.baschar.videoplayer` passt, die Version übereinstimmt, die SHA-256-Prüfsumme passt und das Signaturzertifikat mit dem installierten übereinstimmt.

---

## Kompatibilität

| Android-Version | API | Status |
|---|---|---|
| Android 5.0 – 5.1 | 21–22 | unterstützt (minSdk 21) |
| Android 6 – 8.1 | 23–27 | unterstützt |
| Android 9 – 12L | 28–32 | unterstützt |
| Android 13 – 15 | 33–35 | unterstützt, inkl. Benachrichtigungsberechtigung |
| Android 16 | 36 | mit `compileSdk 36` gebaut, `targetSdk 35`; Laufzeitverhalten auf Android 16 nicht auf Hardware getestet |
| Android 4.0 – 4.4 | 14–20 | **nicht unterstützt** – technisch mit Compose/Media3-SessionService nicht umsetzbar |
| Android 3.x | 11–13 | **nicht unterstützt** |

Die technische Begründung, die Machbarkeitsanalyse und ein möglicher Weg für eine separate Legacy-App stehen in [docs/LEGACY_ANDROID.md](docs/LEGACY_ANDROID.md).

**Build-Daten:** `minSdk 21`, `targetSdk 35`, `compileSdk 36`, JDK 21, Android Gradle Plugin 8.13.2, Gradle 8.14.3, Kotlin 2.0.21, Media3 1.4.1, Room 2.6.1, Compose BOM 2024.12.01.

Media3 1.4.1 ist bewusst gewählt: Neuere Media3-Versionen (z. B. 1.11.x) verlangen API 23 und würden Android 5.0 ausschließen.

---

## Datenschutz

Kurzfassung:

- Deine Videos und Wiedergabedaten bleiben auf dem Gerät.
- Die App hat **keine** Internetfunktion außer der Update-Prüfung bei `api.github.com` und dem Download einer vom Nutzer bestätigten offiziellen Update-APK von GitHub.
- Kein Konto, keine Anmeldung, keine Werbung, kein Tracking, keine Analyse, kein Verkauf von Daten.
- Der integrierten Galerie wird auf Android 13+ **nur lesend** Zugriff auf Videos (`READ_MEDIA_VIDEO`, auf Android ≤12 `READ_EXTERNAL_STORAGE`) gewährt, und nur wenn du sie öffnest. Wird die Berechtigung verweigert, funktionieren Photo Picker und Dateiauswahl weiterhin ohne diese Berechtigung.
- Der Dateiauswahldialog erteilt nur Lesezugriff auf die ausgewählten Dateien. Es wird keine allgemeine Schreib- oder Medienvollberechtigung angefordert.
- Beim Deinstallieren werden die lokalen App-Daten von Android entfernt.

Vollständige Informationen inklusive DSGVO-Grundlagen, Berechtigungstabelle und Betroffenenrechten: [PRIVACY.md](PRIVACY.md).

---

## Update-System

### Ablauf

1. **WorkManager** prüft höchstens einmal pro 24 Stunden (erste Prüfung nach 12 Stunden) und nur mit Netzwerkverbindung.
2. Beim App-Öffnen wird zusätzlich geprüft, wenn die letzte Prüfung mehr als 12 Stunden zurückliegt.
3. Die App liest `https://api.github.com/repos/Baschar2010/VideoPlayerApp/releases/latest`.
4. Drafts und Pre-Releases werden ignoriert. Der Tag muss ein gültiges Versionsschema haben (`v1.2.3` oder `1.2.3`).
5. Ist die Release-Version größer als die installierte, erscheint ein Banner und – abhängig von „gesehen/Später“ – der Update-Dialog.
6. Der Nutzer kann die Release-Seite öffnen oder die APK herunterladen.
7. Beim Download werden nur offizielle Hosts akzeptiert. Danach werden SHA-256 und Signatur geprüft; erst dann darf der Nutzer die Installation starten.

### Sicherheitsregeln

- Offizielle Release-Seite: `github.com/Baschar2010/VideoPlayerApp/releases/...`
- Erlaubte Download-Hosts: `github.com`, `api.github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com`, `github-releases.githubusercontent.com`
- Nur HTTPS, keine Weiterleitung auf fremde Hosts, Größenlimit für APK und Prüfsummendatei.
- Prüfsumme aus dem Release-Text (`SHA256: <64 Hex>`) und/oder der hochgeladenen `.sha256`-Datei. Widersprechen sich beide, wird der Download verworfen.
- Paketname, Versionsname, Versionscode und Signaturzertifikat der APK werden mit der installierten App verglichen.
- Kein stilles Installieren, kein Root, kein Umgehen der Android-Bestätigung.

Details und Meldeweg für Sicherheitslücken: [SECURITY.md](SECURITY.md).

### Release-Format für Maintainer

Release-Tag: `v1.1.0` (muss zur APK-`versionName` passen). Release-Text enthält:

```text
SHA256: 95733b2d11c3cdb4878c0e8e2c8822aac4c16fe84a07ea5335ec49ea46d5a9be

## Änderungen
- ...
```

Zusätzlich wird `VideoPlayerApp-v1.1.0.apk.sha256` als Asset hochgeladen. Für kritische Sicherheitsupdates wird `[SECURITY]` oder `[CRITICAL]` in den Titel/Text geschrieben.

---

## Architektur

```text
app/src/main/java/com/baschar/videoplayer/
├── VideoPlayerApp.kt          Application, Coil-ImageLoader, Update-Scheduler
├── AppContainer.kt            expliziter Dependency-Container (ersetzbar durch DI)
├── MainActivity.kt            Compose-Einstieg, Edge-to-Edge
├── data/                      Room, Playlist-Repository, Zustandsspeicher
├── playback/                  MediaSessionService, Notification, Playback-Regeln
├── update/                    GitHub-Client, Prüfsummen, Signatur, Installer, Worker
└── ui/                        Compose-Screens, ViewModels, Theme, Rechtstexte
```

**Grundprinzipien**

- **Eine einzige Player-Instanz** im Service. Die UI erzeugt nie einen zweiten ExoPlayer.
- **Room ist die Wahrheit für die Playlist.** Die Service-Playlist wird daraus aufgebaut; UI-Änderungen werden zuerst persistiert.
- **SharedPreferences** speichern den flüchtigen Wiedergabezustand und den Update-Status.
- **Kleine, reine Regeln** (z. B. `PlaybackRules`, `UpdatePromptPolicy`, `AppVersion`) sind ohne Android-Abhängigkeiten testbar.
- **Fehler dürfen die App nicht abstürzen lassen:** Netzwerk-, Datei- und Playerfehler werden in verständliche Meldungen übersetzt.
- **Migrationen statt Datenverlust:** Die Datenbank hat Version 2 und exportiert ihr Schema. Die Migration 1→2 überführt die alte Einzel-Playlist verlustfrei in eine benannte Playlist und ergänzt die neuen Spalten. Künftige Versionen müssen explizite `Migration`-Objekte ergänzen; `fallbackToDestructiveMigration` ist bewusst nicht aktiv.

Ausführlicher: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## Selbst bauen

### Voraussetzungen

- JDK 21 (getestet mit Temurin 21.0.13.1)
- Android SDK mit Plattform 36 und Build-Tools 36.0.0
- Internetzugang für Gradle-Abhängigkeiten

### Schritte

```bash
# 1. SDK-Pfad setzen
echo "sdk.dir=C:/Pfad/zum/Android/Sdk" > local.properties

# 2. Debug bauen und Tests ausführen
export JAVA_HOME=/pfad/zu/jdk-21
./gradlew testDebugUnitTest assembleDebug

# 3. Release bauen (Signatur über Umgebungsvariablen oder local.properties)
export VIDEOPLAYER_KEYSTORE=/sicherer/pfad/release.jks
export VIDEOPLAYER_KEYSTORE_PASSWORD=...
export VIDEOPLAYER_KEY_ALIAS=videoplayer
export VIDEOPLAYER_KEY_PASSWORD=...
./gradlew assembleRelease
```

Alternativ können die Signaturwerte in `local.properties` stehen (wird von Git ignoriert):

```properties
sdk.dir=C:/Users/.../Android/Sdk
videoplayer.keystore=C:/sicherer/pfad/release.jks
videoplayer.keystore.password=...
videoplayer.key.alias=videoplayer
videoplayer.key.password=...
```

Ergebnis: `app/build/outputs/apk/release/app-release.apk`.

**Der Signaturschlüssel gehört niemals ins Repository.** Details: [docs/RELEASE.md](docs/RELEASE.md).

---

## Tests

Aktueller Stand (automatisiert, JVM/Robolectric):

- **69 von 69 Tests bestanden** (`testDebugUnitTest`)
- **Debug- und Release-Build erfolgreich** (`assembleDebug`, `assembleRelease`, inklusive R8/ProGuard und Ressourcen-Shrinking)
- **Release-APK signiert und verifiziert** (APK Signature Scheme v1, v2 und v3)
- APK-Größe: 3.875.771 Bytes
- SHA-256: `95733b2d11c3cdb4878c0e8e2c8822aac4c16fe84a07ea5335ec49ea46d5a9be`

Abgedeckt: Versionsvergleich, Update-Erinnerungslogik, GitHub-URL-Validierung, Prüfsummen-Parsing, Release-JSON, Wiederholungs-/Navigationsregeln, **Wiederholungsanzahl pro Video (aus/2×/5×/10×/eigene Zahl/unendlich)**, Fehler-Skip-Regeln, Formatierungen, **Bibliothekssuche und -sortierung**, Room-Playlists (mehrere Playlists, Duplikate pro Playlist, Reihenfolge, Verschieben innerhalb und zwischen Playlists), **Migration einer echten 1.0.x-Datenbank auf Version 2**, individuelle Wiedergabeposition und **pro Playlist getrennte Wiedergabezustände**.

**Nicht auf echter Hardware getestet:** Hintergrundwiedergabe bei Bildschirmsperre, Bluetooth-Tasten, Anruf-Unterbrechung, Benachrichtigungssteuerung, Update-Download/-Installation, verschiedene Android-Versionen und Gerätehersteller sowie die neuen Funktionen **Galerie-Vorschau, PiP, Vollbild-Gesten, Untertitel und die Wiederholungsanzahl pro Video**. Das ist keine Behauptung, dass diese Funktionen fehlerfrei seien – die Android-/Media3-APIs sind implementiert, aber der Praxistest steht aus.

Vollständige Testmatrix und manuelle Checkliste: [docs/TESTING.md](docs/TESTING.md).

---

## Bekannte Einschränkungen

- **Android 4.x und 3.x werden nicht unterstützt.** Compose, MediaSessionService und die verwendete Toolchain setzen API 21 voraus. Eine Legacy-Variante wäre ein separates Projekt.
- **Kein echter Gerätetest** in dieser Umgebung (siehe oben).
- **Update-Ende-zu-Ende-Test** ist erst mit einem neueren Release als der installierten Version möglich. Die Logik ist unit-getestet, der Installationsdialog auf Hardware nicht.
- **Debug- und Release-Signatur sind nicht austauschbar.** Ein Wechsel erfordert eine Neuinstallation.
- **Kein Vollbild-/PiP-, Untertitel- oder Galerie-Test auf Hardware** in dieser Umgebung. Die Funktionen sind implementiert und kompilieren, der Praxistest steht aus.
- **Wiederholungsanzahl pro Video** ist per Unit-Test und Datenbanktest abgesichert, aber nicht auf einem Gerät mit echten Automatik-Übergängen verifiziert.
- **Thumbnails** hängen vom Dokumentanbieter und Codec ab; bei exotischen Formaten kann das Vorschaubild fehlen, die Wiedergabe aber funktionieren.
- **Keine garantierte Wiedergabe jedes Codecs:** ExoPlayer nutzt die Codecs des Geräts. Nicht unterstützte Formate werden verständlich gemeldet und übersprungen.
- **Update-Prüfung benötigt Internet.** Ohne Netz bleibt die App vollständig nutzbar; die Prüfung wird später wiederholt.
- **Kein Boot-Autostart der Wiedergabe** und keine Timer-Funktion.
- **Datenbank-Schema v2:** Die Migration von v1 (1.0.x) ist automatisiert getestet. Es gibt keinen Rückschritt auf eine ältere App-Version mit v1-Datenbank.

---

## Entwicklungsphasen

**Phase 1 – vollständiger Player (abgeschlossen):** Wiedergabe, Playlist, Endlosschleife, Hintergrunddienst, Persistenz, Update-System, Rechtstexte, Release.

**Phase 2 – weitere Funktionen (in 1.1.0 umgesetzt):** Galerie-Vorschau, mehrere Playlists, Wiederholungsanzahl pro Video, Vollbild/PiP, Untertitel, Suche/Sortierung, Favoriten/zuletzt gespielt, Wiedergabegeschwindigkeit, Shuffle sowie Helligkeits-/Lautstärkegesten. Jede Funktion wurde einzeln implementiert, getestet (automatisiert) und dokumentiert; Hardwaretests stehen aus.

**Phase 3 – zusätzliche Kompatibilität (offen):** Eine separate Legacy-App für Android 3.x/4.x wäre technisch möglich, aber ein eigener Codebase-Zweig mit Views, älterem Player und ohne Compose/MediaSessionService. Siehe [docs/LEGACY_ANDROID.md](docs/LEGACY_ANDROID.md).

**Phase 4 – Verbesserungen (offen):** Performance, Barrierefreiheit, zusätzliche Sprachen, weitere Tests, Release-Automatisierung.

**Update-Regel für jede neue Version:** bestehende Funktionen prüfen → neue Funktion implementieren → Regressionstests → APK bauen → Versionsnummer erhöhen → GitHub aktualisieren → neuen Release veröffentlichen. Vorhandene Funktionen werden nicht ohne Zustimmung entfernt.

---

## Rechtliches und Lizenz

- Quellcode: **MIT-Lizenz**, Copyright © 2026 Baschar2010. Siehe [LICENSE](LICENSE).
- Die App enthält keine fremden Videos, Musikstücke oder Schriftarten.
- Die App ist ein Player für rechtmäßig erworbene, private Videodateien. Sie bietet keine Funktionen zum Umgehen von Kopierschutz oder zum Herunterladen fremder Inhalte.
- „Android“ und „GitHub“ sind Marken ihrer jeweiligen Inhaber; dieses Projekt steht in keiner Verbindung zu Google oder GitHub.
- Drittanbieter-Lizenzen: [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)
- Urheberrecht und Nutzung: [COPYRIGHT.md](COPYRIGHT.md)

Fragen, Fehlerberichte und Funktionswünsche: [GitHub Issues](https://github.com/Baschar2010/VideoPlayerApp/issues).

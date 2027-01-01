# Changelog

Alle wesentlichen Änderungen dieses Projekts werden hier dokumentiert.
Format orientiert sich an [Keep a Changelog](https://keepachangelog.com/de/1.1.0/); Versionierung folgt [Semantic Versioning](https://semver.org/lang/de/).

---

## [1.2.0] – 2026-01-01

### Hinzugefügt

- **Vollständiges Playlist-Backup/Restore als ZIP:** einzelne, mehrere oder alle Playlists sichern mit echten Mediendateien (Video + MP3), Metadaten, Playlist-Einstellungen und SHA-256-Prüfsummen. Vor dem Export wird der freie Speicherplatz geprüft; beschädigte/inkomplette Backups werden erkannt. Restore ist konfliktfrei (Umbenennen/Ersetzen/Überspringen), funktioniert nach vollständiger Neuinstallation ohne Abhängigkeit von alten URIs.
- **MP3/Audio-Support im gleichen Player:** MP3s aus dem Gerät auswählen und zu Playlists hinzufügen; gemischte Video+MP3-Playlists mit korrekter Reihenfolge und Auto-Next; Audio-Wiedergabe ohne Video-Bild, Hintergrundwiedergabe mit Screen-Off, Lock-Screen/Notifications/Bluetooth-Steuerung.
- **Lokale Video-zu-MP3-Umwandlung:** aus einem bestehenden Video die Audiospur als echte MP3 extrahieren (MediaCodec + jump3r), Namen/Speicherort wählen, optional direkt zur Playlist hinzufügen; Originalvideo bleibt unverändert; Fortschrittsanzeige; klare Fehler für nicht unterstützte Formate; keine Cloud/Bezahl-APIs.
- **UI für neue Funktionen:** im leeren Playlist-Zustand Buttons „MP3/Audio hinzufügen“ und „Video + Musik auswählen“; im Playlist-Menü Einträge für Audio/Mixed; Restore-Dialog mit Konflikt-Strategie-Chips; Einstellungen mit „Sichern/Wiederherstellen/Video in MP3 umwandeln“.
- Room-Datenbank Migration v3: `mediaType` und `mimeType` Spalten, bestehende Daten bleiben erhalten.
- Automatisierte Tests: Migration 1→2→3 + 2→3 (Daten/Reihenfolge/Metadaten), BackupManager ZIP-Roundtrip + Konflikte + beschädigte Backups, MixedPlaylistPlaybackTest.

### Geändert

- `versionCode` 5 → 6, `versionName` 1.1.1 → 1.2.0.
- `READ_MEDIA_AUDIO` Berechtigung für MP3-Auswahl hinzugefügt.
- jump3r 1.0.5 (LGPL-2.1+) als reine Java MP3-Encoder-Abhängigkeit (~345 KB, keine Native-Libs).

### Erhalten

- Alle bestehenden Features/Verhalten: Hintergrundwiedergabe, Lock-Screen/Notifications/Bluetooth, Repeat/Shuffle/Speed/Subtitles/PiP/Vollbild, Multi-Playlists, pro-Video-Wiederholungsanzahl, Galerie/Bibliothek, In-App-Updates, lokal-only/keine Ads/keine Cloud/keine bezahlten APIs, Originaldateien werden nie gelöscht, Einstellungen persistent.

## [1.1.1] – 2026-12-26

### Hinzugefügt

- Mehrfachauswahl in der Videogalerie kann gezielt in jede vorhandene Playlist übernommen werden.
- Favoriten werden als normale lokale Playlist „Favoriten“ geführt und bleiben über die Playlist-Auswahl erreichbar.

### Geändert

- Wiederholungszähler pro Video werden bei manuellen Sprüngen zurückgesetzt und Mehrfachaufrufe beim automatischen Ende werden gegen Wiederholungsschleifen geschützt.
- `versionCode` 4 → 5, `versionName` 1.1.0 → 1.1.1.

---

## [1.1.0] – 2026-12-09

Große Funktionsversion: In-App-Galerie mit Vorschau, beliebig viele Playlists, eine **Wiederholungsanzahl pro einzelnem Video** sowie Vollbild, PiP, Untertitel, Geschwindigkeit und Bibliotheksfunktionen.

### Hinzugefügt

- **Wiederholungsanzahl pro Video (wichtigste Neuerung):** Für jedes Video lässt sich einzeln festlegen, wie oft es abgespielt wird – **1× (aus / einmal), 2×, 5×, 10×, eine frei eingegebene Zahl von 1 bis 10 oder unendlich**. Nach Erreichen der Anzahl geht die Playlist normal weiter. Gilt auch für das letzte Video und bei automatischen Übergängen; manuelles Überspringen zählt nicht als abgeschlossene Wiedergabe.
- **In-App-Galerie:** große Vorschaubilder aus `MediaStore.Video`, große Vorschau **mit Wiedergabe vor der Auswahl**, klare Mehrfachauswahl-Markierungen und Ein-Klick-Übernahme aller markierten Videos. Photo Picker und SAF-Dateiauswahl bleiben als Fallback erhalten.
- **Unbegrenzt viele Playlists:** erstellen, benennen, umbenennen, löschen und wechseln. Videos zwischen Playlists verschieben; Reihenfolge innerhalb einer Playlist ändern. Die letzte Playlist ist vor dem Löschen geschützt. Beim Start wird die zuletzt aktive Playlist wiederhergestellt.
- **Getrennte Wiedergabezustände pro Playlist** (letztes Video, Position, Lautstärke, Geschwindigkeit, Shuffle, Wiederholungsmodus) sowie **eine eigene Wiedergabeposition pro Video**.
- **Bibliothek:** Suche, Sortierung nach Name/Datum/Größe/Dauer, Favoriten, zuletzt gespielt und eine reine Prüfung auf fehlende bzw. verschobene Dateien.
- **Player:** Vollbild, Picture-in-Picture, Geschwindigkeit 0,5×–2×, eingebettete und externe Untertitel, Shuffle sowie Doppeltipp-Seek und vertikale Helligkeits-/Lautstärkegesten im Vollbild.
- **Design:** Hell/Dunkel/System in den Einstellungen, dauerhaft gespeichert; Layout für Hoch- und Querformat.

### Geändert

- **Datenbank Version 2:** neue `playlists`-Tabelle, `playlistId`-Fremdschlüssel mit `ON DELETE CASCADE`, eindeutige Kombination `(playlistId, uri)` und neue Spalten `playCount`, `positionMs`, `sizeBytes`, `missing`. Die Migration 1→2 erhält alle vorhandenen Videos, IDs, Reihenfolgen, Titel, Dauern und Fehlerflags und legt die bisherige Playlist als „Meine Playlist“ an.
- Einstellungen, Layout und Farben folgen nun einem semantischen Hell-/Dunkel-Theme.
- `versionCode` 3 → 4, `versionName` 1.0.2 → 1.1.0.
- Automatisierte Tests: **69/69 bestanden** (bisher 45), inklusive echter v1→v2-Migration und Tests für die Wiederholungsanzahl.

### Erhalten

- Hintergrundwiedergabe, Medienbenachrichtigung, Lock-Screen-/Bluetooth-Steuerung, Endlosschleife und das automatische GitHub-Update-System bleiben unverändert.
- Es werden weiterhin **keine Originaldateien kopiert, verschoben, verändert oder gelöscht**.
- Keine Cloud, keine Werbung, keine Tracker, keine kostenpflichtigen Dienste.

### Bekannte Einschränkungen

- **Kein Test auf echter Hardware oder Emulator** in dieser Umgebung. Galerie-Vorschau, PiP, Gesten, Untertitel, Hintergrundwiedergabe und die Wiederholungsanzahl sind logisch/automatisiert getestet, aber nicht auf einem Gerät verifiziert.
- Die Galerie benötigt auf Android 13+ `READ_MEDIA_VIDEO` (auf Android ≤12 `READ_EXTERNAL_STORAGE`); bei Verweigerung bleiben Photo Picker und Dateiauswahl nutzbar.
- Externe Untertitel werden nur referenziert, nicht in die App kopiert.

### Sicherheit

- Keine Änderung am Signaturschlüssel; Zertifikat-SHA-256 unverändert `c0eeaa593a6cf60f376eb7c30d6fcb4ef5f3970a475790694e0edf3bc8638c85`.
- Releases 1.0.0, 1.0.1 und 1.0.2 bleiben unverändert veröffentlicht; 1.1.0 ist ein separates Release mit eigener Prüfsumme.

---

## [1.0.2] – 2026-12-06

Funktionsversion für die Videoauswahl. Die Galerie öffnet jetzt direkt im Mehrfachauswahlmodus, und alle markierten Videos werden mit einem Klick an die bestehende Playlist angehängt.

### Hinzugefügt

- **Galerie-Mehrfachauswahl:** Der primäre Button öffnet den Android Photo Picker (`PickMultipleVisualMedia` mit `VideoOnly`). Die Mehrfachauswahl ist sofort beim Öffnen möglich; es wird keine Speicher- oder Medienberechtigung benötigt.
- **Ein Klick zum Hinzufügen:** Nach dem Markieren mehrerer Videos werden alle ausgewählten Einträge gemeinsam übernommen.
- **Zusätzlicher Dateiauswahl-Weg:** „Aus Dateien auswählen“ (Leerzustand) und „Aus Dateien hinzufügen“ (Playlist-Menü) öffnen weiterhin den SAF-Dokumenten-Picker als Alternative für Videos, die nicht in der Galerie indexiert sind.
- **Regressionstest für das Anhängen:** Eine zweite Mehrfachauswahl mit einem Duplikat und zwei neuen Videos prüft, dass bestehende Einträge unverändert und in ihrer Reihenfolge erhalten bleiben und neue Einträge in Auswahlreihenfolge angehängt werden.

### Geändert

- Der Leerzustand erklärt die Mehrfachauswahl und trennt die Galerie- von der Dateiauswahl.
- `versionCode` 2 → 3, `versionName` 1.0.1 → 1.0.2.
- Automatisierte Tests: 45/45 bestanden (bisher 44).

### Erhalten

- Playlist, Reihenfolge, Entfernen/Leeren, Duplikatbehandlung und Fehlerflags bleiben unverändert.
- Hintergrundwiedergabe, Medienbenachrichtigung, Lock-Screen-/Bluetooth-Steuerung, Endlosschleife und Update-System bleiben unverändert.
- Vorhandene Playlist-Einträge werden beim Hinzufügen weder gelöscht noch überschrieben.

### Sicherheit

- Keine Änderung am Signaturschlüssel; Zertifikat-SHA-256 unverändert `c0eeaa593a6cf60f376eb7c30d6fcb4ef5f3970a475790694e0edf3bc8638c85`.
- Releases 1.0.0 und 1.0.1 bleiben unverändert veröffentlicht; 1.0.2 ist ein separates Release mit eigener Prüfsumme.

---

## [1.0.1] – 2026-12-06

Fehlerbehebungsversion. Behebt zwei bestätigte Fehler, die in 1.0.0 die geforderte Standard-Wiederholung „Alle“ verhindert haben.

### Behoben

- **Standard-Wiederholungsmodus:** `PlaybackStateStore.DEFAULT_REPEAT_MODE` war fälschlich `0` (Aus) statt `2` (Alle). Frische Installationen starten nun wie dokumentiert mit **Wiederholung Alle**.
- **`PlayerViewModel.setRepeatMode`:** Der Begrenzungsbereich war vertauscht (`coerceIn(2, 0)`) und hätte bei Aufruf eine Ausnahme ausgelöst. Korrigiert zu `coerceIn(0, 2)`.
- **Migration für Bestandsinstallationen:** Ein aus 1.0.0 gespeicherter Wert „Aus“ wird einmalig als alter Fehlerstandard behandelt und auf „Alle“ angehoben, solange der Nutzer den Modus nicht selbst geändert hat. Eine bewusste spätere Wahl von „Aus“ bleibt dauerhaft erhalten.
- Zwei zusätzliche Regressionstests für den Standardwert und die Migration.

### Geändert

- `versionCode` 1 → 2, `versionName` 1.0.0 → 1.0.1.
- Automatisierte Tests: 44/44 bestanden.

### Sicherheit

- Keine Änderung am Signaturschlüssel; Zertifikat-SHA-256 unverändert `c0eeaa593a6cf60f376eb7c30d6fcb4ef5f3970a475790694e0edf3bc8638c85`.
- Release 1.0.0 bleibt unverändert veröffentlicht; 1.0.1 ist ein separates Release mit eigener Prüfsumme.

---

## [1.0.0] – 2026-12-06

Erste öffentliche Version. Vollständiger, offline nutzbarer Video-Player für eigene Videos.

### Hinzugefügt

**Wiedergabe**

- Wiedergabe lokaler Videos über das Storage Access Framework (`content://`-URIs), ohne Speicherberechtigungen.
- Eigene dunkle Jetpack-Compose-Oberfläche mit Video-Fläche, Titel, Positions- und Daueranzeige.
- Play/Pause, vorheriges/nächstes Video, Seek-Leiste, Lautstärkeregler, Stummschaltung.
- Wiederholungsmodi Alle / Eins / Aus, Standard **Alle**.
- Automatische Endlosschleife über die native Media3-Playlist.
- Fehler-Skip: Beschädigte Dateien stoppen nicht die Playlist; Fehler werden am Eintrag angezeigt.

**Playlist**

- Mehrfachauswahl von Videos, Hinzufügen ohne künstliche Obergrenze.
- Entfernen einzelner Einträge und Leeren der Playlist, ohne Originaldateien zu verändern.
- Verschieben nach oben/unten mit dauerhaft gespeicherter Reihenfolge.
- Hervorhebung des aktuellen Videos, Nummerierung, Anzahl und Gesamtdauer.
- Lokal erzeugte Vorschaubilder über Coil/MediaMetadataRetriever.

**Hintergrund und Systemsteuerung**

- Ein zentraler ExoPlayer im `PlaybackService` (Media3 `MediaSessionService`).
- Medienbenachrichtigung mit Play/Pause und Zurück/Weiter.
- Lock-Screen- und Bluetooth-Mediensteuerung über die MediaSession.
- Audio-Fokus-Behandlung, Pause bei Kopfhörer-Abstecken, `onPlaybackResumption`.
- Persistenz von Playlist, letztem Video, Position, Wiederholungsmodus, Lautstärke und Wiedergabezustand.

**Updates**

- Prüfung ausschließlich gegen offizielle GitHub-Releases von `Baschar2010/VideoPlayerApp`.
- WorkManager-Prüfung (täglich, erste nach 12 h) plus Prüfung beim App-Öffnen (max. alle 12 h).
- Versionsvergleich, Anzeige von installierter/neuer Version, Datum und Änderungen.
- Dialog „Ein neues Update ist verfügbar!“ mit „Update ansehen“, „Später“, Download und Installation.
- Keine wiederholten Hinweise für gesehene Versionen; „Später“ gilt 24 Stunden.
- Markierung kritischer Sicherheitsupdates über `[CRITICAL]`/`[SECURITY]`.
- Download nur von erlaubten GitHub-Hosts, HTTPS-Zwang, Größenlimits.
- SHA-256- und Signaturzertifikat-Prüfung vor der Installation; Installation nur nach Nutzerbestätigung.

**Recht und Dokumentation**

- In-App-Dialoge zu Datenschutz, Berechtigungen, Open-Source-Lizenzen und Über die App.
- `README.md`, `PRIVACY.md`, `SECURITY.md`, `COPYRIGHT.md`, `THIRD_PARTY_LICENSES.md`, `LICENSE`.
- `docs/ARCHITECTURE.md`, `docs/TESTING.md`, `docs/LEGACY_ANDROID.md`, `docs/RELEASE.md`.

**Qualität**

- 42 automatisierte Unit-/Robolectric-Tests.
- Room-Schemaexport (`app/schemas/.../1.json`) für sichere künftige Migrationen.
- R8/ProGuard- und Ressourcen-Shrinking im Release-Build.
- Signierte Release-APK (v1/v2/v3).

### Bekannte Einschränkungen

- Kein Test auf echter Hardware oder Emulator in der Build-Umgebung; siehe `docs/TESTING.md`.
- Android 5.0 (API 21) ist das Minimum; Android 4.x/3.x werden nicht unterstützt (siehe `docs/LEGACY_ANDROID.md`).
- Kein Vollbild/PiP, keine Untertitel-/Audiospurwahl, keine Suche/Sortierung, kein Ordner-Watching in 1.0.0.
- Update-Installationsablauf ist logisch getestet, aber nicht Ende-zu-Ende auf einem Gerät.

### Sicherheit

- Keine stillen Installationen, kein Root, keine Umgehung des Android-Paketinstallers.
- Keine Speicherberechtigungen, keine Werbe-/Analyse-SDKs, kein Backup der App-Daten.
- Release-Signaturzertifikat: SHA-256 `c0eeaa593a6cf60f376eb7c30d6fcb4ef5f3970a475790694e0edf3bc8638c85`.

---

## Geplant (nicht Teil von 1.0.0)

Diese Punkte sind Absichten, keine Zusagen. Jede Änderung wird einzeln getestet und dokumentiert.

- Phase 2: Vollbild/PiP, Untertitel, Audiospuren, Suche, Sortierung, Wiedergabegeschwindigkeit.
- Phase 3: Evaluierung einer separaten Legacy-App für Android 4.x (eigene Codebasis).
- Phase 4: Barrierefreiheit, weitere Sprachen, zusätzliche automatisierte Tests, Release-Automatisierung.

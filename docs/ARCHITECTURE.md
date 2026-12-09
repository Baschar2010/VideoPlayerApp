# Architektur

Dieses Dokument beschreibt den Aufbau von **VideoPlayerApp 1.1.0** und die Regeln, die bei Erweiterungen eingehalten werden sollten.

---

## 1. Ziele

- **Eine einzige Wiedergabeinstanz.** Es darf nie zwei ExoPlayer geben, die gleichzeitig Audio abspielen.
- **Playlist geht nicht verloren.** Room ist die dauerhafte Quelle der Wahrheit.
- **Hintergrundwiedergabe ist kein Sonderfall.** Sie ist der Normalfall; die UI ist nur ein Client.
- **Austauschbare Bausteine.** Update-System, Datenhaltung und UI sollen unabhängig erweiterbar sein.
- **Keine stillen Fehler.** Fehler werden sichtbar gemacht, ohne die App abstürzen zu lassen.
- **Testbarkeit ohne Gerät.** Kernlogik liegt in reinen Funktionen/Klassen ohne Android-Abhängigkeit.

---

## 2. Schichtenübersicht

```text
┌─────────────────────────────────────────────────────────────┐
│ UI (Jetpack Compose)                                        │
│  MainActivity → PlayerRoute → PlayerScreen / LibraryScreen   │
│  PlaylistControls · SettingsSheet · UpdateDialog · Theme      │
│  PlayerViewModel · UpdateViewModel                            │
│         │ MediaController (Binder)      │ Coroutines        │
├─────────┼────────────────────────────────┼──────────────────┤
│ PlaybackService (Media3 MediaSessionService)                │
│  ExoPlayer · MediaSession · Notification · AudioFocus       │
│  PlaybackRules (pur) · MediaItemMapper                      │
├──────────────────────────────┬───────────────────────────────┤
│ data                          │ update                        │
│  Room (Playlists = Wahrheit)  │  GitHubReleaseClient          │
│  PlaylistRepository           │  UpdateRepository             │
│  PlaybackStateStore (Prefs)   │  UpdateStore (Prefs)          │
│  LibraryPrefs · MediaStore    │  ApkVerifier                  │
│  VideoMetadataReader          │  UpdateInstaller              │
│                               │  UpdateScheduler / Worker     │
└──────────────────────────────┴───────────────────────────────┘
```

---

## 3. Wichtige Dateien

| Datei | Verantwortung |
|---|---|
| `VideoPlayerApp.kt` | `Application`: Container aufbauen, Coil `ImageLoader`, Update-Scheduler starten, Cache aufräumen. |
| `AppContainer.kt` | Expliziter Dependency-Container (Datenbank, Repositories, Stores). Kein DI-Framework nötig; später austauschbar. |
| `MainActivity.kt` | Setzt Theme und Compose-Inhalt, Edge-to-Edge. |
| `data/AppDatabase.kt` | Room-Datenbank, Version 2, Schemaexport aktiviert, `MIGRATION_1_2`. |
| `data/PlaylistEntity.kt` | Benannte Playlist (Name, Erstellzeit, Sortierschlüssel). |
| `data/VideoEntity.kt` | Playlist-Eintrag: Playlist-ID, URI, Titel, Dauer, Größe, Position, Fehlertext, `playCount`. |
| `data/PlaylistDao.kt` / `VideoDao.kt` | Abfragen und Transaktionen für Playlists, Reihenfolge und CRUD, jeweils playlist-scoped. |
| `data/PlaylistRepository.kt` | Fachlogik: Playlist-CRUD, hinzufügen, deduplizieren, verschieben (intern/zwischen Playlists), Wiederholungsanzahl, Fehlerflags. |
| `data/MediaStoreVideoSource.kt` | Lippender, berechtigungsbasierter Zugriff auf die Gerätegalerie (`MediaStore.Video`). |
| `data/LibraryVideo.kt` | Reine Bibliotheksfilter- und Sortierlogik (Name/Datum/Größe/Dauer, Favoriten). |
| `data/LibraryPrefs.kt` | Favoriten und zuletzt gespielt per URI in SharedPreferences. |
| `data/VideoMetadataReader.kt` | Liest Anzeigename, Dauer und Größe über `ContentResolver`/`MediaMetadataRetriever`. |
| `data/PlaybackStateStore.kt` | SharedPreferences für aktive Playlist und **pro Playlist** letztes Video, Position, Repeat, Volume, Speed, Shuffle, playWhenReady. |
| `playback/PlaybackService.kt` | Besitzt den ExoPlayer, verbindet MediaSession, behandelt Fehler, persistiert Zustand, stellt die Playlist wieder her und setzt die Wiederholungsanzahl pro Video um. |
| `playback/PlaybackRules.kt` | Reine Regeln für Repeat-Zyklus, Vor/Zurück, Fehler-Skip und `shouldRepeatVideo`. |
| `playback/MediaItemMapper.kt` | `VideoEntity` → `MediaItem` mit Metadaten. |
| `playback/PlaybackNotification.kt` | Medienkanal/-benachrichtigung. |
| `ui/PlayerViewModel.kt` | Verbindet `MediaController`, beobachtet Player-Ereignisse, führt Playlist- und Wiedergabeaktionen aus. |
| `ui/UpdateViewModel.kt` | Update-Status, Prüfen, Snooze, Download, Installation, Öffnen der Release-Seite. |
| `ui/PlayerScreen.kt` | Hauptoberfläche, Galerie-/SAF-Auswahl, Vollbild/PiP, Gesten, Untertitel, Playlist, Dialoge. |
| `ui/LibraryScreen.kt` | In-App-Galerie mit Vorschau, Suche, Sortierung, Favoriten und Mehrfachauswahl. |
| `ui/PlaylistControls.kt` | Playlist-Umschalter/-Dialoge und `PlayCountDialog` für die Wiederholungsanzahl pro Video. |
| `ui/SettingsSheet.kt` | Einstellungen (inkl. Hell/Dunkel/System) und rechtliche Dialoge. |
| `ui/theme/` | Semantische Farben `AppColors`, Hell-/Dunkel-Schemata und `ThemeMode`. |
| `ui/UpdateDialog.kt` | Update-Hinweis, Versionsvergleich, Download-/Installationsfortschritt. |
| `update/GitHubReleaseClient.kt` | GitHub-API, Host-Allowlist, Asset-Auswahl, Prüfsummen-Extraktion. |
| `update/UpdateRepository.kt` | Orchestriert Prüfung, Cache und Fehlerbehandlung. |
| `update/UpdatePromptPolicy.kt` | Reine Entscheidung, ob automatisch erinnert wird. |
| `update/AppVersion.kt` | Reiner Versionsparser/-vergleicher. |
| `update/ApkVerifier.kt` | SHA-256 und Signaturzertifikat-Vergleich. |
| `update/UpdateInstaller.kt` | Begrenzter HTTPS-Download, Prüfung, Start des Paketinstallers über FileProvider. |
| `update/UpdateScheduler.kt` | WorkManager-Einmal-/Periodikarbeit. |
| `update/UpdateWorker.kt` | Führt die Hintergrundprüfung aus. |

---

## 4. Datenfluss

### 4.1 App-Start

1. `VideoPlayerApp.onCreate` baut den `AppContainer` und startet den Update-Scheduler (periodisch, `KEEP`).
2. `MainActivity` setzt das Compose-Theme.
3. `PlayerViewModel` verbindet sich mit `PlaybackService` und liefert einen `MediaController`.
4. `PlaybackService.onCreate` lädt die Playlist **synchron** aus Room, stellt den letzten Zustand wieder her und erstellt dann die `MediaSession`.
5. Die UI beobachtet Playlist (Room-Flow) und Player-Zustand (Controller-Listener/Callbacks).

### 4.2 Video hinzufügen

1. Die In-App-Galerie liest `MediaStore.Video` (nur mit Medienberechtigung) oder der SAF-Picker liefert `content://`-URIs mit persistierbarer Leseberechtigung; Photo Picker/Dateiauswahl sind Fallbacks ohne Medienberechtigung.
2. `PlayerViewModel.addVideos` ruft `PlaylistRepository.addUris(playlistId, …)`.
3. Repository liest Metadaten, ignoriert Duplikate (Unique-Index auf `(playlistId, uri)`), hängt Einträge mit fortlaufendem `sortOrder` an und setzt `playCount = 1`.
4. Room-Flow aktualisiert die UI.
5. Der Service wird über den Controller angewiesen, die Medienliste neu aufzubauen; die aktuelle Wiedergabe bleibt erhalten, wenn möglich.

### 4.3 Wiedergabe

- Die UI ruft **nie** direkt einen Player auf, sondern `PlayerViewModel` → `MediaController`.
- Der Service bleibt die einzige Instanz mit echtem `ExoPlayer`. Die Galerie-Vorschau nutzt einen separaten, temporären Player und pausiert den Hintergrunddienst während der Vorschau; beim Schließen wird der vorherige Zustand wiederhergestellt.
- Der Controller spiegelt `isPlaying`, Position, Dauer, Repeat-Modus und Medienliste in `PlaybackUiState`.
- Die Benachrichtigung wird von Media3 aus der Session erzeugt; Play/Pause/Prev/Next laufen über dieselben Player-Kommandos.
- **Wiederholungsanzahl pro Video:** Der Service zählt abgeschlossene automatische Wiedergaben pro Medien-ID. Bei `STATE_ENDED` bzw. einem automatischen Übergang entscheidet `PlaybackRules.shouldRepeatVideo`, ob dasselbe Video erneut startet (`0` = unendlich, `1` = einmal, `2..10` = Anzahl). Ein manueller Sprung zählt nicht.

### 4.4 Fehlerfall

1. `Player.Listener.onPlayerError` im Service.
2. Fehler wird am betroffenen Eintrag in Room markiert (`lastError`).
3. `PlaybackRules.nextPlayableIndex` sucht den nächsten noch nicht fehlgeschlagenen Eintrag.
4. Ist einer vorhanden, wird dorthin gesprungen; andernfalls pausiert der Player.
5. Beim erneuten manuellen Start eines Eintrags wird das Fehlerflag gelöscht.

### 4.5 Update-Prüfung

1. `UpdateScheduler` plant periodische Arbeit (24 h, erste nach 12 h) und eine Einmalprüfung beim Start (falls > 12 h seit letzter Prüfung).
2. `UpdateRepository.checkForUpdate` ruft `GitHubReleaseClient` auf.
3. Client validiert HTTPS/Hosts, ignoriert Drafts/Pre-Releases, parst Version, Assets und Prüfsumme.
4. `UpdateStore` speichert letzten Check, Fehler, gecachtes Release, gesehene Version und Snooze.
5. `UpdatePromptPolicy` entscheidet, ob automatisch erinnert wird.
6. Download/Installation laufen nur auf ausdrückliche Nutzeraktion über `UpdateInstaller`.

---

## 5. Persistenz

### 5.1 Room (Playlists)

- Tabelle `playlists` (Name, Erstellzeit, Sortierschlüssel) und Tabelle `videos`.
- Fremdschlüssel `videos.playlistId` → `playlists.id` mit `ON DELETE CASCADE`; beim Löschen einer Playlist verschwinden nur Referenzen, nie Dateien.
- Eindeutiger Index auf `(playlistId, uri)`: dasselbe Video darf in mehreren Playlists liegen, aber nicht doppelt in derselben.
- `videos.playCount` speichert die Wiederholungsanzahl (0 = unendlich, 1 = einmal, 2–10 = Anzahl).
- `videos.positionMs` speichert die letzte Position **pro Video**; `sortOrder` bestimmt die Reihenfolge und wird nach jedem Verschieben normalisiert.
- Schemaexport nach `app/schemas/` ist aktiviert. `MIGRATION_1_2` überführt die bisherige Einzel-Playlist verlustfrei in Playlist 1 („Meine Playlist“) und erhält IDs, Reihenfolge, Titel, Dauer und Fehlerflags.
- `fallbackToDestructiveMigration` ist **nicht** aktiv. Künftige Schemaänderungen brauchen eine explizite `Migration`.

**Regel für neue Versionen:**

1. Entity ändern und Datenbankversion erhöhen.
2. `Migration` von alter zu neuer Version schreiben.
3. Migrationstest ergänzen (Room-Testing).
4. Schema-JSON committen.
5. Niemals Nutzerdaten durch destruktive Migration verlieren.

### 5.2 SharedPreferences

| Datei | Inhalt |
|---|---|
| `playback_state` | aktive Playlist-ID; pro Playlist letzte Medien-ID, Index, Position, Repeat, Volume, Speed, Shuffle, playWhenReady (Playlist 1 nutzt die alten Schlüsselnamen) |
| `update_state` | letzter Check/Fehler, gecachtes Release, gesehene Version, Snooze, Auto-Check |
| `ui_prefs` | Ausblenden des Benachrichtigungshinweises, gewähltes Design (`theme_mode`) |
| `library_prefs` | Favoriten-URIs und zuletzt gespielte Videos |

Die Werte werden beim Lesen validiert und auf sichere Bereiche begrenzt (z. B. Repeat 0–2, Volume 0–1).

### 5.3 Cache

- Update-APKs liegen in `cacheDir/updates`.
- Nach erfolgreicher Installation bzw. nach 7 Tagen werden sie beim App-Start entfernt.
- Der Nutzer kann den Cache über Android-Einstellungen leeren.

---

## 6. Wiedergabe- und Navigationsregeln

`PlaybackRules` ist absichtlich frei von Android-Abhängigkeiten:

- `nextRepeatMode`: ALL → ONE → OFF → ALL.
- `adjacentIndex`: Vor/Zurück inklusive Wrap-Verhalten je nach Repeat-Modus.
- `nextPlayableIndex`: überspringt fehlgeschlagene Einträge, verhindert Endlosschleifen.
- `shouldRepeatVideo`: entscheidet anhand von Konfiguration und abgeschlossenen Wiedergaben, ob ein einzelnes Video erneut startet.

Diese Regeln werden sowohl von der UI (manuelles Vor/Zurück) als auch vom Service (Fehler-Skip, Wiederholungsanzahl) verwendet, damit das Verhalten konsistent ist.

---

## 7. Update-Sicherheit

- **Host-Allowlist:** nur `github.com`, `api.github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com`, `github-releases.githubusercontent.com`.
- **HTTPS-Zwang**, keine fremden Redirects, Größenlimits für APK und Prüfsummendatei.
- **SHA-256** aus Release-Text und/oder `.sha256`-Asset; Widerspruch ⇒ Abbruch.
- **Paketname, versionName, versionCode** müssen zum Release passen.
- **Signaturzertifikat** muss mit der installierten App übereinstimmen.
- **Installation** nur nach Nutzerbestätigung über den System-Paketinstaller (`ACTION_VIEW` auf FileProvider-URI, `application/vnd.android.package-archive`).
- **Kein stilles Installieren, kein Root, kein Umgehen von Android-Bestätigungen.**

---

## 8. Erweiterungspunkte

### Neue UI-Funktion

1. Zustand in `PlaybackUiState` oder einem neuen UiState ergänzen.
2. Aktion im `PlayerViewModel` (oder einem neuen ViewModel) implementieren.
3. Compose-Element in `PlayerScreen`/`SettingsSheet` ergänzen.
4. Reine Logik in eine testbare Funktion auslagern.
5. Test ergänzen, Debug-/Release-Build prüfen.

### Neue Datenbankfelder

1. Entity + DAO anpassen.
2. Datenbankversion erhöhen, `Migration` schreiben.
3. Schemaexport prüfen.
4. Migrationstest und Repository-Tests ergänzen.

### Neue Update-Quelle

Nicht vorgesehen. Das System ist bewusst auf das offizielle GitHub-Repository beschränkt. Eine andere Quelle würde die Host-Allowlist, Signaturprüfung und Bedrohungsanalyse verändern und muss ausdrücklich dokumentiert und getestet werden.

### Ersatz der UI

Die UI kommuniziert nur über ViewModels, `MediaController` und Room. Ein Austausch (z. B. Views statt Compose) ist möglich, ohne die Wiedergabe- oder Datenlogik zu duplizieren.

---

## 9. Bewusste Nicht-Entscheidungen

- **Kein DI-Framework** (Hilt/Koin): Der Container ist klein und explizit; das erleichtert Tests und hält die Abhängigkeiten sichtbar.
- **Kein eigener Player in der UI:** verhindert Doppelwiedergabe und Zustandsdivergenz.
- **Keine WebView:** kein HTML-Player, keine Remote-Inhalte.
- **Kein Billing, keine Accounts, keine Cloud:** reduziert Angriffsfläche und Datenschutzrisiko.
- **Keine Hintergrunddienste außer Wiedergabe und Update-Prüfung.**

---

## 10. Bekannte technische Schulden

- Update-Installationsablauf ist mangels Gerät nicht Ende-zu-Ende getestet.
- Galerie-Vorschau, PiP, Vollbild-Gesten, Untertitel und die Wiederholungsanzahl pro Video sind nicht auf echter Hardware getestet.
- Keine instrumentierten UI-Tests (`androidTest`) ausgeführt.
- Keine Baseline-Profile oder Makrobenchmarks.
- Thumbnail-Erzeugung kann bei exotischen Codecs fehlschlagen; die Wiedergabe bleibt davon unabhängig.
- Einige Android-APIs sind als deprecated markiert (Statusbar-/Navigationsbar-Farben); funktional unkritisch.

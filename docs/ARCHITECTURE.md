# Architektur

Dieses Dokument beschreibt den Aufbau von **VideoPlayerApp 1.0.0** und die Regeln, die bei Erweiterungen eingehalten werden sollten.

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
│  MainActivity → PlayerRoute → PlayerScreen / SettingsSheet  │
│  UpdateDialog · LegalDialog · Theme                         │
│  PlayerViewModel · UpdateViewModel                          │
│         │ MediaController (Binder)      │ Coroutines        │
├─────────┼────────────────────────────────┼──────────────────┤
│ PlaybackService (Media3 MediaSessionService)                │
│  ExoPlayer · MediaSession · Notification · AudioFocus       │
│  PlaybackRules (pur) · MediaItemMapper                      │
├──────────────────────────────┬───────────────────────────────┤
│ data                          │ update                        │
│  Room (Playlist = Wahrheit)   │  GitHubReleaseClient          │
│  PlaylistRepository           │  UpdateRepository             │
│  PlaybackStateStore (Prefs)   │  UpdateStore (Prefs)          │
│  VideoMetadataReader          │  ApkVerifier                  │
│                               │  UpdateInstaller              │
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
| `data/AppDatabase.kt` | Room-Datenbank, Version 1, Schemaexport aktiviert. |
| `data/VideoEntity.kt` | Playlist-Eintrag: URI, Titel, Dauer, Sortierschlüssel, Fehlertext. |
| `data/VideoDao.kt` | Abfragen und Transaktionen für Reihenfolge/CRUD. |
| `data/PlaylistRepository.kt` | Fachlogik: hinzufügen, deduplizieren, verschieben, entfernen, Fehlerflags. |
| `data/VideoMetadataReader.kt` | Liest Anzeigename und Dauer über `ContentResolver`/`MediaMetadataRetriever`. |
| `data/PlaybackStateStore.kt` | SharedPreferences für letztes Video, Position, Repeat, Volume, playWhenReady. |
| `playback/PlaybackService.kt` | Besitzt den ExoPlayer, verbindet MediaSession, behandelt Fehler, persistiert Zustand, stellt die Playlist wieder her. |
| `playback/PlaybackRules.kt` | Reine Regeln für Repeat-Zyklus, Vor/Zurück und Fehler-Skip. |
| `playback/MediaItemMapper.kt` | `VideoEntity` → `MediaItem` mit Metadaten. |
| `playback/PlaybackNotification.kt` | Medienkanal/-benachrichtigung. |
| `ui/PlayerViewModel.kt` | Verbindet `MediaController`, beobachtet Player-Ereignisse, führt Playlist- und Wiedergabeaktionen aus. |
| `ui/UpdateViewModel.kt` | Update-Status, Prüfen, Snooze, Download, Installation, Öffnen der Release-Seite. |
| `ui/PlayerScreen.kt` | Hauptoberfläche, SAF-Mehrfachauswahl, Playlist, Dialoge. |
| `ui/SettingsSheet.kt` | Einstellungen und rechtliche Dialoge. |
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

1. SAF-Picker liefert `content://`-URIs mit persistierbarer Leseberechtigung.
2. `PlayerViewModel.addVideos` ruft `PlaylistRepository.addUris`.
3. Repository liest Metadaten, ignoriert Duplikate (Unique-Index auf URI), hängt Einträge mit fortlaufendem `sortOrder` an.
4. Room-Flow aktualisiert die UI.
5. Der Service wird über den Controller angewiesen, die Medienliste neu aufzubauen; die aktuelle Wiedergabe bleibt erhalten, wenn möglich.

### 4.3 Wiedergabe

- Die UI ruft **nie** direkt einen Player auf, sondern `PlayerViewModel` → `MediaController`.
- Der Service bleibt die einzige Instanz mit echtem `ExoPlayer`.
- Der Controller spiegelt `isPlaying`, Position, Dauer, Repeat-Modus und Medienliste in `PlaybackUiState`.
- Die Benachrichtigung wird von Media3 aus der Session erzeugt; Play/Pause/Prev/Next laufen über dieselben Player-Kommandos.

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

### 5.1 Room (Playlist)

- Tabelle `videos` mit Unique-Index auf `uri`.
- `sortOrder` bestimmt die Reihenfolge; nach jedem Verschieben wird normalisiert.
- Schemaexport nach `app/schemas/` ist aktiviert, damit Migrationen getestet werden können.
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
| `playback_state` | letzte Medien-ID, Index, Position, Repeat, Volume, playWhenReady |
| `update_state` | letzter Check/Fehler, gecachtes Release, gesehene Version, Snooze, Auto-Check |
| `ui_prefs` | Ausblenden des Benachrichtigungshinweises |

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

Diese Regeln werden sowohl von der UI (manuelles Vor/Zurück) als auch vom Service (Fehler-Skip) verwendet, damit das Verhalten konsistent ist.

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
- Keine instrumentierten UI-Tests (`androidTest`) ausgeführt.
- Keine Baseline-Profile oder Makrobenchmarks.
- Thumbnail-Erzeugung kann bei exotischen Codecs fehlschlagen; die Wiedergabe bleibt davon unabhängig.
- Einige Android-APIs sind als deprecated markiert (Statusbar-/Navigationsbar-Farben); funktional unkritisch.

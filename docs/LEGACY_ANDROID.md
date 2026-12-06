# Kompatibilität und Legacy-Android

Dieses Dokument erklärt ehrlich, warum **Android 4.x und 3.x nicht unterstützt werden**, obwohl der ursprüngliche Wunsch eine sehr breite Kompatibilität umfasste, und wie ein separater Legacy-Weg aussehen könnte.

---

## 1. Kurzfassung

| Android | API | Status | Begründung |
|---|---|---|---|
| Android 5.0 – 5.1 | 21–22 | **unterstützt** | `minSdk 21` |
| Android 6 – 8.1 | 23–27 | unterstützt | |
| Android 9 – 12L | 28–32 | unterstützt | |
| Android 13 – 15 | 33–35 | unterstützt | Benachrichtigungsberechtigung ab 33 |
| Android 16 | 36 | gebaut mit `compileSdk 36`, `targetSdk 35` | Laufzeit nicht auf Hardware getestet |
| Android 4.0 – 4.4 | 14–20 | **nicht unterstützt** | siehe unten |
| Android 3.x | 11–13 | **nicht unterstützt** | siehe unten |

**Es gibt keine versteckte Legacy-Unterstützung.** Die veröffentlichte APK lässt sich auf Android 4.x nicht installieren (`minSdk 21`).

---

## 2. Warum API 21 und nicht API 14?

Die gewünschte Architektur (Kotlin, Jetpack Compose, Media3 `MediaSessionService`, Room, WorkManager) setzt Mindestversionen voraus, die weit über Android 4.0 liegen:

| Baustein | Mindest-API | Konsequenz |
|---|---|---|
| Jetpack Compose (Material3) | 21 | Ohne Compose müsste die gesamte UI in Views neu geschrieben werden. |
| `androidx.media3:media3-session` 1.4.1 | 21 | MediaSessionService und die moderne Benachrichtigungs-/Lock-Screen-Integration fehlen darunter. |
| Media3 1.5+ | 23 | Neuere Media3-Versionen schließen Android 5.0 aus; deshalb bewusst 1.4.1. |
| Room 2.6.1 | 21 (Runtime) | Ältere Room-Versionen wären nötig, mit anderer API und anderem Verhalten. |
| WorkManager 2.10.1 | 21 | Für die tägliche Update-Prüfung; darunter wäre ein `AlarmManager`-Ersatz nötig. |
| AndroidX Core/Activity/Lifecycle | 21 | Große Teile des AndroidX-Ökosystems haben API 21 als Minimum. |
| Storage Access Framework | 19 | Auf API 14–18 gäbe es keinen `ACTION_OPEN_DOCUMENT`-Dialog; Dateizugriff müsste über Pfade und Berechtigungen laufen. |
| TLS 1.2 / moderne GitHub-API | praktisch 20+ | Sehr alte Geräte haben veraltete TLS-Stacks; GitHub erfordert aktuelle TLS-Versionen. |

**Fazit:** Eine einzelne Codebasis, die gleichzeitig Compose/Media3 auf API 21+ und Android 4.0 auf API 14 unterstützt, ist nicht realistisch. Ein „minSdk 14“-Build würde die moderne Architektur verlieren und wäre faktisch eine andere App.

---

## 3. Was auf Android 4.x technisch möglich wäre

Eine **separate Legacy-App** wäre denkbar, aber mit erheblichem Aufwand und Funktionsverlust:

### Möglicher Technik-Stack

- Java oder älteres Kotlin ohne Compose, **Views/XML**.
- **ExoPlayer 2.x** (letzte Versionen mit API 16+; genaue Grenze je Release prüfen) oder `MediaPlayer` des Systems.
- **MediaSessionCompat** aus `androidx.media` statt Media3 `MediaSessionService`.
- **Vordergrunddienst** mit `startForeground` und eigener Benachrichtigung; auf Android 4.x ohne Kanäle und ohne MediaStyle-Komfort.
- **SQLiteOpenHelper** statt Room.
- **SharedPreferences** wie bisher.
- **`ACTION_GET_CONTENT`** oder Dateipfad-Zugriff statt SAF; Berechtigungen `READ_EXTERNAL_STORAGE`.
- Update-Prüfung über `HttpURLConnection` mit TLS 1.2; ältere Geräte brauchen ggf. einen Proxy oder schaffen die Verbindung nicht.
- Kein WorkManager: `AlarmManager` + `BroadcastReceiver` für periodische Prüfungen.

### Funktionsverluste gegenüber 1.0.2

- Keine moderne Compose-Oberfläche.
- Eingeschränkte Lock-Screen-/Bluetooth-Steuerung, abhängig vom Hersteller.
- Keine Media3-Playlist mit automatischem Übergang; Übergänge müssten manuell behandelt werden.
- Kein `onPlaybackResumption`.
- Keine garantierte Hintergrundwiedergabe über Prozessgrenzen; Android 4.x killt Dienste aggressiver.
- Update-Installation und Signaturprüfung müssten separat implementiert werden.
- Keine Garantie für TLS-Verbindungen zu GitHub.
- Deutlich höherer Testaufwand auf alten Geräten und Hersteller-ROMs.

### Aufwand

Grob geschätzt: ein eigenes Modul oder Repository mit eigener UI, eigenem Player-Layer, eigener Datenhaltung, eigenen Tests und eigener Release-Pipeline. Das ist **kein Port**, sondern eine zweite App.

---

## 4. Android 3.x (Honeycomb)

Android 3.x (API 11–13) ist noch weiter entfernt:

- Tablet-only-Ära, sehr geringe Verbreitung.
- Viele AndroidX-Bibliotheken unterstützen es nicht.
- Moderne TLS-Stacks fehlen häufig.
- Selbst eine Legacy-App mit `minSdk 14` würde API 11–13 ausschließen.

**Empfehlung:** Android 3.x nicht unterstützen. Wenn überhaupt, wäre ein eigener, stark reduzierter Player mit `minSdk 11` und System-`MediaPlayer` denkbar – ohne Playlist-Komfort, ohne Updates, ohne moderne Sicherheitsgarantien. Das wäre ein anderes Produkt.

---

## 5. Könnte man `minSdk` senken?

### Auf 19 (Android 4.4)

- SAF wäre verfügbar.
- Aber: Compose, Media3 1.4.1, Room 2.6.1 und WorkManager 2.10.1 verlangen API 21.
- Man müsste alle vier ersetzen und die UI neu schreiben. Das Ergebnis wäre nicht mehr diese App.

### Auf 16 (Android 4.1)

- Kein SAF, keine modernen AndroidX-Bibliotheken, kein Compose.
- Sehr aufwendig, hoher Funktionsverlust.

### Auf 14 (Android 4.0)

- Praktisch nur mit System-`MediaPlayer`, eigenen Views, eigenem SQLite und ohne AndroidX.
- Nicht mit der aktuellen Architektur vereinbar.

---

## 6. Empfohlener Weg für echte Legacy-Unterstützung

1. **Eigenes Repository** oder eigenes Modul `legacy/` mit separater Anwendung-ID (z. B. `com.baschar.videoplayer.legacy`).
2. **Eigene UI** mit Views/XML und schlichter Playlist.
3. **Eigener Player-Layer** (ExoPlayer 2.x oder `MediaPlayer`).
4. **Eigene Datenhaltung** (`SQLiteOpenHelper`).
5. **Eigene Update-Pipeline** mit derselben Signatur und denselben Sicherheitsregeln, aber ohne WorkManager.
6. **Eigene Testmatrix** auf echten Altgeräten; Emulatoren für API 14–19 sind langsam und bilden Hersteller-ROMs schlecht ab.
7. **Klare Kommunikation**: Die Legacy-App ist funktional reduziert und erhält möglicherweise keine Updates mehr.

---

## 7. Was Nutzer auf Android 4.x heute tun können

- Ein anderes, älteres Player-Programm verwenden, das API 14 unterstützt.
- Ein neueres Gerät oder eine Custom-ROM mit höherer Android-Version nutzen.
- Die Videos auf ein unterstütztes Gerät übertragen (die App selbst kopiert keine Dateien).

---

## 8. Ehrliche Einordnung

Die Entscheidung für `minSdk 21` ist ein bewusster Kompromiss:

- **Vorteil:** moderne, wartbare Architektur, sichere Updates, gute Hintergrundwiedergabe, testbare Kernlogik.
- **Nachteil:** Android 4.x und 3.x bleiben außen vor.

Diese Einschränkung wird nicht versteckt. Sie ist im README, im Changelog und hier dokumentiert. Eine zukünftige Legacy-App ist möglich, aber ein eigenes Projekt – keine bloße Einstellung in `build.gradle.kts`.

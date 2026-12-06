# Release-Prozess

Dieses Dokument beschreibt, wie eine neue Version von **VideoPlayerApp** gebaut, signiert, geprüft und als GitHub-Release veröffentlicht wird. Es enthält **keine** echten Passwörter oder Schlüssel.

---

## 1. Versionierung

- **Semantic Versioning:** `MAJOR.MINOR.PATCH`.
  - MAJOR: inkompatible Änderungen (z. B. Datenformat ohne Migration, neue Mindest-Android-Version).
  - MINOR: neue Funktionen, abwärtskompatibel.
  - PATCH: Fehlerbehebungen, Sicherheitsfixes.
- `versionName` in `app/build.gradle.kts` muss zum Release-Tag passen (`v1.2.3` ⇔ `versionName = "1.2.3"`).
- `versionCode` muss bei jedem veröffentlichten Build **erhöht** werden (monoton steigend).
- Changelog in `CHANGELOG.md` ergänzen.
- Bei Datenbankänderungen: Version erhöhen, Migration schreiben, Schema exportieren, testen.

---

## 2. Voraussetzungen

- JDK 21.
- Android SDK Plattform 36, Build-Tools 36.0.0.
- Release-Keystore (außerhalb des Repositories) und Passwörter.
- `git` und `gh` (GitHub CLI), angemeldet mit dem Maintainer-Konto.
- Internetzugang für Abhängigkeiten und GitHub.

### Signaturwerte

Entweder über Umgebungsvariablen:

```text
VIDEOPLAYER_KEYSTORE=/sicherer/pfad/videoplayer-release.jks
VIDEOPLAYER_KEYSTORE_PASSWORD=…
VIDEOPLAYER_KEY_ALIAS=videoplayer
VIDEOPLAYER_KEY_PASSWORD=…
```

oder über `local.properties` (gitignoriert):

```properties
sdk.dir=C:/Pfad/zum/Android/Sdk
videoplayer.keystore=C:/sicherer/pfad/videoplayer-release.jks
videoplayer.keystore.password=…
videoplayer.key.alias=videoplayer
videoplayer.key.password=…
```

**Niemals** Keystore, Passwörter oder `local.properties` committen.

Fehlt die Signaturkonfiguration, baut `assembleRelease` eine **unsignierte** APK. Diese darf nicht veröffentlicht werden.

---

## 3. Build und Prüfung

```powershell
$env:JAVA_HOME="C:\Pfad\zu\jdk-21"
$env:ANDROID_HOME="C:\Pfad\zu\Android\Sdk"
cd VideoPlayerApp

# 1. Sauber bauen und Tests
.\gradlew.bat clean testDebugUnitTest assembleRelease --console=plain

# 2. Signatur prüfen
& "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat" verify --verbose `
  app\build\outputs\apk\release\app-release.apk

# 3. Zertifikat notieren
& "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat" verify --print-certs `
  app\build\outputs\apk\release\app-release.apk

# 4. Metadaten prüfen
& "$env:ANDROID_HOME\build-tools\36.0.0\aapt2.exe" dump badging `
  app\build\outputs\apk\release\app-release.apk

# 5. SHA-256 berechnen
(Get-FileHash app\build\outputs\apk\release\app-release.apk -Algorithm SHA256).Hash.ToLower()
```

### Release-Checkliste

- [ ] `versionName` und `versionCode` erhöht.
- [ ] `CHANGELOG.md` aktualisiert.
- [ ] Alle Unit-Tests grün.
- [ ] Debug- und Release-Build erfolgreich.
- [ ] APK mit v1/v2/v3 signiert (`Verifies: true`).
- [ ] Zertifikat entspricht dem offiziellen Projektzertifikat.
- [ ] `minSdk`/`targetSdk`/Berechtigungen unverändert oder bewusst dokumentiert.
- [ ] Keine Debug-Logs mit sensiblen Daten.
- [ ] Keine Secrets/Keystores im Commit.
- [ ] SHA-256 berechnet.
- [ ] README/Testdokumentation bei Bedarf aktualisiert.
- [ ] APK auf einem Gerät installiert und zumindest gestartet (falls verfügbar).

---

## 4. Release-Artefakte

Benennung:

```text
VideoPlayerApp-v1.0.0.apk
VideoPlayerApp-v1.0.0.apk.sha256
```

Inhalt der `.sha256`-Datei (eine Zeile, damit Kompatibilität mit gängigen Prüfwerkzeugen besteht):

```text
23f7eb45f731c71bb2fdb23f65e5d383a69672aab968d8be28e8e7983309caeb  VideoPlayerApp-v1.0.0.apk
```

Der Release-Text enthält zusätzlich eine maschinenlesbare Zeile:

```text
SHA256: 23f7eb45f731c71bb2fdb23f65e5d383a69672aab968d8be28e8e7983309caeb
```

Die App akzeptiert die Prüfsumme aus dem Release-Text **oder** aus der `.sha256`-Datei. Widersprechen sich beide, wird der Download verworfen.

**Wichtig:** Die Prüfsumme in README, SECURITY und Release-Text muss zum tatsächlich hochgeladenen APK passen. Nach jedem Rebuild neu berechnen.

---

## 5. GitHub-Release erstellen

### Variante A: GitHub CLI

```powershell
# Im Repository-Verzeichnis
gh release create v1.0.0 `
  "..\work\release\VideoPlayerApp-v1.0.0.apk" `
  "..\work\release\VideoPlayerApp-v1.0.0.apk.sha256" `
  --title "VideoPlayerApp v1.0.0" `
  --notes-file "..\work\release\notes-v1.0.0.md"
```

### Variante B: Web-Oberfläche

1. Repository → Releases → „Draft a new release“.
2. Tag `v1.0.0` erstellen (Ziel: `main`).
3. Titel und Beschreibung einfügen.
4. APK und `.sha256` als Assets hochladen.
5. **Nicht** als Pre-Release markieren, wenn es die stabile Version ist.
6. Veröffentlichen.

### Release-Text-Vorlage

```markdown
## VideoPlayerApp v1.0.0

Erste öffentliche Version: lokaler Video-Player mit Playlist, Endlosschleife,
Hintergrundwiedergabe und sicheren GitHub-Updates.

### Änderungen
- …

### Kompatibilität
- Android 5.0 (API 21) bis Android 15 (API 35), gebaut mit compileSdk 36.
- Android 4.x wird nicht unterstützt (siehe docs/LEGACY_ANDROID.md).

### Installation
1. APK herunterladen.
2. Optional SHA-256 prüfen.
3. Installation aus der gewählten Quelle erlauben.

### Prüfsumme
SHA256: 23f7eb45f731c71bb2fdb23f65e5d383a69672aab968d8be28e8e7983309caeb

### Ehrlicher Testhinweis
42 automatisierte Tests bestanden; Build und Signatur geprüft.
Ein Test auf echter Hardware war in der Build-Umgebung nicht möglich.
Details: docs/TESTING.md
```

### Kritische Sicherheitsupdates

Enthält der Release-Text oder Titel `[CRITICAL]` oder `[SECURITY]`, hebt die App den Hinweis rot hervor. Diese Markierung nur für echte Sicherheitsfixes verwenden.

---

## 6. Update-Feed prüfen

Die App liest:

```text
https://api.github.com/repos/Baschar2010/VideoPlayerApp/releases/latest
```

Nach dem Release prüfen:

```powershell
gh api repos/Baschar2010/VideoPlayerApp/releases/latest `
  --jq '{tag_name, name, draft, prerelease, published_at, assets: [.assets[].name]}'
```

Erwartet:

- `draft: false`, `prerelease: false`.
- `tag_name` z. B. `v1.0.0`.
- Assets enthalten die APK und die `.sha256`-Datei.
- Die Asset-URLs zeigen auf `github.com` bzw. die GitHub-Content-Hosts.

**Hinweis:** GitHub markiert ein Release mit dem höchsten Versions-Tag als „latest“. Ältere Releases bleiben sichtbar, werden aber nicht als Update angeboten.

---

## 7. Nach dem Release

- [ ] Release-Seite im Browser prüfen.
- [ ] APK herunterladen und SHA-256 gegen die veröffentlichte Prüfsumme prüfen.
- [ ] Auf einem Gerät installieren und starten (falls verfügbar).
- [ ] Eine ältere installierte Version gegen das neue Release prüfen (Update-Dialog, Download, Installation).
- [ ] README/CHANGELOG/TESTING auf den neuen Stand bringen.
- [ ] Bei Sicherheitsfix: SECURITY.md/Advisory aktualisieren.

---

## 8. Rollback und fehlerhafte Releases

GitHub-Releases können nicht „zurückgezogen“ werden, ohne Spuren zu lassen, aber:

1. Fehlerhaftes Release als **Pre-Release** markieren oder Assets entfernen.
2. Ein neues, höheres Patch-Release mit Fix veröffentlichen.
3. Im Changelog klar dokumentieren, was falsch war.
4. Bei sicherheitskritischem Fehler: `[SECURITY]`-Release und Hinweis im Repository.
5. **Niemals** ein Release mit demselben Versionsnamen und anderem Inhalt überschreiben, wenn es bereits installiert sein könnte. Stattdessen neue Version.

---

## 9. Schlüsselverwaltung

- Keystore und Passwörter außerhalb des Repositories aufbewahren (verschlüsselt, mit Backup).
- Verlust des Schlüssels ⇒ bestehende Installationen können nicht aktualisiert werden; Nutzer müssen deinstallieren/neu installieren.
- Kompromittierung ⇒ neuer Schlüssel, neue Anwendung oder klarer Neuinstallationshinweis; siehe SECURITY.md.
- Zertifikat-Fingerabdruck:

```text
SHA-256: c0eeaa593a6cf60f376eb7c30d6fcb4ef5f3970a475790694e0edf3bc8638c85
```

---

## 10. Automatisierung (optional)

Ein GitHub-Actions-Workflow kann Tests und einen unsignierten Debug-Build ausführen. Signierte Releases sollten nur mit sicheren Secrets und manueller Freigabe erfolgen. Beispiel-Workflow: `.github/workflows/android.yml`.

Für reproduzierbare Builds gilt: gleiche JDK-/SDK-/Gradle-Versionen verwenden. Die Prüfsumme kann sich durch nicht-deterministische Build-Schritte dennoch ändern; sie wird daher immer am finalen Artefakt gemessen.

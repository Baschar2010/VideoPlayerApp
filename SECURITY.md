# Sicherheitsrichtlinie / Security Policy

**Projekt:** VideoPlayerApp (`com.baschar.videoplayer`)
**Repository:** <https://github.com/Baschar2010/VideoPlayerApp>
**Stand:** 6. Dezember 2026

---

## 1. Unterstützte Versionen

Sicherheitsupdates werden ausschließlich für die **jeweils neueste veröffentlichte Version** bereitgestellt.

| Version | Unterstützt |
|---|---|
| 1.1.0 | ✅ ja (aktuell) |
| 1.0.2 | ⚠️ veraltet – Update auf 1.1.0 empfohlen |
| 1.0.1 | ⚠️ veraltet – Update auf 1.1.0 empfohlen |
| 1.0.0 | ⚠️ veraltet – Update auf 1.1.0 empfohlen |
| ältere / nicht veröffentlichte Builds | ❌ nein |

Die App prüft selbst auf neue offizielle Releases. Ein Update wird nur angeboten, wenn es tatsächlich neuer ist, aus dem offiziellen Repository stammt und die Prüfsummen- und Signaturprüfung besteht.

---

## 2. Sicherheitsmodell in Kurzform

### Was die App schützt

- **Keine stillen Installationen.** Ein Update wird erst nach ausdrücklichem Tippen des Nutzers über den normalen Android-Paketinstaller installiert.
- **Nur offizielle Quellen.** Release-Metadaten kommen ausschließlich von der GitHub-API des Projekts. Downloads werden gegen eine Host-Allowlist geprüft:
  - `github.com`
  - `api.github.com`
  - `objects.githubusercontent.com`
  - `release-assets.githubusercontent.com`
  - `github-releases.githubusercontent.com`
- **Nur HTTPS.** Klartext-HTTP wird abgelehnt (`usesCleartextTraffic="false"`).
- **Integritätsprüfung.** Vor der Installation werden geprüft:
  1. SHA-256 der heruntergeladenen APK gegen die Prüfsumme aus dem Release-Text und/oder der `.sha256`-Datei,
  2. Paketname (`com.baschar.videoplayer`),
  3. Versionsname und Versionscode gegen die Release-Angaben,
  4. Signaturzertifikat der APK gegen das installierte Zertifikat.
- **Kein Root, kein Umgehen von Android-Sicherheitsmechanismen.** Die App fordert keine Root-Rechte an und versucht nicht, den Paketinstaller zu umgehen.
- **Keine Speicherberechtigungen.** Der Zugriff auf Videos erfolgt ausschließlich über vom Nutzer ausgewählte Storage-Access-Framework-URIs mit Lesezugriff.
- **Kein Backup der App-Daten.** `allowBackup="false"` verhindert, dass Playlist- und Wiedergabedaten in Cloud-Backups landen.
- **Keine dynamischen Code-Nachladen.** Die App lädt keinen ausführbaren Code außer der vom Nutzer bestätigten, signierten Update-APK.

### Was die App bewusst nicht tut

- Sie lädt keine Videos, Musik oder sonstige Inhalte aus dem Internet.
- Sie enthält keine Werbe-, Analyse- oder Crash-Reporting-SDKs.
- Sie öffnet keine WebView und lädt keine Web-Ressourcen.
- Sie sammelt keine Gerätekennungen, Standortdaten oder Nutzungsprofile.

### Grenzen des Modells

- Das Signaturzertifikat wird **beim ersten Release** als Vertrauensanker etabliert. Wer eine manipulierte APK mit demselben Zertifikat installieren kann, hat bereits Zugriff auf den Signaturschlüssel. Der private Schlüssel liegt nicht im Repository.
- Ein Gerät mit Root oder ein kompromittiertes Betriebssystem kann App-Prüfungen umgehen. Gegen ein bereits kompromittiertes Gerät schützt keine App.
- Die GitHub-Infrastruktur selbst wird als vertrauenswürdig angenommen. Ein kompromittiertes GitHub-Konto oder ein manipuliertes Release kann theoretisch eine schädliche APK verbreiten; die Signaturprüfung verhindert dann immer noch die Installation, sofern der Angreifer nicht auch den privaten Signaturschlüssel besitzt.
- Debug-Builds und Release-Builds haben unterschiedliche Zertifikate und können sich gegenseitig nicht aktualisieren. Das ist beabsichtigt.

---

## 3. Umgang mit dem Signaturschlüssel

- Der private Release-Schlüssel (`.jks`) und seine Passwörter liegen **außerhalb** des Repositories und werden nicht versioniert.
- `local.properties` mit Signaturwerten ist in `.gitignore` eingetragen.
- In CI dürfen Signaturwerte nur über verschlüsselte Secrets bereitgestellt werden; sie dürfen nie in Logs erscheinen.
- Das Release-Zertifikat (öffentlicher Fingerabdruck) ist:

```text
SHA-256: c0eeaa593a6cf60f376eb7c30d6fcb4ef5f3970a475790694e0edf3bc8638c85
SHA-1:   722b78a0d1174074a6bde271997370fd3066d725
```

Der Fingerabdruck kann mit folgendem Befehl geprüft werden:

```bash
apksigner verify --print-certs VideoPlayerApp-v1.1.0.apk
```

- Bei Verdacht auf Schlüsselkompromittierung: Schlüssel rotieren, neue Paketkennung oder Neuinstallationshinweis dokumentieren, alle Nutzer über ein kritisches Release informieren.

---

## 4. Sicherheitslücke melden

Bitte **keine öffentlichen GitHub-Issues für Sicherheitslücken** anlegen, solange die Lücke nicht behoben ist.

Meldeweg:

1. Öffne eine **private Sicherheitsmeldung** über die GitHub-Funktion „Report a vulnerability“ im Repository (Security → Advisories → Report a vulnerability), falls verfügbar.
2. Alternativ: kontaktiere den Maintainer über das GitHub-Profil <https://github.com/Baschar2010> und bitte um einen privaten Kanal.

Bitte gib an:

- betroffene Version(en),
- Android-Version und Gerät/Emulator,
- reproduzierbare Schritte,
- erwartetes und tatsächliches Verhalten,
- mögliche Auswirkungen (z. B. Datenleck, Codeausführung, Umgehung der Signaturprüfung),
- ob ein Proof of Concept existiert.

**Bitte veröffentliche keine Exploit-Details, bevor ein Fix verfügbar ist.**

### Reaktionszeiten (Best Effort)

Dieses Projekt wird ehrenamtlich gepflegt. Es gibt keine garantierte Reaktionszeit. Angestrebt sind:

- Eingangsbestätigung: innerhalb von 7 Tagen,
- Erste Einschätzung: innerhalb von 14 Tagen,
- Fix oder Zwischenstand: abhängig von Schwere und Machbarkeit.

Kritische Lücken werden vorrangig behandelt und – wenn sinnvoll – als Release mit `[SECURITY]`/`[CRITICAL]`-Marker veröffentlicht.

---

## 5. Härtung für Mitentwickler

- Keine Secrets, Keystores, Tokens oder `local.properties` committen.
- Neue Abhängigkeiten nur aus vertrauenswürdigen Quellen (Maven Central, Google Maven) und mit geprüfter Lizenz.
- Netzwerkcode muss HTTPS erzwingen, Hosts validieren, Größenlimits setzen und Fehler ohne Absturz behandeln.
- Dateipfade aus externen Quellen niemals ungeprüft verwenden.
- Update-bezogene Änderungen benötigen Tests für: Versionsvergleich, Host-Allowlist, Prüfsummen-Parsing, Signaturvergleich, Abbruch bei Manipulation.
- Vor jedem Release: `testDebugUnitTest`, `assembleRelease`, `apksigner verify`, SHA-256 neu berechnen und in README/Release-Text aktualisieren.

---

## 6. Offenlegung

Es sind derzeit keine bekannten, ungepatchten Sicherheitslücken dokumentiert. Diese Aussage ist keine Garantie. Bei Bekanntwerden werden Informationen hier und im Changelog ergänzt.

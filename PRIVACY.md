# Datenschutzerklärung / Privacy Policy

**VideoPlayerApp** · Paketkennung `com.baschar.videoplayer` · Version 1.1.0
Verantwortlich: **Baschar2010** · Kontakt: [GitHub Issues](https://github.com/Baschar2010/VideoPlayerApp/issues)
Stand: **9. Dezember 2026**

Diese Erklärung beschreibt, welche Daten die App verarbeitet. Sie ist bewusst technisch und ehrlich gehalten. Sie ist **keine Rechtsberatung**.

---

## 1. Kurzfassung

- Die App verarbeitet deine Videos **ausschließlich lokal auf deinem Gerät**.
- Es gibt **kein Benutzerkonto**, keine Anmeldung, keine Cloud, keine Werbung, keine Analyse- oder Tracking-SDKs.
- Es werden **keine Videos, Titel, Playlists oder Wiedergabeverläufe** an uns oder Dritte übertragen.
- Die einzige routinely stattfindende Netzwerkverbindung ist die **Update-Prüfung bei GitHub**. Dabei werden technisch notwendige Verbindungsdaten (u. a. IP-Adresse, User-Agent) an GitHub übertragen.
- Ein Update-Download findet nur statt, wenn du ihn ausdrücklich auslöst. Er kommt ausschließlich von offiziellen GitHub-Adressen dieses Projekts.

---

## 2. Verantwortlicher

Verantwortlich für die Verarbeitung im Sinne der DSGVO:

**Baschar2010**
GitHub-Profil: <https://github.com/Baschar2010>
Kontakt: <https://github.com/Baschar2010/VideoPlayerApp/issues>

Es ist keine gesonderte Datenschutzbeauftragte bzw. kein gesonderter Datenschutzbeauftragter bestellt, da die Voraussetzungen hierfür nicht vorliegen.

---

## 3. Welche Daten werden verarbeitet?

### 3.1 Lokal auf dem Gerät gespeicherte Daten

Die App speichert im **privaten App-Speicher** (für andere Apps nicht zugänglich):

| Datum | Zweck | Rechtsgrundlage |
|---|---|---|
| `content://`-URI der ausgewählten Videos | Zugriff auf die vom Nutzer freigegebene Datei | Art. 6 Abs. 1 lit. b DSGVO (Nutzung der App) |
| Anzeigename, Dauer und Dateigröße der Videos | Anzeige in Galerie und Playlist | Art. 6 Abs. 1 lit. b DSGVO |
| Playlist-Namen, Playlist-Reihenfolge, Hinzufügezeitpunkt | mehrere Playlists dauerhaft erhalten | Art. 6 Abs. 1 lit. b DSGVO |
| Letztes Video, Wiedergabeposition pro Video | Fortsetzen der Wiedergabe | Art. 6 Abs. 1 lit. b DSGVO |
| Wiederholungsanzahl pro Video | gewünschte Abspielhäufigkeit | Art. 6 Abs. 1 lit. b DSGVO |
| Lautstärke, Wiederholungsmodus, Geschwindigkeit, Shuffle | Einstellungen erhalten | Art. 6 Abs. 1 lit. b DSGVO |
| Favoriten und zuletzt gespielte Videos | Bibliotheksfunktionen | Art. 6 Abs. 1 lit. b DSGVO |
| Gewähltes Design (Hell/Dunkel/System) | Darstellung erhalten | Art. 6 Abs. 1 lit. b DSGVO |
| Update-Status (gesehene Version, „Später“, letzter Prüfzeitpunkt) | keine wiederholten Update-Hinweise | Art. 6 Abs. 1 lit. f DSGVO (berechtigtes Interesse an sicheren Updates) |
| Fehlerhinweise zu einzelnen Playlist-Einträgen | verständliche Fehleranzeige | Art. 6 Abs. 1 lit. b DSGVO |

Die Datenbank liegt unter dem privaten App-Verzeichnis (`videoplayer.db`), die Einstellungen in privaten `SharedPreferences`. Andere Apps können ohne Root nicht darauf zugreifen. Android-Backup ist für diese App **deaktiviert** (`allowBackup="false"`), damit die Daten nicht in eine Cloud-Sicherung gelangen.

**Deine Originalvideos werden nicht kopiert, verschoben, verändert oder gelöscht.** Für die In-App-Galerie liest die App die Mediendatenbank (`MediaStore.Video`) ausschließlich lesend, sofern du die Medienberechtigung erteilst. Für ausgewählte Dokumente erhält sie über das Storage Access Framework Lesezugriff.

### 3.2 Netzwerkdaten bei der Update-Prüfung

Die App ruft regelmäßig die offizielle GitHub-API auf:

```text
https://api.github.com/repos/Baschar2010/VideoPlayerApp/releases/latest
```

Dabei werden an GitHub übertragen:

- deine **IP-Adresse** (technisch notwendig für jede Internetverbindung),
- der **User-Agent** der App (z. B. `VideoPlayerApp/1.1.0`),
- Datum und Uhrzeit der Anfrage,
- die von GitHub zurückgegebene Release-Information.

Es werden **keine** Videoinhalte, Dateinamen, Playlistdaten, Standortdaten oder Gerätekennungen an GitHub gesendet. Es findet keine Anmeldung bei GitHub statt.

Empfänger ist die **GitHub, Inc.**, 88 Colin P. Kelly Jr. Street, San Francisco, CA 94107, USA. GitHub verarbeitet die Daten nach eigenen Datenschutzbestimmungen: <https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement>. GitHub stützt Übermittlungen aus der EU nach eigenen Angaben auf Standardvertragsklauseln bzw. den EU-US Data Privacy Framework. Auf die Verarbeitung durch GitHub haben wir keinen Einfluss.

Rechtsgrundlage: Art. 6 Abs. 1 lit. f DSGVO – berechtigtes Interesse, Nutzer über sicherheitsrelevante und funktionale Updates zu informieren. Die Prüfung kann in den Einstellungen **deaktiviert** werden. Eine manuelle Prüfung bleibt dann weiterhin möglich.

### 3.3 Netzwerkdaten beim Update-Download

Wenn du ein Update ausdrücklich herunterlädst, werden die APK und ggf. die Prüfsummendatei von offiziellen GitHub-Adressen geladen. Dabei gelten dieselben Verbindungsdaten wie oben. Die heruntergeladene APK wird im **Cache-Verzeichnis** der App (`cacheDir/updates`) gespeichert, per SHA-256 und Signatur geprüft und nach der Installation bzw. spätestens nach 7 Tagen (beim nächsten App-Start) gelöscht. Du kannst den App-Cache jederzeit über die Android-Einstellungen leeren.

Die Installation erfolgt ausschließlich über den **Android-Paketinstaller** nach deiner ausdrücklichen Bestätigung. Die App installiert nichts still und umgeht keine Sicherheitsmechanismen.

---

## 4. Berechtigungen und ihre Bedeutung

| Berechtigung | Warum? | Wann? |
|---|---|---|
| `INTERNET` | Update-Prüfung und vom Nutzer bestätigter Update-Download | nur dafür |
| `ACCESS_NETWORK_STATE` | WorkManager prüft, ob eine Netzwerkverbindung besteht | Hintergrundprüfung |
| `WAKE_LOCK` | Wiedergabe darf bei Bildschirm-aus weiterlaufen | während der Wiedergabe |
| `FOREGROUND_SERVICE` | Medienwiedergabe als Vordergrunddienst | während der Wiedergabe |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Android 14+ verlangt den spezifischen Diensttyp | während der Wiedergabe |
| `POST_NOTIFICATIONS` | Mediensteuerung in der Benachrichtigung (Android 13+) | optional, vom Nutzer erteilbar |
| `READ_MEDIA_VIDEO` (Android 13+) bzw. `READ_EXTERNAL_STORAGE` (Android ≤12, nur bis API 32) | **nur lesender** Zugriff auf die Videogalerie für die In-App-Bibliothek und Vorschaubilder | optional; wird erst beim Öffnen der Galerie angefragt |
| `REQUEST_INSTALL_PACKAGES` | Android-Paketinstaller für ein vom Nutzer bestätigtes Update öffnen | nur beim Update |
| `RECEIVE_BOOT_COMPLETED` | von WorkManager für die tägliche Update-Prüfung verwendet | nach Neustart, nur Update-Planung |

**Nicht** angefordert werden:

- `WRITE_EXTERNAL_STORAGE` oder `MANAGE_EXTERNAL_STORAGE`
- `READ_MEDIA_IMAGES`, `READ_MEDIA_AUDIO`, `READ_MEDIA_VISUAL_USER_SELECTED`
- Standort, Kamera, Mikrofon, Kontakte, Telefon, SMS
- `QUERY_ALL_PACKAGES`

Der Dateiauswahldialog wird vom Android-System (DocumentsUI) bereitgestellt. Die App erhält nur Zugriff auf die dort ausgewählten Dateien und speichert eine persistierbare Leseberechtigung für genau diese URIs. Wird die Medienberechtigung verweigert, bleiben der Android Photo Picker und der Dateiauswahldialog ohne diese Berechtigung nutzbar.

---

## 5. Speicherdauer und Löschung

- Lokale Daten bleiben so lange gespeichert, bis du sie löschst.
- **Playlist leeren:** entfernt alle Einträge aus der App-Datenbank; die Videodateien bleiben erhalten.
- **App-Daten löschen:** Android-Einstellungen → Apps → VideoPlayer → Speicher → Daten löschen.
- **Deinstallation:** Android entfernt die privaten App-Daten. Deine Videos bleiben selbstverständlich erhalten.
- **Update-Cache:** wird nach der Installation bzw. nach 7 Tagen bereinigt; zusätzlich über Android-Cache löschbar.
- **GitHub-Verbindungsdaten:** Unterliegen den Löschfristen von GitHub; darauf haben wir keinen Einfluss.

Es gibt keine serverseitige Speicherung durch uns. Wir betreiben keinen eigenen Server und keine Datenbank außerhalb deines Geräts.

---

## 6. Keine Weitergabe, kein Verkauf, keine Werbung

- Keine Weitergabe von Daten an Dritte außer der technisch notwendigen Übermittlung an GitHub für Update-Prüfung/-Download.
- Kein Verkauf von Daten.
- Keine Werbenetzwerke, keine Analyse-SDKs (z. B. Firebase Analytics, Crashlytics, AdMob), keine Social-Media-SDKs.
- Keine Profilbildung, keine automatisierte Entscheidungsfindung im Sinne von Art. 22 DSGVO.

---

## 7. Deine Rechte (DSGVO)

Soweit die DSGVO anwendbar ist, hast du insbesondere:

- **Auskunft** (Art. 15 DSGVO)
- **Berichtigung** (Art. 16 DSGVO)
- **Löschung** (Art. 17 DSGVO)
- **Einschränkung der Verarbeitung** (Art. 18 DSGVO)
- **Datenübertragbarkeit** (Art. 20 DSGVO)
- **Widerspruch** gegen Verarbeitungen auf Grundlage von Art. 6 Abs. 1 lit. f DSGVO (Art. 21 DSGVO)
- **Beschwerde** bei einer Datenschutzaufsichtsbehörde (Art. 77 DSGVO)

Da wir selbst keine personenbezogenen Daten auf eigenen Systemen speichern, betreffen Auskunfts- oder Löschansprüche in der Praxis vor allem die lokalen App-Daten (die du selbst löschen kannst) und die bei GitHub angefallenen Verbindungsdaten (dort geltend zu machen). Du erreichst uns über die GitHub Issues des Projekts.

---

## 8. Kinder und Jugendliche

Die App richtet sich nicht gezielt an Kinder. Es gibt keine Werbung, keine Käufe, keine Kommunikationsfunktionen und keine Erhebung von Altersangaben.

---

## 9. Änderungen dieser Erklärung

Bei neuen App-Versionen oder geänderten Datenflüssen wird diese Erklärung aktualisiert. Die jeweils aktuelle Fassung liegt im GitHub-Repository unter `PRIVACY.md`; das Datum oben wird angepasst. Wesentliche Änderungen werden im Changelog erwähnt.

---

## 10. Keine Rechtsberatung

Diese Erklärung beschreibt die technische Datenverarbeitung nach bestem Wissen. Sie ersetzt keine individuelle rechtliche Prüfung. Für eine Veröffentlichung im Google Play Store können zusätzliche Anforderungen gelten (z. B. Data-Safety-Formular, Löschungs-URL). Die App ist derzeit für die direkte Verteilung über GitHub-Releases vorgesehen.

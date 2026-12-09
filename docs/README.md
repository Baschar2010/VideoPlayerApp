# Dokumentation

| Dokument | Inhalt |
|---|---|
| [../README.md](../README.md) | Überblick, Funktionen, Installation, Kompatibilität |
| [../PRIVACY.md](../PRIVACY.md) | Datenschutzerklärung, DSGVO, Berechtigungen |
| [../SECURITY.md](../SECURITY.md) | Sicherheitsmodell, Meldeweg, Schlüssel |
| [../COPYRIGHT.md](../COPYRIGHT.md) | Urheberrecht, Marken, Nutzung |
| [../THIRD_PARTY_LICENSES.md](../THIRD_PARTY_LICENSES.md) | Lizenzen der Bibliotheken |
| [../CHANGELOG.md](../CHANGELOG.md) | Versionshistorie |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Aufbau, Datenfluss, Erweiterungspunkte |
| [TESTING.md](TESTING.md) | Testmatrix, Ergebnisse, offene Hardwaretests |
| [LEGACY_ANDROID.md](LEGACY_ANDROID.md) | Warum Android 4.x/3.x nicht unterstützt wird |
| [RELEASE.md](RELEASE.md) | Build, Signatur, GitHub-Release, Prüfsummen |

## Kurzüberblick

- **App:** VideoPlayerApp 1.1.0, Paket `com.baschar.videoplayer`.
- **Stack:** Kotlin, Jetpack Compose, Media3/ExoPlayer, Room, WorkManager.
- **Minimum:** Android 5.0 (API 21).
- **Lizenz:** MIT.
- **Updates:** ausschließlich offizielle GitHub-Releases, SHA-256- und Signaturprüfung.
- **Keine Cloud, keine Werbung, kein Konto, keine Tracker.**

## Ehrlicher Status

- 69 automatisierte Tests bestanden (inklusive Migration von 1.0.x).
- Debug- und Release-Build erfolgreich, Release-APK signiert (v1/v2/v3).
- **Kein Test auf echtem Gerät oder Emulator** in der Build-Umgebung.
- Update-Installation und Hintergrundwiedergabe sind implementiert, aber nicht auf Hardware verifiziert.

Details: [TESTING.md](TESTING.md).

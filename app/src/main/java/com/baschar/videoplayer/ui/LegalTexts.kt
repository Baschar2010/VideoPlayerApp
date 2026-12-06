package com.baschar.videoplayer.ui

/** In-app summaries. The repository contains the complete legal documents. */
object LegalTexts {

    data class Section(val heading: String, val body: String)

    val privacy = listOf(
        Section(
            "Alles bleibt auf deinem Gerät",
            "VideoPlayer lädt keine Videos hoch und überträgt keine Wiedergabedaten an Dritte. " +
                "Die App speichert nur Verweise (content://-URIs) auf die von dir ausgewählten " +
                "Dateien, die Playlist-Reihenfolge, den letzten Wiedergabepunkt, die " +
                "Lautstärke und den Wiederholungsmodus in einer lokalen Datenbank und in " +
                "lokalen Einstellungen.",
        ),
        Section(
            "Netzwerk",
            "Die einzige automatische Netzwerkverbindung ist die Update-Prüfung bei " +
                "api.github.com. Dabei werden technisch notwendige Verbindungsdaten wie deine " +
                "IP-Adresse an GitHub übertragen. Es gibt kein Benutzerkonto, keine Anmeldung, " +
                "keine Analyse und keine Werbe-Tracker. Die automatische Prüfung kann in den " +
                "Einstellungen deaktiviert werden; manuell prüfen bleibt möglich.",
        ),
        Section(
            "Berechtigungen",
            "Der Dateiauswahldialog (Storage Access Framework) gibt der App nur Lesezugriff " +
                "auf die von dir ausgewählten Videos. Es wird keine allgemeine Speicher- oder " +
                "Medienberechtigung angefordert. Benachrichtigungen werden für die " +
                "Mediensteuerung benötigt. Der Vordergrunddienst hält die Wiedergabe am Leben. " +
                "Internet wird ausschließlich für die Update-Prüfung genutzt. Die optionale " +
                "Berechtigung „Unbekannte Apps installieren“ wird nur für ein vom Nutzer " +
                "bestätigtes Update benötigt.",
        ),
        Section(
            "Speicherung und Löschung",
            "Playlist und Einstellungen liegen im privaten App-Speicher. Du kannst die " +
                "Playlist in der App leeren oder alle App-Daten über die Android-Einstellungen " +
                "löschen. Deine Originalvideos werden niemals verschoben, kopiert oder gelöscht. " +
                "Beim Deinstallieren entfernt Android die App-Daten.",
        ),
        Section(
            "Keine Werbung, kein Konto, kein Verkauf",
            "Es gibt keine Werbung, keine Abonnements, keine kostenpflichtigen Dienste, keine " +
                "Analyse-SDKs und keinen Verkauf von Daten. Die App funktioniert ohne Konto.",
        ),
        Section(
            "Urheberrecht",
            "Die App ist ein Player für private, rechtmäßig erworbene Videodateien. Sie bietet " +
                "keine Funktionen zum Herunterladen fremder Inhalte oder zum Umgehen von " +
                "Kopierschutz. Du bist für die Rechte an den abgespielten Dateien verantwortlich.",
        ),
        Section(
            "Hinweis",
            "Diese Zusammenfassung ist eine technische Beschreibung, keine Rechtsberatung. " +
                "Die vollständige Datenschutzerklärung und die Lizenzhinweise liegen im " +
                "GitHub-Repository.",
        ),
    )

    val licenses = listOf(
        Section(
            "App-Quellcode",
            "VideoPlayerApp, Copyright © 2026 Baschar2010. Veröffentlicht unter der MIT-Lizenz. " +
                "Der Quellcode ist öffentlich auf GitHub verfügbar.",
        ),
        Section(
            "AndroidX / Jetpack Compose / Media3 / Room / WorkManager",
            "Apache License 2.0. Entwickler: Google LLC / The Android Open Source Project. " +
                "Bei Weitergabe sind Lizenz- und Urheberrechtshinweise zu erhalten; Änderungen " +
                "sind zu kennzeichnen. Die vollständigen Hinweise stehen in " +
                "THIRD_PARTY_LICENSES.md.",
        ),
        Section(
            "Kotlin & kotlinx.coroutines",
            "Apache License 2.0. Entwickler: JetBrains s.r.o. und Contributors.",
        ),
        Section(
            "Coil und OkHttp",
            "Apache License 2.0. Entwickler: Coil Contributors bzw. Square, Inc. Coil wird nur " +
                "für lokale Video-Vorschaubilder verwendet.",
        ),
        Section(
            "Guava (über Media3)",
            "Apache License 2.0. Entwickler: Google LLC.",
        ),
        Section(
            "Nur für Tests, nicht in der APK enthalten",
            "JUnit (Eclipse Public License 1.0), Robolectric (MIT), AndroidX Test (Apache 2.0), " +
                "org.json (JSON License) und kotlinx-coroutines-test (Apache 2.0).",
        ),
        Section(
            "Material Icons",
            "Apache License 2.0. Entwickler: Google LLC.",
        ),
        Section(
            "Keine fremden Assets",
            "Die App enthält keine fremden Videos, Musikstücke, Schriftarten oder sonstigen " +
                "Medieninhalte. Alle verwendeten Bibliotheken sind für eine öffentliche " +
                "Veröffentlichung unter ihren jeweiligen Lizenzen geeignet.",
        ),
    )

    val about = listOf(
        Section(
            "VideoPlayer",
            "Ein lokaler Video-Player mit Playlist, automatischer Endlosschleife und echter " +
                "Hintergrundwiedergabe über Media3 MediaSessionService.",
        ),
        Section(
            "Datenschutz von Anfang an",
            "Keine Werbung, keine Tracker, keine Cloud, kein Konto, keine kostenpflichtigen " +
                "Dienste. Deine Videos bleiben dort, wo sie sind.",
        ),
        Section(
            "Open Source",
            "Der vollständige Quellcode, die Build-Anleitung, die Testergebnisse und die " +
                "Lizenzhinweise sind auf GitHub veröffentlicht.",
        ),
    )
}

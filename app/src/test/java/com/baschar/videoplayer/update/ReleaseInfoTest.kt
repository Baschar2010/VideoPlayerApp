package com.baschar.videoplayer.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseInfoTest {

    private val sha = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"

    private fun json(shaValue: String? = sha) = """
        {
          "tag": "v1.3.0",
          "version": "1.3.0",
          "name": "Version 1.3.0",
          "notes": "Neue Funktionen",
          "published_at": 1700000000000,
          "html_url": "https://github.com/Baschar2010/VideoPlayerApp/releases/tag/v1.3.0",
          "apk_url": "https://github.com/Baschar2010/VideoPlayerApp/releases/download/v1.3.0/app.apk",
          "checksum_url": null,
          "sha256": ${if (shaValue == null) "null" else "\"$shaValue\""},
          "critical": true
        }
    """.trimIndent()

    @Test
    fun roundTripKeepsAllFields() {
        val original = ReleaseInfo(
            tag = "v1.3.0",
            version = AppVersion(1, 3, 0),
            name = "Version 1.3.0",
            notes = "Neue Funktionen",
            publishedAtMillis = 1_700_000_000_000L,
            htmlUrl = "https://github.com/Baschar2010/VideoPlayerApp/releases/tag/v1.3.0",
            apkUrl = "https://github.com/Baschar2010/VideoPlayerApp/releases/download/v1.3.0/app.apk",
            checksumUrl = null,
            expectedSha256 = sha,
            critical = true,
        )
        assertEquals(original, ReleaseInfo.fromJson(original.toJson()))
    }

    @Test
    fun rejectsMissingOrInvalidJson() {
        assertNull(ReleaseInfo.fromJson(null))
        assertNull(ReleaseInfo.fromJson(""))
        assertNull(ReleaseInfo.fromJson("not json"))
    }

    @Test
    fun filtersMalformedSha256() {
        val parsed = ReleaseInfo.fromJson(json(shaValue = "abc"))
        assertEquals(null, parsed?.expectedSha256)
        assertTrue(parsed!!.critical)
    }

    @Test
    fun acceptsUppercaseShaAndNormalizesIt() {
        val parsed = ReleaseInfo.fromJson(json(shaValue = sha.uppercase()))
        assertEquals(sha, parsed?.expectedSha256)
    }

    @Test
    fun githubAssetValidationRejectsForeignHosts() {
        assertTrue(
            GitHubReleaseClient.isOfficialAssetUrl(
                "https://github.com/Baschar2010/VideoPlayerApp/releases/download/v1.0.0/VideoPlayerApp.apk",
            ),
        )
        assertTrue(
            GitHubReleaseClient.isOfficialAssetUrl(
                "https://objects.githubusercontent.com/some/asset",
            ),
        )
        assertFalse(
            GitHubReleaseClient.isOfficialAssetUrl("https://evil.example/app.apk"),
        )
        assertFalse(
            GitHubReleaseClient.isOfficialAssetUrl(
                "https://github.com/SomeoneElse/VideoPlayerApp/releases/download/v1/app.apk",
            ),
        )
        assertFalse(
            GitHubReleaseClient.isOfficialAssetUrl(
                "http://github.com/Baschar2010/VideoPlayerApp/releases/download/v1/app.apk",
            ),
        )
    }

    @Test
    fun releasePageValidationOnlyAcceptsOwnRepository() {
        assertTrue(
            GitHubReleaseClient.isOfficialReleasePage(
                "https://github.com/Baschar2010/VideoPlayerApp/releases/tag/v1.0.0",
            ),
        )
        assertFalse(
            GitHubReleaseClient.isOfficialReleasePage(
                "https://github.com/Baschar2010/OtherApp/releases/tag/v1.0.0",
            ),
        )
        assertFalse(
            GitHubReleaseClient.isOfficialReleasePage(
                "https://github.com.evil.example/Baschar2010/VideoPlayerApp/releases/tag/v1",
            ),
        )
    }

    @Test
    fun extractsChecksumFromReleaseBody() {
        val client = GitHubReleaseClient()
        assertEquals(
            sha,
            client.extractSha256FromReleaseBody("Notes\nSHA256: $sha\nMore notes"),
        )
        assertEquals(
            sha,
            client.extractSha256FromReleaseBody("Prüfsumme = ${sha.uppercase()}"),
        )
        assertNull(client.extractSha256FromReleaseBody("No checksum here"))
        assertNull(client.extractSha256FromReleaseBody("SHA256: abc"))
    }
}

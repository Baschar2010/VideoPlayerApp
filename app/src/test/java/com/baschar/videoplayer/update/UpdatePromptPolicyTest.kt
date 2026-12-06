package com.baschar.videoplayer.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class UpdatePromptPolicyTest {

    private val now = 1_700_000_000_000L
    private val installed = AppVersion(1, 0, 0)
    private val release = ReleaseInfo(
        tag = "v1.2.0",
        version = AppVersion(1, 2, 0),
        name = "v1.2.0",
        notes = "Changes",
        publishedAtMillis = now - TimeUnit.DAYS.toMillis(1),
        htmlUrl = "https://github.com/Baschar2010/VideoPlayerApp/releases/tag/v1.2.0",
        apkUrl = null,
        checksumUrl = null,
        expectedSha256 = null,
        critical = false,
    )

    private fun prefs(
        seenVersion: String? = null,
        snoozeVersion: String? = null,
        snoozeUntil: Long = 0L,
    ) = UpdateStore.UpdatePrefs(
        cachedRelease = release,
        lastAttemptAt = now,
        lastCheckAt = now,
        lastError = null,
        seenVersion = seenVersion,
        snoozeVersion = snoozeVersion,
        snoozeUntil = snoozeUntil,
        autoCheckEnabled = true,
    )

    @Test
    fun promptsForNewUnseenVersion() {
        assertTrue(UpdatePromptPolicy.shouldAutoPrompt(release, installed, prefs(), now))
    }

    @Test
    fun neverPromptsForSameOrOlderVersion() {
        assertFalse(
            UpdatePromptPolicy.shouldAutoPrompt(
                release,
                AppVersion(1, 2, 0),
                prefs(),
                now,
            ),
        )
        assertFalse(
            UpdatePromptPolicy.shouldAutoPrompt(
                release,
                AppVersion(2, 0, 0),
                prefs(),
                now,
            ),
        )
        assertFalse(UpdatePromptPolicy.shouldAutoPrompt(null, installed, prefs(), now))
    }

    @Test
    fun doesNotPromptTwiceForSeenVersion() {
        assertFalse(
            UpdatePromptPolicy.shouldAutoPrompt(
                release,
                installed,
                prefs(seenVersion = "1.2.0"),
                now,
            ),
        )
    }

    @Test
    fun snoozeSuppressesPromptUntilExpiry() {
        val until = now + TimeUnit.HOURS.toMillis(24)
        assertFalse(
            UpdatePromptPolicy.shouldAutoPrompt(
                release,
                installed,
                prefs(seenVersion = "1.2.0", snoozeVersion = "1.2.0", snoozeUntil = until),
                now,
            ),
        )
        assertTrue(
            UpdatePromptPolicy.shouldAutoPrompt(
                release,
                installed,
                prefs(seenVersion = "1.2.0", snoozeVersion = "1.2.0", snoozeUntil = until),
                until + 1,
            ),
        )
    }

    @Test
    fun snoozeForOtherVersionDoesNotBlockNewerPrompt() {
        val until = now + TimeUnit.HOURS.toMillis(24)
        assertTrue(
            UpdatePromptPolicy.shouldAutoPrompt(
                release,
                installed,
                prefs(snoozeVersion = "1.1.0", snoozeUntil = until),
                now,
            ),
        )
    }
}

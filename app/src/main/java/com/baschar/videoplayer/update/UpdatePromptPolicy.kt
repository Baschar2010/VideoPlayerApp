package com.baschar.videoplayer.update

import java.util.concurrent.TimeUnit

/**
 * Pure reminder policy, kept free of Android types so it can be unit tested thoroughly.
 *
 * Rules:
 *  - never prompt for an old/equal version;
 *  - no prompt while a "Später" snooze is active;
 *  - an expired snooze prompts again once;
 *  - a version that was already seen does not prompt on every launch;
 *  - the in-app banner remains visible independently.
 */
object UpdatePromptPolicy {

    val SNOOZE_DURATION_MS: Long = TimeUnit.HOURS.toMillis(24)

    fun shouldAutoPrompt(
        release: ReleaseInfo?,
        installedVersion: AppVersion,
        preferences: UpdateStore.UpdatePrefs,
        now: Long,
    ): Boolean {
        if (release == null || release.version <= installedVersion) return false
        val version = release.version.toString()
        val snoozeActive = preferences.snoozeVersion == version &&
            preferences.snoozeUntil > now
        if (snoozeActive) return false
        val snoozeExpired = preferences.snoozeVersion == version &&
            preferences.snoozeUntil in 1..now
        if (snoozeExpired) return true
        return preferences.seenVersion != version
    }
}

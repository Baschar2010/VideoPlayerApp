package com.baschar.videoplayer.update

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists the last GitHub check and the user's reminder decisions. It intentionally contains no
 * account identifiers or analytics data.
 */
class UpdateStore(context: Context) {

    private val preferences: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<UpdatePrefs> = _state.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _state.value = readState()
    }

    init {
        preferences.registerOnSharedPreferenceChangeListener(listener)
    }

    fun recordRelease(release: ReleaseInfo, now: Long) {
        preferences.edit {
            putString(KEY_CACHED_RELEASE, release.toJson())
            putLong(KEY_LAST_ATTEMPT_AT, now)
            putLong(KEY_LAST_CHECK_AT, now)
            remove(KEY_LAST_ERROR)
        }
    }

    fun recordNoRelease(now: Long) {
        preferences.edit {
            remove(KEY_CACHED_RELEASE)
            putLong(KEY_LAST_ATTEMPT_AT, now)
            putLong(KEY_LAST_CHECK_AT, now)
            remove(KEY_LAST_ERROR)
        }
    }

    fun recordError(message: String, now: Long) {
        preferences.edit {
            putLong(KEY_LAST_ATTEMPT_AT, now)
            putString(KEY_LAST_ERROR, message.take(500))
        }
    }

    fun markSeen(version: String) {
        preferences.edit { putString(KEY_SEEN_VERSION, version) }
    }

    fun snooze(version: String, untilMillis: Long) {
        preferences.edit {
            putString(KEY_SEEN_VERSION, version)
            putString(KEY_SNOOZE_VERSION, version)
            putLong(KEY_SNOOZE_UNTIL, untilMillis)
        }
    }

    fun clearSnooze() {
        preferences.edit {
            remove(KEY_SNOOZE_VERSION)
            remove(KEY_SNOOZE_UNTIL)
        }
    }

    fun setAutoCheckEnabled(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_AUTO_CHECK, enabled) }
    }

    private fun readState(): UpdatePrefs {
        val autoCheck = preferences.getBoolean(KEY_AUTO_CHECK, true)
        return UpdatePrefs(
            cachedRelease = ReleaseInfo.fromJson(preferences.getString(KEY_CACHED_RELEASE, null)),
            lastAttemptAt = preferences.getLong(KEY_LAST_ATTEMPT_AT, 0L),
            lastCheckAt = preferences.getLong(KEY_LAST_CHECK_AT, 0L),
            lastError = preferences.getString(KEY_LAST_ERROR, null),
            seenVersion = preferences.getString(KEY_SEEN_VERSION, null),
            snoozeVersion = preferences.getString(KEY_SNOOZE_VERSION, null),
            snoozeUntil = preferences.getLong(KEY_SNOOZE_UNTIL, 0L),
            autoCheckEnabled = autoCheck,
        )
    }

    data class UpdatePrefs(
        val cachedRelease: ReleaseInfo?,
        val lastAttemptAt: Long,
        val lastCheckAt: Long,
        val lastError: String?,
        val seenVersion: String?,
        val snoozeVersion: String?,
        val snoozeUntil: Long,
        val autoCheckEnabled: Boolean,
    )

    companion object {
        private const val PREFERENCES_NAME = "update_state"
        private const val KEY_CACHED_RELEASE = "cached_release"
        private const val KEY_LAST_ATTEMPT_AT = "last_attempt_at"
        private const val KEY_LAST_CHECK_AT = "last_check_at"
        private const val KEY_LAST_ERROR = "last_error"
        private const val KEY_SEEN_VERSION = "seen_version"
        private const val KEY_SNOOZE_VERSION = "snooze_version"
        private const val KEY_SNOOZE_UNTIL = "snooze_until"
        private const val KEY_AUTO_CHECK = "auto_check"
    }
}

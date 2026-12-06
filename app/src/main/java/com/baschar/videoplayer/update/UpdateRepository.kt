package com.baschar.videoplayer.update

import com.baschar.videoplayer.BuildConfig
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

class UpdateRepository(
    private val client: GitHubReleaseClient,
    val store: UpdateStore,
) {

    private val checkMutex = Mutex()

    val installedVersion: AppVersion =
        AppVersion.parse(BuildConfig.VERSION_NAME) ?: AppVersion(0, 0, 0)

    val installedVersionName: String = BuildConfig.VERSION_NAME

    fun cachedUpdate(): ReleaseInfo? =
        store.state.value.cachedRelease?.takeIf { it.version > installedVersion }

    /**
     * Performs one check. All failures are converted into a result and recorded for the UI; they
     * never crash the player or interrupt playback.
     */
    suspend fun checkForUpdate(): CheckResult = checkMutex.withLock {
        val now = System.currentTimeMillis()
        try {
            val release = client.fetchLatestRelease()
            if (release == null) {
                store.recordNoRelease(now)
                CheckResult.NoRelease
            } else {
                store.recordRelease(release, now)
                if (release.version > installedVersion) {
                    CheckResult.UpdateAvailable(release)
                } else {
                    CheckResult.UpToDate(release.version)
                }
            }
        } catch (exception: Exception) {
            val message = exception.message?.takeIf { it.isNotBlank() }
                ?: "Die Update-Prüfung ist fehlgeschlagen. Bitte später erneut versuchen."
            store.recordError(message, now)
            CheckResult.Failed(message)
        }
    }

    /** Checks at most every [minIntervalMs] while the app is opened. */
    suspend fun maybeCheckOnAppStart(
        minIntervalMs: Long = TimeUnit.HOURS.toMillis(12),
    ): CheckResult? {
        if (!store.state.value.autoCheckEnabled) return null
        val now = System.currentTimeMillis()
        val lastAttempt = store.state.value.lastAttemptAt
        if (lastAttempt > 0L && now - lastAttempt < minIntervalMs) return null
        return checkForUpdate()
    }

    sealed interface CheckResult {
        data class UpdateAvailable(val release: ReleaseInfo) : CheckResult
        data class UpToDate(val latestVersion: AppVersion) : CheckResult
        data object NoRelease : CheckResult
        data class Failed(val message: String) : CheckResult
    }
}

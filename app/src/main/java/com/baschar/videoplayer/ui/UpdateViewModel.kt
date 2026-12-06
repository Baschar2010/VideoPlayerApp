package com.baschar.videoplayer.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.baschar.videoplayer.VideoPlayerApp
import com.baschar.videoplayer.update.ApkInstallLauncher
import com.baschar.videoplayer.update.GitHubReleaseClient
import com.baschar.videoplayer.update.ReleaseInfo
import com.baschar.videoplayer.update.UpdateInstaller
import com.baschar.videoplayer.update.UpdatePromptPolicy
import com.baschar.videoplayer.update.UpdateRepository
import com.baschar.videoplayer.update.UpdateScheduler
import com.baschar.videoplayer.update.UpdateStore
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date

class UpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VideoPlayerApp
    private val repository: UpdateRepository = app.container.updateRepository
    private val store: UpdateStore = app.container.updateStore
    private val installer: UpdateInstaller = app.container.updateInstaller

    private val _checking = MutableStateFlow(false)
    private val _download = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    private val _promptConsumed = MutableStateFlow(false)
    private val _events = Channel<String>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<UpdateUiState> = combine(
        store.state,
        _checking,
        _download,
        _promptConsumed,
    ) { preferences, checking, download, promptConsumed ->
        val now = System.currentTimeMillis()
        val release = preferences.cachedRelease?.takeIf { it.version > repository.installedVersion }
        UpdateUiState(
            installedVersion = repository.installedVersionName,
            release = release,
            checking = checking,
            autoCheckEnabled = preferences.autoCheckEnabled,
            lastCheckedAt = preferences.lastCheckAt.takeIf { it > 0L },
            lastError = preferences.lastError,
            shouldAutoPrompt = !promptConsumed && UpdatePromptPolicy.shouldAutoPrompt(
                release = release,
                installedVersion = repository.installedVersion,
                preferences = preferences,
                now = now,
            ),
            download = download,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = initialState(),
    )

    init {
        viewModelScope.launch {
            // Silent automatic check. WorkManager also checks in the background; this makes the
            // result available immediately when the user opens the app.
            repository.maybeCheckOnAppStart()
        }
    }

    fun checkNow() {
        if (_checking.value) return
        viewModelScope.launch {
            _checking.value = true
            try {
                when (val result = repository.checkForUpdate()) {
                    is UpdateRepository.CheckResult.UpdateAvailable -> {
                        _events.send(
                            "Update ${result.release.version} ist verfügbar.",
                        )
                    }
                    is UpdateRepository.CheckResult.UpToDate -> {
                        _events.send("Version ${result.latestVersion} ist aktuell.")
                    }
                    UpdateRepository.CheckResult.NoRelease -> {
                        _events.send("Es wurde noch kein GitHub-Release veröffentlicht.")
                    }
                    is UpdateRepository.CheckResult.Failed -> {
                        _events.send(result.message)
                    }
                }
            } finally {
                _checking.value = false
            }
        }
    }

    /** Called when the update dialog becomes visible. Prevents repeated prompting. */
    fun onPromptShown() {
        val preferences = store.state.value
        val release = preferences.cachedRelease ?: return
        _promptConsumed.value = true
        store.markSeen(release.version.toString())
        val now = System.currentTimeMillis()
        if (preferences.snoozeVersion == release.version.toString() &&
            preferences.snoozeUntil in 1..now
        ) {
            store.clearSnooze()
        }
    }

    fun snooze(release: ReleaseInfo) {
        val now = System.currentTimeMillis()
        store.snooze(release.version.toString(), now + UpdatePromptPolicy.SNOOZE_DURATION_MS)
        _promptConsumed.value = true
        _events.trySend("Erinnerung in 24 Stunden.")
    }

    fun dismissDialog() {
        _promptConsumed.value = true
    }

    fun openReleasePage(context: android.content.Context, release: ReleaseInfo) {
        if (!GitHubReleaseClient.isOfficialReleasePage(release.htmlUrl)) {
            _events.trySend("Die Release-Adresse ist keine offizielle GitHub-Adresse.")
            return
        }
        store.markSeen(release.version.toString())
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure {
                _events.trySend("Die GitHub-Release-Seite konnte nicht geöffnet werden.")
            }
    }

    fun downloadAndVerify(release: ReleaseInfo) {
        val current = _download.value
        if (current is UpdateDownloadState.Downloading || current is UpdateDownloadState.Verifying) {
            return
        }
        _download.value = UpdateDownloadState.Downloading(0L, 0L)
        viewModelScope.launch {
            val result = installer.downloadAndVerify(release) { downloaded, total ->
                _download.value = if (total > 0L && downloaded >= total) {
                    UpdateDownloadState.Verifying
                } else {
                    UpdateDownloadState.Downloading(downloaded, total)
                }
            }
            when (result) {
                is UpdateInstaller.InstallResult.Ready -> {
                    _download.value = UpdateDownloadState.Ready(
                        filePath = result.file.absolutePath,
                        version = release.version.toString(),
                    )
                    _events.send(
                        "APK heruntergeladen. SHA-256-Prüfsumme und Signatur sind gültig.",
                    )
                }
                is UpdateInstaller.InstallResult.Failure -> {
                    _download.value = UpdateDownloadState.Error(result.message)
                    _events.send(result.message)
                }
            }
        }
    }

    fun install(context: android.content.Context) {
        val ready = _download.value as? UpdateDownloadState.Ready ?: return
        val file = File(ready.filePath)
        if (!file.exists()) {
            _download.value = UpdateDownloadState.Error(
                "Die heruntergeladene APK ist nicht mehr vorhanden. Bitte erneut herunterladen.",
            )
            return
        }
        when (ApkInstallLauncher.install(context, file)) {
            ApkInstallLauncher.InstallLaunchResult.Launched -> {
                _events.trySend(
                    "Android zeigt jetzt die Installationsbestätigung. Die App entscheidet nicht " +
                        "selbst über die Installation.",
                )
            }
            ApkInstallLauncher.InstallLaunchResult.PermissionRequired -> {
                ApkInstallLauncher.openInstallPermissionSettings(context)
                _events.trySend(
                    "Bitte „Installation aus unbekannten Quellen“ für VideoPlayer erlauben und " +
                        "danach erneut auf Installieren tippen.",
                )
            }
            ApkInstallLauncher.InstallLaunchResult.Failed -> {
                _events.trySend("Die Installationsoberfläche konnte nicht geöffnet werden.")
            }
        }
    }

    fun resetDownload() {
        if (_download.value !is UpdateDownloadState.Downloading &&
            _download.value !is UpdateDownloadState.Verifying
        ) {
            _download.value = UpdateDownloadState.Idle
        }
    }

    fun setAutoCheckEnabled(enabled: Boolean) {
        store.setAutoCheckEnabled(enabled)
        if (enabled) {
            UpdateScheduler.schedule(app)
        } else {
            UpdateScheduler.cancel(app)
        }
    }

    fun formattedLastCheck(): String? {
        val timestamp = uiState.value.lastCheckedAt ?: return null
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(timestamp))
    }

    private fun initialState(): UpdateUiState {
        val preferences = store.state.value
        val now = System.currentTimeMillis()
        val release = preferences.cachedRelease?.takeIf { it.version > repository.installedVersion }
        return UpdateUiState(
            installedVersion = repository.installedVersionName,
            release = release,
            autoCheckEnabled = preferences.autoCheckEnabled,
            lastCheckedAt = preferences.lastCheckAt.takeIf { it > 0L },
            lastError = preferences.lastError,
            shouldAutoPrompt = UpdatePromptPolicy.shouldAutoPrompt(
                release = release,
                installedVersion = repository.installedVersion,
                preferences = preferences,
                now = now,
            ),
        )
    }
}

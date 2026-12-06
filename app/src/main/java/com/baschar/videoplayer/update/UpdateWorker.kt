package com.baschar.videoplayer.update

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.baschar.videoplayer.VideoPlayerApp

class UpdateWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? VideoPlayerApp ?: return Result.success()
        if (!app.container.updateStore.state.value.autoCheckEnabled) return Result.success()
        app.container.updateRepository.checkForUpdate()
        // A failed check is stored and shown in the app. Retrying immediately would waste battery
        // and may hit GitHub's rate limit; the next 24h cycle is sufficient.
        return Result.success()
    }
}

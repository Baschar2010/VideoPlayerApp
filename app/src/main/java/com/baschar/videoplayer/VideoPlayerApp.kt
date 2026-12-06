package com.baschar.videoplayer

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.baschar.videoplayer.playback.PlaybackNotification
import com.baschar.videoplayer.update.UpdateScheduler

class VideoPlayerApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        PlaybackNotification.ensureChannel(this)

        if (container.updateStore.state.value.autoCheckEnabled) {
            UpdateScheduler.schedule(this)
        } else {
            UpdateScheduler.cancel(this)
        }
        container.updateInstaller.cleanupOldDownloads()
    }

    /**
     * Coil is used only for local thumbnails. VideoFrameDecoder renders a frame from the selected
     * content:// URI; no thumbnail or video data leaves the device.
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            add(VideoFrameDecoder.Factory())
        }
        .crossfade(180)
        .build()
}

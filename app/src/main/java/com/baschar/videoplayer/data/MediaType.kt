package com.baschar.videoplayer.data

object MediaType {
    const val VIDEO = "video"
    const val AUDIO = "audio"

    fun fromMime(mime: String?): String {
        val m = mime?.lowercase().orEmpty()
        return if (m.startsWith("audio/")) AUDIO else VIDEO
    }
}

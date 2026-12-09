package com.baschar.videoplayer.data

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-only favourites and recently played list. Keyed by content URI so the same video can be
 * recognised across playlists without duplicating media. Nothing leaves the device.
 */
class LibraryPrefs(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun favorites(): Set<String> =
        preferences.getStringSet(KEY_FAVORITES, emptySet())?.toSet().orEmpty()

    fun isFavorite(uri: String): Boolean = uri in favorites()

    /** Toggles the favourite flag and returns the new state. */
    fun toggleFavorite(uri: String): Boolean {
        val current = favorites().toMutableSet()
        val nowFavorite = if (!current.add(uri)) {
            current.remove(uri)
            false
        } else {
            true
        }
        preferences.edit { putStringSet(KEY_FAVORITES, current) }
        return nowFavorite
    }

    fun recent(limit: Int = 20): List<RecentItem> {
        val raw = preferences.getString(KEY_RECENT, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val uri = item.optString("uri").takeIf { it.isNotBlank() } ?: continue
                    val title = item.optString("title").takeIf { it.isNotBlank() } ?: "Video"
                    add(RecentItem(uri, title, item.optLong("playedAt", 0L)))
                }
            }.take(limit)
        }.getOrDefault(emptyList())
    }

    fun recordPlayed(uri: String, title: String) {
        if (uri.isBlank()) return
        val updated = buildList {
            add(RecentItem(uri, title, System.currentTimeMillis()))
            addAll(recent(limit = MAX_RECENT).filterNot { it.uri == uri })
        }.take(MAX_RECENT)
        val array = JSONArray()
        updated.forEach { item ->
            array.put(
                JSONObject()
                    .put("uri", item.uri)
                    .put("title", item.title)
                    .put("playedAt", item.playedAtMs),
            )
        }
        preferences.edit { putString(KEY_RECENT, array.toString()) }
    }

    data class RecentItem(
        val uri: String,
        val title: String,
        val playedAtMs: Long,
    )

    companion object {
        private const val PREFERENCES_NAME = "library_prefs"
        private const val KEY_FAVORITES = "favorite_uris"
        private const val KEY_RECENT = "recent_items"
        private const val MAX_RECENT = 20
    }
}

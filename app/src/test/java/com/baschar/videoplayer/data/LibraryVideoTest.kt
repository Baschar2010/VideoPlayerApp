package com.baschar.videoplayer.data

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Pure library filter/sort logic; no MediaStore or device access. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class LibraryVideoTest {

    private val alpha = video(1, "Alpha.mp4", durationMs = 60_000, size = 300, date = 30)
    private val beta = video(2, "beta.mp4", durationMs = 120_000, size = 100, date = 10)
    private val gamma = video(3, "Gamma.mp4", durationMs = 30_000, size = 200, date = 20)

    private fun video(
        id: Long,
        title: String,
        durationMs: Long,
        size: Long,
        date: Long,
    ) = LibraryVideo(
        id = id,
        uri = Uri.parse("content://media/external/video/media/$id"),
        title = title,
        durationMs = durationMs,
        sizeBytes = size,
        dateAddedSeconds = date,
    )

    private val all = listOf(alpha, beta, gamma)

    @Test
    fun sortByName_isCaseInsensitiveAndRespectsDirection() {
        assertEquals(
            listOf("Alpha.mp4", "beta.mp4", "Gamma.mp4"),
            all.filterAndSort("", LibrarySortMode.NAME, ascending = true).map { it.title },
        )
        assertEquals(
            listOf("Gamma.mp4", "beta.mp4", "Alpha.mp4"),
            all.filterAndSort("", LibrarySortMode.NAME, ascending = false).map { it.title },
        )
    }

    @Test
    fun sortByDateSizeAndDuration() {
        assertEquals(
            listOf(10L, 20L, 30L),
            all.filterAndSort("", LibrarySortMode.DATE_ADDED, ascending = true)
                .map { it.dateAddedSeconds },
        )
        assertEquals(
            listOf(100L, 200L, 300L),
            all.filterAndSort("", LibrarySortMode.SIZE, ascending = true)
                .map { it.sizeBytes },
        )
        assertEquals(
            listOf(30_000L, 60_000L, 120_000L),
            all.filterAndSort("", LibrarySortMode.DURATION, ascending = true)
                .map { it.durationMs },
        )
    }

    @Test
    fun searchIsCaseInsensitiveAndTrimsWhitespace() {
        assertEquals(
            listOf("beta.mp4"),
            all.filterAndSort("  BETA ", LibrarySortMode.NAME, ascending = true).map { it.title },
        )
        assertEquals(
            listOf("Alpha.mp4"),
            all.filterAndSort("alpha", LibrarySortMode.NAME, ascending = true).map { it.title },
        )
        assertEquals(
            3,
            all.filterAndSort("", LibrarySortMode.NAME, ascending = true).size,
        )
    }

    @Test
    fun favoritesOnly_keepsMatchingUris() {
        val favorites = setOf(alpha.uriString, gamma.uriString)
        assertEquals(
            listOf("Alpha.mp4", "Gamma.mp4"),
            all.filterAndSort(
                query = "",
                sortMode = LibrarySortMode.NAME,
                ascending = true,
                favoritesOnly = true,
                favoriteUris = favorites,
            ).map { it.title },
        )
        // Favourites combine with the search query.
        assertEquals(
            listOf("Gamma.mp4"),
            all.filterAndSort(
                query = "gam",
                sortMode = LibrarySortMode.NAME,
                ascending = true,
                favoritesOnly = true,
                favoriteUris = favorites,
            ).map { it.title },
        )
    }

    @Test
    fun filterAndSort_doesNotMutateInput() {
        val input = listOf(beta, alpha, gamma)
        val sorted = input.filterAndSort("", LibrarySortMode.NAME, ascending = true)
        assertEquals(listOf(beta, alpha, gamma), input)
        assertEquals(listOf("Alpha.mp4", "beta.mp4", "Gamma.mp4"), sorted.map { it.title })
    }
}

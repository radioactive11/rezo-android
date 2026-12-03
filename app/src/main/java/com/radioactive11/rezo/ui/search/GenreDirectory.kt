package com.radioactive11.rezo.ui.search

import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.data.model.Genre
import java.text.Collator
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

/**
 * Every genre (GET /api/v1/genres), loaded once per session and shared by Explore's Genres row,
 * All genres and the genre pages. A genre page opened from a tile finds its parent ("Music",
 * "Indian"…) here straight away, since the route only carries the genre's id, name and cover.
 */
internal object GenreDirectory {
    private var cached: List<Genre>? = null
    private var loading: Deferred<List<Genre>>? = null

    // The sections All genres shows, in this order.
    private val sections = listOf("Music", "Indian", "Regional Indian")

    // The genres, from the session's copy unless [refresh]. Throws ApiError when the load fails.
    // Loads run in the app's scope, so leaving a page halfway doesn't waste one.
    suspend fun all(refresh: Boolean = false): List<Genre> = withContext(Dispatchers.Main.immediate) {
        if (!refresh) cached?.let { return@withContext it }
        val load = loading ?: AppGraph.scope.async { AppGraph.api.genres() }.also { loading = it }
        try {
            load.await().also { cached = it }
        } finally {
            if (loading === load) loading = null
        }
    }

    // What a genre sits under ("Music", "Indian"…), if the genres have loaded this session.
    fun cachedParent(genreId: String): String? = cached?.firstOrNull { it.id == genreId }?.parentName

    // The genres with a chart, which are the ones with a tile: their image is the chart's #1 cover
    // ("Music", the whole catalogue, has none).
    fun withCharts(genres: List<Genre>): List<Genre> = genres.filter { !it.image.isNullOrEmpty() }

    /**
     * All genres' sections (genre handoff 23e, the iPhone app's AllGenresModel.group): Music,
     * Indian and Regional Indian, each A–Z in the phone's language. A genre under another genre
     * (K-Pop under Pop) goes in that genre's section. A parent the app doesn't know yet gets its
     * own section at the end.
     */
    fun group(genres: List<Genre>): List<GenreGroup> {
        val byId = genres.associateBy { it.id }

        fun section(genre: Genre): String {
            val seen = mutableSetOf<String>()
            var at: Genre? = genre
            while (at != null) {
                val parent = at.parentName
                if (parent != null && parent in sections) return parent
                if (!seen.add(at.id)) break
                at = at.parentId?.let { byId[it] }
            }
            return genre.parentName ?: sections.first()
        }

        val members = LinkedHashMap<String, MutableList<Genre>>()
        sections.forEach { members[it] = mutableListOf() }
        for (genre in withCharts(genres)) {
            members.getOrPut(section(genre)) { mutableListOf() }.add(genre)
        }
        return members.mapNotNull { (name, list) ->
            if (list.isEmpty()) null else GenreGroup(name, list.sortedWith(compareBy(Collator.getInstance()) { it.name }))
        }
    }
}

// One section of All genres: its name and its genres, A–Z.
data class GenreGroup(val name: String, val genres: List<Genre>)

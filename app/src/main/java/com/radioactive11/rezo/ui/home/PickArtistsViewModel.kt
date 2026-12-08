package com.radioactive11.rezo.ui.home

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.model.Artist
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// A spot in the grid: an artist, or a grey circle holding the place of a suggestion that's loading.
@Immutable
sealed interface PickCell {
    val key: String

    data class Artist(val id: String) : PickCell {
        override val key: String get() = id
    }

    data class Loading(override val key: String) : PickCell
}

// What an artist search found, for [query]. [failed]: the search didn't work.
@Immutable
data class PickSearch(val query: String, val artists: List<Artist> = emptyList(), val failed: Boolean = false)

// Pick artists, as plain values.
@Immutable
data class PickArtistsState(
    // Every artist seen so far (the grid, suggestions, search results), by id.
    val known: Map<String, Artist> = StarterArtists.all.associateBy { it.amId },
    // The grid, in order: the starter artists, with each pick's suggestions right after it.
    val grid: List<PickCell> = StarterArtists.all.map { PickCell.Artist(it.amId) },
    // In the order they were picked.
    val picked: List<String> = emptyList(),
    // Freshly suggested artists → the pick they came from ("Like Dua Lipa"), for a few seconds.
    val suggestedFrom: Map<String, String> = emptyMap(),
    val query: String = "",
    // The latest search that came back. While the next one loads it's for an older query, and its
    // results stay up, dimmed.
    val search: PickSearch? = null,
    // The artists on the "Building your home" screen while the picks save; null otherwise.
    val finishing: List<Artist>? = null,
    // Who couldn't be added, under "Building your home" once the save is done.
    val finishNote: String? = null,
    // Why saving failed, in the tray.
    val saveError: String? = null,
    // Saved: time to go back to Home.
    val done: Boolean = false,
) {
    val picks: List<Artist> get() = picked.mapNotNull { known[it] }
    val ready: Boolean get() = picked.size >= MIN_PICKS
    val searching: Boolean get() = query.isNotBlank()

    // The search for what's typed now, once it's back.
    val settledSearch: PickSearch? get() = search?.takeIf { it.query == query.trim() }
    val searchLoading: Boolean get() = searching && settledSearch == null

    fun isPicked(id: String): Boolean = id in picked

    companion object {
        const val MIN_PICKS = 6
    }
}

/**
 * Pick artists to follow (rezo-web's onboarding, OnboardingScreen): pick at least six. Each pick
 * slides up to three similar artists in right after it (GET /api/v1/artists/similar), with grey
 * circles while they load; search (GET /api/v1/artists/search) covers the whole catalogue.
 * Continue follows the picks (POST /api/v1/artists/follow) behind "Building your home", which
 * stays up at least 2.2 seconds, then adds them to your library and goes back to Home.
 */
class PickArtistsViewModel(private val app: Application) : AndroidViewModel(app) {
    private val api = AppGraph.api

    private val _state = MutableStateFlow(PickArtistsState())
    val state: StateFlow<PickArtistsState> = _state.asStateFlow()

    // What's typed, and Try again's count: either starts a search.
    private val typed = MutableStateFlow("")
    private val retries = MutableStateFlow(0)
    private var batch = 0

    init {
        // Searches a moment after typing stops; typing again cancels the one in flight.
        viewModelScope.launch {
            combine(typed.map { it.trim() }.distinctUntilChanged(), retries) { query, attempt -> query to attempt }
                .distinctUntilChanged()
                .collectLatest { (query, _) ->
                    if (query.isEmpty()) return@collectLatest
                    delay(SEARCH_DEBOUNCE_MS)
                    val found = try {
                        PickSearch(query, api.searchArtists(query))
                    } catch (_: ApiError) {
                        PickSearch(query, failed = true)
                    }
                    _state.update { it.copy(search = found, known = it.known + found.artists.associateBy(Artist::amId)) }
                }
        }
    }

    fun setQuery(text: String) {
        _state.update { it.copy(query = text) }
        typed.value = text
    }

    // Search's Try again: loading again, then the new answer.
    fun retrySearch() {
        _state.update { it.copy(search = null) }
        retries.update { it + 1 }
    }

    // Picks [artist], or un-picks them. A pick brings its suggestions.
    fun toggle(artist: Artist) {
        val now = _state.value
        if (now.finishing != null) return
        if (now.isPicked(artist.amId)) {
            _state.update { it.copy(picked = it.picked - artist.amId, saveError = null) }
            return
        }
        _state.update { it.copy(known = it.known + (artist.amId to artist), picked = it.picked + artist.amId, saveError = null) }
        loadSuggestions(artist)
    }

    // Grows the grid after a pick: the pick itself (if it came from search) at the top, then grey
    // circles, swapped for similar artists not already on screen once they arrive. Suggestions are a
    // bonus: if they don't load, the circles just go.
    private fun loadSuggestions(artist: Artist) {
        val number = ++batch
        val slots = List(SUGGESTION_SLOTS) { "loading-$number-$it" }.toSet()
        val exclude = _state.value.gridIds() + artist.amId
        _state.update { state ->
            val grid = state.grid.toMutableList()
            var at = grid.indexOfFirst { it is PickCell.Artist && it.id == artist.amId }
            if (at < 0) {
                grid.add(0, PickCell.Artist(artist.amId))
                at = 0
            }
            grid.addAll(at + 1, slots.map(PickCell::Loading))
            state.copy(grid = grid)
        }
        viewModelScope.launch {
            val similar = try {
                api.similarArtists(artist.amId)
            } catch (_: ApiError) {
                emptyList()
            }
            var added = emptyList<String>()
            _state.update { state ->
                val shown = state.gridIds()
                val fresh = similar.filter { it.amId !in exclude && it.amId !in shown }.take(SUGGESTION_SLOTS)
                added = fresh.map { it.amId }
                // The circles sit together, so the first one's place is where the suggestions go.
                val at = state.grid.indexOfFirst { it is PickCell.Loading && it.key in slots }
                val rest = state.grid.filterNot { it is PickCell.Loading && it.key in slots }.toMutableList()
                rest.addAll(if (at < 0) rest.size else at, fresh.map { PickCell.Artist(it.amId) })
                state.copy(
                    grid = rest,
                    known = state.known + fresh.associateBy(Artist::amId),
                    suggestedFrom = state.suggestedFrom + added.associateWith { artist.title },
                )
            }
            if (added.isEmpty()) return@launch
            delay(SUGGESTION_LABEL_MS)
            _state.update { it.copy(suggestedFrom = it.suggestedFrom - added.toSet()) }
        }
    }

    // Continue: follows the picks behind "Building your home". Saved, they join your library (Home
    // shows them at once); if some couldn't be added, a note says who before going back. A failure
    // closes the screen and says why in the tray.
    fun finish() {
        val now = _state.value
        if (now.finishing != null || !now.ready) return
        val picks = now.picks
        _state.update { it.copy(finishing = picks, finishNote = null, saveError = null) }
        viewModelScope.launch {
            val hold = async { delay(FINISH_HOLD_MS) }
            val result = try {
                api.followArtists(picks)
            } catch (e: ApiError) {
                hold.await()
                _state.update { it.copy(finishing = null, saveError = errorMessage(e)) }
                return@launch
            }
            val followed = result.followed.orEmpty()
            hold.await()
            if (followed.isEmpty()) {
                _state.update { it.copy(finishing = null, saveError = app.getString(R.string.home_pick_none_added)) }
                return@launch
            }
            // Newest first in the library, in the order picked.
            followed.asReversed().forEach(AppGraph.library::followed)
            val skipped = result.skipped.orEmpty()
            if (skipped.isNotEmpty()) {
                _state.update { it.copy(finishNote = couldNotAddNote(skipped)) }
                delay(NOTE_HOLD_MS)
            }
            _state.update { it.copy(done = true) }
        }
    }

    // As rezo-web's followPicks says it.
    private fun errorMessage(error: ApiError): String = app.getString(
        when (error.status) {
            0 -> R.string.home_pick_offline
            401 -> R.string.home_pick_signed_out
            422 -> R.string.home_pick_rejected
            else -> R.string.home_pick_save_failed
        },
    )

    // "We couldn't add A, B and 2 more. Everyone else is in."
    private fun couldNotAddNote(skipped: List<Artist>): String {
        val names = skipped.map { it.title }
        val shown = if (names.size > 3) {
            names.take(2) + app.resources.getQuantityString(R.plurals.home_pick_more, names.size - 2, names.size - 2)
        } else {
            names
        }
        val list = if (shown.size > 1) {
            app.getString(R.string.home_pick_and, shown.dropLast(1).joinToString(", "), shown.last())
        } else {
            shown.first()
        }
        return app.getString(R.string.home_pick_not_added, list)
    }

    private fun PickArtistsState.gridIds(): Set<String> = grid.mapNotNullTo(mutableSetOf()) { (it as? PickCell.Artist)?.id }

    private companion object {
        // Grey circles that hold the place of a pick's suggestions.
        const val SUGGESTION_SLOTS = 3

        // How long "Like …" stays under fresh suggestions.
        const val SUGGESTION_LABEL_MS = 3_200L

        // "Building your home" stays up at least this long (from the design), and this much longer
        // to read who couldn't be added.
        const val FINISH_HOLD_MS = 2_200L
        const val NOTE_HOLD_MS = 1_800L
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}

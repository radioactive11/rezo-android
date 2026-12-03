package com.radioactive11.rezo.ui.library

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.data.library.LibraryFilter
import com.radioactive11.rezo.data.library.LibraryItem
import com.radioactive11.rezo.data.library.LibraryPhase
import com.radioactive11.rezo.data.library.LibrarySort
import com.radioactive11.rezo.data.model.Playlist
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Grid of covers or a list, kept between launches (the iPhone app's @AppStorage("library.layout")).
enum class LibraryLayout { GRID, LIST }

// What the Library tab shows at one moment.
data class LibraryUiState(
    val phase: LibraryPhase = LibraryPhase.LOADING,
    // Filtered and sorted, pinned first.
    val items: List<LibraryItem> = emptyList(),
    val filter: LibraryFilter? = null,
    val sort: LibrarySort = LibrarySort.RECENTS,
    val layout: LibraryLayout = LibraryLayout.GRID,
    // Pulled down to refresh, and still loading.
    val refreshing: Boolean = false,
)

/**
 * The Library tab (the iPhone app's LibraryView): everything in AppGraph.library, filtered and
 * sorted. The filter and sort last while the tab is open; the grid/list choice is kept on the phone.
 */
class LibraryViewModel(app: Application) : AndroidViewModel(app) {
    private val library = AppGraph.library
    private val prefs = app.getSharedPreferences("library_ui", Context.MODE_PRIVATE)

    private val filter = MutableStateFlow<LibraryFilter?>(null)
    private val sort = MutableStateFlow(LibrarySort.RECENTS)
    private val layout = MutableStateFlow(
        if (prefs.getString(LAYOUT_KEY, null) == LibraryLayout.LIST.name) LibraryLayout.LIST else LibraryLayout.GRID,
    )
    private val refreshing = MutableStateFlow(false)

    val state: StateFlow<LibraryUiState> = combine(library.state, filter, sort, layout, refreshing) { lib, f, s, l, r ->
        LibraryUiState(phase = lib.phase, items = library.items(lib, f, s), filter = f, sort = s, layout = l, refreshing = r)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    init {
        // Like the iPhone app, the library loads again each time the tab opens, so a change made on
        // another phone shows up.
        viewModelScope.launch { library.load() }
    }

    fun setFilter(value: LibraryFilter?) = filter.update { value }

    fun setSort(value: LibrarySort) = sort.update { value }

    fun toggleLayout() {
        val next = if (layout.value == LibraryLayout.GRID) LibraryLayout.LIST else LibraryLayout.GRID
        layout.value = next
        prefs.edit { putString(LAYOUT_KEY, next.name) }
    }

    // Pull to refresh, and "Try again" when the library didn't load.
    fun refresh() {
        if (refreshing.value) return
        refreshing.value = true
        viewModelScope.launch {
            try {
                library.load()
            } finally {
                refreshing.value = false
            }
        }
    }

    // A new playlist; gives it back (null when it failed, which the library has said already).
    suspend fun create(title: String, collaborative: Boolean): Playlist? = library.create(title, collaborative)

    companion object {
        private const val LAYOUT_KEY = "library.layout"
    }
}

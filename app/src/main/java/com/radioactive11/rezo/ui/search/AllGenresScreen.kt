package com.radioactive11.rezo.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.Genre
import com.radioactive11.rezo.ui.components.BackButton
import com.radioactive11.rezo.ui.components.ErrorState
import com.radioactive11.rezo.ui.components.GenreTile
import com.radioactive11.rezo.ui.components.Loadable
import com.radioactive11.rezo.ui.components.LoadingState
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Route
import com.radioactive11.rezo.ui.theme.Spacing
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Every genre's tile in a grid (handoff 06_genre_23c, "All genres 23e"), from Route.AllGenres.
@Composable
fun AllGenresScreen(modifier: Modifier = Modifier) {
    val model = viewModel { AllGenresViewModel() }
    val state by model.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    AllGenresContent(
        state = state,
        onBack = { navigator.back() },
        onGenre = { navigator.open(Route.Genre(it.id, it.name, it.image)) },
        onRetry = model::retry,
        onRefresh = { model.load(again = true) },
        modifier = modifier,
    )
}

// All genres, as plain values.
@Immutable
data class AllGenresState(
    val groups: Loadable<List<GenreGroup>> = Loadable.Loading,
    val refreshing: Boolean = false,
)

// The genres, grouped into All genres' sections (the iPhone app's AllGenresModel).
class AllGenresViewModel : ViewModel() {
    private val _state = MutableStateFlow(AllGenresState())
    val state: StateFlow<AllGenresState> = _state.asStateFlow()

    init {
        load(again = false)
    }

    // Pulling down loads them again; a failed refresh keeps what's showing.
    fun load(again: Boolean) {
        if (again) _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            val genres = attempt { GenreDirectory.all(refresh = again) }
            _state.update { now ->
                now.copy(
                    groups = genres?.let { Loadable.Loaded(GenreDirectory.group(it)) } ?: now.groups.failedUnlessLoaded(),
                    refreshing = false,
                )
            }
        }
    }

    fun retry() {
        _state.value = AllGenresState()
        load(again = true)
    }
}

/**
 * Draws All genres: a large title that shrinks into the top bar as you scroll, a line about the
 * charts, then a section per parent (Music, Indian, Regional Indian), two tiles to a row. Each tile
 * opens its genre. Everything lines up with the large title, 16dp in.
 */
@Composable
fun AllGenresContent(
    state: AllGenresState,
    onBack: () -> Unit,
    onGenre: (Genre) -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrolling = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrolling.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(stringResource(R.string.search_all_genres), maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = { BackButton(onClick = onBack) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
                scrollBehavior = scrolling,
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.padding(padding),
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Spacing.cardEdge, end = Spacing.cardEdge, bottom = Spacing.s10),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                fullWidth("subtitle") {
                    Text(
                        text = stringResource(R.string.search_all_genres_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = Spacing.s2),
                    )
                }
                when (val groups = state.groups) {
                    Loadable.Loading -> fullWidth("loading") { LoadingState() }
                    Loadable.Failed -> fullWidth("failed") {
                        ErrorState(title = stringResource(R.string.search_all_genres_failed), onRetry = onRetry)
                    }
                    is Loadable.Loaded -> if (groups.value.isEmpty()) {
                        fullWidth("empty") {
                            Text(
                                text = stringResource(R.string.search_all_genres_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = Spacing.s8),
                            )
                        }
                    } else {
                        groups.value.forEach { group -> section(group, onGenre) }
                    }
                }
            }
        }
    }
}

// A parent's name, then its genres' tiles.
private fun LazyGridScope.section(group: GenreGroup, onGenre: (Genre) -> Unit) {
    fullWidth("section-${group.name}") {
        Text(
            text = group.name,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(top = Spacing.s6, bottom = Spacing.s1)
                .semantics { heading() },
        )
    }
    items(group.genres, key = { "genre-${it.id}" }, contentType = { "tile" }) { genre ->
        GenreTile(name = genre.name, genreId = genre.id, imageUrl = genre.image, onClick = { onGenre(genre) }, fillWidth = true)
    }
}

// Something that spans both columns: a title, a message.
private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = "full") { content() }
}

@Preview(widthDp = 411, heightDp = 914)
@Composable
private fun AllGenresPreview() {
    ScreenPreview {
        AllGenresContent(
            state = AllGenresState(Loadable.Loaded(GenreDirectory.group(SearchSamples.genres))),
            onBack = {},
            onGenre = {},
            onRetry = {},
            onRefresh = {},
        )
    }
}

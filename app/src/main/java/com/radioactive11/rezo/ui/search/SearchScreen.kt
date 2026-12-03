package com.radioactive11.rezo.ui.search

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.radioactive11.rezo.ui.shell.ScreenPlaceholder

// The Search tab's first page: the Explore feed until you type, then search results (handoff
// 05_explore_22c). Tapping the Search tab again asks it to focus the search field:
// LocalNavigator.current.searchFocusRequested / consumeSearchFocusRequest(). Stand-in until it's
// built.
@Composable
fun SearchScreen(modifier: Modifier = Modifier) {
    ScreenPlaceholder("SearchScreen", modifier)
}

package com.radioactive11.rezo

import android.app.Application
import com.radioactive11.rezo.data.Notices
import com.radioactive11.rezo.data.api.ApiClient
import com.radioactive11.rezo.data.api.RezoApi
import com.radioactive11.rezo.data.auth.Auth
import com.radioactive11.rezo.data.catalog.Catalog
import com.radioactive11.rezo.data.library.Likes
import com.radioactive11.rezo.data.library.LibraryStore
import com.radioactive11.rezo.data.search.RecentSearches
import com.radioactive11.rezo.player.PlayerController
import com.radioactive11.rezo.ui.shell.LinkInbox
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

// The one place the app's shared objects are made (in RezoApplication.onCreate) and found. Screens
// and ViewModels reach everything through here: AppGraph.api, AppGraph.player…
object AppGraph {
    // For work that outlives any one screen (a sync after a like, the player's timers). Main
    // thread, like the iPhone app's main actor; one failure doesn't stop the rest.
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Sign-in state and actions (Clerk).
    lateinit var auth: Auth
        private set

    // One function per rezo-srv endpoint.
    lateinit var api: RezoApi
        private set

    // Short messages over the bottom of the screen ("Added to queue"), with Undo when there's one.
    lateinit var notices: Notices
        private set

    // Your playlists and followed artists.
    lateinit var library: LibraryStore
        private set

    // The songs you've liked (the hearts).
    lateinit var likes: Likes
        private set

    // Albums' songs and moving covers, kept for the session; song and artist radio.
    lateinit var catalog: Catalog
        private set

    // Search's Recent list, per account.
    lateinit var recentSearches: RecentSearches
        private set

    // The music player.
    lateinit var player: PlayerController
        private set

    // rezo:// links waiting to open (MainActivity puts them in; the signed-in app opens them).
    val links = LinkInbox()

    fun init(app: Application) {
        Auth.initialize(app)
        auth = Auth(scope)
        api = RezoApi(ApiClient(token = { auth.token() }))
        notices = Notices(scope)
        library = LibraryStore(api, notices, app, scope)
        likes = Likes(api, notices, app, scope)
        catalog = Catalog(api, scope)
        recentSearches = RecentSearches(app)
        player = PlayerController(app, api, notices, scope)

        // A like changes Liked songs' count in the library.
        likes.onChange = { library.reload() }
        followAccount()
    }

    // When someone signs in, their library loads; when they sign out (or another account signs
    // in), the music stops and the old account's things are forgotten.
    private fun followAccount() {
        scope.launch {
            var previous: String? = null
            auth.user.map { it?.id }.distinctUntilChanged().collect { account ->
                if (previous != null) {
                    player.stop()
                    likes.clear()
                    library.clear()
                }
                previous = account
                library.use(account)
                recentSearches.use(account)
                if (account != null) launch { library.load() }
            }
        }
    }
}

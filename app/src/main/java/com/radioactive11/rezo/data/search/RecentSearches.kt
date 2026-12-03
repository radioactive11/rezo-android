package com.radioactive11.rezo.data.search

import android.content.Context
import androidx.core.content.edit
import com.radioactive11.rezo.data.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

// What Search's Recent lists: searches you finished (Search on the keyboard) and results you
// opened, most recent first, up to 8 and no repeats (the iPhone app's RecentSearches.swift,
// rezo-web's recents.ts). The backend doesn't keep search history yet, so it's kept on the phone,
// one list per account.
class RecentSearches(context: Context) {
    // A result as Recent shows it.
    @Serializable
    data class Opened(val id: String, val title: String, val subtitle: String, val image: String?)

    @Serializable
    sealed interface Item {
        // Searches are the same whatever their case; results are the same by id.
        val id: String

        @Serializable
        @SerialName("query")
        data class Query(val text: String) : Item {
            override val id: String get() = "query:${text.lowercase()}"
        }

        @Serializable
        @SerialName("artist")
        data class Artist(val opened: Opened) : Item {
            override val id: String get() = "artist:${opened.id}"
        }

        @Serializable
        @SerialName("album")
        data class Album(val opened: Opened) : Item {
            override val id: String get() = "album:${opened.id}"
        }

        // Songs keep what's needed to play them again.
        @Serializable
        @SerialName("song")
        data class Song(val opened: Opened, val track: Track) : Item {
            override val id: String get() = "song:${opened.id}"
        }
    }

    private val prefs = context.getSharedPreferences("search", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val _items = MutableStateFlow<List<Item>>(emptyList())
    val items: StateFlow<List<Item>> = _items.asStateFlow()
    private var key: String? = null

    // Switches to an account's list (null when signed out: an empty list that isn't saved).
    // AppGraph calls this when the account changes.
    fun use(account: String?) {
        val next = account?.let { "rezo.search.recents.$it" }
        if (next == key) return
        key = next
        val saved = next?.let { prefs.getString(it, null) }
        _items.value = saved?.let {
            try {
                json.decodeFromString<List<Item>>(it)
            } catch (_: SerializationException) {
                null
            }
        }.orEmpty()
    }

    fun add(item: Item) = save(listOf(item) + _items.value.filter { it.id != item.id })

    fun remove(item: Item) = save(_items.value.filter { it.id != item.id })

    fun clear() = save(emptyList())

    private fun save(next: List<Item>) {
        val items = next.take(LIMIT)
        _items.value = items
        val key = key ?: return
        prefs.edit { putString(key, json.encodeToString(items)) }
    }

    private companion object {
        const val LIMIT = 8
    }
}

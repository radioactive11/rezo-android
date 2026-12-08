package com.radioactive11.rezo.ui.shell

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Every screen the signed-in app can show, and what it needs to open (the iPhone app's Router.swift
 * routes). Open one with `LocalNavigator.current.open(Route.Album(id))`.
 *
 * Routes hold only small values (server ids, plus a name where it lets the page show its title
 * before the data loads), never whole objects: Android saves the open pages when it closes a
 * backgrounded app, and restores them when it comes back.
 */
@Serializable
sealed interface Route : NavKey {
    // The three tabs' first pages.
    @Serializable
    data object Home : Route

    // Explore (until you type) and search in one page, like the iPhone app's Search tab.
    @Serializable
    data object Search : Route

    @Serializable
    data object Library : Route

    // An artist's page, by Apple Music artist id. [name] shows in the header straight away.
    @Serializable
    data class Artist(val id: String, val name: String? = null) : Route

    // Every release by an artist (the Discography section's header), as a grid with filters.
    @Serializable
    data class Discography(val artistId: String, val artistName: String? = null) : Route

    // An album, EP or single, by Apple Music album id.
    @Serializable
    data class Album(val id: String, val title: String? = null) : Route

    // A playlist, Liked songs included, by its id. [edit] opens it ready to edit (a menu's
    // "Edit playlist").
    @Serializable
    data class Playlist(val id: String, val name: String? = null, val edit: Boolean = false) : Route

    // A genre's chart. [name] and [imageUrl] (its #1 album's cover) let the header show while the
    // chart loads, as the iPhone app passes the whole Genre.
    @Serializable
    data class Genre(val id: String, val name: String, val imageUrl: String? = null) : Route

    // Every genre's tile.
    @Serializable
    data object AllGenres : Route

    // One of Apple's top playlists (Explore's big cards), by its Apple Music id. Read-only.
    @Serializable
    data class TopPlaylist(val id: String, val name: String? = null) : Route

    // Everyone you follow (Home's "See all" next to Your artists).
    @Serializable
    data object Following : Route

    // Pick artists to follow (Home's "Pick artists", while you follow no one).
    @Serializable
    data object PickArtists : Route
}

package com.radioactive11.rezo.data.model

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

// An artist's release as the artist and album pages show it (the iPhone app's Release.swift,
// rezo-web's lib/releases.ts).
data class Release(
    // The album's Apple Music id.
    val id: String,
    // Without Apple's " - EP" / " - Single".
    val title: String,
    val image: String,
    val kind: Kind,
    val year: Int?,
    val trackCount: Int?,
    // For sorting newest first ("" when unknown).
    val date: String,
) {
    enum class Kind { ALBUM, EP, SINGLE }

    constructor(album: ArtistAlbum) : this(
        id = album.amId,
        title = plainTitle(album.title),
        image = album.image,
        kind = kind(album.title, album.isSingle),
        year = album.releaseDate?.take(4)?.toIntOrNull(),
        trackCount = album.trackCount?.takeIf { it > 0 },
        date = album.releaseDate ?: "",
    )

    // Out within the last 30 days. Needs a full "YYYY-MM-DD" date.
    val isRecent: Boolean
        get() {
            if (date.length != 10) return false
            val released = try {
                LocalDate.parse(date)
            } catch (_: DateTimeParseException) {
                return false
            }
            val seconds = Duration.between(released.atStartOfDay(ZoneOffset.UTC).toInstant(), Instant.now()).seconds
            return seconds / 86_400.0 in 0.0..30.0
        }

    companion object {
        // Newest first; undated releases last.
        fun newestFirst(releases: List<Release>): List<Release> = releases.sortedByDescending { it.date }

        // Apple Music names EPs and singles "Title - EP" / "Title - Single".
        private fun suffix(title: String): String? = listOf("EP", "Single").firstOrNull { title.endsWith(" - $it") }

        // The title without Apple's " - EP" / " - Single".
        fun plainTitle(title: String): String = suffix(title)?.let { title.dropLast(it.length + 3) } ?: title

        fun kind(title: String, isSingle: Boolean?): Kind {
            val suffix = suffix(title)
            return when {
                isSingle == true || suffix == "Single" -> Kind.SINGLE
                suffix == "EP" -> Kind.EP
                else -> Kind.ALBUM
            }
        }
    }
}

package com.radioactive11.rezo.ui.components

import kotlin.math.ceil

// Cover and artist images at a given size, so a 48dp row cover doesn't download a 3000px image.
// Rezo media links (content.rezonance.in/i/<code>) take the size on the end; Apple's artwork links
// have it in the file name ("…/500x500bb.jpg"). Other links are used as they are. Same rules as the
// iPhone app's Artwork.url and rezo-web's artworkAt.
object ArtworkUrl {
    private val mediaLink = Regex("""^(https://content\.rezonance\.in/i/[\w-]+)(?:/\d+)?$""")
    private val appleLink = Regex(
        """^(https://[^/]*mzstatic\.com/.+/)\d+x\d+(bb\.(?:jpg|jpeg|png|webp))$""",
        RegexOption.IGNORE_CASE,
    )

    // The biggest size asked for. The iPhone app never asks for more than 1200.
    const val MAX_PIXELS = 1200

    // Sizes are rounded up to a step, so covers a few pixels apart share one download and one cache
    // entry (a 48dp cover is 126px on one phone and 144px on another; both ask for 150).
    private const val STEP = 50

    // The link for `link` at `pixels` × `pixels`, or null when there's no link.
    fun at(link: String?, pixels: Int): String? {
        if (link.isNullOrBlank()) return null
        mediaLink.matchEntire(link)?.let { match ->
            return "${match.groupValues[1]}/$pixels"
        }
        appleLink.matchEntire(link)?.let { match ->
            return "${match.groupValues[1]}${pixels}x$pixels${match.groupValues[2]}"
        }
        return link
    }

    // The size to ask for when the image is drawn `sizePx` pixels across.
    fun pixelsFor(sizePx: Int): Int {
        val stepped = ceil(sizePx.coerceAtLeast(1) / STEP.toFloat()).toInt() * STEP
        return stepped.coerceAtMost(MAX_PIXELS)
    }
}

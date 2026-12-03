package com.radioactive11.rezo.data.model

import com.radioactive11.rezo.AppConfig

// Cover and artist images at a given size. Rezo media links (content.rezonance.in/i/<code>) take
// the size on the end; Apple's artwork links have it in the file name ("…/500x500bb.jpg"). Other
// links are used as they are. Same rules as the iPhone app's Artwork and rezo-web's artworkAt.
object Artwork {
    private val mediaLink = Regex("""^(https://content\.rezonance\.in/i/[\w-]+)(?:/\d+)?$""")
    private val appleLink = Regex(
        """^(https://[^/]*mzstatic\.com/.+/)\d+x\d+(bb\.(?:jpg|jpeg|png|webp))$""",
        RegexOption.IGNORE_CASE,
    )

    // The link for a `pixels` × `pixels` copy, or null when there's no link.
    fun url(link: String?, pixels: Int): String? {
        if (link.isNullOrEmpty()) return null
        mediaLink.matchEntire(link)?.let { return "${it.groupValues[1]}/$pixels" }
        appleLink.matchEntire(link)?.let { return "${it.groupValues[1]}${pixels}x$pixels${it.groupValues[2]}" }
        return link
    }
}

// Links people share, on the website.
object ShareLinks {
    fun track(id: String): String = "${AppConfig.SITE_URL}/track/$id"
    fun album(id: String): String = "${AppConfig.SITE_URL}/album/$id"
    fun artist(id: String): String = "${AppConfig.SITE_URL}/artist/$id"

    // The link people join a playlist with. rezonance.in sends /join/… on to the web player.
    fun invite(code: String): String = "${AppConfig.SITE_URL}/join/$code"
}

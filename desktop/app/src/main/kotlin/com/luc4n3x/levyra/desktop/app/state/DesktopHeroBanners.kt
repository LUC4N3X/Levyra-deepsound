package com.luc4n3x.levyra.desktop.app.state

internal object DesktopHeroBanners {
    private val chosen: Map<String, String> = mapOf(
        "dua lipa" to "https://is1-ssl.mzstatic.com/image/thumb/Features128/v4/75/98/74/759874fd-ad15-436b-e308-9bad46e0ffc1/pr_source.png/3840x960sr.jpg",
        "karol g" to "https://is1-ssl.mzstatic.com/image/thumb/Features127/v4/66/4c/0f/664c0f2a-2bd1-1b65-1fb1-4de3ce4a1dbe/pr_source.png/3840x960sr.jpg",
        "the weeknd" to "https://is1-ssl.mzstatic.com/image/thumb/Features/v4/f6/6a/25/f66a257e-2177-8b37-e1e7-1a203d439ff0/bb93d2de-b4dc-490b-bb4a-cd467a62b6f3.png/3840x1920bb.jpg",
        "billie eilish" to "https://www.apple.com/newsroom/images/2024/11/billie-eilish-is-apple-musics-artist-of-the-year-for-2024/article/Apple-Music-2024-Artist-of-the-Year-Billie-Eilish_big.jpg.large_2x.jpg"
    )
    private val withoutBanner: Set<String> = setOf("macan")

    fun chosen(artist: String): String? = chosen[artist.trim().lowercase()]

    fun allowed(artist: String): Boolean = artist.trim().lowercase() !in withoutBanner
}

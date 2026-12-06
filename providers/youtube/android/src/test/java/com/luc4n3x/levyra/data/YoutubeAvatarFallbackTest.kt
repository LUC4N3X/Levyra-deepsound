package com.luc4n3x.levyra.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YoutubeAvatarFallbackTest {
    @Test
    fun rewritesOnlyPublicAvatarHostsAndKeepsImageSize() {
        assertEquals(
            "https://yt4.ggpht.com/ytc/Avatar=s176-c-k",
            youtubeAvatarFallbackUrl("https://yt3.googleusercontent.com/ytc/Avatar=s176-c-k")
        )
        assertEquals(
            "https://yt4.ggpht.com/abcdefghijklmnop=s176-c-k",
            youtubeAvatarFallbackUrl("https://yt3.googleusercontent.com/abcdefghijklmnop=s176-c-k")
        )
        assertNull(youtubeAvatarFallbackUrl("https://i.ytimg.com/vi/abcdefghijk/hqdefault.jpg"))
        assertNull(youtubeAvatarFallbackUrl("https://lh3.googleusercontent.com/albumCover=s200"))
        assertNull(youtubeAvatarFallbackUrl("https://yt3.ggpht.com.evil.example/ytc/Avatar"))
        assertNull(youtubeAvatarFallbackUrl("https://yt3.ggpht.com/ytc/Avatar?auth=example"))
        assertNull(youtubeAvatarFallbackUrl("https://yt4.ggpht.com/ytc/Avatar"))
    }
}

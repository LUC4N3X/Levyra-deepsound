package com.luc4n3x.levyra.data.hqaudio

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderDestinationPolicyTest {
    @Test
    fun arcodAllowsOnlyItsExactHostsOnHttpsWithoutCredentials() {
        assertTrue(ProviderDestinationPolicy.allows("https://arcod.xyz/api/get-music".toHttpUrl()))
        assertTrue(ProviderDestinationPolicy.allows("https://api.arcod.xyz/v2/stream/play?t=synthetic".toHttpUrl()))
        assertTrue(ProviderDestinationPolicy.allows("https://relay.arcod.xyz/stream?t=synthetic".toHttpUrl()))
        assertFalse(ProviderDestinationPolicy.allows("https://arcod.xyz.evil.test/".toHttpUrl()))
        assertFalse(ProviderDestinationPolicy.allows("https://other.arcod.xyz/".toHttpUrl()))
        assertFalse(ProviderDestinationPolicy.allows("https://api.arcod.xyz:8443/".toHttpUrl()))
        assertFalse(ProviderDestinationPolicy.allows("https://user:pass@api.arcod.xyz/".toHttpUrl()))
    }

    @Test
    fun jioSaavnAndSaavnCdnHostsAreAllowed() {
        assertTrue(ProviderDestinationPolicy.allows("https://www.jiosaavn.com/api.php".toHttpUrl()))
        assertTrue(ProviderDestinationPolicy.allows("https://aac.saavncdn.com/820/song_320.mp4".toHttpUrl()))
        assertTrue(ProviderDestinationPolicy.allows("https://ac.cf.saavncdn.com/path".toHttpUrl()))
    }

    @Test
    fun jumoAndQobuzCdnHostsAreAllowedOnHttps() {
        assertTrue(ProviderDestinationPolicy.allows("https://jumo-dl.pages.dev/vsyhquegcdmjivbfyqnl".toHttpUrl()))
        assertTrue(ProviderDestinationPolicy.allows("https://streaming-qobuz-std.akamaized.net/file".toHttpUrl()))
        assertTrue(ProviderDestinationPolicy.allows("https://static.qobuz.com/audio".toHttpUrl()))
        assertFalse(ProviderDestinationPolicy.allows("http://jumo-dl.pages.dev/vsyhquegcdmjivbfyqnl".toHttpUrl()))
        assertFalse(ProviderDestinationPolicy.allows("https://jumo-dl.pages.dev.evil.example/".toHttpUrl()))
    }

    @Test
    fun cyanApiAndCdnHostsAreAllowedOnHttps() {
        assertTrue(ProviderDestinationPolicy.allows("https://cyan-dl.pages.dev/d7c14873104355fbda20805b6312593909c1a8fa?region=GB".toHttpUrl()))
        assertTrue(ProviderDestinationPolicy.allows("https://d17vo8z6jop21h.cloudfront.net/track/file".toHttpUrl()))
        assertFalse(ProviderDestinationPolicy.allows("http://cyan-dl.pages.dev/stream".toHttpUrl()))
        assertFalse(ProviderDestinationPolicy.allows("https://cyan-dl.pages.dev.evil.example/".toHttpUrl()))
        assertFalse(ProviderDestinationPolicy.allows("https://cloudfront.net.evil.example/".toHttpUrl()))
    }

    @Test
    fun localPlaintextAndLookalikeHostsAreRejected() {
        assertFalse(ProviderDestinationPolicy.allows("http://www.jiosaavn.com/api.php".toHttpUrl()))
        assertFalse(ProviderDestinationPolicy.allows("https://127.0.0.1/".toHttpUrl()))
        assertFalse(ProviderDestinationPolicy.allows("https://10.0.0.1/".toHttpUrl()))
        assertFalse(ProviderDestinationPolicy.allows("https://localhost/".toHttpUrl()))
        assertFalse(ProviderDestinationPolicy.allows("https://jiosaavn.com.evil.example/".toHttpUrl()))
        assertFalse(ProviderDestinationPolicy.allows("https://saavncdn.com.evil.example/".toHttpUrl()))
    }
}

package com.luc4n3x.levyra.feature.relay

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelayProtocolTest {

    @Test
    fun macComputersSendAPlatformEveryVersionCanSign() {
        assertEquals("other", RelayPlatform.current("Mac OS X").id)
    }

    @Test
    fun stateRoundTripKeepsPlayerFieldsAndQueue() {
        val queue = listOf(relayTrack("a"), relayTrack("b"))
        val state = RelayPlayerState(
            revision = 7,
            track = queue[1],
            playing = true,
            positionMs = 42_000,
            durationMs = 180_000,
            shuffle = true,
            repeat = RelayRepeat.One,
            volume = 55,
            queue = queue,
            queueIndex = 1
        )

        val decoded = RelayProtocol.decode(RelayProtocol.encode(RelayMessage.State(state, includesQueue = true)))

        assertEquals(RelayMessage.State(state, includesQueue = true), decoded)
    }

    @Test
    fun stateWithoutQueueIsMarkedSoTheReceiverKeepsItsCopy() {
        val state = RelayPlayerState(track = relayTrack("a"), queue = listOf(relayTrack("a")), queueIndex = 0)

        val decoded = RelayProtocol.decode(RelayProtocol.encode(RelayMessage.State(state, includesQueue = false))) as RelayMessage.State

        assertEquals(false, decoded.includesQueue)
        assertTrue(decoded.state.queue.isEmpty())
    }

    @Test
    fun aQueueReplacedByAnotherControllerNoLongerHoldsWhatWasStarted() {
        val started = listOf("a", "b", "c")

        assertEquals(true, listOf(relayTrack("a"), relayTrack("c"), relayTrack("z")).holdsMostOf(started))
        assertEquals(false, listOf(relayTrack("a"), relayTrack("z")).holdsMostOf(started))
    }

    @Test
    fun aContinuationFillsOnlyTheRoomLeftInTheQueueItFollows() {
        val queue = (1..498).map { relayTrack("q$it") }
        val rest = (1..5).map { relayTrack("r$it") }

        assertEquals(rest.take(2), RelayCommand.Enqueue(rest, next = false, continues = listOf("q1")).tracksFor(queue))
        assertEquals(rest.take(2), RelayCommand.Enqueue(queue.take(9) + rest.take(1) + rest, next = false, continues = listOf("q1")).tracksFor(queue))
        assertEquals(emptyList<RelayTrack>(), RelayCommand.Enqueue(rest, next = false, continues = listOf("x")).tracksFor(queue))
        assertEquals(rest, RelayCommand.Enqueue(rest, next = false).tracksFor(queue))
    }

    @Test
    fun aFullQueueWithTheLongestNamesAndArtworkStillFitsOneFrame() {
        val name = "\u97f3".repeat(300)
        val art = "https://lh3.googleusercontent.com/" + "\u97f3".repeat(2000)
        val queue = (1..RelayPlayerState.MAX_QUEUE).map { RelayTrack("id$it", name, name, name, artworkUrl = art) }
        val short = queue.map { it.copy(title = name.take(80), artist = name.take(80), album = "", artworkUrl = "") }
        val session = RelaySession(queue, 499, 7L, playing = true, shuffle = false, repeat = RelayRepeat.Off)

        assertEquals(
            RelayMessage.State(RelayPlayerState(track = queue[0], queue = short), includesQueue = true),
            RelayProtocol.decode(RelayProtocol.encode(RelayMessage.State(RelayPlayerState(track = queue[0], queue = queue), includesQueue = true)))
        )
        assertEquals(
            RelayMessage.Adopt(1, session.copy(tracks = short)),
            RelayProtocol.decode(RelayProtocol.encode(RelayMessage.Adopt(1, session)))
        )
        assertEquals(
            RelayMessage.Command(RelayCommand.PlayTracks(short, 3)),
            RelayProtocol.decode(RelayProtocol.encode(RelayMessage.Command(RelayCommand.PlayTracks(queue, 3))))
        )
        val local = queue.map { it.copy(id = "local:" + it.id.padEnd(64, '0'), artworkUrl = "") }
        assertEquals(
            RelayMessage.Adopt(2, session.copy(tracks = local.map { it.copy(album = "") })),
            RelayProtocol.decode(RelayProtocol.encode(RelayMessage.Adopt(2, session.copy(tracks = local))))
        )
    }

    @Test
    fun aPeerThatDeclaresNoQueueLimitKeepsTheOriginalOne() {
        val state = """{"t":"state","index":0}""".toByteArray()
        val release = """{"t":"release","req":4}""".toByteArray()

        assertEquals(300, (RelayProtocol.decode(state) as RelayMessage.State).state.maxQueue)
        assertEquals(RelayMessage.Release(4, 300), RelayProtocol.decode(release))
        assertEquals(RelayMessage.Release(4, 500), RelayProtocol.decode(RelayProtocol.encode(RelayMessage.Release(4))))
    }

    @Test
    fun aFullQueueWithLongNamesFitsInOneFrame() {
        val queue = List(RelayPlayerState.MAX_QUEUE) { index ->
            RelayTrack("video$index", "\u97f3".repeat(120), "\u97f3".repeat(120), "\u97f3".repeat(120), 180_000L,
                "https://lh3.googleusercontent.com/" + "a".repeat(200), "USRC17607839", explicit = true)
        }
        val message = RelayMessage.State(RelayPlayerState(queue = queue, queueIndex = 499), includesQueue = true)

        assertEquals(message, RelayProtocol.decode(RelayProtocol.encode(message)))
    }

    @Test
    fun commandsRoundTrip() {
        val commands = listOf(
            RelayCommand.Play,
            RelayCommand.Pause,
            RelayCommand.Next,
            RelayCommand.Previous,
            RelayCommand.ClearQueue,
            RelayCommand.Seek(1_234),
            RelayCommand.Volume(40),
            RelayCommand.Shuffle(true),
            RelayCommand.Repeat(RelayRepeat.All),
            RelayCommand.Jump(3),
            RelayCommand.Remove(2),
            RelayCommand.PlayTracks(listOf(relayTrack("x"), relayTrack("y")), 1),
            RelayCommand.Enqueue(listOf(relayTrack("z")), next = true),
            RelayCommand.Enqueue(listOf(relayTrack("z")), next = false, continues = listOf("a", "b"), mix = true),
            RelayCommand.PlayLibrary(listOf("local:1", "local:2"), 1)
        )

        commands.forEach { command ->
            assertEquals(RelayMessage.Command(command), RelayProtocol.decode(RelayProtocol.encode(RelayMessage.Command(command))))
        }
    }

    @Test
    fun discoveryKeepsTheIpv6InterfaceScope() {
        val advert = RelayAdvert("a".repeat(32), "Phone", RelayPlatform.Android, 12345)
        val address = "fe80::1234%wlan0"

        assertEquals(address, RelayServiceInfo.endpoint(RelayServiceInfo.txt(advert), address, advert.port, advert.name)?.host)
    }

    @Test
    fun transferMessagesRoundTrip() {
        val session = RelaySession(listOf(relayTrack("a"), relayTrack("b")), 1, 9_000, true, false, RelayRepeat.All)

        assertEquals(RelayMessage.Adopt(5, session), RelayProtocol.decode(RelayProtocol.encode(RelayMessage.Adopt(5, session))))
        assertEquals(
            RelayMessage.ReleaseResponse(6, session),
            RelayProtocol.decode(RelayProtocol.encode(RelayMessage.ReleaseResponse(6, session)))
        )
        assertEquals(
            RelayMessage.AdoptResponse(5, RelayAdoptResult(true, 2)),
            RelayProtocol.decode(RelayProtocol.encode(RelayMessage.AdoptResponse(5, RelayAdoptResult(true, 2))))
        )
    }

    @Test
    fun artworkResponseKeepsBytesAndDropsOversizedPayloads() {
        val small = RelayProtocol.decode(RelayProtocol.encode(RelayMessage.ArtworkResponse(1, byteArrayOf(9, 8, 7)))) as RelayMessage.ArtworkResponse
        val large = RelayProtocol.decode(
            RelayProtocol.encode(RelayMessage.ArtworkResponse(2, ByteArray(RelayProtocol.MAX_ARTWORK_BYTES + 1)))
        ) as RelayMessage.ArtworkResponse

        assertArrayEquals(byteArrayOf(9, 8, 7), small.data)
        assertNull(large.data)
    }

    @Test
    fun malformedAndHostileFramesAreRejected() {
        assertNull(RelayProtocol.decode(ByteArray(0)))
        assertNull(RelayProtocol.decode("not json".toByteArray()))
        assertNull(RelayProtocol.decode("""{"t":"unknown"}""".toByteArray()))
        assertNull(RelayProtocol.decode("""{"t":"cmd","op":"jump","index":-4}""".toByteArray()))
        assertNull(RelayProtocol.decode("""{"t":"cmd","op":"playTracks","tracks":[]}""".toByteArray()))
        assertNull(RelayProtocol.decode("""{"t":"adopt","req":1,"session":{"tracks":[]}}""".toByteArray()))
        assertNull(RelayProtocol.decode(ByteArray(RelayProtocol.MAX_FRAME_BYTES + 1) { 'a'.code.toByte() }))
    }

    @Test
    fun untrustedTextIsSanitizedAndBounded() {
        val raw = """{"t":"state","track":{"id":"a","title":"Bad\u0000Title","artist":"${"x".repeat(900)}","art":"javascript:alert(1)"},"vol":900}"""

        val state = (RelayProtocol.decode(raw.toByteArray()) as RelayMessage.State).state

        assertEquals("BadTitle", state.track?.title)
        assertEquals(300, state.track?.artist?.length)
        assertEquals("", state.track?.artworkUrl)
        assertEquals(100, state.volume)
    }

    @Test
    fun serviceInfoRejectsMalformedAdverts() {
        val advert = RelayAdvert("0123456789abcdef0123456789abcdef", "Desk", RelayPlatform.Linux, 4242)
        val txt = RelayServiceInfo.txt(advert)

        assertEquals(
            RelayEndpoint(advert.deviceId, "Desk", RelayPlatform.Linux, "192.168.1.4", 4242),
            RelayServiceInfo.endpoint(txt, "192.168.1.4", 4242, "Desk")
        )
        assertNull(RelayServiceInfo.endpoint(txt + ("id" to "nothex"), "192.168.1.4", 4242, "Desk"))
        assertNull(RelayServiceInfo.endpoint(txt + ("v" to "99"), "192.168.1.4", 4242, "Desk"))
        assertNull(RelayServiceInfo.endpoint(txt, "192.168.1.4", 0, "Desk"))
    }
}

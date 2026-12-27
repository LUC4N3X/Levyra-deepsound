package com.luc4n3x.levyra.feature.relay

import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelayIntegrationTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private class Node(
        val name: String,
        val platform: RelayPlatform,
        val port: FakePlaybackPort,
        val discovery: FakeDiscovery,
        val trust: RelayTrustStore,
        val engine: RelayEngine
    ) {
        val id: String get() = trust.identity().deviceId
    }

    private fun node(name: String, platform: RelayPlatform, port: FakePlaybackPort = FakePlaybackPort()): Node {
        val discovery = FakeDiscovery()
        val trust = RelayTrustStore(MemorySecureStore())
        val engine = RelayEngine(scope, trust, discovery, port, Dispatchers.Default, platform, name, initialVisible = true)
        return Node(name, platform, port, discovery, trust, engine)
    }

    private suspend fun started(vararg nodes: Node) {
        nodes.forEach { it.engine.start() }
        nodes.forEach { node -> node.engine.state.first { it.hosting } }
        nodes.forEach { node ->
            node.discovery.found.value = nodes.filter { it !== node }.map { other ->
                RelayEndpoint(other.id, other.name, other.platform, "127.0.0.1", other.discovery.advert!!.port)
            }
        }
    }

    private suspend fun pair(controller: Node, target: Node) {
        controller.engine.setBrowsing(true)
        controller.engine.state.first { state -> state.devices.any { it.id == target.id } }
        controller.engine.connect(target.id)
        val request = target.engine.state.first { it.incomingPairing != null }.incomingPairing!!
        val clientCode = (controller.engine.state.first { it.link is RelayLinkStatus.Pairing }.link as RelayLinkStatus.Pairing).code
        assertEquals(clientCode, request.code)
        assertEquals(controller.id, request.peer.deviceId)
        target.engine.decidePairing(request.requestId, approved = true)
        controller.engine.state.first { it.link == RelayLinkStatus.Connected }
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun pairingRemoteControlAndLiveStateWorkEndToEnd() = runBlocking<Unit> {
        withTimeout(30_000) {
            val desktopPort = FakePlaybackPort(
                RelayPlayerState(track = relayTrack("a"), playing = false, volume = 30, queue = listOf(relayTrack("a")), queueIndex = 0)
            )
            val phone = node("Phone", RelayPlatform.Android)
            val desktop = node("Desk", RelayPlatform.Windows, desktopPort)
            started(phone, desktop)

            pair(phone, desktop)

            assertTrue(phone.trust.isKnown(desktop.id))
            assertTrue(desktop.trust.isKnown(phone.id))
            val first = phone.engine.state.first { it.remote?.state?.track?.id == "a" }
            assertEquals(listOf(relayTrack("a")), first.remote?.state?.queue)

            assertTrue(phone.engine.command(RelayCommand.Play))
            assertTrue(phone.engine.command(RelayCommand.Volume(70)))
            phone.engine.state.first { it.remote?.state?.playing == true && it.remote?.state?.volume == 70 }
            assertEquals(listOf(RelayCommand.Play, RelayCommand.Volume(70)), desktopPort.commands)
            assertEquals(listOf(phone.id), desktop.engine.state.value.controllers.map { it.deviceId })

            val page = phone.engine.library("Library 1", 0, 20)
            assertNotNull(page)
            assertTrue(page!!.total > 0 && page.tracks.all { it.title.contains("Library 1") })
            assertEquals(3, phone.engine.artwork("local:1")?.size)
            assertNull(phone.engine.artwork("local:2"))
        }
    }

    @Test
    fun trustedDevicesReconnectWithoutPairingAgain() = runBlocking<Unit> {
        withTimeout(30_000) {
            val phone = node("Phone", RelayPlatform.Android)
            val desktop = node("Desk", RelayPlatform.Linux)
            started(phone, desktop)
            pair(phone, desktop)

            phone.engine.disconnect()
            phone.engine.connect(desktop.id)

            phone.engine.state.first { it.link == RelayLinkStatus.Connected }
            assertNull(desktop.engine.state.value.incomingPairing)
        }
    }

    @Test
    fun localSwitchLeavesALaterConnectionAlone() = runBlocking<Unit> {
        withTimeout(30_000) {
            val laptopPort = FakePlaybackPort(RelayPlayerState(track = relayTrack("a"), playing = true, queue = listOf(relayTrack("a")), queueIndex = 0))
            val phone = node("Phone", RelayPlatform.Android)
            val desktop = node("Desk", RelayPlatform.Windows)
            val laptop = node("Laptop", RelayPlatform.Linux, laptopPort)
            started(phone, desktop, laptop)
            pair(phone, desktop)
            val stale = phone.engine.connection

            pair(phone, laptop)
            phone.engine.state.first { it.controllingRemote }

            assertFalse(phone.engine.pauseRemoteAndDisconnect(stale))
            assertEquals(laptop.id, phone.engine.state.value.activeDeviceId)
            assertTrue(laptopPort.commands.isEmpty())

            assertTrue(phone.engine.pauseRemoteAndDisconnect(phone.engine.connection))
            assertNull(phone.engine.state.value.activeDeviceId)
            while (RelayCommand.Pause !in laptopPort.commands) delay(20)
        }
    }

    @Test
    fun deniedPairingStoresNothing() = runBlocking<Unit> {
        withTimeout(30_000) {
            val phone = node("Phone", RelayPlatform.Android)
            val desktop = node("Desk", RelayPlatform.Windows)
            started(phone, desktop)
            phone.engine.setBrowsing(true)
            phone.engine.state.first { state -> state.devices.any { it.id == desktop.id } }
            phone.engine.connect(desktop.id)
            val request = desktop.engine.state.first { it.incomingPairing != null }.incomingPairing!!

            desktop.engine.decidePairing(request.requestId, approved = false)

            val ended = phone.engine.state.first { it.notice != null }
            assertEquals(RelayNoticeKind.PairingDenied, ended.notice?.kind)
            assertNull(ended.activeDeviceId)
            assertFalse(phone.trust.isKnown(desktop.id))
            assertFalse(desktop.trust.isKnown(phone.id))
        }
    }

    @Test
    fun transferMovesPlaybackWithoutDuplicates() = runBlocking<Unit> {
        withTimeout(30_000) {
            val queue = listOf(relayTrack("a"), relayTrack("b"), relayTrack("c"))
            val phonePort = FakePlaybackPort(
                RelayPlayerState(track = queue[1], playing = true, positionMs = 61_000, queue = queue, queueIndex = 1, shuffle = true)
            )
            val desktopPort = FakePlaybackPort()
            val phone = node("Phone", RelayPlatform.Android, phonePort)
            val desktop = node("Desk", RelayPlatform.Windows, desktopPort)
            started(phone, desktop)
            pair(phone, desktop)

            phone.engine.transferTo(desktop.id)
            phone.engine.state.first { it.remote?.state?.track?.id == "b" && it.remote?.state?.playing == true }

            assertFalse(phonePort.current.playing)
            assertEquals(0, phonePort.resumed)
            val adopted = desktopPort.adopted.single()
            assertEquals(queue, adopted.tracks)
            assertEquals(1, adopted.index)
            assertEquals(61_000, adopted.positionMs)
            assertTrue(adopted.shuffle)
            assertTrue(desktopPort.current.playing)
        }
    }

    @Test
    fun longQueuesMoveInBothDirectionsUnlessTheOtherDeviceIsOlder() = runBlocking<Unit> {
        withTimeout(30_000) {
            val queue = List(RelayPlayerState.MAX_QUEUE) { relayTrack("song$it") }
            val phonePort = FakePlaybackPort(RelayPlayerState(track = queue[450], playing = true, queue = queue, queueIndex = 450))
            val desktopPort = FakePlaybackPort(RelayPlayerState(maxQueue = RelayPlayerState.UNDECLARED_MAX_QUEUE))
            val phone = node("Phone", RelayPlatform.Android, phonePort)
            val desktop = node("Desk", RelayPlatform.Windows, desktopPort)
            started(phone, desktop)
            pair(phone, desktop)

            phone.engine.transferTo(desktop.id)
            phone.engine.state.first { it.notice?.kind == RelayNoticeKind.NothingToTransfer }
            assertTrue(phonePort.current.playing)
            assertTrue(desktopPort.adopted.isEmpty())

            desktopPort.current = RelayPlayerState(volume = 9)
            phone.engine.state.first { it.remote?.state?.volume == 9 }
            phone.engine.transferTo(desktop.id)
            phone.engine.state.first { it.remote?.state?.track?.id == "song450" }
            assertEquals(queue, desktopPort.adopted.single().tracks)
            assertEquals(450, desktopPort.adopted.single().index)

            phone.engine.takeHere()
            phone.engine.state.first { it.activeDeviceId == null }
            assertEquals(queue, phonePort.adopted.single().tracks)
        }
    }

    @Test
    fun waitingForARemoteQueueOutlivesADroppedConnectionAndEndsWhenLeaving() = runBlocking<Unit> {
        withTimeout(30_000) {
            val desktopPort = FakePlaybackPort(RelayPlayerState(track = relayTrack("a"), queue = listOf(relayTrack("a")), queueIndex = 0))
            val phone = node("Phone", RelayPlatform.Android)
            val desktop = node("Desk", RelayPlatform.Windows, desktopPort)
            started(phone, desktop)
            assertFalse(phone.engine.awaitRemote { true })
            pair(phone, desktop)
            val arrival = async { phone.engine.awaitRemote { state -> state.queue.any { it.id == "b" } } }

            desktop.engine.setVisible(false)
            phone.engine.state.first { it.link is RelayLinkStatus.Lost }
            desktop.engine.state.first { !it.hosting }
            desktopPort.current = desktopPort.current.copy(queue = listOf(relayTrack("b")))
            desktop.engine.setVisible(true)
            desktop.engine.state.first { it.hosting }
            phone.discovery.found.value = listOf(
                RelayEndpoint(desktop.id, desktop.name, desktop.platform, "127.0.0.1", desktop.discovery.advert!!.port)
            )
            assertTrue(arrival.await())

            val pending = async { phone.engine.awaitRemote { state -> state.queue.any { it.id == "c" } } }
            delay(50)
            phone.engine.disconnect()
            assertFalse(pending.await())
        }
    }

    @Test
    fun aReconnectedDeviceIsReadyOnlyOnceItsOwnQueueArrives() = runBlocking<Unit> {
        withTimeout(30_000) {
            val longQueue = List(RelayPlayerState.MAX_QUEUE) { relayTrack("song$it") }
            val phonePort = FakePlaybackPort(RelayPlayerState(track = longQueue[0], playing = true, queue = longQueue, queueIndex = 0))
            val desktopPort = FakePlaybackPort(RelayPlayerState(track = relayTrack("a"), queue = listOf(relayTrack("a")), queueIndex = 0))
            val phone = node("Phone", RelayPlatform.Android, phonePort)
            val desktop = node("Desk", RelayPlatform.Windows, desktopPort)
            started(phone, desktop)
            pair(phone, desktop)
            val holdsA = { state: RelayPlayerState -> state.queue.any { it.id == "a" } }
            assertTrue(phone.engine.awaitRemote(holdsA))

            desktop.engine.setVisible(false)
            phone.engine.state.first { it.link is RelayLinkStatus.Lost }
            desktop.engine.state.first { !it.hosting }
            val firstState = CountDownLatch(1)
            desktopPort.onState = { firstState.await() }
            desktopPort.current = desktopPort.current.copy(queue = listOf(relayTrack("b")), maxQueue = RelayPlayerState.UNDECLARED_MAX_QUEUE)
            desktop.engine.setVisible(true)
            desktop.engine.state.first { it.hosting }
            phone.discovery.found.value = listOf(
                RelayEndpoint(desktop.id, desktop.name, desktop.platform, "127.0.0.1", desktop.discovery.advert!!.port)
            )
            try {
                val reconnected = phone.engine.state.first { it.link == RelayLinkStatus.Connected }
                assertTrue(holdsA(reconnected.remote!!.state))
                phone.engine.transferTo(desktop.id)
                assertNull(withTimeoutOrNull(300) { phone.engine.awaitRemote(holdsA) })
                assertTrue(phonePort.current.playing)
            } finally {
                firstState.countDown()
            }
            phone.engine.state.first { it.notice?.kind == RelayNoticeKind.NothingToTransfer }
            assertTrue(phonePort.current.playing)

            assertTrue(phone.engine.awaitRemote { state -> state.queue.any { it.id == "b" } })
            assertNull(withTimeoutOrNull(300) { phone.engine.awaitRemote(holdsA) })
        }
    }

    @Test
    fun failedTransferResumesLocalPlayback() = runBlocking<Unit> {
        withTimeout(30_000) {
            val phonePort = FakePlaybackPort(RelayPlayerState(track = relayTrack("a"), playing = true, queue = listOf(relayTrack("a")), queueIndex = 0))
            val desktopPort = FakePlaybackPort().apply { acceptAdopt = false }
            val phone = node("Phone", RelayPlatform.Android, phonePort)
            val desktop = node("Desk", RelayPlatform.Windows, desktopPort)
            started(phone, desktop)
            pair(phone, desktop)

            phone.engine.transferTo(desktop.id)
            val failed = phone.engine.state.first { it.notice != null }

            assertEquals(RelayNoticeKind.TransferFailed, failed.notice?.kind)
            assertFalse(failed.controllingRemote)
            assertNull(failed.activeDeviceId)
            assertEquals(1, phonePort.resumed)
            assertTrue(phonePort.current.playing)
            assertFalse(desktopPort.current.playing)
        }
    }

    @Test
    fun deviceControllingAnotherDeviceDeclinesHandoff() = runBlocking<Unit> {
        withTimeout(30_000) {
            val phonePort = FakePlaybackPort(RelayPlayerState(track = relayTrack("a"), playing = true, queue = listOf(relayTrack("a")), queueIndex = 0))
            val desktopPort = FakePlaybackPort()
            val phone = node("Phone", RelayPlatform.Android, phonePort)
            val desktop = node("Desk", RelayPlatform.Windows, desktopPort)
            val laptop = node("Laptop", RelayPlatform.Linux)
            started(phone, desktop, laptop)
            pair(desktop, laptop)
            pair(phone, desktop)

            phone.engine.transferTo(desktop.id)
            val failed = phone.engine.state.first { it.notice != null }

            assertEquals(RelayNoticeKind.TransferFailed, failed.notice?.kind)
            assertTrue(desktopPort.adopted.isEmpty())
            assertEquals(1, phonePort.resumed)
            assertTrue(desktop.engine.state.value.controllingRemote)
        }
    }

    @Test
    fun stoppingHostClosesPendingPairing() = runBlocking<Unit> {
        withTimeout(15_000) {
            val hostIdentity = RelayTrustStore(MemorySecureStore())
            val host = RelayHost(scope, hostIdentity, FakePlaybackPort(), Dispatchers.Default, { "Desk" }, RelayPlatform.Windows, loopback)
            val port = requireNotNull(host.start())
            val endpoint = RelayEndpoint(hostIdentity.identity().deviceId, "Desk", RelayPlatform.Windows, "127.0.0.1", port)
            val link = RelayLink(scope, RelayTrustStore(MemorySecureStore()), { "Phone" }, RelayPlatform.Android, endpoint)
            try {
                val connecting = async { link.connect() }
                host.pairingRequest.first { it != null }
                host.stop()
                assertTrue(connecting.await() is RelayLinkStatus.Lost)
                assertNull(host.pairingRequest.value)
                assertTrue(host.controllers.value.isEmpty())
            } finally {
                link.close()
                host.stop()
            }
        }
    }

    @Test
    fun lostAdoptionReplyLeavesTheSourcePaused() = runBlocking<Unit> {
        withTimeout(30_000) {
            val track = relayTrack("a")
            val phonePort = FakePlaybackPort(RelayPlayerState(track = track, playing = true, queue = listOf(track), queueIndex = 0))
            val desktopPort = FakePlaybackPort()
            val phone = node("Phone", RelayPlatform.Android, phonePort)
            val desktop = node("Desk", RelayPlatform.Windows, desktopPort)
            started(phone, desktop)
            pair(phone, desktop)
            desktopPort.onAdopted = { phone.engine.disconnect() }

            phone.engine.transferTo(desktop.id)
            phone.engine.state.first { it.notice?.kind == RelayNoticeKind.ConnectionLost }

            assertFalse(phonePort.current.playing)
            assertTrue(desktopPort.current.playing)
        }
    }

    @Test
    fun revokingFromTheControllerRequiresPairingOnReconnect() = runBlocking<Unit> {
        withTimeout(30_000) {
            val phone = node("Phone", RelayPlatform.Android)
            val desktop = node("Desk", RelayPlatform.Windows)
            started(phone, desktop)
            pair(phone, desktop)
            phone.engine.revoke(desktop.id)
            phone.engine.state.first { it.trusted.isEmpty() }
            assertTrue(desktop.trust.isKnown(phone.id))

            pair(phone, desktop)
            assertTrue(phone.trust.isKnown(desktop.id))
        }
    }

    @Test
    fun takeHerePullsTheRemoteSessionAndStopsTheRemote() = runBlocking<Unit> {
        withTimeout(30_000) {
            val queue = listOf(relayTrack("a"), relayTrack("b"))
            val desktopPort = FakePlaybackPort(RelayPlayerState(track = queue[0], playing = true, positionMs = 5_000, queue = queue, queueIndex = 0))
            val phonePort = FakePlaybackPort()
            val phone = node("Phone", RelayPlatform.Android, phonePort)
            val desktop = node("Desk", RelayPlatform.Windows, desktopPort)
            started(phone, desktop)
            pair(phone, desktop)

            phone.engine.takeHere()
            phone.engine.state.first { it.activeDeviceId == null && !it.transferring }

            assertFalse(desktopPort.current.playing)
            assertEquals(queue, phonePort.adopted.single().tracks)
            assertEquals(5_000, phonePort.adopted.single().positionMs)
            assertTrue(phonePort.current.playing)
        }
    }

    @Test
    fun revokingADeviceDisconnectsItAndRequiresPairingAgain() = runBlocking<Unit> {
        withTimeout(30_000) {
            val phone = node("Phone", RelayPlatform.Android)
            val desktop = node("Desk", RelayPlatform.Linux)
            started(phone, desktop)
            pair(phone, desktop)
            desktop.engine.state.first { it.controllers.isNotEmpty() }

            desktop.engine.revoke(phone.id)

            desktop.engine.state.first { it.controllers.isEmpty() && it.trusted.isEmpty() }
            val ended = phone.engine.state.first { it.notice?.kind == RelayNoticeKind.Revoked }
            assertNull(ended.activeDeviceId)
            phone.engine.connect(desktop.id)
            assertNotNull(desktop.engine.state.first { it.incomingPairing != null }.incomingPairing)
        }
    }

    @Test
    fun linkReconnectsAfterTheRemoteRestarts() = runBlocking<Unit> {
        withTimeout(40_000) {
            val phone = node("Phone", RelayPlatform.Android)
            val desktop = node("Desk", RelayPlatform.Windows)
            started(phone, desktop)
            pair(phone, desktop)

            desktop.engine.setVisible(false)
            desktop.engine.state.first { !it.hosting }
            phone.engine.state.first { it.link is RelayLinkStatus.Lost || it.link == RelayLinkStatus.Connecting }
            desktop.engine.setVisible(true)
            desktop.engine.state.first { it.hosting }
            val advert = desktop.discovery.advert
            assertNotNull(advert)
            phone.discovery.found.value = listOf(
                RelayEndpoint(desktop.id, desktop.name, desktop.platform, "127.0.0.1", advert!!.port)
            )

            phone.engine.state.first { it.link == RelayLinkStatus.Connected && it.activeDeviceId == desktop.id }
        }
    }
}

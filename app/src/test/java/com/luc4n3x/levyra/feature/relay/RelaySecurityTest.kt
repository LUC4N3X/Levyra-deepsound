package com.luc4n3x.levyra.feature.relay

import java.io.IOException
import java.net.ServerSocket
import java.net.Socket
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RelaySecurityTest {
    private val executor = Executors.newCachedThreadPool()

    @Test
    fun keyDecoderAcceptsOnlyTheRelayCurve() {
        val otherCurve = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp384r1"))
        }.generateKeyPair()

        assertNull(RelayCrypto.publicKey(otherCurve.public.encoded))
        assertTrue(RelayCrypto.publicKey(RelayCrypto.generateKeyPair().public.encoded) != null)
    }

    private fun <T> handshake(
        server: RelayIdentity,
        client: RelayIdentity,
        expectedServerId: String?,
        afterServer: (RelayChannel) -> T
    ): Pair<RelayChannel, Future<T>> {
        val listener = ServerSocket(0, 1, loopback)
        val serverSide = executor.submit<T> {
            listener.use {
                val channel = RelayChannel(it.accept())
                channel.acceptAsServer(server, "Desk", RelayPlatform.Windows)
                afterServer(channel)
            }
        }
        val channel = RelayChannel(Socket(loopback, listener.localPort))
        channel.connectAsClient(client, "Phone", RelayPlatform.Android, expectedServerId)
        return channel to serverSide
    }

    @Test
    fun handshakeAuthenticatesBothSidesAndDerivesTheSamePairingCode() {
        val server = RelayIdentity.generate()
        val client = RelayIdentity.generate()

        val (channel, serverSide) = handshake(server, client, server.deviceId) { it.peer to it.pairingCode }
        val (peer, serverCode) = serverSide.get(10, TimeUnit.SECONDS)

        assertEquals(client.deviceId, peer.deviceId)
        assertEquals("Phone", peer.name)
        assertEquals(RelayPlatform.Android, peer.platform)
        assertEquals(server.deviceId, channel.peer.deviceId)
        assertEquals(serverCode, channel.pairingCode)
        assertEquals(6, serverCode.length)
        channel.close()
    }

    @Test
    fun encryptedFramesFlowAfterTheHandshake() {
        val server = RelayIdentity.generate()
        val (channel, serverSide) = handshake(server, RelayIdentity.generate(), server.deviceId) { it.receive() }

        channel.send(RelayMessage.Command(RelayCommand.Seek(5_000)))

        assertEquals(RelayMessage.Command(RelayCommand.Seek(5_000)), serverSide.get(10, TimeUnit.SECONDS))
        channel.close()
    }

    @Test
    fun clientRejectsAServerWhoseIdentityDoesNotMatchTheAdvertisedDevice() {
        val server = RelayIdentity.generate()
        val impostorId = RelayIdentity.generate().deviceId

        assertThrows(RelayIdentityMismatchException::class.java) {
            handshake(server, RelayIdentity.generate(), impostorId) { Unit }
        }
    }

    @Test
    fun frameCipherDetectsReplay() {
        val key = ByteArray(32) { it.toByte() }
        val sender = RelayFrameCipher(key)
        val receiver = RelayFrameCipher(key)
        val first = sender.seal("one".toByteArray())

        assertEquals("one", String(receiver.open(first)))
        assertThrows(Exception::class.java) { receiver.open(first) }
    }

    @Test
    fun frameCipherDetectsTampering() {
        val key = ByteArray(32) { it.toByte() }
        val sealed = RelayFrameCipher(key).seal("two".toByteArray())
        sealed[0] = (sealed[0].toInt() xor 1).toByte()

        assertThrows(Exception::class.java) { RelayFrameCipher(key).open(sealed) }
    }

    @Test
    fun sessionKeysAreDirectionalAndBoundToTheTranscript() {
        val keysA = RelayCrypto.deriveSessionKeys(ByteArray(32) { 1 }, ByteArray(32) { 2 })
        val keysB = RelayCrypto.deriveSessionKeys(ByteArray(32) { 1 }, ByteArray(32) { 3 })

        assertFalse(keysA.clientToServer.contentEquals(keysA.serverToClient))
        assertFalse(keysA.clientToServer.contentEquals(keysB.clientToServer))
        assertTrue(keysA.pairingCode.all(Char::isDigit))
    }

    @Test
    fun trustStoreKeepsIdentityAndSupportsRevocation() {
        val store = MemorySecureStore()
        val trust = RelayTrustStore(store) { 1_000L }
        val identity = trust.identity()
        val peerIdentity = RelayIdentity.generate()
        val peer = RelayPeer(peerIdentity.deviceId, peerIdentity.publicKey, "Laptop", RelayPlatform.Linux)

        trust.trust(peer)

        val reloaded = RelayTrustStore(store)
        assertEquals(identity.deviceId, reloaded.identity().deviceId)
        assertTrue(reloaded.isTrusted(peer))
        assertFalse(reloaded.isTrusted(peer.copy(identityKey = RelayIdentity.generate().publicKey)))

        reloaded.revoke(peer.deviceId)

        assertFalse(RelayTrustStore(store).isTrusted(peer))
    }

    @Test
    fun trustStoreDropsEntriesWhoseIdDoesNotMatchTheirKey() {
        val store = MemorySecureStore()
        val key = Base64.getEncoder().encodeToString(RelayIdentity.generate().publicKey)
        store.write("relay.trusted", """[{"id":"0123456789abcdef0123456789abcdef","name":"Fake","platform":"linux","key":"$key","at":1}]""")

        assertTrue(RelayTrustStore(store).trusted().isEmpty())
    }

    @Test
    fun handshakeFailsCleanlyOnGarbage() {
        val listener = ServerSocket(0, 1, loopback)
        val serverSide = executor.submit<Boolean> {
            listener.use {
                val channel = RelayChannel(it.accept())
                try {
                    channel.acceptAsServer(RelayIdentity.generate(), "Desk", RelayPlatform.Windows)
                    false
                } catch (_: IOException) {
                    true
                }
            }
        }
        Socket(loopback, listener.localPort).use { socket ->
            socket.getOutputStream().apply {
                write(byteArrayOf(0, 0, 0, 5))
                write("hello".toByteArray())
                flush()
            }
            assertTrue(serverSide.get(10, TimeUnit.SECONDS))
        }
    }
}

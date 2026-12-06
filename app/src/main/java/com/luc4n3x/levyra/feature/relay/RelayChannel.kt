package com.luc4n3x.levyra.feature.relay

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.Socket
import java.security.GeneralSecurityException

open class RelayProtocolException(message: String) : IOException(message)

class RelayIdentityMismatchException : RelayProtocolException("Identity mismatch")

data class RelayPeer(
    val deviceId: String,
    val identityKey: ByteArray,
    val name: String,
    val platform: RelayPlatform
)

class RelayChannel(private val socket: Socket) {
    private val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
    private val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
    private val writeLock = Any()
    private var sender: RelayFrameCipher? = null
    private var receiver: RelayFrameCipher? = null

    lateinit var peer: RelayPeer
        private set
    var pairingCode: String = ""
        private set

    val remoteAddress: String get() = socket.inetAddress?.hostAddress.orEmpty()

    init {
        socket.tcpNoDelay = true
        socket.soTimeout = HANDSHAKE_TIMEOUT_MS
    }

    fun send(message: RelayMessage) {
        val plain = RelayProtocol.encode(message)
        synchronized(writeLock) {
            val payload = sender?.seal(plain) ?: plain
            output.writeInt(payload.size)
            output.write(payload)
            output.flush()
        }
    }

    fun receive(): RelayMessage {
        val size = input.readInt()
        if (size <= 0 || size > RelayProtocol.MAX_FRAME_BYTES + RelayCrypto.TAG_BITS / 8) {
            throw RelayProtocolException("Frame size $size")
        }
        val payload = ByteArray(size)
        input.readFully(payload)
        val plain = receiver?.let { cipher ->
            try {
                cipher.open(payload)
            } catch (error: GeneralSecurityException) {
                throw RelayProtocolException("Frame authentication failed")
            }
        } ?: payload
        return RelayProtocol.decode(plain) ?: throw RelayProtocolException("Malformed frame")
    }

    fun openSession(timeoutMs: Int = SESSION_TIMEOUT_MS) {
        socket.soTimeout = timeoutMs
    }

    fun close() {
        runCatching { socket.close() }
    }

    fun connectAsClient(identity: RelayIdentity, name: String, platform: RelayPlatform, expectedDeviceId: String?) {
        val ephemeral = RelayCrypto.generateKeyPair()
        val hello = RelayMessage.Hello(
            version = RelayProtocol.VERSION,
            ephemeralKey = ephemeral.public.encoded,
            nonce = RelayCrypto.nonce(),
            identityKey = identity.publicKey,
            name = name,
            platform = platform
        )
        val helloBytes = RelayProtocol.encode(hello)
        synchronized(writeLock) {
            output.writeInt(helloBytes.size)
            output.write(helloBytes)
            output.flush()
        }
        val reply = receive() as? RelayMessage.Hello ?: throw RelayProtocolException("Expected hello")
        if (reply.version != RelayProtocol.VERSION) throw RelayProtocolException("Unsupported version")
        val serverIdentity = RelayCrypto.publicKey(reply.identityKey) ?: throw RelayProtocolException("Bad identity")
        val serverEphemeral = RelayCrypto.publicKey(reply.ephemeralKey) ?: throw RelayProtocolException("Bad key")
        val serverId = RelayCrypto.fingerprint(reply.identityKey)
        if (expectedDeviceId != null && expectedDeviceId != serverId) throw RelayIdentityMismatchException()
        val transcript = serverTranscript(helloBytes, reply)
        if (!RelayCrypto.verify(serverIdentity, transcript + SERVER_ROLE, reply.signature)) {
            throw RelayProtocolException("Server signature invalid")
        }
        val keys = RelayCrypto.deriveSessionKeys(RelayCrypto.agree(ephemeral.private, serverEphemeral), transcript)
        sender = RelayFrameCipher(keys.clientToServer)
        receiver = RelayFrameCipher(keys.serverToClient)
        pairingCode = keys.pairingCode
        peer = RelayPeer(serverId, reply.identityKey, reply.name, reply.platform)
        send(RelayMessage.Auth(identity.sign(transcript + CLIENT_ROLE)))
    }

    fun acceptAsServer(identity: RelayIdentity, name: String, platform: RelayPlatform) {
        val size = input.readInt()
        if (size <= 0 || size > MAX_HELLO_BYTES) throw RelayProtocolException("Hello size $size")
        val helloBytes = ByteArray(size).also(input::readFully)
        val hello = RelayProtocol.decode(helloBytes) as? RelayMessage.Hello ?: throw RelayProtocolException("Expected hello")
        if (hello.version != RelayProtocol.VERSION) throw RelayProtocolException("Unsupported version")
        val clientIdentity = RelayCrypto.publicKey(hello.identityKey) ?: throw RelayProtocolException("Bad identity")
        val clientEphemeral = RelayCrypto.publicKey(hello.ephemeralKey) ?: throw RelayProtocolException("Bad key")
        val ephemeral = RelayCrypto.generateKeyPair()
        val unsigned = RelayMessage.Hello(
            version = RelayProtocol.VERSION,
            ephemeralKey = ephemeral.public.encoded,
            nonce = RelayCrypto.nonce(),
            identityKey = identity.publicKey,
            name = name,
            platform = platform
        )
        val transcript = serverTranscript(helloBytes, unsigned)
        send(unsigned.copy(signature = identity.sign(transcript + SERVER_ROLE)))
        val keys = RelayCrypto.deriveSessionKeys(RelayCrypto.agree(ephemeral.private, clientEphemeral), transcript)
        sender = RelayFrameCipher(keys.serverToClient)
        receiver = RelayFrameCipher(keys.clientToServer)
        pairingCode = keys.pairingCode
        val auth = receive() as? RelayMessage.Auth ?: throw RelayProtocolException("Expected auth")
        if (!RelayCrypto.verify(clientIdentity, transcript + CLIENT_ROLE, auth.signature)) {
            throw RelayProtocolException("Client signature invalid")
        }
        peer = RelayPeer(RelayCrypto.fingerprint(hello.identityKey), hello.identityKey, hello.name, hello.platform)
    }

    private fun serverTranscript(clientHello: ByteArray, server: RelayMessage.Hello): ByteArray =
        RelayCrypto.transcript(
            clientHello,
            server.ephemeralKey,
            server.nonce,
            server.identityKey,
            RelayProtocol.sanitizeName(server.name).toByteArray(Charsets.UTF_8),
            server.platform.id.toByteArray(Charsets.UTF_8)
        )

    companion object {
        const val HANDSHAKE_TIMEOUT_MS = 10_000
        const val SESSION_TIMEOUT_MS = 45_000
        private const val MAX_HELLO_BYTES = 4096
        private val SERVER_ROLE = "server".toByteArray(Charsets.UTF_8)
        private val CLIENT_ROLE = "client".toByteArray(Charsets.UTF_8)
    }
}

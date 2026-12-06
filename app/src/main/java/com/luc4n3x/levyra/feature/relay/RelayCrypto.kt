package com.luc4n3x.levyra.feature.relay

import java.nio.ByteBuffer
import java.security.AlgorithmParameters
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class RelayIdentity(val keyPair: KeyPair) {
    val publicKey: ByteArray = keyPair.public.encoded
    val deviceId: String = RelayCrypto.fingerprint(publicKey)

    fun sign(data: ByteArray): ByteArray = Signature.getInstance(RelayCrypto.SIGNATURE).run {
        initSign(keyPair.private)
        update(data)
        sign()
    }

    fun encodePrivate(): String = Base64.getEncoder().encodeToString(keyPair.private.encoded)

    companion object {
        fun generate(): RelayIdentity = RelayIdentity(RelayCrypto.generateKeyPair())

        fun decode(publicKey: String, privateKey: String): RelayIdentity? = runCatching {
            val factory = KeyFactory.getInstance("EC")
            val public = factory.generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publicKey)))
            val private = factory.generatePrivate(PKCS8EncodedKeySpec(Base64.getDecoder().decode(privateKey)))
            RelayIdentity(KeyPair(public, private))
        }.getOrNull()
    }
}

class RelayFrameCipher(key: ByteArray) {
    private val keySpec = SecretKeySpec(key, "AES")
    private var counter = 0L

    @Synchronized
    fun seal(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(RelayCrypto.AEAD)
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(RelayCrypto.TAG_BITS, nextNonce()))
        return cipher.doFinal(plain)
    }

    @Synchronized
    fun open(sealed: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(RelayCrypto.AEAD)
        cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(RelayCrypto.TAG_BITS, nextNonce()))
        return cipher.doFinal(sealed)
    }

    private fun nextNonce(): ByteArray {
        check(counter < Long.MAX_VALUE) { "Relay nonce exhausted" }
        return ByteBuffer.allocate(RelayCrypto.NONCE_BYTES).putInt(0).putLong(counter++).array()
    }
}

class RelaySessionKeys(
    val clientToServer: ByteArray,
    val serverToClient: ByteArray,
    val pairingCode: String
)

object RelayCrypto {
    const val SIGNATURE = "SHA256withECDSA"
    const val AEAD = "AES/GCM/NoPadding"
    const val TAG_BITS = 128
    const val NONCE_BYTES = 12
    const val NONCE_SIZE = 32
    private const val CURVE = "secp256r1"
    private const val MAX_PUBLIC_KEY_BYTES = 256
    private val random = SecureRandom()
    private val curveParams by lazy {
        AlgorithmParameters.getInstance("EC").run {
            init(ECGenParameterSpec(CURVE))
            getParameterSpec(ECParameterSpec::class.java)
        }
    }

    fun generateKeyPair(): KeyPair = KeyPairGenerator.getInstance("EC").run {
        initialize(ECGenParameterSpec(CURVE), random)
        generateKeyPair()
    }

    fun nonce(): ByteArray = ByteArray(NONCE_SIZE).also(random::nextBytes)

    fun fingerprint(publicKey: ByteArray): String =
        sha256(publicKey).copyOf(16).toHex()

    fun publicKey(encoded: ByteArray): PublicKey? {
        if (encoded.isEmpty() || encoded.size > MAX_PUBLIC_KEY_BYTES) return null
        return try {
            val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(encoded)) as? ECPublicKey
                ?: return null
            val params = key.params
            key.takeIf {
                params.curve == curveParams.curve && params.generator == curveParams.generator &&
                    params.order == curveParams.order && params.cofactor == curveParams.cofactor
            }
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun verify(publicKey: PublicKey, data: ByteArray, signature: ByteArray): Boolean = try {
        Signature.getInstance(SIGNATURE).run {
            initVerify(publicKey)
            update(data)
            verify(signature)
        }
    } catch (_: GeneralSecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    fun agree(localKey: PrivateKey, peer: PublicKey): ByteArray = KeyAgreement.getInstance("ECDH").run {
        init(localKey)
        doPhase(peer, true)
        generateSecret()
    }

    fun transcript(vararg parts: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(TRANSCRIPT_LABEL)
        parts.forEach { part ->
            digest.update(ByteBuffer.allocate(4).putInt(part.size).array())
            digest.update(part)
        }
        return digest.digest()
    }

    fun deriveSessionKeys(sharedSecret: ByteArray, transcript: ByteArray): RelaySessionKeys {
        val prk = hmac(transcript, sharedSecret)
        val code = ByteBuffer.wrap(expand(prk, "relay pairing code", 4)).int.toLong() and 0xffffffffL
        return RelaySessionKeys(
            clientToServer = expand(prk, "relay client to server", 32),
            serverToClient = expand(prk, "relay server to client", 32),
            pairingCode = (code % 1_000_000L).toString().padStart(6, '0')
        ).also { prk.fill(0) }
    }

    fun sha256(data: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(data)

    private fun expand(prk: ByteArray, info: String, length: Int): ByteArray {
        val output = ByteArray(length)
        var previous = ByteArray(0)
        var offset = 0
        var block = 1
        while (offset < length) {
            previous = hmac(prk, previous + info.toByteArray(Charsets.UTF_8) + byteArrayOf(block.toByte()))
            val count = minOf(previous.size, length - offset)
            System.arraycopy(previous, 0, output, offset, count)
            offset += count
            block++
        }
        return output
    }

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run {
        init(SecretKeySpec(key, "HmacSHA256"))
        doFinal(data)
    }

    private val TRANSCRIPT_LABEL = "relay-handshake-v1".toByteArray(Charsets.UTF_8)
}

internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

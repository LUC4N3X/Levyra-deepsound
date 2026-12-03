package com.luc4n3x.levyra.data.hqaudio.lossless.jumo

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.util.zip.GZIPInputStream
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

internal object JumoBase64Url {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private val DECODE_TABLE = IntArray(128) { -1 }.apply {
        for (i in ALPHABET.indices) {
            this[ALPHABET[i].code] = i
        }
        this['+'.code] = 62
        this['/'.code] = 63
    }

    fun encode(bytes: ByteArray): String {
        val sb = StringBuilder((bytes.size * 4 + 2) / 3)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i++].toInt() and 0xFF
            val b1 = if (i < bytes.size) bytes[i++].toInt() and 0xFF else -1
            val b2 = if (i < bytes.size) bytes[i++].toInt() and 0xFF else -1
            sb.append(ALPHABET[b0 ushr 2])
            if (b1 != -1) {
                sb.append(ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
                if (b2 != -1) {
                    sb.append(ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
                    sb.append(ALPHABET[b2 and 0x3F])
                } else {
                    sb.append(ALPHABET[(b1 and 0x0F) shl 2])
                }
            } else {
                sb.append(ALPHABET[(b0 and 0x03) shl 4])
            }
        }
        return sb.toString()
    }

    fun decode(s: String): ByteArray {
        val clean = s.trimEnd('=')
        val len = clean.length
        val outLen = len * 3 / 4
        val out = ByteArrayOutputStream(outLen)
        var i = 0
        while (i < len) {
            val c0 = sextetAt(clean, i)?.also { i++ } ?: -1
            val c1 = sextetAt(clean, i)?.also { i++ } ?: 0
            val c2 = sextetAt(clean, i)?.also { i++ } ?: -1
            val c3 = sextetAt(clean, i)?.also { i++ } ?: -1
            if (c0 == -1 || c1 == -1) break
            writeGroup(out, c0, c1, c2, c3)
        }
        return out.toByteArray()
    }

    private fun sextetAt(clean: String, index: Int): Int? =
        if (index < clean.length && clean[index].code < 128) DECODE_TABLE[clean[index].code] else null

    private fun writeGroup(out: ByteArrayOutputStream, c0: Int, c1: Int, c2: Int, c3: Int) {
        out.write((c0 shl 2) or (c1 ushr 4))
        if (c2 == -1) return
        out.write(((c1 and 0x0F) shl 4) or (c2 ushr 2))
        if (c3 != -1) {
            out.write(((c2 and 0x03) shl 6) or c3)
        }
    }
}

internal object JumoCrypto {
    private val secureRandom = SecureRandom()

    fun randomHex(bytes: Int): String {
        val b = ByteArray(bytes)
        secureRandom.nextBytes(b)
        val sb = StringBuilder(bytes * 2)
        for (byte in b) {
            val v = byte.toInt() and 0xFF
            if (v < 16) sb.append('0')
            sb.append(v.toString(16))
        }
        return sb.toString()
    }

    fun generateClientKeyPair(): KeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"))
        return kpg.generateKeyPair()
    }

    fun exportPublicKey(keyPair: KeyPair): String {
        val pub = keyPair.public as ECPublicKey
        val xBytes = toUnsigned32Bytes(pub.w.affineX)
        val yBytes = toUnsigned32Bytes(pub.w.affineY)
        val raw = ByteArray(65)
        raw[0] = 0x04
        System.arraycopy(xBytes, 0, raw, 1, 32)
        System.arraycopy(yBytes, 0, raw, 33, 32)
        return JumoBase64Url.encode(raw)
    }

    fun deriveSharedSecret(clientPrivKey: PrivateKey, serverPublicKeyBase64Url: String): ByteArray {
        val raw = JumoBase64Url.decode(serverPublicKeyBase64Url)
        if (raw.size != 65 || raw[0] != 0x04.toByte()) {
            throw IOException("Invalid Jumo server public key shape")
        }
        val serverX = BigInteger(1, raw.copyOfRange(1, 33))
        val serverY = BigInteger(1, raw.copyOfRange(33, 65))
        val ecPoint = ECPoint(serverX, serverY)
        val params = AlgorithmParameters.getInstance("EC").apply {
            init(ECGenParameterSpec("secp256r1"))
        }
        val ecSpec = params.getParameterSpec(ECParameterSpec::class.java)
        val pubKeySpec = ECPublicKeySpec(ecPoint, ecSpec)
        val serverPubKey = KeyFactory.getInstance("EC").generatePublic(pubKeySpec)
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(clientPrivKey)
        agreement.doPhase(serverPubKey, true)
        return agreement.generateSecret()
    }

    fun hkdfSha256(secret: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        val saltKey = SecretKeySpec(if (salt.isNotEmpty()) salt else ByteArray(32), "HmacSHA256")
        mac.init(saltKey)
        val prk = mac.doFinal(secret)
        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        mac.update(info)
        mac.update(0x01.toByte())
        val okm = mac.doFinal()
        return okm.copyOf(length)
    }

    fun decryptPayload(
        body: ByteArray,
        key: ByteArray,
        aad: ByteArray
    ): ByteArray {
        if (body.size < 12 + 16) {
            throw IOException("Jumo encrypted payload is too short")
        }
        val iv = body.copyOfRange(0, 12)
        val ciphertextAndTag = body.copyOfRange(12, body.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(ciphertextAndTag)
    }

    fun decryptFrame(contentKey: ByteArray, iv: ByteArray, ciphertext: ByteArray): ByteArray {
        val iv16 = ByteArray(16)
        System.arraycopy(iv, 0, iv16, 0, minOf(8, iv.size))
        val cipher = Cipher.getInstance("AES/CTR/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(contentKey, "AES"), IvParameterSpec(iv16))
        return cipher.doFinal(ciphertext)
    }

    fun gunzip(data: ByteArray): ByteArray {
        ByteArrayInputStream(data).use { bis ->
            GZIPInputStream(bis).use { gis ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                while (true) {
                    val read = gis.read(buffer)
                    if (read < 0) break
                    if (out.size() + read > JUMO_MAX_API_BYTES) throw IOException("Jumo payload expands beyond limit")
                    out.write(buffer, 0, read)
                }
                return out.toByteArray()
            }
        }
    }

    private fun toUnsigned32Bytes(value: BigInteger): ByteArray {
        val raw = value.toByteArray()
        val result = ByteArray(32)
        if (raw.size >= 32) {
            System.arraycopy(raw, raw.size - 32, result, 0, 32)
        } else {
            System.arraycopy(raw, 0, result, 32 - raw.size, raw.size)
        }
        return result
    }
}

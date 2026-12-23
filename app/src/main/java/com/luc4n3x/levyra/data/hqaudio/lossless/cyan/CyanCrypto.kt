package com.luc4n3x.levyra.data.hqaudio.lossless.cyan

import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoBase64Url
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoCrypto
import java.io.IOException
import java.security.MessageDigest
import java.security.PrivateKey
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal data class CyanSealedHeader(
    val expiresMs: Long,
    val publicKeyBase64Url: String,
    val saltBase64Url: String,
    val ivBase64Url: String,
    val packetBase64Url: String
) {
    fun toJson(): String =
        "{\"v\":1,\"expires\":$expiresMs,\"publicKey\":\"$publicKeyBase64Url\",\"salt\":\"$saltBase64Url\",\"iv\":\"$ivBase64Url\",\"packet\":\"$packetBase64Url\"}"
}

internal data class CyanUnsealedPacket(
    val header: CyanSealedHeader,
    val ciphertext: ByteArray,
    val salt: ByteArray,
    val iv: ByteArray,
    val serverPublicKey: ByteArray
)

internal object CyanCrypto {
    private const val SEED_LENGTH = 32
    private const val FIXED_PART_LENGTH = 166
    private const val PART_COUNT = 7
    private const val CIPHERTEXT_PART_INDEX = 5
    private const val RESPONSE_LAYER_COUNT = 5

    fun packPacket(header: CyanSealedHeader, ciphertext: ByteArray): String {
        val packetBytes = JumoBase64Url.decode(header.packetBase64Url)
        if (packetBytes.size < SEED_LENGTH + 16) throw IOException("Cyan packet seed too short")
        val seed = packetBytes.copyOfRange(0, SEED_LENGTH)
        val padding = packetBytes.copyOfRange(SEED_LENGTH, packetBytes.size)
        val parts = arrayOf(
            byteArrayOf(1),
            doubleToBytes(header.expiresMs.toDouble()),
            JumoBase64Url.decode(header.publicKeyBase64Url),
            JumoBase64Url.decode(header.saltBase64Url),
            JumoBase64Url.decode(header.ivBase64Url),
            ciphertext,
            padding
        )
        val permutation = packetPermutation(seed)
        var totalLength = SEED_LENGTH + padding.size
        for (part in parts) totalLength += part.size
        val out = ByteArray(totalLength)
        System.arraycopy(seed, 0, out, 0, SEED_LENGTH)
        var offset = SEED_LENGTH
        for (partIndex in permutation) {
            val part = parts[partIndex]
            if (partIndex == CIPHERTEXT_PART_INDEX) {
                System.arraycopy(part, 0, out, offset, part.size)
            } else {
                for (i in part.indices) {
                    out[offset + i] = (part[i].toInt() xor maskByte(seed, partIndex, i)).toByte()
                }
            }
            offset += part.size
        }
        return JumoBase64Url.encode(out)
    }

    fun unpackPacket(sealed: String): CyanUnsealedPacket {
        val data = JumoBase64Url.decode(sealed)
        if (data.size < SEED_LENGTH + FIXED_PART_LENGTH + 16) throw IOException("Cyan sealed packet too short")
        val seed = data.copyOfRange(0, SEED_LENGTH)
        val paddingLength = 16 + (seed[0].toInt() and 0x3F)
        val ciphertextLength = data.size - SEED_LENGTH - FIXED_PART_LENGTH - paddingLength
        if (ciphertextLength < 16) throw IOException("Cyan sealed packet has no ciphertext")
        val partLengths = intArrayOf(1, 8, 65, 32, 60, ciphertextLength, paddingLength)
        val permutation = packetPermutation(seed)
        val parts = arrayOfNulls<ByteArray>(PART_COUNT)
        var offset = SEED_LENGTH
        for (partIndex in permutation) {
            val length = partLengths[partIndex]
            val part = data.copyOfRange(offset, offset + length)
            if (partIndex != CIPHERTEXT_PART_INDEX) {
                for (i in part.indices) {
                    part[i] = (part[i].toInt() xor maskByte(seed, partIndex, i)).toByte()
                }
            }
            parts[partIndex] = part
            offset += length
        }
        val version = parts[0]?.firstOrNull() ?: throw IOException("Cyan packet missing version")
        if (version != 1.toByte()) {
            println("CYANDBG seed=${seed.take(4).joinToString("") { it.toString(16) }} perm=${permutation.joinToString()} firstSlots=${data.copyOfRange(32, 40).joinToString("") { (it.toInt() and 0xFF).toString(16) }} partLens=${partLengths.joinToString()}")
            throw IOException("Unsupported Cyan packet version $version")
        }
        val expiresMs = bytesToDouble(parts[1] ?: throw IOException("Cyan packet missing expires")).toLong()
        val publicKey = parts[2] ?: throw IOException("Cyan packet missing public key")
        val salt = parts[3] ?: throw IOException("Cyan packet missing salt")
        val iv = parts[4] ?: throw IOException("Cyan packet missing iv")
        val ciphertext = parts[CIPHERTEXT_PART_INDEX] ?: throw IOException("Cyan packet missing ciphertext")
        val header = CyanSealedHeader(
            expiresMs = expiresMs,
            publicKeyBase64Url = JumoBase64Url.encode(publicKey),
            saltBase64Url = JumoBase64Url.encode(salt),
            ivBase64Url = JumoBase64Url.encode(iv),
            packetBase64Url = JumoBase64Url.encode(
                seed + (parts[PART_COUNT - 1] ?: throw IOException("Cyan packet missing padding"))
            )
        )
        return CyanUnsealedPacket(header, ciphertext, salt, iv, publicKey)
    }

    fun encryptGcm(plaintext: ByteArray, key: ByteArray, iv: ByteArray, aad: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(plaintext)
    }

    fun peelResponse(
        sealedResource: String,
        clientPrivateKey: PrivateKey,
        bindingJson: String,
        plainJsonWithoutResource: String
    ): ByteArray {
        val unpacked = unpackPacket(sealedResource)
        val shared = JumoCrypto.deriveSharedSecret(
            clientPrivateKey,
            JumoBase64Url.encode(unpacked.serverPublicKey)
        )
        val bindPlain = "[$bindingJson,${unpacked.header.toJson()},0,$plainJsonWithoutResource]"
        val bindDigest = MessageDigest.getInstance("SHA-256").digest(bindPlain.toByteArray(Charsets.UTF_8))
        val bindBase64Url = JumoBase64Url.encode(bindDigest)
        val serverIv = unpacked.iv
        var current = unpacked.ciphertext
        for (layer in RESPONSE_LAYER_COUNT - 1 downTo 0) {
            val key = JumoCrypto.hkdfSha256(
                secret = shared,
                salt = unpacked.salt,
                info = "cyan-response-v1-layer-$layer".toByteArray(Charsets.US_ASCII),
                length = 32
            )
            val aad = "[\"$bindBase64Url\",$layer]".toByteArray(Charsets.UTF_8)
            val iv = serverIv.copyOfRange(layer * 12, layer * 12 + 12)
            current = decryptGcm(current, key, iv, aad)
        }
        return current
    }

    private fun decryptGcm(body: ByteArray, key: ByteArray, iv: ByteArray, aad: ByteArray): ByteArray {
        if (body.size < 16) throw IOException("Cyan sealed layer too short")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(body)
    }

    private fun packetPermutation(seed: ByteArray): IntArray {
        val permutation = IntArray(PART_COUNT) { it }
        for (i in PART_COUNT - 1 downTo 1) {
            val j = ((seed[i].toInt() and 0xFF) + (seed[SEED_LENGTH - 1 - i].toInt() and 0xFF) * 256) % (i + 1)
            val swap = permutation[i]
            permutation[i] = permutation[j]
            permutation[j] = swap
        }
        return permutation
    }

    private fun maskByte(seed: ByteArray, partIndex: Int, byteIndex: Int): Int =
        ((seed[(byteIndex + partIndex * 7) % SEED_LENGTH].toInt() and 0xFF) + byteIndex * 29 + partIndex * 53) and 0xFF

    private fun doubleToBytes(value: Double): ByteArray {
        var bits = java.lang.Double.doubleToLongBits(value)
        val out = ByteArray(8)
        for (i in 7 downTo 0) {
            out[i] = (bits and 0xFF).toByte()
            bits = bits ushr 8
        }
        return out
    }

    private fun bytesToDouble(bytes: ByteArray): Double {
        var bits = 0L
        for (byte in bytes) bits = (bits shl 8) or (byte.toLong() and 0xFF)
        return java.lang.Double.longBitsToDouble(bits)
    }
}
package com.luc4n3x.levyra.data.hqaudio.lossless.jumo

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class JumoCryptoTest {

    @Test
    fun aesCtrKnownAnswerVectorMatchesWebCrypto() {
        val katKey = JumoContainer.hexToBytes("2b7e151628aed2a6abf7158809cf4f3c")
        val katIv = JumoContainer.hexToBytes("f0f1f2f3f4f5f6f7")
        val katPlain = JumoContainer.hexToBytes("4a756d6f20636f6e7461696e6572204145532d435452206b6e6f776e20616e7377657220766563746f722c203332206279746573")
        val katCipher = JumoContainer.hexToBytes("465ad6d97aba08446d9f945bfe816b43eafcb1b1be8b4d588ecab6b869e0debd5445d22ce26e222d9911e8f6bc5b6680a063cc07")

        val decrypted = JumoCrypto.decryptFrame(katKey, katIv, katCipher)
        assertArrayEquals(katPlain, decrypted)
    }

    @Test
    fun ecdhExchangeBetweenClientAndServerDerivesSameSecret() {
        val alice = JumoCrypto.generateClientKeyPair()
        val bob = JumoCrypto.generateClientKeyPair()

        val alicePubStr = JumoCrypto.exportPublicKey(alice)
        val bobPubStr = JumoCrypto.exportPublicKey(bob)

        val secretFromAlice = JumoCrypto.deriveSharedSecret(alice.private, bobPubStr)
        val secretFromBob = JumoCrypto.deriveSharedSecret(bob.private, alicePubStr)

        assertArrayEquals(secretFromAlice, secretFromBob)
        assertEquals(32, secretFromAlice.size)
    }

    @Test
    fun base64UrlEncodeAndDecodeRoundtrip() {
        val original = "Hello Jumo DL Audio Streaming Progressive!".toByteArray(Charsets.UTF_8)
        val encoded = JumoBase64Url.encode(original)
        val decoded = JumoBase64Url.decode(encoded)
        assertArrayEquals(original, decoded)
    }

    @Test
    fun aesGcmEncryptionAndDecryptionWithAad() {
        val secret = JumoCrypto.randomHex(16).toByteArray()
        val key = JumoCrypto.hkdfSha256(
            secret = secret,
            salt = "test-salt".toByteArray(Charsets.US_ASCII),
            info = "test-info".toByteArray(Charsets.US_ASCII),
            length = 32
        )
        val plainText = "{\"status\":200,\"track\":\"One More Time\"}".toByteArray(Charsets.UTF_8)
        val iv = JumoContainer.hexToBytes("000102030405060708090a0b")
        val aad = "https://jumo-dl.pages.dev/test\nnonce123".toByteArray(Charsets.UTF_8)

        val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            javax.crypto.Cipher.ENCRYPT_MODE,
            javax.crypto.spec.SecretKeySpec(key, "AES"),
            javax.crypto.spec.GCMParameterSpec(128, iv)
        )
        cipher.updateAAD(aad)
        val cipherWithTag = cipher.doFinal(plainText)

        val fullBody = ByteArray(12 + cipherWithTag.size)
        System.arraycopy(iv, 0, fullBody, 0, 12)
        System.arraycopy(cipherWithTag, 0, fullBody, 12, cipherWithTag.size)

        val decrypted = JumoCrypto.decryptPayload(fullBody, key, aad)
        assertArrayEquals(plainText, decrypted)
    }
}

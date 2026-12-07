package com.gymslut.app.core.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.security.InvalidKeyException
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class AesGcmSecretCipherTest {

    private class InMemoryKeyProvider(
        private var currentKey: SecretKey = generateAesKey()
    ) : SecretKeyProvider {
        var deleteCount = 0

        override fun getOrCreateKey(): SecretKey = currentKey
        override fun getExistingKey(): SecretKey? = currentKey
        override fun deleteKey() {
            deleteCount++
            currentKey = generateAesKey()
        }

        companion object {
            fun generateAesKey(): SecretKey =
                KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        }
    }

    @Test
    fun `encrypt and decrypt round-trip with random 12-byte IV`() {
        val cipher = AesGcmSecretCipher(InMemoryKeyProvider())
        val plain = "SECRET_KEY_12345_çãõ"

        val enc1 = cipher.encrypt(plain)
        val enc2 = cipher.encrypt(plain)

        assertNotEquals(enc1, enc2)
        assertEquals(plain, cipher.decrypt(enc1))
        assertEquals(plain, cipher.decrypt(enc2))
    }

    @Test
    fun `decrypt rejects tampered, truncated and invalid base64 payloads`() {
        val cipher = AesGcmSecretCipher(InMemoryKeyProvider())
        val encrypted = cipher.encrypt("super-secret")
        val raw = Base64.getDecoder().decode(encrypted)

        // Adultera o último byte (tag GCM)
        val tampered = raw.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 0xFF).toByte() }
        try {
            cipher.decrypt(Base64.getEncoder().encodeToString(tampered))
            fail("Deveria rejeitar tag adulterada")
        } catch (_: AEADBadTagException) {
        }

        // Payload truncado (<= 12 bytes)
        try {
            cipher.decrypt(Base64.getEncoder().encodeToString(ByteArray(12)))
            fail("Deveria rejeitar payload truncado")
        } catch (_: IllegalArgumentException) {
        }

        // Base64 inválido
        try {
            cipher.decrypt("not@valid!base64")
            fail("Deveria rejeitar Base64 inválido")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun `encrypt deletes invalidated key and retries once`() {
        val validKey = InMemoryKeyProvider.generateAesKey()
        val invalidKey = object : SecretKey by validKey {
            override fun getEncoded(): ByteArray? = null
        }
        var calls = 0
        var deleted = 0
        val flakyProvider = object : SecretKeyProvider {
            override fun getOrCreateKey(): SecretKey {
                calls++
                return if (calls == 1) invalidKey else validKey
            }

            override fun getExistingKey(): SecretKey? = validKey
            override fun deleteKey() {
                deleted++
            }
        }
        val cipher = AesGcmSecretCipher(flakyProvider)

        // Simula InvalidKeyException na primeira tentativa via SecretKeyProvider que falha com InvalidKeyException
        val throwingProvider = object : SecretKeyProvider {
            var first = true
            override fun getOrCreateKey(): SecretKey {
                if (first) {
                    first = false
                    throw InvalidKeyException("Key permanently invalidated")
                }
                return validKey
            }

            override fun getExistingKey(): SecretKey? = validKey
            override fun deleteKey() {
                deleted++
            }
        }
        val recoveringCipher = AesGcmSecretCipher(throwingProvider)
        val encrypted = recoveringCipher.encrypt("recovered-secret")
        assertTrue(deleted == 1)
        assertEquals("recovered-secret", cipher.decrypt(encrypted))
    }
}

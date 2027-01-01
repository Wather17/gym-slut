package com.gymslut.app.core.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class R2ConfigTest {

    @Test
    fun `valid config resolves default R2 base URL and normalizes prefix`() {
        val config = R2Config(
            accountId = "abc123def456",
            bucketName = "my-gym-bucket",
            accessKeyId = "AKIAEXAMPLE123",
            secretAccessKey = "SUPERSECRETKEY456",
            keyPrefix = "/backups/v1"
        ).validated()

        assertEquals("https://abc123def456.r2.cloudflarestorage.com", config.resolveBaseUrl())
        assertEquals("backups/v1/", config.keyPrefix)
    }

    @Test
    fun `defaultKeyPrefix separates debug and release`() {
        assertEquals("gymslut-debug/", R2Config.defaultKeyPrefix(isDebug = true))
        assertEquals("gymslut/", R2Config.defaultKeyPrefix(isDebug = false))
    }

    @Test
    fun `toString never exposes accessKeyId or secretAccessKey`() {
        val config = R2Config(
            accountId = "acc123",
            bucketName = "valid-bucket",
            accessKeyId = "MY_ACCESS_KEY_SECRET",
            secretAccessKey = "MY_SUPER_SECRET_VALUE"
        )

        val text = config.toString()
        assertFalse(text.contains("MY_ACCESS_KEY_SECRET"))
        assertFalse(text.contains("MY_SUPER_SECRET_VALUE"))
        assertTrue(text.contains("accessKeyId=***"))
        assertTrue(text.contains("secretAccessKey=***"))
    }

    @Test
    fun `empty prefix stays empty`() {
        assertEquals("", R2Config.normalizeKeyPrefix("   "))
        assertEquals("", R2Config.normalizeKeyPrefix("/"))
    }

    @Test
    fun `prefix with path traversal or control characters is rejected`() {
        assertThrows(CloudBackupException::class.java) {
            R2Config.normalizeKeyPrefix("../secrets")
        }
        assertThrows(CloudBackupException::class.java) {
            R2Config.normalizeKeyPrefix("bad\nprefix")
        }
        assertThrows(CloudBackupException::class.java) {
            R2Config.normalizeKeyPrefix("bad\\prefix")
        }
    }

    @Test
    fun `invalid accountId, bucketName, or empty keys throw INVALID_CONFIG`() {
        val invalidAccount = R2Config("https://bad", "valid-bucket", "ak", "sk")
        assertEquals(
            CloudBackupErrorCategory.INVALID_CONFIG,
            assertThrows(CloudBackupException::class.java) { invalidAccount.validated() }.category
        )

        val invalidBucketShort = R2Config("acc123", "ab", "ak", "sk")
        assertThrows(CloudBackupException::class.java) { invalidBucketShort.validated() }

        val invalidBucketUpper = R2Config("acc123", "MyBucket", "ak", "sk")
        assertThrows(CloudBackupException::class.java) { invalidBucketUpper.validated() }

        val emptyAccess = R2Config("acc123", "valid-bucket", "  ", "sk")
        assertThrows(CloudBackupException::class.java) { emptyAccess.validated() }

        val emptySecret = R2Config("acc123", "valid-bucket", "ak", "")
        assertThrows(CloudBackupException::class.java) { emptySecret.validated() }
    }

    @Test
    fun `customEndpointUrl requires https unless testing flag is enabled`() {
        val httpConfig = R2Config(
            accountId = "",
            bucketName = "valid-bucket",
            accessKeyId = "ak",
            secretAccessKey = "sk",
            customEndpointUrl = "http://127.0.0.1:8080"
        )
        assertThrows(CloudBackupException::class.java) { httpConfig.validated() }

        val testHttpConfig = httpConfig.copy(allowInsecureLocalhostForTesting = true).validated()
        assertEquals("http://127.0.0.1:8080", testHttpConfig.resolveBaseUrl())

        val httpsConfig = httpConfig.copy(customEndpointUrl = "https://custom.r2.example.com/").validated()
        assertEquals("https://custom.r2.example.com", httpsConfig.resolveBaseUrl())
    }

    @Test
    fun `validated normalizes accountId to lowercase and rejects spoofing or extra URI parts in endpoint`() {
        val upperAccount = R2Config(
            accountId = "  ACC123DEF  ",
            bucketName = "valid-bucket",
            accessKeyId = "ak",
            secretAccessKey = "sk"
        ).validated()
        assertEquals("acc123def", upperAccount.accountId)

        val invalidEndpoints = listOf(
            "http://localhost.evil.com:8080",
            "https://user:pass@custom.r2.example.com",
            "https://custom.r2.example.com?foo=bar",
            "https://custom.r2.example.com#frag"
        )
        for (badEndpoint in invalidEndpoints) {
            val badConfig = R2Config(
                accountId = "",
                bucketName = "valid-bucket",
                accessKeyId = "ak",
                secretAccessKey = "sk",
                customEndpointUrl = badEndpoint,
                allowInsecureLocalhostForTesting = true
            )
            assertThrows(CloudBackupException::class.java) { badConfig.validated() }
        }
    }
}

package com.gymslut.app.core.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.net.URL
import java.time.Instant

class AwsSigV4SignerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val signer = AwsSigV4Signer()

    @Test
    fun `sign produces deterministic SigV4 headers for ListObjectsV2`() {
        val url = URL("https://acc123.r2.cloudflarestorage.com/my-bucket?list-type=2&prefix=gymslut%2F")
        val now = Instant.parse("2026-12-06T12:00:00Z")

        val headers1 = signer.sign(
            method = "GET",
            url = url,
            queryParams = mapOf("prefix" to "gymslut/", "list-type" to "2"),
            payloadSha256Hex = AwsSigV4Signer.EMPTY_SHA256,
            accessKeyId = "TESTACCESSKEY",
            secretAccessKey = "TESTSECRETKEY",
            nowUtc = now
        )
        val headers2 = signer.sign(
            method = "GET",
            url = url,
            queryParams = mapOf("list-type" to "2", "prefix" to "gymslut/"),
            payloadSha256Hex = AwsSigV4Signer.EMPTY_SHA256,
            accessKeyId = "TESTACCESSKEY",
            secretAccessKey = "TESTSECRETKEY",
            nowUtc = now
        )

        assertEquals(headers1, headers2)
        assertEquals("20261206T120000Z", headers1["x-amz-date"])
        assertEquals(AwsSigV4Signer.EMPTY_SHA256, headers1["x-amz-content-sha256"])
        assertEquals("acc123.r2.cloudflarestorage.com", headers1["Host"])
        val auth = headers1["Authorization"]!!
        assertTrue(auth.startsWith("AWS4-HMAC-SHA256 Credential=TESTACCESSKEY/20261206/auto/s3/aws4_request, "))
        assertTrue(auth.contains("SignedHeaders=host;x-amz-content-sha256;x-amz-date, Signature="))
        val signatureHex = auth.substringAfter("Signature=")
        assertEquals(64, signatureHex.length)
        assertTrue(signatureHex.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun `uriEncodeRfc3986 and encodePathSegments handle special characters`() {
        assertEquals(
            "a%20b%2B1~2_3-4.zip",
            AwsSigV4Signer.uriEncodeRfc3986("a b+1~2_3-4.zip")
        )
        assertEquals(
            "/my-bucket/gymslut/backup%202026.zip",
            AwsSigV4Signer.encodePathSegments("/my-bucket/gymslut/backup 2026.zip")
        )
        assertEquals("/", AwsSigV4Signer.encodePathSegments("/"))
    }

    @Test
    fun `sha256Hex streaming matches byte array hash`() {
        val file = tempFolder.newFile("sample.zip")
        val content = "gym-slut-backup-payload-1234567890".repeat(500).toByteArray()
        file.writeBytes(content)

        assertEquals(signer.sha256Hex(content), signer.sha256Hex(file))
    }

    @Test
    fun `sign does not double-encode percent-encoded path and normalizes host to lowercase`() {
        val now = Instant.parse("2026-12-06T12:00:00Z")
        val encodedPath = AwsSigV4Signer.encodePathSegments("/my-bucket/meus treinos/série/backup 2026.zip")
        assertEquals("/my-bucket/meus%20treinos/s%C3%A9rie/backup%202026.zip", encodedPath)

        val url = URL("https://ACC123.R2.CLOUDFLARESTORAGE.COM$encodedPath")
        val headersFromUrl = signer.sign(
            method = "PUT",
            url = url,
            payloadSha256Hex = AwsSigV4Signer.EMPTY_SHA256,
            accessKeyId = "TESTACCESSKEY",
            secretAccessKey = "TESTSECRETKEY",
            nowUtc = now
        )
        val headersExplicit = signer.sign(
            method = "PUT",
            url = url,
            payloadSha256Hex = AwsSigV4Signer.EMPTY_SHA256,
            accessKeyId = "TESTACCESSKEY",
            secretAccessKey = "TESTSECRETKEY",
            nowUtc = now,
            canonicalUri = encodedPath
        )

        assertEquals("acc123.r2.cloudflarestorage.com", headersFromUrl["Host"])
        assertEquals(headersExplicit["Authorization"], headersFromUrl["Authorization"])
    }
}

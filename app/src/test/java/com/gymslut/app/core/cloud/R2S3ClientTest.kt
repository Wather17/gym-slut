package com.gymslut.app.core.cloud

import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

class R2S3ClientTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var serverSocket: ServerSocket
    private val executor = Executors.newCachedThreadPool()
    private lateinit var client: R2S3Client
    private lateinit var config: R2Config
    private val storedObjects = ConcurrentHashMap<String, ByteArray>()

    @Volatile
    private var running = true

    @Volatile
    private var forcedStatusCode: Int? = null

    @Volatile
    private var lastMethod: String? = null

    @Volatile
    private var lastAuthHeader: String? = null

    @Volatile
<<<<<<< HEAD
    private var customListResponseProvider: ((String) -> ByteArray)? = null
=======
    private var lastPath: String? = null

    @Volatile
    private var lastAmzDate: String? = null

    @Volatile
    private var lastContentSha256: String? = null
>>>>>>> origin/main

    @Before
    fun setup() {
        storedObjects.clear()
        forcedStatusCode = null
        running = true
        serverSocket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        executor.submit {
            while (running) {
                val socket = runCatching { serverSocket.accept() }.getOrNull() ?: break
                executor.submit { handleConnection(socket) }
            }
        }

        client = R2S3Client()
        config = R2Config(
            accountId = "",
            bucketName = "test-bucket",
            accessKeyId = "AKIA_TEST",
            secretAccessKey = "SUPER_SECRET_SHOULD_NOT_LEAK",
            keyPrefix = "gymslut-debug/",
            customEndpointUrl = "http://127.0.0.1:${serverSocket.localPort}",
            allowInsecureLocalhostForTesting = true
        )
    }

    @After
    fun teardown() {
        running = false
        runCatching { serverSocket.close() }
        executor.shutdownNow()
    }

    private fun handleConnection(socket: Socket) {
        socket.use { s ->
            val input = BufferedInputStream(s.getInputStream())
            val requestLine = readLineAscii(input) ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0]
            val rawTarget = parts[1]
            val path = rawTarget.substringBefore('?')

            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readLineAscii(input) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    val name = line.substring(0, colon).trim().lowercase()
                    val value = line.substring(colon + 1).trim()
                    headers[name] = value
                }
            }

            val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
            val bodyBytes = if (contentLength > 0) {
                readExactly(input, contentLength)
            } else {
                ByteArray(0)
            }

            lastMethod = method
            lastAuthHeader = headers["authorization"]
            lastPath = path
            lastAmzDate = headers["x-amz-date"]
            lastContentSha256 = headers["x-amz-content-sha256"]

            val out = s.getOutputStream()
            val forced = forcedStatusCode
            if (forced != null) {
                writeResponse(out, forced, ByteArray(0))
                return
            }

            val bucketPrefix = "/test-bucket"
            val objectKey = path.removePrefix(bucketPrefix).trimStart('/')

            when (method) {
                "PUT" -> {
                    storedObjects[objectKey] = bodyBytes
                    writeResponse(out, 200, ByteArray(0))
                }

                "GET" -> {
                    if (objectKey.isEmpty()) {
                        val customProvider = customListResponseProvider
                        val xml = if (customProvider != null) {
                            customProvider(rawTarget)
                        } else {
                            val itemsXml = storedObjects.entries.joinToString("\n") { (k, v) ->
                                """
                                <Contents>
                                    <Key>$k</Key>
                                    <LastModified>2026-12-06T12:00:00Z</LastModified>
                                    <Size>${v.size}</Size>
                                    <ETag>"etag-${v.size}"</ETag>
                                </Contents>
                                """.trimIndent()
                            }
                            """
                                <?xml version="1.0" encoding="UTF-8"?>
                                <ListBucketResult xmlns="http://s3.amazonaws.com/doc/2006-03-01/">
                                    <Name>test-bucket</Name>
                                    $itemsXml
                                </ListBucketResult>
                            """.trimIndent().trimStart().toByteArray(Charsets.UTF_8)
                        }
                        writeResponse(out, 200, xml, "application/xml")
                    } else {
                        val bytes = storedObjects[objectKey]
                        if (bytes == null) {
                            writeResponse(out, 404, ByteArray(0))
                        } else {
                            writeResponse(out, 200, bytes, "application/zip")
                        }
                    }
                }

                "DELETE" -> {
                    storedObjects.remove(objectKey)
                    writeResponse(out, 204, ByteArray(0))
                }

                else -> writeResponse(out, 405, ByteArray(0))
            }
        }
    }

    private fun readLineAscii(input: InputStream): String? {
        val baos = ByteArrayOutputStream()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (baos.size() == 0) null else baos.toString("US-ASCII")
            }
            if (b == '\n'.code) {
                val bytes = baos.toByteArray()
                val len = if (prev == '\r'.code && bytes.isNotEmpty()) bytes.size - 1 else bytes.size
                return String(bytes, 0, len, Charsets.US_ASCII)
            }
            baos.write(b)
            prev = b
        }
    }

    private fun readExactly(input: InputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buf, offset, count - offset)
            if (read <= 0) break
            offset += read
        }
        return if (offset == count) buf else buf.copyOf(offset)
    }

    private fun writeResponse(
        out: java.io.OutputStream,
        status: Int,
        body: ByteArray,
        contentType: String? = null
    ) {
        val header = buildString {
            append("HTTP/1.1 ").append(status).append(" OK\r\n")
            append("Content-Length: ").append(body.size).append("\r\n")
            if (contentType != null) {
                append("Content-Type: ").append(contentType).append("\r\n")
            }
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(Charsets.US_ASCII))
        if (body.isNotEmpty()) {
            out.write(body)
        }
        out.flush()
    }

    @Test
    fun `testConnection, upload, list, download and delete work end to end`() = runTest {
        client.testConnection(config)
        assertEquals("GET", lastMethod)
        assertTrue(lastAuthHeader!!.startsWith("AWS4-HMAC-SHA256 Credential=AKIA_TEST/"))

        val uploadFile = tempFolder.newFile("upload.zip")
        val payload = "ZIP-BACKUP-BYTES-12345".toByteArray()
        uploadFile.writeBytes(payload)

        val key = "gymslut-debug/gym-slut-backup-2026-12-06.zip"
        client.uploadObject(config, key, uploadFile)
        assertTrue(storedObjects.containsKey(key))

        val list = client.listObjects(config, "gymslut-debug/")
        assertEquals(1, list.size)
        assertEquals(key, list[0].key)
        assertEquals(payload.size.toLong(), list[0].sizeBytes)

        val downloaded = tempFolder.newFile("downloaded.zip")
        downloaded.delete()
        client.downloadObject(config, key, downloaded)
        assertTrue(downloaded.exists())
        assertEquals(payload.toList(), downloaded.readBytes().toList())

        client.deleteObject(config, key)
        assertFalse(storedObjects.containsKey(key))
    }

    @Test
    fun `http errors map to expected CloudBackupErrorCategory and never leak secretAccessKey`() = runTest {
        val cases = listOf(
            401 to CloudBackupErrorCategory.AUTH,
            403 to CloudBackupErrorCategory.AUTH,
            404 to CloudBackupErrorCategory.NOT_FOUND,
            400 to CloudBackupErrorCategory.INVALID_CONFIG,
            408 to CloudBackupErrorCategory.SERVER,
            429 to CloudBackupErrorCategory.SERVER,
            503 to CloudBackupErrorCategory.SERVER
        )

        for ((status, expectedCategory) in cases) {
            forcedStatusCode = status
            val error = runCatching { client.testConnection(config) }.exceptionOrNull() as CloudBackupException
            assertEquals(expectedCategory, error.category)
            assertEquals(status, error.httpStatusCode)
            assertFalse(error.message.contains("SUPER_SECRET_SHOULD_NOT_LEAK"))
        }
    }

    @Test
    fun `downloadObject cleans up destination file on failure`() = runTest {
        val dest = tempFolder.newFile("partial.zip")
        forcedStatusCode = 404
        val error = runCatching {
            client.downloadObject(config, "gymslut-debug/missing.zip", dest)
        }.exceptionOrNull() as CloudBackupException

        assertEquals(CloudBackupErrorCategory.NOT_FOUND, error.category)
        assertFalse(dest.exists())
    }

    @Test
    fun `unreachable server maps to NETWORK category`() = runTest {
        val deadPort = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        val deadConfig = config.copy(customEndpointUrl = "http://127.0.0.1:$deadPort")
        val error = runCatching { client.testConnection(deadConfig) }.exceptionOrNull() as CloudBackupException
        assertEquals(CloudBackupErrorCategory.NETWORK, error.category)
    }

    @Test
    fun `listObjects paginates across multiple pages and enforces maxPages`() = runTest {
        customListResponseProvider = { rawTarget ->
            if (!rawTarget.contains("continuation-token=")) {
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <ListBucketResult xmlns="http://s3.amazonaws.com/doc/2006-03-01/">
                    <IsTruncated>true</IsTruncated>
                    <NextContinuationToken>page2</NextContinuationToken>
                    <Contents>
                        <Key>gymslut-debug/a.zip</Key>
                        <LastModified>2026-12-01T10:00:00Z</LastModified>
                        <Size>100</Size>
                    </Contents>
                </ListBucketResult>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            } else {
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <ListBucketResult xmlns="http://s3.amazonaws.com/doc/2006-03-01/">
                    <IsTruncated>false</IsTruncated>
                    <Contents>
                        <Key>gymslut-debug/b.zip</Key>
                        <LastModified>2026-12-02T10:00:00Z</LastModified>
                        <Size>200</Size>
                    </Contents>
                </ListBucketResult>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            }
        }

        val items = client.listObjects(config, "gymslut-debug/")
        assertEquals(2, items.size)
        assertEquals("gymslut-debug/b.zip", items[0].key)
        assertEquals("gymslut-debug/a.zip", items[1].key)

        val maxPagesError = runCatching {
            client.listObjects(config, "gymslut-debug/", maxPages = 1)
        }.exceptionOrNull() as CloudBackupException
        assertEquals(CloudBackupErrorCategory.SERVER, maxPagesError.category)
    }

    @Test
    fun `downloadObject aborts and deletes partial file when exceeding maxBytes`() = runTest {
        val key = "gymslut-debug/oversized.zip"
        storedObjects[key] = ByteArray(1024) { 1 }
        val dest = tempFolder.newFile("oversized.zip")

        val error = runCatching {
            client.downloadObject(config, key, dest, maxBytes = 256L)
        }.exceptionOrNull() as CloudBackupException

        assertEquals(CloudBackupErrorCategory.SERVER, error.category)
        assertFalse(dest.exists())
    }

    @Test
    fun `PUT, GET and DELETE with spaces and accents match single-encoded SigV4 signature on wire`() = runTest {
        val uploadFile = tempFolder.newFile("accent.zip")
        val payload = "ACCENT-PAYLOAD-123".toByteArray()
        uploadFile.writeBytes(payload)

        val key = "meus treinos/série/backup 2026.zip"
        val expectedPath = "/test-bucket/meus%20treinos/s%C3%A9rie/backup%202026.zip"
        val signer = AwsSigV4Signer()
        val amzDateFormatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)

        fun assertWireSignatureMatches(method: String) {
            assertEquals(expectedPath, lastPath)
            val instant = Instant.from(amzDateFormatter.parse(lastAmzDate!!))
            val expectedHeaders = signer.sign(
                method = method,
                url = URL("${config.resolveBaseUrl()}$expectedPath"),
                payloadSha256Hex = lastContentSha256!!,
                accessKeyId = config.accessKeyId,
                secretAccessKey = config.secretAccessKey,
                nowUtc = instant,
                canonicalUri = expectedPath
            )
            assertEquals(expectedHeaders["Authorization"], lastAuthHeader)
        }

        client.uploadObject(config, key, uploadFile)
        assertWireSignatureMatches("PUT")

        val downloaded = tempFolder.newFile("accent-out.zip")
        downloaded.delete()
        client.downloadObject(config, key, downloaded)
        assertWireSignatureMatches("GET")
        assertEquals(payload.toList(), downloaded.readBytes().toList())

        client.deleteObject(config, key)
        assertWireSignatureMatches("DELETE")
    }
}

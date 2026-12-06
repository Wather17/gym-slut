package com.gymslut.app.core.cloud

import java.io.File
import java.io.FileInputStream
import java.net.URL
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AwsSigV4Signer @Inject constructor() {

    fun sign(
        method: String,
        url: URL,
        queryParams: Map<String, String> = emptyMap(),
        payloadSha256Hex: String = EMPTY_SHA256,
        accessKeyId: String,
        secretAccessKey: String,
        nowUtc: Instant = Instant.now(),
        canonicalUri: String? = null
    ): Map<String, String> {
        val amzDate = AMZ_DATE_FORMATTER.format(nowUtc)
        val dateStamp = DATE_STAMP_FORMATTER.format(nowUtc)
        val hostHeader = resolveHostHeader(url)

        val resolvedCanonicalUri = canonicalUri ?: url.path.ifEmpty { "/" }
        val canonicalQueryString = buildCanonicalQueryString(queryParams)
        val canonicalHeaders = buildString {
            append("host:").append(hostHeader).append('\n')
            append("x-amz-content-sha256:").append(payloadSha256Hex).append('\n')
            append("x-amz-date:").append(amzDate).append('\n')
        }
        val signedHeaders = "host;x-amz-content-sha256;x-amz-date"

        val canonicalRequest = buildString {
            append(method.uppercase(Locale.US)).append('\n')
            append(resolvedCanonicalUri).append('\n')
            append(canonicalQueryString).append('\n')
            append(canonicalHeaders).append('\n')
            append(signedHeaders).append('\n')
            append(payloadSha256Hex)
        }

        val credentialScope = "$dateStamp/$REGION/$SERVICE/$TERMINATOR"
        val canonicalRequestHash = sha256Hex(canonicalRequest.toByteArray(Charsets.UTF_8))
        val stringToSign = buildString {
            append(ALGORITHM).append('\n')
            append(amzDate).append('\n')
            append(credentialScope).append('\n')
            append(canonicalRequestHash)
        }

        val signingKey = deriveSigningKey(secretAccessKey, dateStamp, REGION, SERVICE)
        val signature = hmacSha256(signingKey, stringToSign.toByteArray(Charsets.UTF_8)).toHex()

        val authorization = "$ALGORITHM Credential=$accessKeyId/$credentialScope, " +
            "SignedHeaders=$signedHeaders, Signature=$signature"

        return linkedMapOf(
            "Host" to hostHeader,
            "x-amz-date" to amzDate,
            "x-amz-content-sha256" to payloadSha256Hex,
            "Authorization" to authorization
        )
    }

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHex()
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(bytes).toHex()
    }

    private fun deriveSigningKey(
        secretAccessKey: String,
        dateStamp: String,
        region: String,
        service: String
    ): ByteArray {
        val kSecret = ("AWS4$secretAccessKey").toByteArray(Charsets.UTF_8)
        val kDate = hmacSha256(kSecret, dateStamp.toByteArray(Charsets.UTF_8))
        val kRegion = hmacSha256(kDate, region.toByteArray(Charsets.UTF_8))
        val kService = hmacSha256(kRegion, service.toByteArray(Charsets.UTF_8))
        return hmacSha256(kService, TERMINATOR.toByteArray(Charsets.UTF_8))
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    private fun resolveHostHeader(url: URL): String {
        val host = url.host.lowercase(Locale.US)
        val port = url.port
        return if (port != -1 && port != url.defaultPort) {
            "$host:$port"
        } else {
            host
        }
    }

    companion object {
        const val ALGORITHM = "AWS4-HMAC-SHA256"
        const val REGION = "auto"
        const val SERVICE = "s3"
        const val TERMINATOR = "aws4_request"
        const val EMPTY_SHA256 = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
        private const val STREAM_BUFFER_SIZE = 8192

        private val AMZ_DATE_FORMATTER = DateTimeFormatter
            .ofPattern("yyyyMMdd'T'HHmmss'Z'")
            .withZone(ZoneOffset.UTC)
        private val DATE_STAMP_FORMATTER = DateTimeFormatter
            .ofPattern("yyyyMMdd")
            .withZone(ZoneOffset.UTC)

        fun buildCanonicalQueryString(queryParams: Map<String, String>): String {
            if (queryParams.isEmpty()) return ""
            return queryParams.entries
                .map { (k, v) -> uriEncodeRfc3986(k) to uriEncodeRfc3986(v) }
                .sortedWith(compareBy({ it.first }, { it.second }))
                .joinToString("&") { (k, v) -> "$k=$v" }
        }

        fun encodePathSegments(path: String): String {
            if (path == "/" || path.isEmpty()) return "/"
            val trailingSlash = path.endsWith('/')
            val segments = path.trimStart('/').split('/')
            val encoded = segments.joinToString("/") { segment ->
                if (segment.isEmpty()) "" else uriEncodeRfc3986(segment)
            }
            val prefixed = "/$encoded"
            return if (trailingSlash && !prefixed.endsWith('/')) "$prefixed/" else prefixed
        }

        fun uriEncodeRfc3986(value: String): String {
            val bytes = value.toByteArray(Charsets.UTF_8)
            val sb = StringBuilder(bytes.size)
            for (b in bytes) {
                val c = b.toInt() and 0xFF
                val isUnreserved = (c in 'A'.code..'Z'.code) ||
                    (c in 'a'.code..'z'.code) ||
                    (c in '0'.code..'9'.code) ||
                    c == '-'.code ||
                    c == '_'.code ||
                    c == '.'.code ||
                    c == '~'.code
                if (isUnreserved) {
                    sb.append(c.toChar())
                } else {
                    sb.append('%')
                    sb.append(HEX_CHARS[(c ushr 4) and 0x0F])
                    sb.append(HEX_CHARS[c and 0x0F])
                }
            }
            return sb.toString()
        }

        private val HEX_CHARS = "0123456789ABCDEF".toCharArray()

        private fun ByteArray.toHex(): String {
            val result = StringBuilder(size * 2)
            for (byte in this) {
                val v = byte.toInt() and 0xFF
                result.append(HEX_CHARS[(v ushr 4) and 0x0F].lowercaseChar())
                result.append(HEX_CHARS[v and 0x0F].lowercaseChar())
            }
            return result.toString()
        }
    }
}

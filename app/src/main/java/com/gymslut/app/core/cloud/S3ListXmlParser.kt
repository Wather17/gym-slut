package com.gymslut.app.core.cloud

import org.w3c.dom.Element
import org.xml.sax.SAXException
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

data class RemoteBackupObject(
    val key: String,
    val lastModifiedEpochMs: Long,
    val sizeBytes: Long,
    val eTag: String? = null
)

data class S3ListPage(
    val items: List<RemoteBackupObject>,
    val isTruncated: Boolean = false,
    val nextContinuationToken: String? = null
)

@Singleton
class S3ListXmlParser @Inject constructor() {

    fun parse(inputStream: InputStream): List<RemoteBackupObject> = parsePage(inputStream).items

    fun parsePage(inputStream: InputStream, maxBytes: Long = MAX_LIST_XML_BYTES): S3ListPage {
        val bytes = readBoundedBytes(inputStream, maxBytes)
        val preview = bytes.toString(Charsets.UTF_8)
        if (FORBIDDEN_DTD_REGEX.containsMatchIn(preview)) {
            throw CloudBackupException(
                category = CloudBackupErrorCategory.SERVER,
                message = "Payload XML inválido: DTD e entidades externas não são permitidas."
            )
        }

        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
            isXIncludeAware = false
            runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        val builder = factory.newDocumentBuilder().apply {
            setEntityResolver { _, _ ->
                throw SAXException("Entidades externas não são permitidas.")
            }
        }
        val document = builder.parse(ByteArrayInputStream(bytes))
        val root = document.documentElement
        val isTruncated = root?.childText("IsTruncated")?.equals("true", ignoreCase = true) == true
        val nextToken = root?.childText("NextContinuationToken")
        val contentsNodes = document.getElementsByTagNameNS("*", "Contents")

        val items = mutableListOf<RemoteBackupObject>()
        for (i in 0 until contentsNodes.length) {
            val element = contentsNodes.item(i) as? Element ?: continue
            val key = element.childText("Key")
            if (key.isNullOrBlank()) continue
            val lastModified = element.childText("LastModified")?.let(::parseIsoInstant) ?: 0L
            val size = element.childText("Size")?.toLongOrNull() ?: 0L
            val eTag = element.childText("ETag")?.trim('"')?.takeIf { it.isNotEmpty() }
            items.add(
                RemoteBackupObject(
                    key = key,
                    lastModifiedEpochMs = lastModified,
                    sizeBytes = size,
                    eTag = eTag
                )
            )
        }

        val sorted = items.sortedWith(
            compareByDescending<RemoteBackupObject> { it.lastModifiedEpochMs }
                .thenByDescending { it.key }
        )
        return S3ListPage(
            items = sorted,
            isTruncated = isTruncated,
            nextContinuationToken = nextToken
        )
    }

    private fun readBoundedBytes(inputStream: InputStream, maxBytes: Long): ByteArray {
        val buffer = ByteArray(8192)
        val output = ByteArrayOutputStream()
        var total = 0L
        while (true) {
            val read = inputStream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw CloudBackupException(
                    category = CloudBackupErrorCategory.SERVER,
                    message = "Resposta XML de listagem excedeu o limite máximo de $maxBytes bytes."
                )
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun Element.childText(localName: String): String? {
        val nsNodes = getElementsByTagNameNS("*", localName)
        val node = if (nsNodes.length > 0) {
            nsNodes.item(0)
        } else {
            val plainNodes = getElementsByTagName(localName)
            if (plainNodes.length > 0) plainNodes.item(0) else null
        }
        return node?.textContent?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun parseIsoInstant(raw: String): Long {
        return runCatching { Instant.parse(raw).toEpochMilli() }.getOrDefault(0L)
    }

    companion object {
        const val MAX_LIST_XML_BYTES = 5L * 1024 * 1024
        private val FORBIDDEN_DTD_REGEX = Regex("<!(DOCTYPE|ENTITY)\\b", RegexOption.IGNORE_CASE)
    }
}

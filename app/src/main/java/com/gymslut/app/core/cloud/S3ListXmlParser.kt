package com.gymslut.app.core.cloud

import org.w3c.dom.Element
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

@Singleton
class S3ListXmlParser @Inject constructor() {

    fun parse(inputStream: InputStream): List<RemoteBackupObject> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        val document = factory.newDocumentBuilder().parse(inputStream)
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

        return items.sortedWith(
            compareByDescending<RemoteBackupObject> { it.lastModifiedEpochMs }
                .thenByDescending { it.key }
        )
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
}

package com.gymslut.app.core.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class S3ListXmlParserTest {

    private val parser = S3ListXmlParser()

    @Test
    fun `parse returns empty list for empty ListBucketResult`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <ListBucketResult xmlns="http://s3.amazonaws.com/doc/2006-03-01/">
                <Name>my-bucket</Name>
                <Prefix>gymslut/</Prefix>
                <KeyCount>0</KeyCount>
                <IsTruncated>false</IsTruncated>
            </ListBucketResult>
        """.trimIndent()

        val result = parser.parse(xml.byteInputStream())
        assertTrue(result.isEmpty())
    }

    @Test
    fun `parse extracts items with namespace and sorts newest first`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <ListBucketResult xmlns="http://s3.amazonaws.com/doc/2006-03-01/">
                <Name>my-bucket</Name>
                <Contents>
                    <Key>gymslut/gym-slut-backup-2026-12-01-100000.zip</Key>
                    <LastModified>2026-12-01T10:00:00.000Z</LastModified>
                    <ETag>"abc123"</ETag>
                    <Size>1024</Size>
                </Contents>
                <Contents>
                    <Key>gymslut/gym-slut-backup-2026-12-05-183000.zip</Key>
                    <LastModified>2026-12-05T18:30:00.000Z</LastModified>
                    <ETag>"def456"</ETag>
                    <Size>2048</Size>
                </Contents>
            </ListBucketResult>
        """.trimIndent()

        val result = parser.parse(xml.byteInputStream())
        assertEquals(2, result.size)
        assertEquals("gymslut/gym-slut-backup-2026-12-05-183000.zip", result[0].key)
        assertEquals(2048L, result[0].sizeBytes)
        assertEquals("def456", result[0].eTag)
        assertEquals("gymslut/gym-slut-backup-2026-12-01-100000.zip", result[1].key)
        assertEquals(1024L, result[1].sizeBytes)
        assertEquals("abc123", result[1].eTag)
    }

    @Test
    fun `parse handles single item without XML namespace`() {
        val xml = """
            <ListBucketResult>
                <Contents>
                    <Key>gymslut/single.zip</Key>
                    <LastModified>2026-12-06T09:15:00Z</LastModified>
                    <Size>512</Size>
                </Contents>
            </ListBucketResult>
        """.trimIndent()

        val result = parser.parse(xml.byteInputStream())
        assertEquals(1, result.size)
        assertEquals("gymslut/single.zip", result[0].key)
        assertEquals(512L, result[0].sizeBytes)
    }

    @Test
    fun `parsePage extracts IsTruncated and NextContinuationToken`() {
        val xml = """
            <ListBucketResult xmlns="http://s3.amazonaws.com/doc/2006-03-01/">
                <IsTruncated>true</IsTruncated>
                <NextContinuationToken>token-page-2</NextContinuationToken>
                <Contents>
                    <Key>gymslut/a.zip</Key>
                    <LastModified>2026-12-06T09:15:00Z</LastModified>
                    <Size>100</Size>
                </Contents>
            </ListBucketResult>
        """.trimIndent()

        val page = parser.parsePage(xml.byteInputStream())
        assertTrue(page.isTruncated)
        assertEquals("token-page-2", page.nextContinuationToken)
        assertEquals(1, page.items.size)
    }

    @Test
    fun `parsePage rejects DTD and external entities`() {
        val xxe = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
            <ListBucketResult><Contents><Key>&xxe;</Key></Contents></ListBucketResult>
        """.trimIndent()

        assertThrows(CloudBackupException::class.java) {
            parser.parsePage(xxe.byteInputStream())
        }
    }

    @Test
    fun `parsePage rejects XML payload exceeding maxBytes`() {
        val xml = "<ListBucketResult><Contents><Key>a.zip</Key></Contents></ListBucketResult>"
        assertThrows(CloudBackupException::class.java) {
            parser.parsePage(xml.byteInputStream(), maxBytes = 16L)
        }
    }
}

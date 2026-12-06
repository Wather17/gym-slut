package com.gymslut.app.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeLinkHelperTest {

    @Test
    fun normalizeAndValidateUrl_blankOrNullReturnsNullSuccess() {
        assertNull(YouTubeLinkHelper.normalizeAndValidateUrl(null).getOrThrow())
        assertNull(YouTubeLinkHelper.normalizeAndValidateUrl("").getOrThrow())
        assertNull(YouTubeLinkHelper.normalizeAndValidateUrl("   ").getOrThrow())
    }

    @Test
    fun normalizeAndValidateUrl_acceptsOfficialDomainsAndNormalizesHttpToHttps() {
        val cases = listOf(
            "http://youtu.be/dQw4w9WgXcQ" to "https://youtu.be/dQw4w9WgXcQ",
            "https://youtu.be/dQw4w9WgXcQ?t=15" to "https://youtu.be/dQw4w9WgXcQ?t=15",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ" to "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "http://youtube.com/watch?v=dQw4w9WgXcQ" to "https://youtube.com/watch?v=dQw4w9WgXcQ",
            "https://m.youtube.com/watch?v=dQw4w9WgXcQ&t=30" to "https://m.youtube.com/watch?v=dQw4w9WgXcQ&t=30",
            "https://www.youtube.com/shorts/abc123XYZ" to "https://www.youtube.com/shorts/abc123XYZ",
            "https://www.youtube.com/live/live123" to "https://www.youtube.com/live/live123",
            "https://www.youtube-nocookie.com/embed/emb123" to "https://www.youtube-nocookie.com/embed/emb123".replace("www.youtube-nocookie.com", "www.youtube-nocookie.com")
        )
        cases.dropLast(1).forEach { (input, expected) ->
            assertEquals(expected, YouTubeLinkHelper.normalizeAndValidateUrl(input).getOrThrow())
        }
        assertEquals(
            "https://youtube-nocookie.com/embed/emb123",
            YouTubeLinkHelper.normalizeAndValidateUrl("http://youtube-nocookie.com/embed/emb123").getOrThrow()
        )
    }

    @Test
    fun normalizeAndValidateUrl_rejectsInvalidDomainsSchemesAndPaths() {
        val invalidUrls = listOf(
            "https://vimeo.com/123456",
            "https://evil.com/watch?v=123",
            "https://www.youtube.com/watch",
            "https://www.youtube.com/watch?v=",
            "https://www.youtube.com/shorts/",
            "https://youtu.be/",
            "javascript:alert(1)",
            "file:///etc/passwd",
            "intent://youtube.com/watch?v=123",
            "content://media/external/video/1",
            "not a url"
        )
        invalidUrls.forEach { raw ->
            val result = YouTubeLinkHelper.normalizeAndValidateUrl(raw)
            assertTrue("Deveria rejeitar: $raw", result.isFailure)
            assertEquals(
                YouTubeLinkHelper.INVALID_YOUTUBE_URL_MESSAGE,
                result.exceptionOrNull()?.message
            )
        }
    }

    @Test
    fun buildSearchUrl_encodesPtBrQuery() {
        val url = YouTubeLinkHelper.buildSearchUrl("Supino Reto")
        assertTrue(url.startsWith("https://www.youtube.com/results?search_query="))
        assertTrue(url.contains("Supino"))
        assertTrue(url.contains("como"))
    }
}

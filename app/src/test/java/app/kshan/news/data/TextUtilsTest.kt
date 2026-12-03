package app.kshan.news.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextUtilsTest {

    @Test
    fun cleanHtml_removesTagsAndEntities() {
        val raw = "<p>Sensex rises <b>300</b> points &amp; Nifty&nbsp;gains</p><img src=\"x.jpg\"/>"
        assertEquals("Sensex rises 300 points & Nifty gains", TextUtils.cleanHtml(raw))
    }

    @Test
    fun cleanHtml_decodesDoubleEscapedAndNumeric() {
        assertEquals("Rock & roll — ₹500", TextUtils.cleanHtml("Rock &amp;amp; roll &#8212; &#x20B9;500"))
    }

    @Test
    fun summarize_keepsShortTextAsIs() {
        val text = "A short story about the monsoon."
        assertEquals(text, TextUtils.summarize(text))
    }

    @Test
    fun summarize_capsLongTextNearSixtyWords() {
        val sentence = "The quick brown fox jumps over the lazy dog near the river bank. "
        val long = sentence.repeat(10)
        val summary = TextUtils.summarize(long)
        val words = TextUtils.wordCount(summary)
        assertTrue("got $words words", words in 36..60)
        assertTrue(summary.endsWith("."))
    }

    @Test
    fun summarize_addsEllipsisWhenNoSentenceBreak() {
        val long = (1..100).joinToString(" ") { "word$it" }
        val summary = TextUtils.summarize(long)
        assertEquals(60, TextUtils.wordCount(summary))
        assertTrue(summary.endsWith("…"))
    }

    @Test
    fun parseDate_handlesCommonFeedFormats() {
        val expected = 1764748800000L // 2025-12-03T08:00:00Z
        assertEquals(expected, TextUtils.parseDate("Wed, 03 Dec 2025 08:00:00 GMT"))
        assertEquals(expected, TextUtils.parseDate("Wed, 03 Dec 2025 13:30:00 +0530"))
        assertEquals(expected, TextUtils.parseDate("Wed, 3 Dec 2025 13:30:00 IST"))
        assertEquals(expected, TextUtils.parseDate("2025-12-03T13:30:00+05:30"))
        assertEquals(0L, TextUtils.parseDate("not a date"))
    }

    @Test
    fun timeAgo_formats() {
        val now = 10_000_000_000L
        assertEquals("5m ago", TextUtils.timeAgo(now - 5 * 60_000, now))
        assertEquals("3h ago", TextUtils.timeAgo(now - 3 * 3_600_000, now))
        assertEquals("2d ago", TextUtils.timeAgo(now - 2 * 86_400_000L, now))
    }

    @Test
    fun parseOpenGraph_readsImageAndDescription() {
        val html = """
            <html><head>
            <meta property="og:description" content="Rains lash Pune &amp; nearby areas">
            <meta content="https://img.example.com/a.jpg" property="og:image" />
            </head></html>
        """.trimIndent()
        val (image, desc) = TextUtils.parseOpenGraph(html)
        assertEquals("https://img.example.com/a.jpg", image)
        assertEquals("Rains lash Pune & nearby areas", desc)
    }

    @Test
    fun dedupeKey_keepsMarathiTitlesDistinct() {
        val a = TextUtils.dedupeKey("\u092A\u0941\u0923\u0947 \u092E\u0947\u091F\u094D\u0930\u094B")
        val b = TextUtils.dedupeKey("\u092E\u0941\u0902\u092C\u0908 \u0932\u094B\u0915\u0932")
        assertTrue(a.isNotEmpty())
        assertTrue(a != b)
        assertEquals(TextUtils.dedupeKey("Pune Metro!"), TextUtils.dedupeKey("pune metro"))
    }

    @Test
    fun summarize_cutsAtDevanagariFullStop() {
        val sentence = (1..12).joinToString(" ") { "\u0936\u092C\u094D\u0926$it" } + "\u0964 "
        val summary = TextUtils.summarize(sentence.repeat(8))
        assertTrue(summary.endsWith("\u0964"))
        assertTrue(TextUtils.wordCount(summary) <= 60)
    }

    @Test
    fun cleanTitleAndSummary_handleAggregatorFeeds() {
        val title = TextUtils.cleanTitle("Oil prices rise on supply worries - Reuters", "Reuters")
        assertEquals("Oil prices rise on supply worries", title)
        assertEquals("", TextUtils.cleanSummary(title, "Oil prices rise on supply worries Reuters", "Reuters"))
        val real = "Brent crude rose 2% on Wednesday as traders weighed fresh supply cuts."
        assertEquals(real, TextUtils.cleanSummary(title, real, "Reuters"))
    }

    @Test
    fun safeWebUrl_allowsOnlyPlainWebAddresses() {
        assertEquals("https://example.com/a", TextUtils.safeWebUrl(" https://example.com/a "))
        assertEquals("http://example.com/a", TextUtils.safeWebUrl("http://example.com/a"))
        assertEquals("https://example.com/a.jpg", TextUtils.safeWebUrl("http://example.com/a.jpg", upgradeToHttps = true))
        assertEquals("https://example.com/a%20b.jpg", TextUtils.safeWebUrl("https://example.com/a b.jpg"))
        for (bad in listOf(
            "javascript:alert(1)",
            "intent://scan/#Intent;scheme=zxing;end",
            "file:///data/data/app.kshan.news/files/feeds/top.json",
            "content://contacts/people",
            "https://user:pass@example.com/",
            "https://localhost/x",
            "https://192.168.1.1/admin",
            "https://[::1]/x",
            "https://printer.local/",
            "https://intranet/",
            "",
            null,
        )) {
            assertEquals("should reject $bad", null, TextUtils.safeWebUrl(bad))
        }
    }

    @Test
    fun parseOpenGraph_rejectsNonWebImages() {
        val html = """<meta property="og:image" content="file:///sdcard/x.png">"""
        assertEquals(null, TextUtils.parseOpenGraph(html).first)
    }
}

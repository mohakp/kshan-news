package app.kshan.news.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.kxml2.io.KXmlParser

class RssParserTest {

    private val parser = RssParser { KXmlParser() }

    @Test
    fun parsesRss2WithMediaContent() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
              <channel>
                <title>Channel title, not a story</title>
                <item>
                  <title><![CDATA[Metro line opens in Pune]]></title>
                  <link>https://example.com/pune-metro</link>
                  <description><![CDATA[<p>The new line connects Hinjawadi to Shivajinagar and is expected to carry thousands of commuters every day.</p>]]></description>
                  <pubDate>Wed, 03 Dec 2025 08:00:00 GMT</pubDate>
                  <media:content url="https://img.example.com/metro.jpg" medium="image" />
                </item>
                <item>
                  <title>Second story</title>
                  <link>https://example.com/second</link>
                  <description>Short.</description>
                  <enclosure url="https://img.example.com/second.jpg" type="image/jpeg" length="1" />
                </item>
              </channel>
            </rss>
        """.trimIndent()
        val items = parser.parse(xml.byteInputStream())
        assertEquals(2, items.size)
        val first = items[0]
        assertEquals("Metro line opens in Pune", first.title)
        assertEquals("https://example.com/pune-metro", first.link)
        assertEquals("https://img.example.com/metro.jpg", first.imageUrl)
        assertEquals(1764748800000L, first.publishedAt)
        assertEquals(
            "The new line connects Hinjawadi to Shivajinagar and is expected to carry thousands of commuters every day.",
            first.description
        )
        assertEquals("https://img.example.com/second.jpg", items[1].imageUrl)
    }

    @Test
    fun parsesAtom() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <title>Feed</title>
              <entry>
                <title>Atom story</title>
                <link rel="alternate" href="https://example.com/atom-story"/>
                <link rel="enclosure" href="https://example.com/audio.mp3"/>
                <updated>2025-12-03T13:30:00+05:30</updated>
                <summary type="html">&lt;p&gt;Summary with &lt;img src="https://img.example.com/atom.png"&gt; a picture.&lt;/p&gt;</summary>
              </entry>
            </feed>
        """.trimIndent()
        val items = parser.parse(xml.byteInputStream())
        assertEquals(1, items.size)
        assertEquals("https://example.com/atom-story", items[0].link)
        assertEquals("https://img.example.com/atom.png", items[0].imageUrl)
        assertEquals(1764748800000L, items[0].publishedAt)
        assertEquals("Summary with a picture.", items[0].description)
    }

    @Test
    fun skipsItemsWithoutLinkAndHandlesNoImage() {
        val xml = """
            <rss version="2.0"><channel>
              <item><title>No link</title></item>
              <item><title>Has link</title><guid>https://example.com/g</guid></item>
            </channel></rss>
        """.trimIndent()
        val items = parser.parse(xml.byteInputStream())
        assertEquals(1, items.size)
        assertEquals("https://example.com/g", items[0].link)
        assertNull(items[0].imageUrl)
    }

    @Test
    fun dropsItemsWithUnsafeLinksAndImages() {
        val xml = """
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/"><channel>
              <item><title>Bad link</title><link>javascript:alert(1)</link></item>
              <item>
                <title>Bad image</title><link>https://example.com/ok</link>
                <media:content url="file:///sdcard/secret.png" medium="image"/>
              </item>
              <item>
                <title>Plain http image</title><link>https://example.com/ok2</link>
                <enclosure url="http://img.example.com/p.jpg" type="image/jpeg"/>
              </item>
            </channel></rss>
        """.trimIndent()
        val items = parser.parse(xml.byteInputStream())
        assertEquals(listOf("Bad image", "Plain http image"), items.map { it.title })
        assertNull(items[0].imageUrl)
        assertEquals("https://img.example.com/p.jpg", items[1].imageUrl)
    }

    @Test
    fun stopsAtMaxItems() {
        val many = (1..200).joinToString("") { "<item><title>T$it</title><link>https://example.com/$it</link></item>" }
        val items = RssParser(maxItems = 80) { KXmlParser() }.parse("<rss><channel>$many</channel></rss>".byteInputStream())
        assertEquals(80, items.size)
    }

    @Test
    fun readsGoogleNewsPublisher() {
        val xml = """
            <rss version="2.0"><channel><item>
              <title>Water cut in parts of Pune on Thursday - Pune Mirror</title>
              <link>https://news.google.com/rss/articles/abc123</link>
              <description>Water cut in parts of Pune on Thursday Pune Mirror</description>
              <source url="https://punemirror.com">Pune Mirror</source>
            </item></channel></rss>
        """.trimIndent()
        val item = parser.parse(xml.byteInputStream()).single()
        assertEquals("Pune Mirror", item.sourceName)
        assertEquals("Water cut in parts of Pune on Thursday", TextUtils.cleanTitle(item.title, item.sourceName!!))
        assertNull(parser.parse(xml.replace(Regex("<source.*</source>"), "").byteInputStream()).single().sourceName)
    }
}

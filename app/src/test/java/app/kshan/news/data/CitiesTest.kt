package app.kshan.news.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CitiesTest {

    @Test
    fun hinjawadiIsPune() {
        assertEquals("Pune", Cities.nearest(18.5913, 73.7389)?.name)
    }

    @Test
    fun suburbsMapToTheirCity() {
        assertEquals("Mumbai", Cities.nearest(19.2183, 72.9781)?.name) // Thane
        assertEquals("Pune", Cities.nearest(18.6298, 73.7997)?.name) // Pimpri-Chinchwad
        assertEquals("Bengaluru", Cities.nearest(12.8452, 77.6602)?.name) // Electronic City
    }

    @Test
    fun farFromAnyCityIsNull() {
        assertNull(Cities.nearest(0.0, 0.0))
        assertNull(Cities.nearest(Double.NaN, 73.0))
    }

    @Test
    fun distanceIsRoughlyRight() {
        val km = Cities.distanceKm(18.5204, 73.8567, 19.0760, 72.8777) // Pune to Mumbai
        assertTrue("got $km", km in 115.0..125.0)
    }

    @Test
    fun cityFeedsAreSafeAndUnique() {
        val urls = Cities.all.flatMap { it.localFeeds() }.map { it.url }
        urls.forEach { assertEquals(it, TextUtils.safeWebUrl(it)) }
        assertEquals(urls.size, urls.toSet().size)
        assertEquals(Cities.all.size, Cities.all.map { it.key }.toSet().size)
    }

    @Test
    fun googleNewsSearchQuotesTheName() {
        assertEquals(
            "https://news.google.com/rss/search?q=%22Chhatrapati+Sambhajinagar%22+when:1d&hl=en-IN&gl=IN&ceid=IN:en",
            Cities.googleNewsSearch("Chhatrapati Sambhajinagar"),
        )
    }

    @Test
    fun feedSetsDependOnCity() {
        val pune = Cities.byName("pune")!!
        assertEquals(emptyList<Feed>(), Category.LOCAL.feedSet(null).feeds)
        assertEquals("local-pune", Category.LOCAL.feedSet(pune).key)
        val top = Category.TOP.feedSet(pune)
        assertEquals("top-pune", top.key)
        assertEquals(Category.TOP.feeds.size + 2, top.feeds.size)
        assertTrue(top.feeds.none { it.source == "TV9 Marathi" })
        assertEquals("top", Category.TOP.feedSet(null).key)
        assertEquals(Category.MARATHI.feeds, Category.MARATHI.feedSet(pune).feeds)
    }
}

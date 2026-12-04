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
        assertTrue(top.feeds.none { it.source in MARATHI_SOURCES })
        assertEquals("top", Category.TOP.feedSet(null).key)
        assertEquals(Category.MARATHI.feeds, Category.MARATHI.feedSet(pune).feeds)
    }

    @Test
    fun anySuburbGetsItsOwnNewsAndTheCityPapers() {
        val place = Cities.forPlace("Hinjawadi", "Pune", 18.5913, 73.7389)!!
        assertEquals("Hinjawadi", place.name)
        assertEquals("Pune", place.area)
        val pune = Cities.byName("Pune")!!
        assertTrue(place.localFeeds().containsAll(pune.feeds))
        val searches = place.localFeeds().filter { it.source == "Google News" }.map { it.url }
        assertEquals(listOf(Cities.googleNewsSearch("Hinjawadi"), Cities.googleNewsSearch("Pune")), searches)
        assertTrue(place.key.startsWith("hinjawadi-"))
    }

    @Test
    fun smallTownGetsItsDistrictPapers() {
        val place = Cities.forPlace("Ambejogai", "Beed", 18.7302, 76.3866)!!
        assertEquals("Ambejogai", place.name)
        assertEquals(Cities.byName("Beed")!!.feeds, place.feeds)
        assertEquals(place.feeds.size + 2, place.localFeeds().size) // plus Ambejogai and Beed searches
    }

    @Test
    fun smallTownFarFromListedCities() {
        val place = Cities.forPlace("Sironcha", "Gadchiroli", 18.8500, 79.9633)!!
        assertEquals(emptyList<Feed>(), place.feeds)
        assertEquals(2, place.localFeeds().size) // Sironcha and Gadchiroli searches
    }

    @Test
    fun listedCityByNameKeepsItsFeeds() {
        assertEquals(Cities.byName("Mumbai"), Cities.forPlace("Mumbai", "Mumbai Suburban", 19.07, 72.87))
        assertEquals("pune", Cities.forPlace("Pune", "Pune", 18.52, 73.85)!!.key)
    }

    @Test
    fun noNameFallsBackToNearestCity() {
        assertEquals("Pune", Cities.forPlace(null, " ", 18.5913, 73.7389)?.name)
        assertNull(Cities.forPlace(null, null, 0.0, 0.0))
    }

    @Test
    fun typedPlaces() {
        assertEquals(Cities.byName("Nagpur"), Cities.forTyped("  nagpur "))
        assertEquals("Lonavala", Cities.forTyped("Lonavala")!!.name)
        assertEquals(1, Cities.forTyped("Lonavala")!!.localFeeds().size)
        assertNull(Cities.forTyped("   "))
        assertEquals("abc", Cities.forTyped("<abc>\"")!!.name)
        val marathi = Cities.forTyped("\u092C\u0940\u0921")!! // बीड
        assertTrue(marathi.key.matches(Regex("[a-z0-9-]+")))
    }
}

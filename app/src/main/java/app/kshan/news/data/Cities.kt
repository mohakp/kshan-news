package app.kshan.news.data

import java.net.URLEncoder
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A city the app has local news for. [feeds] are publishers' own city feeds; every city
 * also gets a Google News search for its name, so smaller cities still have stories.
 */
data class City(
    val name: String,
    val lat: Double,
    val lon: Double,
    val feeds: List<Feed> = emptyList(),
) {
    val key: String get() = name.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-')

    /** Everything for the city's own tab. */
    fun localFeeds(): List<Feed> = feeds + Feed("Google News", Cities.googleNewsSearch(name))
}

/**
 * Indian cities with local news, and a way to find the nearest one to a location.
 * The phone's location never leaves the phone: it's only matched against this list,
 * and just the city's name goes into the news search.
 */
object Cities {

    /** How far from a listed city a location can be and still count as that city. */
    const val MAX_DISTANCE_KM = 120.0

    val all: List<City> = listOf(
        City("Pune", 18.5204, 73.8567, listOf(
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/-2128821991.cms"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/cities/pune-news/rssfeed.xml"),
            Feed("TV9 Marathi", "https://www.tv9marathi.com/city/pune/feed"),
        )),
        City("Mumbai", 19.0760, 72.8777, listOf(
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/-2128838597.cms"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/cities/mumbai-news/rssfeed.xml"),
            Feed("The Hindu", "https://www.thehindu.com/news/cities/mumbai/feeder/default.rss"),
        )),
        City("Delhi", 28.6139, 77.2090, listOf(
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/-2128839596.cms"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/cities/delhi-news/rssfeed.xml"),
            Feed("The Hindu", "https://www.thehindu.com/news/cities/Delhi/feeder/default.rss"),
        )),
        City("Noida", 28.5355, 77.3910, listOf(
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/cities/noida-news/rssfeed.xml"),
        )),
        City("Gurugram", 28.4595, 77.0266, listOf(
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/cities/gurugram-news/rssfeed.xml"),
        )),
        City("Bengaluru", 12.9716, 77.5946, listOf(
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/-2128833038.cms"),
            Feed("The Hindu", "https://www.thehindu.com/news/cities/bangalore/feeder/default.rss"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/cities/bengaluru-news/rssfeed.xml"),
        )),
        City("Hyderabad", 17.3850, 78.4867, listOf(
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/-2128816011.cms"),
            Feed("The Hindu", "https://www.thehindu.com/news/cities/Hyderabad/feeder/default.rss"),
        )),
        City("Chennai", 13.0827, 80.2707, listOf(
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/2950623.cms"),
            Feed("The Hindu", "https://www.thehindu.com/news/cities/chennai/feeder/default.rss"),
        )),
        City("Kolkata", 22.5726, 88.3639, listOf(
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/-2128830821.cms"),
            Feed("The Hindu", "https://www.thehindu.com/news/cities/kolkata/feeder/default.rss"),
        )),
        City("Ahmedabad", 23.0225, 72.5714, listOf(
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/-2128821153.cms"),
        )),
        City("Lucknow", 26.8467, 80.9462, listOf(
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/-2128819658.cms"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/cities/lucknow-news/rssfeed.xml"),
        )),
        City("Jaipur", 26.9124, 75.7873, listOf(
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/3012544.cms"),
        )),
        City("Chandigarh", 30.7333, 76.7794, listOf(
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/-2128816762.cms"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/cities/chandigarh-news/rssfeed.xml"),
        )),
        City("Nagpur", 21.1458, 79.0882, listOf(
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/442002.cms"),
        )),
        City("Kochi", 9.9312, 76.2673, listOf(
            Feed("The Hindu", "https://www.thehindu.com/news/cities/Kochi/feeder/default.rss"),
        )),
        City("Thiruvananthapuram", 8.5241, 76.9366, listOf(
            Feed("The Hindu", "https://www.thehindu.com/news/cities/Thiruvananthapuram/feeder/default.rss"),
        )),
        City("Coimbatore", 11.0168, 76.9558, listOf(
            Feed("The Hindu", "https://www.thehindu.com/news/cities/Coimbatore/feeder/default.rss"),
        )),
        City("Madurai", 9.9252, 78.1198, listOf(
            Feed("The Hindu", "https://www.thehindu.com/news/cities/Madurai/feeder/default.rss"),
        )),
        City("Visakhapatnam", 17.6868, 83.2185, listOf(
            Feed("The Hindu", "https://www.thehindu.com/news/cities/Visakhapatnam/feeder/default.rss"),
        )),
        City("Vijayawada", 16.5062, 80.6480, listOf(
            Feed("The Hindu", "https://www.thehindu.com/news/cities/Vijayawada/feeder/default.rss"),
        )),
        City("Mangaluru", 12.9141, 74.8560, listOf(
            Feed("The Hindu", "https://www.thehindu.com/news/cities/Mangalore/feeder/default.rss"),
        )),
        City("Patna", 25.5941, 85.1376),
        City("Nashik", 19.9975, 73.7898),
        City("Kolhapur", 16.7050, 74.2433),
        City("Chhatrapati Sambhajinagar", 19.8762, 75.3433),
        City("Goa", 15.4909, 73.8278),
        City("Surat", 21.1702, 72.8311),
        City("Vadodara", 22.3072, 73.1812),
        City("Indore", 22.7196, 75.8577),
        City("Bhopal", 23.2599, 77.4126),
        City("Raipur", 21.2514, 81.6296),
        City("Ranchi", 23.3441, 85.3096),
        City("Bhubaneswar", 20.2961, 85.8245),
        City("Guwahati", 26.1445, 91.7362),
        City("Kanpur", 26.4499, 80.3319),
        City("Varanasi", 25.3176, 82.9739),
        City("Dehradun", 30.3165, 78.0322),
        City("Amritsar", 31.6340, 74.8723),
        City("Ludhiana", 30.9010, 75.8573),
        City("Srinagar", 34.0837, 74.7973),
    )

    fun byName(name: String?): City? = all.firstOrNull { it.name.equals(name, ignoreCase = true) }

    /** The listed city closest to a location, or null if none is within [maxKm]. */
    fun nearest(lat: Double, lon: Double, maxKm: Double = MAX_DISTANCE_KM): City? {
        if (lat.isNaN() || lon.isNaN()) return null
        val best = all.minByOrNull { distanceKm(lat, lon, it.lat, it.lon) } ?: return null
        return best.takeIf { distanceKm(lat, lon, it.lat, it.lon) <= maxKm }
    }

    /** Great-circle distance in kilometres. */
    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * 6371.0 * asin(sqrt(a))
    }

    /** Today's Google News stories that mention the city by name. */
    fun googleNewsSearch(name: String): String =
        "https://news.google.com/rss/search?q=%22" + URLEncoder.encode(name, "UTF-8") +
            "%22+when:1d&hl=en-IN&gl=IN&ceid=IN:en"
}

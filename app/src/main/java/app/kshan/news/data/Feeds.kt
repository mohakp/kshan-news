package app.kshan.news.data

/** A publisher's RSS feed. */
data class Feed(val source: String, val url: String)

/**
 * News categories and the public RSS feeds behind each one.
 *
 * Every feed here is a free RSS feed that the publisher offers for news readers.
 * The app shows only the headline, a short summary from the feed, the picture and
 * the source name, and always links to the publisher's own page for the full story.
 *
 * Reuters has no public feed of its own, so its stories come from a Google News search
 * limited to reuters.com. Those cards carry the headline only, and the link opens the
 * story through Google News. The same goes for Loksatta, which refuses news-reader apps.
 */
enum class Category(val label: String, val feeds: List<Feed>) {
    TOP(
        "Top",
        listOf(
            Feed("Indian Express", "https://indianexpress.com/feed/"),
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeedstopstories.cms"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/latest/rssfeed.xml"),
            Feed("NDTV", "https://feeds.feedburner.com/NDTV-LatestNews"),
            Feed("Moneycontrol", "https://www.moneycontrol.com/rss/latestnews.xml"),
        )
    ),
    /** News from the reader's city. Its feeds come from [City.localFeeds]. */
    LOCAL("Near you", emptyList()),
    /** Stories the reader saved. They come from [SavedStories], not from a feed. */
    SAVED("Saved", emptyList()),
    INDIA(
        "India",
        listOf(
            Feed("Indian Express", "https://indianexpress.com/section/india/feed/"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/india-news/rssfeed.xml"),
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/-2128936835.cms"),
            Feed("NDTV", "https://feeds.feedburner.com/ndtvnews-india-news"),
        )
    ),
    BUSINESS(
        "Business",
        listOf(
            Feed("Indian Express", "https://indianexpress.com/section/business/feed/"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/business/rssfeed.xml"),
            Feed("Business Standard", "https://www.business-standard.com/rss/latest.rss"),
            Feed("Moneycontrol", "https://www.moneycontrol.com/rss/business.xml"),
            Feed("Moneycontrol", "https://www.moneycontrol.com/rss/marketreports.xml"),
            Feed("Moneycontrol", "https://www.moneycontrol.com/rss/economy.xml"),
            Feed("Bloomberg", "https://www.bloomberg.com/feeds/markets/news.rss"),
            Feed("Bloomberg", "https://www.bloomberg.com/feeds/economics/news.rss"),
            Feed("Reuters", "https://news.google.com/rss/search?q=when:24h+site:reuters.com/business&hl=en-IN&gl=IN&ceid=IN:en"),
        )
    ),
    TECH(
        "Tech",
        listOf(
            Feed("Indian Express", "https://indianexpress.com/section/technology/feed"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/technology/rssfeed.xml"),
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/66949542.cms"),
            Feed("Bloomberg", "https://www.bloomberg.com/feeds/technology/news.rss"),
        )
    ),
    SPORTS(
        "Sports",
        listOf(
            Feed("Indian Express", "https://indianexpress.com/section/sports/feed/"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/sports/rssfeed.xml"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/cricket/rssfeed.xml"),
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/4719148.cms"),
        )
    ),
    WORLD(
        "World",
        listOf(
            Feed("Indian Express", "https://indianexpress.com/section/world/feed/"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/world-news/rssfeed.xml"),
            Feed("Bloomberg", "https://www.bloomberg.com/feeds/politics/news.rss"),
            Feed("Reuters", "https://news.google.com/rss/search?q=when:24h+site:reuters.com/world&hl=en-IN&gl=IN&ceid=IN:en"),
        )
    ),
    SCIENCE(
        "Science",
        listOf(
            Feed("Indian Express", "https://indianexpress.com/section/technology/science/feed/"),
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/-2128672765.cms"),
            Feed("Indian Express", "https://indianexpress.com/section/lifestyle/health/feed/"),
        )
    ),
    MARATHI(
        "\u092E\u0930\u093E\u0920\u0940", // मराठी
        listOf(
            Feed("TV9 Marathi", "https://www.tv9marathi.com/feed"),
            Feed("ABP Majha", "https://marathi.abplive.com/home/feed"),
            Feed("Pudhari", "https://pudhari.news/feed"),
            Feed("Saam TV", "https://www.saamtv.com/stories.rss"),
            // Loksatta turns away apps that read its own feed, so its headlines come through Google News.
            Feed("Loksatta", "https://news.google.com/rss/search?q=when:24h+site:loksatta.com&hl=mr&gl=IN&ceid=IN:mr"),
        )
    ),
    ENTERTAINMENT(
        "Entertainment",
        listOf(
            Feed("Indian Express", "https://indianexpress.com/section/entertainment/feed"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/entertainment/rssfeed.xml"),
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/1081479906.cms"),
        )
    ),
}

/** The feeds behind one screen of stories, and the name its saved copy is kept under. */
data class FeedSet(val key: String, val feeds: List<Feed>)

/**
 * What to load for this category. With a [city], Top mixes in the city's main papers
 * and Near you shows everything local; without one, Near you has nothing to load.
 */
fun Category.feedSet(city: City?): FeedSet = when (this) {
    Category.LOCAL ->
        if (city == null) FeedSet("local", emptyList())
        else FeedSet("local-${city.key}", city.localFeeds())
    Category.TOP ->
        if (city == null) FeedSet("top", feeds)
        else FeedSet("top-${city.key}", feeds + city.feeds.filter { it.source != "TV9 Marathi" }.take(2))
    else -> FeedSet(name.lowercase(), feeds)
}

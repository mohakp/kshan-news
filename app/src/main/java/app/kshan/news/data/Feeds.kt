package app.kshan.news.data

/** A publisher's RSS feed. */
data class Feed(val source: String, val url: String)

/**
 * News categories and the public RSS feeds behind each one.
 *
 * Every feed here is a free RSS feed that the publisher offers for news readers.
 * The app shows only the headline, a short summary from the feed, the picture and
 * the source name, and always links to the publisher's own page for the full story.
 */
enum class Category(val label: String, val feeds: List<Feed>) {
    TOP(
        "Top",
        listOf(
            Feed("The Hindu", "https://www.thehindu.com/feeder/default.rss"),
            Feed("Indian Express", "https://indianexpress.com/feed/"),
            Feed("Times of India", "https://timesofindia.indiatimes.com/rssfeedstopstories.cms"),
            Feed("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/latest/rssfeed.xml"),
            Feed("NDTV", "https://feeds.feedburner.com/NDTV-LatestNews"),
        )
    ),
    INDIA(
        "India",
        listOf(
            Feed("The Hindu", "https://www.thehindu.com/news/national/feeder/default.rss"),
            Feed("Indian Express", "https://indianexpress.com/section/india/feed/"),
        )
    ),
    BUSINESS(
        "Business",
        listOf(
            Feed("The Hindu", "https://www.thehindu.com/business/feeder/default.rss"),
            Feed("Indian Express", "https://indianexpress.com/section/business/feed/"),
            Feed("Business Standard", "https://www.business-standard.com/rss/latest.rss"),
        )
    ),
    TECH(
        "Tech",
        listOf(
            Feed("The Hindu", "https://www.thehindu.com/sci-tech/technology/feeder/default.rss"),
            Feed("Indian Express", "https://indianexpress.com/section/technology/feed"),
            Feed("The Hindu", "https://www.thehindu.com/sci-tech/technology/gadgets/feeder/default.rss"),
        )
    ),
    SPORTS(
        "Sports",
        listOf(
            Feed("The Hindu", "https://www.thehindu.com/sport/feeder/default.rss"),
            Feed("Indian Express", "https://indianexpress.com/section/sports/feed/"),
            Feed("The Hindu", "https://www.thehindu.com/sport/cricket/feeder/default.rss"),
        )
    ),
    WORLD(
        "World",
        listOf(
            Feed("The Hindu", "https://www.thehindu.com/news/international/feeder/default.rss"),
            Feed("Indian Express", "https://indianexpress.com/section/world/feed/"),
        )
    ),
    SCIENCE(
        "Science",
        listOf(
            Feed("The Hindu", "https://www.thehindu.com/sci-tech/science/feeder/default.rss"),
            Feed("The Hindu", "https://www.thehindu.com/sci-tech/health/feeder/default.rss"),
        )
    ),
    ENTERTAINMENT(
        "Entertainment",
        listOf(
            Feed("The Hindu", "https://www.thehindu.com/entertainment/feeder/default.rss"),
            Feed("Indian Express", "https://indianexpress.com/section/entertainment/feed"),
        )
    ),
}

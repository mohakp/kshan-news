package app.kshan.news.data

import kotlinx.serialization.Serializable

/** One news story, as shown on a single card. */
@Serializable
data class Article(
    val id: String,
    val title: String,
    val summary: String,
    val link: String,
    val source: String,
    val imageUrl: String? = null,
    val publishedAt: Long = 0L,
    /** True once we've tried to fill in a missing image or a thin summary from the article page. */
    val enriched: Boolean = false,
)

/** What's saved on disk for each category so the app works offline. */
@Serializable
data class CachedFeed(
    val fetchedAt: Long,
    val articles: List<Article>,
)

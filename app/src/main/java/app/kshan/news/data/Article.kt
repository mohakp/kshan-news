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
    /** Other papers carrying the same story, when several were merged into this card. */
    val alsoFrom: List<OtherSource> = emptyList(),
)

/** Another paper's copy of a merged story. */
@Serializable
data class OtherSource(val source: String, val link: String)

/** What's saved on disk for each category so the app works offline. */
@Serializable
data class CachedFeed(
    val fetchedAt: Long,
    val articles: List<Article>,
)

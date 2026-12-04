package app.kshan.news.data

/** Rules for the reader's saved stories, kept apart from storage so they can be tested. */
object SavedList {
    /** The most stories kept. Past this, the oldest saves drop off. */
    const val MAX = 500

    /** Saves [article] at the top of [saved], or removes it if it's already saved. */
    fun toggled(saved: List<Article>, article: Article, max: Int = MAX): List<Article> =
        if (saved.any { it.id == article.id }) saved.filterNot { it.id == article.id }
        else (listOf(article) + saved).take(max)

    /** Keeps only stories with a safe web link, so nothing odd from an old file gets opened. */
    fun cleaned(saved: List<Article>): List<Article> =
        saved.mapNotNull { a ->
            val link = TextUtils.safeWebUrl(a.link) ?: return@mapNotNull null
            a.copy(link = link, imageUrl = TextUtils.safeWebUrl(a.imageUrl, upgradeToHttps = true))
        }.distinctBy { it.id }.take(MAX)
}

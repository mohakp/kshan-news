package app.kshan.news.data

import android.content.Context
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Fetches feeds, merges them into one list per category, and keeps a copy on disk for offline reading. */
class NewsRepository(context: Context) {

    private val cacheDir = File(context.filesDir, "feeds").apply { mkdirs() }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .cache(Cache(File(context.cacheDir, "http"), 20L * 1024 * 1024))
        .followSslRedirects(false) // never follow an https link down to plain http
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val fileLock = Mutex()
    private val parser = RssParser { Xml.newPullParser() }

    /** The saved copy for [category], or null if there isn't one yet. */
    suspend fun cached(category: Category): CachedFeed? = withContext(Dispatchers.IO) {
        val file = fileFor(category)
        if (!file.exists()) return@withContext null
        runCatching { json.decodeFromString(CachedFeed.serializer(), file.readText()) }.getOrNull()
            ?.let { feed ->
                // Re-check saved addresses, in case they were saved by an older version.
                feed.copy(articles = feed.articles.mapNotNull { a ->
                    val link = TextUtils.safeWebUrl(a.link) ?: return@mapNotNull null
                    a.copy(link = link, imageUrl = TextUtils.safeWebUrl(a.imageUrl, upgradeToHttps = true))
                })
            }
    }

    /**
     * Downloads every feed in [category] in parallel and saves the merged result.
     * Throws only if every feed failed.
     */
    suspend fun refresh(category: Category): CachedFeed = withContext(Dispatchers.IO) {
        val previous = cached(category)?.articles?.associateBy { it.id }.orEmpty()
        val results = coroutineScope {
            category.feeds.map { feed ->
                async { runCatching { fetchFeed(feed) } }
            }.awaitAll()
        }
        if (results.all { it.isFailure }) {
            throw results.first().exceptionOrNull() ?: IOException("Couldn't load news")
        }

        val now = System.currentTimeMillis()
        val seenLinks = HashSet<String>()
        val seenTitles = HashSet<String>()
        val articles = results.flatMap { it.getOrDefault(emptyList()) }
            .sortedByDescending { it.second.publishedAt.takeIf { t -> t > 0 } ?: now }
            .mapNotNull { (feed, item) ->
                val title = TextUtils.cleanTitle(item.title, feed.source)
                val key = TextUtils.dedupeKey(title)
                if (!seenLinks.add(item.link) || !seenTitles.add(key)) return@mapNotNull null
                val id = item.link.hashCode().toUInt().toString(16)
                val old = previous[id]
                val summary = TextUtils.cleanSummary(title, TextUtils.summarize(item.description), feed.source)
                Article(
                    id = id,
                    title = title,
                    summary = summary.ifBlank { old?.summary.orEmpty() },
                    link = item.link,
                    source = feed.source,
                    imageUrl = item.imageUrl ?: old?.imageUrl,
                    publishedAt = item.publishedAt,
                    enriched = old?.enriched ?: false,
                )
            }
            .take(MAX_ARTICLES)

        val result = CachedFeed(fetchedAt = now, articles = articles)
        fileLock.withLock { save(category, result) }
        result
    }

    /**
     * Some feeds leave out the picture or give only a line of text. For those, read the
     * article page's own share image and description. Returns the updated article.
     */
    suspend fun enrich(category: Category, article: Article): Article = withContext(Dispatchers.IO) {
        if (article.enriched) return@withContext article
        // Google News links are redirects; their page would only give Google's own logo.
        val link = TextUtils.safeWebUrl(article.link)
        if (link == null || link.contains("://news.google.com/")) return@withContext article.copy(enriched = true)
        val needsImage = article.imageUrl == null
        val needsText = TextUtils.wordCount(article.summary) < 25
        var updated = article.copy(enriched = true)
        if (needsImage || needsText) {
            runCatching {
                val request = Request.Builder().url(link).header("User-Agent", USER_AGENT).build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        // The <head> is near the top; don't download whole pages.
                        val html = response.body?.source()?.let { src ->
                            src.request(HEAD_BYTES)
                            src.buffer.snapshot().utf8()
                        }.orEmpty()
                        val (image, desc) = TextUtils.parseOpenGraph(html)
                        updated = updated.copy(
                            imageUrl = article.imageUrl ?: image,
                            summary = if (needsText && desc != null &&
                                TextUtils.wordCount(desc) > TextUtils.wordCount(article.summary)
                            ) TextUtils.summarize(desc) else article.summary,
                        )
                    }
                }
            }
        }
        // Write the result back so it survives a restart.
        fileLock.withLock {
            cached(category)?.let { feed ->
                save(category, feed.copy(articles = feed.articles.map { if (it.id == updated.id) updated else it }))
            }
        }
        updated
    }

    private fun fetchFeed(feed: Feed): List<Pair<Feed, FeedItem>> {
        val request = Request.Builder()
            .url(feed.url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml, */*")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} from ${feed.source}")
            val body = response.body ?: throw IOException("Empty response from ${feed.source}")
            val bytes = body.source().use { src ->
                // Refuse oversized responses instead of filling the phone's memory.
                src.request(MAX_FEED_BYTES + 1)
                if (src.buffer.size > MAX_FEED_BYTES) throw IOException("${feed.source} feed is too large")
                src.buffer.readByteArray()
            }
            // Feeds never need their own entity definitions; refusing them blocks
            // "billion laughs" style expansion attacks.
            val head = String(bytes, 0, minOf(bytes.size, 8192), Charsets.ISO_8859_1)
            if (head.contains("<!ENTITY", ignoreCase = true)) {
                throw IOException("${feed.source} feed declares entities; refused")
            }
            return parser.parse(bytes.inputStream()).map { feed to it }
        }
    }

    private fun save(category: Category, feed: CachedFeed) {
        val file = fileFor(category)
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json.encodeToString(CachedFeed.serializer(), feed))
        tmp.renameTo(file)
    }

    private fun fileFor(category: Category) = File(cacheDir, "${category.name.lowercase()}.json")

    companion object {
        private const val MAX_ARTICLES = 100
        private const val HEAD_BYTES = 150_000L
        private const val MAX_FEED_BYTES = 5L * 1024 * 1024
        private const val USER_AGENT = "KshanNews/0.1 (Android; RSS reader)"
    }
}

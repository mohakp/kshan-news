package app.kshan.news.data

import java.util.Locale

/**
 * Turns a tab's stories into the cards the reader sees: leaves out the papers they
 * switched off, then folds the same story from several papers into one card.
 */
object Stories {

    /** Stories further apart than this are never the same one. */
    private const val SAME_STORY_WINDOW_MS = 36 * 60 * 60 * 1000L

    /** Headlines must share at least this many words to be the same story ... */
    private const val MIN_SHARED_WORDS = 3

    /** ... and at least this share of the shorter headline's words. */
    private const val MIN_SHARED_PART = 0.5

    private val wordSplit = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private val number = Regex("\\d+")

    /** Words that say nothing about which story a headline is. */
    private val filler = setOf(
        "the", "and", "for", "with", "from", "that", "this", "after", "over", "into", "amid",
        "says", "said", "say", "will", "has", "have", "had", "was", "were", "are", "its", "his",
        "her", "him", "their", "they", "who", "what", "why", "how", "when", "new", "more", "than",
        "not", "but", "can", "all", "out", "about", "now", "live", "updates", "update", "news",
        "latest", "today", "video", "watch", "top", "here", "check", "details", "first", "year",
        "years", "day", "days", "india", "indian", "world", "big", "you", "your", "get", "set",
        "also", "may", "could", "would", "should", "just", "one", "two", "three", "time", "back",
        "under", "before", "against", "between", "during", "via", "per", "report", "reports",
    )

    /**
     * The cards for [articles] (newest first), without [hidden] papers, with duplicates merged
     * and with stories about [fewer] moved down (see [Topics.quieten]).
     */
    fun arrange(
        articles: List<Article>,
        hidden: Set<String>,
        fewer: Set<Topic> = Topic.entries.toSet(),
    ): List<Article> =
        Topics.quieten(merge(articles.filter { it.source !in hidden }), fewer)

    /** The words of a headline that identify its story. */
    fun words(title: String): Set<String> =
        title.lowercase(Locale.ROOT).split(wordSplit)
            .filter { it.length >= 3 || (it.isNotEmpty() && it.all(Char::isDigit)) }
            .filterNot { it in filler }
            .toSet()

    /** Whether two headlines, as [words], are about the same story. */
    fun sameStory(a: Set<String>, b: Set<String>): Boolean {
        val shared = a.intersect(b)
        if (shared.size < MIN_SHARED_WORDS) return false
        if (shared.size < MIN_SHARED_PART * minOf(a.size, b.size)) return false
        // "Sensex falls 500 points" and "Sensex rises 300 points" are two different days.
        val numbersA = a.filter { number.matches(it) }
        val numbersB = b.filter { number.matches(it) }
        if (numbersA.isNotEmpty() && numbersB.isNotEmpty() && numbersA.none { it in numbersB }) return false
        return true
    }

    private class Group(val first: Article, val firstWords: Set<String>) {
        val members = mutableListOf(first)
    }

    /**
     * Folds stories about the same thing into one card. Each story is compared with the first
     * story of each group, never with the rest, so one loose match can't chain unrelated
     * stories together. The card keeps the fullest copy and lists the other papers.
     */
    fun merge(articles: List<Article>): List<Article> {
        val groups = mutableListOf<Group>()
        for (article in articles) {
            val plain = if (article.alsoFrom.isEmpty()) article else article.copy(alsoFrom = emptyList())
            val w = words(plain.title)
            val group = groups.firstOrNull { g ->
                closeInTime(g.first, plain) && sameStory(g.firstWords, w)
            }
            if (group == null) groups += Group(plain, w) else group.members += plain
        }
        return groups.map { g ->
            if (g.members.size == 1) return@map g.first
            val lead = g.members.maxWith(compareBy<Article> { score(it) }.thenByDescending { g.members.indexOf(it) })
            val others = g.members
                .filter { it !== lead && it.source != lead.source }
                .distinctBy { it.source }
                .map { OtherSource(it.source, it.link) }
            lead.copy(alsoFrom = others)
        }
    }

    private fun closeInTime(a: Article, b: Article): Boolean =
        a.publishedAt <= 0 || b.publishedAt <= 0 ||
            kotlin.math.abs(a.publishedAt - b.publishedAt) <= SAME_STORY_WINDOW_MS

    /** Which copy makes the best card: a real summary first, then a picture. */
    private fun score(a: Article): Int =
        (if (TextUtils.wordCount(a.summary) >= 25) 2 else 0) + (if (a.imageUrl != null) 1 else 0)
}

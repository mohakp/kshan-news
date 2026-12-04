package app.kshan.news.data

import java.text.Normalizer
import java.util.Locale

/** Finds stories on the phone that match what the reader typed. */
object Search {
    const val MAX_RESULTS = 200

    /** The words to look for: lower case, accents dropped, at most 8. */
    fun words(query: String): List<String> =
        query.split(Regex("\\s+"))
            .map(::normalize)
            .map { it.trim { c -> !c.isLetterOrDigit() } }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(8)

    /**
     * Stories whose headline, summary or source contain every word. Headline matches
     * come first, then the newest. The same story from two tabs shows once.
     */
    fun find(stories: List<Article>, query: String, max: Int = MAX_RESULTS): List<Article> {
        val words = words(query)
        if (words.isEmpty()) return emptyList()
        val seenIds = HashSet<String>()
        val seenTitles = HashSet<String>()
        return stories
            .asSequence()
            .mapNotNull { story ->
                val title = normalize(story.title)
                val text = title + " " + normalize(story.summary) + " " + normalize(story.source)
                if (words.all { it in text }) story to words.count { it in title } else null
            }
            .sortedWith(compareByDescending<Pair<Article, Int>> { it.second }.thenByDescending { it.first.publishedAt })
            .map { it.first }
            .filter { seenIds.add(it.id) && seenTitles.add(TextUtils.dedupeKey(it.title)) }
            .take(max)
            .toList()
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("[\\u0300-\\u036f]"), "") // accents on Latin letters only, not Marathi vowel signs
}

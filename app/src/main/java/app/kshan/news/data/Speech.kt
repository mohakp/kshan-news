package app.kshan.news.data

/** What listen mode reads for a card, and in which language. */
object Speech {

    /** Text-to-speech engines refuse very long text in one go; summaries are far shorter. */
    private const val MAX_CHARS = 1_500

    /** A cut-off summary is trimmed back to its last full sentence when that keeps at least this much. */
    private const val MIN_KEPT_CHARS = 60

    private val url = Regex("https?://\\S+|www\\.\\S+")
    private val spaces = Regex("\\s+")
    private val trailingCut = Regex("\\s*(\\[?(…|\\.\\.\\.+)\\]?)\\s*$")
    private val readMore = Regex(
        "(the post .{0,200} appeared first on .*$)|(\\b(read more|continue reading|click here)\\b.*$)",
        RegexOption.IGNORE_CASE,
    )
    private val separators = Regex("\\s+[|•·–—-]\\s+")
    private val sentenceEnd = Regex("[.!?।](?=\\s|$)")

    /**
     * What to read, as separate parts: the headline, the summary when there is a real one, and
     * the paper. The reader leaves a short pause between them, as a newsreader would.
     */
    fun parts(article: Article): List<String> {
        val title = clean(article.title).trimEnd('.', '।', ':', ',').trim()
        val summary = cleanSummary(article.summary)
        val marathi = isMarathi(title)
        return buildList {
            if (title.isNotEmpty()) add("$title.")
            if (summary.isNotEmpty() && !sameText(summary, title)) {
                add(summary.take(MAX_CHARS))
            }
            add(if (marathi) "${article.source}." else "From ${article.source}.")
        }
    }

    /** The whole card as one text, for engines and tests that want it in one piece. */
    fun forCard(article: Article): String = parts(article).joinToString("\n").take(MAX_CHARS)

    /** True when most letters are Devanagari, so the card is read with a Marathi voice. */
    fun isMarathi(text: String): Boolean {
        val letters = text.filter { it.isLetter() }
        if (letters.isEmpty()) return false
        val devanagari = letters.count { it in 'ऀ'..'ॿ' }
        return devanagari * 2 > letters.length
    }

    /** Text as a voice should read it: no links, no symbols read out letter by letter. */
    fun clean(text: String): String {
        var t = text.replace(url, " ")
        t = t.replace(separators, ", ")
        t = t.replace(Regex("[#*_~^\"“”`|]"), "")
        return t.replace(spaces, " ").trim()
    }

    /**
     * The summary, cleaned. Feeds often cut it off mid-sentence with "…"; reading that out
     * sounds like the voice stopped mid-thought, so it ends at the last full sentence instead.
     */
    fun cleanSummary(summary: String): String {
        var s = clean(summary).replace(readMore, "").trim()
        if (trailingCut.containsMatchIn(s)) {
            s = s.replace(trailingCut, "")
            val lastEnd = sentenceEnd.findAll(s).lastOrNull()
            s = if (lastEnd != null && lastEnd.range.last + 1 >= MIN_KEPT_CHARS) {
                s.substring(0, lastEnd.range.last + 1)
            } else {
                // No full sentence worth keeping: drop the last, cut-off word and end there.
                val cut = s.substringBeforeLast(' ', s).trimEnd(',', ';', ':', ' ')
                if (cut.isEmpty()) "" else "$cut."
            }
        }
        return s.trim()
    }

    private fun sameText(a: String, b: String): Boolean =
        a.trimEnd('.', '।').trim().equals(b.trimEnd('.', '।').trim(), ignoreCase = true)
}

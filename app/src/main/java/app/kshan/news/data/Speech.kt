package app.kshan.news.data

/** What listen mode reads for a card, and in which language. */
object Speech {

    /** Text-to-speech engines refuse very long text in one go; summaries are far shorter. */
    private const val MAX_CHARS = 1_500

    /** The headline, then the summary when there is a real one. The paper's name comes last. */
    fun forCard(article: Article): String {
        val title = article.title.trim().trimEnd('.', '।')
        val summary = article.summary.trim()
        val parts = buildList {
            add("$title.")
            if (summary.isNotEmpty() && !summary.equals(article.title.trim(), ignoreCase = true)) add(summary)
            add(if (isMarathi(title)) "${article.source}." else "From ${article.source}.")
        }
        return parts.joinToString("\n").take(MAX_CHARS)
    }

    /** True when most letters are Devanagari, so the card is read with a Marathi voice. */
    fun isMarathi(text: String): Boolean {
        val letters = text.filter { it.isLetter() }
        if (letters.isEmpty()) return false
        val devanagari = letters.count { it in 'ऀ'..'ॿ' }
        return devanagari * 2 > letters.length
    }
}

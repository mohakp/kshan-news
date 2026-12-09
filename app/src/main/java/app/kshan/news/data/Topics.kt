package app.kshan.news.data

import java.util.Locale

/**
 * Kinds of story the reader wants less of. They aren't hidden: they move down the tab, and
 * only a few of them show among the other cards, so the tab doesn't fill up with them.
 */
enum class Topic { CRIME, FILM }

object Topics {

    /** Among the first cards, at most one in this many is a story the reader wants less of. */
    const val ONE_IN = 6

    private const val B = "(?<![\\p{L}\\p{N}])"
    private const val E = "(?![\\p{L}\\p{N}])"

    private fun words(vararg w: String) =
        Regex(B + "(" + w.joinToString("|") + ")" + E, RegexOption.IGNORE_CASE)

    private val crimeWords = words(
        "murder\\w*", "killer", "killers", "rape[ds]?", "raping", "rapist", "gang-?rape\\w*",
        "molest\\w*", "sexual(ly)? assault\\w*", "stabb\\w*", "stabs?", "shot dead", "hacked to death",
        "strangled", "bludgeoned", "beaten to death", "lynch\\w*", "honou?r killing",
        "(?<!cardiac )arrest\\w*", "nabbed", "booked for", "booked under", "fir", "chargesheet\\w*",
        "police custody", "judicial custody", "absconding",
        "robber\\w*", "robbed", "dacoity", "theft", "thie(f|ves)", "burglar\\w*", "looted", "chain snatch\\w*",
        "kidnap\\w*", "abduct\\w*", "extortion", "ransom", "dowry", "acid attack",
        "gangster\\w*", "smuggl\\w*", "drugs? (seized|haul|racket|bust)", "mephedrone", "ganja",
        "narcotics?", "body found", "bodies found", "corpse", "suicide", "dies by suicide",
        "cyber fraud", "duped", "conned", "sextortion", "crime", "crimes", "criminal",
    )

    /** Devanagari stems, matched inside words, since Marathi and Hindi add endings to them. */
    private val crimeStems = listOf(
        "हत्या", "खून", "बलात्कार", "विनयभंग", "अटक", "चोरी", "चोरट", "दरोड", "लूट", "लुट",
        "अपहरण", "खंडणी", "गुन्ह", "आत्महत्या", "फसवणूक", "मृतदेह", "तस्कर", "अमली", "ड्रग्ज",
        "कोठडी", "गोळीबार", "हत्यार", "गुंड", "मर्डर", "गिरफ्तार", "अपराध", "हिरासत",
    )

    private val filmWords = words(
        "bollywood", "tollywood", "kollywood", "mollywood", "sandalwood", "hollywood",
        "box office", "box-office", "film", "films", "movie", "movies", "filmmaker\\w*",
        "actor", "actors", "actress\\w*", "biopic", "trailer", "teaser", "web series",
        "ott", "celebs?", "celebrit(y|ies)", "star kid", "bigg boss", "cinema", "cinemas", "sequel", "song launch",
        "first look", "co-star", "superstar",
    )

    private val filmStems = listOf(
        "चित्रपट", "सिनेमा", "अभिनेत", "बॉलिवूड", "बॉलीवुड", "ट्रेलर", "बिग बॉस", "दिग्दर्शक",
        "सिनेसृष्ट", "फिल्म", "मराठी पडद", "टॉलिवूड",
    )

    /** Parts of a story's address that papers use for these sections. */
    private val crimeLink = Regex("/crime|crime-news|/crimes/", RegexOption.IGNORE_CASE)
    private val filmLink = Regex(
        "/entertainment|/bollywood|/movies?/|/movie-|/web-series|/tv/|/regional-cinema|/celebrities|/hollywood|//entertainment\\.",
        RegexOption.IGNORE_CASE,
    )

    /** The kind of story [article] is, by its headline and its address, or null for anything else. */
    fun of(article: Article): Topic? {
        val title = article.title
        val link = article.link.lowercase(Locale.ROOT)
        return when {
            crimeLink.containsMatchIn(link) || crimeWords.containsMatchIn(title) ||
                crimeStems.any { it in title } -> Topic.CRIME
            filmLink.containsMatchIn(link) || filmWords.containsMatchIn(title) ||
                filmStems.any { it in title } -> Topic.FILM
            else -> null
        }
    }

    /**
     * Moves stories about [fewer] down [cards]: the rest keep their order, and among them at
     * most one in every [ONE_IN] cards is such a story. Whatever is left of them comes last,
     * so nothing is lost.
     */
    fun quieten(cards: List<Article>, fewer: Set<Topic>): List<Article> {
        if (fewer.isEmpty()) return cards
        val (quiet, rest) = cards.partition { of(it) in fewer }
        if (quiet.isEmpty() || rest.isEmpty()) return cards
        val out = ArrayList<Article>(cards.size)
        var q = 0
        rest.forEachIndexed { i, a ->
            out += a
            if ((i + 1) % (ONE_IN - 1) == 0 && q < quiet.size) out += quiet[q++]
        }
        while (q < quiet.size) out += quiet[q++]
        return out
    }
}

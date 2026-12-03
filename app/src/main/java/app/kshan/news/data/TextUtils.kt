package app.kshan.news.data

import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Plain-Kotlin helpers for cleaning feed text. No Android classes, so they run in unit tests. */
object TextUtils {

    const val SUMMARY_WORDS = 60

    private val tagRegex = Regex("<[^>]*>")
    private val whitespaceRegex = Regex("\\s+")
    private val numericEntity = Regex("&#(x?)([0-9a-fA-F]+);")
    private val namedEntities = mapOf(
        "&nbsp;" to " ", "&amp;" to "&", "&lt;" to "<", "&gt;" to ">",
        "&quot;" to "\"", "&apos;" to "'", "&#39;" to "'", "&rsquo;" to "’",
        "&lsquo;" to "‘", "&rdquo;" to "”", "&ldquo;" to "“",
        "&ndash;" to "–", "&mdash;" to "—", "&hellip;" to "…",
        "&rupee;" to "₹", "&bull;" to "•",
    )

    private val ipLiteral = Regex("^\\[?[0-9a-fA-F:.]+]?$")

    /**
     * Returns [raw] only if it's a plain web address: http or https, a real host name,
     * no user name or password, and not a bare IP address or local name (so a feed can't
     * point the phone at its own network). With [upgradeToHttps], http becomes https,
     * since the app refuses unencrypted connections.
     */
    fun safeWebUrl(raw: String?, upgradeToHttps: Boolean = false): String? {
        val s = raw?.trim()?.replace(" ", "%20") ?: return null
        if (s.isEmpty() || s.length > 2048) return null
        val uri = runCatching { java.net.URI(s) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        if (uri.rawUserInfo != null) return null
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".localhost") ||
            !host.contains('.') || ipLiteral.matches(host)
        ) return null
        return if (upgradeToHttps && scheme == "http") "https" + s.substring(4) else s
    }

    /** Removes HTML tags and entities and collapses whitespace. */
    fun cleanHtml(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var text = raw
            .replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
            .replace(Regex("(?i)<br\\s*/?>|</p>"), " ")
            .replace(tagRegex, " ")
        // Decode twice: some feeds double-escape (&amp;amp;).
        repeat(2) { text = decodeEntities(text) }
        return text.replace(tagRegex, " ").replace(whitespaceRegex, " ").trim()
    }

    fun decodeEntities(input: String): String {
        var out = numericEntity.replace(input) { m ->
            val radix = if (m.groupValues[1].isNotEmpty()) 16 else 10
            val code = m.groupValues[2].toIntOrNull(radix)
            if (code != null && Character.isValidCodePoint(code)) String(Character.toChars(code)) else m.value
        }
        for ((k, v) in namedEntities) out = out.replace(k, v, ignoreCase = true)
        return out
    }

    /**
     * Shortens [text] to about [maxWords] words. When it has to cut, it ends on a full
     * sentence if that still leaves most of the text, and otherwise adds an ellipsis.
     */
    fun summarize(text: String, maxWords: Int = SUMMARY_WORDS): String {
        val words = text.split(whitespaceRegex).filter { it.isNotEmpty() }
        if (words.size <= maxWords) return words.joinToString(" ")
        val cut = words.take(maxWords).joinToString(" ")
        val lastStop = listOf(". ", "? ", "! ", "\u0964 ").maxOf { cut.lastIndexOf(it) }
        val endsWithStop = cut.endsWith(".") || cut.endsWith("?") || cut.endsWith("!") || cut.endsWith("\u0964")
        if (endsWithStop) return cut
        if (lastStop > 0) {
            val sentence = cut.substring(0, lastStop + 1)
            if (sentence.split(' ').size >= maxWords * 6 / 10) return sentence
        }
        return cut.trimEnd(',', ';', ':', '-', '–', '—') + "…"
    }

    /** Drops a trailing " - Source" that aggregator feeds add to headlines. */
    fun cleanTitle(title: String, source: String): String =
        title.removeSuffix(" - $source").removeSuffix(" | $source").trim()

    /**
     * Some feeds (Google News, for one) put only the headline and source name in the
     * description. That's no summary, so return "" and let the card say "tap to read".
     */
    fun cleanSummary(title: String, summary: String, source: String): String {
        val s = dedupeKey(summary.replace(source, ""))
        val t = dedupeKey(title)
        if (s.isEmpty() || s == t || (t.isNotEmpty() && t.startsWith(s)) || (s.startsWith(t) && s.length - t.length < 20)) return ""
        return summary
    }

    fun wordCount(text: String): Int = text.split(whitespaceRegex).count { it.isNotEmpty() }

    private val rfc822Patterns = listOf(
        "EEE, d MMM yyyy HH:mm:ss Z",
        "EEE, d MMM yyyy HH:mm:ss z",
        "EEE, d MMM yyyy HH:mm Z",
        "EEE, d MMM yyyy HH:mm z",
        "d MMM yyyy HH:mm:ss Z",
        "EEE, d MMM yyyy HH:mm:ss",
    ).map { DateTimeFormatter.ofPattern(it, Locale.ENGLISH) }

    /** Parses RSS (RFC 822) or Atom (ISO 8601) dates into epoch millis, or 0 if unknown. */
    fun parseDate(raw: String?): Long {
        val s = raw?.trim()?.replace(whitespaceRegex, " ") ?: return 0L
        if (s.isEmpty()) return 0L
        // Indian feeds sometimes write "IST", which Java can't parse reliably.
        val normalized = s.replace(Regex(" IST$"), " +0530")
        runCatching { return OffsetDateTime.parse(normalized).toInstant().toEpochMilli() }
        runCatching { return ZonedDateTime.parse(normalized, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }
        for (f in rfc822Patterns) {
            runCatching { return ZonedDateTime.parse(normalized, f).toInstant().toEpochMilli() }
            runCatching {
                return java.time.LocalDateTime.parse(normalized, f)
                    .atZone(java.time.ZoneId.of("Asia/Kolkata")).toInstant().toEpochMilli()
            }
        }
        return 0L
    }

    /** "5m ago", "3h ago", "2d ago". */
    fun timeAgo(epochMillis: Long, now: Long = System.currentTimeMillis()): String {
        if (epochMillis <= 0L) return ""
        val minutes = ((now - epochMillis) / 60_000L).coerceAtLeast(0)
        return when {
            minutes < 1 -> "just now"
            minutes < 60 -> "${minutes}m ago"
            minutes < 60 * 24 -> "${minutes / 60}h ago"
            else -> "${minutes / (60 * 24)}d ago"
        }
    }

    /** A loose key for spotting the same story from two feeds. */
    fun dedupeKey(title: String): String =
        title.lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]"), "").take(80)

    private val ogImage = Regex(
        "<meta[^>]+(?:property|name)=[\"'](?:og:image|twitter:image)(?::src)?[\"'][^>]*content=[\"']([^\"']+)[\"']",
        RegexOption.IGNORE_CASE
    )
    private val ogImageReversed = Regex(
        "<meta[^>]+content=[\"']([^\"']+)[\"'][^>]*(?:property|name)=[\"'](?:og:image|twitter:image)(?::src)?[\"']",
        RegexOption.IGNORE_CASE
    )
    private val ogDesc = Regex(
        "<meta[^>]+(?:property|name)=[\"'](?:og:description|description)[\"'][^>]*content=[\"']([^\"']+)[\"']",
        RegexOption.IGNORE_CASE
    )
    private val ogDescReversed = Regex(
        "<meta[^>]+content=[\"']([^\"']+)[\"'][^>]*(?:property|name)=[\"'](?:og:description|description)[\"']",
        RegexOption.IGNORE_CASE
    )

    /** Reads the share image and description an article page declares for itself. */
    fun parseOpenGraph(html: String): Pair<String?, String?> {
        val image = (ogImage.find(html) ?: ogImageReversed.find(html))?.groupValues?.get(1)
            ?.let { safeWebUrl(decodeEntities(it), upgradeToHttps = true) }
        val desc = (ogDesc.find(html) ?: ogDescReversed.find(html))?.groupValues?.get(1)
            ?.let { cleanHtml(it) }
            ?.takeIf { it.isNotBlank() }
        return image to desc
    }

    private val imgSrc = Regex("<img[^>]+src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)

    /** First picture inside an HTML description, if any. */
    fun firstImage(html: String?): String? =
        html?.let { imgSrc.find(it)?.groupValues?.get(1) }
            ?.let { safeWebUrl(decodeEntities(it), upgradeToHttps = true) }
}

package app.kshan.news.data

import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

/** A raw item as read from a feed, before it's turned into a card. */
data class FeedItem(
    val title: String,
    val link: String,
    val description: String,
    val imageUrl: String?,
    val publishedAt: Long,
    /** The publisher named in an RSS <source> tag, as Google News gives it. */
    val sourceName: String? = null,
)

/**
 * Reads RSS 2.0 and Atom feeds with a pull parser.
 * The parser is passed in so unit tests can use a plain-Java one.
 */
class RssParser(
    private val maxItems: Int = 80,
    private val newParser: () -> XmlPullParser,
) {

    fun parse(input: InputStream): List<FeedItem> {
        val parser = newParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)

        val items = mutableListOf<FeedItem>()
        var inItem = false
        var title = ""
        var link = ""
        var description = ""
        var content = ""
        var date = ""
        var image: String? = null
        var sourceName = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val name = parser.name?.lowercase()
            when (event) {
                XmlPullParser.START_TAG -> when {
                    name == "item" || name == "entry" -> {
                        inItem = true
                        title = ""; link = ""; description = ""; content = ""; date = ""; image = null; sourceName = ""
                    }
                    !inItem -> Unit
                    name == "title" -> title = readText(parser)
                    name == "link" -> {
                        val href = parser.getAttributeValue(null, "href")
                        val rel = parser.getAttributeValue(null, "rel")
                        if (href != null) {
                            if (rel == null || rel == "alternate") link = href
                        } else {
                            val text = readText(parser)
                            if (text.isNotBlank()) link = text
                        }
                    }
                    name == "guid" && link.isBlank() -> {
                        val text = readText(parser)
                        if (text.startsWith("http")) link = text
                    }
                    name == "source" -> sourceName = TextUtils.cleanHtml(readText(parser))
                    name == "description" || name == "summary" -> description = readText(parser)
                    name == "content:encoded" || name == "content" -> content = readText(parser)
                    name == "pubdate" || name == "published" || name == "updated" ||
                        name == "dc:date" -> {
                        val text = readText(parser)
                        if (date.isBlank() || name == "pubdate" || name == "published") date = text
                    }
                    name == "media:content" || name == "media:thumbnail" || name == "enclosure" -> {
                        val url = parser.getAttributeValue(null, "url")
                        val type = parser.getAttributeValue(null, "type")
                        val medium = parser.getAttributeValue(null, "medium")
                        val looksLikeImage = type == null || type.startsWith("image") || medium == "image"
                        val safe = TextUtils.safeWebUrl(url, upgradeToHttps = true)
                        if (safe != null && looksLikeImage && (image == null || name == "media:content")) {
                            image = safe
                        }
                    }
                }
                XmlPullParser.END_TAG -> if (name == "item" || name == "entry") {
                    inItem = false
                    val cleanTitle = TextUtils.cleanHtml(title)
                    val safeLink = TextUtils.safeWebUrl(link)
                    if (cleanTitle.isNotBlank() && safeLink != null) {
                        val body = if (TextUtils.wordCount(TextUtils.cleanHtml(description)) >= 12) {
                            description
                        } else {
                            content.ifBlank { description }
                        }
                        items += FeedItem(
                            title = cleanTitle,
                            link = safeLink,
                            description = TextUtils.cleanHtml(body),
                            imageUrl = image ?: TextUtils.firstImage(description) ?: TextUtils.firstImage(content),
                            publishedAt = TextUtils.parseDate(date),
                            sourceName = sourceName.takeIf { it.isNotBlank() && it.length <= 60 },
                        )
                        if (items.size >= maxItems) return items
                    }
                }
            }
            event = parser.next()
        }
        return items
    }

    /** Reads an element's text, including CDATA, and leaves the parser on its end tag. */
    private fun readText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.nextToken()) {
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> sb.append(parser.text)
                XmlPullParser.ENTITY_REF -> sb.append(parser.text ?: "&${parser.name};")
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> return sb.toString()
            }
        }
        return sb.toString().trim()
    }
}

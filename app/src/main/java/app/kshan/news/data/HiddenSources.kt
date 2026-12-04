package app.kshan.news.data

import java.net.URI
import java.util.Locale

/**
 * Publishers the reader asked not to see. Their own feeds are left out of [Category] and
 * [Cities], and this also drops their stories when a Google News search brings them in.
 */
object HiddenSources {

    /** Publisher names, lower case. A name that starts with one of these and a space counts too. */
    private val names = listOf("the hindu")

    /** Web addresses that belong to those publishers. */
    private val hosts = listOf("thehindu.com", "thehindubusinessline.com")

    fun isHidden(source: String?, link: String?): Boolean {
        val name = source?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (names.any { name == it || name.startsWith("$it ") }) return true
        val host = runCatching { URI(link ?: return false).host }.getOrNull()
            ?.lowercase(Locale.ROOT) ?: return false
        return hosts.any { host == it || host.endsWith(".$it") }
    }
}

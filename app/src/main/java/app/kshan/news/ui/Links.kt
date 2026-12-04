package app.kshan.news.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.ui.graphics.toArgb
import androidx.core.net.toUri
import app.kshan.news.data.Article
import app.kshan.news.data.TextUtils
import app.kshan.news.ui.theme.Ink

/** Opens a story on the publisher's site in a Custom Tab, or the browser. */
fun openArticle(context: Context, url: String) {
    // Only ever open plain web pages, never app links or local files a feed might slip in.
    val uri = TextUtils.safeWebUrl(url)?.toUri() ?: return
    try {
        CustomTabsIntent.Builder()
            .setShowTitle(true)
            .setDefaultColorSchemeParams(
                CustomTabColorSchemeParams.Builder().setToolbarColor(Ink.toArgb()).build()
            )
            .build()
            .launchUrl(context, uri)
    } catch (e: ActivityNotFoundException) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
    }
}

/** Shares a story's headline and link with any app. */
fun shareArticle(context: Context, article: Article) {
    if (TextUtils.safeWebUrl(article.link) == null) return
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, article.title)
        putExtra(Intent.EXTRA_TEXT, "${article.title}\n${article.link}")
    }
    context.startActivity(Intent.createChooser(send, "Share story"))
}

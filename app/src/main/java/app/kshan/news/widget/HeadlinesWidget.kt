package app.kshan.news.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.kshan.news.MainActivity
import app.kshan.news.R
import app.kshan.news.data.Article
import app.kshan.news.data.Category
import app.kshan.news.data.NewsRepository
import app.kshan.news.data.Settings
import app.kshan.news.data.Stories
import app.kshan.news.data.TextUtils
import app.kshan.news.data.feedSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Date
import java.util.concurrent.TimeUnit

/** The home-screen widget: the latest Top headlines, each one tappable. */
class HeadlinesWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        Widgets.schedule(context)
        showSavedCopy(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        // Resized: redraw with as many headlines as now fit.
        showSavedCopy(context)
    }

    override fun onEnabled(context: Context) {
        Widgets.schedule(context)
        Widgets.refreshNow(context)
    }

    override fun onDisabled(context: Context) = Widgets.cancel(context)

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) refreshFromTap(context)
    }

    /**
     * The refresh button: say "Updating" at once, load Top right here, and redraw. Waiting for
     * a background job instead could leave the button looking dead, because some phones hold
     * background work back for minutes to save battery.
     */
    private fun refreshFromTap(context: Context) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Widgets.showUpdating(context)
                val city = Settings(context).savedCity()
                val load = CoroutineScope(Dispatchers.IO).async {
                    runCatching { NewsRepository(context).refresh(Category.TOP.feedSet(city)) }.isSuccess
                }
                when (withTimeoutOrNull(TAP_WAIT_MS) { load.await() }) {
                    true -> Widgets.update(context)
                    false -> Widgets.update(context, note = "Couldn't update")
                    null -> {
                        // Slow connection: show what we have and finish in the background.
                        Widgets.update(context, note = "Still updating")
                        Widgets.refreshNow(context)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    private fun showSavedCopy(context: Context) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Widgets.update(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "app.kshan.news.widget.REFRESH"
        /** How long a tap waits for fresh headlines; the system allows a tap's work about ten seconds. */
        private const val TAP_WAIT_MS = 8_000L
        const val ACTION_OPEN_STORY = "app.kshan.news.OPEN_STORY"
        const val EXTRA_STORY_ID = "story_id"
    }
}

/** Draws the widget and keeps its headlines fresh. */
object Widgets {
    private const val PERIODIC_WORK = "widget-refresh"
    private const val NOW_WORK = "widget-refresh-now"
    private const val MAX_STORIES = 15
    private const val OPEN_REQUEST_BASE = 100
    private val json = Json { ignoreUnknownKeys = true }
    private val listSerializer = ListSerializer(Article.serializer())

    private fun ids(context: Context): IntArray =
        AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, HeadlinesWidget::class.java))

    /** Checks for new headlines every 30 minutes while a widget is on the home screen. */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<WidgetWorker>(30, TimeUnit.MINUTES)
            .setConstraints(online())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK)
    }

    /** Loads fresh headlines as soon as there's a connection. */
    fun refreshNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<WidgetWorker>().setConstraints(online()).build()
        WorkManager.getInstance(context).enqueueUniqueWork(NOW_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    private fun online() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Shows "Updating" in place of the time while the refresh button's load runs. */
    fun showUpdating(context: Context) {
        val ids = ids(context)
        if (ids.isEmpty()) return
        val views = RemoteViews(context.packageName, R.layout.widget_headlines)
        views.setTextViewText(R.id.widget_subtitle, "Updating\u2026")
        AppWidgetManager.getInstance(context).partiallyUpdateAppWidget(ids, views)
    }

    /** Redraws every widget from the Top stories saved on the phone, with an optional [note] after the time. */
    suspend fun update(context: Context, note: String? = null) = withContext(Dispatchers.IO) {
        val ids = ids(context)
        if (ids.isEmpty()) return@withContext
        val city = Settings(context).savedCity()
        val feed = NewsRepository(context).cached(Category.TOP.feedSet(city))
        val stories = Stories.arrange(feed?.articles.orEmpty(), Settings(context).hiddenSources).take(MAX_STORIES)
        remember(context, stories)

        val subtitle = buildList {
            add("Top")
            city?.let { add(it.name) }
            feed?.let { add(DateFormat.getTimeFormat(context).format(Date(it.fetchedAt))) }
            note?.let { add(it) }
        }.joinToString(" · ")

        val manager = AppWidgetManager.getInstance(context)
        ids.forEach { id -> manager.updateAppWidget(id, views(context, id, stories, subtitle)) }
    }

    private fun views(context: Context, widgetId: Int, stories: List<Article>, subtitle: String): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_headlines)
        views.setTextViewText(R.id.widget_subtitle, subtitle)

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        views.setOnClickPendingIntent(R.id.widget_title, openApp)
        views.setOnClickPendingIntent(R.id.widget_subtitle, openApp)

        val refresh = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, HeadlinesWidget::class.java).setAction(HeadlinesWidget.ACTION_REFRESH),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        views.setOnClickPendingIntent(R.id.widget_refresh, refresh)

        // Show only the rows that fit whole, so none is cut off at the bottom.
        val rows = WidgetLayout.rowsThatFit(heightDp(context, widgetId), context.resources.configuration.fontScale)
        views.removeAllViews(R.id.widget_rows)
        val shown = stories.take(rows)
        shown.forEachIndexed { index, story ->
            val row = RemoteViews(context.packageName, R.layout.widget_headline_item)
            row.setViewVisibility(R.id.item_divider, if (index == 0) View.GONE else View.VISIBLE)
            row.setTextViewText(R.id.item_title, story.title)
            row.setTextViewText(
                R.id.item_meta,
                listOf(story.source, TextUtils.timeAgo(story.publishedAt)).filter { it.isNotBlank() }.joinToString(" · "),
            )
            // Only the story's id goes out; the app looks the link up from what the widget showed.
            val open = PendingIntent.getActivity(
                context,
                OPEN_REQUEST_BASE + index,
                Intent(context, MainActivity::class.java)
                    .setAction(HeadlinesWidget.ACTION_OPEN_STORY)
                    .putExtra(HeadlinesWidget.EXTRA_STORY_ID, story.id),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            row.setOnClickPendingIntent(R.id.item_root, open)
            views.addView(R.id.widget_rows, row)
        }
        views.setViewVisibility(R.id.widget_rows, if (shown.isEmpty()) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.widget_empty, if (shown.isEmpty()) View.VISIBLE else View.GONE)
        return views
    }

    /** The widget's height in dp as the launcher reports it: the taller size when upright. */
    private fun heightDp(context: Context, widgetId: Int): Int {
        val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(widgetId)
        val upright = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        return options.getInt(
            if (upright) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
        )
    }

    private fun shownFile(context: Context) = File(File(context.filesDir, "widget").apply { mkdirs() }, "shown.json")

    /** Keeps the stories on show so a tap opens the right one, even after the feed moves on. */
    private fun remember(context: Context, stories: List<Article>) {
        runCatching { shownFile(context).writeText(json.encodeToString(listSerializer, stories)) }
    }

    /** The story with [id] from the widget, with a checked web link, or null. */
    suspend fun story(context: Context, id: String): Article? = withContext(Dispatchers.IO) {
        val file = shownFile(context)
        if (!file.exists()) return@withContext null
        runCatching { json.decodeFromString(listSerializer, file.readText()) }.getOrNull()
            ?.firstOrNull { it.id == id }
            ?.let { story -> TextUtils.safeWebUrl(story.link)?.let { story.copy(link = it) } }
    }
}

/** Loads the Top stories for the reader's city, then redraws the widget. */
class WidgetWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val city = Settings(applicationContext).savedCity()
        runCatching { NewsRepository(applicationContext).refresh(Category.TOP.feedSet(city)) }
        Widgets.update(applicationContext)
        return Result.success()
    }
}

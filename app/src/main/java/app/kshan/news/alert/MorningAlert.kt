package app.kshan.news.alert

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.kshan.news.MainActivity
import app.kshan.news.R
import app.kshan.news.data.AlertTime
import app.kshan.news.data.Category
import app.kshan.news.data.NewsRepository
import app.kshan.news.data.Settings
import app.kshan.news.data.Stories
import app.kshan.news.data.feedSet
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** The daily notification with the top three headlines, at a time the reader picks. */
object MorningAlert {
    private const val WORK_NAME = "morning-headlines"
    const val CHANNEL_ID = "morning"
    private const val NOTIFICATION_ID = 1

    /** Turns the alert on at [minutes] after midnight, or off when [minutes] is null. */
    fun set(context: Context, minutes: Int?) {
        Settings(context).alertMinutes = minutes
        val work = WorkManager.getInstance(context)
        if (minutes == null) {
            work.cancelUniqueWork(WORK_NAME)
            return
        }
        val delay = AlertTime.delayUntil(LocalDateTime.now(), minutes)
        val request = PeriodicWorkRequestBuilder<MorningWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.MINUTES)
            .build()
        // Re-enqueue so a new time takes effect from its next occurrence.
        work.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
    }

    /** Whether the phone will show Kshan's notifications. */
    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    internal fun show(context: Context, lines: List<Pair<String, String>>) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return

        val channel = NotificationChannel(CHANNEL_ID, "Morning headlines", NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = "The top three stories, once a day at the time you pick."
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val style = NotificationCompat.InboxStyle().setBigContentTitle("Your morning headlines")
        lines.forEach { (title, source) -> style.addLine("$title · $source") }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_kshan)
            .setContentTitle("Your morning headlines")
            .setContentText(lines.first().first)
            .setStyle(style)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }
}

/** Loads the Top stories (with the reader's city) and shows the first three. */
class MorningWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val settings = Settings(applicationContext)
        if (settings.alertMinutes == null) return Result.success()
        if (!MorningAlert.canNotify(applicationContext)) return Result.success()

        val repository = NewsRepository(applicationContext)
        val set = Category.TOP.feedSet(settings.savedCity())
        val fresh = runCatching { repository.refresh(set).articles }.getOrNull()
        val articles = fresh ?: run {
            // No connection yet: try again a little later, then fall back to today's saved copy.
            if (runAttemptCount < 3) return Result.retry()
            repository.cached(set)
                ?.takeIf { System.currentTimeMillis() - it.fetchedAt < TimeUnit.HOURS.toMillis(12) }
                ?.articles
        }
        val top = Stories.arrange(articles.orEmpty(), settings.hiddenSources).take(3)
        if (top.isNotEmpty()) MorningAlert.show(applicationContext, top.map { it.title to it.source })
        return Result.success()
    }
}

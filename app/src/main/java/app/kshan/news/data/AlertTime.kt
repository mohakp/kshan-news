package app.kshan.news.data

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/** Times the morning headlines alert can be set to, as minutes after midnight. */
object AlertTime {
    val choices: List<Int> = (6 * 60..9 * 60 step 30).toList()

    /** "7:30 AM" for 450. */
    fun label(minutes: Int): String {
        val hour = minutes / 60
        val minute = minutes % 60
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return "$h12:${minute.toString().padStart(2, '0')} ${if (hour < 12) "AM" else "PM"}"
    }

    /** How long from [now] until the next time the clock reads [minutes] after midnight. */
    fun delayUntil(now: LocalDateTime, minutes: Int): Duration {
        val target = LocalTime.of(minutes / 60, minutes % 60)
        var next = now.toLocalDate().atTime(target)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next)
    }
}

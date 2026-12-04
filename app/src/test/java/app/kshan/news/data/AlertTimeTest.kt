package app.kshan.news.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime

class AlertTimeTest {
    @Test
    fun choicesRunFromSixToNine() {
        assertEquals(listOf(360, 390, 420, 450, 480, 510, 540), AlertTime.choices)
    }

    @Test
    fun labels() {
        assertEquals("6:00 AM", AlertTime.label(360))
        assertEquals("7:30 AM", AlertTime.label(450))
        assertEquals("12:00 PM", AlertTime.label(720))
        assertEquals("12:15 AM", AlertTime.label(15))
        assertEquals("9:00 PM", AlertTime.label(21 * 60))
    }

    @Test
    fun laterTodayWhenTheTimeIsStillAhead() {
        val now = LocalDateTime.of(2026, 12, 4, 5, 45)
        assertEquals(Duration.ofMinutes(75), AlertTime.delayUntil(now, 7 * 60))
    }

    @Test
    fun tomorrowWhenTheTimeHasPassed() {
        val now = LocalDateTime.of(2026, 12, 4, 7, 0)
        assertEquals(Duration.ofHours(24), AlertTime.delayUntil(now, 7 * 60))
        val later = LocalDateTime.of(2026, 12, 31, 22, 30)
        assertEquals(Duration.ofMinutes(510), AlertTime.delayUntil(later, 7 * 60))
    }
}

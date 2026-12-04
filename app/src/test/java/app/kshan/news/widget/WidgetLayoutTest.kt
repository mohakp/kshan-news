package app.kshan.news.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLayoutTest {
    @Test
    fun unknownSizeShowsThree() {
        assertEquals(3, WidgetLayout.rowsThatFit(0, 1f))
    }

    @Test
    fun rowsNeverOverflow() {
        for (scale in listOf(0.85f, 1f, 1.15f, 1.3f, 2f)) {
            for (height in 60..700 step 10) {
                val rows = WidgetLayout.rowsThatFit(height, scale)
                assertTrue(rows in 1..WidgetLayout.MAX_ROWS)
                if (rows > 1) {
                    val used = 64f * scale.coerceAtLeast(1f) + rows * WidgetLayout.rowHeight(scale)
                    assertTrue("height $height scale $scale rows $rows", used <= height)
                }
            }
        }
    }

    @Test
    fun aThreeCellWidgetFitsThreeOrFour() {
        val rows = WidgetLayout.rowsThatFit(330, 1f)
        assertTrue(rows in 3..4)
    }

    @Test
    fun biggerTextFitsFewerRows() {
        assertTrue(WidgetLayout.rowsThatFit(400, 1.3f) < WidgetLayout.rowsThatFit(400, 1f))
    }
}

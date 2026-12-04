package app.kshan.news.widget

/**
 * How many headlines fit in the widget without cutting the last one in half.
 * Sizes are in dp, matching res/layout/widget_headlines.xml and widget_headline_item.xml,
 * with a little room to spare because phones draw text slightly differently.
 */
object WidgetLayout {
    private const val FRAME_DP = 16f + 44f + 4f // top and bottom padding, header row, gap
    private const val ROW_PADDING_DP = 8f + 8f + 2f + 1f // row padding, gap and divider
    private const val TITLE_LINE_DP = 13f * 1.3f // 13sp headline, up to two lines
    private const val META_LINE_DP = 11f * 1.3f // 11sp source and time
    const val MAX_ROWS = 8

    /** Height of one headline row at the phone's font size, in dp. */
    fun rowHeight(fontScale: Float): Float =
        ROW_PADDING_DP + (2 * TITLE_LINE_DP + META_LINE_DP) * fontScale.coerceAtLeast(1f)

    /** Rows that fit in a widget [heightDp] tall; 3 when the launcher doesn't say. */
    fun rowsThatFit(heightDp: Int, fontScale: Float): Int {
        if (heightDp <= 0) return 3
        val rows = ((heightDp - FRAME_DP * fontScale.coerceAtLeast(1f)) / rowHeight(fontScale)).toInt()
        return rows.coerceIn(1, MAX_ROWS)
    }
}

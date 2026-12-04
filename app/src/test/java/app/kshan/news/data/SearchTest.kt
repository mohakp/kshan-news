package app.kshan.news.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private fun story(id: String, title: String, summary: String = "", source: String = "Test", at: Long = 0L) =
        Article(id = id, title = title, summary = summary, link = "https://example.com/$id", source = source, publishedAt = at)

    private val stories = listOf(
        story("1", "Pune metro line opens to Hinjawadi", at = 10),
        story("2", "Rains lash Mumbai", summary = "Pune also sees heavy showers", at = 30),
        story("3", "Sensex climbs 500 points", source = "Moneycontrol", at = 20),
        story("4", "पुणे मेट्रो नवीन मार्ग", at = 5),
        story("5", "Café owners in Pune protest", at = 1),
    )

    @Test
    fun headlineMatchesComeFirstThenNewest() {
        assertEquals(listOf("1", "5", "2"), Search.find(stories, "pune").map { it.id })
    }

    @Test
    fun everyWordMustMatch() {
        assertEquals(listOf("1"), Search.find(stories, "Pune metro").map { it.id })
    }

    @Test
    fun matchesTheSourceToo() {
        assertEquals(listOf("3"), Search.find(stories, "moneycontrol").map { it.id })
    }

    @Test
    fun ignoresCaseAccentsAndPunctuation() {
        assertEquals(listOf("5"), Search.find(stories, "CAFE,").map { it.id })
    }

    @Test
    fun findsMarathiWords() {
        assertEquals(listOf("4"), Search.find(stories, "मेट्रो").map { it.id })
    }

    @Test
    fun blankFindsNothing() {
        assertTrue(Search.find(stories, "   ").isEmpty())
    }

    @Test
    fun sameStoryFromTwoTabsShowsOnce() {
        val twice = stories + story("1", "Pune metro line opens to Hinjawadi") + story("9", "Pune Metro line opens to Hinjawadi!")
        assertEquals(listOf("1"), Search.find(twice, "metro line").map { it.id })
    }
}

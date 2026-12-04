package app.kshan.news.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoriesTest {

    private val hour = 60 * 60 * 1000L
    private val now = 1_800_000_000_000L
    private val longSummary = (1..30).joinToString(" ") { "word$it" }

    private fun story(id: String, title: String, source: String, ago: Long = 0, summary: String = "", image: String? = null) =
        Article(id = id, title = title, summary = summary, link = "https://$id.example.com/a", source = source,
            imageUrl = image, publishedAt = now - ago * hour)

    @Test
    fun sameStoryFromSeveralPapersBecomesOneCard() {
        val cards = Stories.merge(listOf(
            story("a", "Putin arrives in New Delhi for two-day visit, PM Modi receives him at airport", "NDTV"),
            story("b", "Russian President Putin lands in Delhi; Modi welcomes him at airport", "Hindustan Times", 1, longSummary, "https://img/x.jpg"),
            story("c", "RBI keeps repo rate unchanged at 5.5%", "Moneycontrol", 2),
            story("d", "Modi receives Putin at Delhi airport as two-day visit begins", "BBC News", 3),
        ))
        assertEquals(2, cards.size)
        val putin = cards[0]
        assertEquals("Hindustan Times", putin.source) // the copy with a summary and a picture leads
        assertEquals(listOf("NDTV", "BBC News"), putin.alsoFrom.map { it.source })
        assertEquals("https://a.example.com/a", putin.alsoFrom[0].link)
        assertTrue(cards[1].alsoFrom.isEmpty())
    }

    @Test
    fun differentNumbersAreDifferentStories() {
        val cards = Stories.merge(listOf(
            story("a", "Sensex falls 500 points as IT stocks drag", "Moneycontrol"),
            story("b", "Sensex rises 300 points as IT stocks gain", "Moneycontrol", 20),
        ))
        assertEquals(2, cards.size)
    }

    @Test
    fun storiesDaysApartStaySeparate() {
        val cards = Stories.merge(listOf(
            story("a", "Pune metro line three opens to commuters in Hinjawadi", "Times of India"),
            story("b", "Pune metro line three opens to commuters in Hinjawadi", "Hindustan Times", 48),
        ))
        assertEquals(2, cards.size)
    }

    @Test
    fun unrelatedHeadlinesSharingAFewWordsStaySeparate() {
        assertFalse(Stories.sameStory(
            Stories.words("Kohli hits century as India beat Australia in Perth Test"),
            Stories.words("Australia announce squad for Perth Test, Cummins returns as captain"),
        ))
    }

    @Test
    fun oneLooseMatchDoesNotChainStories() {
        val cards = Stories.merge(listOf(
            story("a", "Mumbai rains: local trains delayed, schools shut in Thane", "NDTV"),
            story("b", "Heavy rains in Mumbai, schools shut; Thane local trains delayed", "Hindustan Times", 1),
            story("c", "Thane schools reopen next week, says district collector", "Lokmat", 2),
        ))
        assertEquals(2, cards.size)
        assertEquals(1, cards[0].alsoFrom.size)
    }

    @Test
    fun samePaperTwiceIsNotListedAsAnotherPaper() {
        val cards = Stories.merge(listOf(
            story("a", "Gold price drops sharply on Friday after US jobs data", "Moneycontrol"),
            story("b", "Gold price drops sharply after US jobs data on Friday", "Moneycontrol", 1),
        ))
        assertEquals(1, cards.size)
        assertTrue(cards[0].alsoFrom.isEmpty())
    }

    @Test
    fun hiddenPapersAreLeftOutBeforeMerging() {
        val cards = Stories.arrange(listOf(
            story("a", "Putin arrives in New Delhi for two-day visit, PM Modi receives him at airport", "NDTV"),
            story("b", "Russian President Putin lands in Delhi; Modi welcomes him at airport", "Hindustan Times", 1),
        ), hidden = setOf("NDTV"))
        assertEquals(listOf("Hindustan Times"), cards.map { it.source })
        assertTrue(cards[0].alsoFrom.isEmpty())
    }

    @Test
    fun marathiHeadlinesKeepTheirVowelSigns() {
        val words = Stories.words("पुण्यात मेट्रोचा नवा मार्ग सुरू")
        assertTrue("पुण्यात" in words)
        assertTrue("मेट्रोचा" in words)
    }

    @Test
    fun oldMergeNotesInTheSavedCopyAreIgnored() {
        val raw = listOf(
            story("a", "Putin arrives in New Delhi for two-day visit, PM Modi receives him at airport", "NDTV"),
            story("b", "Russian President Putin lands in Delhi; Modi welcomes him at airport", "Hindustan Times", 1),
        )
        // A card filled in after merging is written back with its list of other papers.
        val saved = listOf(raw[0].copy(alsoFrom = listOf(OtherSource("Old Paper", "https://old.example.com/"))), raw[1])
        assertEquals(Stories.merge(raw), Stories.merge(saved))
    }

    @Test
    fun everySourceIsListedForThePicker() {
        val names = ALL_SOURCES.map { it.name }
        assertTrue("Indian Express" in names)
        assertTrue("ABP Majha" in names)
        assertFalse("Google News" in names)
        assertEquals(names.size, names.toSet().size)
        assertTrue(ALL_SOURCES.first { it.name == "ABP Majha" }.tabs.containsAll(listOf("मराठी", "Near you")))
    }
}

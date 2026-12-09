package app.kshan.news.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechTest {

    private fun card(title: String, summary: String = "", source: String = "NDTV") =
        Article(id = "1", title = title, summary = summary, link = "https://example.com/", source = source)

    @Test
    fun readsHeadlineSummaryAndPaper() {
        assertEquals(
            "RBI keeps rates unchanged.\nThe central bank held the repo rate at 5.5%.\nFrom Moneycontrol.",
            Speech.forCard(card("RBI keeps rates unchanged", "The central bank held the repo rate at 5.5%.", "Moneycontrol")),
        )
    }

    @Test
    fun skipsAMissingOrRepeatedSummary() {
        assertEquals("Putin lands in Delhi.\nFrom WION.", Speech.forCard(card("Putin lands in Delhi.", "", "WION")))
        assertEquals("Putin lands in Delhi.\nFrom WION.", Speech.forCard(card("Putin lands in Delhi", "Putin lands in Delhi", "WION")))
    }

    @Test
    fun marathiCardsAreReadInMarathi() {
        assertTrue(Speech.isMarathi("पुण्यात मेट्रोचा नवा मार्ग सुरू"))
        assertTrue(Speech.isMarathi("Pune: पुण्यात मेट्रोचा नवा मार्ग सुरू"))
        assertFalse(Speech.isMarathi("Pune metro line opens"))
        assertFalse(Speech.isMarathi("2026"))
        assertEquals("पुण्यात मेट्रो सुरू.\nलोकमत.", Speech.forCard(card("पुण्यात मेट्रो सुरू।", "", "लोकमत")))
    }

    @Test
    fun veryLongTextIsCut() {
        val long = "word ".repeat(1000)
        assertTrue(Speech.forCard(card("Headline", long)).length <= 1500)
    }

    @Test
    fun headlineSummaryAndPaperAreReadAsSeparateParts() {
        assertEquals(
            listOf("RBI keeps rates unchanged.", "The repo rate stays at 5.5%.", "From Moneycontrol."),
            Speech.parts(card("RBI keeps rates unchanged:", "The repo rate stays at 5.5%.", "Moneycontrol")),
        )
    }

    @Test
    fun aCutOffSummaryEndsAtItsLastFullSentence() {
        assertEquals(
            "BNP leader Tarique Rahman's aide has made a claim about the Awami League. He said leaders were meeting.",
            Speech.cleanSummary("BNP leader Tarique Rahman's aide has made a claim about the Awami League. He said leaders were meeting. They were exploring the possibility of digging…"),
        )
        // No full sentence to fall back on: the cut-off word goes and the sentence ends there.
        assertEquals(
            "Ruhul Kabir Rizvi has alleged that Awami League leaders were exploring the possibility of.",
            Speech.cleanSummary("Ruhul Kabir Rizvi has alleged that Awami League leaders were exploring the possibility of digging..."),
        )
    }

    @Test
    fun linksSymbolsAndFeedFooterAreNotReadOut() {
        assertEquals(
            "Sensex rises, markets cheer.",
            Speech.cleanSummary("Sensex rises | markets cheer. Read more at https://example.com/x"),
        )
        assertEquals(
            "Govt clears Budget plan.",
            Speech.cleanSummary("Govt clears #Budget plan. The post Govt clears budget appeared first on Some Paper."),
        )
        assertEquals("Modi’s visit, day two", Speech.clean("“Modi’s visit” — day two"))
    }
}

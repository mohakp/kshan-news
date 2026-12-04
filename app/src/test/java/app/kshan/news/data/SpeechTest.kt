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
}

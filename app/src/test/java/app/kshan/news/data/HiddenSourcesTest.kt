package app.kshan.news.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenSourcesTest {

    @Test
    fun hidesTheHinduByName() {
        assertTrue(HiddenSources.isHidden("The Hindu", "https://news.google.com/rss/articles/abc"))
        assertTrue(HiddenSources.isHidden(" the hindu ", null))
        assertTrue(HiddenSources.isHidden("The Hindu BusinessLine", null))
    }

    @Test
    fun hidesTheHinduByAddress() {
        assertTrue(HiddenSources.isHidden("Google News", "https://www.thehindu.com/news/national/x.ece"))
        assertTrue(HiddenSources.isHidden(null, "https://www.thehindubusinessline.com/markets/y.ece"))
    }

    @Test
    fun keepsOtherPapers() {
        assertFalse(HiddenSources.isHidden("Hindustan Times", "https://www.hindustantimes.com/india-news/z.html"))
        assertFalse(HiddenSources.isHidden("The Hindustan Times", null))
        assertFalse(HiddenSources.isHidden("Hindu Post", null))
        assertFalse(HiddenSources.isHidden("Times of India", "https://notthehindu.com/a"))
        assertFalse(HiddenSources.isHidden(null, "not a url"))
        assertFalse(HiddenSources.isHidden(null, null))
    }

    @Test
    fun noListedFeedIsHidden() {
        val feeds = Category.entries.flatMap { it.feeds } + Cities.all.flatMap { it.feeds }
        feeds.forEach { assertFalse(it.url, HiddenSources.isHidden(it.source, it.url)) }
    }
}

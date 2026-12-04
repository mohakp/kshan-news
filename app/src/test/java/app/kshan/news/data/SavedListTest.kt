package app.kshan.news.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedListTest {
    private fun story(id: String, link: String = "https://example.com/$id") =
        Article(id = id, title = "Story $id", summary = "", link = link, source = "Test")

    @Test
    fun savingPutsTheStoryFirst() {
        val saved = SavedList.toggled(listOf(story("a")), story("b"))
        assertEquals(listOf("b", "a"), saved.map { it.id })
    }

    @Test
    fun savingAgainRemovesIt() {
        val saved = SavedList.toggled(listOf(story("a"), story("b")), story("a"))
        assertEquals(listOf("b"), saved.map { it.id })
    }

    @Test
    fun oldestSavesDropOffPastTheLimit() {
        val saved = SavedList.toggled(listOf(story("a"), story("b"), story("c")), story("d"), max = 3)
        assertEquals(listOf("d", "a", "b"), saved.map { it.id })
    }

    @Test
    fun cleaningDropsUnsafeLinksAndRepeats() {
        val cleaned = SavedList.cleaned(
            listOf(
                story("a"),
                story("b", link = "javascript:alert(1)"),
                story("a"),
                story("c", link = "intent://evil"),
            )
        )
        assertEquals(listOf("a"), cleaned.map { it.id })
    }

    @Test
    fun cleaningUpgradesPictureLinks() {
        val cleaned = SavedList.cleaned(listOf(story("a").copy(imageUrl = "http://example.com/p.jpg")))
        assertEquals("https://example.com/p.jpg", cleaned.single().imageUrl)
        assertNull(SavedList.cleaned(listOf(story("b").copy(imageUrl = "file:///sdcard/x"))).single().imageUrl)
    }
}

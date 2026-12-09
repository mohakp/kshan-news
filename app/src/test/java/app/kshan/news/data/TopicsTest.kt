package app.kshan.news.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TopicsTest {

    private fun story(id: String, title: String, link: String = "https://example.com/news/$id") =
        Article(id = id, title = title, summary = "", link = link, source = "Paper")

    @Test
    fun crimeHeadlinesAreSpotted() {
        listOf(
            "Pune man murdered over property dispute, two arrested",
            "Woman's chain snatched near Hinjawadi; police register FIR",
            "Gangster shot dead in Delhi",
            "पुण्यात तरुणाची हत्या, दोघांना अटक",
            "बीडमध्ये दरोडा, लाखोंचा ऐवज लुटला",
        ).forEach { assertEquals(it, Topic.CRIME, Topics.of(story("x", it))) }
    }

    @Test
    fun filmHeadlinesAreSpotted() {
        listOf(
            "Box office: Pushpa 3 crosses Rs 500 crore",
            "Actress shares first look from her next film",
            "Bigg Boss 20: who got evicted this week",
            "नव्या मराठी चित्रपटाचा ट्रेलर प्रदर्शित",
        ).forEach { assertEquals(it, Topic.FILM, Topics.of(story("x", it))) }
        assertEquals(Topic.FILM, Topics.of(story("x", "Who wore it best?", "https://www.hindustantimes.com/entertainment/bollywood/x")))
        assertEquals(Topic.CRIME, Topics.of(story("x", "What happened on Sunday", "https://timesofindia.indiatimes.com/city/pune/crime/x")))
    }

    @Test
    fun everydayHeadlinesAreLeftAlone() {
        listOf(
            "RBI keeps repo rate unchanged at 5.5%",
            "Former minister dies of cardiac arrest at 78",
            "Opposition accused the government of delaying the bill",
            "India celebrates Diwali with record sales",
            "भारताने कसोटी मालिका जिंकली",
            "पुणे मेट्रोचा नवा मार्ग सुरू",
        ).forEach { assertNull(it, Topics.of(story("x", it))) }
    }

    @Test
    fun quietStoriesMoveDownButStay() {
        val cards = listOf(
            story("c1", "Man arrested for theft"),
            story("c2", "Two held for murder in Nashik"),
            story("f1", "Bollywood star's new film trailer out"),
        ) + (1..10).map { story("n$it", "Budget plan number $it announced") }
        val out = Topics.quieten(cards, Topic.entries.toSet())
        assertEquals(cards.size, out.size)
        assertEquals(cards.toSet(), out.toSet())
        // The first five cards are ordinary news, then one crime story, and so on.
        assertEquals(listOf("n1", "n2", "n3", "n4", "n5", "c1"), out.take(6).map { it.id })
        assertEquals(listOf("n6", "n7", "n8", "n9", "n10", "c2", "f1"), out.drop(6).map { it.id })
    }

    @Test
    fun onlyTheChosenKindsMove() {
        val cards = listOf(story("f1", "New movie trailer released"), story("n1", "Sensex rises 300 points"))
        assertEquals(cards, Topics.quieten(cards, setOf(Topic.CRIME)))
        assertEquals(listOf("n1", "f1"), Topics.quieten(cards, setOf(Topic.FILM)).map { it.id })
    }

    @Test
    fun aTabOfOnlyQuietStoriesKeepsItsOrder() {
        val cards = listOf(story("f1", "New movie trailer released"), story("f2", "Actor wins award"))
        assertEquals(cards, Topics.quieten(cards, Topic.entries.toSet()))
    }
}

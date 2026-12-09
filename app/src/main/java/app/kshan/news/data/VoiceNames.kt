package app.kshan.news.data

/** Plain names for the phone's text-to-speech voices, which only have codes. */
object VoiceNames {

    private val samsung = Regex("smt([fm])\\d", RegexOption.IGNORE_CASE)

    /**
     * "Female" or "Male" when the voice's code says so, or null when it doesn't. Google's
     * voices don't say, so the reader tells them apart by ear.
     */
    fun gender(name: String): String? {
        val n = name.lowercase()
        return when {
            "female" in n || "woman" in n -> "Female"
            Regex("(?<![a-z])male").containsMatchIn(n) || "man" == n -> "Male"
            else -> samsung.find(n)?.groupValues?.get(1)?.let { if (it == "f") "Female" else "Male" }
        }
    }

    /** How a voice is listed: "Voice 2", with whether it's male or female and needs internet. */
    fun label(index: Int, name: String, needsInternet: Boolean): String =
        buildList {
            add("Voice ${index + 1}")
            gender(name)?.let { add(it) }
            if (needsInternet) add("needs internet")
        }.joinToString(" · ")
}

package app.kshan.news.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceNamesTest {

    @Test
    fun genderComesOnlyFromTheVoiceCode() {
        assertEquals("Female", VoiceNames.gender("en-IN-SMTf00"))
        assertEquals("Male", VoiceNames.gender("en-IN-SMTm00"))
        assertEquals("Female", VoiceNames.gender("English India female 1"))
        assertEquals("Male", VoiceNames.gender("en_IN_male_2"))
        assertNull(VoiceNames.gender("en-in-x-ena-local"))
        assertNull(VoiceNames.gender("hi-in-x-hie-network"))
    }

    @Test
    fun labelsAreNumberedFromOne() {
        assertEquals("Voice 1", VoiceNames.label(0, "en-in-x-ena-local", false))
        assertEquals("Voice 3 · Female · needs internet", VoiceNames.label(2, "en-IN-SMTf00", true))
    }
}

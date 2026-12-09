package app.kshan.news.ui

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import app.kshan.news.data.VoiceNames
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

/**
 * Reads cards aloud with the phone's own text-to-speech voice. Nothing leaves the phone
 * beyond what the phone's speech engine itself does.
 */
class Narrator(context: Context, private val chosenVoice: (marathi: Boolean) -> String?) {

    private val ready = CompletableDeferred<Boolean>()
    private val waiting = ConcurrentHashMap<String, (Boolean) -> Unit>()
    private val nextId = AtomicInteger()

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready.complete(status == TextToSpeech.SUCCESS)
    }.apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) {}
            override fun onDone(utteranceId: String) { waiting.remove(utteranceId)?.invoke(true) }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String) { waiting.remove(utteranceId)?.invoke(false) }
            override fun onError(utteranceId: String, errorCode: Int) { waiting.remove(utteranceId)?.invoke(false) }
            override fun onStop(utteranceId: String, interrupted: Boolean) { waiting.remove(utteranceId)?.invoke(false) }
        })
    }

    /** Why the last [say] couldn't speak, for the reader; null when it could. */
    var problem: String? = null
        private set

    /**
     * Speaks [parts] one after another, with a short pause after each, the way a newsreader
     * pauses between a headline and its story. Returns once all of it has been read out, or
     * false if the phone has no voice for it or speaking failed. Cancelling the caller stops it.
     */
    suspend fun say(parts: List<String>, marathi: Boolean): Boolean {
        if (!ready.await()) {
            problem = "Your phone has no text-to-speech voice. Install Speech Services by Google from the Play Store."
            return false
        }
        if (!useLanguage(marathi)) return false
        problem = null
        val card = nextId.incrementAndGet()
        val last = "card-$card-end"
        return suspendCancellableCoroutine { cont ->
            var failed = false
            parts.indices.forEach { i -> waiting["card-$card-$i"] = { done -> if (!done) failed = true } }
            waiting[last] = { done -> if (cont.isActive) cont.resume(done && !failed) }
            cont.invokeOnCancellation {
                parts.indices.forEach { i -> waiting.remove("card-$card-$i") }
                waiting.remove(last)
                tts.stop()
            }
            var ok = true
            parts.forEachIndexed { i, part ->
                val mode = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                ok = ok && tts.speak(part, mode, null, "card-$card-$i") == TextToSpeech.SUCCESS
                val pause = if (i == 0) HEADLINE_PAUSE_MS else PART_PAUSE_MS
                val id = if (i == parts.lastIndex) last else "card-$card-$i-pause"
                ok = ok && tts.playSilentUtterance(pause, TextToSpeech.QUEUE_ADD, id) == TextToSpeech.SUCCESS
            }
            if (!ok) {
                waiting.remove(last)
                problem = "Couldn't start reading aloud just now."
                tts.stop()
                if (cont.isActive) cont.resume(false)
            }
        }
    }

    /** The voice set now, by name, so it's only changed when a card needs another. */
    private var applied: String? = null

    private fun locale(marathi: Boolean): Locale? {
        val choices = if (marathi) listOf(Locale.forLanguageTag("mr-IN"), Locale.forLanguageTag("hi-IN"))
        else listOf(Locale.forLanguageTag("en-IN"), Locale.UK, Locale.US)
        return choices.firstOrNull { tts.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE }
    }

    private fun useLanguage(marathi: Boolean): Boolean {
        val usable = locale(marathi)
        if (usable == null) {
            problem = if (marathi) "Your phone has no Marathi voice. Add one in Settings, under text-to-speech."
            else "Your phone has no English voice for reading aloud."
            return false
        }
        val voices = voicesFor(usable)
        val voice = chosenVoice(marathi)?.let { name -> voices.firstOrNull { it.name == name } } ?: voices.firstOrNull()
        val key = voice?.name ?: usable.toLanguageTag()
        if (key == applied) return true
        tts.language = usable
        voice?.let { tts.voice = it }
        // A touch slower than the engine's default sounds less rushed for news.
        tts.setSpeechRate(SPEECH_RATE)
        tts.setPitch(1.0f)
        applied = key
        return true
    }

    /**
     * The phone's voices for [locale], the most natural first: installed ones that work
     * offline, so reading doesn't stall on a weak connection, then by quality.
     */
    private fun voicesFor(locale: Locale): List<Voice> {
        val voices = runCatching { tts.voices }.getOrNull().orEmpty()
        val sameLanguage = voices.filter { v ->
            v.locale.language == locale.language &&
                TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in v.features.orEmpty()
        }
        // Prefer the country's own voices (Indian English), but use any of the language's if none.
        val local = sameLanguage.filter { locale.country.isEmpty() || it.locale.country == locale.country }
        return local.ifEmpty { sameLanguage }
            .sortedWith(
                compareBy<Voice> { it.isNetworkConnectionRequired }
                    .thenByDescending { it.quality }
                    .thenBy { it.latency }
                    .thenBy { it.name }
            )
    }

    /** One voice the reader can pick in the voice picker. */
    data class Choice(val name: String, val label: String)

    /** The voices the reader can pick for English or Marathi cards, the most natural first. */
    suspend fun choices(marathi: Boolean): List<Choice> {
        if (!ready.await()) return emptyList()
        val usable = locale(marathi) ?: return emptyList()
        return voicesFor(usable).mapIndexed { i, v ->
            Choice(v.name, VoiceNames.label(i, v.name, v.isNetworkConnectionRequired))
        }
    }

    /** Reads a short sample in the voice now chosen for [marathi], so the reader can hear it. */
    suspend fun sample(marathi: Boolean): Boolean {
        applied = null
        val text = if (marathi) "क्षण तुमच्यासाठी आजच्या बातम्या अशा प्रकारे वाचेल."
        else "This is how Kshan will read today's news to you."
        return say(listOf(text), marathi)
    }

    fun stop() {
        tts.stop()
    }

    private companion object {
        const val HEADLINE_PAUSE_MS = 450L
        const val PART_PAUSE_MS = 250L
        const val SPEECH_RATE = 0.95f
    }

    fun shutdown() {
        waiting.values.toList().forEach { it(false) }
        waiting.clear()
        tts.shutdown()
    }
}

package app.kshan.news.ui

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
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
class Narrator(context: Context) {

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

    /** The language the voice is set to now, so it's only changed when a card needs another. */
    private var language: Locale? = null

    private fun useLanguage(marathi: Boolean): Boolean {
        val choices = if (marathi) listOf(Locale.forLanguageTag("mr-IN"), Locale.forLanguageTag("hi-IN"))
        else listOf(Locale.forLanguageTag("en-IN"), Locale.UK, Locale.US)
        val usable = choices.firstOrNull { tts.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE }
        if (usable == null) {
            problem = if (marathi) "Your phone has no Marathi voice. Add one in Settings, under text-to-speech."
            else "Your phone has no English voice for reading aloud."
            return false
        }
        if (usable == language) return true
        tts.language = usable
        bestVoice(usable)?.let { tts.voice = it }
        // A touch slower than the engine's default sounds less rushed for news.
        tts.setSpeechRate(SPEECH_RATE)
        tts.setPitch(1.0f)
        language = usable
        return true
    }

    /**
     * The most natural voice the phone has for [locale]: the highest quality one that's
     * installed, preferring one that works offline so it doesn't stall on a weak connection.
     */
    private fun bestVoice(locale: Locale): Voice? {
        val voices = runCatching { tts.voices }.getOrNull().orEmpty()
        return voices
            .filter { v ->
                v.locale.language == locale.language &&
                    (locale.country.isEmpty() || v.locale.country == locale.country) &&
                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in v.features.orEmpty()
            }
            .sortedWith(
                compareBy<Voice> { it.isNetworkConnectionRequired }
                    .thenByDescending { it.quality }
                    .thenBy { it.latency }
            )
            .firstOrNull()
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

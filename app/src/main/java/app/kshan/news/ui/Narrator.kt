package app.kshan.news.ui

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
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
     * Speaks [text] and returns once it has been read out in full. Returns false if the phone
     * has no voice for it or speaking failed. Cancelling the caller stops the speech.
     */
    suspend fun say(text: String, marathi: Boolean): Boolean {
        if (!ready.await()) {
            problem = "Your phone has no text-to-speech voice. Install Speech Services by Google from the Play Store."
            return false
        }
        if (!useLanguage(marathi)) return false
        problem = null
        val id = "card-${nextId.incrementAndGet()}"
        return suspendCancellableCoroutine { cont ->
            waiting[id] = { done -> if (cont.isActive) cont.resume(done) }
            cont.invokeOnCancellation {
                waiting.remove(id)
                tts.stop()
            }
            if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) {
                waiting.remove(id)
                problem = "Couldn't start reading aloud just now."
                if (cont.isActive) cont.resume(false)
            }
        }
    }

    private fun useLanguage(marathi: Boolean): Boolean {
        val choices = if (marathi) listOf(Locale.forLanguageTag("mr-IN"), Locale.forLanguageTag("hi-IN"))
        else listOf(Locale.forLanguageTag("en-IN"), Locale.UK, Locale.US)
        val usable = choices.firstOrNull { tts.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE }
        if (usable == null) {
            problem = if (marathi) "Your phone has no Marathi voice. Add one in Settings, under text-to-speech."
            else "Your phone has no English voice for reading aloud."
            return false
        }
        tts.language = usable
        return true
    }

    fun stop() {
        tts.stop()
    }

    fun shutdown() {
        waiting.values.toList().forEach { it(false) }
        waiting.clear()
        tts.shutdown()
    }
}

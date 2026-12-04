package app.kshan.news.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Stories the reader saved to read later. They're kept on the phone only, with the
 * headline and summary, so they can be read without a connection.
 */
class SavedStories(context: Context) {

    private val file = File(File(context.filesDir, "saved").apply { mkdirs() }, "saved.json")
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(Article.serializer())
    private val lock = Mutex()
    private var loaded = false

    private val _stories = MutableStateFlow<List<Article>>(emptyList())
    /** Saved stories, newest save first. */
    val stories: StateFlow<List<Article>> = _stories.asStateFlow()

    suspend fun load() = lock.withLock { ensureLoaded() }

    /** Saves the story, or removes it if it was already saved. */
    suspend fun toggle(article: Article) = lock.withLock {
        ensureLoaded()
        // Keep the story as it was first shown; the picture link may be filled in later.
        val updated = SavedList.toggled(_stories.value, article)
        _stories.value = updated
        withContext(Dispatchers.IO) {
            val tmp = File(file.parentFile, "saved.json.tmp")
            tmp.writeText(json.encodeToString(serializer, updated))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }

    private suspend fun ensureLoaded() {
        if (loaded) return
        _stories.value = withContext(Dispatchers.IO) {
            if (!file.exists()) emptyList()
            else runCatching { SavedList.cleaned(json.decodeFromString(serializer, file.readText())) }
                .getOrDefault(emptyList())
        }
        loaded = true
    }
}

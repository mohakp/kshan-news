package app.kshan.news.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.kshan.news.data.Article
import app.kshan.news.data.Category
import app.kshan.news.data.NewsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewsUiState(
    val category: Category = Category.TOP,
    val articles: List<Article> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    /** True when we're showing saved stories because the network failed. */
    val isOffline: Boolean = false,
    val error: String? = null,
    val lastUpdated: Long = 0L,
)

class NewsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = NewsRepository(application)
    private val _state = MutableStateFlow(NewsUiState())
    val state: StateFlow<NewsUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private val enriching = HashSet<String>()

    init {
        selectCategory(Category.TOP, force = true)
    }

    fun selectCategory(category: Category, force: Boolean = false) {
        if (!force && category == _state.value.category) return
        loadJob?.cancel()
        _state.value = NewsUiState(category = category, isLoading = true)
        loadJob = viewModelScope.launch {
            val cached = repository.cached(category)
            if (cached != null) {
                _state.update {
                    it.copy(articles = cached.articles, isLoading = false, lastUpdated = cached.fetchedAt)
                }
            }
            val stale = cached == null || System.currentTimeMillis() - cached.fetchedAt > STALE_AFTER_MS
            if (stale) load(category)
        }
    }

    fun refresh() {
        val category = _state.value.category
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load(category) }
    }

    private suspend fun load(category: Category) {
        _state.update { it.copy(isRefreshing = true, error = null) }
        try {
            val feed = repository.refresh(category)
            _state.update {
                it.copy(
                    articles = feed.articles,
                    isLoading = false,
                    isRefreshing = false,
                    isOffline = false,
                    lastUpdated = feed.fetchedAt,
                    error = if (feed.articles.isEmpty()) "No stories right now. Try again in a bit." else null,
                )
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    isOffline = it.articles.isNotEmpty(),
                    error = if (it.articles.isEmpty()) "Couldn't load news. Check your connection and try again." else null,
                )
            }
        }
    }

    /** Called when a card comes on screen, to fill in a missing picture or a thin summary. */
    fun onArticleShown(article: Article) {
        if (article.enriched || !enriching.add(article.id)) return
        val category = _state.value.category
        viewModelScope.launch {
            val updated = runCatching { repository.enrich(category, article) }.getOrNull() ?: return@launch
            _state.update { s ->
                if (s.category != category) s
                else s.copy(articles = s.articles.map { if (it.id == updated.id) updated else it })
            }
        }
    }

    companion object {
        private const val STALE_AFTER_MS = 10 * 60 * 1000L
    }
}

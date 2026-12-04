package app.kshan.news.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.kshan.news.alert.MorningAlert
import app.kshan.news.data.Article
import app.kshan.news.data.Category
import app.kshan.news.data.Cities
import app.kshan.news.data.City
import app.kshan.news.data.FeedSet
import app.kshan.news.data.LocationFinder
import app.kshan.news.data.NewsRepository
import app.kshan.news.data.SavedStories
import app.kshan.news.data.Settings
import app.kshan.news.data.feedSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    /** The reader's city, from their location or their own pick. */
    val city: City? = null,
    /** Show the city list in place of stories (Near you without a city, or "change city"). */
    val pickingCity: Boolean = false,
    val isLocating: Boolean = false,
    /** Why we couldn't use their location, shown above the city list. */
    val locationNote: String? = null,
    /** Ids of the stories the reader saved, to fill in the bookmark on each card. */
    val savedIds: Set<String> = emptySet(),
    /** Minutes after midnight for the morning headlines alert, or null when it's off. */
    val alertMinutes: Int? = null,
    /** Goes up by one each time the stories should jump back to the first card. */
    val scrollToTop: Int = 0,
    /** New stories that came in while the reader was further down; shown as a pill. */
    val newStories: Int = 0,
)

class NewsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = NewsRepository(application)
    private val settings = Settings(application)
    private val saved = SavedStories(application)
    private val _state = MutableStateFlow(
        NewsUiState(city = settings.savedCity(), alertMinutes = settings.alertMinutes)
    )
    val state: StateFlow<NewsUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var locateJob: Job? = null
    private var pollJob: Job? = null
    private val enriching = HashSet<String>()
    /** Which card the reader is on, so a background refresh knows whether to jump or show a pill. */
    private var readingPage = 0

    /** Whether we've already asked for location once; we only ask on our own the first time. */
    val askedForLocation: Boolean get() = settings.askedForLocation

    init {
        viewModelScope.launch {
            saved.load()
            saved.stories.collect { stories ->
                _state.update { s ->
                    val ids = stories.mapTo(HashSet()) { it.id }
                    if (s.category == Category.SAVED) s.copy(articles = stories, savedIds = ids, isLoading = false, error = savedEmpty(stories))
                    else s.copy(savedIds = ids)
                }
            }
        }
        selectCategory(Category.TOP, force = true)
        // Follow the reader if they've moved, but only when they let the city come from location.
        if (LocationFinder.hasPermission(application) && settings.cityFollowsLocation) {
            locate(quiet = true)
        }
    }

    private fun savedEmpty(stories: List<Article>): String? =
        if (stories.isEmpty()) "Save a story with the bookmark button and it shows up here, even offline." else null

    private fun currentSet(category: Category = _state.value.category): FeedSet =
        category.feedSet(_state.value.city)

    fun selectCategory(category: Category, force: Boolean = false) {
        if (!force && category == _state.value.category) return
        loadJob?.cancel()
        val city = _state.value.city
        val needsCity = category == Category.LOCAL && city == null
        _state.update {
            NewsUiState(
                category = category,
                isLoading = !needsCity,
                city = city,
                pickingCity = needsCity,
                isLocating = it.isLocating,
                locationNote = it.locationNote,
                savedIds = it.savedIds,
                alertMinutes = it.alertMinutes,
                scrollToTop = it.scrollToTop,
            )
        }
        readingPage = 0
        if (needsCity) return
        if (category == Category.SAVED) {
            val stories = saved.stories.value
            _state.update { it.copy(articles = stories, isLoading = false, error = savedEmpty(stories)) }
            return
        }
        val set = currentSet(category)
        loadJob = viewModelScope.launch {
            val cached = repository.cached(set)
            if (cached != null) {
                _state.update {
                    it.copy(articles = cached.articles, isLoading = false, lastUpdated = cached.fetchedAt)
                }
            }
            val stale = cached == null || System.currentTimeMillis() - cached.fetchedAt > STALE_AFTER_MS
            if (stale) load(set, byReader = false)
        }
    }

    fun refresh() {
        if (_state.value.pickingCity || _state.value.category == Category.SAVED) return
        val set = currentSet()
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load(set, byReader = true) }
    }

    /**
     * Back in the app: quietly check for newer stories, then keep checking every minute
     * while the app is on screen, about as often as social apps show their new-posts pill.
     */
    fun onResume() {
        checkQuietly(POLL_EVERY_MS, whileReading = false)
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (true) {
                delay(POLL_EVERY_MS)
                checkQuietly(POLL_EVERY_MS / 2, whileReading = true)
            }
        }
    }

    /** The app went to the background; stop checking. */
    fun onPause() {
        pollJob?.cancel()
        pollJob = null
    }

    private fun checkQuietly(olderThanMs: Long, whileReading: Boolean) {
        val s = _state.value
        if (loadJob?.isActive == true || s.pickingCity || s.category == Category.SAVED || s.isRefreshing) return
        if (s.lastUpdated == 0L || System.currentTimeMillis() - s.lastUpdated < olderThanMs) return
        val set = currentSet()
        loadJob = viewModelScope.launch { load(set, byReader = false, whileReading = whileReading) }
    }

    /** The card on screen changed. */
    fun onPageChanged(page: Int) {
        readingPage = page
        if (page == 0 && _state.value.newStories > 0) _state.update { it.copy(newStories = 0) }
    }

    /** The reader tapped the new-stories pill. */
    fun jumpToTop() = _state.update { it.copy(scrollToTop = it.scrollToTop + 1, newStories = 0) }

    /**
     * Loads [set]. After a refresh the reader asked for, or when they've only just opened the
     * stories and are on the first card, the stories go back to the top. Otherwise, including
     * the regular check while they're reading, new stories show as a pill they can tap.
     */
    private suspend fun load(set: FeedSet, byReader: Boolean, whileReading: Boolean = false) {
        // The regular check while reading runs without the progress bar, so it doesn't flicker.
        if (!whileReading) _state.update { it.copy(isRefreshing = true, error = null) }
        try {
            val feed = repository.refresh(set)
            _state.update {
                val before = it.articles.mapTo(HashSet()) { a -> a.id }
                val added = if (before.isEmpty()) 0 else feed.articles.count { a -> a.id !in before }
                val jump = byReader || (readingPage == 0 && !whileReading) || before.isEmpty()
                it.copy(
                    scrollToTop = if (jump) it.scrollToTop + 1 else it.scrollToTop,
                    newStories = if (jump) 0 else it.newStories + added,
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
        val category = _state.value.category
        // Saved stories stay as they were saved; there's no feed copy to update.
        if (category == Category.SAVED) return
        if (article.enriched || !enriching.add(article.id)) return
        val set = currentSet(category)
        viewModelScope.launch {
            val updated = runCatching { repository.enrich(set, article) }.getOrNull() ?: return@launch
            _state.update { s ->
                if (s.category != category) s
                else s.copy(articles = s.articles.map { if (it.id == updated.id) updated else it })
            }
        }
    }

    // ---- Saved stories ----

    /** Saves the story to read later, or removes it if it's already saved. */
    fun toggleSaved(article: Article) {
        viewModelScope.launch { saved.toggle(article) }
    }

    // ---- Morning alert ----

    /** Sets the morning headlines alert to [minutes] after midnight, or turns it off with null. */
    fun setAlert(minutes: Int?) {
        MorningAlert.set(getApplication(), minutes)
        _state.update { it.copy(alertMinutes = minutes) }
    }

    // ---- City and location ----

    fun markAskedForLocation() {
        settings.askedForLocation = true
    }

    /** The answer to the location permission prompt. */
    fun onLocationPermission(granted: Boolean) {
        if (granted) {
            settings.followLocation()
            locate(quiet = false)
        } else {
            _state.update {
                it.copy(locationNote = "Location is off for Kshan, so pick your city below.")
            }
        }
    }

    fun showCityPicker() = _state.update { it.copy(pickingCity = true) }

    fun hideCityPicker() {
        if (_state.value.city != null) _state.update { it.copy(pickingCity = false) }
    }

    fun chooseCity(city: City) {
        settings.saveCity(city, fromLocation = false)
        setCity(city)
    }

    /** A town or city the reader typed. */
    fun chooseTypedPlace(name: String) {
        Cities.forTyped(name)?.let(::chooseCity)
    }

    private fun locate(quiet: Boolean) {
        locateJob?.cancel()
        val app = getApplication<Application>()
        _state.update { it.copy(isLocating = true, locationNote = null) }
        locateJob = viewModelScope.launch {
            val location = LocationFinder.find(app)
            val city = location?.let { LocationFinder.placeFor(app, it) }
            val note = when {
                city != null -> null
                !LocationFinder.isLocationOn(app) -> "Your phone's location is switched off. Turn it on, or type or pick a place below."
                location == null -> "Couldn't find your location just now. Type or pick a place below."
                else -> "Couldn't name the place you're in. Type your town or pick a city below."
            }
            _state.update { it.copy(isLocating = false, locationNote = if (quiet) null else note) }
            if (city != null) {
                settings.saveCity(city, fromLocation = true)
                if (city != _state.value.city) setCity(city) else _state.update { it.copy(pickingCity = false) }
            }
        }
    }

    private fun setCity(city: City) {
        val s = _state.value
        _state.update { it.copy(city = city, pickingCity = false, locationNote = null) }
        // Top and Near you both depend on the city, so reload whichever is showing.
        if (s.category == Category.TOP || s.category == Category.LOCAL) {
            selectCategory(s.category, force = true)
        }
    }

    companion object {
        private const val STALE_AFTER_MS = 10 * 60 * 1000L
        private const val POLL_EVERY_MS = 60 * 1000L
    }
}

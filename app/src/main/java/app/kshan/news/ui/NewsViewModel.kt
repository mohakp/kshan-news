package app.kshan.news.ui

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.kshan.news.data.Article
import app.kshan.news.data.Category
import app.kshan.news.data.Cities
import app.kshan.news.data.City
import app.kshan.news.data.FeedSet
import app.kshan.news.data.LocationFinder
import app.kshan.news.data.NewsRepository
import app.kshan.news.data.feedSet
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
    /** The reader's city, from their location or their own pick. */
    val city: City? = null,
    /** Show the city list in place of stories (Near you without a city, or "change city"). */
    val pickingCity: Boolean = false,
    val isLocating: Boolean = false,
    /** Why we couldn't use their location, shown above the city list. */
    val locationNote: String? = null,
)

class NewsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = NewsRepository(application)
    private val prefs = application.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(NewsUiState(city = savedCity()))
    val state: StateFlow<NewsUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var locateJob: Job? = null
    private val enriching = HashSet<String>()

    /** The place saved last time: a listed city, somewhere the location named, or a typed name. */
    private fun savedCity(): City? {
        val name = prefs.getString(KEY_CITY, null) ?: return null
        val area = prefs.getString(KEY_AREA, null)
        val lat = prefs.getString(KEY_LAT, null)?.toDoubleOrNull()
        val lon = prefs.getString(KEY_LON, null)?.toDoubleOrNull()
        return when {
            lat != null && lon != null -> Cities.forPlace(name, area, lat, lon)
            else -> Cities.forTyped(name)
        }
    }

    private fun saveCity(city: City, from: String) = prefs.edit {
        putString(KEY_CITY, city.name)
        putString(KEY_CITY_FROM, from)
        if (city.area != null) putString(KEY_AREA, city.area) else remove(KEY_AREA)
        if (!city.lat.isNaN() && !city.lon.isNaN()) {
            putString(KEY_LAT, city.lat.toString())
            putString(KEY_LON, city.lon.toString())
        } else {
            remove(KEY_LAT)
            remove(KEY_LON)
        }
    }

    /** Whether we've already asked for location once; we only ask on our own the first time. */
    val askedForLocation: Boolean get() = prefs.getBoolean(KEY_ASKED, false)

    init {
        selectCategory(Category.TOP, force = true)
        // Follow the reader if they've moved, but only when they let the city come from location.
        if (LocationFinder.hasPermission(application) && prefs.getString(KEY_CITY_FROM, FROM_GPS) == FROM_GPS) {
            locate(quiet = true)
        }
    }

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
            )
        }
        if (needsCity) return
        val set = currentSet(category)
        loadJob = viewModelScope.launch {
            val cached = repository.cached(set)
            if (cached != null) {
                _state.update {
                    it.copy(articles = cached.articles, isLoading = false, lastUpdated = cached.fetchedAt)
                }
            }
            val stale = cached == null || System.currentTimeMillis() - cached.fetchedAt > STALE_AFTER_MS
            if (stale) load(set)
        }
    }

    fun refresh() {
        if (_state.value.pickingCity) return
        val set = currentSet()
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load(set) }
    }

    private suspend fun load(set: FeedSet) {
        _state.update { it.copy(isRefreshing = true, error = null) }
        try {
            val feed = repository.refresh(set)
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
        val set = currentSet(category)
        viewModelScope.launch {
            val updated = runCatching { repository.enrich(set, article) }.getOrNull() ?: return@launch
            _state.update { s ->
                if (s.category != category) s
                else s.copy(articles = s.articles.map { if (it.id == updated.id) updated else it })
            }
        }
    }

    // ---- City and location ----

    fun markAskedForLocation() = prefs.edit { putBoolean(KEY_ASKED, true) }

    /** The answer to the location permission prompt. */
    fun onLocationPermission(granted: Boolean) {
        if (granted) {
            prefs.edit { putString(KEY_CITY_FROM, FROM_GPS) }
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
        saveCity(city, FROM_PICK)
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
                saveCity(city, FROM_GPS)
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
        private const val KEY_CITY = "city"
        private const val KEY_CITY_FROM = "city_from"
        private const val KEY_AREA = "city_area"
        private const val KEY_LAT = "city_lat"
        private const val KEY_LON = "city_lon"
        private const val KEY_ASKED = "asked_location"
        private const val FROM_GPS = "location"
        private const val FROM_PICK = "picked"
    }
}

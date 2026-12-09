package app.kshan.news.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** The reader's settings, kept on the phone. Shared by the app and the morning alert. */
class Settings(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** The place saved last time: a listed city, somewhere the location named, or a typed name. */
    fun savedCity(): City? {
        val name = prefs.getString(KEY_CITY, null) ?: return null
        val area = prefs.getString(KEY_AREA, null)
        val lat = prefs.getString(KEY_LAT, null)?.toDoubleOrNull()
        val lon = prefs.getString(KEY_LON, null)?.toDoubleOrNull()
        return when {
            lat != null && lon != null -> Cities.forPlace(name, area, lat, lon)
            else -> Cities.forTyped(name)
        }
    }

    fun saveCity(city: City, fromLocation: Boolean) = prefs.edit {
        putString(KEY_CITY, city.name)
        putString(KEY_CITY_FROM, if (fromLocation) FROM_GPS else FROM_PICK)
        if (city.area != null) putString(KEY_AREA, city.area) else remove(KEY_AREA)
        if (!city.lat.isNaN() && !city.lon.isNaN()) {
            putString(KEY_LAT, city.lat.toString())
            putString(KEY_LON, city.lon.toString())
        } else {
            remove(KEY_LAT)
            remove(KEY_LON)
        }
    }

    /** True unless the reader picked or typed their city themselves. */
    val cityFollowsLocation: Boolean
        get() = prefs.getString(KEY_CITY_FROM, FROM_GPS) == FROM_GPS

    fun followLocation() = prefs.edit { putString(KEY_CITY_FROM, FROM_GPS) }

    /** Whether we've already asked for location once; we only ask on our own the first time. */
    var askedForLocation: Boolean
        get() = prefs.getBoolean(KEY_ASKED, false)
        set(value) = prefs.edit { putBoolean(KEY_ASKED, value) }

    /** Minutes after midnight for the morning headlines alert, or null when it's off. */
    var alertMinutes: Int?
        get() = prefs.getInt(KEY_ALERT, -1).takeIf { it >= 0 }
        set(value) = prefs.edit { putInt(KEY_ALERT, value ?: -1) }

    /** Papers the reader switched off in the source picker. */
    var hiddenSources: Set<String>
        get() = prefs.getStringSet(KEY_HIDDEN, null)?.toSet().orEmpty()
        set(value) = prefs.edit { putStringSet(KEY_HIDDEN, value.toSet()) }

    /** The listen-mode voice the reader chose, by its name, or null for the best one available. */
    fun voice(marathi: Boolean): String? = prefs.getString(if (marathi) KEY_VOICE_MR else KEY_VOICE_EN, null)

    fun setVoice(marathi: Boolean, name: String?) = prefs.edit {
        val key = if (marathi) KEY_VOICE_MR else KEY_VOICE_EN
        if (name == null) remove(key) else putString(key, name)
    }

    private companion object {
        const val KEY_VOICE_EN = "voice_en"
        const val KEY_VOICE_MR = "voice_mr"
        const val KEY_HIDDEN = "hidden_sources"
        const val KEY_CITY = "city"
        const val KEY_CITY_FROM = "city_from"
        const val KEY_AREA = "city_area"
        const val KEY_LAT = "city_lat"
        const val KEY_LON = "city_lon"
        const val KEY_ASKED = "asked_location"
        const val KEY_ALERT = "alert_minutes"
        const val FROM_GPS = "location"
        const val FROM_PICK = "picked"
    }
}

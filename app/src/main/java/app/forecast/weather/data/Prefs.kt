package app.forecast.weather.data

import android.content.Context
import android.content.SharedPreferences

/**
 * The app's settings, kept in its own private preferences file on the phone: the units, and the
 * place the user searched for. When no place is searched the forecast follows the phone's
 * location, which is never stored. Nothing here is sent to any service.
 */
class Prefs(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** The units the screens show. Defaults to Fahrenheit and miles. */
    var units: Units
        get() = if (prefs.getString(KEY_UNITS, null) == "metric") Units.Metric else Units.Imperial
        set(value) {
            prefs.edit().putString(KEY_UNITS, if (value == Units.Metric) "metric" else "imperial").apply()
        }

    /** The place the user picked from search, or null to follow the phone's location. */
    var searchedPlace: Place?
        get() {
            val name = prefs.getString(KEY_PLACE_NAME, null) ?: return null
            val lat = prefs.getString(KEY_PLACE_LAT, null)?.toDoubleOrNull() ?: return null
            val lon = prefs.getString(KEY_PLACE_LON, null)?.toDoubleOrNull() ?: return null
            return Place(lat, lon, name)
        }
        set(value) {
            val edit = prefs.edit()
            if (value == null) {
                edit.remove(KEY_PLACE_NAME).remove(KEY_PLACE_LAT).remove(KEY_PLACE_LON)
            } else {
                edit.putString(KEY_PLACE_NAME, value.name)
                    .putString(KEY_PLACE_LAT, value.lat.toString())
                    .putString(KEY_PLACE_LON, value.lon.toString())
            }
            edit.apply()
        }

    private companion object {
        const val KEY_UNITS = "units"
        const val KEY_PLACE_NAME = "place_name"
        const val KEY_PLACE_LAT = "place_lat"
        const val KEY_PLACE_LON = "place_lon"
    }
}

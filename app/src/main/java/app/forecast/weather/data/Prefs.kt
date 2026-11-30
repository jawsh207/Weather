package app.forecast.weather.data

import android.content.Context
import android.content.SharedPreferences

/**
 * The app's settings, kept in its own private preferences file on the phone: the units, the place
 * the user searched for, how often the forecast refreshes in the background, and the last phone
 * location rounded to about 1 km, which the background refresh uses. Nothing here is sent to any
 * service.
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

    /** How often the forecast refreshes in the background, in minutes. Defaults to hourly. */
    var refreshMinutes: Int
        get() = prefs.getInt(KEY_REFRESH, 60).takeIf { it in ForecastRefresh.OPTIONS } ?: 60
        set(value) {
            prefs.edit().putInt(KEY_REFRESH, value).apply()
        }

    /**
     * The phone's last known location, rounded to two decimal places (about 1 km), or null before
     * the app has had location permission. Only the background refresh reads it.
     */
    var lastDeviceLocation: Pair<Double, Double>?
        get() {
            if (!prefs.contains(KEY_DEVICE_LAT) || !prefs.contains(KEY_DEVICE_LON)) return null
            return prefs.getFloat(KEY_DEVICE_LAT, 0f).toDouble() to prefs.getFloat(KEY_DEVICE_LON, 0f).toDouble()
        }
        set(value) {
            val edit = prefs.edit()
            if (value == null) {
                edit.remove(KEY_DEVICE_LAT).remove(KEY_DEVICE_LON)
            } else {
                edit.putFloat(KEY_DEVICE_LAT, value.first.toFloat()).putFloat(KEY_DEVICE_LON, value.second.toFloat())
            }
            edit.apply()
        }

    private companion object {
        const val KEY_UNITS = "units"
        const val KEY_REFRESH = "refresh_minutes"
        const val KEY_DEVICE_LAT = "device_lat"
        const val KEY_DEVICE_LON = "device_lon"
        const val KEY_PLACE_NAME = "place_name"
        const val KEY_PLACE_LAT = "place_lat"
        const val KEY_PLACE_LON = "place_lon"
    }
}

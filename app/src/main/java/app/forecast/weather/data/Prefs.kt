package app.forecast.weather.data

import android.content.Context
import android.content.SharedPreferences

/**
 * The app's settings, kept in its own private preferences file on the phone: the units, the place
 * the user searched for, how often the forecast refreshes in the background, and the phone's last
 * known location, which the background refresh falls back to. Nothing here is sent to any service.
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

    /** Whether home-screen widgets draw without a card behind them. Defaults to a card. */
    var widgetTransparent: Boolean
        get() = prefs.getBoolean(KEY_WIDGET_TRANSPARENT, false)
        set(value) {
            prefs.edit().putBoolean(KEY_WIDGET_TRANSPARENT, value).apply()
        }

    /** Whether home-screen widgets draw their weather icons in white instead of colour. Defaults to colour. */
    var widgetWhiteIcons: Boolean
        get() = prefs.getBoolean(KEY_WIDGET_WHITE_ICONS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_WIDGET_WHITE_ICONS, value).apply()
        }

    /** How often the forecast refreshes in the background, in minutes. Defaults to hourly. */
    /** Whether the forecast shows its Notes card. Hidden by default; eight taps on the About card in Settings toggle it. */
    var showNotes: Boolean
        get() = prefs.getBoolean(KEY_SHOW_NOTES, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_NOTES, value).apply()
        }

    var refreshMinutes: Int
        get() = prefs.getInt(KEY_REFRESH, 60).takeIf { it in ForecastRefresh.OPTIONS } ?: 60
        set(value) {
            prefs.edit().putInt(KEY_REFRESH, value).apply()
        }

    /** The phone's position as it was last read, or null before the app has had location permission. */
    var lastDeviceLocation: Pair<Double, Double>?
        get() {
            val lat = prefs.getString(KEY_DEVICE_LAT, null)?.toDoubleOrNull() ?: return null
            val lon = prefs.getString(KEY_DEVICE_LON, null)?.toDoubleOrNull() ?: return null
            return lat to lon
        }
        set(value) {
            val edit = prefs.edit()
            if (value == null) {
                edit.remove(KEY_DEVICE_LAT).remove(KEY_DEVICE_LON)
            } else {
                edit.putString(KEY_DEVICE_LAT, value.first.toString()).putString(KEY_DEVICE_LON, value.second.toString())
            }
            edit.apply()
        }

    private companion object {
        const val KEY_UNITS = "units"
        const val KEY_WIDGET_TRANSPARENT = "widget_transparent"
        const val KEY_WIDGET_WHITE_ICONS = "widget_white_icons"
        const val KEY_SHOW_NOTES = "show_notes"
        const val KEY_REFRESH = "refresh_minutes"
        const val KEY_DEVICE_LAT = "device_lat"
        const val KEY_DEVICE_LON = "device_lon"
        const val KEY_PLACE_NAME = "place_name"
        const val KEY_PLACE_LAT = "place_lat"
        const val KEY_PLACE_LON = "place_lon"
    }
}

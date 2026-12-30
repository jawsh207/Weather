package app.forecast.weather.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.hypot

/**
 * Remembers answers that hardly change, so a refresh doesn't ask for them again: the weather
 * service's grid for the last place, the stations near it, and the day's UV peak. Without it every
 * refresh would make three more requests. Kept in its own private preferences file on the phone.
 */
class PlaceCache(context: Context) {
    private val prefs = context.getSharedPreferences("place_cache", Context.MODE_PRIVATE)

    /** The saved grid for ([lat], [lon]), or null when it's for somewhere else or more than a day old. */
    fun grid(lat: Double, lon: Double, now: Instant = Instant.now()): NwsApi.Grid? = runCatching {
        val o = JSONObject(prefs.getString(KEY_GRID, null) ?: return null)
        val age = Duration.between(Instant.parse(o.getString("savedAt")), now)
        if (age.isNegative || age > GRID_AGE) return null
        if (!isNear(lat, lon, o.getDouble("lat"), o.getDouble("lon"))) return null
        NwsApi.Grid(
            forecastUrl = o.getString("forecast"),
            hourlyUrl = o.getString("hourly"),
            stationsUrl = o.text("stations"),
            city = o.text("city"),
            state = o.text("state"),
            gridDataUrl = o.text("gridData"),
            zone = o.text("zone")?.let { ZoneId.of(it) },
        )
    }.getOrNull()

    /** Saves [grid] for ([lat], [lon]), replacing the one kept before. */
    fun saveGrid(lat: Double, lon: Double, grid: NwsApi.Grid, now: Instant = Instant.now()) {
        val o = JSONObject().put("savedAt", now.toString()).put("lat", lat).put("lon", lon)
            .put("forecast", grid.forecastUrl).put("hourly", grid.hourlyUrl)
        grid.stationsUrl?.let { o.put("stations", it) }
        grid.city?.let { o.put("city", it) }
        grid.state?.let { o.put("state", it) }
        grid.gridDataUrl?.let { o.put("gridData", it) }
        grid.zone?.let { o.put("zone", it.id) }
        prefs.edit().putString(KEY_GRID, o.toString()).apply()
    }

    /** Forgets the grid and its stations, for when the weather service no longer knows them. */
    fun clearGrid() {
        prefs.edit().remove(KEY_GRID).remove(KEY_STATIONS).apply()
    }

    /** The stations saved for the list at [stationsUrl], or null when none are, or they're more than a day old. */
    fun stations(stationsUrl: String, now: Instant = Instant.now()): List<String>? = runCatching {
        val o = JSONObject(prefs.getString(KEY_STATIONS, null) ?: return null)
        if (o.getString("url") != stationsUrl) return null
        val age = Duration.between(Instant.parse(o.getString("savedAt")), now)
        if (age.isNegative || age > GRID_AGE) return null
        o.getJSONArray("stations").let { a -> List(a.length()) { a.getString(it) } }
    }.getOrNull()

    /** Saves the [stations] listed at [stationsUrl]. An empty list isn't kept, so it's asked for again. */
    fun saveStations(stationsUrl: String, stations: List<String>, now: Instant = Instant.now()) {
        if (stations.isEmpty()) return
        val o = JSONObject().put("url", stationsUrl).put("savedAt", now.toString()).put("stations", JSONArray(stations))
        prefs.edit().putString(KEY_STATIONS, o.toString()).apply()
    }

    /** The UV peak saved under [key], which names the city and the day, or null when there's none. */
    fun uv(key: String): Int? =
        if (prefs.getString(KEY_UV_FOR, null) == key) prefs.getInt(KEY_UV, 0) else null

    /** Saves the day's UV peak [value] under [key]. */
    fun saveUv(key: String, value: Int) {
        prefs.edit().putString(KEY_UV_FOR, key).putInt(KEY_UV, value).apply()
    }

    private companion object {
        const val KEY_GRID = "grid"
        const val KEY_STATIONS = "stations"
        const val KEY_UV_FOR = "uv_for"
        const val KEY_UV = "uv"

        /** The weather service can redraw its grid and retire stations, so both are asked for again each day. */
        val GRID_AGE: Duration = Duration.ofDays(1)
    }
}

/** How far apart two positions can be and still share a forecast grid square, which is 2.5 km across. */
private const val NEAR_KM = 1.0

/** Whether two positions are within about 1 km, so a phone's small changes in position don't count as moving. */
fun isNear(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Boolean {
    val kmPerDegree = 111.2
    val north = (lat2 - lat1) * kmPerDegree
    val east = (lon2 - lon1) * kmPerDegree * cos(Math.toRadians((lat1 + lat2) / 2))
    return hypot(north, east) <= NEAR_KM
}

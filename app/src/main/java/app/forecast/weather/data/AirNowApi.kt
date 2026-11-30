package app.forecast.weather.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.time.LocalDate
import java.time.ZoneId

/**
 * Today's air quality forecast for an area from the EPA's AirNow API. AirNow issues it for the
 * reporting area around the point, not for a station, so a place without a monitor nearby still
 * gets a figure. It needs a key (see the README); the key goes in the request's query string and
 * is kept out of every error message. The forecast lists one record per pollutant and day; the
 * app shows the worst pollutant for today, which is the usual way air quality is reported.
 */
object AirNowApi {
    /** AirNow's current forecast for a latitude and longitude, from its June 2026 update. */
    private const val BASE = "https://www.airnowapi.org/aq/forecast/current/"

    /**
     * Today's worst forecast AQI near ([lat], [lon]). Throws an exception when the request fails
     * or AirNow has no forecast for the area, so the caller can say why air quality is unavailable.
     */
    fun current(key: String, lat: Double, lon: Double): AirQuality? {
        val url = "$BASE?format=application/json&latitude=$lat&longitude=$lon" +
            "&API_KEY=${URLEncoder.encode(key, "UTF-8")}"
        val records = JSONArray(Http.get(url))
        val today = LocalDate.now(ZoneId.systemDefault()).toString()
        var worst: AirQuality? = null
        for (i in 0 until records.length()) {
            val r = records.getJSONObject(i)
            // Keep today's forecast. A record without a date is kept, since the forecast is for today.
            val date = r.firstString("dateValid", "DateForecast")
            if (date != null && !date.startsWith(today)) continue
            val aqi = r.firstInt("aqi", "AQI", "nowcastAQI") ?: continue
            if (aqi < 0) continue
            val category = (r.optJSONObject("category") ?: r.optJSONObject("Category"))
                ?.firstString("name", "Name") ?: aqiCategory(aqi)
            val candidate = AirQuality(
                aqi = aqi,
                category = category,
                pollutant = r.firstString("parameterName", "ParameterName"),
                reportingArea = r.firstString("reportingArea", "ReportingArea"),
            )
            if (worst == null || aqi > worst.aqi) worst = candidate
        }
        if (worst != null) return worst
        if (records.length() == 0) throw IOException("AirNow returned no forecast records for this location")
        // Name the fields and the date format AirNow used, so a mismatch with the parser shows on the phone.
        val first = records.getJSONObject(0)
        val names = first.keys().asSequence().toList().joinToString(",")
        throw IOException(
            "AirNow returned ${records.length()} records but none usable for today ($today); " +
                "first date ${first.firstString("dateValid", "DateForecast")}; fields $names",
        )
    }

    /** The first non-empty text under any of [keys], or null. */
    private fun JSONObject.firstString(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key -> optString(key, "").ifEmpty { null } }

    /** The first whole number under any of [keys], or null when none is present. */
    private fun JSONObject.firstInt(vararg keys: String): Int? =
        keys.firstOrNull { has(it) && !isNull(it) }?.let { getInt(it) }
}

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
 * is kept out of every error message. The forecast lists one record per pollutant and day. Some
 * records give only a category, with no numeric AQI (AirNow sends -1), so the category is shown
 * then. The app shows the worst pollutant for today, which is the usual way air quality is reported.
 */
object AirNowApi {
    /** AirNow's current forecast for a latitude and longitude, from its June 2026 update. */
    private const val BASE = "https://www.airnowapi.org/aq/forecast/current/"

    /** The EPA's category names, indexed by category number from 1 (Good) to 6 (Hazardous). */
    private val CATEGORY_NAMES = listOf(
        "Good", "Moderate", "Unhealthy for sensitive groups", "Unhealthy", "Very unhealthy", "Hazardous",
    )

    /**
     * Today's worst forecast near ([lat], [lon]). Worst is judged by the EPA category, so a
     * record with only a category still counts. Throws an exception when the request fails or
     * AirNow has no forecast for the area, so the caller can say why air quality is unavailable.
     */
    fun current(key: String, lat: Double, lon: Double): AirQuality? {
        val url = "$BASE?format=application/json&latitude=$lat&longitude=$lon" +
            "&API_KEY=${URLEncoder.encode(key, "UTF-8")}"
        val records = JSONArray(Http.get(url))
        val today = LocalDate.now(ZoneId.systemDefault()).toString()
        var worst: AirQuality? = null
        var worstRank = 0
        for (i in 0 until records.length()) {
            val r = records.getJSONObject(i)
            // Keep today's forecast. A record without a date is kept, since the forecast is for today.
            val date = r.firstString("dateValid", "DateForecast")
            if (date != null && !date.startsWith(today)) continue
            val aqi = r.firstInt("aqi", "AQI", "nowcastAQI")?.takeIf { it >= 0 }
            val number = r.firstInt("categoryNumber")?.takeIf { it in 1..6 } ?: aqi?.let { numberOf(it) } ?: continue
            val candidate = AirQuality(
                aqi = aqi,
                category = categoryName(r, number),
                pollutant = r.firstString("parameterName", "ParameterName"),
                reportingArea = r.firstString("reportingArea", "ReportingArea"),
            )
            if (number > worstRank) {
                worst = candidate
                worstRank = number
            }
        }
        if (worst != null) return worst
        if (records.length() == 0) throw IOException("AirNow returned no forecast records for this location")
        // Show the first record, so a mismatch with the parser is visible on the phone.
        throw IOException(
            "AirNow returned ${records.length()} records but none usable for today ($today); " +
                "first record: ${records.getJSONObject(0).toString().take(300)}",
        )
    }

    /** The category name AirNow gives for a record, or the standard name for its category number. */
    private fun categoryName(record: JSONObject, number: Int): String =
        (record.optJSONObject("category") ?: record.optJSONObject("Category"))?.firstString("name", "Name")
            ?: record.firstString("categoryName")
            ?: CATEGORY_NAMES[number - 1]

    /** The EPA category number (1 to 6) for an AQI value, from the EPA's breakpoints. */
    private fun numberOf(aqi: Int): Int = when {
        aqi <= 50 -> 1
        aqi <= 100 -> 2
        aqi <= 150 -> 3
        aqi <= 200 -> 4
        aqi <= 300 -> 5
        else -> 6
    }

    /** The first non-empty text under any of [keys], or null. */
    private fun JSONObject.firstString(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key -> optString(key, "").ifEmpty { null } }

    /** The first whole number under any of [keys], or null when none is present. */
    private fun JSONObject.firstInt(vararg keys: String): Int? =
        keys.firstOrNull { has(it) && !isNull(it) }?.let { getInt(it) }
}

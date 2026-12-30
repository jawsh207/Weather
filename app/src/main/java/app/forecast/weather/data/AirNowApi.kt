package app.forecast.weather.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * Today's air quality forecast for an area from the EPA's AirNow API. AirNow issues it for the
 * reporting area around the point, not for a station, so a place without a monitor nearby still
 * gets a figure. The request goes to the weather relay, which adds the AirNow key and passes
 * AirNow's answer back unchanged, so the app never holds a key. The location is rounded to about
 * 11 km before it leaves the phone, which is finer than a reporting area. The forecast lists one
 * record per pollutant and day. Some
 * records give only a category, with no numeric AQI (AirNow sends -1), so the category is shown
 * then. The app shows the worst pollutant for today, which is the usual way air quality is reported.
 */
object AirNowApi {
    /** One decimal degree, about 11 km: the precision the location is sent with. */
    private const val ROUND_DEGREES = 0.1

    /** The EPA's category names, indexed by category number from 1 (Good) to 6 (Hazardous). */
    private val CATEGORY_NAMES = listOf(
        "Good", "Moderate", "Unhealthy for sensitive groups", "Unhealthy", "Very unhealthy", "Hazardous",
    )

    /**
     * The worst forecast for [today], the date at the place, near ([lat], [lon]), asked of the relay at [relay]. Worst is judged
     * by the EPA category, so a record with only a category still counts. Throws an exception
     * when the request fails or AirNow has no forecast for the area, so the caller can say why
     * air quality is unavailable.
     */
    fun current(relay: String, lat: Double, lon: Double, today: LocalDate): AirQuality? =
        parseCurrent(Http.get(requestUrl(relay, lat, lon)), today)

    /** The relay address for ([lat], [lon]), with the location rounded to [ROUND_DEGREES]. */
    fun requestUrl(relay: String, lat: Double, lon: Double): String =
        "${relay.trimEnd('/')}/airquality?lat=${rounded(lat)}&lon=${rounded(lon)}"

    /** [value] rounded to one decimal, written with a dot whatever the phone's language. */
    private fun rounded(value: Double): String =
        String.format(Locale.ROOT, "%.1f", Math.round(value / ROUND_DEGREES) * ROUND_DEGREES)

    /**
     * The worst record for [today] from AirNow's answer [json], a list of forecast records. Throws when
     * the list is empty or has nothing usable for today.
     */
    fun parseCurrent(json: String, today: LocalDate = LocalDate.now(ZoneId.systemDefault())): AirQuality? {
        val records = JSONArray(json)
        var worst: AirQuality? = null
        var worstRank = 0
        for (i in 0 until records.length()) {
            val r = records.getJSONObject(i)
            // Keep today's forecast. A record without a date is kept, since the forecast is for today.
            val date = r.firstString("dateValid", "DateForecast")
            if (date != null && !date.startsWith(today.toString())) continue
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

    /** The first text under any of [keys], or null. */
    private fun JSONObject.firstString(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key -> text(key) }

    /** The first whole number under any of [keys], or null when none is present. */
    private fun JSONObject.firstInt(vararg keys: String): Int? =
        keys.firstOrNull { has(it) && !isNull(it) }?.let { getInt(it) }
}

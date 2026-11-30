package app.forecast.weather.data

import org.json.JSONArray
import java.net.URLEncoder

/**
 * Current air quality from the EPA's AirNow API. It needs a key (see the README); the key goes
 * in the request's query string and is kept out of every error message. AirNow returns one
 * record per pollutant near the point; the app shows the worst one, which is the usual way air
 * quality is reported.
 */
object AirNowApi {
    /**
     * AirNow's current observations by latitude and longitude. The older latLong/current path
     * was retired on 30 September 2026, so this is its replacement from AirNow's June 2026 update.
     */
    private const val BASE = "https://www.airnowapi.org/aq/observation/current/ziplatlong/"

    /** Search radius in miles around the point. */
    private const val DISTANCE_MILES = 25

    /**
     * The worst current reading near ([lat], [lon]), or null when AirNow has none there. Throws
     * an exception when the request fails, so the caller can say air quality is unavailable.
     */
    fun current(key: String, lat: Double, lon: Double): AirQuality? {
        val url = "$BASE?format=application/json&latitude=$lat&longitude=$lon" +
            "&distance=$DISTANCE_MILES&API_KEY=${URLEncoder.encode(key, "UTF-8")}"
        val records = JSONArray(Http.get(url))
        var worst: AirQuality? = null
        for (i in 0 until records.length()) {
            val r = records.getJSONObject(i)
            val aqi = r.optInt("AQI", -1)
            if (aqi < 0) continue
            val category = r.optJSONObject("Category")?.optString("Name")?.ifEmpty { null } ?: aqiCategory(aqi)
            val candidate = AirQuality(
                aqi = aqi,
                category = category,
                pollutant = r.optString("ParameterName").ifEmpty { null },
                reportingArea = r.optString("ReportingArea").ifEmpty { null },
            )
            if (worst == null || aqi > worst.aqi) worst = candidate
        }
        return worst
    }
}

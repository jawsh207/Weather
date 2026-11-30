package app.forecast.weather.data

import org.json.JSONArray
import java.io.IOException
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
    private const val DISTANCE_MILES = 50

    /**
     * The worst current reading near ([lat], [lon]). Throws an exception when the request fails or
     * AirNow has no current reading within [DISTANCE_MILES], so the caller can say why air quality
     * is unavailable.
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
        // Answering with no usable reading isn't a failure of the request, but the app should say why
        // there's nothing to show, so it's reported the same way as a failed request.
        return worst ?: throw IOException("no current reading within $DISTANCE_MILES miles")
    }
}

package app.forecast.weather.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * The EPA's UV index forecast, served through its Envirofacts data service. The forecast itself
 * is worked out by the National Weather Service; the EPA publishes it per city and state. No key
 * is needed. Only today's peak is read here.
 *
 * The response's field names aren't fixed in this code, so [uvValue] looks for the UV value
 * field by name rather than by position. Check a live response when the app is first run.
 */
object EpaUvApi {
    private const val BASE = "https://data.epa.gov/dmapservice"

    /** Today's peak UV index for [city] in [state] (two-letter code), or null when none is given. */
    fun todayPeak(city: String, state: String): Int? {
        val url = "$BASE/getEnvirofactsUVDAILY/CITY/${encode(city)}/STATE/${encode(state)}/JSON"
        val days: JSONArray = JSONArray(Http.get(url))
        if (days.length() == 0) return null
        return uvValue(days.getJSONObject(0))
    }

    /**
     * The UV index in one record of the response. Prefers a field named UV_VALUE; otherwise uses
     * the first field whose name contains "UV" and holds a number, either as a JSON number or as
     * numeric text.
     */
    fun uvValue(record: JSONObject): Int? {
        val keys = record.keys().asSequence().toList()
        val key = keys.firstOrNull { it.equals("UV_VALUE", ignoreCase = true) }
            ?: keys.firstOrNull { it.uppercase().contains("UV") && !record.optDouble(it).isNaN() }
            ?: return null
        val value = record.optDouble(key)
        return if (value.isNaN()) null else Math.round(value).toInt()
    }

    /** Percent-encodes a path segment; spaces become %20 rather than +. */
    private fun encode(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}

package app.forecast.weather.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale

/**
 * The EPA's UV index forecast, served through its Envirofacts data service. The forecast itself
 * is worked out by the National Weather Service; the EPA publishes it per city and state. No key
 * is needed. Only the peak for one day is read here.
 *
 * The response's field names aren't fixed in this code, so [uvValue] looks for the UV value
 * field by name rather than by position. Check a live response when the app is first run.
 */
object EpaUvApi {
    private const val BASE = "https://data.epa.gov/dmapservice"

    /** A day's peak UV index. [dated] is whether the EPA's answer named the day, so it's safe to keep. */
    data class Peak(val value: Int, val dated: Boolean)

    /** The peak UV index on [today] for [city] in [state] (two-letter code), or null when none is given. */
    fun todayPeak(city: String, state: String, today: LocalDate): Peak? {
        val url = "$BASE/getEnvirofactsUVDAILY/CITY/${encode(city)}/STATE/${encode(state)}/JSON"
        return peakFor(JSONArray(Http.get(url)), today)
    }

    /**
     * The peak for [today] among the EPA's [records]. In the early hours the EPA can still be giving
     * the day before, which is left out rather than shown as today's. A record with no date that can
     * be read is taken as today's, but isn't [Peak.dated].
     */
    fun peakFor(records: JSONArray, today: LocalDate): Peak? {
        val days = (0 until records.length()).map { records.getJSONObject(it) }
        val record = days.firstOrNull { recordDate(it) == today } ?: days.firstOrNull { recordDate(it) == null } ?: return null
        return uvValue(record)?.let { Peak(it, dated = recordDate(record) != null) }
    }

    /** The day a record is for, from its first field named like a date, or null when it can't be read. */
    private fun recordDate(record: JSONObject): LocalDate? {
        val key = record.keys().asSequence().firstOrNull { it.uppercase().contains("DATE") } ?: return null
        val text = record.text(key)?.trim()?.substringBefore(' ')?.substringBefore('T') ?: return null
        return DATE_FORMATS.firstNotNullOfOrNull { runCatching { LocalDate.parse(text, it) }.getOrNull() }
    }

    /** The ways the EPA writes a day: "Dec/29/2026", and the usual ones in case that changes. */
    private val DATE_FORMATS = listOf("MMM/dd/yyyy", "yyyy-MM-dd", "MM/dd/yyyy").map { pattern ->
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern).toFormatter(Locale.US)
    }

    /**
     * The UV index in one record of the response. Prefers a field named UV_INDEX or UV_VALUE; otherwise
     * uses the first field whose name contains "UV" and holds a number, either as a JSON number or as
     * numeric text. UV_ALERT is never used: it's a 0 or 1 flag, not the index.
     */
    fun uvValue(record: JSONObject): Int? {
        val keys = record.keys().asSequence().toList()
        val key = listOf("UV_INDEX", "UV_VALUE").firstNotNullOfOrNull { name -> keys.firstOrNull { it.equals(name, ignoreCase = true) } }
            ?: keys.firstOrNull { it.uppercase().contains("UV") && !it.uppercase().contains("ALERT") && !record.optDouble(it).isNaN() }
            ?: return null
        val value = record.optDouble(key)
        return if (value.isNaN()) null else Math.round(value).toInt()
    }

    /** Percent-encodes a path segment; spaces become %20 rather than +. */
    private fun encode(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}

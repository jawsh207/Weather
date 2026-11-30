package app.forecast.weather.data

import org.json.JSONObject
import java.net.URLEncoder

/**
 * The U.S. Census Bureau's geocoder. It's used for two things: naming the county a point is in,
 * for the place name when the National Weather Service doesn't give a city, and turning a typed
 * street address into coordinates for the search. It needs no key and covers only the United
 * States, which fits this app.
 */
object CensusApi {
    private const val BASE = "https://geocoding.geo.census.gov/geocoder"
    private const val BENCHMARK = "Public_AR_Current"

    /** The county containing ([lat], [lon]), such as "Fairfax County", or null if none is found. */
    fun county(lat: Double, lon: Double): String? {
        val url = "$BASE/geographies/coordinates?x=$lon&y=$lat&benchmark=$BENCHMARK&vintage=Current_Current&format=json"
        val counties = JSONObject(Http.get(url))
            .getJSONObject("result")
            .getJSONObject("geographies")
            .optJSONArray("Counties")
        return counties?.optJSONObject(0)?.optString("NAME")?.ifEmpty { null }
    }

    /**
     * Places matching a typed address, as coordinates with a short name such as "Washington, DC".
     * The geocoder matches street addresses best; a bare city name may find nothing.
     */
    fun search(query: String): List<Place> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "$BASE/locations/onelineaddress?address=$encoded&benchmark=$BENCHMARK&format=json"
        return parseMatches(Http.get(url))
    }

    /** Reads the address matches in a geocoder response into places. */
    fun parseMatches(body: String): List<Place> {
        val matches = JSONObject(body).getJSONObject("result").optJSONArray("addressMatches") ?: return emptyList()
        return (0 until matches.length()).map { i ->
            val match = matches.getJSONObject(i)
            val point = match.getJSONObject("coordinates")
            Place(
                lat = point.getDouble("y"),
                lon = point.getDouble("x"),
                name = shortName(match.getString("matchedAddress")),
            )
        }
    }

    /**
     * The city and state from a full matched address, in title case: "1600 PENNSYLVANIA AVE NW,
     * WASHINGTON, DC, 20500" becomes "Washington, DC". Returns the address unchanged when it
     * doesn't have that shape.
     */
    fun shortName(matched: String): String {
        val parts = matched.split(",").map { it.trim() }
        if (parts.size < 3) return matched
        val city = parts[parts.size - 3].split(" ").joinToString(" ") { word ->
            word.lowercase().replaceFirstChar { it.uppercase() }
        }
        return "$city, ${parts[parts.size - 2]}"
    }
}

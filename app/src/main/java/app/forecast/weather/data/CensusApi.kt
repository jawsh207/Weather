package app.forecast.weather.data

import org.json.JSONObject

/**
 * The U.S. Census Bureau's geocoder, used here for one thing: naming the county a point is in,
 * for the place name when the National Weather Service doesn't give a city. It needs no key and
 * covers only the United States, which fits this app.
 */
object CensusApi {
    private const val BASE = "https://geocoding.geo.census.gov/geocoder/geographies/coordinates"

    /** The county containing ([lat], [lon]), such as "Fairfax County", or null if none is found. */
    fun county(lat: Double, lon: Double): String? {
        val url = "$BASE?x=$lon&y=$lat&benchmark=Public_AR_Current&vintage=Current_Current&format=json"
        val counties = JSONObject(Http.get(url))
            .getJSONObject("result")
            .getJSONObject("geographies")
            .optJSONArray("Counties")
        return counties?.optJSONObject(0)?.optString("NAME")?.ifEmpty { null }
    }
}

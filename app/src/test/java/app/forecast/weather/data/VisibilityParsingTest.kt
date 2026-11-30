package app.forecast.weather.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

/** Station observations become visibility readings in miles, oldest first, with missing values kept as null. */
class VisibilityParsingTest {

    private fun feature(stamp: String, meters: Double?): JSONObject = JSONObject().put(
        "properties",
        JSONObject()
            .put("timestamp", stamp)
            .put("visibility", JSONObject().put("value", meters ?: JSONObject.NULL).put("unitCode", "wmoUnit:m")),
    )

    @Test
    fun readingsAreMilesAndOldestFirst() {
        // The NWS lists the newest observation first.
        val features = JSONArray()
            .put(feature("2026-11-30T10:00:00-05:00", 1609.344))
            .put(feature("2026-11-30T09:00:00-05:00", 16093.4))
        assertEquals(
            listOf(
                VisibilityReading(LocalDateTime.of(2026, 11, 30, 9, 0), 10.0),
                VisibilityReading(LocalDateTime.of(2026, 11, 30, 10, 0), 1.0),
            ),
            NwsApi.parseVisibility(features),
        )
    }

    @Test
    fun aMissingVisibilityStaysNull() {
        val readings = NwsApi.parseVisibility(JSONArray().put(feature("2026-11-30T09:00:00-05:00", null)))
        assertEquals(LocalDateTime.of(2026, 11, 30, 9, 0), readings.single().time)
        assertNull(readings.single().miles)
    }
}

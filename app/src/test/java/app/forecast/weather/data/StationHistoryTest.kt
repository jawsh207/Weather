package app.forecast.weather.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

/** Station observations become readings in app units, oldest first, with missing values kept as null. */
class StationHistoryTest {

    private fun feature(stamp: String, meters: Double?, humidity: Double?, pascals: Double?): JSONObject = JSONObject().put(
        "properties",
        JSONObject()
            .put("timestamp", stamp)
            .put("visibility", JSONObject().put("value", meters ?: JSONObject.NULL).put("unitCode", "wmoUnit:m"))
            .put("relativeHumidity", JSONObject().put("value", humidity ?: JSONObject.NULL))
            .put("barometricPressure", JSONObject().put("value", pascals ?: JSONObject.NULL)),
    )

    @Test
    fun readingsAreInAppUnitsAndOldestFirst() {
        // The NWS lists the newest observation first.
        val features = JSONArray()
            .put(feature("2026-11-30T10:00:00-05:00", 1609.344, 90.0, 101325.0))
            .put(feature("2026-11-30T09:00:00-05:00", 16093.4, 80.4, 101325.0))
        assertEquals(
            listOf(
                StationReading(LocalDateTime.of(2026, 11, 30, 9, 0), 10.0, 80, 29.92),
                StationReading(LocalDateTime.of(2026, 11, 30, 10, 0), 1.0, 90, 29.92),
            ),
            NwsApi.parseStationHistory(features),
        )
    }

    @Test
    fun temperaturesAreReadInFahrenheit() {
        val withTemp = feature("2026-11-30T09:00:00-05:00", null, null, null).also {
            it.getJSONObject("properties").put("temperature", JSONObject().put("value", -2.8).put("unitCode", "wmoUnit:degC"))
        }
        assertEquals(27, NwsApi.parseStationHistory(JSONArray().put(withTemp)).single().tempF)
        assertNull(NwsApi.parseStationHistory(JSONArray().put(feature("2026-11-30T09:00:00-05:00", null, null, null))).single().tempF)
    }

    @Test
    fun missingValuesStayNull() {
        val readings = NwsApi.parseStationHistory(JSONArray().put(feature("2026-11-30T09:00:00-05:00", null, null, null)))
        assertEquals(LocalDateTime.of(2026, 11, 30, 9, 0), readings.single().time)
        assertNull(readings.single().visibilityMiles)
        assertNull(readings.single().humidity)
        assertNull(readings.single().pressureInHg)
    }
}

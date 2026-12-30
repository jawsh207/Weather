package app.forecast.weather.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Station observations become readings in app units, oldest first, with missing values kept as null. */
class StationHistoryTest {

    private val eastern = ZoneId.of("America/New_York")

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
            NwsApi.parseStationHistory(features, eastern),
        )
    }

    @Test
    fun temperaturesAreReadInFahrenheit() {
        val withTemp = feature("2026-11-30T09:00:00-05:00", null, null, null).also {
            it.getJSONObject("properties").put("temperature", JSONObject().put("value", -2.8).put("unitCode", "wmoUnit:degC"))
        }
        assertEquals(27, NwsApi.parseStationHistory(JSONArray().put(withTemp), eastern).single().tempF)
        assertNull(NwsApi.parseStationHistory(JSONArray().put(feature("2026-11-30T09:00:00-05:00", null, null, null)), eastern).single().tempF)
    }

    @Test
    fun missingValuesStayNull() {
        val readings = NwsApi.parseStationHistory(JSONArray().put(feature("2026-11-30T09:00:00-05:00", null, null, null)), eastern)
        assertEquals(LocalDateTime.of(2026, 11, 30, 9, 0), readings.single().time)
        assertNull(readings.single().visibilityMiles)
        assertNull(readings.single().humidity)
        assertNull(readings.single().pressureInHg)
    }

    @Test
    fun timesInUtcAreShownInThePlacesZone() {
        val features = JSONArray().put(feature("2026-12-29T20:53:00+00:00", 16093.4, 50.0, 101325.0))
        assertEquals(LocalDateTime.of(2026, 12, 29, 15, 53), NwsApi.parseStationHistory(features, eastern).single().time)
        assertEquals(
            LocalDateTime.of(2026, 12, 29, 12, 53),
            NwsApi.parseStationHistory(features, ZoneId.of("America/Los_Angeles")).single().time,
        )
    }

    /** A reading with a temperature in °C, or none, and the station's wording. */
    private fun reading(stamp: String, celsius: Double?, words: Any = "Cloudy") = feature(stamp, null, null, null).also {
        it.getJSONObject("properties").put("temperature", JSONObject().put("value", celsius ?: JSONObject.NULL))
            .put("textDescription", words)
    }

    private val now = Instant.parse("2026-12-29T21:00:00Z")

    @Test
    fun theNewestReadingWithATemperatureIsCurrent() {
        val features = JSONArray()
            .put(reading("2026-12-29T20:55:00+00:00", null))
            .put(reading("2026-12-29T19:53:00+00:00", 0.0))
            .put(reading("2026-12-29T20:53:00+00:00", 5.0, "Light Rain"))
        val current = NwsApi.latestReading(features, now, eastern)!!
        assertEquals(41, current.tempF)
        assertEquals("Light Rain", current.condition)
    }

    @Test
    fun aReadingWithNoTemperatureIsStillUsedWhenItsAllThereIs() {
        val current = NwsApi.latestReading(JSONArray().put(reading("2026-12-29T20:53:00+00:00", null)), now, eastern)!!
        assertNull(current.tempF)
        assertEquals("Cloudy", current.condition)
    }

    @Test
    fun anOldReadingIsNotCurrent() {
        assertNull(NwsApi.latestReading(JSONArray().put(reading("2026-12-29T15:53:00+00:00", 5.0)), now, eastern))
        assertNull(NwsApi.latestReading(JSONArray(), now, eastern))
    }

    @Test
    fun aMissingDescriptionIsEmptyRatherThanTheWordNull() {
        val features = JSONArray().put(reading("2026-12-29T20:53:00+00:00", 5.0, JSONObject.NULL))
        assertEquals("", NwsApi.latestReading(features, now, eastern)!!.condition)
    }
}

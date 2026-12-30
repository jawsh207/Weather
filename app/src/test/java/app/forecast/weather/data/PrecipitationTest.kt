package app.forecast.weather.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/** Adds up NWS grid rain and snow for a window of hours, and formats the totals. */
class PrecipitationTest {

    private val from = Instant.parse("2026-11-30T05:00:00Z")

    @Test
    fun amountsInsideTheWindowAreSummedAndConvertedToInches() {
        val props = JSONObject(
            """{"quantitativePrecipitation":{"values":[
                {"validTime":"2026-11-30T05:00:00+00:00/PT1H","value":2.54},
                {"validTime":"2026-11-30T06:00:00+00:00/PT1H","value":null},
                {"validTime":"2026-12-02T00:00:00+00:00/PT1H","value":25.4}]},
              "snowfallAmount":{"values":[
                {"validTime":"2026-11-30T05:00:00+00:00/PT2H","value":25.4}]}}"""
        )
        val p = NwsApi.parsePrecipitation(props, from, 24)
        assertEquals(0.1, p.liquidInches!!, 1e-9)
        assertEquals(1.0, p.snowInches!!, 1e-9)
        assertEquals(24, p.hours)
    }

    @Test
    fun aMissingLayerGivesNoFigure() {
        val p = NwsApi.parsePrecipitation(JSONObject("""{}"""), from, 24)
        assertNull(p.liquidInches)
        assertNull(p.snowInches)
    }

    @Test
    fun amountsFormatForTheChosenUnits() {
        assertEquals("0.10 in", formatPrecip(Units.Imperial, 0.1))
        assertEquals("25.4 mm", formatPrecip(Units.Metric, 1.0))
        assertEquals("--", formatPrecip(Units.Imperial, null))
    }

    @Test
    fun iceIsReadAndMissingIceGivesNoFigure() {
        val props = JSONObject(
            """{"iceAccumulation":{"uom":"wmoUnit:mm","values":[
                {"validTime":"2026-11-30T05:00:00+00:00/PT6H","value":2.54}]}}"""
        )
        assertEquals(0.1, NwsApi.parsePrecipitation(props, from, 24).iceInches!!, 1e-9)
        assertEquals(null, NwsApi.parsePrecipitation(JSONObject("{}"), from, 24).iceInches)
    }

    @Test
    fun aLayerGivenInInchesIsNotConverted() {
        val props = JSONObject(
            """{"quantitativePrecipitation":{"uom":"wmoUnit:in","values":[
                {"validTime":"2026-11-30T05:00:00+00:00/PT1H","value":0.25}]}}"""
        )
        assertEquals(0.25, NwsApi.parsePrecipitation(props, from, 24).liquidInches!!, 1e-9)
    }

    @Test
    fun rainAlreadyFallingCountsForTheHoursLeft() {
        // Six hours that began three hours ago, and six that run three hours past the end.
        val props = JSONObject(
            """{"quantitativePrecipitation":{"uom":"wmoUnit:mm","values":[
                {"validTime":"2026-11-30T02:00:00+00:00/PT6H","value":25.4},
                {"validTime":"2026-12-01T02:00:00+00:00/PT6H","value":50.8},
                {"validTime":"2026-11-29T20:00:00+00:00/PT6H","value":25.4}]}}"""
        )
        assertEquals(1.5, NwsApi.parsePrecipitation(props, from, 24).liquidInches!!, 1e-9)
    }
}

package app.forecast.weather.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/**
 * Unit tests for the parsing and mapping that doesn't need a phone: the National Weather Service
 * periods, the wording-to-icon rules, the category bands and the EPA UV field lookup.
 */
class ForecastParsingTest {

    /** Three periods: a day, its night, and the next day, shaped like the NWS forecast response. */
    private val periods = JSONArray(
        """[
          {"number":1,"startTime":"2026-11-30T06:00:00-05:00","isDaytime":true,"temperature":52,
           "temperatureUnit":"F","probabilityOfPrecipitation":{"unitCode":"wmoUnit:percent","value":20},
           "windSpeed":"5 to 10 mph","shortForecast":"Mostly Sunny"},
          {"number":2,"startTime":"2026-11-30T18:00:00-05:00","isDaytime":false,"temperature":38,
           "temperatureUnit":"F","probabilityOfPrecipitation":{"unitCode":"wmoUnit:percent","value":null},
           "windSpeed":"3 mph","shortForecast":"Mostly Clear"},
          {"number":3,"startTime":"2026-12-01T06:00:00-05:00","isDaytime":true,"temperature":55,
           "temperatureUnit":"F","probabilityOfPrecipitation":{"unitCode":"wmoUnit:percent","value":null},
           "windSpeed":"5 mph","shortForecast":"Rain Showers Likely"}
        ]"""
    )

    @Test
    fun dailyPairsEachDayWithItsNight() {
        val days = NwsApi.parseDaily(periods)
        assertEquals(2, days.size)
        assertEquals(LocalDate.of(2026, 11, 30), days[0].date)
        assertEquals(52, days[0].high)
        assertEquals(38, days[0].low)
        assertEquals(20, days[0].precipChance)
    }

    @Test
    fun dayWithoutNightHasNoLow() {
        val days = NwsApi.parseDaily(periods)
        assertNull(days[1].low)
        assertEquals(55, days[1].high)
        assertEquals(WeatherKind.Rain, days[1].kind)
    }

    @Test
    fun hourlyKeepsTheLimitAndReadsWindAndRain() {
        val hours = NwsApi.parseHourly(periods, 2)
        assertEquals(2, hours.size)
        assertEquals(6, hours[0].time.hour)
        assertEquals(52, hours[0].tempF)
        assertEquals(10, hours[0].windMph)
        assertEquals(20, hours[0].precipChance)
        assertNull(hours[1].precipChance)
    }

    @Test
    fun hoursAfterSunsetAreNight() {
        // Brewer, Maine, on 1 December: the sun sets just before 4 PM.
        assertEquals(false, NwsApi.isSunUp("2026-12-01T17:00:00-05:00", 44.80, -68.76))
        assertEquals(false, NwsApi.isSunUp("2026-12-01T16:00:00-05:00", 44.80, -68.76))
        assertEquals(true, NwsApi.isSunUp("2026-12-01T12:00:00-05:00", 44.80, -68.76))
        assertEquals(false, NwsApi.isSunUp("2026-12-01T06:00:00-05:00", 44.80, -68.76))
    }

    @Test
    fun wordingBecomesAKind() {
        assertEquals(WeatherKind.Storm, kindOf("Thunderstorms", isDaytime = true))
        assertEquals(WeatherKind.Cloudy, kindOf("Mostly Cloudy", isDaytime = true))
        assertEquals(WeatherKind.Rain, kindOf("Chance Showers", isDaytime = true))
        assertEquals(WeatherKind.Fog, kindOf("Patchy Fog", isDaytime = true))
        assertEquals(WeatherKind.PartlyCloudy, kindOf("Mostly Sunny", isDaytime = true))
        assertEquals(WeatherKind.ClearNight, kindOf("Clear", isDaytime = false))
        assertEquals(WeatherKind.PartlyCloudyNight, kindOf("Mostly Clear", isDaytime = false))
        assertEquals(WeatherKind.Sunny, kindOf("Sunny", isDaytime = true))
    }

    @Test
    fun airQualityBandsStartAtTheEpaBreakpoints() {
        assertEquals("Good", aqiCategory(50))
        assertEquals("Moderate", aqiCategory(51))
        assertEquals("Very unhealthy", aqiCategory(201))
        assertEquals("Hazardous", aqiCategory(301))
    }

    @Test
    fun uvBandsAndCompassPoints() {
        assertEquals("Low", uvCategory(2))
        assertEquals("Moderate", uvCategory(3))
        assertEquals("Extreme", uvCategory(11))
        assertEquals("NW", compassPoint(315.0))
        assertEquals("N", compassPoint(359.0))
        assertEquals("E", compassPoint(90.0))
    }

    @Test
    fun epaUvReadsTheNamedFieldOrTheFirstNumericUvField() {
        assertEquals(7, EpaUvApi.uvValue(JSONObject("""{"CITY":"Reston","UV_VALUE":7}""")))
        assertEquals(5, EpaUvApi.uvValue(JSONObject("""{"DATE":"2026-11-30","UVINDEX":5.4}""")))
        assertNull(EpaUvApi.uvValue(JSONObject("""{"CITY":"Reston"}""")))
    }
}

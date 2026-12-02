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
           "windSpeed":"5 to 10 mph","windDirection":"NW","relativeHumidity":{"unitCode":"wmoUnit:percent","value":81},
           "dewpoint":{"unitCode":"wmoUnit:degC","value":-1.1},"shortForecast":"Mostly Sunny","detailedForecast":"Mostly sunny, with a high near 52."},
          {"number":2,"startTime":"2026-11-30T18:00:00-05:00","isDaytime":false,"temperature":38,
           "temperatureUnit":"F","probabilityOfPrecipitation":{"unitCode":"wmoUnit:percent","value":null},
           "windSpeed":"3 mph","shortForecast":"Mostly Clear","detailedForecast":"Mostly clear, with a low around 38."},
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
        assertEquals("Mostly sunny, with a high near 52.", days[0].dayText)
        assertEquals("Mostly clear, with a low around 38.", days[0].nightText)
        assertEquals(WindRange("NW", 5, 10), days[0].dayWind)
        assertEquals(WindRange(null, 3, 3), days[0].nightWind)
        assertNull(days[1].dayText)
        assertNull(days[1].nightText)
    }

    @Test
    fun eachDayKeepsItsNightSkyAndChanceApart() {
        val days = NwsApi.parseDaily(periods)
        assertEquals("Mostly Sunny", days[0].dayCondition)
        assertEquals("Mostly Clear", days[0].nightCondition)
        assertEquals(WeatherKind.PartlyCloudyNight, days[0].nightKind)
        assertEquals(20, days[0].dayChance)
        assertNull(days[0].nightChance)
        // The last day has no night period yet.
        assertEquals("Rain Showers Likely", days[1].dayCondition)
        assertNull(days[1].nightCondition)
        assertNull(days[1].nightKind)
    }

    @Test
    fun aListThatStartsAtNightGivesTheFirstDayOnlyItsNight() {
        val tonight = JSONArray(
            """[{"number":1,"startTime":"2026-12-01T18:00:00-05:00","isDaytime":false,"temperature":30,
               "temperatureUnit":"F","probabilityOfPrecipitation":{"unitCode":"wmoUnit:percent","value":40},
               "windSpeed":"5 mph","shortForecast":"Light Snow Likely"}]"""
        )
        val day = NwsApi.parseDaily(tonight).single()
        assertNull(day.high)
        assertNull(day.dayCondition)
        assertNull(day.dayChance)
        assertEquals("Light Snow Likely", day.nightCondition)
        assertEquals(WeatherKind.Snow, day.nightKind)
        assertEquals(40, day.nightChance)
    }

    @Test
    fun gustsAreReadInMphWithTheirSpan() {
        val props = JSONObject(
            """{"windGust":{"uom":"wmoUnit:km_h-1","values":[
              {"validTime":"2026-12-01T21:00:00+00:00/PT3H","value":40.0},
              {"validTime":"2026-12-02T00:00:00+00:00/PT1H","value":null}
            ]}}"""
        )
        val gusts = NwsApi.parseGusts(props)
        assertEquals(1, gusts.size)
        assertEquals(java.time.Instant.parse("2026-12-01T21:00:00Z"), gusts[0].first)
        assertEquals(java.time.Instant.parse("2026-12-02T00:00:00Z"), gusts[0].second)
        assertEquals(25, gusts[0].third)
        assertEquals(emptyList<Any>(), NwsApi.parseGusts(JSONObject("{}")))
    }

    @Test
    fun thunderAndVisibilityAreRead() {
        val props = JSONObject(
            """{"probabilityOfThunder":{"uom":"wmoUnit:percent","values":[{"validTime":"2026-12-01T21:00:00+00:00/PT1H","value":20}]},
               "visibility":{"uom":"wmoUnit:m","values":[{"validTime":"2026-12-01T21:00:00+00:00/PT1H","value":1609.34}]}}"""
        )
        assertEquals(20, NwsApi.parseThunder(props).single().third)
        assertEquals(1609, NwsApi.parseVisibility(props).single().third)
    }

    @Test
    fun feelsLikeAndCloudCoverAreRead() {
        val props = JSONObject(
            """{"apparentTemperature":{"uom":"wmoUnit:degC","values":[{"validTime":"2026-12-01T21:00:00+00:00/PT1H","value":-5.0}]},
               "skyCover":{"uom":"wmoUnit:percent","values":[{"validTime":"2026-12-01T21:00:00+00:00/PT2H","value":64.6}]}}"""
        )
        assertEquals(23, NwsApi.parseFeelsLike(props).single().third)
        val cloud = NwsApi.parseCloudCover(props).single()
        assertEquals(65, cloud.third)
        assertEquals(java.time.Instant.parse("2026-12-01T23:00:00Z"), cloud.second)
    }

    @Test
    fun dayWithoutNightHasNoLow() {
        val days = NwsApi.parseDaily(periods)
        assertNull(days[1].low)
        assertEquals(55, days[1].high)
        assertEquals(WeatherKind.Showers, days[1].kind)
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
        assertEquals("NW", hours[0].windDirection)
        assertEquals(81, hours[0].humidity)
        assertEquals(30, hours[0].dewPointF)
        assertNull(hours[1].humidity)
    }

    @Test
    fun hoursAfterSunsetAreNight() {
        // Brewer, Maine, on 1 December: the sun sets just before 4 PM.
        assertEquals(false, NwsApi.isSunUp("2026-12-01T17:00:00-05:00", 44.80, -68.76))
        assertEquals(false, NwsApi.isSunUp("2026-12-01T16:00:00-05:00", 44.80, -68.76))
        assertEquals(true, NwsApi.isSunUp("2026-12-01T12:00:00-05:00", 44.80, -68.76))
        assertEquals(false, NwsApi.isSunUp("2026-12-01T06:00:00-05:00", 44.80, -68.76))
        // Sunrise in Bangor on December 21 is about 7:07, so the 7 AM hour is mostly daylight.
        assertEquals(false, NwsApi.isSunUp("2026-12-21T07:00:00-05:00", 44.80, -68.76))
        assertEquals(true, NwsApi.isSunUp("2026-12-21T07:00:00-05:00", 44.80, -68.76, minutesIn = 30))
    }

    @Test
    fun wordingBecomesAKind() {
        assertEquals(WeatherKind.Storm, kindOf("Thunderstorms", isDaytime = true))
        assertEquals(WeatherKind.MostlyCloudy, kindOf("Mostly Cloudy", isDaytime = true))
        assertEquals(WeatherKind.Showers, kindOf("Chance Showers", isDaytime = true))
        assertEquals(WeatherKind.Fog, kindOf("Patchy Fog", isDaytime = true))
        assertEquals(WeatherKind.PartlyCloudy, kindOf("Mostly Sunny", isDaytime = true))
        assertEquals(WeatherKind.ClearNight, kindOf("Clear", isDaytime = false))
        assertEquals(WeatherKind.PartlyCloudyNight, kindOf("Mostly Clear", isDaytime = false))
        assertEquals(WeatherKind.Sunny, kindOf("Sunny", isDaytime = true))
    }

    @Test
    fun wintryAndOtherWeatherGetsItsOwnKind() {
        fun day(text: String) = kindOf(text, isDaytime = true)
        fun night(text: String) = kindOf(text, isDaytime = false)
        assertEquals(WeatherKind.FreezingRain, day("Freezing Rain"))
        assertEquals(WeatherKind.FreezingRain, day("Chance Freezing Drizzle"))
        assertEquals(WeatherKind.Sleet, day("Sleet Likely"))
        assertEquals(WeatherKind.Sleet, day("Wintry Mix"))
        assertEquals(WeatherKind.RainAndSnow, day("Rain And Snow Likely"))
        assertEquals(WeatherKind.RainAndSnow, night("Mostly Cloudy then Chance Rain And Snow"))
        assertEquals(WeatherKind.Hail, day("Hail"))
        assertEquals(WeatherKind.Storm, day("Showers And Thunderstorms Likely"))
        assertEquals(WeatherKind.Snow, day("Snow Likely"))
        assertEquals(WeatherKind.Snow, day("Blowing Snow"))
        assertEquals(WeatherKind.SnowShowers, day("Snow Showers"))
        assertEquals(WeatherKind.SnowShowersNight, night("Chance Light Snow"))
        assertEquals(WeatherKind.Drizzle, day("Patchy Drizzle"))
        assertEquals(WeatherKind.Rain, day("Rain Likely"))
        assertEquals(WeatherKind.ShowersNight, night("Slight Chance Rain Showers"))
        assertEquals(WeatherKind.Haze, day("Areas Of Smoke"))
        assertEquals(WeatherKind.Haze, day("Haze"))
        assertEquals(WeatherKind.HazeNight, night("Areas Of Smoke"))
        assertEquals(WeatherKind.Fog, night("Freezing Fog"))
        assertEquals(WeatherKind.MostlyCloudyNight, night("Mostly Cloudy"))
        assertEquals(WeatherKind.Cloudy, day("Cloudy"))
        assertEquals(WeatherKind.PartlyCloudy, day("Partly Sunny"))
    }

    @Test
    fun aDrySkyTurnsWindyInStrongWind() {
        assertEquals(WeatherKind.Windy, kindOf("Mostly Cloudy and Windy", isDaytime = true))
        assertEquals(WeatherKind.Windy, kindOf("Sunny", isDaytime = true, windMph = WINDY_MPH))
        assertEquals(WeatherKind.Sunny, kindOf("Sunny", isDaytime = true, windMph = WINDY_MPH - 1))
        // Wind doesn't hide rain or snow.
        assertEquals(WeatherKind.Rain, kindOf("Rain", isDaytime = true, windMph = 40))
    }

    @Test
    fun everyKindWithASunOrMoonHasATwin() {
        for (kind in WeatherKind.entries) {
            assertEquals(kind.byDay(), kind.byNight().byDay())
            assertEquals(kind.byNight(), kind.byDay().byNight())
        }
        assertEquals(WeatherKind.ShowersNight, kindAt(WeatherKind.Showers, isDay = false))
        assertEquals(WeatherKind.MostlyCloudy, kindAt(WeatherKind.MostlyCloudyNight, isDay = true))
        assertEquals(WeatherKind.Rain, kindAt(WeatherKind.Rain, isDay = false))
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

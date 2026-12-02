package app.forecast.weather.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** The nights built from grid data for days the period list ends before the night of. */
class GridNightsTest {

    private val eastern = ZoneId.of("America/New_York")

    /**
     * Grid data for the night of December 8 in New York (23:00 to 11:00 UTC): cloudy all night,
     * dry until 1 AM, then a chance of light rain and snow. The chance of rain peaks at 40%.
     */
    private val props = JSONObject(
        """{
          "skyCover":{"uom":"wmoUnit:percent","values":[
            {"validTime":"2026-12-08T20:00:00+00:00/PT18H","value":80}
          ]},
          "probabilityOfPrecipitation":{"uom":"wmoUnit:percent","values":[
            {"validTime":"2026-12-08T20:00:00+00:00/PT6H","value":10},
            {"validTime":"2026-12-09T02:00:00+00:00/PT6H","value":40},
            {"validTime":"2026-12-09T08:00:00+00:00/PT6H","value":20}
          ]},
          "weather":{"values":[
            {"validTime":"2026-12-08T20:00:00+00:00/PT10H","value":[{"coverage":null,"weather":null,"intensity":null}]},
            {"validTime":"2026-12-09T06:00:00+00:00/PT8H","value":[
              {"coverage":"chance","weather":"rain","intensity":"light"},
              {"coverage":"chance","weather":"snow","intensity":"light"}
            ]}
          ]}
        }"""
    )

    @Test
    fun aNightIsWordedFromItsSkyThenItsWeather() {
        val night = NwsApi.parseGridNights(props, eastern).getValue(LocalDate.of(2026, 12, 8))
        assertEquals("Mostly Cloudy then Chance Light Rain And Snow", night.condition)
        assertEquals(WeatherKind.RainAndSnow, night.kind)
        assertEquals(40, night.chance)
    }

    @Test
    fun aDryNightInStrongWindIsWindy() {
        val windy = JSONObject(
            """{
              "skyCover":{"uom":"wmoUnit:percent","values":[{"validTime":"2026-12-08T20:00:00+00:00/PT18H","value":20}]},
              "windSpeed":{"uom":"wmoUnit:km_h-1","values":[{"validTime":"2026-12-08T20:00:00+00:00/PT18H","value":45}]}
            }"""
        )
        val night = NwsApi.parseGridNights(windy, eastern).getValue(LocalDate.of(2026, 12, 8))
        assertEquals("Mostly Clear", night.condition)
        assertEquals(WeatherKind.Windy, night.kind)
    }

    @Test
    fun aNightTheGridDoesNotFullyCoverIsLeftOut() {
        val nights = NwsApi.parseGridNights(props, eastern)
        assertTrue(LocalDate.of(2026, 12, 8) in nights)
        assertFalse(LocalDate.of(2026, 12, 7) in nights)
        assertFalse(LocalDate.of(2026, 12, 9) in nights)
    }

    @Test
    fun weatherIsWordedLikeThePeriodList() {
        fun words(json: String) = NwsApi.weatherWords(JSONArray(json))
        assertEquals("Rain And Snow Likely", words("""[{"coverage":"likely","weather":"rain","intensity":null},{"coverage":"likely","weather":"snow","intensity":null}]"""))
        assertEquals("Slight Chance Snow Showers", words("""[{"coverage":"slight_chance","weather":"snow_showers","intensity":null}]"""))
        assertEquals("Areas Of Fog", words("""[{"coverage":"areas","weather":"fog","intensity":null}]"""))
        assertEquals("Light Rain And Heavy Snow", words("""[{"coverage":null,"weather":"rain","intensity":"light"},{"coverage":null,"weather":"snow","intensity":"heavy"}]"""))
        assertNull(words("""[{"coverage":null,"weather":null,"intensity":null}]"""))
    }

    @Test
    fun aSingleHourDoesNotSplitTheNight() {
        assertEquals("Cloudy", NwsApi.nightWording(listOf("Cloudy", "Cloudy", "Chance Rain", "Cloudy", "Cloudy")))
        assertEquals("Cloudy then Rain", NwsApi.nightWording(listOf("Cloudy", "Cloudy", "Rain", "Rain")))
        assertEquals("Mostly Clear", NwsApi.nightSky(30))
    }
}

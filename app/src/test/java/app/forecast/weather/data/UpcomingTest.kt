package app.forecast.weather.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Checks that an older saved forecast moves on with the clock, and the small rules around refreshing it. */
class UpcomingTest {

    private val pacific = ZoneId.of("America/Los_Angeles")

    private fun alert(ends: Instant?) = Alert("Wind Advisory", null, null, null, ends = ends)

    private val forecast = Forecast(
        place = Place(34.05, -118.24, "Los Angeles, CA"),
        current = Current(60, "Clear", WeatherKind.Sunny, null, null, null, null, null, 65, 50),
        hourly = (0L until 36L).map { Hour(LocalDateTime.of(2026, 12, 29, 9, 0).plusHours(it), 60, 0, WeatherKind.Sunny, 5) },
        daily = listOf(
            Day(LocalDate.of(2026, 12, 29), 65, 50, 80, WeatherKind.Sunny),
            Day(LocalDate.of(2026, 12, 30), null, 48, 10, WeatherKind.ClearNight),
            Day(LocalDate.of(2026, 12, 30), 66, 51, 40, WeatherKind.Sunny),
        ),
        alerts = listOf(alert(Instant.parse("2026-12-29T22:00:00Z")), alert(null), alert(Instant.parse("2026-12-31T00:00:00Z"))),
        uvToday = null, airQuality = null, notes = emptyList(),
        fetchedAt = Instant.parse("2026-12-29T17:10:00Z"), zone = pacific,
    )

    @Test
    fun passedHoursAndEndedAlertsAreDropped() {
        // 3:30 PM in Los Angeles.
        val later = forecast.upcoming(Instant.parse("2026-12-29T23:30:00Z"))
        assertEquals(LocalDateTime.of(2026, 12, 29, 15, 0), later.hourly.first().time)
        assertEquals(24, later.hourly.size)
        assertEquals(2, later.alerts.size)
        assertEquals(80, later.chanceToday())
    }

    @Test
    fun daysMoveOnAtThePlacesOwnMidnight() {
        // Past midnight in New York, but still the 29th in Los Angeles.
        assertEquals(LocalDate.of(2026, 12, 29), forecast.upcoming(Instant.parse("2026-12-30T06:00:00Z")).daily.first().date)
        val tomorrow = forecast.upcoming(Instant.parse("2026-12-30T09:00:00Z"))
        assertEquals(LocalDate.of(2026, 12, 30), tomorrow.daily.first().date)
        // The rest of the night and the day itself both count.
        assertEquals(40, tomorrow.chanceToday())
    }

    @Test
    fun aForecastThatHasRunOutIsEmptyRatherThanWrong() {
        val old = forecast.upcoming(Instant.parse("2027-01-05T00:00:00Z"))
        assertTrue(old.hourly.isEmpty() && old.daily.isEmpty())
        assertNull(old.chanceToday())
    }

    @Test
    fun theZoneIsSavedAndMissingInOlderForecasts() {
        assertEquals(pacific, ForecastJson.decode(ForecastJson.encode(forecast)).zone)
        val older = JSONObject(ForecastJson.encode(forecast)).apply { remove("zone") }.toString()
        assertEquals(ZoneId.systemDefault(), ForecastJson.decode(older).zone)
    }

    @Test
    fun aForecastIsFreshForAQuarterOfAnHour() {
        val at = Instant.parse("2026-12-29T17:00:00Z")
        assertTrue(isFresh(at, at.plusSeconds(14 * 60)))
        assertFalse(isFresh(at, at.plusSeconds(15 * 60)))
        // A clock that was set back mustn't stop refreshes.
        assertFalse(isFresh(at, at.minusSeconds(60)))
    }

    @Test
    fun onlyPassingErrorsAreWorthRetrying() {
        assertTrue(HttpException(503, "").isTemporary)
        assertTrue(HttpException(429, "").isTemporary)
        assertFalse(HttpException(404, "").isTemporary)
    }

    @Test
    fun smallMovesStayAtTheSamePlace() {
        assertTrue(isNear(44.8000, -68.7700, 44.8050, -68.7700))
        assertFalse(isNear(44.8000, -68.7700, 44.8200, -68.7700))
        assertFalse(isNear(44.8000, -68.7700, 44.8000, -68.7500))
    }

    @Test
    fun chartPointsFollowTheirTimes() {
        val start = LocalDateTime.of(2026, 12, 29, 0, 0)
        assertEquals(listOf(0f, 0.25f, 1f), timePositions(listOf(start, start.plusHours(1), start.plusHours(4))))
        assertEquals(listOf(0f, 1f), timePositions(listOf(start, start)))
    }

    @Test
    fun nullTextIsMissingRatherThanTheWordNull() {
        val o = JSONObject("""{"instruction":null,"headline":"","event":"Wind Advisory"}""")
        assertNull(o.text("instruction"))
        assertNull(o.text("headline"))
        assertNull(o.text("absent"))
        assertEquals("Wind Advisory", o.text("event"))
    }

    @Test
    fun anOldReadingGivesWayToThisHoursForecast() {
        val f = forecast.copy(
            current = forecast.current.copy(tempF = 40, condition = "Fog", kind = WeatherKind.Fog, pressureInHg = 30.0),
            hourly = forecast.hourly.map { it.copy(tempF = 50 + it.time.hour, condition = "Mostly Sunny") },
        )
        val soon = f.upcoming(f.fetchedAt.plusSeconds(2 * 3600)).current
        assertEquals(40, soon.tempF)
        assertEquals("Fog", soon.condition)
        // Four hours on, 1 PM in Los Angeles: the station's 9 AM fog is long over.
        val later = f.upcoming(f.fetchedAt.plusSeconds(4 * 3600)).current
        assertEquals(63, later.tempF)
        assertEquals("Mostly Sunny", later.condition)
        assertEquals(WeatherKind.Sunny, later.kind)
        assertEquals(65, later.highF)
        assertNull(later.pressureInHg)
    }

    @Test
    fun unusualWordingGetsAFittingIcon() {
        assertEquals(WeatherKind.Rain, kindOf("Unknown Precipitation", isDaytime = true))
        assertEquals(WeatherKind.Storm, kindOf("Squalls", isDaytime = true))
        assertEquals(WeatherKind.Storm, kindOf("Tornado", isDaytime = false))
    }

    @Test
    fun stationTimesFromBeforeTheZoneWasKeptAreLeftOut() {
        val f = forecast.copy(stationHistory = listOf(StationReading(LocalDateTime.of(2026, 12, 29, 9, 0), null, null, null, 60)))
        assertEquals(1, ForecastJson.decode(ForecastJson.encode(f)).stationHistory.size)
        val older = JSONObject(ForecastJson.encode(f)).apply { remove("zone") }.toString()
        assertTrue(ForecastJson.decode(older).stationHistory.isEmpty())
    }
}

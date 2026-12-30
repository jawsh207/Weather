package app.forecast.weather.data

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/** Checks that everything shown reads as it would on a clock at the forecast's place, wherever the phone is. */
class PlaceTimeTest {

    private val eastern = ZoneId.of("America/New_York")
    private val pacific = ZoneId.of("America/Los_Angeles")
    private val today = LocalDate.of(2026, 12, 29)

    /** The time with the narrow space some Java versions put before AM and PM made ordinary. */
    private fun plain(text: String) = text.replace('\u202f', ' ')

    private fun forecast(fetched: String) = Forecast(
        place = Place(34.05, -118.24, "Los Angeles, CA"),
        current = Current(60, "Clear", WeatherKind.Sunny, null, null, null, null, null, highF = 65, lowF = 50),
        hourly = emptyList(),
        daily = listOf(
            Day(today, 65, 50, 0, WeatherKind.Sunny),
            Day(today.plusDays(1), 70, 52, 0, WeatherKind.Sunny),
        ),
        alerts = emptyList(), uvToday = 3, airQuality = AirQuality(42, "Good", "PM2.5", "LA"), notes = emptyList(),
        fetchedAt = Instant.parse(fetched), zone = pacific,
    )

    @Test
    fun sunriseReadsInThePlacesTime() {
        Locale.setDefault(Locale.US)
        val sun = Astronomy.sun(today, 34.05, -118.24)
        // Published times for Los Angeles are 6:57 AM and 4:52 PM.
        assertTrue(plain(placeClock(sun.sunrise!!, pacific)) in listOf("6:56 AM", "6:57 AM", "6:58 AM"))
        assertTrue(plain(placeClock(sun.sunset!!, pacific)) in listOf("4:51 PM", "4:52 PM", "4:53 PM"))
    }

    @Test
    fun theZoneIsNamedOnlyWhenItDiffersFromThePhones() {
        Locale.setDefault(Locale.US)
        val at = Instant.parse("2026-12-29T20:22:00Z")
        assertEquals("PST", zoneLabel(pacific, at, phone = eastern))
        assertNull(zoneLabel(pacific, at, phone = pacific))
        // The same clock under another name is still the same clock.
        assertNull(zoneLabel(ZoneId.of("America/Detroit"), at, phone = eastern))
    }

    @Test
    fun updatedGivesTheDateOnceItsNoLongerToday() {
        Locale.setDefault(Locale.US)
        val f = forecast("2026-12-29T20:22:00Z")
        assertEquals("12:22 PM PST", plain(updatedTime(f, Instant.parse("2026-12-30T07:00:00Z"), phone = eastern)))
        assertEquals("Dec 29, 12:22 PM", plain(updatedTime(f, Instant.parse("2026-12-30T09:00:00Z"), phone = pacific)))
    }

    @Test
    fun yesterdaysFiguresAreNotShownAsTodays() {
        val f = forecast("2026-12-29T20:22:00Z")
        // Past midnight in New York only: still the same day in Los Angeles.
        val sameDay = f.upcoming(Instant.parse("2026-12-30T07:00:00Z"))
        assertEquals(65, sameDay.current.highF)
        assertEquals(3, sameDay.uvToday)
        val nextDay = f.upcoming(Instant.parse("2026-12-30T09:00:00Z"))
        assertEquals(70, nextDay.current.highF)
        assertEquals(52, nextDay.current.lowF)
        assertNull(nextDay.uvToday)
        assertNull(nextDay.airQuality)
    }

    @Test
    fun theEveningHighIsTodaysNotTomorrows() {
        val days = listOf(Day(today, null, 50, 0, WeatherKind.ClearNight), Day(today.plusDays(1), 70, 52, 0, WeatherKind.Sunny))
        fun reading(day: LocalDate, hour: Int, temp: Int) = StationReading(day.atTime(hour, 53), null, null, null, tempF = temp)
        val hours = listOf(Hour(LocalDateTime.of(2026, 12, 29, 19, 0), 58, 0, WeatherKind.ClearNight, 5))
        val readings = listOf(reading(today.minusDays(1), 20, 80), reading(today, 9, 55), reading(today, 14, 66), reading(today, 18, 60))
        assertEquals(66, highToday(days, readings, hours, today))
        // With no reading from the afternoon there's no telling, so it's left out.
        assertNull(highToday(days, readings.filter { it.time.hour != 14 }, hours, today))
        assertEquals(70, highToday(days, readings, hours, today.plusDays(1)))
    }

    @Test
    fun forecastTimesAreTurnedIntoThePlacesZone() {
        val periods = JSONArray(
            """[{"startTime":"2026-12-29T23:00:00-06:00","isDaytime":false,"temperature":30,"temperatureUnit":"F",
                "shortForecast":"Clear","windSpeed":"5 mph","windDirection":"N"}]"""
        )
        // Written in Central time for a place on Eastern time, where it's already the 30th.
        assertEquals(LocalDateTime.of(2026, 12, 30, 0, 0), NwsApi.parseHourly(periods, 1, zone = eastern).single().time)
        assertEquals(LocalDate.of(2026, 12, 30), NwsApi.parseDaily(periods, eastern).single().date)
    }

    @Test
    fun uvForAnotherDayIsNotTodays() {
        val yesterday = JSONArray("""[{"CITY":"BOSTON","DATE":"Dec/28/2026","UV_INDEX":"4","UV_ALERT":"0"}]""")
        assertNull(EpaUvApi.peakFor(yesterday, today))
        val both = JSONArray("""[{"DATE":"Dec/28/2026","UV_INDEX":"4"},{"DATE":"DEC/29/2026","UV_INDEX":"2"}]""")
        assertEquals(EpaUvApi.Peak(2, dated = true), EpaUvApi.peakFor(both, today))
        // A date that can't be read still gives a value, but one that isn't kept for the day.
        assertEquals(EpaUvApi.Peak(3, dated = false), EpaUvApi.peakFor(JSONArray("""[{"DATE":"soon","UV_INDEX":3}]"""), today))
        assertNull(EpaUvApi.peakFor(JSONArray(), today))
    }

    @Test
    fun theUvAlertFlagIsNeverTheIndex() {
        assertEquals(6, EpaUvApi.uvValue(org.json.JSONObject("""{"UV_ALERT":"1","UV_INDEX":"6"}""")))
        assertNull(EpaUvApi.uvValue(org.json.JSONObject("""{"UV_ALERT":"1"}""")))
    }
}

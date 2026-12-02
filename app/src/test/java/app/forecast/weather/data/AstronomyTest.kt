package app.forecast.weather.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Checks the sun and moon calculations against well-known times and phases. */
class AstronomyTest {

    private val newYork = ZoneId.of("America/New_York")

    @Test
    fun sunriseAndSunsetAtNewYorkOnTheSolsticeAreCloseToThePublishedTimes() {
        val sun = Astronomy.sun(LocalDate.of(2024, 6, 21), 40.7128, -74.0060)
        val rise = sun.sunrise!!.atZone(newYork)
        val set = sun.sunset!!.atZone(newYork)
        assertWithin(ZonedDateTime.of(2024, 6, 21, 5, 25, 0, 0, newYork), rise, 6)
        assertWithin(ZonedDateTime.of(2024, 6, 21, 20, 31, 0, 0, newYork), set, 6)
    }

    @Test
    fun firstLightAndTheGoldenHourBracketSunriseAndSunset() {
        val date = LocalDate.of(2026, 12, 1)
        val sun = Astronomy.sun(date, 44.80, -68.76)
        val light = Astronomy.sunAt(date, 44.80, -68.76, -6.0)
        val golden = Astronomy.sunAt(date, 44.80, -68.76, 6.0)
        // First light comes about half an hour before sunrise in Maine in December, and last light after sunset.
        val dawnGap = Duration.between(light.sunrise, sun.sunrise).toMinutes()
        assertTrue("dawn gap $dawnGap", dawnGap in 25..40)
        assertTrue(light.sunset!!.isAfter(sun.sunset))
        // The sun climbs to 6° after sunrise and drops below it before sunset.
        assertTrue(golden.sunrise!!.isAfter(sun.sunrise) && golden.sunset!!.isBefore(sun.sunset))
    }

    @Test
    fun nextFullAndNewMoonMatchThePublishedTimes() {
        val from = Instant.parse("2026-12-01T17:00:00Z")
        // Published: full moon 24 Dec 2026 01:28 UTC, new moon 9 Dec 2026 00:52 UTC.
        assertWithin(ZonedDateTime.parse("2026-12-24T01:28:00Z"), Astronomy.nextPhase(from, Astronomy.FULL).atZone(ZoneId.of("UTC")), 5)
        assertWithin(ZonedDateTime.parse("2026-12-09T00:52:00Z"), Astronomy.nextPhase(from, Astronomy.NEW).atZone(ZoneId.of("UTC")), 5)
    }

    @Test
    fun solarNoonInMaineInDecemberIsLowAndBeforeMidday() {
        val noon = Astronomy.noon(LocalDate.of(2026, 12, 1), 44.80, -68.76)
        val local = noon.time.atZone(newYork)
        // Brewer is east of the time zone's middle, so the sun peaks well before 12:00.
        assertWithin(ZonedDateTime.of(2026, 12, 1, 11, 24, 0, 0, newYork), local, 3)
        assertTrue("elevation ${noon.elevation}", noon.elevation in 22.0..24.0)
    }

    @Test
    fun aPolarDayHasNoSunrise() {
        val sun = Astronomy.sun(LocalDate.of(2026, 6, 21), 78.0, 15.0)
        assertNull(sun.sunrise)
        assertNull(sun.sunset)
    }

    @Test
    fun theNewMoonOf2000IsNewAndDark() {
        val moon = Astronomy.moon(Instant.parse("2000-01-06T18:14:00Z"))
        assertEquals("New moon", moon.name)
        assertEquals(0, moon.illumination)
    }

    @Test
    fun aFortnightLaterTheMoonIsFullAndLit() {
        val moon = Astronomy.moon(Instant.parse("2000-01-21T04:40:00Z"))
        assertEquals("Full moon", moon.name)
        assertTrue(moon.illumination >= 98)
    }

    private fun assertWithin(expected: ZonedDateTime, actual: ZonedDateTime, minutes: Long) {
        val gap = Duration.between(expected, actual).abs()
        assertTrue("was $actual, expected about $expected", gap.toMinutes() <= minutes)
    }
}

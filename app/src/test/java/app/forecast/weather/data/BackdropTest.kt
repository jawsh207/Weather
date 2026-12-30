package app.forecast.weather.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/** The sky choice: which motif each sky gets, and whether the sun is up at the place. */
class BackdropTest {

    private fun forecast(kind: WeatherKind) = Forecast(
        place = Place(40.7128, -74.0060, "New York, NY"),
        current = Current(
            tempF = 70, condition = "Clear", kind = kind, humidity = null, windMph = null,
            windDirection = null, pressureInHg = null, visibilityMiles = null, highF = null, lowF = null,
        ),
        hourly = emptyList(),
        daily = emptyList(),
        alerts = emptyList(),
        uvToday = null,
        airQuality = null,
        notes = emptyList(),
        fetchedAt = Instant.parse("2026-06-21T16:00:00Z"),
        zone = ZoneId.of("America/New_York"),
    )

    @Test
    fun sunnyDaysGetTheSunAndClearNightsGetStars() {
        assertEquals(Motif.Sun, backdropFor(WeatherKind.Sunny, isDay = true).motif)
        assertEquals(Motif.Stars, backdropFor(WeatherKind.ClearNight, isDay = false).motif)
    }

    @Test
    fun cloudySkiesAreDarkerAtNight() {
        assertNotEquals(backdropFor(WeatherKind.PartlyCloudy, true).top, backdropFor(WeatherKind.PartlyCloudy, false).top)
    }

    @Test
    fun nowMatchesTheCurrentConditionsAndTheSun() {
        // A moon-lit forecast hour, read a little after sunrise in New York (about 5:25 AM EDT).
        val hour = Hour(java.time.LocalDateTime.of(2026, 6, 21, 5, 0), 62, 10, WeatherKind.PartlyCloudyNight, 4,
            condition = "Partly Cloudy", cloudCover = 40)
        val f = forecast(WeatherKind.PartlyCloudyNight).copy(
            current = forecast(WeatherKind.PartlyCloudyNight).current.copy(condition = "Mostly Clear", tempF = 64),
            hourly = listOf(hour),
        )
        val now = nowHour(f, Instant.parse("2026-06-21T09:45:00Z"))!!
        assertEquals(WeatherKind.PartlyCloudy, now.kind)
        assertEquals("Mostly Clear", now.condition)
        assertEquals(64, now.tempF)
        // What the station doesn't report still comes from the forecast hour.
        assertEquals(10, now.precipChance)
        assertEquals(40, now.cloudCover)
    }

    @Test
    fun nowFollowsTheDayOrNightItIsGiven() {
        // A sunny station reading turns to the moon at night, the same as the sky behind it.
        val hour = Hour(java.time.LocalDateTime.of(2026, 6, 21, 21, 0), 70, 0, WeatherKind.Sunny, 4)
        val f = forecast(WeatherKind.Sunny).copy(hourly = listOf(hour))
        assertEquals(WeatherKind.ClearNight, nowHour(f, isDay = false)!!.kind)
        assertEquals(WeatherKind.Sunny, nowHour(f, isDay = true)!!.kind)
        assertEquals(Motif.Stars, backdropFor(f.current.kind, isDay = false).motif)
    }

    @Test
    fun daylightFollowsTheSunAtThePlace() {
        // Midday in New York on 21 June, and midnight on 22 June.
        assertTrue(isDaylight(forecast(WeatherKind.Sunny), Instant.parse("2026-06-21T16:00:00Z")))
        assertFalse(isDaylight(forecast(WeatherKind.ClearNight), Instant.parse("2026-06-22T04:00:00Z")))
    }

    @Test
    fun overcastSkiesHaveTheSunByDayAndTheMoonAtNight() {
        assertEquals(Body.Sun, backdropFor(WeatherKind.Cloudy, isDay = true).body)
        assertEquals(Body.Moon, backdropFor(WeatherKind.Cloudy, isDay = false).body)
        assertEquals(Body.Sun, backdropFor(WeatherKind.PartlyCloudy, isDay = true).body)
        assertEquals(Body.Moon, backdropFor(WeatherKind.PartlyCloudy, isDay = false).body)
    }

    @Test
    fun textOnADarkSkyIsWhiteAndOnALightSkyIsDark() {
        assertEquals(0xFFFFFFFFL, onSkyText(backdropFor(WeatherKind.ClearNight, isDay = false)))
        assertEquals(0xFF14181FL, onSkyText(Backdrop(0xFFF5F5F5L, 0xFFFFFFFFL, Motif.Clouds)))
    }

    @Test
    fun everySkyKindByDayAndNightKeepsItsTextReadable() {
        val failures = mutableListOf<String>()
        for (kind in WeatherKind.values()) {
            for (isDay in listOf(true, false)) {
                val backdrop = backdropFor(kind, isDay)
                val ratio = contrastAcrossBand(backdrop, onSkyText(backdrop))
                if (ratio < 4.5) failures += "$kind day=$isDay ratio=${"%.2f".format(ratio)}"
            }
        }
        assertTrue("Text below 4.5:1 on: $failures", failures.isEmpty())
    }
}

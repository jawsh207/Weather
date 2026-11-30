package app.forecast.weather.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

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
    fun daylightFollowsTheSunAtThePlace() {
        // Midday in New York on 21 June, and midnight on 22 June.
        assertTrue(isDaylight(forecast(WeatherKind.Sunny), Instant.parse("2026-06-21T16:00:00Z")))
        assertFalse(isDaylight(forecast(WeatherKind.ClearNight), Instant.parse("2026-06-22T04:00:00Z")))
    }
}

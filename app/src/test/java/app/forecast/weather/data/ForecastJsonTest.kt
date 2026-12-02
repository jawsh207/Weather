package app.forecast.weather.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

/** A saved forecast must read back as the same forecast, including the values that are null. */
class ForecastJsonTest {

    private val full = Forecast(
        place = Place(44.8, -68.77, "Brewer, ME"),
        current = Current(
            tempF = 44, condition = "Cloudy", kind = WeatherKind.Cloudy, humidity = 89, windMph = 7,
            windDirection = "SE", pressureInHg = 29.89, visibilityMiles = 10.0, highF = 52, lowF = 35, feelsLikeF = 58,
            gustMph = 22, dewPointF = 31, rainLastHourInches = 0.04,
            rainLast3HoursInches = 0.1, rainLast6HoursInches = 0.2,
        ),
        hourly = listOf(
            Hour(
                LocalDateTime.of(2026, 11, 30, 5, 0), 44, 1, WeatherKind.Cloudy, 7, gustMph = 18,
                windDirection = "NW", humidity = 81, dewPointF = 30, feelsLikeF = 38, cloudCover = 90,
                thunderChance = 15, visibilityMiles = 2.5, condition = "Mostly Cloudy",
            ),
            Hour(LocalDateTime.of(2026, 11, 30, 6, 0), 44, null, WeatherKind.Snow, null),
        ),
        daily = listOf(
            Day(LocalDate.of(2026, 11, 30), 52, 35, 99, WeatherKind.Rain, dayText = "Rain. High near 52.", nightText = "Cloudy. Low around 35.",
                dayWind = WindRange("NW", 10, 15), nightWind = WindRange(null, 5, 5),
                dayCondition = "Rain", nightCondition = "Mostly Cloudy", nightKind = WeatherKind.Cloudy,
                dayChance = 99, nightChance = 30),
            Day(LocalDate.of(2026, 12, 1), null, 31, null, WeatherKind.Fog),
        ),
        alerts = listOf(
            Alert(
                "Wind Advisory", "Gusts to 40 mph", "Moderate", "Strong winds.",
                instruction = "Secure outdoor objects.", area = "Penobscot; Hancock",
                ends = Instant.parse("2026-12-02T11:00:00Z"),
                urgency = "Expected", certainty = "Likely", onset = Instant.parse("2026-12-01T23:00:00Z"),
            ),
        ),
        uvToday = 3,
        airQuality = AirQuality(42, "Good", "PM2.5", "Bangor"),
        notes = listOf("Add an AirNow key to see air quality."),
        fetchedAt = Instant.parse("2026-11-30T10:00:00Z"),
        precipitation = Precipitation(0.12, 1.0, 24, iceInches = 0.05),
        stationHistory = listOf(
            StationReading(LocalDateTime.of(2026, 11, 30, 9, 0), 10.0, 80, 29.9, tempF = 41),
            StationReading(LocalDateTime.of(2026, 11, 30, 10, 0), null, null, null),
        ),
    )

    @Test
    fun aFullForecastReadsBackUnchanged() {
        assertEquals(full, ForecastJson.decode(ForecastJson.encode(full)))
    }

    @Test
    fun missingValuesStayMissing() {
        val sparse = full.copy(
            current = full.current.copy(tempF = null, humidity = null, windDirection = null, pressureInHg = null),
            uvToday = null,
            airQuality = null,
            alerts = emptyList(),
            notes = emptyList(),
        )
        assertEquals(sparse, ForecastJson.decode(ForecastJson.encode(sparse)))
    }
}

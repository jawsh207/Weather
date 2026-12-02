package app.forecast.weather.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

/** The pressure tendency and the rain timing line, from station readings and forecast hours. */
class OutlookTest {

    private val nine = LocalDateTime.of(2026, 12, 1, 9, 0)

    private fun reading(minutesAfterNine: Long, inHg: Double?) =
        StationReading(nine.plusMinutes(minutesAfterNine), null, null, inHg)

    @Test
    fun pressureTrendComparesWithThreeHoursEarlier() {
        assertEquals(PressureTrend.Steady, pressureTendency(listOf(reading(0, 30.00), reading(180, 30.01)))!!.trend)
        assertEquals(PressureTrend.Rising, pressureTendency(listOf(reading(0, 30.00), reading(180, 30.03)))!!.trend)
        assertEquals(PressureTrend.FallingQuickly, pressureTendency(listOf(reading(0, 30.00), reading(170, 29.90)))!!.trend)
        assertEquals(PressureTrend.Falling, pressureTendency(listOf(reading(0, 30.00), reading(60, 29.99), reading(180, 29.97)))!!.trend)
    }

    @Test
    fun noReadingNearThreeHoursAgoGivesNoTrend() {
        assertNull(pressureTendency(listOf(reading(0, 30.00), reading(60, 30.02))))
        assertNull(pressureTendency(emptyList()))
    }

    private fun hours(vararg chances: Int, kind: WeatherKind = WeatherKind.Rain) =
        chances.mapIndexed { i, c -> Hour(LocalDateTime.of(2026, 12, 1, 22, 0).plusHours(i.toLong()), 40, c, kind, null) }

    @Test
    fun rainTimingSaysWhenItStartsAndStops() {
        assertEquals("Rain likely from about tomorrow 12 AM.", rainTiming(hours(10, 30, 60, 70)))
        assertEquals("Rain likely until about 11 PM.", rainTiming(hours(80, 10, 0)))
        assertEquals("Snow likely for the next 2 hours.", rainTiming(hours(90, 90, kind = WeatherKind.Snow)))
        assertEquals("Freezing rain likely for the next 2 hours.", rainTiming(hours(90, 90, kind = WeatherKind.FreezingRain)))
        assertEquals("Snow likely for the next 2 hours.", rainTiming(hours(90, 90, kind = WeatherKind.SnowShowersNight)))
        assertEquals("A slight chance of rain in the next 3 hours, up to 30%.", rainTiming(hours(0, 30, 10)))
        assertEquals("No rain expected in the next 2 hours.", rainTiming(hours(0, 10)))
        assertNull(rainTiming(emptyList()))
    }
}

package app.forecast.weather.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Which days the daily list shows. */
class DailyListTest {

    private val today = LocalDate.of(2026, 12, 3)

    /** A day starting [offset] days after today, with a night forecast unless [night] is false. */
    private fun day(offset: Long, night: Boolean = true, high: Int? = 44) = Day(
        date = today.plusDays(offset),
        high = high,
        low = 30,
        precipChance = null,
        kind = WeatherKind.Sunny,
        nightCondition = if (night) "Mostly Clear" else null,
        nightKind = if (night) WeatherKind.ClearNight else null,
    )

    @Test
    fun eveningListDropsTonightAndTheEmptySeventhNight() {
        // Checked in the evening: tonight's low only, six full days, then a day with no night.
        val days = listOf(day(0, high = null)) + (1L..6L).map { day(it) } + day(7, night = false)
        assertEquals((1L..6L).map { today.plusDays(it) }, dailyList(days, today).map { it.date })
    }

    @Test
    fun daytimeListKeepsAllSevenDays() {
        val days = (0L..6L).map { day(it) }
        assertEquals(7, dailyList(days, today).size)
    }

    @Test
    fun forecastSavedBeforeNightSkiesKeepsEveryDay() {
        val days = (0L..6L).map { day(it, night = false) }
        assertEquals(7, dailyList(days, today).size)
    }
}

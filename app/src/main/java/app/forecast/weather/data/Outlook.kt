package app.forecast.weather.data

import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.abs

/**
 * Short outlooks worked out from data the app already has: which way the air pressure is heading
 * and what that tends to mean, and when rain is likely in the next day. Plain functions, so they
 * can be tested on the computer.
 */

/**
 * Which way the pressure has moved over the last three hours, with the plain-words [label] shown
 * on screen and the weather it tends to come before, as barometers have long been read. The
 * [outlook] is a rule of thumb, not a forecast.
 */
enum class PressureTrend(val label: String, val outlook: String) {
    RisingQuickly("Rising quickly", "Clearing skies, often with gusty wind."),
    Rising("Rising", "Settled or improving weather."),
    Steady("Steady", "Little change in the weather."),
    Falling("Falling", "Clouds and unsettled weather may be on the way."),
    FallingQuickly("Falling quickly", "A storm or a front may be coming soon."),
}

/** The [trend] and how much the pressure changed, in inches of mercury, over about three hours. */
data class PressureTendency(val trend: PressureTrend, val changeInHg: Double)

/** Below this change over three hours, in inches of mercury, the pressure counts as steady. */
private const val STEADY_INHG = 0.02

/** At or above this change over three hours, in inches of mercury, the pressure is moving quickly. */
private const val QUICK_INHG = 0.06

/**
 * The pressure tendency from the station's [readings] (oldest first): the latest reading against
 * the one nearest three hours before it. Meteorologists measure the tendency over three hours.
 * Null when there's no reading within 45 minutes of that time.
 */
fun pressureTendency(readings: List<StationReading>): PressureTendency? {
    val withPressure = readings.filter { it.pressureInHg != null }
    val latest = withPressure.lastOrNull() ?: return null
    val target = latest.time.minusHours(3)
    val earlier = withPressure
        .minByOrNull { abs(Duration.between(target, it.time).toMinutes()) }
        ?.takeIf { abs(Duration.between(target, it.time).toMinutes()) <= 45 }
        ?: return null
    val change = latest.pressureInHg!! - earlier.pressureInHg!!
    val trend = when {
        change >= QUICK_INHG -> PressureTrend.RisingQuickly
        change >= STEADY_INHG -> PressureTrend.Rising
        change <= -QUICK_INHG -> PressureTrend.FallingQuickly
        change <= -STEADY_INHG -> PressureTrend.Falling
        else -> PressureTrend.Steady
    }
    return PressureTendency(trend, change)
}

/** At or above this chance, as a percentage, an hour counts as likely to be wet. */
private const val LIKELY_PERCENT = 50

/** At or above this chance, as a percentage, a dry day still gets a "slight chance" line. */
private const val SLIGHT_PERCENT = 20

/**
 * One line on when rain (or snow, or storms) is likely in [hours], the forecast hours from now:
 * when it should start, when it should stop, or that none is expected. Null when there are no hours.
 */
fun rainTiming(hours: List<Hour>): String? {
    if (hours.isEmpty()) return null
    val wet = hours.map { (it.precipChance ?: 0) >= LIKELY_PERCENT }
    val first = hours.first().time.toLocalDate()
    fun at(hour: Hour): String =
        (if (hour.time.toLocalDate() != first) "tomorrow " else "") + hourOfDay(hour.time.hour)
    fun what(hour: Hour): String = when (hour.kind.byDay()) {
        WeatherKind.Snow, WeatherKind.SnowShowers -> "Snow"
        WeatherKind.Storm -> "Storms"
        WeatherKind.Hail -> "Hail"
        WeatherKind.Sleet -> "Sleet"
        WeatherKind.FreezingRain -> "Freezing rain"
        WeatherKind.RainAndSnow -> "Rain and snow"
        else -> "Rain"
    }
    if (wet.first()) {
        val end = wet.indexOfFirst { !it }
        return if (end == -1) "${what(hours.first())} likely for the next ${hours.size} hours."
        else "${what(hours.first())} likely until about ${at(hours[end])}."
    }
    val start = wet.indexOfFirst { it }
    if (start >= 0) return "${what(hours[start])} likely from about ${at(hours[start])}."
    val most = hours.maxOf { it.precipChance ?: 0 }
    return if (most >= SLIGHT_PERCENT) "A slight chance of rain in the next ${hours.size} hours, up to $most%."
    else "No rain expected in the next ${hours.size} hours."
}

/** An hour of the day on a 12-hour clock, such as "3 PM" or "12 AM". */
private fun hourOfDay(hour: Int): String {
    val twelve = if (hour % 12 == 0) 12 else hour % 12
    return "$twelve ${if (hour < 12) "AM" else "PM"}"
}

/**
 * Where each of [times] falls between the first and the last, from 0 to 1, for placing points along a
 * chart. Station readings come at uneven times, so spacing them evenly would stretch some hours and
 * squeeze others. Evenly spaced when the times are all the same.
 */
fun timePositions(times: List<LocalDateTime>): List<Float> {
    if (times.size < 2) return times.map { 0f }
    val whole = Duration.between(times.first(), times.last()).toMinutes()
    return times.mapIndexed { i, time ->
        if (whole <= 0) i / (times.size - 1f)
        else (Duration.between(times.first(), time).toMinutes().toFloat() / whole).coerceIn(0f, 1f)
    }
}

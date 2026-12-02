package app.forecast.weather.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Sunrise, sunset and the moon's phase, worked out on the phone from a place and a date. Nothing
 * is fetched, so these cards still work offline. Sunrise and sunset use the NOAA solar equations
 * (within a minute or two); the moon uses a mean lunar cycle (within about a day), which is good
 * enough for the phase name and the percentage lit.
 */
object Astronomy {

    /** Sunrise and sunset in UTC for one day. Both are null on days with no sunrise or no sunset. */
    data class SunTimes(val sunrise: Instant?, val sunset: Instant?)

    /** The moon's phase name and how much of its disc is lit, as a percentage. */
    /** The moon now: its phase name, how much of its face is lit, and [age], the fraction of the cycle since new moon (0 at new moon). */
    data class MoonPhase(val name: String, val illumination: Int, val age: Double)

    // 90.833 degrees is the zenith at which the sun's edge touches the horizon, counting the bending
    // of light by the air.
    /** The sunrise and sunset at ([lat], [lon]) on [date], in the place's solar time. */
    fun sun(date: LocalDate, lat: Double, lon: Double): SunTimes = crossings(date, lat, lon, 90.833)

    /**
     * The morning and evening times on [date] when the sun's centre is [elevation] degrees above the
     * horizon at ([lat], [lon]); negative is below it. Returned as [SunTimes], with the morning time
     * as the sunrise and the evening one as the sunset. Both are null when the sun never reaches that
     * height that day, or never drops below it. For example -6 gives first and last light, and 6 the
     * edges of the golden hour.
     */
    fun sunAt(date: LocalDate, lat: Double, lon: Double, elevation: Double): SunTimes =
        crossings(date, lat, lon, 90.0 - elevation)

    /** The times on [date] when the sun is [zenith] degrees from straight overhead, by the NOAA equations. */
    private fun crossings(date: LocalDate, lat: Double, lon: Double, zenith: Double): SunTimes {
        val g = 2 * PI / 365.0 * (date.dayOfYear - 1)
        val eqTime = 229.18 * (
            0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) - 0.014615 * cos(2 * g) - 0.040849 * sin(2 * g)
            )
        val decl = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) +
            0.000907 * sin(2 * g) - 0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
        val latRad = Math.toRadians(lat)
        val cosHour = cos(Math.toRadians(zenith)) / (cos(latRad) * cos(decl)) - tan(latRad) * tan(decl)
        if (cosHour > 1 || cosHour < -1) return SunTimes(null, null)
        val halfDayMinutes = 4 * Math.toDegrees(acos(cosHour))
        val noonMinutes = 720 - 4 * lon - eqTime
        return SunTimes(
            sunrise = utc(date, noonMinutes - halfDayMinutes),
            sunset = utc(date, noonMinutes + halfDayMinutes),
        )
    }

    /** The moon's phase at [instant]. */
    fun moon(instant: Instant): MoonPhase {
        val days = (instant.toEpochMilli() - NEW_MOON_2000_MS).toDouble() / DAY_MS
        val age = ((days / SYNODIC_DAYS) % 1 + 1) % 1
        val lit = (1 - cos(2 * PI * age)) / 2 * 100
        return MoonPhase(nameOf(age), lit.roundToInt(), age)
    }

    /** The UTC instant [minutes] after midnight UTC on [date]. */
    private fun utc(date: LocalDate, minutes: Double): Instant =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().plusSeconds((minutes * 60).roundToInt().toLong())

    /** The phase name for a cycle position from 0 (new) to 1 (new again). */
    private fun nameOf(age: Double): String = when {
        age < 0.034 || age >= 0.966 -> "New moon"
        age < 0.216 -> "Waxing crescent"
        age < 0.284 -> "First quarter"
        age < 0.466 -> "Waxing gibbous"
        age < 0.534 -> "Full moon"
        age < 0.716 -> "Waning gibbous"
        age < 0.784 -> "Last quarter"
        else -> "Waning crescent"
    }

    /** A known new moon, 6 January 2000 at 18:14 UTC, used as the start of the cycle. */
    private val NEW_MOON_2000_MS: Long = Instant.parse("2000-01-06T18:14:00Z").toEpochMilli()

    /** The length of one lunar cycle, in days. */
    private const val SYNODIC_DAYS = 29.530588853

    /** Milliseconds in a day. */
    private const val DAY_MS = 86_400_000.0
}

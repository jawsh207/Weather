package app.forecast.weather.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.abs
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

    /** When the sun is highest at a place on a day, and how high it gets there, in degrees. */
    data class SolarNoon(val time: Instant, val elevation: Double)

    /** Solar noon at ([lat], [lon]) on [date]: when the sun is highest, and its height then. */
    fun noon(date: LocalDate, lat: Double, lon: Double): SolarNoon {
        val (eqTime, decl) = solarTerms(date)
        return SolarNoon(
            time = utc(date, 720 - 4 * lon - eqTime),
            elevation = 90.0 - abs(lat - Math.toDegrees(decl)),
        )
    }

    /**
     * The equation of time (minutes) and the sun's declination (radians) for [date], from the
     * NOAA approximations. Shared by the sunrise, twilight and noon calculations.
     */
    private fun solarTerms(date: LocalDate): Pair<Double, Double> {
        val g = 2 * PI / 365.0 * (date.dayOfYear - 1)
        val eqTime = 229.18 * (
            0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) - 0.014615 * cos(2 * g) - 0.040849 * sin(2 * g)
            )
        val decl = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) +
            0.000907 * sin(2 * g) - 0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
        return eqTime to decl
    }

    /** The times on [date] when the sun is [zenith] degrees from straight overhead, by the NOAA equations. */
    private fun crossings(date: LocalDate, lat: Double, lon: Double, zenith: Double): SunTimes {
        val (eqTime, decl) = solarTerms(date)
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

    /** The cycle position of a full moon, halfway between new moons. */
    const val FULL = 0.5

    /** The cycle position of a new moon. */
    const val NEW = 0.0

    /**
     * The next time after [from] that the moon is new ([NEW]) or full ([FULL]). Uses Jean Meeus'
     * phase formula with its largest corrections, which lands within a few minutes of the published
     * times, unlike the average cycle, which can be half a day out.
     */
    fun nextPhase(from: Instant, age: Double): Instant {
        // Lunations since the new moon of 6 January 2000, the count Meeus' formula is based on.
        val lunations = (from.toEpochMilli() - NEW_MOON_2000_MS) / (SYNODIC_DAYS * DAY_MS)
        var k = kotlin.math.floor(lunations) - 1 + age
        while (true) {
            val time = phaseTime(k, age == FULL)
            if (time.isAfter(from)) return time
            k += 1.0
        }
    }

    /** The time of lunation [k]'s new moon, or its full moon when [full] (k then ends in .5). */
    private fun phaseTime(k: Double, full: Boolean): Instant {
        val t = k / 1236.85
        val e = 1 - 0.002516 * t
        val m = Math.toRadians(2.5534 + 29.10535670 * k)
        val mm = Math.toRadians(201.5643 + 385.81693528 * k)
        val f = Math.toRadians(160.7108 + 390.67050284 * k)
        var jde = 2451550.09766 + 29.530588861 * k + 0.00015437 * t * t
        jde += if (full) {
            -0.40614 * sin(mm) + 0.17302 * e * sin(m) + 0.01614 * sin(2 * mm) + 0.01043 * sin(2 * f) +
                0.00734 * e * sin(mm - m) - 0.00515 * e * sin(mm + m) + 0.00209 * e * e * sin(2 * m) -
                0.00111 * sin(mm - 2 * f) - 0.00057 * sin(mm + 2 * f) + 0.00056 * e * sin(2 * mm + m)
        } else {
            -0.40720 * sin(mm) + 0.17241 * e * sin(m) + 0.01608 * sin(2 * mm) + 0.01039 * sin(2 * f) +
                0.00739 * e * sin(mm - m) - 0.00514 * e * sin(mm + m) + 0.00208 * e * e * sin(2 * m) -
                0.00111 * sin(mm - 2 * f) - 0.00057 * sin(mm + 2 * f) + 0.00056 * e * sin(2 * mm + m)
        }
        // Julian days to Unix time. The formula gives terrestrial time, about a minute off UTC.
        return Instant.ofEpochMilli(((jde - 2440587.5) * DAY_MS).toLong())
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

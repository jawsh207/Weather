package app.forecast.weather.data

import java.time.Instant
import java.time.ZoneId
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The look of the sky behind the forecast and on the live wallpaper: two ARGB colours to blend from
 * top to bottom, the [motif] drawn over them, and the [body] (sun or moon) drawn behind the motif.
 * Kept as plain data so the app and the wallpaper draw the same sky.
 */
data class Backdrop(val top: Long, val bottom: Long, val motif: Motif, val body: Body = Body.None)

/**
 * What is drawn over the sky colours, such as clouds, rain or stars. [FewClouds], [MostlyClouds]
 * and [Clouds] are three, six and nine clouds. [Wind] is a few fast clouds with streaks of wind;
 * [Showers] and [SnowShowers] are lighter rain or snow under a few clouds; [Drizzle] is fine,
 * sparse rain; [FreezingRain] is icy rain with a glaze at the bottom; [Sleet] is rain with ice
 * pellets; [Mix] is rain and snow; [Hail] is rain, hailstones and lightning; [Haze] is warm bands.
 */
enum class Motif {
    Sun, Stars, FewClouds, MostlyClouds, Clouds, Wind, Fog, Haze, Drizzle, Rain, Showers, FreezingRain,
    Storm, Hail, Snow, SnowShowers, Sleet, Mix,
}

/** The light in the sky behind the motif: the sun by day, the moon at night, or nothing. */
enum class Body { Sun, Moon, None }

/**
 * The kind to draw at this time of day. The station reports "Clear" or "Partly cloudy" in
 * daylight or at night, so the sun and the moon swap with the time: a clear day shows the sun,
 * a clear night the moon, and the same goes for every kind that has a sun or moon in it.
 */
fun kindAt(kind: WeatherKind, isDay: Boolean): WeatherKind = if (isDay) kind.byDay() else kind.byNight()

/**
 * The sky to draw for a condition at a time of day: the gradient, the sun or moon, and the motif.
 * Every kind has its own sky, with colours for day and for night, and by day the sun sits behind
 * the cloud, rain, snow or fog, while at night the moon does. Windy shares the partly cloudy
 * colours, and sleet shares rain and snow's, each with its own motif.
 */
fun backdropFor(kind: WeatherKind, isDay: Boolean): Backdrop {
    val sky = kindAt(kind, isDay).byDay()
    val lit = if (isDay) Body.Sun else Body.Moon
    return when (sky) {
        WeatherKind.Sunny ->
            if (isDay) Backdrop(0xFF2D7FE0L, 0xFF9CD3FFL, Motif.Sun)
            else Backdrop(0xFF07102AL, 0xFF1C2D57L, Motif.Stars, Body.Moon)
        WeatherKind.PartlyCloudy, WeatherKind.Windy -> {
            val motif = if (sky == WeatherKind.Windy) Motif.Wind else Motif.FewClouds
            if (isDay) Backdrop(0xFF3F86CFL, 0xFFB9DDF7L, motif, lit)
            else Backdrop(0xFF0E1A36L, 0xFF35496FL, motif, lit)
        }
        WeatherKind.MostlyCloudy ->
            if (isDay) Backdrop(0xFF4A6F96L, 0xFFA7BDD0L, Motif.MostlyClouds, lit)
            else Backdrop(0xFF15202FL, 0xFF384658L, Motif.MostlyClouds, lit)
        WeatherKind.Cloudy ->
            if (isDay) Backdrop(0xFF5E6E7EL, 0xFFA3B1BEL, Motif.Clouds, lit)
            else Backdrop(0xFF1E2833L, 0xFF3A4856L, Motif.Clouds, lit)
        WeatherKind.Rain ->
            if (isDay) Backdrop(0xFF2E3D4EL, 0xFF5A6E82L, Motif.Rain, lit)
            else Backdrop(0xFF161F2BL, 0xFF2F3D4EL, Motif.Rain, lit)
        WeatherKind.Drizzle ->
            if (isDay) Backdrop(0xFF3F5164L, 0xFF7C8FA2L, Motif.Drizzle, lit)
            else Backdrop(0xFF18212CL, 0xFF34414FL, Motif.Drizzle, lit)
        WeatherKind.Showers ->
            if (isDay) Backdrop(0xFF41658AL, 0xFF93AFC8L, Motif.Showers, lit)
            else Backdrop(0xFF15213AL, 0xFF33445EL, Motif.Showers, lit)
        WeatherKind.FreezingRain ->
            if (isDay) Backdrop(0xFF35566EL, 0xFF86AFC6L, Motif.FreezingRain, lit)
            else Backdrop(0xFF10202FL, 0xFF2A4558L, Motif.FreezingRain, lit)
        WeatherKind.Storm -> Backdrop(0xFF1B1D2BL, 0xFF3B3F57L, Motif.Storm, lit)
        WeatherKind.Hail -> Backdrop(0xFF1E2230L, 0xFF444B63L, Motif.Hail, lit)
        WeatherKind.Snow ->
            if (isDay) Backdrop(0xFF7B90A6L, 0xFFD0DCE7L, Motif.Snow, lit)
            else Backdrop(0xFF3C4E63L, 0xFF7F90A3L, Motif.Snow, lit)
        WeatherKind.SnowShowers ->
            if (isDay) Backdrop(0xFF6A8CB0L, 0xFFD0E0EEL, Motif.SnowShowers, lit)
            else Backdrop(0xFF33465EL, 0xFF76889EL, Motif.SnowShowers, lit)
        WeatherKind.Sleet, WeatherKind.RainAndSnow -> {
            val motif = if (sky == WeatherKind.Sleet) Motif.Sleet else Motif.Mix
            if (isDay) Backdrop(0xFF5A6C80L, 0xFFA9B7C5L, motif, lit)
            else Backdrop(0xFF2A3644L, 0xFF5B6878L, motif, lit)
        }
        WeatherKind.Fog ->
            if (isDay) Backdrop(0xFF8C979CL, 0xFFC6CED1L, Motif.Fog, lit)
            else Backdrop(0xFF4E5659L, 0xFF7F878BL, Motif.Fog, lit)
        WeatherKind.Haze ->
            if (isDay) Backdrop(0xFF8E7E62L, 0xFFD6C39EL, Motif.Haze, lit)
            else Backdrop(0xFF2F2A22L, 0xFF5E5240L, Motif.Haze, lit)
        // byDay() above leaves no after-dark kinds.
        else -> Backdrop(0xFF07102AL, 0xFF1C2D57L, Motif.Stars, Body.Moon)
    }
}

/**
 * The black laid over every sky, as a fraction (0.4 is 40% black). Strong enough that white text
 * meets the 4.5:1 contrast ratio on every sky through the top half of the screen, where the
 * current conditions sit. The wallpaper uses the same value.
 */
const val SKY_SCRIM = 0.40f

/** The share of the screen height that the current conditions text covers, measured from the top. */
const val TEXT_BAND = 0.5f

/** The near-black used for text and icons on light skies. */
const val DARK_SKY_TEXT = 0xFF14181FL
private const val WHITE_TEXT = 0xFFFFFFFFL

/**
 * The colour for text drawn straight on the sky: white or near-black, whichever keeps the lowest
 * contrast across the band the text covers as high as possible.
 */
fun onSkyText(backdrop: Backdrop): Long =
    if (contrastAcrossBand(backdrop, WHITE_TEXT) >= contrastAcrossBand(backdrop, DARK_SKY_TEXT)) WHITE_TEXT else DARK_SKY_TEXT

/**
 * The lowest WCAG contrast ratio between [text] and the sky, sampled down the band the text covers.
 * Used to choose the text colour and to check every sky in the tests.
 */
fun contrastAcrossBand(backdrop: Backdrop, text: Long): Double {
    val textLuminance = luminance(text, scrim = false)
    return (0..5).minOf { step ->
        val skyLuminance = luminance(skyAt(backdrop, TEXT_BAND * step / 5f), scrim = true)
        (maxOf(textLuminance, skyLuminance) + 0.05) / (minOf(textLuminance, skyLuminance) + 0.05)
    }
}

/** The sky's colour at [fraction] of the way down, blended the same way the gradient is drawn. */
private fun skyAt(backdrop: Backdrop, fraction: Float): Long {
    fun mix(from: Long, to: Long, shift: Int): Long {
        val a = (from shr shift) and 0xFF
        val b = (to shr shift) and 0xFF
        return (a + (b - a) * fraction).roundToInt().toLong()
    }
    return 0xFF000000L or (mix(backdrop.top, backdrop.bottom, 16) shl 16) or
        (mix(backdrop.top, backdrop.bottom, 8) shl 8) or mix(backdrop.top, backdrop.bottom, 0)
}

/** WCAG relative luminance of an ARGB colour, with the sky's scrim applied when [scrim] is true. */
private fun luminance(argb: Long, scrim: Boolean): Double {
    fun linear(channel: Long): Double {
        val c = (channel / 255.0) * (if (scrim) 1f - SKY_SCRIM else 1f)
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    val r = linear((argb shr 16) and 0xFF)
    val g = linear((argb shr 8) and 0xFF)
    val b = linear(argb and 0xFF)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

/**
 * Whether the sun is up at the place of [forecast] at [now]. Where the sun doesn't rise or set that
 * day (polar summer or winter), the sky type decides: a clear night means night.
 */
fun isDaylight(forecast: Forecast, now: Instant = Instant.now()): Boolean {
    val date = now.atZone(ZoneId.systemDefault()).toLocalDate()
    val sun = Astronomy.sun(date, forecast.place.lat, forecast.place.lon)
    val rise = sun.sunrise
    val set = sun.sunset
    return if (rise != null && set != null) now.isAfter(rise) && now.isBefore(set)
    else !forecast.current.kind.isNight
}

/**
 * The condition icon for now. The station can report "Clear" in daylight or at night, so the sun
 * or the moon is chosen from whether it's light outside, as the app's own screen does.
 */
fun currentKind(forecast: Forecast, now: Instant = Instant.now()): WeatherKind =
    kindAt(forecast.current.kind, isDaylight(forecast, now))

/**
 * The first hour of the hourly list, shown as "Now", for the time [now]. See the other [nowHour],
 * which takes whether the sun is up instead of the time.
 */
fun nowHour(forecast: Forecast, now: Instant = Instant.now()): Hour? = nowHour(forecast, isDaylight(forecast, now))

/**
 * The first hour of the hourly list, shown as "Now": the station's current reading wherever it has
 * one, so its icon, wording and temperature match the top of the screen and the widgets, and the
 * forecast hour for the rest, such as the chance of rain and the cloud cover. [isDay] picks the sun
 * or the moon; the forecast screen passes the same value it draws its sky with, so the two always
 * agree.
 */
fun nowHour(forecast: Forecast, isDay: Boolean): Hour? {
    val hour = forecast.hourly.firstOrNull() ?: return null
    val c = forecast.current
    return hour.copy(
        tempF = c.tempF ?: hour.tempF,
        kind = kindAt(c.kind, isDay),
        condition = c.condition,
        feelsLikeF = c.feelsLikeF ?: c.tempF ?: hour.feelsLikeF,
        humidity = c.humidity ?: hour.humidity,
        dewPointF = c.dewPointF ?: hour.dewPointF,
        windMph = c.windMph ?: hour.windMph,
        windDirection = c.windDirection ?: hour.windDirection,
        gustMph = c.gustMph ?: hour.gustMph,
        visibilityMiles = c.visibilityMiles ?: hour.visibilityMiles,
    )
}

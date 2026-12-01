package app.forecast.weather.data

import java.time.Instant
import java.time.ZoneId
import kotlin.math.pow

/**
 * The look of the sky behind the forecast and on the live wallpaper: two ARGB colours to blend from
 * top to bottom, the [motif] drawn over them, and the [body] (sun or moon) drawn behind the motif.
 * Kept as plain data so the app and the wallpaper draw the same sky.
 */
data class Backdrop(val top: Long, val bottom: Long, val motif: Motif, val body: Body = Body.None)

/** What is drawn over the sky colours, such as clouds, rain or stars. */
enum class Motif { Sun, Stars, Clouds, Rain, Storm, Snow, Fog }

/** The light in the sky behind the motif: the sun by day, the moon at night, or nothing. */
enum class Body { Sun, Moon, None }

/**
 * The backdrop for a sky, by day or night. Every kind has its own palette for day and for night,
 * and by day the sun sits behind the cloud, rain, snow or fog, while at night the moon does.
 */
fun backdropFor(kind: WeatherKind, isDay: Boolean): Backdrop {
    val lit = if (isDay) Body.Sun else Body.Moon
    return when (kind) {
        WeatherKind.Sunny -> Backdrop(0xFF2D7FE0L, 0xFF9CD3FFL, Motif.Sun)
        WeatherKind.ClearNight -> Backdrop(0xFF07102AL, 0xFF1C2D57L, Motif.Stars, Body.Moon)
        WeatherKind.PartlyCloudy ->
            if (isDay) Backdrop(0xFF3F86CFL, 0xFFB9DDF7L, Motif.Clouds, lit)
            else Backdrop(0xFF0E1A36L, 0xFF35496FL, Motif.Clouds, lit)
        WeatherKind.Cloudy ->
            if (isDay) Backdrop(0xFF5E6E7EL, 0xFFA3B1BEL, Motif.Clouds, lit)
            else Backdrop(0xFF1E2833L, 0xFF3A4856L, Motif.Clouds, lit)
        WeatherKind.Rain ->
            if (isDay) Backdrop(0xFF2E3D4EL, 0xFF5A6E82L, Motif.Rain, lit)
            else Backdrop(0xFF161F2BL, 0xFF2F3D4EL, Motif.Rain, lit)
        WeatherKind.Storm -> Backdrop(0xFF1B1D2BL, 0xFF3B3F57L, Motif.Storm, lit)
        WeatherKind.Snow ->
            if (isDay) Backdrop(0xFF7B90A6L, 0xFFD0DCE7L, Motif.Snow, lit)
            else Backdrop(0xFF3C4E63L, 0xFF7F90A3L, Motif.Snow, lit)
        WeatherKind.Fog ->
            if (isDay) Backdrop(0xFF8C979CL, 0xFFC6CED1L, Motif.Fog, lit)
            else Backdrop(0xFF4E5659L, 0xFF7F878BL, Motif.Fog, lit)
    }
}

/** The colour for text drawn straight on the sky: white or near-black, whichever reads better. */
fun onSkyText(backdrop: Backdrop): Long {
    // The sky is drawn under a 22% black scrim, so each channel is 78% of its value.
    val lights = listOf(backdrop.top, backdrop.bottom).map { relativeLuminance(it) }
    val onWhite = lights.minOf { (1.0 + 0.05) / (it + 0.05) }
    val onDark = lights.minOf { (it + 0.05) / (DARK_TEXT_LUMINANCE + 0.05) }
    return if (onWhite >= onDark) 0xFFFFFFFFL else DARK_TEXT
}

private const val DARK_TEXT = 0xFF14181FL
private const val DARK_TEXT_LUMINANCE = 0.0088

/** WCAG relative luminance of an ARGB colour after the sky's scrim. */
private fun relativeLuminance(argb: Long): Double {
    fun linear(channel: Long): Double {
        val c = (channel / 255.0) * 0.78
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
    else forecast.current.kind != WeatherKind.ClearNight
}

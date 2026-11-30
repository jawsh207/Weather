package app.forecast.weather.data

import java.time.Instant
import java.time.ZoneId

/**
 * The look of the sky behind the forecast and on the live wallpaper: two ARGB colours to blend from
 * top to bottom, and the [motif] drawn over them. Kept as plain data so the app and the wallpaper
 * draw the same sky.
 */
data class Backdrop(val top: Long, val bottom: Long, val motif: Motif)

/** What is drawn over the sky colours. */
enum class Motif { Sun, Stars, Clouds, Rain, Storm, Snow, Fog }

/** The backdrop for a sky. Clouds get a darker sky at night; the other skies are the same by day or night. */
fun backdropFor(kind: WeatherKind, isDay: Boolean): Backdrop = when (kind) {
    WeatherKind.Sunny -> Backdrop(0xFF2D7FE0L, 0xFF9CD3FFL, Motif.Sun)
    WeatherKind.ClearNight -> Backdrop(0xFF07102AL, 0xFF1C2D57L, Motif.Stars)
    WeatherKind.PartlyCloudy ->
        if (isDay) Backdrop(0xFF3F86CFL, 0xFFB9DDF7L, Motif.Clouds)
        else Backdrop(0xFF0E1A36L, 0xFF35496FL, Motif.Clouds)
    WeatherKind.Cloudy ->
        if (isDay) Backdrop(0xFF5E6E7EL, 0xFFA3B1BEL, Motif.Clouds)
        else Backdrop(0xFF1E2833L, 0xFF3A4856L, Motif.Clouds)
    WeatherKind.Rain -> Backdrop(0xFF2E3D4EL, 0xFF5A6E82L, Motif.Rain)
    WeatherKind.Storm -> Backdrop(0xFF1B1D2BL, 0xFF3B3F57L, Motif.Storm)
    WeatherKind.Snow -> Backdrop(0xFF7B90A6L, 0xFFD0DCE7L, Motif.Snow)
    WeatherKind.Fog -> Backdrop(0xFF8C979CL, 0xFFC6CED1L, Motif.Fog)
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

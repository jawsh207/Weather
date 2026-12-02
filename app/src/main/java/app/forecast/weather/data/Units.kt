package app.forecast.weather.data

import java.util.Locale

/**
 * Which units the screens show: Fahrenheit, miles and inches of mercury, or Celsius, kilometres
 * and hectopascals. The services report in °F, mph, miles and inches; the conversions below
 * happen only when the text is made for the screen.
 */
enum class Units { Imperial, Metric }

/** A temperature in °F shown in [units], such as "52°" or "11°". "--" when the service gave none. */
fun formatTemp(units: Units, fahrenheit: Int?): String {
    if (fahrenheit == null) return "--"
    val shown = if (units == Units.Metric) Math.round((fahrenheit - 32) * 5.0 / 9.0).toInt() else fahrenheit
    return "$shown°"
}

/** A wind speed given in mph, shown as mph or km/h. */
fun formatWind(units: Units, mph: Int?): String {
    if (mph == null) return "--"
    return if (units == Units.Metric) "${Math.round(mph * 1.609344).toInt()} km/h" else "$mph mph"
}

/** A day's wind such as "NW 10–15 mph", or "--" when there's none, in the chosen units. */
fun formatWindRange(units: Units, wind: WindRange?): String {
    if (wind == null) return "--"
    val speed = if (wind.lowMph == wind.highMph) formatWind(units, wind.highMph)
    else formatWind(units, wind.lowMph).substringBefore(' ') + "–" + formatWind(units, wind.highMph)
    return listOfNotNull(wind.direction, speed).joinToString(" ")
}

/** Visibility given in miles, shown as miles or kilometres to one decimal place. */
fun formatVisibility(units: Units, miles: Double?): String {
    if (miles == null) return "--"
    return if (units == Units.Metric) {
        String.format(Locale.US, "%.1f km", miles * 1.609344)
    } else {
        String.format(Locale.US, "%.1f mi", miles)
    }
}

/** Pressure given in inches of mercury, shown as inches or hectopascals. */
fun formatPressure(units: Units, inHg: Double?): String {
    if (inHg == null) return "--"
    return if (units == Units.Metric) {
        String.format(Locale.US, "%.0f hPa", inHg * 33.8639)
    } else {
        String.format(Locale.US, "%.2f in", inHg)
    }
}

/** An amount of rain or snow given in inches: inches for Imperial, millimetres for Metric. */
fun formatPrecip(units: Units, inches: Double?): String {
    if (inches == null) return "--"
    return when (units) {
        Units.Imperial -> String.format(java.util.Locale.US, "%.2f in", inches)
        Units.Metric -> String.format(java.util.Locale.US, "%.1f mm", inches * 25.4)
    }
}

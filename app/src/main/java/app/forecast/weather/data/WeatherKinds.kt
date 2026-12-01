package app.forecast.weather.data

/**
 * Turns the wording of a forecast ("Mostly Cloudy", "Chance Showers") into a [WeatherKind]. The
 * National Weather Service gives a short phrase for each period rather than a code, so this reads
 * the phrase. Storms are checked first so "Thunderstorms" isn't read as rain, and so on down.
 */
fun kindOf(text: String, isDaytime: Boolean): WeatherKind {
    val t = text.lowercase()
    return when {
        "thunder" in t || "tstm" in t -> WeatherKind.Storm
        listOf("snow", "sleet", "flurr", "freezing", "ice", "blizzard").any { it in t } -> WeatherKind.Snow
        listOf("rain", "shower", "drizzle").any { it in t } -> WeatherKind.Rain
        listOf("fog", "haze", "smoke", "mist", "dust").any { it in t } -> WeatherKind.Fog
        "cloudy" in t || "overcast" in t -> WeatherKind.Cloudy
        "partly" in t || "mostly sunny" in t || "mostly clear" in t || "few clouds" in t ->
            if (isDaytime) WeatherKind.PartlyCloudy else WeatherKind.PartlyCloudyNight
        "sunny" in t || "clear" in t || "fair" in t -> if (isDaytime) WeatherKind.Sunny else WeatherKind.ClearNight
        else -> if (isDaytime) WeatherKind.Sunny else WeatherKind.ClearNight
    }
}

/**
 * A short name for a [WeatherKind], shown when the service gave no wording of its own (the
 * fallback when the nearest station has no reading, or a reading with no description).
 */
fun WeatherKind.label(): String = when (this) {
    WeatherKind.Sunny -> "Sunny"
    WeatherKind.ClearNight -> "Clear"
    WeatherKind.PartlyCloudy, WeatherKind.PartlyCloudyNight -> "Partly cloudy"
    WeatherKind.Cloudy -> "Cloudy"
    WeatherKind.Rain -> "Rain"
    WeatherKind.Storm -> "Thunderstorms"
    WeatherKind.Snow -> "Snow"
    WeatherKind.Fog -> "Fog"
}

/**
 * The AirNow category for an index value, using the EPA's breakpoints. Used when AirNow doesn't
 * name the category itself.
 */
fun aqiCategory(aqi: Int): String = when {
    aqi <= 50 -> "Good"
    aqi <= 100 -> "Moderate"
    aqi <= 150 -> "Unhealthy for sensitive groups"
    aqi <= 200 -> "Unhealthy"
    aqi <= 300 -> "Very unhealthy"
    else -> "Hazardous"
}

/**
 * The EPA's UV index band for a value: low, moderate, high, very high or extreme. Used to
 * caption the UV card.
 */
fun uvCategory(index: Int): String = when {
    index <= 2 -> "Low"
    index <= 5 -> "Moderate"
    index <= 7 -> "High"
    index <= 10 -> "Very high"
    else -> "Extreme"
}

/**
 * The 16-point compass name for a bearing in degrees, such as "NW" for 315. Used for the wind
 * direction shown on the wind card.
 */
fun compassPoint(degrees: Double): String {
    val names = listOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
    val index = ((degrees % 360) / 22.5 + 0.5).toInt() % 16
    return names[index]
}

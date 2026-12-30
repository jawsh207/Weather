package app.forecast.weather.data

/** At or above this wind speed, in mph, a dry sky is shown as [WeatherKind.Windy]. */
const val WINDY_MPH = 25

/**
 * Turns the wording of a forecast ("Mostly Cloudy", "Chance Showers") into a [WeatherKind]. The
 * National Weather Service gives a short phrase for each period rather than a code, so this reads
 * the phrase. The most significant weather in the phrase wins: storms first, then hail, freezing
 * rain, sleet, rain and snow together, snow, drizzle, rain, fog and haze, and only then the sky.
 * Rain or snow that comes and goes (showers, or only a chance of it) gets the sun or moon between.
 * A dry sky becomes [WeatherKind.Windy] when the wording says windy or [windMph] reaches [WINDY_MPH].
 */
fun kindOf(text: String, isDaytime: Boolean, windMph: Int? = null): WeatherKind {
    val t = text.lowercase()
    fun has(vararg words: String) = words.any { it in t }
    fun dayOrNight(day: WeatherKind, night: WeatherKind) = if (isDaytime) day else night
    val snowy = has("snow", "flurr", "blizzard", "ice crystals")
    // "Snow Showers" are snow, so showers only count as rain when they aren't snow showers.
    val rainy = has("rain", "drizzle", "precipitation") || Regex("""(?<!snow )shower""").containsMatchIn(t)
    val broken = has("shower", "chance", "isolated", "scattered", "flurr")
    val kind = when {
        has("thunder", "tstm", "tornado", "funnel cloud", "squall") -> WeatherKind.Storm
        has("hail") -> WeatherKind.Hail
        has("freezing rain", "freezing drizzle") -> WeatherKind.FreezingRain
        has("sleet", "ice pellets", "wintry mix") -> WeatherKind.Sleet
        snowy && rainy -> WeatherKind.RainAndSnow
        snowy -> if (broken) dayOrNight(WeatherKind.SnowShowers, WeatherKind.SnowShowersNight) else WeatherKind.Snow
        has("drizzle") && !has("rain") -> WeatherKind.Drizzle
        rainy -> if (broken) dayOrNight(WeatherKind.Showers, WeatherKind.ShowersNight) else WeatherKind.Rain
        has("fog", "mist") -> WeatherKind.Fog
        Regex("""\b(haze|hazy|smoke|smoky|dust|sand|ash)\b""").containsMatchIn(t) -> dayOrNight(WeatherKind.Haze, WeatherKind.HazeNight)
        has("mostly cloudy", "considerable cloud", "broken clouds") ->
            dayOrNight(WeatherKind.MostlyCloudy, WeatherKind.MostlyCloudyNight)
        has("partly", "mostly sunny", "mostly clear", "few clouds", "scattered clouds") ->
            dayOrNight(WeatherKind.PartlyCloudy, WeatherKind.PartlyCloudyNight)
        has("cloudy", "overcast") -> WeatherKind.Cloudy
        else -> dayOrNight(WeatherKind.Sunny, WeatherKind.ClearNight)
    }
    val windy = has("windy", "blustery") || (windMph ?: 0) >= WINDY_MPH
    return if (windy && kind.isDry) WeatherKind.Windy else kind
}

/** Whether this sky has no rain, snow, fog or haze: only sun, moon and cloud. */
val WeatherKind.isDry: Boolean
    get() = this in setOf(
        WeatherKind.Sunny, WeatherKind.ClearNight, WeatherKind.PartlyCloudy, WeatherKind.PartlyCloudyNight,
        WeatherKind.MostlyCloudy, WeatherKind.MostlyCloudyNight, WeatherKind.Cloudy,
    )

/** Whether this is one of the after-dark kinds, drawn with the moon. */
val WeatherKind.isNight: Boolean
    get() = this in DAY_FOR_NIGHT

/** Each after-dark kind and its daytime twin. */
private val DAY_FOR_NIGHT = mapOf(
    WeatherKind.ClearNight to WeatherKind.Sunny,
    WeatherKind.PartlyCloudyNight to WeatherKind.PartlyCloudy,
    WeatherKind.MostlyCloudyNight to WeatherKind.MostlyCloudy,
    WeatherKind.ShowersNight to WeatherKind.Showers,
    WeatherKind.SnowShowersNight to WeatherKind.SnowShowers,
    WeatherKind.HazeNight to WeatherKind.Haze,
)

/** This kind by day: the daytime twin of an after-dark kind, or the kind itself. */
fun WeatherKind.byDay(): WeatherKind = DAY_FOR_NIGHT[this] ?: this

/** This kind after dark: the after-dark twin of a daytime kind, or the kind itself. */
fun WeatherKind.byNight(): WeatherKind = DAY_FOR_NIGHT.entries.firstOrNull { it.value == this }?.key ?: this

/**
 * A short name for a [WeatherKind], shown when the service gave no wording of its own (the
 * fallback when the nearest station has no reading, or a reading with no description).
 */
fun WeatherKind.label(): String = when (this.byDay()) {
    WeatherKind.Sunny -> if (this.isNight) "Clear" else "Sunny"
    WeatherKind.PartlyCloudy -> "Partly cloudy"
    WeatherKind.MostlyCloudy -> "Mostly cloudy"
    WeatherKind.Cloudy -> "Cloudy"
    WeatherKind.Windy -> "Windy"
    WeatherKind.Fog -> "Fog"
    WeatherKind.Haze -> "Haze"
    WeatherKind.Drizzle -> "Drizzle"
    WeatherKind.Rain -> "Rain"
    WeatherKind.Showers -> "Showers"
    WeatherKind.Storm -> "Thunderstorms"
    WeatherKind.Snow -> "Snow"
    WeatherKind.SnowShowers -> "Snow showers"
    WeatherKind.Sleet -> "Sleet"
    WeatherKind.FreezingRain -> "Freezing rain"
    WeatherKind.RainAndSnow -> "Rain and snow"
    WeatherKind.Hail -> "Hail"
    // The after-dark kinds are turned into their daytime twins above.
    else -> "Clear"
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

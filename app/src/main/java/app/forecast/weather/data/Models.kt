package app.forecast.weather.data

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * The plain data the screens show: one [Forecast] holds everything for one place, built from
 * the weather services. Units are the ones shown to people: °F, mph, inches of mercury, miles.
 */

/** Where the forecast is for: the coordinates the phone reported, and the name shown on screen. */
data class Place(val lat: Double, val lon: Double, val name: String)

/**
 * The kind of sky, used to pick the icon and the sky behind the forecast. Derived from the
 * forecast's wording (and the wind, for [Windy]). The kinds ending in Night are the same sky after
 * dark, drawn with the moon instead of the sun. [Showers] and [SnowShowers] are rain or snow that
 * comes and goes, so the sun or moon shows between; [Rain] and [Snow] are steady.
 */
enum class WeatherKind {
    Sunny, ClearNight, PartlyCloudy, PartlyCloudyNight, MostlyCloudy, MostlyCloudyNight, Cloudy,
    Windy, Fog, Haze, HazeNight, Drizzle, Rain, Showers, ShowersNight, Storm, Snow, SnowShowers, SnowShowersNight,
    Sleet, FreezingRain, RainAndSnow, Hail,
}

/**
 * One hour of the forecast. [precipChance], [humidity] and [cloudCover] are percentages. [gustMph],
 * [feelsLikeF] and [cloudCover] come from the grid data, the rest from the hourly forecast. Any of
 * them is null when the service gave none for this hour.
 */
data class Hour(
    val time: LocalDateTime,
    val tempF: Int,
    val precipChance: Int?,
    val kind: WeatherKind,
    val windMph: Int?,
    val gustMph: Int? = null,
    val windDirection: String? = null,
    val humidity: Int? = null,
    val dewPointF: Int? = null,
    val feelsLikeF: Int? = null,
    val cloudCover: Int? = null,
    /** The chance of thunder this hour, as a percentage, from the grid data. */
    val thunderChance: Int? = null,
    /** How far the forecast expects you to see this hour, in miles, from the grid data. */
    val visibilityMiles: Double? = null,
    /** The forecast's own wording for the hour's sky, such as "Mostly Clear". Null in forecasts saved before it was kept. */
    val condition: String? = null,
)

/**
 * The wind for part of a day as the forecast words it, such as "NW 10 to 15 mph": the direction it
 * comes from, and the lowest and highest speeds in mph (the same when only one is given).
 */
data class WindRange(val direction: String?, val lowMph: Int, val highMph: Int)

/**
 * One day of the forecast. [high] is null for a day that starts at night (a low only).
 * [precipChance] is the day's chance of rain, or the night's when the day has none; [kind] is the
 * day's sky, or the night's for a day that starts at night. [dayText] and [nightText] are the weather service's full
 * wording for the day and the night, null for a part the list doesn't include. [dayWind] and
 * [nightWind] are the forecast wind for each. The day and night fields after them describe each
 * half on its own, for the daily list's two lines; they are null for a half the list doesn't
 * include, and in forecasts saved before they existed.
 */
data class Day(
    val date: LocalDate,
    val high: Int?,
    val low: Int?,
    val precipChance: Int?,
    val kind: WeatherKind,
    val dayText: String? = null,
    val nightText: String? = null,
    val dayWind: WindRange? = null,
    val nightWind: WindRange? = null,
    /** The service's short wording for the day's sky, such as "Mostly Sunny". */
    val dayCondition: String? = null,
    /** The service's short wording for the night's sky, such as "Mostly Cloudy". */
    val nightCondition: String? = null,
    /** The night's sky as an icon kind. */
    val nightKind: WeatherKind? = null,
    /** The day's chance of rain on its own, as a percentage. */
    val dayChance: Int? = null,
    /** The night's chance of rain on its own, as a percentage. */
    val nightChance: Int? = null,
)

/**
 * A night from the grid data, for a day the period list ends before the night of: its wording,
 * such as "Mostly Cloudy then Chance Snow", its icon kind, and its highest chance of rain.
 */
data class GridNight(val condition: String, val kind: WeatherKind, val chance: Int?)

/** The conditions now. Values that a station didn't report are null. */
data class Current(
    val tempF: Int?,
    val condition: String,
    val kind: WeatherKind,
    val humidity: Int?,
    val windMph: Int?,
    val windDirection: String?,
    val pressureInHg: Double?,
    val visibilityMiles: Double?,
    val highF: Int?,
    val lowF: Int?,
    /**
     * What the air feels like: the station's heat index or wind chill, in °F. Null when the station
     * reports neither, and the screen then shows the air temperature.
     */
    val feelsLikeF: Int? = null,
    /** The strongest gust in the station's latest reading, in mph. Null when it reported none. */
    val gustMph: Int? = null,
    /** The dew point at the station, in °F. Null when it reported none. */
    val dewPointF: Int? = null,
    /** Rain the station measured over the last hour, in inches. Null when it reported none. */
    val rainLastHourInches: Double? = null,
    /**
     * Rain over the last 3 and 6 hours, in inches. Stations only send these at set hours of the day
     * (every 3 or 6 hours UTC), so they're often null.
     */
    val rainLast3HoursInches: Double? = null,
    val rainLast6HoursInches: Double? = null,
)

/**
 * A warning or watch issued by the National Weather Service for this place. [instruction] is what
 * the service says to do, [area] the places it covers, and [ends] when it ends (or expires).
 * [urgency] says how soon to act (such as Immediate or Expected), [certainty] how sure the service
 * is (such as Observed or Likely), and [onset] when the weather is expected to start.
 */
data class Alert(
    val event: String,
    val headline: String?,
    val severity: String?,
    val description: String?,
    val instruction: String? = null,
    val area: String? = null,
    val ends: Instant? = null,
    val urgency: String? = null,
    val certainty: String? = null,
    val onset: Instant? = null,
)

/** Today's air quality for the area. [aqi] is null when AirNow gives only a category. */
data class AirQuality(val aqi: Int?, val category: String, val pollutant: String?, val reportingArea: String?)

/**
 * Rain, snow and ice expected over [hours] hours, in inches. A null amount means the service gave no
 * figure. [iceInches] is ice building up on surfaces from freezing rain.
 */
data class Precipitation(val liquidInches: Double?, val snowInches: Double?, val hours: Int, val iceInches: Double? = null)

/**
 * One observation from the nearest station: visibility in miles, relative humidity in percent,
 * pressure in inches of mercury and temperature in °F. A value the station didn't report is null.
 */
data class StationReading(
    val time: LocalDateTime,
    val visibilityMiles: Double?,
    val humidity: Int?,
    val pressureInHg: Double?,
    val tempF: Int? = null,
)

/**
 * Everything the screens show for one place. [notes] lists anything that couldn't be loaded
 * (for example the air-quality service being unreachable), so the screens can say so instead of
 * showing an empty card.
 */
data class Forecast(
    val place: Place,
    val current: Current,
    val hourly: List<Hour>,
    val daily: List<Day>,
    val alerts: List<Alert>,
    val uvToday: Int?,
    val airQuality: AirQuality?,
    val notes: List<String>,
    val fetchedAt: Instant,
    val precipitation: Precipitation? = null,
    /** Station observations for the last 24 hours, oldest first. Empty when the station gave none. */
    val stationHistory: List<StationReading> = emptyList(),
    /** The place's time zone. The hours and the station readings are in it, and every time shown is. The phone's own in forecasts saved before it was kept. */
    val zone: ZoneId = ZoneId.systemDefault(),
)

/** How many hours the forecast screen shows. More are saved, so an older forecast can still fill it. */
private const val HOURS_SHOWN = 24

/** The hours of this list that haven't ended by [now], for a place in [zone]. */
fun List<Hour>.from(now: Instant, zone: ZoneId): List<Hour> {
    val hour = LocalDateTime.ofInstant(now, zone).truncatedTo(ChronoUnit.HOURS)
    return filterNot { it.time.isBefore(hour) }
}

/**
 * This forecast without what's over by [now]: hours and days that have passed, alerts that have
 * ended, and yesterday's high, low, UV and air quality. A saved forecast can be hours old when it's drawn, and without this its first hour would
 * be shown as now. The station's reading is also replaced by this hour's forecast once it's hours old.
 */
fun Forecast.upcoming(now: Instant = Instant.now()): Forecast {
    val today = now.atZone(zone).toLocalDate()
    val left = copy(
        hourly = hourly.from(now, zone).take(HOURS_SHOWN),
        daily = daily.filterNot { it.date.isBefore(today) },
        alerts = alerts.filter { it.ends == null || it.ends.isAfter(now) },
    )
    val hour = left.hourly.firstOrNull()
    val current = if (hour != null && fetchedAt.isBefore(now.minus(CURRENT_FOR))) hour.asCurrent(current) else current
    if (fetchedAt.atZone(zone).toLocalDate() == today) return left.copy(current = current)
    // It was loaded before midnight there, so its figures for "today" are for a day that's over.
    val days = left.daily.filter { it.date == today }
    return left.copy(
        current = current.copy(highF = days.firstNotNullOfOrNull { it.high }, lowF = days.firstOrNull()?.low),
        uvToday = null,
        airQuality = null,
    )
}

/** How long the station's reading stands as the current conditions: as long as a station may stay silent. */
private val CURRENT_FOR: Duration = Duration.ofHours(3)

/**
 * This forecast hour as the current conditions, keeping the day's high and low from [old]. What only
 * a station can measure, such as the pressure, is left out.
 */
private fun Hour.asCurrent(old: Current) = Current(
    tempF = tempF, condition = condition ?: kind.label(), kind = kind, humidity = humidity, windMph = windMph,
    windDirection = windDirection, pressureInHg = null, visibilityMiles = visibilityMiles,
    highF = old.highF, lowF = old.lowF, feelsLikeF = feelsLikeF, gustMph = gustMph, dewPointF = dewPointF,
)

/**
 * The high for [today] at the place. In the evening the weather service's list no longer has the day,
 * so the high is the warmest the station reported today, or an hour still to come if that's warmer.
 * Null when neither can tell, rather than tomorrow's high.
 */
fun highToday(days: List<Day>, readings: List<StationReading>, hours: List<Hour>, today: LocalDate): Int? {
    days.firstOrNull { it.date == today && it.high != null }?.let { return it.high }
    val measured = readings.filter { it.time.toLocalDate() == today && it.tempF != null }
    // Without readings from the day itself, the warmest one could just be this evening's.
    if (measured.none { it.time.hour in WARM_HOURS }) return null
    return (measured.mapNotNull { it.tempF } + hours.filter { it.time.toLocalDate() == today }.map { it.tempF }).maxOrNull()
}

/** The hours the day's high usually falls in, from noon to just before 6 PM. */
private val WARM_HOURS = 12..17

/**
 * The highest chance of rain for the first day in the list, as a percentage. After midnight that day
 * has two entries, the rest of the night and the day itself, and both count.
 */
fun Forecast.chanceToday(): Int? {
    val today = daily.firstOrNull()?.date ?: return null
    return daily.filter { it.date == today }.mapNotNull { it.precipChance }.maxOrNull()
}

/**
 * The days the daily list shows on [today]. Days that have ended are dropped: a night period that
 * began yesterday still lists yesterday's date after midnight. So is a first entry for today that
 * is only the overnight low, which today's row already covers. The last day is dropped too when its
 * night has no forecast: checked in the evening, the weather service's list ends before the
 * seventh night and its grid data runs out partway through that night, leaving nothing but a low.
 * The list then shows six complete days instead of a seventh with an empty night. Forecasts saved
 * before nights had their own sky keep every day.
 */
fun dailyList(days: List<Day>, today: LocalDate): List<Day> {
    val current = days.filterNot { it.date.isBefore(today) || (it.high == null && it.date == today) }
    val last = current.lastOrNull() ?: return current
    val nightsKnown = current.any { it.nightCondition != null || it.nightKind != null }
    val lastNightMissing = last.high != null && last.nightCondition == null && last.nightKind == null
    return if (nightsKnown && lastNightMissing) current.dropLast(1) else current
}

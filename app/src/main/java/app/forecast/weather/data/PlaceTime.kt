package app.forecast.weather.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Times as they read on a clock at the forecast's place. Everything the app shows uses the place's
 * own time, so sunrise in Los Angeles reads the same on a phone in New York as on one in Los Angeles.
 */

/** [instant] at a place in [zone], written with [pattern], such as "h:mm a" for "6:52 AM". */
fun placeTime(instant: Instant, zone: ZoneId, pattern: String): String =
    DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).format(instant.atZone(zone))

/** The time of day at a place in [zone], such as "6:52 AM". */
fun placeClock(instant: Instant, zone: ZoneId): String = placeTime(instant, zone, "h:mm a")

/**
 * The short name of the place's time zone at [at], such as "PST", or null when the clock there reads
 * the same as on the phone, in [phone]. Shown where a time could otherwise be taken for the phone's.
 */
fun zoneLabel(zone: ZoneId, at: Instant, phone: ZoneId = ZoneId.systemDefault()): String? =
    if (zone.rules.getOffset(at) == phone.rules.getOffset(at)) null else placeTime(at, zone, "z")

/** [text] followed by the place's time zone when it differs from the phone's (see [zoneLabel]). */
fun withZone(text: String, zone: ZoneId, at: Instant, phone: ZoneId = ZoneId.systemDefault()): String =
    listOfNotNull(text, zoneLabel(zone, at, phone)).joinToString(" ")

/**
 * When [forecast] was loaded, such as "3:22 PM", with the date in front when that was before today at
 * the place and the time zone after it when it isn't the phone's.
 */
fun updatedTime(forecast: Forecast, now: Instant = Instant.now(), phone: ZoneId = ZoneId.systemDefault()): String {
    val at = forecast.fetchedAt
    val sameDay = at.atZone(forecast.zone).toLocalDate() == now.atZone(forecast.zone).toLocalDate()
    return withZone(placeTime(at, forecast.zone, if (sameDay) "h:mm a" else "MMM d, h:mm a"), forecast.zone, at, phone)
}

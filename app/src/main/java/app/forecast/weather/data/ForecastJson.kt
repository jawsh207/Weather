package app.forecast.weather.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Turns a [Forecast] into text and back, so the last forecast can be kept on the phone. Missing
 * values are written as JSON null and read back as null. Kept apart from the file handling so it
 * can be tested on the computer.
 */
object ForecastJson {

    /** The forecast as one JSON object. */
    fun encode(f: Forecast): String = JSONObject().apply {
        put("place", JSONObject().put("lat", f.place.lat).put("lon", f.place.lon).put("name", f.place.name))
        put("current", JSONObject().apply {
            val c = f.current
            put("tempF", c.tempF.orNull()).put("condition", c.condition).put("kind", c.kind.name)
            put("humidity", c.humidity.orNull()).put("windMph", c.windMph.orNull())
            put("windDirection", c.windDirection.orNull()).put("pressureInHg", c.pressureInHg.orNull())
            put("visibilityMiles", c.visibilityMiles.orNull()).put("highF", c.highF.orNull()).put("lowF", c.lowF.orNull())
                .put("feelsLikeF", c.feelsLikeF.orNull()).put("gustMph", c.gustMph.orNull())
                .put("dewPointF", c.dewPointF.orNull()).put("rainLastHourInches", c.rainLastHourInches.orNull())
                .put("rainLast3HoursInches", c.rainLast3HoursInches.orNull()).put("rainLast6HoursInches", c.rainLast6HoursInches.orNull())
        })
        put("hourly", JSONArray(f.hourly.map { h ->
            JSONObject().put("time", h.time.toString()).put("tempF", h.tempF)
                .put("precipChance", h.precipChance.orNull()).put("kind", h.kind.name).put("windMph", h.windMph.orNull())
                .put("gustMph", h.gustMph.orNull()).put("windDirection", h.windDirection.orNull())
                .put("humidity", h.humidity.orNull()).put("dewPointF", h.dewPointF.orNull())
                .put("feelsLikeF", h.feelsLikeF.orNull()).put("cloudCover", h.cloudCover.orNull())
                .put("thunderChance", h.thunderChance.orNull()).put("visibilityMiles", h.visibilityMiles.orNull())
                .put("condition", h.condition.orNull())
        }))
        put("daily", JSONArray(f.daily.map { d ->
            JSONObject().put("date", d.date.toString()).put("high", d.high.orNull()).put("low", d.low.orNull())
                .put("precipChance", d.precipChance.orNull()).put("kind", d.kind.name)
                .put("dayText", d.dayText.orNull()).put("nightText", d.nightText.orNull())
                .put("dayWind", d.dayWind?.let(::windJson).orNull()).put("nightWind", d.nightWind?.let(::windJson).orNull())
                .put("dayCondition", d.dayCondition.orNull()).put("nightCondition", d.nightCondition.orNull())
                .put("nightKind", d.nightKind?.name.orNull())
                .put("dayChance", d.dayChance.orNull()).put("nightChance", d.nightChance.orNull())
        }))
        put("alerts", JSONArray(f.alerts.map { a ->
            JSONObject().put("event", a.event).put("headline", a.headline.orNull())
                .put("severity", a.severity.orNull()).put("description", a.description.orNull())
                .put("instruction", a.instruction.orNull()).put("area", a.area.orNull())
                .put("ends", a.ends?.toString().orNull()).put("urgency", a.urgency.orNull())
                .put("certainty", a.certainty.orNull()).put("onset", a.onset?.toString().orNull())
        }))
        put("uvToday", f.uvToday.orNull())
        put("airQuality", f.airQuality?.let { a ->
            JSONObject().put("aqi", a.aqi.orNull()).put("category", a.category)
                .put("pollutant", a.pollutant.orNull()).put("reportingArea", a.reportingArea.orNull())
        }.orNull())
        put("notes", JSONArray(f.notes))
        put("fetchedAt", f.fetchedAt.toString())
        put("zone", f.zone.id)
        put("precipitation", f.precipitation?.let { p ->
            JSONObject().put("liquidInches", p.liquidInches.orNull()).put("snowInches", p.snowInches.orNull())
                .put("hours", p.hours).put("iceInches", p.iceInches.orNull())
        }.orNull())
        put("stationHistory", JSONArray(f.stationHistory.map { r ->
            JSONObject().put("time", r.time.toString()).put("visibilityMiles", r.visibilityMiles.orNull())
                .put("humidity", r.humidity.orNull()).put("pressureInHg", r.pressureInHg.orNull())
                .put("tempF", r.tempF.orNull())
        }))
    }.toString()

    /** Reads a forecast written by [encode]. Throws when the text isn't a forecast. */
    fun decode(text: String): Forecast {
        val o = JSONObject(text)
        val p = o.getJSONObject("place")
        val c = o.getJSONObject("current")
        return Forecast(
            place = Place(p.getDouble("lat"), p.getDouble("lon"), p.getString("name")),
            current = Current(
                tempF = c.intOrNull("tempF"),
                condition = c.getString("condition"),
                kind = WeatherKind.valueOf(c.getString("kind")),
                humidity = c.intOrNull("humidity"),
                windMph = c.intOrNull("windMph"),
                windDirection = c.stringOrNull("windDirection"),
                pressureInHg = c.doubleOrNull("pressureInHg"),
                visibilityMiles = c.doubleOrNull("visibilityMiles"),
                highF = c.intOrNull("highF"),
                lowF = c.intOrNull("lowF"),
                feelsLikeF = c.intOrNull("feelsLikeF"),
                gustMph = c.intOrNull("gustMph"),
                dewPointF = c.intOrNull("dewPointF"),
                rainLastHourInches = c.doubleOrNull("rainLastHourInches"),
                rainLast3HoursInches = c.doubleOrNull("rainLast3HoursInches"),
                rainLast6HoursInches = c.doubleOrNull("rainLast6HoursInches"),
            ),
            hourly = o.getJSONArray("hourly").objects { h ->
                Hour(
                    time = LocalDateTime.parse(h.getString("time")),
                    tempF = h.getInt("tempF"),
                    precipChance = h.intOrNull("precipChance"),
                    kind = WeatherKind.valueOf(h.getString("kind")),
                    windMph = h.intOrNull("windMph"),
                    gustMph = h.intOrNull("gustMph"),
                    windDirection = h.stringOrNull("windDirection"),
                    humidity = h.intOrNull("humidity"),
                    dewPointF = h.intOrNull("dewPointF"),
                    feelsLikeF = h.intOrNull("feelsLikeF"),
                    cloudCover = h.intOrNull("cloudCover"),
                    thunderChance = h.intOrNull("thunderChance"),
                    visibilityMiles = h.doubleOrNull("visibilityMiles"),
                    condition = h.stringOrNull("condition"),
                )
            },
            daily = o.getJSONArray("daily").objects { d ->
                Day(
                    date = LocalDate.parse(d.getString("date")),
                    high = d.intOrNull("high"),
                    low = d.intOrNull("low"),
                    precipChance = d.intOrNull("precipChance"),
                    kind = WeatherKind.valueOf(d.getString("kind")),
                    dayText = d.stringOrNull("dayText"),
                    nightText = d.stringOrNull("nightText"),
                    dayWind = d.optJSONObject("dayWind")?.let(::readWind),
                    nightWind = d.optJSONObject("nightWind")?.let(::readWind),
                    dayCondition = d.stringOrNull("dayCondition"),
                    nightCondition = d.stringOrNull("nightCondition"),
                    nightKind = d.stringOrNull("nightKind")?.let { WeatherKind.valueOf(it) },
                    dayChance = d.intOrNull("dayChance"),
                    nightChance = d.intOrNull("nightChance"),
                )
            },
            alerts = o.getJSONArray("alerts").objects { a ->
                Alert(
                    event = a.getString("event"),
                    headline = a.stringOrNull("headline"),
                    severity = a.stringOrNull("severity"),
                    description = a.stringOrNull("description"),
                    instruction = a.stringOrNull("instruction"),
                    area = a.stringOrNull("area"),
                    ends = a.stringOrNull("ends")?.let { Instant.parse(it) },
                    urgency = a.stringOrNull("urgency"),
                    certainty = a.stringOrNull("certainty"),
                    onset = a.stringOrNull("onset")?.let { Instant.parse(it) },
                )
            },
            uvToday = o.intOrNull("uvToday"),
            airQuality = o.optJSONObject("airQuality")?.let { a ->
                AirQuality(
                    aqi = a.intOrNull("aqi"),
                    category = a.getString("category"),
                    pollutant = a.stringOrNull("pollutant"),
                    reportingArea = a.stringOrNull("reportingArea"),
                )
            },
            notes = o.getJSONArray("notes").let { n -> List(n.length()) { n.getString(it) } },
            fetchedAt = Instant.parse(o.getString("fetchedAt")),
            precipitation = o.optJSONObject("precipitation")?.let { p ->
                Precipitation(
                    liquidInches = p.doubleOrNull("liquidInches"),
                    snowInches = p.doubleOrNull("snowInches"),
                    hours = p.getInt("hours"),
                    iceInches = p.doubleOrNull("iceInches"),
                )
            },
            // Before the zone was kept, these times were in UTC but marked as local, so they're left out.
            stationHistory = if (o.isNull("zone")) emptyList() else o.optJSONArray("stationHistory")?.objects { r ->
                StationReading(
                    time = LocalDateTime.parse(r.getString("time")),
                    visibilityMiles = r.doubleOrNull("visibilityMiles"),
                    humidity = r.intOrNull("humidity"),
                    pressureInHg = r.doubleOrNull("pressureInHg"),
                    tempF = r.intOrNull("tempF"),
                )
            } ?: emptyList(),
            zone = o.stringOrNull("zone")?.let { ZoneId.of(it) } ?: ZoneId.systemDefault(),
        )
    }

    /** A day's wind as a JSON object. */
    private fun windJson(w: WindRange): JSONObject =
        JSONObject().put("direction", w.direction.orNull()).put("lowMph", w.lowMph).put("highMph", w.highMph)

    /** A day's wind written by [windJson]. */
    private fun readWind(o: JSONObject): WindRange =
        WindRange(o.stringOrNull("direction"), o.getInt("lowMph"), o.getInt("highMph"))

    /** JSON null for a missing value, so it's written as null rather than left out. */
    private fun Any?.orNull(): Any = this ?: JSONObject.NULL

    /** The integer under [key], or null when it's missing or null. */
    private fun JSONObject.intOrNull(key: String): Int? = if (isNull(key) || !has(key)) null else getInt(key)

    /** The number under [key], or null when it's missing or null. */
    private fun JSONObject.doubleOrNull(key: String): Double? = if (isNull(key) || !has(key)) null else getDouble(key)

    /** The text under [key], or null when it's missing or null. */
    private fun JSONObject.stringOrNull(key: String): String? = if (isNull(key) || !has(key)) null else getString(key)

    /** Reads each object in the array with [read]. */
    private fun <T> JSONArray.objects(read: (JSONObject) -> T): List<T> = List(length()) { read(getJSONObject(it)) }
}

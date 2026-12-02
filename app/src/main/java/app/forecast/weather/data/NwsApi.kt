package app.forecast.weather.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The National Weather Service's public API (api.weather.gov): the forecast for a point, the
 * current conditions at the nearest station, and active alerts. It needs no key; the User-Agent
 * from [Http] is all it asks for. Times in its answers are already in the place's own time zone,
 * so the first 19 characters of each timestamp are read as a local time with no offset.
 */
object NwsApi {
    private const val BASE = "https://api.weather.gov"
    private const val GEO_JSON = "application/geo+json"

    /**
     * Where the NWS forecasts a point: the URLs for its daily and hourly forecasts, the station
     * list for current conditions, and the city and state the NWS names for it.
     */
    class Grid(
        val forecastUrl: String,
        val hourlyUrl: String,
        val stationsUrl: String?,
        val city: String?,
        val state: String?,
        val gridDataUrl: String? = null,
    )

    /** Looks up the NWS grid for a coordinate. Call once per place and keep the result. */
    fun grid(lat: Double, lon: Double): Grid {
        val props = JSONObject(Http.get("$BASE/points/${coord(lat)},${coord(lon)}", GEO_JSON))
            .getJSONObject("properties")
        val rel = props.optJSONObject("relativeLocation")?.optJSONObject("properties")
        return Grid(
            forecastUrl = props.getString("forecast"),
            hourlyUrl = props.getString("forecastHourly"),
            stationsUrl = props.optString("observationStations").ifEmpty { null },
            city = rel?.optString("city")?.ifEmpty { null },
            state = rel?.optString("state")?.ifEmpty { null },
            gridDataUrl = props.optString("forecastGridData").ifEmpty { null },
        )
    }

    /**
     * The overnight low for each date that the grid data gives, in °F. Grid data runs further
     * ahead than the period list, so it fills a night the list doesn't reach. Only values that
     * start in the evening count as a night's low; a morning value is the day's, not the night's.
     */
    fun parseGridMinimums(props: JSONObject): Map<LocalDate, Int> {
        val layer = props.optJSONObject("minTemperature") ?: return emptyMap()
        val values = layer.optJSONArray("values") ?: return emptyMap()
        val fahrenheit = layer.optString("uom").endsWith("degF")
        val lows = mutableMapOf<LocalDate, Int>()
        for (i in 0 until values.length()) {
            val v = values.getJSONObject(i)
            if (v.isNull("value")) continue
            val start = OffsetDateTime.parse(v.getString("validTime").substringBefore('/'))
                .atZoneSameInstant(ZoneId.systemDefault())
            if (start.hour < 12) continue
            val value = v.getDouble("value")
            lows.putIfAbsent(start.toLocalDate(), if (fahrenheit) Math.round(value).toInt() else celsiusToF(value))
        }
        return lows
    }

    /**
     * The night's sky and chance of rain for each date the grid data covers, to fill a night the
     * period list doesn't reach. A night runs from 6 PM to 6 AM in [zone], as the period list's
     * nights do, and is left out unless the grid data covers all of it. The chance is the highest
     * in that time. The wording is built from the grid's weather and sky cover the way the period
     * list words a night, such as "Mostly Cloudy then Chance Rain And Snow": the weather where
     * there is some, the sky where there is none, the first and last of these joined by "then".
     * The icon also takes the night's strongest wind, so a dry, windy night shows the windy icon.
     */
    fun parseGridNights(props: JSONObject, zone: ZoneId = ZoneId.systemDefault()): Map<LocalDate, GridNight> {
        val sky = parseCloudCover(props)
        if (sky.isEmpty()) return emptyMap()
        val chances = parseLayer(props, "probabilityOfPrecipitation") { value, _ -> Math.round(value).toInt() }
        val weather = parseWeather(props)
        val winds = parseLayer(props, "windSpeed") { value, unit ->
            if (unit.endsWith("mph") || unit.endsWith("mi_h-1")) Math.round(value).toInt() else kmhToMph(value)
        }
        val covered = sky.minOf { it.first } to sky.maxOf { it.second }
        val nights = mutableMapOf<LocalDate, GridNight>()
        for (date in sky.map { it.first.atZone(zone).toLocalDate() }.toSortedSet()) {
            val from = date.atTime(18, 0).atZone(zone).toInstant()
            val to = date.plusDays(1).atTime(6, 0).atZone(zone).toInstant()
            if (from < covered.first || to > covered.second) continue
            val hours = generateSequence(from) { it.plusSeconds(3600) }.takeWhile { it < to }.toList()
            val wet = hours.map { hour -> weather.firstOrNull { hour >= it.first && hour < it.second }?.third }
            // The sky is worded once for the dry hours together, so small changes in cover don't split it.
            val dryCover = hours.filterIndexed { i, _ -> wet[i] == null }.ifEmpty { hours }
                .mapNotNull { hour -> sky.firstOrNull { hour >= it.first && hour < it.second }?.third }
            val skyWords = nightSky(if (dryCover.isEmpty()) 100 else dryCover.average().roundToInt())
            val words = nightWording(wet.map { it ?: skyWords })
            nights[date] = GridNight(
                condition = words,
                kind = kindOf(words, isDaytime = false, windMph = winds.filter { it.first < to && it.second > from }.maxOfOrNull { it.third }),
                chance = chances.filter { it.first < to && it.second > from }.maxOfOrNull { it.third },
            )
        }
        return nights
    }

    /**
     * Words a night from its hours, each worded on its own: runs of the same words are merged, runs
     * of a single hour are dropped when there's more than one run, and the first and last runs are
     * joined by "then" when they differ.
     */
    internal fun nightWording(hourly: List<String>): String {
        fun runs(words: List<String>): List<Pair<String, Int>> =
            words.fold(mutableListOf<Pair<String, Int>>()) { acc, w ->
                if (acc.lastOrNull()?.first == w) acc[acc.lastIndex] = w to acc.last().second + 1 else acc += w to 1
                acc
            }
        var merged = runs(hourly)
        if (merged.size > 1) merged = runs(merged.filter { it.second > 1 }.ifEmpty { merged }.flatMap { (w, n) -> List(n) { w } })
        val first = merged.first().first
        val last = merged.last().first
        return if (first == last) first else "$first then $last"
    }

    /** The period list's words for a night sky with [cover] percent cloud, from "Clear" to "Cloudy". */
    internal fun nightSky(cover: Int): String = when {
        cover <= 12 -> "Clear"
        cover <= 37 -> "Mostly Clear"
        cover <= 62 -> "Partly Cloudy"
        cover <= 87 -> "Mostly Cloudy"
        else -> "Cloudy"
    }

    /**
     * The grid's weather layer as stretches of time with their wording, such as "Chance Light Rain"
     * or "Rain And Snow Likely". Stretches with no weather are left out.
     */
    private fun parseWeather(props: JSONObject): List<Triple<Instant, Instant, String>> {
        val values = props.optJSONObject("weather")?.optJSONArray("values") ?: return emptyList()
        return (0 until values.length()).mapNotNull { i ->
            val v = values.getJSONObject(i)
            val words = v.optJSONArray("value")?.let(::weatherWords) ?: return@mapNotNull null
            val (startText, length) = v.getString("validTime").split('/').let { it[0] to it.getOrElse(1) { "PT1H" } }
            val start = Instant.from(OffsetDateTime.parse(startText))
            Triple(start, start.plus(java.time.Duration.parse(length)), words)
        }
    }

    /**
     * Words one stretch of the grid's weather the way the period list does: up to two kinds of
     * weather joined by "And", with "Light" or "Heavy" when the grid says so (once when they share
     * it), and the first one's coverage, such as "Chance" in front or "Likely" behind. Null when there's no weather.
     */
    internal fun weatherWords(entries: JSONArray): String? {
        val items = (0 until entries.length()).map { entries.getJSONObject(it) }.filter { !it.isNull("weather") }
        if (items.isEmpty()) return null
        fun titled(code: String) = code.split('_').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
        val kinds = items.map { e ->
            val intensity = if (e.isNull("intensity")) "" else when (e.getString("intensity")) {
                "light", "very_light" -> "Light "
                "heavy" -> "Heavy "
                else -> ""
            }
            intensity to titled(e.getString("weather"))
        }.distinct().take(2)
        // A shared intensity is said once, in front: "Light Rain And Snow".
        val names = if (kinds.map { it.first }.distinct().size == 1) kinds.first().first + kinds.joinToString(" And ") { it.second }
        else kinds.joinToString(" And ") { it.first + it.second }
        val coverage = items.first().let { if (it.isNull("coverage")) "" else it.getString("coverage") }
        return when (coverage) {
            "likely" -> "$names Likely"
            "slight_chance", "chance", "isolated", "scattered", "patchy", "widespread", "numerous" -> "${titled(coverage)} $names"
            "areas" -> "Areas Of $names"
            else -> names
        }
    }

    /**
     * The grid data at [gridDataUrl]: the hour-by-hour layers behind the forecast. Downloaded once
     * per refresh and read by [parseGridMinimums], [parseGridNights], [parsePrecipitation] and [parseGusts].
     */
    fun gridData(gridDataUrl: String): JSONObject =
        JSONObject(Http.get(gridDataUrl, GEO_JSON)).getJSONObject("properties")

    /**
     * The forecast wind gust for each stretch of time in the grid data, in mph, as the start, the
     * end and the gust. A stretch can cover several hours. Empty when the grid data has no gusts.
     */
    fun parseGusts(props: JSONObject): List<Triple<Instant, Instant, Int>> =
        parseLayer(props, "windGust") { value, unit ->
            if (unit.endsWith("mph") || unit.endsWith("mi_h-1")) Math.round(value).toInt() else kmhToMph(value)
        }

    /** The forecast feels-like temperature for each stretch of time in the grid data, in °F. */
    fun parseFeelsLike(props: JSONObject): List<Triple<Instant, Instant, Int>> =
        parseLayer(props, "apparentTemperature") { value, unit ->
            if (unit.endsWith("degF")) Math.round(value).toInt() else celsiusToF(value)
        }

    /** The forecast chance of thunder for each stretch of time, as a percentage. */
    fun parseThunder(props: JSONObject): List<Triple<Instant, Instant, Int>> =
        parseLayer(props, "probabilityOfThunder") { value, _ -> Math.round(value).toInt() }

    /** The forecast visibility for each stretch of time, in metres (miles are worked out by the caller). */
    fun parseVisibility(props: JSONObject): List<Triple<Instant, Instant, Int>> =
        parseLayer(props, "visibility") { value, unit ->
            if (unit.endsWith("km")) Math.round(value * 1000).toInt() else Math.round(value).toInt()
        }

    /** The forecast share of the sky covered by cloud for each stretch of time, as a percentage. */
    fun parseCloudCover(props: JSONObject): List<Triple<Instant, Instant, Int>> =
        parseLayer(props, "skyCover") { value, _ -> Math.round(value).toInt() }

    /**
     * One grid data layer as stretches of time: the start, the end and the value, turned into the
     * app's unit by [convert], which gets the value and the layer's unit name. A stretch can cover
     * several hours. Empty when the layer is missing; stretches with no value are left out.
     */
    private fun parseLayer(props: JSONObject, name: String, convert: (Double, String) -> Int): List<Triple<Instant, Instant, Int>> {
        val layer = props.optJSONObject(name) ?: return emptyList()
        val values = layer.optJSONArray("values") ?: return emptyList()
        val unit = layer.optString("uom")
        return (0 until values.length()).mapNotNull { i ->
            val v = values.getJSONObject(i)
            if (v.isNull("value")) return@mapNotNull null
            val (startText, length) = v.getString("validTime").split('/').let { it[0] to it.getOrElse(1) { "PT1H" } }
            val start = Instant.from(OffsetDateTime.parse(startText))
            Triple(start, start.plus(java.time.Duration.parse(length)), convert(v.getDouble("value"), unit))
        }
    }

    /**
     * Adds up the rain, snow and ice layers of grid data that start inside the window from [from] for
     * [hours] hours, and returns the totals in inches. Each layer names its own unit: millimetres
     * are converted, inches are used as they are, and millimetres are assumed when no unit is given.
     * A layer missing from the data gives null for that amount, and an empty layer gives 0.
     */
    fun parsePrecipitation(props: JSONObject, from: Instant, hours: Int): Precipitation {
        val end = from.plusSeconds(hours * 3600L)
        fun totalInches(layerName: String): Double? {
            val layer = props.optJSONObject(layerName) ?: return null
            val values = layer.optJSONArray("values") ?: return null
            val toInches = if (layer.optString("uom").endsWith("in")) 1.0 else 1.0 / MM_PER_INCH
            var inches = 0.0
            for (i in 0 until values.length()) {
                val v = values.getJSONObject(i)
                if (v.isNull("value")) continue
                val start = Instant.from(OffsetDateTime.parse(v.getString("validTime").substringBefore('/')))
                if (start >= from && start < end) inches += v.getDouble("value") * toInches
            }
            return inches
        }
        return Precipitation(
            liquidInches = totalInches("quantitativePrecipitation"),
            snowInches = totalInches("snowfallAmount"),
            hours = hours,
            iceInches = totalInches("iceAccumulation"),
        )
    }

    /** Millimetres in one inch. */
    private const val MM_PER_INCH = 25.4

    /**
     * Current conditions at the station nearest the point (the first one the NWS lists). Returns
     * null when there's no station or it has no recent reading; the caller then uses the first
     * hour of the forecast instead.
     */
    fun currentObservation(stationsUrl: String): Current? {
        val stations = JSONObject(Http.get(stationsUrl, GEO_JSON)).optJSONArray("observationStations")
        if (stations == null || stations.length() == 0) return null
        val props = JSONObject(Http.get(stations.getString(0) + "/observations/latest", GEO_JSON))
            .getJSONObject("properties")
        val tempC = number(props, "temperature")
        val text = props.optString("textDescription")
        // The reading's own time decides day or night, since the observation has no flag for it.
        val hour = localTime(props.getString("timestamp")).hour
        return Current(
            tempF = tempC?.let { celsiusToF(it) },
            // Many automated stations leave the description empty; the caller then takes the
            // condition from the forecast for this hour, so it's left empty here.
            condition = text,
            kind = kindOf(text, isDaytime = hour in 6..19, windMph = number(props, "windSpeed")?.let { kmhToMph(it) }),
            humidity = number(props, "relativeHumidity")?.let { Math.round(it).toInt() },
            windMph = number(props, "windSpeed")?.let { kmhToMph(it) },
            windDirection = number(props, "windDirection")?.let { compassPoint(it) },
            pressureInHg = number(props, "barometricPressure")?.let { pascalToInHg(it) },
            visibilityMiles = number(props, "visibility")?.let { metersToMiles(it) },
            highF = null,
            lowF = null,
            feelsLikeF = (number(props, "heatIndex") ?: number(props, "windChill"))?.let { celsiusToF(it) },
            gustMph = number(props, "windGust")?.let { kmhToMph(it) },
            dewPointF = number(props, "dewpoint")?.let { celsiusToF(it) },
            rainLastHourInches = number(props, "precipitationLastHour")?.let { it / MM_PER_INCH },
            rainLast3HoursInches = number(props, "precipitationLast3Hours")?.let { it / MM_PER_INCH },
            rainLast6HoursInches = number(props, "precipitationLast6Hours")?.let { it / MM_PER_INCH },
        )
    }

    /**
     * Observations from the nearest station over the last [hours] hours, oldest first. Empty when
     * there's no station. A failed request throws, and the caller decides what to show.
     */
    fun stationHistory(stationsUrl: String, now: Instant, hours: Int = 24): List<StationReading> {
        val stations = JSONObject(Http.get(stationsUrl, GEO_JSON)).optJSONArray("observationStations")
        if (stations == null || stations.length() == 0) return emptyList()
        val since = now.minusSeconds(hours * 3600L).truncatedTo(ChronoUnit.SECONDS)
        val features = JSONObject(Http.get("${stations.getString(0)}/observations?start=$since", GEO_JSON))
            .optJSONArray("features") ?: return emptyList()
        return parseStationHistory(features)
    }

    /**
     * Reads observation features into readings, oldest first. Visibility is converted from metres to
     * miles, pressure from pascals to inches of mercury and temperature from °C to °F, as in
     * [currentObservation]. A value the
     * station left out stays null.
     */
    fun parseStationHistory(features: JSONArray): List<StationReading> =
        (0 until features.length()).map { i ->
            val p = features.getJSONObject(i).getJSONObject("properties")
            StationReading(
                time = localTime(p.getString("timestamp")),
                visibilityMiles = number(p, "visibility")?.let { metersToMiles(it) },
                humidity = number(p, "relativeHumidity")?.let { Math.round(it).toInt() },
                pressureInHg = number(p, "barometricPressure")?.let { pascalToInHg(it) },
                tempF = number(p, "temperature")?.let { celsiusToF(it) },
            )
        }.sortedBy { it.time }

    /** Active alerts (warnings, watches and advisories) for a point. */
    fun alerts(lat: Double, lon: Double): List<Alert> {
        val features = JSONObject(Http.get("$BASE/alerts/active?point=${coord(lat)},${coord(lon)}", GEO_JSON))
            .optJSONArray("features") ?: return emptyList()
        return (0 until features.length()).map { i ->
            val p = features.getJSONObject(i).getJSONObject("properties")
            Alert(
                event = p.optString("event", "Weather alert"),
                headline = p.optString("headline").ifEmpty { null },
                severity = p.optString("severity").ifEmpty { null },
                description = p.optString("description").ifEmpty { null },
                instruction = p.optString("instruction").ifEmpty { null },
                area = p.optString("areaDesc").ifEmpty { null },
                ends = instantOrNull(p.optString("ends").ifEmpty { null } ?: p.optString("expires")),
                urgency = p.optString("urgency").ifEmpty { null }?.takeIf { it != "Unknown" },
                certainty = p.optString("certainty").ifEmpty { null }?.takeIf { it != "Unknown" },
                onset = instantOrNull(p.optString("onset")),
            )
        }
    }

    /**
     * Turns the NWS day and night periods into one [Day] per day. The NWS lists a day period and
     * then its night period; a list that starts at night gives the first day a low only.
     */
    fun parseDaily(periods: JSONArray): List<Day> {
        val days = mutableListOf<Day>()
        var i = 0
        while (i < periods.length()) {
            val p = periods.getJSONObject(i)
            val start = localTime(p.getString("startTime"))
            if (p.getBoolean("isDaytime")) {
                val night = periods.optJSONObject(i + 1)?.takeIf { !it.getBoolean("isDaytime") }
                days += Day(
                    date = start.toLocalDate(),
                    high = tempF(p),
                    low = night?.let { tempF(it) },
                    precipChance = precipChance(p) ?: night?.let { precipChance(it) },
                    kind = kindOf(p.getString("shortForecast"), isDaytime = true, windMph = windRange(p)?.highMph),
                    dayText = p.optString("detailedForecast").ifEmpty { null },
                    nightText = night?.optString("detailedForecast")?.ifEmpty { null },
                    dayWind = windRange(p),
                    nightWind = night?.let { windRange(it) },
                    dayCondition = p.optString("shortForecast").ifEmpty { null },
                    nightCondition = night?.optString("shortForecast")?.ifEmpty { null },
                    nightKind = night?.let { kindOf(it.getString("shortForecast"), isDaytime = false, windMph = windRange(it)?.highMph) },
                    dayChance = precipChance(p),
                    nightChance = night?.let { precipChance(it) },
                )
                i += if (night != null) 2 else 1
            } else {
                days += Day(
                    date = start.toLocalDate(),
                    high = null,
                    low = tempF(p),
                    precipChance = precipChance(p),
                    kind = kindOf(p.getString("shortForecast"), isDaytime = false, windMph = windRange(p)?.highMph),
                    nightText = p.optString("detailedForecast").ifEmpty { null },
                    nightWind = windRange(p),
                    nightCondition = p.optString("shortForecast").ifEmpty { null },
                    nightKind = kindOf(p.getString("shortForecast"), isDaytime = false, windMph = windRange(p)?.highMph),
                    nightChance = precipChance(p),
                )
                i += 1
            }
        }
        return days
    }

    /**
     * The first [limit] hours of the hourly forecast. The NWS marks an hour as day or night on a
     * fixed clock, about 6 AM to 6 PM, so with the place's [lat] and [lon] the sun or moon comes
     * from whether the middle of the hour falls between the real sunrise and sunset instead, so an
     * hour that's mostly daylight shows the sun.
     */
    fun parseHourly(periods: JSONArray, limit: Int, lat: Double? = null, lon: Double? = null): List<Hour> {
        val count = minOf(limit, periods.length())
        return (0 until count).map { i ->
            val p = periods.getJSONObject(i)
            val start = p.getString("startTime")
            val kind = kindOf(p.getString("shortForecast"), p.getBoolean("isDaytime"), windFromText(p.optString("windSpeed")))
            Hour(
                time = localTime(start),
                tempF = tempF(p),
                precipChance = precipChance(p),
                kind = if (lat == null || lon == null) kind else isSunUp(start, lat, lon, minutesIn = 30)?.let { kindAt(kind, it) } ?: kind,
                windMph = windFromText(p.optString("windSpeed")),
                windDirection = p.optString("windDirection").ifEmpty { null },
                humidity = number(p, "relativeHumidity")?.let { Math.round(it).toInt() },
                dewPointF = number(p, "dewpoint")?.let { celsiusToF(it) },
                condition = p.optString("shortForecast").ifEmpty { null },
            )
        }
    }

    /**
     * Whether the sun is up [minutesIn] minutes after [stamp], an NWS time with its offset, at ([lat], [lon]). Null on a
     * day with no sunrise or sunset (far north in Alaska), where the NWS's own flag is kept.
     */
    internal fun isSunUp(stamp: String, lat: Double, lon: Double, minutesIn: Long = 0): Boolean? {
        val time = OffsetDateTime.parse(stamp).plusMinutes(minutesIn)
        val sun = Astronomy.sun(time.toLocalDate(), lat, lon)
        val rise = sun.sunrise ?: return null
        val set = sun.sunset ?: return null
        val instant = time.toInstant()
        return !instant.isBefore(rise) && instant.isBefore(set)
    }

    /**
     * The periods of a forecast at [url]: the daily URL gives day and night periods (see
     * [parseDaily]), the hourly URL gives one period per hour (see [parseHourly]).
     */
    fun periods(url: String): JSONArray =
        JSONObject(Http.get(url, GEO_JSON)).getJSONObject("properties").getJSONArray("periods")

    /**
     * The first and last few periods as text for the Debug Notes card: count, then each period's
     * name, day or night, and temperature. The end shows whether the list stops early.
     */
    fun describePeriods(periods: JSONArray): String {
        val n = periods.length()
        fun one(i: Int): String {
            val p = periods.getJSONObject(i)
            return "${p.optString("name")} ${if (p.getBoolean("isDaytime")) "day" else "night"} ${tempF(p)}°"
        }
        val head = (0 until minOf(n, 8)).map { one(it) }
        val tail = if (n > 12) (n - 4 until n).map { one(it) } else emptyList()
        return "$n periods: " + (head + tail).joinToString(" | ")
    }

    /** A period's temperature in °F, converting when the service gives °C. */
    private fun tempF(p: JSONObject): Int {
        val t = p.getInt("temperature")
        return if (p.optString("temperatureUnit") == "C") celsiusToF(t.toDouble()) else t
    }

    /** A period's chance of rain as a percentage, or null when the service gives none. */
    private fun precipChance(p: JSONObject): Int? {
        val prob = p.optJSONObject("probabilityOfPrecipitation") ?: return null
        return if (prob.isNull("value")) null else prob.getInt("value")
    }

    /**
     * A period's wind as a [WindRange], from a phrase such as "5 to 10 mph" and its direction.
     * Null when the phrase has no number.
     */
    private fun windRange(p: JSONObject): WindRange? {
        val speeds = Regex("""\d+""").findAll(p.optString("windSpeed")).map { it.value.toInt() }.toList()
        if (speeds.isEmpty()) return null
        return WindRange(p.optString("windDirection").ifEmpty { null }, speeds.min(), speeds.max())
    }

    /** The highest mph figure in a wind phrase such as "5 to 10 mph". */
    private fun windFromText(text: String): Int? =
        Regex("""\d+""").findAll(text).map { it.value.toInt() }.maxOrNull()

    /** An NWS time with its offset as an [Instant], or null when it's empty or can't be read. */
    private fun instantOrNull(text: String?): Instant? =
        text?.ifEmpty { null }?.let { runCatching { Instant.from(OffsetDateTime.parse(it)) }.getOrNull() }

    /** A numeric field inside an observation's `{ "value": … }` object, or null when it's empty. */
    private fun number(props: JSONObject, key: String): Double? {
        val obj = props.optJSONObject(key) ?: return null
        return if (obj.isNull("value")) null else obj.getDouble("value")
    }

    /** Reads an NWS timestamp as the local time at the place, ignoring its offset. */
    private fun localTime(stamp: String): LocalDateTime = LocalDateTime.parse(stamp.substring(0, 19))

    /** Coordinates as the NWS wants them: at most four decimal places. */
    private fun coord(v: Double): String = String.format(Locale.US, "%.4f", v)

    private fun celsiusToF(c: Double): Int = Math.round(c * 9 / 5 + 32).toInt()
    private fun kmhToMph(kmh: Double): Int = Math.round(kmh * 0.621371).toInt()
    private fun pascalToInHg(pa: Double): Double = Math.round(pa * 0.0002953 * 100) / 100.0
    private fun metersToMiles(m: Double): Double = Math.round(m * 0.000621371 * 10) / 10.0
}

package app.forecast.weather.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId

/**
 * Builds one [Forecast] for a coordinate by asking every service. The National Weather Service
 * comes first, since its answer gives the city and the grid the other lookups need; the rest then
 * run side by side. A failure in a supporting service (alerts, UV, air quality, county name) only
 * adds a note; a failure to get the basic forecast fails the whole load. Air quality is asked of
 * the weather relay at [airQualityRelay]; an empty address leaves air quality out. [cache] keeps the
 * answers that hardly change, so a refresh asks for less.
 */
class WeatherRepository(private val airQualityRelay: String, private val cache: PlaceCache) {

    /**
     * Loads the forecast for ([lat], [lon]). A searched place passes its own [nameOverride] so
     * the name the user picked is shown; otherwise the weather service's city is used. Throws
     * when the National Weather Service can't be reached. Reading the answers is slow enough to hold
     * up the screen, so all of it runs away from the main thread.
     */
    suspend fun forecastFor(lat: Double, lon: Double, nameOverride: String? = null): Forecast = withContext(Dispatchers.Default) {
        val saved = cache.grid(lat, lon)
        if (saved != null) {
            try {
                return@withContext load(saved, lat, lon, nameOverride)
            } catch (e: HttpException) {
                // The service has redrawn its grid since it was saved, so look the place up again.
                if (e.code != 404) throw e
                cache.clearGrid()
            }
        }
        val grid = withContext(Dispatchers.IO) { NwsApi.grid(lat, lon) }
        cache.saveGrid(lat, lon, grid)
        load(grid, lat, lon, nameOverride)
    }

    /** What one station says: the conditions now, and its readings for the last 24 hours. */
    private class Station(val current: Current?, val history: List<StationReading>)

    /**
     * Asks the nearest station, and the next nearest when that one can't be reached or has no recent
     * temperature. Null when the place has no stations; throws when none of them answers.
     */
    private fun station(grid: NwsApi.Grid, zone: ZoneId, now: Instant): Station? {
        val url = grid.stationsUrl ?: return null
        val stations = cache.stations(url) ?: NwsApi.stations(url).take(STATIONS).also { cache.saveStations(url, it) }
        var best: Result<Station>? = null
        for (address in stations) {
            val answer = runCatching {
                val features = NwsApi.observations(address, now)
                Station(NwsApi.latestReading(features, now, zone), NwsApi.parseStationHistory(features, zone))
            }
            if (answer.getOrNull()?.current?.tempF != null) return answer.getOrThrow()
            if (best == null || best.isFailure) best = answer
        }
        return best?.getOrThrow()
    }

    /** The day's UV peak for the place, asked for once a day. Null when the EPA has none for it. */
    private fun uvPeak(city: String, state: String, today: LocalDate): Int? {
        val key = "$city|$state|$today"
        cache.uv(key)?.let { return it }
        return EpaUvApi.todayPeak(city, state, today)?.also { if (it.dated) cache.saveUv(key, it.value) }?.value
    }

    /** Loads everything for ([lat], [lon]), whose [grid] is known. */
    private suspend fun load(grid: NwsApi.Grid, lat: Double, lon: Double, nameOverride: String?): Forecast = coroutineScope {
        val notes = mutableListOf<String>()
        val now = Instant.now()
        val zone = grid.zone ?: ZoneId.systemDefault()
        val localDate = now.atZone(zone).toLocalDate()

        val dailyPeriods = async(Dispatchers.IO) { NwsApi.periods(grid.forecastUrl) }
        val daily = async(Dispatchers.IO) { NwsApi.parseDaily(dailyPeriods.await(), zone) }
        val hourly = async(Dispatchers.IO) { NwsApi.parseHourly(NwsApi.periods(grid.hourlyUrl), HOURS_READ, lat, lon, zone) }
        val gridData = async(Dispatchers.IO) {
            grid.gridDataUrl?.let { url -> runCatching { NwsApi.gridData(url) }.getOrNull() }
        }
        val station = async(Dispatchers.IO) { runCatching { station(grid, zone, now) } }
        val alerts = async(Dispatchers.IO) { runCatching { NwsApi.alerts(lat, lon) } }
        val uv = async(Dispatchers.IO) {
            val city = grid.city
            val state = grid.state
            if (city == null || state == null) Result.success(null)
            else runCatching { uvPeak(city, state, localDate) }
        }
        val air = async(Dispatchers.IO) {
            if (airQualityRelay.isBlank()) Result.success(null)
            else runCatching { AirNowApi.current(airQualityRelay, lat, lon, localDate) }
        }
        val county = async(Dispatchers.IO) { if (grid.city == null) runCatching { CensusApi.county(lat, lon) }.getOrNull() else null }

        // A day the period list doesn't close with a night takes its low from the grid data.
        val gridProps = gridData.await()
        val lowsFromGrid = gridProps?.let { runCatching { NwsApi.parseGridMinimums(it, zone) }.getOrNull() } ?: emptyMap()
        fun layer(read: (JSONObject) -> List<Triple<Instant, Instant, Int>>) =
            gridProps?.let { runCatching { read(it) }.getOrNull() } ?: emptyList()
        val gusts = layer(NwsApi::parseGusts)
        val feelsLike = layer(NwsApi::parseFeelsLike)
        val cloudCover = layer(NwsApi::parseCloudCover)
        val thunder = layer(NwsApi::parseThunder)
        val visibility = layer(NwsApi::parseVisibility)
        val periodDays = daily.await()
        val nightsFromGrid = gridProps?.let { runCatching { NwsApi.parseGridNights(it, zone) }.getOrNull() } ?: emptyMap()
        val daysList = periodDays.map { day ->
            val withLow = if (day.low == null) day.copy(low = lowsFromGrid[day.date]) else day
            // A day with no night period takes the night's sky and chance from the grid data too.
            val night = nightsFromGrid[day.date]
            if (day.high != null && day.nightCondition == null && night != null) {
                withLow.copy(nightCondition = night.condition, nightKind = night.kind, nightChance = night.chance)
            } else withLow
        }
        val fromGrid = periodDays.filter { it.low == null && lowsFromGrid[it.date] != null }
        if (fromGrid.isNotEmpty()) notes += "Lows from grid data: " + fromGrid.joinToString(", ") { "${it.date.dayOfWeek} ${lowsFromGrid[it.date]}°" }
        notes += "Debug: first NWS periods: " + runCatching { NwsApi.describePeriods(dailyPeriods.await()) }.getOrDefault("unavailable")
        // The service's list can start with hours that have already passed.
        val upcomingHours = hourly.await().from(now, zone).take(HOURS)
        val hoursList = upcomingHours.mapIndexed { i, hour ->
            // The night the clocks go back has the same hour twice; the second is the later one.
            val repeated = upcomingHours.getOrNull(i - 1)?.time == hour.time
            val at = hour.time.atZone(zone).let { if (repeated) it.withLaterOffsetAtOverlap() else it }.toInstant()
            hour.copy(
                gustMph = valueAt(gusts, at),
                feelsLikeF = valueAt(feelsLike, at),
                cloudCover = valueAt(cloudCover, at),
                thunderChance = valueAt(thunder, at),
                // Tenths of a mile, as the station readings use.
                visibilityMiles = valueAt(visibility, at)?.let { Math.round(it / 1609.344 * 10) / 10.0 },
            )
        }
        val today = daysList.firstOrNull { it.date == localDate } ?: daysList.firstOrNull()
        val stationResult = station.await()
        val history = stationResult.getOrNull()?.history ?: emptyList()
        val observed = stationResult.getOrNull()?.current
        val current = (observed?.let { reading ->
            if (reading.condition.isNotBlank()) reading
            else {
                notes += "The station gave no condition, so it comes from this hour's forecast."
                conditionFromForecast(reading, hoursList)
            }
        }?.let { temperatureFromForecast(it, hoursList) } ?: fallbackCurrent(hoursList, today))
            .copy(highF = highToday(daysList, history, hoursList, localDate), lowF = today?.low)

        val alertResult = alerts.await()
        val alertList = alertResult.getOrElse { notes += "Alerts couldn't be loaded."; emptyList() }

        val uvResult = uv.await()
        val uvToday = uvResult.getOrElse { notes += "UV index couldn't be loaded."; null }
        if (grid.city == null) notes += "The weather service didn't name a city here, so UV is unavailable."
        else if (uvToday == null && uvResult.isSuccess) notes += "The EPA has no UV index for this city today."

        val precip = gridProps?.let { runCatching { NwsApi.parsePrecipitation(it, now, 24) }.getOrNull() }
        if (precip == null) notes += "Precipitation couldn't be loaded."

        stationResult.exceptionOrNull()?.let { notes += "Station readings couldn't be loaded: ${reasonFor(it)}" }

        val airResult = air.await()
        val airQuality = when {
            airQualityRelay.isBlank() -> { notes += "Air quality isn't set up in this build."; null }
            else -> airResult.getOrElse { notes += "Air quality couldn't be loaded: ${reasonFor(it)}"; null }
        }

        val placeName = nameOverride ?: when {
            grid.city != null && grid.state != null -> "${grid.city}, ${grid.state}"
            else -> county.await() ?: "Current location"
        }

        Forecast(
            place = Place(lat, lon, placeName),
            current = current,
            hourly = hoursList,
            daily = daysList,
            alerts = alertList,
            uvToday = uvToday,
            airQuality = airQuality,
            notes = notes,
            fetchedAt = now,
            precipitation = precip,
            stationHistory = history,
            zone = zone,
        )
    }

    /**
     * The value of the grid stretch in [spans] that covers [at], or null when none does.
     */
    private fun valueAt(spans: List<Triple<Instant, Instant, Int>>, at: Instant): Int? =
        spans.firstOrNull { (start, end, _) -> !at.isBefore(start) && at.isBefore(end) }?.third

    /**
     * The station's [reading] with the condition and icon taken from the first forecast hour, for
     * a station that sent no description. Every other reading stays the station's own.
     */
    private fun conditionFromForecast(reading: Current, hours: List<Hour>): Current {
        val first = hours.firstOrNull() ?: return reading.copy(condition = "Unavailable")
        return reading.copy(condition = first.kind.label(), kind = first.kind)
    }

    /**
     * The station's [reading] with this hour's forecast temperature when the station sent none, so
     * the screen and the widgets don't show a blank where the forecast has a number.
     */
    private fun temperatureFromForecast(reading: Current, hours: List<Hour>): Current {
        val first = hours.firstOrNull()
        if (reading.tempF != null || first == null) return reading
        return reading.copy(tempF = first.tempF, feelsLikeF = reading.feelsLikeF ?: first.feelsLikeF)
    }

    /**
     * The conditions to show when the nearest station has no reading: the first forecast hour
     * stands in for "now", and the wording comes from its kind.
     */
    private fun fallbackCurrent(hours: List<Hour>, today: Day?): Current {
        val first = hours.firstOrNull()
        return Current(
            tempF = first?.tempF,
            condition = first?.kind?.label() ?: "Unavailable",
            kind = first?.kind ?: today?.kind ?: WeatherKind.Sunny,
            humidity = null,
            windMph = first?.windMph,
            windDirection = null,
            pressureInHg = null,
            visibilityMiles = null,
            highF = today?.high,
            lowF = today?.low,
            feelsLikeF = first?.feelsLikeF,
        )
    }

    private companion object {
        /** How many hours are kept: a day to show, and more for when the next refresh comes late. */
        const val HOURS = 36

        /** How many hours are read, enough to still have [HOURS] once any that have passed are dropped. */
        const val HOURS_READ = 48

        /** How many of the nearest stations are worth asking. */
        const val STATIONS = 2
    }

    /** A short reason for a failed request, such as "HTTP 503 from weather-relay.example.dev". */
    private fun reasonFor(e: Throwable): String = (e.message ?: e::class.java.simpleName).take(400)
}

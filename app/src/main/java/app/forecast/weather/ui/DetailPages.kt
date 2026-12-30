package app.forecast.weather.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.forecast.weather.data.Astronomy
import app.forecast.weather.data.Forecast
import app.forecast.weather.data.Units
import app.forecast.weather.data.formatPrecip
import app.forecast.weather.data.formatPressure
import app.forecast.weather.data.formatTemp
import app.forecast.weather.data.formatVisibility
import app.forecast.weather.data.formatWind
import app.forecast.weather.data.placeClock
import app.forecast.weather.data.placeTime
import app.forecast.weather.data.pressureTendency
import app.forecast.weather.data.rainTiming
import app.forecast.weather.data.timePositions
import app.forecast.weather.data.chanceToday
import app.forecast.weather.data.uvCategory
import app.forecast.weather.data.zoneLabel
import app.forecast.weather.ui.components.BackTopBar
import app.forecast.weather.ui.components.GroupedCard
import app.forecast.weather.ui.components.ScaleRow
import app.forecast.weather.ui.components.SectionLabel
import app.forecast.weather.ui.components.TrendChart
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The full-screen pages a tapped card can open. They are laid out like the stock Pixel weather
 * detail pages, but they are the app's own: each one shows only what the app already has. Charts
 * have a labelled scale and say what they show; scales and advice are the app's own wording.
 */
enum class DetailPageKind { Temperature, Wind, AirQuality, Visibility, Sun, Moon, UvIndex, Humidity, Pressure, Precipitation }

/** The page for [kind], with a back arrow that calls [onBack]. */
@Composable
fun DetailPageView(kind: DetailPageKind, forecast: Forecast, units: Units, onBack: () -> Unit) {
    when (kind) {
        DetailPageKind.Temperature -> DetailPage("Temperature", onBack) { TemperatureBody(forecast, units) }
        DetailPageKind.Wind -> DetailPage("Wind", onBack) { WindBody(forecast, units) }
        DetailPageKind.AirQuality -> DetailPage("Air quality", onBack) { AirBody(forecast.airQuality) }
        DetailPageKind.Visibility -> DetailPage("Visibility", onBack) { VisibilityBody(forecast, units) }
        DetailPageKind.Sun -> DetailPage("Sun", onBack) { SunBody(forecast) }
        DetailPageKind.Moon -> DetailPage("Moon", onBack) { MoonBody(forecast) }
        DetailPageKind.UvIndex -> DetailPage("UV index", onBack) { UvBody(forecast.uvToday) }
        DetailPageKind.Humidity -> DetailPage("Humidity", onBack) { HumidityBody(forecast, units) }
        DetailPageKind.Pressure -> DetailPage("Pressure", onBack) { PressureBody(forecast, units) }
        DetailPageKind.Precipitation -> DetailPage("Precipitation", onBack) { PrecipitationBody(forecast, units) }
    }
}

/** A page with a top bar and a scrolling body of cards. */
@Composable
private fun DetailPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars),
    ) {
        BackTopBar(title = title, onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** The large value at the top of a page: a small label, the value, and a line under it. */
@Composable
private fun PageHeader(label: String, value: String, caption: String?) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Light)
        caption?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
    }
}

/** A short explanation under a card, in the quieter text colour. */
@Composable
private fun Explanation(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/**
 * A chart in its own card: the title, a sentence saying what it shows, the chart with its scale,
 * and the highest and lowest values in words. [values] are one per time in [times], in the units
 * [axisLabel] writes; dragging along the chart reads the time as well.
 */
@Composable
private fun ChartCard(
    title: String,
    description: String,
    values: List<Float?>,
    times: List<LocalDateTime>,
    axisLabel: (Float) -> String,
    emptyText: String = "No readings for these hours.",
    fromZero: Boolean = true,
) {
    GroupedCard {
        SectionLabel(title)
        Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TrendChart(
            values = values,
            labels = hourLabels(times),
            readouts = times.map { it.format(CLOCK_FORMAT) },
            modifier = Modifier.padding(top = 8.dp),
            emptyText = emptyText,
            fromZero = fromZero,
            positions = timePositions(times),
            axisLabel = axisLabel,
        )
        val known = values.filterNotNull()
        if (known.isNotEmpty()) {
            Text(
                "Highest ${axisLabel(known.max())} · Lowest ${axisLabel(known.min())}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Labels for a chart's points: the hour at each six-hour mark (12 AM, 6 AM, 12 PM, 6 PM), named once
 * at the first point in that hour. Readings can come every few minutes, so labelling every point
 * would crowd the axis.
 */
private fun hourLabels(times: List<LocalDateTime>): List<String> {
    val named = mutableSetOf<LocalDateTime>()
    return times.map { t ->
        val hour = t.truncatedTo(ChronoUnit.HOURS)
        if (t.hour % 6 == 0 && named.add(hour)) t.format(HOUR_FORMAT) else ""
    }
}

/**
 * The temperature now and how it compares with this time yesterday, the last 24 hours at the
 * nearest station, and the forecast temperature and feels-like for the next 24 hours.
 */
@Composable
private fun ColumnScope.TemperatureBody(forecast: Forecast, units: Units) {
    val c = forecast.current
    val readings = forecast.stationHistory
    PageHeader("Now", formatTemp(units, c.tempF), "Feels like ${formatTemp(units, c.feelsLikeF ?: c.tempF)}")
    yesterdayComparison(c.tempF, readings, LocalDateTime.now(forecast.zone), units)?.let { Explanation(it) }
    ChartCard(
        title = "Temperature, last 24 hours",
        description = "Each reading from the nearest weather station, from earliest to latest.",
        values = readings.map { r -> r.tempF?.let { shownTemp(units, it) } },
        times = readings.map { it.time },
        axisLabel = { "${it.roundToInt()}°" },
        fromZero = false,
    )
    val hours = forecast.hourly.take(24)
    ChartCard(
        title = "Temperature, next 24 hours",
        description = "The forecast temperature for each hour.",
        values = hours.map { shownTemp(units, it.tempF) },
        times = hours.map { it.time },
        axisLabel = { "${it.roundToInt()}°" },
        emptyText = "No forecast for these hours.",
        fromZero = false,
    )
    if (hours.any { it.feelsLikeF != null }) {
        ChartCard(
            title = "Feels like, next 24 hours",
            description = "What the forecast expects the air to feel like each hour, counting wind and humidity.",
            values = hours.map { h -> h.feelsLikeF?.let { shownTemp(units, it) } },
            times = hours.map { it.time },
            axisLabel = { "${it.roundToInt()}°" },
            emptyText = "No forecast for these hours.",
            fromZero = false,
        )
    }
    Explanation("Feels like counts wind chill in the cold and humidity in the heat. When neither applies it matches the air temperature.")
}

/** A temperature given in °F, as the number the chosen units show, for charts. */
private fun shownTemp(units: Units, fahrenheit: Int): Float =
    if (units == Units.Metric) ((fahrenheit - 32) * 5f / 9f) else fahrenheit.toFloat()

/**
 * How the temperature at [now], the place's time, compares with the station's reading closest to 24 hours earlier, such as
 * "5° colder than this time yesterday". Null when there's no reading from about that time.
 */
private fun yesterdayComparison(nowF: Int?, readings: List<app.forecast.weather.data.StationReading>, now: LocalDateTime, units: Units): String? {
    if (nowF == null) return null
    val target = now.minusHours(24)
    // Only a reading within an hour of this time yesterday is a fair comparison.
    val then = readings.filter { it.tempF != null }
        .minByOrNull { kotlin.math.abs(java.time.Duration.between(target, it.time).toMinutes()) }
        ?.takeIf { kotlin.math.abs(java.time.Duration.between(target, it.time).toMinutes()) <= 60 }
        ?.tempF ?: return null
    val diff = (shownTemp(units, nowF) - shownTemp(units, then)).roundToInt()
    return when {
        diff == 0 -> "About the same as this time yesterday."
        diff > 0 -> "$diff° warmer than this time yesterday."
        else -> "${-diff}° colder than this time yesterday."
    }
}

/** The wind now, and the next 24 hours of wind speed and gusts, with the Beaufort scale. */
@Composable
private fun ColumnScope.WindBody(forecast: Forecast, units: Units) {
    val c = forecast.current
    val caption = listOfNotNull(c.windDirection?.let { "From $it" }, c.gustMph?.let { "gusts ${formatWind(units, it)}" })
        .joinToString(" · ")
        .replaceFirstChar { it.uppercase() }
        .ifEmpty { null }
    PageHeader("Now", formatWind(units, c.windMph), caption)
    val hours = forecast.hourly.take(24)
    ChartCard(
        title = "Wind speed, next 24 hours",
        description = "The forecast wind speed for each hour.",
        values = hours.map { it.windMph?.toFloat() },
        times = hours.map { it.time },
        axisLabel = { formatWind(units, it.roundToInt()) },
        emptyText = "No forecast for these hours.",
    )
    if (hours.any { it.gustMph != null }) {
        ChartCard(
            title = "Gusts, next 24 hours",
            description = "The strongest gust forecast for each hour.",
            values = hours.map { it.gustMph?.toFloat() },
            times = hours.map { it.time },
            axisLabel = { formatWind(units, it.roundToInt()) },
            emptyText = "No forecast for these hours.",
        )
    }
    GroupedCard {
        SectionLabel("Beaufort scale (mph)")
        BEAUFORT.forEach { (name, range) -> ScaleRow(name, "$range mph") }
    }
    Explanation("The charts show the forecast for each hour. Gusts are short bursts and can be much stronger than the average wind.")
}

/** Today's air quality from AirNow, with what it means for health and the AQI scale. */
@Composable
private fun ColumnScope.AirBody(air: app.forecast.weather.data.AirQuality?) {
    PageHeader(
        "Forecast for today",
        air?.aqi?.toString() ?: air?.category ?: "--",
        air?.let { listOfNotNull(it.pollutant, it.category).joinToString(" · ") } ?: "Not available",
    )
    air?.let {
        GroupedCard {
            SectionLabel("Health")
            Text(healthFor(it.category), style = MaterialTheme.typography.bodyLarge)
        }
    }
    GroupedCard {
        SectionLabel("AQI scale")
        AQI_SCALE.forEach { (name, range) -> ScaleRow(name, range) }
    }
    Explanation("This is AirNow's forecast for the area around this place, not a reading from a monitor.")
}

/** How far the air is clear to see now, the last 24 hours from the station, and a scale. */
@Composable
private fun ColumnScope.VisibilityBody(forecast: Forecast, units: Units) {
    val readings = forecast.stationHistory
    PageHeader("Now", formatVisibility(units, forecast.current.visibilityMiles), null)
    ChartCard(
        title = "Visibility, last 24 hours",
        description = "Each reading from the nearest weather station, from earliest to latest.",
        values = readings.map { it.visibilityMiles?.toFloat() },
        times = readings.map { it.time },
        axisLabel = { formatVisibility(units, it.toDouble()) },
    )
    val hours = forecast.hourly.take(24)
    if (hours.any { it.visibilityMiles != null }) {
        ChartCard(
            title = "Visibility, next 24 hours",
            description = "How far the forecast expects you to see each hour. A dip means fog or heavy rain or snow.",
            values = hours.map { it.visibilityMiles?.toFloat() },
            times = hours.map { it.time },
            axisLabel = { formatVisibility(units, it.toDouble()) },
            emptyText = "No forecast for these hours.",
        )
    }
    GroupedCard {
        SectionLabel("Visibility scale (miles)")
        VISIBILITY_SCALE.forEach { (name, range) -> ScaleRow(name, "$range mi") }
    }
    Explanation("Visibility is how far you can see clearly. Fog, rain, snow and haze reduce it. Readings come from the nearest weather station and can be missing for some hours.")
}

/** Today's UV peak from the EPA, what to do at that level, and the UV scale. There is no hourly UV data. */
@Composable
private fun ColumnScope.UvBody(uv: Int?) {
    PageHeader("Today's peak", uv?.toString() ?: "--", uv?.let { uvCategory(it) } ?: "Not available")
    uv?.let {
        GroupedCard {
            SectionLabel("What to do")
            Text(uvAdvice(uvCategory(it)), style = MaterialTheme.typography.bodyLarge)
        }
    }
    GroupedCard {
        SectionLabel("UV index scale")
        UV_SCALE.forEach { (name, range) -> ScaleRow(name, range) }
    }
    Explanation("This is the EPA's forecast peak for today for the city, not a reading from a sensor. The index is higher when sunburn is more likely.")
}

/** Relative humidity at the nearest station over the last 24 hours, and the forecast for the next 24. */
@Composable
private fun ColumnScope.HumidityBody(forecast: Forecast, units: Units) {
    val readings = forecast.stationHistory
    val dew = forecast.current.dewPointF
    PageHeader("Now", forecast.current.humidity?.let { "$it%" } ?: "--", dew?.let { "Dew point ${formatTemp(units, it)}" })
    ChartCard(
        title = "Humidity, last 24 hours",
        description = "Each reading from the nearest weather station, from earliest to latest.",
        values = readings.map { it.humidity?.toFloat() },
        times = readings.map { it.time },
        axisLabel = { "${it.roundToInt()}%" },
        fromZero = false,
    )
    val hours = forecast.hourly.take(24)
    if (hours.any { it.humidity != null }) {
        ChartCard(
            title = "Humidity, next 24 hours",
            description = "The forecast relative humidity for each hour.",
            values = hours.map { it.humidity?.toFloat() },
            times = hours.map { it.time },
            axisLabel = { "${it.roundToInt()}%" },
            emptyText = "No forecast for these hours.",
            fromZero = false,
        )
    }
    dew?.let { Explanation(dewPointFeel(it)) }
    Explanation("Relative humidity is how much water vapour the air holds, as a share of the most it could hold at this temperature. The dew point is the temperature the air would need to cool to for dew to form; the higher it is, the more humid it feels.")
}

/** Air pressure at the nearest station over the last 24 hours. */
@Composable
private fun ColumnScope.PressureBody(forecast: Forecast, units: Units) {
    val readings = forecast.stationHistory
    // With no reading from now, the last trend is for hours ago.
    val tendency = pressureTendency(readings)?.takeIf { forecast.current.pressureInHg != null }
    PageHeader("Now", formatPressure(units, forecast.current.pressureInHg), tendency?.trend?.label)
    tendency?.let { t ->
        GroupedCard {
            SectionLabel("What it may mean")
            Text(t.trend.outlook, style = MaterialTheme.typography.bodyLarge)
            Text(
                "Changed by ${formatPressureChange(units, t.changeInHg)} over the last 3 hours.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    ChartCard(
        title = "Pressure, last 24 hours",
        description = "Each reading from the nearest weather station, from earliest to latest.",
        values = readings.map { it.pressureInHg?.toFloat() },
        times = readings.map { it.time },
        axisLabel = { formatPressure(units, it.toDouble()) },
        fromZero = false,
    )
    Explanation("Air pressure at the nearest weather station. The trend compares the latest reading with the one three hours earlier. A falling reading often comes before unsettled weather, and a rising one often comes with clearer skies; it's a rule of thumb, so check the forecast too.")
}

/** The chance of rain or snow for each of the next 24 hours, and the totals from the grid data. */
@Composable
private fun ColumnScope.PrecipitationBody(forecast: Forecast, units: Units) {
    val p = forecast.precipitation
    val todayChance = forecast.chanceToday()
    val hours = forecast.hourly.take(24)
    PageHeader(
        "Chance today",
        todayChance?.let { "$it%" } ?: "--",
        "Rain ${formatPrecip(units, p?.liquidInches)}, next 24 hours",
    )
    rainTiming(hours)?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
    ChartCard(
        title = "Chance of precipitation, next 24 hours",
        description = "The forecast chance of precipitation for each hour.",
        values = hours.map { it.precipChance?.toFloat() },
        times = hours.map { it.time },
        axisLabel = { "${it.roundToInt()}%" },
        emptyText = "No forecast for these hours.",
    )
    // Thunder is rare, so its chart only appears when some is possible.
    if (hours.any { (it.thunderChance ?: 0) > 0 }) {
        ChartCard(
            title = "Chance of thunder, next 24 hours",
            description = "The forecast chance of thunder for each hour.",
            values = hours.map { it.thunderChance?.toFloat() },
            times = hours.map { it.time },
            axisLabel = { "${it.roundToInt()}%" },
            emptyText = "No forecast for these hours.",
        )
    }
    if (hours.any { it.cloudCover != null }) {
        ChartCard(
            title = "Cloud cover, next 24 hours",
            description = "How much of the sky the forecast expects cloud to cover each hour.",
            values = hours.map { it.cloudCover?.toFloat() },
            times = hours.map { it.time },
            axisLabel = { "${it.roundToInt()}%" },
            emptyText = "No forecast for these hours.",
        )
    }
    GroupedCard {
        SectionLabel("Totals, next 24 hours")
        ScaleRow("Rain", formatPrecip(units, p?.liquidInches))
        ScaleRow("Snow", formatPrecip(units, p?.snowInches))
        ScaleRow("Ice", formatPrecip(units, p?.iceInches))
    }
    GroupedCard {
        SectionLabel("Measured at the nearest station")
        // Stations leave the amount out in a dry hour, and stations without a gauge never send it,
        // so a missing amount is shown as "None reported" rather than as an error.
        ScaleRow("Rain, last hour", forecast.current.rainLastHourInches?.let { formatPrecip(units, it) } ?: "None reported")
        ScaleRow("Rain, last 3 hours", forecast.current.rainLast3HoursInches?.let { formatPrecip(units, it) } ?: "None reported")
        ScaleRow("Rain, last 6 hours", forecast.current.rainLast6HoursInches?.let { formatPrecip(units, it) } ?: "None reported")
    }
    Explanation("The rain, snow and ice totals come from the weather service's grid data, for the whole 24 hours. Ice is the coating freezing rain leaves on surfaces. The last hour's rain is what the station's gauge caught. Stations leave it out when no rain fell, and some have no gauge, so either shows as None reported. The 3- and 6-hour totals are only sent at set times of day, so they're often missing between those times.")
}

/** Five pills for today and the next four days. Returns the day picked; today until one is tapped. */
@Composable
private fun dayPicker(today: java.time.LocalDate): java.time.LocalDate {
    var offset by remember { mutableIntStateOf(0) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (0..4).forEach { i ->
            val label = if (i == 0) "Today" else today.plusDays(i.toLong())
                .dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            DayPill(label, selected = i == offset) { offset = i }
        }
    }
    return today.plusDays(offset.toLong())
}

/**
 * The sun for today or one of the next four days: first and last light, sunrise, solar noon and
 * sunset, how high it gets, the day length and its change, and the golden hour.
 */
@Composable
private fun ColumnScope.SunBody(forecast: Forecast) {
    val zone = forecast.zone
    val today = LocalDate.now(zone)
    val date = dayPicker(today)
    val lat = forecast.place.lat
    val lon = forecast.place.lon
    val sun = Astronomy.sun(date, lat, lon)
    val light = Astronomy.sunAt(date, lat, lon, CIVIL_TWILIGHT)
    val golden = Astronomy.sunAt(date, lat, lon, GOLDEN_HOUR_TOP)
    val noon = Astronomy.noon(date, lat, lon)
    PageHeader("Sun", sun.sunrise?.let { "Sunrise ${placeClock(it, zone)}" } ?: "No sunrise", sun.sunset?.let { "Sunset ${placeClock(it, zone)}" })
    GroupedCard {
        SectionLabel("Sun")
        ScaleRow("First light", light.sunrise?.let { placeClock(it, zone) } ?: "--")
        ScaleRow("Sunrise", sun.sunrise?.let { placeClock(it, zone) } ?: "--")
        ScaleRow("Solar noon", placeClock(noon.time, zone))
        ScaleRow("Sunset", sun.sunset?.let { placeClock(it, zone) } ?: "--")
        ScaleRow("Last light", light.sunset?.let { placeClock(it, zone) } ?: "--")
        ScaleRow("Highest in the sky", "${noon.elevation.roundToInt()}°")
        ScaleRow("Day length", dayLength(sun.sunrise, sun.sunset))
        dayLengthChange(date, lat, lon)?.let { ScaleRow("Since the day before", it) }
    }
    GroupedCard {
        SectionLabel("Golden hour")
        ScaleRow("Morning", span(sun.sunrise, golden.sunrise, zone))
        ScaleRow("Evening", span(golden.sunset, sun.sunset, zone))
    }
    Explanation(
        "Sun times are worked out for this place, in its own time" +
            (zoneLabel(zone, noon.time)?.let { " ($it)" } ?: "") + ". First and last light are when the sun is 6° below the " +
            "horizon, when there's enough light to be outside without lights. The golden hour is the soft " +
            "light while the sun is less than 6° above the horizon. Solar noon is when the sun is highest, " +
            "which is rarely 12:00 on the clock.",
    )
}

/** The moon for today or one of the next four days: its phase, how much is lit, and the next full and new moon. */
@Composable
private fun ColumnScope.MoonBody(forecast: Forecast) {
    val zone = forecast.zone
    val today = LocalDate.now(zone)
    val date = dayPicker(today)
    // Today is the moon now, the same as on its card and the widget; the other days are at noon.
    val from = if (date == today) Instant.now() else date.atTime(12, 0).atZone(zone).toInstant()
    val moon = Astronomy.moon(from)
    PageHeader("Moon", moon.name, "${moon.illumination}% lit")
    GroupedCard {
        SectionLabel("Phase")
        ScaleRow("Phase", moon.name)
        ScaleRow("Lit", "${moon.illumination}%")
        ScaleRow("Days since new moon", "${(moon.age * 29.53).roundToInt()}")
    }
    GroupedCard {
        SectionLabel("Coming up")
        ScaleRow("Next full moon", moonDate(Astronomy.nextPhase(from, Astronomy.FULL), zone))
        ScaleRow("Next new moon", moonDate(Astronomy.nextPhase(from, Astronomy.NEW), zone))
    }
    Explanation("The phase is worked out from the average lunar cycle, so it can be off by about a day. The dates of the next full and new moon are exact.")
}

/** A selectable day chip for the sun and moon page. */
@Composable
private fun DayPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceBright,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

/** A pressure change in inches of mercury, with its sign, such as "+0.04 inHg" or "-1.4 hPa". */
private fun formatPressureChange(units: Units, inHg: Double): String {
    val sign = if (inHg >= 0) "+" else "-"
    return sign + formatPressure(units, kotlin.math.abs(inHg))
}

/** How a dew point of [f] °F feels, in the bands weather services commonly use. */
private fun dewPointFeel(f: Int): String = when {
    f < 50 -> "The air feels dry."
    f < 60 -> "The air feels comfortable."
    f < 65 -> "The air is starting to feel humid."
    f < 70 -> "The air feels sticky."
    else -> "The air feels muggy and oppressive."
}

/**
 * What the AQI category means for people's health, in plain words. Capitals don't matter: AirNow
 * writes "Unhealthy for Sensitive Groups".
 */
private fun healthFor(category: String): String = when (category.lowercase(Locale.ROOT)) {
    "good" -> "Air quality is good, and there is little or no risk from it."
    "moderate" -> "Air quality is acceptable. Unusually sensitive people may notice minor symptoms."
    "unhealthy for sensitive groups" -> "People with heart or lung conditions, older adults and children should limit long outdoor exertion."
    "unhealthy" -> "Everyone may start to feel effects. Sensitive groups should avoid long outdoor exertion."
    "very unhealthy" -> "Everyone may feel more serious effects. Avoid outdoor exertion."
    "hazardous" -> "Everyone should avoid outdoor exertion and stay indoors where possible."
    else -> "Check the AirNow guidance for your area."
}

/** Sun-protection advice for each UV category, in plain words. */
private fun uvAdvice(category: String): String = when (category) {
    "Low" -> "Little protection is needed. If you burn easily, wear sunglasses and sunscreen on bright days."
    "Moderate" -> "Seek shade around midday, and wear sunscreen, a hat and sunglasses."
    "High" -> "Reduce time in the sun between 10 AM and 4 PM. Cover up and use sunscreen."
    "Very high" -> "Avoid the sun between 10 AM and 4 PM where you can. Cover up, and use sunscreen and a hat."
    else -> "Avoid being outside in the middle of the day if you can. Cover up fully when you are out."
}

/** The hour format used under the charts, such as "6 AM". */
private val HOUR_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("h a", Locale.getDefault())

/** The time format for a reading picked on a chart, such as "6:52 AM". */
private val CLOCK_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

/** A moon phase's date at a place in [zone], such as "Wed, Dec 23". */
private fun moonDate(instant: Instant, zone: ZoneId): String = placeTime(instant, zone, "EEE, MMM d")

/** How far below the horizon the sun is at first and last light (civil twilight), in degrees. */
private const val CIVIL_TWILIGHT = -6.0

/** How high the sun is when the golden hour starts or ends, in degrees. */
private const val GOLDEN_HOUR_TOP = 6.0

/** A stretch of time such as "3:56 – 4:31 PM" from [start] to [end] at a place in [zone], or "--" when either is missing. */
private fun span(start: Instant?, end: Instant?, zone: ZoneId): String =
    if (start == null || end == null) "--" else "${placeClock(start, zone)} – ${placeClock(end, zone)}"

/**
 * How much longer or shorter the day on [date] is than the day before at ([lat], [lon]), such as
 * "2m shorter". Null when either day has no sunrise or sunset.
 */
private fun dayLengthChange(date: java.time.LocalDate, lat: Double, lon: Double): String? {
    fun seconds(d: java.time.LocalDate): Long? {
        val sun = Astronomy.sun(d, lat, lon)
        val rise = sun.sunrise ?: return null
        val set = sun.sunset ?: return null
        return java.time.Duration.between(rise, set).seconds
    }
    val diff = (seconds(date) ?: return null) - (seconds(date.minusDays(1)) ?: return null)
    val minutes = Math.round(kotlin.math.abs(diff) / 60.0)
    val seconds = kotlin.math.abs(diff) % 60
    // Near the solstices the change is under a minute, so seconds are shown then.
    val amount = if (minutes == 0L) "${seconds}s" else "${minutes}m"
    return when {
        diff > 0 -> "$amount longer"
        diff < 0 -> "$amount shorter"
        else -> "The same"
    }
}

/** The length of the day between sunrise and sunset, or "--" when either is missing. */
private fun dayLength(sunrise: Instant?, sunset: Instant?): String {
    if (sunrise == null || sunset == null) return "--"
    val minutes = java.time.Duration.between(sunrise, sunset).toMinutes()
    return "${minutes / 60}h ${minutes % 60}m"
}

/** The Beaufort wind scale, in miles per hour. */
private val BEAUFORT = listOf(
    "Calm" to "0–1",
    "Light air" to "1–3",
    "Light breeze" to "4–7",
    "Gentle breeze" to "8–12",
    "Moderate breeze" to "13–18",
    "Fresh breeze" to "19–24",
    "Strong breeze" to "25–31",
    "Near gale" to "32–38",
    "Gale" to "39–46",
    "Strong gale" to "47–54",
    "Storm" to "55–63",
    "Violent storm" to "64–72",
    "Hurricane" to "73 and up",
)

/** The EPA's AQI categories and their ranges. */
private val AQI_SCALE = listOf(
    "Good" to "0–50",
    "Moderate" to "51–100",
    "Unhealthy for sensitive groups" to "101–150",
    "Unhealthy" to "151–200",
    "Very unhealthy" to "201–300",
    "Hazardous" to "301–500",
)

/** The EPA's UV index bands, the same ones the app uses to name the level. */
private val UV_SCALE = listOf(
    "Low" to "0–2",
    "Moderate" to "3–5",
    "High" to "6–7",
    "Very high" to "8–10",
    "Extreme" to "11 and up",
)

/** Visibility bands in miles. These are the app's own rough groups, not an official standard. */
private val VISIBILITY_SCALE = listOf(
    "Very poor" to "under 0.5",
    "Poor" to "0.5–2",
    "Moderate" to "2–6",
    "Good" to "6–10",
    "Clear" to "over 10",
)

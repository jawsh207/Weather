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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.forecast.weather.data.AirQuality
import app.forecast.weather.data.Astronomy
import app.forecast.weather.data.Forecast
import app.forecast.weather.data.Units
import app.forecast.weather.data.formatVisibility
import app.forecast.weather.data.formatWind
import app.forecast.weather.ui.components.BackTopBar
import app.forecast.weather.ui.components.GroupedCard
import app.forecast.weather.ui.components.ScaleRow
import app.forecast.weather.ui.components.SectionLabel
import app.forecast.weather.ui.components.TrendChart
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * The full-screen pages a tapped card can open: wind, air quality, visibility, and sun and moon.
 * They are laid out like the stock Pixel weather detail pages, but they are the app's own: each
 * page shows only what the app already has (today's air quality and visibility, 24 hours of wind,
 * and sun and moon for five days, worked out on the phone).
 */
enum class DetailPageKind { Wind, AirQuality, Visibility, SunAndMoon }

/** The page for [kind], with a back arrow that calls [onBack]. */
@Composable
fun DetailPageView(kind: DetailPageKind, forecast: Forecast, units: Units, onBack: () -> Unit) {
    when (kind) {
        DetailPageKind.Wind -> DetailPage("Wind", onBack) { WindBody(forecast, units) }
        DetailPageKind.AirQuality -> DetailPage("Air quality", onBack) { AirBody(forecast.airQuality) }
        DetailPageKind.Visibility -> DetailPage("Visibility", onBack) { VisibilityBody(forecast, units) }
        DetailPageKind.SunAndMoon -> DetailPage("Sun & moon", onBack) { SunAndMoonBody(forecast) }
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

/** The wind now, and the next 24 hours of wind speed, with the Beaufort scale. */
@Composable
private fun ColumnScope.WindBody(forecast: Forecast, units: Units) {
    val c = forecast.current
    PageHeader("Now", formatWind(units, c.windMph), c.windDirection?.let { "From $it" })
    val hours = forecast.hourly.take(24)
    GroupedCard {
        SectionLabel("Next 24 hours")
        TrendChart(
            values = hours.map { h ->
                h.windMph?.let { if (units == Units.Metric) it * 1.609f else it.toFloat() }
            },
            labels = hours.mapIndexed { i, h -> if (i % 6 == 0) h.time.format(HOUR_FORMAT) else "" },
        )
    }
    GroupedCard {
        SectionLabel("Beaufort scale (mph)")
        BEAUFORT.forEach { (name, range) -> ScaleRow(name, "$range mph") }
    }
    Explanation("The chart shows the forecast for each hour. Gusts can be much stronger than the average wind.")
}

/** Today's air quality from AirNow, with what it means for health and the AQI scale. */
@Composable
private fun ColumnScope.AirBody(air: AirQuality?) {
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

/** How far the air is clear to see now, with a scale of what each distance means. */
@Composable
private fun ColumnScope.VisibilityBody(forecast: Forecast, units: Units) {
    val readings = forecast.visibilityHistory
    PageHeader("Now", formatVisibility(units, forecast.current.visibilityMiles), null)
    GroupedCard {
        SectionLabel("Last 24 hours")
        TrendChart(
            values = readings.map { r ->
                r.miles?.let { if (units == Units.Metric) (it * 1.609).toFloat() else it.toFloat() }
            },
            labels = readings.mapIndexed { i, r -> if (i % 6 == 0) r.time.format(HOUR_FORMAT) else "" },
            emptyText = "No readings for the last 24 hours.",
        )
    }
    GroupedCard {
        SectionLabel("Visibility scale (miles)")
        VISIBILITY_SCALE.forEach { (name, range) -> ScaleRow(name, "$range mi") }
    }
    Explanation("Visibility is how far you can see clearly. Fog, rain, snow and haze reduce it. Readings come from the nearest weather station and can be missing for some hours.")
}

/** Sunrise, sunset and the moon for today and the next four days, for the place. */
@Composable
private fun ColumnScope.SunAndMoonBody(forecast: Forecast) {
    val zone = ZoneId.systemDefault()
    val today = forecast.fetchedAt.atZone(zone).toLocalDate()
    var offset by remember { mutableIntStateOf(0) }
    val date = today.plusDays(offset.toLong())
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (0..4).forEach { i ->
            val label = if (i == 0) "Today" else today.plusDays(i.toLong())
                .dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            DayPill(label, selected = i == offset) { offset = i }
        }
    }
    val sun = Astronomy.sun(date, forecast.place.lat, forecast.place.lon)
    val moon = Astronomy.moon(date.atTime(12, 0).atZone(zone).toInstant())
    PageHeader("Sun", sun.sunrise?.let { "Sunrise ${clock(it)}" } ?: "No sunrise", sun.sunset?.let { "Sunset ${clock(it)}" })
    GroupedCard {
        SectionLabel("Sun")
        ScaleRow("Day length", dayLength(sun.sunrise, sun.sunset))
    }
    GroupedCard {
        SectionLabel("Moon")
        ScaleRow("Phase", moon.name)
        ScaleRow("Lit", "${moon.illumination}%")
    }
    Explanation("Sun times are worked out for this place. The moon's phase is approximate, within about a day.")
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

/** What the AQI category means for people's health, in plain words. */
private fun healthFor(category: String): String = when (category) {
    "Good" -> "Air quality is good, and there is little or no risk from it."
    "Moderate" -> "Air quality is acceptable. Unusually sensitive people may notice minor symptoms."
    "Unhealthy for sensitive groups" -> "People with heart or lung conditions, older adults and children should limit long outdoor exertion."
    "Unhealthy" -> "Everyone may start to feel effects. Sensitive groups should avoid long outdoor exertion."
    "Very unhealthy" -> "Everyone may feel more serious effects. Avoid outdoor exertion."
    "Hazardous" -> "Everyone should avoid outdoor exertion and stay indoors where possible."
    else -> "Check the AirNow guidance for your area."
}

/** The hour format used under the wind chart, such as "6 AM". */
private val HOUR_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("h a", Locale.getDefault())

/** A time of day in the phone's time zone, such as "6:52 AM". */
private fun clock(instant: java.time.Instant): String =
    DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()).format(instant.atZone(ZoneId.systemDefault()))

/** The length of the day between sunrise and sunset, or "--" when either is missing. */
private fun dayLength(sunrise: java.time.Instant?, sunset: java.time.Instant?): String {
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

/** Visibility bands in miles. These are the app's own rough groups, not an official standard. */
private val VISIBILITY_SCALE = listOf(
    "Very poor" to "under 0.5",
    "Poor" to "0.5–2",
    "Moderate" to "2–6",
    "Good" to "6–10",
    "Clear" to "over 10",
)

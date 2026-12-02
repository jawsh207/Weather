package app.forecast.weather.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceComposable
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.forecast.weather.MainActivity
import app.forecast.weather.data.Astronomy
import app.forecast.weather.data.Day
import app.forecast.weather.data.Forecast
import app.forecast.weather.data.ForecastStore
import app.forecast.weather.data.Prefs
import app.forecast.weather.data.isDaylight
import app.forecast.weather.data.kindAt
import app.forecast.weather.data.WeatherKind
import app.forecast.weather.data.formatTemp
import app.forecast.weather.ui.components.colourArtwork
import app.forecast.weather.ui.components.monoArtwork
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Tells widgets that are already drawn to read the settings and forecast again. Glance keeps a
 * widget's drawing session running between updates, and an update only redraws that session, so
 * anything read once at the start would stay as it was. Each widget watches [version] instead.
 */
object WidgetData {
    private val _version = MutableStateFlow(0)

    /** Goes up by one each time the forecast or a widget setting changes. */
    val version: StateFlow<Int> = _version.asStateFlow()

    /** Marks the saved forecast or widget settings as changed. */
    fun changed() {
        _version.value++
    }
}

/**
 * The settings and the saved forecast for a widget. The forecast is read from storage again
 * whenever [WidgetData.changed] is called; the settings are read fresh on every redraw.
 */
@Composable
private fun widgetData(context: Context): Pair<Prefs, Forecast?> {
    val version by WidgetData.version.collectAsState()
    val prefs = remember { Prefs(context) }
    val forecast = remember(version) { ForecastStore(context).load() }
    return prefs to forecast
}

/** The card behind the widget text, and the text colour on it. */
private val CardColour = Color(0xFF1B2433)
private val WidgetText = Color.White

/**
 * The shared frame: a card, or nothing when the widget is set to transparent. [inset] is the
 * space between the edge and the content. The content fills the whole widget. A tap anywhere
 * on the widget opens the app.
 */
@GlanceComposable
@Composable
private fun Frame(transparent: Boolean, inset: Int = 4, content: @Composable () -> Unit) {
    Box(
        modifier = GlanceModifier.fillMaxSize()
            .clickable(actionStartActivity<MainActivity>())
            // Always set a background, even a clear one. The launcher reapplies an update on top of
            // the widget it already shows, so leaving the background out would keep the old card.
            .background(if (transparent) Color.Transparent else CardColour)
            .padding(inset.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** A size in dp scaled from [fraction] of [base], kept between [min] and [max] so text and icons stay legible. */
private fun scaled(base: Dp, fraction: Float, min: Int, max: Int): Int =
    (base.value * fraction).roundToInt().coerceIn(min, max)

/** A line of text in the widget's colour, sized in sp. Lines are short so they never run off the widget. */
@GlanceComposable
@Composable
private fun Line(text: String, size: Int = 14, bold: Boolean = false) {
    Text(
        text,
        style = TextStyle(
            color = ColorProvider(WidgetText),
            fontSize = size.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        ),
    )
}

/** A weather icon at [size] dp: the app's colour artwork, or its white artwork when [white]. */
@GlanceComposable
@Composable
private fun Icon(kind: WeatherKind, size: Int, white: Boolean) {
    Image(
        provider = ImageProvider(if (white) kind.monoArtwork() else kind.colourArtwork()),
        contentDescription = null,
        modifier = GlanceModifier.size(size.dp),
    )
}

/** A clock time such as "10:03 PM", in the phone's zone. */
private fun clock(instant: Instant): String =
    DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()).format(instant.atZone(ZoneId.systemDefault()))

/** Today's high and low, such as "55°/29°". A missing high is left out. */
private fun highLow(prefs: Prefs, high: Int?, low: Int?): String = listOfNotNull(
    high?.let { formatTemp(prefs.units, it) },
    low?.let { formatTemp(prefs.units, it) },
).joinToString("/")

/** The line shown when there's no forecast saved yet. */
@GlanceComposable
@Composable
private fun NoForecast(transparent: Boolean) {
    Frame(transparent) { Line("Open the app", 13) }
}

/**
 * The condition icon for now. The station can report "Clear" in daylight or at night, so the sun
 * or the moon is chosen from whether it's light outside, as the app's own screen does.
 */
fun currentKind(forecast: Forecast): WeatherKind = kindAt(forecast.current.kind, isDaylight(forecast))

/** Shows the temperature and icon, stacked when narrow and side by side when wider. Fills the widget. */
class TemperatureWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val (prefs, forecast) = widgetData(context)
            val size = LocalSize.current
            if (forecast == null) NoForecast(prefs.widgetTransparent)
            else Frame(prefs.widgetTransparent, inset = 3) {
                if (size.width < 100.dp) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(currentKind(forecast), scaled(size.height, 0.4f, 24, 60), prefs.widgetWhiteIcons)
                    Line(formatTemp(prefs.units, forecast.current.tempF), scaled(size.height, 0.3f, 16, 34), bold = true)
                } else Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(currentKind(forecast), scaled(size.height, 0.5f, 28, 80), prefs.widgetWhiteIcons)
                    Spacer(GlanceModifier.width(6.dp))
                    Line(formatTemp(prefs.units, forecast.current.tempF), scaled(size.height, 0.45f, 22, 60), bold = true)
                }
            }
        }
    }
}

/** The current conditions: the icon on the left, with the condition and temperature, high and low, and the feels-like and time stacked beside it. */
class CurrentWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val (prefs, forecast) = widgetData(context)
            val size = LocalSize.current
            if (forecast == null) NoForecast(prefs.widgetTransparent)
            else Frame(prefs.widgetTransparent, inset = 4) {
                val c = forecast.current
                val stamp = forecast.fetchedAt.atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault()))
                // The three lines together must fit the height minus the inset, so their sizes
                // are fractions of the height that add up to less than it.
                // The row fills the width and centres its content. The spacer on the far side
                // gives the longest line a little room, so its last character isn't clipped.
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(currentKind(forecast), scaled(size.height, 0.75f, 36, 84), prefs.widgetWhiteIcons)
                    Spacer(GlanceModifier.width(8.dp))
                    Column {
                        Line("${c.condition} ${formatTemp(prefs.units, c.tempF)}", scaled(size.height, 0.26f, 14, 28), bold = true)
                        Line(highLow(prefs, c.highF, c.lowF), scaled(size.height, 0.2f, 12, 20))
                        Line("Feels like ${formatTemp(prefs.units, c.feelsLikeF ?: c.tempF)} | $stamp", scaled(size.height, 0.18f, 11, 16))
                    }
                    Spacer(GlanceModifier.width(10.dp))
                }
            }
        }
    }
}

/**
 * Today and the next four days, one entry per date. The forecast can list a day twice (a night
 * low and a day high), so entries for the same date are merged. Today's high and low fall back
 * to the current values when the list has none for today.
 */
private fun fiveDays(forecast: Forecast): List<Day> {
    val today = LocalDate.now(ZoneId.systemDefault())
    return forecast.daily
        .filter { !it.date.isBefore(today) }
        .groupBy { it.date }
        .toSortedMap()
        .map { (date, parts) ->
            val isToday = date == today
            Day(
                date = date,
                high = parts.mapNotNull { it.high }.maxOrNull() ?: if (isToday) forecast.current.highF else null,
                low = parts.mapNotNull { it.low }.minOrNull() ?: if (isToday) forecast.current.lowF else null,
                precipChance = parts.mapNotNull { it.precipChance }.maxOrNull(),
                kind = parts.first().kind,
            )
        }
        .take(5)
}

/** The current block above the next five days, with the days filling the rest of the widget. */
class FiveDayWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val (prefs, forecast) = widgetData(context)
            val size = LocalSize.current
            if (forecast == null) NoForecast(prefs.widgetTransparent)
            else Frame(prefs.widgetTransparent, inset = 3) {
                // Sized so the current block, the gap and the five day columns fill about 85% of the
                // height, leaving a small even margin above and below. The side inset matches the hourly widget.
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(currentKind(forecast), scaled(size.height, 0.28f, 30, 72), prefs.widgetWhiteIcons)
                        Spacer(GlanceModifier.width(8.dp))
                        Column {
                            Line("${forecast.current.condition} ${formatTemp(prefs.units, forecast.current.tempF)}", scaled(size.height, 0.12f, 14, 26), bold = true)
                            Line(highLow(prefs, forecast.current.highF, forecast.current.lowF), scaled(size.height, 0.1f, 12, 22))
                        }
                    }
                    Spacer(GlanceModifier.size(scaled(size.height, 0.06f, 2, 16).dp))
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        fiveDays(forecast).forEach { day ->
                            Column(modifier = GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Line(day.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()), scaled(size.height, 0.09f, 11, 20))
                                Icon(day.kind, scaled(size.height, 0.16f, 20, 44), prefs.widgetWhiteIcons)
                                day.high?.let { Line(formatTemp(prefs.units, it), scaled(size.height, 0.1f, 12, 22), bold = true) }
                                Line(day.low?.let { formatTemp(prefs.units, it) } ?: "--", scaled(size.height, 0.1f, 12, 22))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The next hours in one row: time, icon and temperature for each. As many hours show as the width fits. */
class HourlyWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val (prefs, forecast) = widgetData(context)
            val size = LocalSize.current
            if (forecast == null) NoForecast(prefs.widgetTransparent)
            else Frame(prefs.widgetTransparent, inset = 3) {
                val count = (size.width.value / 62f).toInt().coerceIn(3, 6)
                Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    forecast.hourly.take(count).forEach { hour ->
                        Column(modifier = GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Line(hour.time.format(DateTimeFormatter.ofPattern("ha", Locale.getDefault())), scaled(size.height, 0.17f, 11, 18))
                            Icon(hour.kind, scaled(size.height, 0.36f, 24, 52), prefs.widgetWhiteIcons)
                            Line(formatTemp(prefs.units, hour.tempF), scaled(size.height, 0.19f, 12, 20))
                        }
                    }
                }
            }
        }
    }
}

/** Today's chance of rain and the UV peak, then the air quality category. */
class RainAndUvWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val (prefs, forecast) = widgetData(context)
            val size = LocalSize.current
            if (forecast == null) NoForecast(prefs.widgetTransparent)
            else Frame(prefs.widgetTransparent, inset = 4) {
                Column(modifier = GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                    Line("Rain ${forecast.daily.firstOrNull()?.precipChance?.let { "$it%" } ?: "--"} · UV ${forecast.uvToday ?: "--"}", scaled(size.height, 0.24f, 13, 22), bold = true)
                    Line("Air ${forecast.airQuality?.category ?: "--"}", scaled(size.height, 0.24f, 13, 22))
                }
            }
        }
    }
}

/** Sunrise, sunset, and the moon's phase with how much of it is lit. */
class SunAndMoonWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val (prefs, forecast) = widgetData(context)
            val size = LocalSize.current
            if (forecast == null) NoForecast(prefs.widgetTransparent)
            else Frame(prefs.widgetTransparent, inset = 4) {
                val today = LocalDate.now(ZoneId.systemDefault())
                val sun = Astronomy.sun(today, forecast.place.lat, forecast.place.lon)
                val moon = Astronomy.moon(Instant.now())
                Column(modifier = GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                    Line("Sunrise ${sun.sunrise?.let { clock(it) } ?: "--"}", scaled(size.height, 0.2f, 12, 20))
                    Line("Sunset ${sun.sunset?.let { clock(it) } ?: "--"}", scaled(size.height, 0.2f, 12, 20))
                    Line("${moon.name} · ${moon.illumination}%", scaled(size.height, 0.2f, 12, 20), bold = true)
                }
            }
        }
    }
}

/** Receiver for the temperature widget, declared in the manifest. */
class TemperatureWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TemperatureWidget()
}

/** Receiver for the current conditions widget. */
class CurrentWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CurrentWidget()
}

/** Receiver for the five-day widget. */
class FiveDayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FiveDayWidget()
}

/** Receiver for the hourly widget. */
class HourlyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HourlyWidget()
}

/** Receiver for the rain and UV widget. */
class RainAndUvWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RainAndUvWidget()
}

/** Receiver for the sun and moon widget. */
class SunAndMoonWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SunAndMoonWidget()
}

package app.forecast.weather.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceComposable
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
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.forecast.weather.data.Astronomy
import app.forecast.weather.data.Forecast
import app.forecast.weather.data.ForecastStore
import app.forecast.weather.data.Prefs
import app.forecast.weather.data.WeatherKind
import app.forecast.weather.data.formatTemp
import app.forecast.weather.ui.components.colourArtwork
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The card behind the widget text, and the text colour on it. */
private val CardColour = Color(0xFF1B2433)
private val WidgetText = Color.White

/**
 * The shared frame: a card, or nothing when the widget is set to transparent. [inset] is the
 * space between the edge and the content; small widgets use less so their content has room.
 */
@GlanceComposable
@Composable
private fun Frame(transparent: Boolean, inset: Int = 10, content: @Composable () -> Unit) {
    Box(
        modifier = GlanceModifier.fillMaxSize()
            .then(if (transparent) GlanceModifier else GlanceModifier.background(CardColour))
            .padding(inset.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** A line of text in the widget's colour. Lines are short so they never run off the widget. */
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

/** A weather icon from the app's colour artwork, drawn at [size] dp. */
@GlanceComposable
@Composable
private fun Icon(kind: WeatherKind, size: Int) {
    Image(
        provider = ImageProvider(kind.colourArtwork()),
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

/** Shows the temperature and icon. Stacked when narrow, side by side when wider. */
class TemperatureWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = Prefs(context)
        val forecast = ForecastStore(context).load()
        provideContent {
            val size = LocalSize.current
            if (forecast == null) NoForecast(prefs.widgetTransparent)
            else Frame(prefs.widgetTransparent, inset = 3) {
                if (size.width < 100.dp) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(forecast.current.kind, 24)
                    Line(formatTemp(prefs.units, forecast.current.tempF), 18, bold = true)
                } else Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(forecast.current.kind, 32)
                    Spacer(GlanceModifier.width(6.dp))
                    Line(formatTemp(prefs.units, forecast.current.tempF), 26, bold = true)
                }
            }
        }
    }
}

/** The current conditions: the icon on the left, with the condition and temperature, high and low, feels-like and the update time stacked beside it. */
class CurrentWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = Prefs(context)
        val forecast = ForecastStore(context).load()
        provideContent {
            if (forecast == null) NoForecast(prefs.widgetTransparent)
            else Frame(prefs.widgetTransparent, inset = 6) {
                val c = forecast.current
                val stamp = forecast.fetchedAt.atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault()))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(c.kind, 52)
                    Spacer(GlanceModifier.width(8.dp))
                    Column {
                        Line("${c.condition} ${formatTemp(prefs.units, c.tempF)}", 20)
                        Line(highLow(prefs, c.highF, c.lowF), 15)
                        Line("Feels like ${formatTemp(prefs.units, c.feelsLikeF ?: c.tempF)} | $stamp", 12)
                    }
                }
            }
        }
    }
}

/** The current block above the next five days. */
class FiveDayWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = Prefs(context)
        val forecast = ForecastStore(context).load()
        provideContent {
            if (forecast == null) NoForecast(prefs.widgetTransparent)
            else Frame(prefs.widgetTransparent, inset = 4) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(forecast.current.kind, 48)
                        Spacer(GlanceModifier.width(8.dp))
                        Column {
                            Line("${forecast.current.condition} ${formatTemp(prefs.units, forecast.current.tempF)}", 16, bold = true)
                            Line(highLow(prefs, forecast.current.highF, forecast.current.lowF), 13)
                        }
                    }
                    Spacer(GlanceModifier.size(4.dp))
                    Row {
                        forecast.daily.take(5).forEach { day ->
                            Column(modifier = GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Line(day.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()), 13)
                                Icon(day.kind, 30)
                                day.high?.let { Line(formatTemp(prefs.units, it), 13, bold = true) }
                                Line(day.low?.let { formatTemp(prefs.units, it) } ?: "--", 13)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The next six hours in one row: time, icon and temperature for each. */
class HourlyWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = Prefs(context)
        val forecast = ForecastStore(context).load()
        provideContent {
            if (forecast == null) NoForecast(prefs.widgetTransparent)
            else Frame(prefs.widgetTransparent, inset = 3) {
                Row {
                    forecast.hourly.take(6).forEach { hour ->
                        Column(modifier = GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Line(hour.time.format(DateTimeFormatter.ofPattern("ha", Locale.getDefault())), 12)
                            Icon(hour.kind, 28)
                            Line(formatTemp(prefs.units, hour.tempF), 13)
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
        val prefs = Prefs(context)
        val forecast = ForecastStore(context).load()
        provideContent {
            if (forecast == null) NoForecast(prefs.widgetTransparent)
            else Frame(prefs.widgetTransparent, inset = 4) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Line("Rain ${forecast.daily.firstOrNull()?.precipChance?.let { "$it%" } ?: "--"} · UV ${forecast.uvToday ?: "--"}", 14, bold = true)
                    Line("Air ${forecast.airQuality?.category ?: "--"}", 14)
                }
            }
        }
    }
}

/** Sunrise, sunset, and the moon's phase with how much of it is lit. */
class SunAndMoonWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = Prefs(context)
        val forecast = ForecastStore(context).load()
        provideContent {
            if (forecast == null) NoForecast(prefs.widgetTransparent)
            else Frame(prefs.widgetTransparent, inset = 4) {
                val today = LocalDate.now(ZoneId.systemDefault())
                val sun = Astronomy.sun(today, forecast.place.lat, forecast.place.lon)
                val moon = Astronomy.moon(Instant.now())
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Line("Sunrise ${sun.sunrise?.let { clock(it) } ?: "--"}", 12)
                    Line("Sunset ${sun.sunset?.let { clock(it) } ?: "--"}", 12)
                    Line("${moon.name} · ${moon.illumination}%", 12, bold = true)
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

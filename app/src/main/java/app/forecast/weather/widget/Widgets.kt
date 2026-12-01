package app.forecast.weather.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceComposable
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.defaultWeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.appwidget.GlanceId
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

/** The shared frame: a card, or nothing when the widget is set to transparent. */
@GlanceComposable
@Composable
private fun Frame(transparent: Boolean, content: @Composable () -> Unit) {
    Box(
        modifier = GlanceModifier.fillMaxSize()
            .then(if (transparent) GlanceModifier else GlanceModifier.background(CardColour))
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** A line of text in the widget's colour. */
@GlanceComposable
@Composable
private fun Line(text: String, size: Int = 14, bold: Boolean = false) {
    Text(
        text,
        style = TextStyle(
            color = ColorProvider(day = WidgetText, night = WidgetText),
            fontSize = size.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        ),
    )
}

/** A weather icon from the app's colour artwork. */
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

/** The high and low on one line, such as "55°/29°". A day with no high shows the low only. */
private fun highLow(prefs: Prefs, high: Int?, low: Int?): String = listOfNotNull(
    high?.let { formatTemp(prefs.units, it) },
    low?.let { formatTemp(prefs.units, it) },
).joinToString("/")

/** A widget that shows the current temperature and its icon. */
class TemperatureWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = Prefs(context)
        val forecast = ForecastStore(context).load()
        provideContent {
            Frame(prefs.widgetTransparent) {
                if (forecast == null) Line("Open the app", 13)
                else Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(forecast.current.kind, 36)
                    Spacer(GlanceModifier.width(6.dp))
                    Line(formatTemp(prefs.units, forecast.current.tempF), 28, bold = true)
                }
            }
        }
    }
}

/** The current conditions, the high and low, and when the forecast was updated. */
class CurrentWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = Prefs(context)
        val forecast = ForecastStore(context).load()
        provideContent {
            Frame(prefs.widgetTransparent) {
                if (forecast == null) Line("Open the app", 13)
                else CurrentBlock(forecast, prefs, iconSize = 56)
            }
        }
    }
}

/** The current block shared by the current and five-day widgets. */
@GlanceComposable
@Composable
private fun CurrentBlock(forecast: Forecast, prefs: Prefs, iconSize: Int) {
    val c = forecast.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(c.kind, iconSize)
        Spacer(GlanceModifier.width(10.dp))
        Column {
            Line("${c.condition} ${formatTemp(prefs.units, c.tempF)}", 18, bold = true)
            Line(highLow(prefs, c.highF, c.lowF), 14)
            val feels = c.feelsLikeF ?: c.tempF
            Line("Feels like ${formatTemp(prefs.units, feels)} · ${clock(forecast.fetchedAt)}", 12)
        }
    }
}

/** The current block above the next five days, each with its icon and high and low. */
class FiveDayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = Prefs(context)
        val forecast = ForecastStore(context).load()
        provideContent {
            Frame(prefs.widgetTransparent) {
                if (forecast == null) Line("Open the app", 13)
                else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CurrentBlock(forecast, prefs, iconSize = 44)
                    Spacer(GlanceModifier.size(8.dp))
                    Row {
                        forecast.daily.take(5).forEach { day ->
                            Column(modifier = GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Line(day.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()), 12)
                                Icon(day.kind, 26)
                                Line(highLow(prefs, day.high, day.low), 11)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The next six hours, each with its time, icon and temperature. */
class HourlyWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = Prefs(context)
        val forecast = ForecastStore(context).load()
        provideContent {
            Frame(prefs.widgetTransparent) {
                if (forecast == null) Line("Open the app", 13)
                else Row {
                    forecast.hourly.take(6).forEach { hour ->
                        Column(modifier = GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Line(hour.time.format(DateTimeFormatter.ofPattern("h a", Locale.getDefault())), 11)
                            Icon(hour.kind, 26)
                            Line(formatTemp(prefs.units, hour.tempF), 12)
                        }
                    }
                }
            }
        }
    }
}

/** Today's chance of rain, the UV peak, and the air quality category. */
class RainAndUvWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = Prefs(context)
        val forecast = ForecastStore(context).load()
        provideContent {
            Frame(prefs.widgetTransparent) {
                if (forecast == null) Line("Open the app", 13)
                else Row {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Line("Rain today", 12)
                        Line("${forecast.daily.firstOrNull()?.precipChance?.let { "$it%" } ?: "--"}", 22, bold = true)
                        Line("UV ${forecast.uvToday?.toString() ?: "--"}", 12)
                    }
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Line("Air", 12)
                        Line(forecast.airQuality?.category ?: "--", 16, bold = true)
                    }
                }
            }
        }
    }
}

/** Sunrise and sunset for today, and the moon's phase and how much of it is lit. */
class SunAndMoonWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = Prefs(context)
        val forecast = ForecastStore(context).load()
        provideContent {
            Frame(prefs.widgetTransparent) {
                if (forecast == null) Line("Open the app", 13)
                else {
                    val today = LocalDate.now(ZoneId.systemDefault())
                    val sun = Astronomy.sun(today, forecast.place.lat, forecast.place.lon)
                    val moon = Astronomy.moon(Instant.now())
                    Row {
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Line("Sunrise", 12)
                            Line(sun.sunrise?.let { clock(it) } ?: "--", 15, bold = true)
                            Line("Sunset", 12)
                            Line(sun.sunset?.let { clock(it) } ?: "--", 15, bold = true)
                        }
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Line("Moon", 12)
                            Line(moon.name, 15, bold = true)
                            Line("${moon.illumination}% lit", 12)
                        }
                    }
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

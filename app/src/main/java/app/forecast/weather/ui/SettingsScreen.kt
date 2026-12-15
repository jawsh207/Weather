package app.forecast.weather.ui

import androidx.compose.foundation.background
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.forecast.weather.data.ForecastRefresh
import app.forecast.weather.data.Place
import app.forecast.weather.data.Units
import app.forecast.weather.ui.components.BackTopBar
import app.forecast.weather.ui.components.GroupedCard
import app.forecast.weather.ui.components.SectionLabel
import app.forecast.weather.ui.components.StatusBarIcons

/**
 * The settings screen, in the same grouped cards as the forecast: the units, which place the
 * forecast follows (with a way back to the phone's location), where the data comes from, and the
 * app's version and whether air quality is set up in this build. [onUnits] and [onUseDeviceLocation] change the
 * settings; [onBack] returns to the forecast.
 */
@Composable
fun SettingsScreen(
    units: Units,
    refreshMinutes: Int,
    widgetTransparent: Boolean,
    onWidgetTransparent: (Boolean) -> Unit,
    widgetWhiteIcons: Boolean,
    onWidgetWhiteIcons: (Boolean) -> Unit,
    showNotes: Boolean,
    onShowNotes: (Boolean) -> Unit,
    searchedPlace: Place?,
    airQualityConfigured: Boolean,
    versionName: String,
    onUnits: (Units) -> Unit,
    onRefreshMinutes: (Int) -> Unit,
    onUseDeviceLocation: () -> Unit,
    foregroundAllowed: Boolean,
    onLiveWallpaper: () -> Unit,
    backgroundAllowed: Boolean,
    onBackgroundLocation: () -> Unit,
    onBack: () -> Unit,
) {
    StatusBarIcons()
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars),
    ) {
        BackTopBar(title = "Settings", onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SectionLabel("Units")
                GroupedCard {
                    ChoiceRow("Fahrenheit, mph, miles", selected = units == Units.Imperial) { onUnits(Units.Imperial) }
                    ChoiceRow("Celsius, km/h, kilometres", selected = units == Units.Metric) { onUnits(Units.Metric) }
                }
            }
            item {
                SectionLabel("Widgets")
                GroupedCard {
                    ChoiceRow("Card", selected = !widgetTransparent) { onWidgetTransparent(false) }
                    ChoiceRow("Transparent", selected = widgetTransparent) { onWidgetTransparent(true) }
                }
            }
            item {
                SectionLabel("Widget icons")
                GroupedCard {
                    ChoiceRow("Colour", selected = !widgetWhiteIcons) { onWidgetWhiteIcons(false) }
                    ChoiceRow("White", selected = widgetWhiteIcons) { onWidgetWhiteIcons(true) }
                }
            }
            item {
                SectionLabel("Live wallpaper")
                GroupedCard {
                    Text(
                        "A still picture of the current sky for your home screen. It changes with the conditions and doesn't animate.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onLiveWallpaper) { Text("Set as live wallpaper") }
                }
            }
            item {
                SectionLabel("Refresh")
                GroupedCard {
                    ForecastRefresh.OPTIONS.forEach { minutes ->
                        ChoiceRow(refreshLabel(minutes), selected = refreshMinutes == minutes) { onRefreshMinutes(minutes) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "The forecast is saved on the phone and updated in the background this often. " +
                            "Android can wait longer to save battery.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                SectionLabel("Location")
                GroupedCard {
                    Text(
                        "Showing the forecast for " + (searchedPlace?.name ?: "your location"),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (searchedPlace != null) {
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onUseDeviceLocation) { Text("Use my location") }
                    }
                    if (foregroundAllowed) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (backgroundAllowed) {
                                "Background location is allowed, so the background refresh uses where you are now."
                            } else {
                                "Background location is off, so the background refresh uses the last place it saw you. Allow it to refresh from where you are, even when the app is closed."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!backgroundAllowed) {
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = onBackgroundLocation) { Text("Allow background location") }
                        }
                    }
                }
            }
            item {
                SectionLabel("Data")
                GroupedCard {
                    Text(
                        "National Weather Service: forecasts, conditions and alerts.\n" +
                            "EPA: UV index. EPA AirNow: air quality, through the Weather relay" +
                            (if (airQualityConfigured) "" else " (not set up in this build)") + ".\n" +
                            "U.S. Census Bureau: address search and county names.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                SectionLabel("About")
                // Eight taps on this card show or hide the forecast's Notes card.
                var taps by remember { mutableIntStateOf(0) }
                val context = LocalContext.current
                GroupedCard(onClick = {
                    taps++
                    if (taps == 8) {
                        taps = 0
                        onShowNotes(!showNotes)
                        Toast.makeText(context, if (showNotes) "Notes hidden" else "Notes shown", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("Weather $versionName", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Apache License 2.0. Source: github.com/jawsh207/Weather",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The label for a refresh interval of [minutes]: "Every hour", "Every 2 hours" or "Every 30 minutes". */
private fun refreshLabel(minutes: Int): String = when {
    minutes < 60 -> "Every $minutes minutes"
    minutes == 60 -> "Every hour"
    else -> "Every ${minutes / 60} hours"
}

/** One choice in a card: a radio button and its label, both tapped to choose it. */
@Composable
private fun ChoiceRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

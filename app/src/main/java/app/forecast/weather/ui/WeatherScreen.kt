package app.forecast.weather.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.LocationSearching
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Warning
import androidx.activity.compose.BackHandler
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.forecast.weather.data.Alert
import app.forecast.weather.data.Astronomy
import app.forecast.weather.data.Day
import app.forecast.weather.data.Forecast
import app.forecast.weather.data.Hour
import app.forecast.weather.data.Units
import app.forecast.weather.data.WeatherKind
import app.forecast.weather.data.formatPrecip
import app.forecast.weather.data.formatPressure
import app.forecast.weather.data.formatTemp
import app.forecast.weather.data.formatVisibility
import app.forecast.weather.data.formatWind
import app.forecast.weather.data.formatWindRange
import app.forecast.weather.data.nowHour
import app.forecast.weather.data.pressureTendency
import app.forecast.weather.data.rainTiming
import app.forecast.weather.data.label
import app.forecast.weather.data.uvCategory
import app.forecast.weather.ui.components.Detail
import app.forecast.weather.ui.components.DetailSheet
import app.forecast.weather.ui.components.DetailTile
import app.forecast.weather.ui.components.GroupedCard
import app.forecast.weather.ui.components.SearchPill
import app.forecast.weather.ui.components.SectionLabel
import app.forecast.weather.ui.components.WeatherIcon
import java.time.Duration
import java.time.Instant
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlin.math.ceil
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import app.forecast.weather.data.backdropFor
import app.forecast.weather.data.chanceToday
import app.forecast.weather.data.upcoming
import app.forecast.weather.data.dailyList
import app.forecast.weather.data.isDaylight
import app.forecast.weather.data.onSkyText
import app.forecast.weather.data.DARK_SKY_TEXT
import app.forecast.weather.ui.components.StatusBarIcons
import app.forecast.weather.ui.components.WeatherBackdrop

/**
 * The forecast screen, laid out like the stock Pixel weather page. The search bar and the Settings
 * button sit at the top, as in Calendar. Below them: the place and its update time, the
 * temperature large, alerts, the next 24 hours, precipitation, the daily list and the detail
 * cards. Tapping a card or row opens a sheet with more about it. [onSearch] opens the search
 * screen, [onSettings] opens settings, [onRefresh] reloads the forecast, [onGrant] asks for the
 * location permission and [onUseLocation] switches the forecast to where the phone is.
 * [followingDevice] says whether it already follows the phone rather than a searched place.
 */
@Composable
fun WeatherScreen(
    state: UiState,
    units: Units,
    onRefresh: () -> Unit,
    onGrant: () -> Unit,
    onUseLocation: () -> Unit,
    followingDevice: Boolean,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    showNotes: Boolean = false,
    refreshing: Boolean = false,
    snackbarHostState: SnackbarHostState? = null,
) {
    var detail by remember { mutableStateOf<Detail?>(null) }
    var page by remember { mutableStateOf<DetailPageKind?>(null) }
    // Kept here, not in the list, so the scroll position survives opening a detail page and coming back.
    val listState = rememberLazyListState()
    BackHandler(enabled = page != null) { page = null }
    CompositionLocalProvider(
        LocalContentColor provides MaterialTheme.colorScheme.onBackground,
    ) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val forecast = rememberUpcoming((state as? UiState.Ready)?.forecast)
        val skyShown = forecast != null && page == null
        // Worked out once here and handed down, so the sky, the text on it and the "Now" hour
        // always agree on whether it's day or night.
        val isDay = rememberDaylight(forecast)
        val sky = forecast?.let { backdropFor(it.current.kind, isDay) }
        val skyText = sky?.let { Color(onSkyText(it)) }
        if (skyShown && sky != null) {
            // The sheet covers most of the sky, so the sky rests while it's open.
            WeatherBackdrop(sky, Modifier.fillMaxSize(), moving = detail == null)
        }
        // The status bar icons follow the sky: light icons on a dark sky, dark icons on a light one.
        // Without a sky they follow the phone's theme.
        StatusBarIcons(dark = if (skyShown && skyText != null) skyText == Color(DARK_SKY_TEXT) else !isSystemInDarkTheme())
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 16.dp),
        ) {
            if (page == null) Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                SearchPill(
                    placeholder = "Search for a place",
                    onClick = onSearch,
                    modifier = Modifier.weight(1f),
                    trailing = {
                        IconButton(onClick = onSettings) {
                            Icon(Icons.Rounded.Settings, "Settings", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                )
            }
            Box(Modifier.fillMaxSize()) {
                when (state) {
                    UiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    UiState.NeedsPermission -> Message(
                        "Weather needs your location to find the forecast where you are. You can also search for a place.",
                        "Allow location",
                        onGrant,
                    )
                    is UiState.Failed -> Message(state.message, "Try again", onRefresh)
                    is UiState.Ready -> if (forecast != null) {
                        val open = page
                        if (open != null) {
                            DetailPageView(open, forecast, units) { page = null }
                        } else {
                            ForecastContent(forecast, isDay, units, refreshing, onRefresh, followingDevice, onUseLocation, listState, showNotes, onDetail = { detail = it }, onPage = { page = it })
                        }
                    }
                }
            }
        }
        // Notes such as a failed refresh, above the navigation bar.
        snackbarHostState?.let {
            SnackbarHost(
                it,
                Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(16.dp),
            )
        }
        }
    }
    detail?.let { shown -> DetailSheet(shown) { detail = null } }
}

/**
 * The scrolling forecast for a loaded [Forecast]. [isDay] is whether the sun is up, from
 * [rememberDaylight]. Pulling down from the top runs [onRefresh], and [refreshing] says whether a
 * load is running. [onUseLocation] runs from the location button, whose icon shows
 * [followingDevice]. [onDetail] opens the sheet for a tapped card.
 */
@Composable
private fun ForecastContent(
    forecast: Forecast,
    isDay: Boolean,
    units: Units,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    followingDevice: Boolean,
    onUseLocation: () -> Unit,
    listState: LazyListState,
    showNotes: Boolean,
    onDetail: (Detail) -> Unit,
    onPage: (DetailPageKind) -> Unit,
) {
    // The pull indicator shows only for a refresh started by pulling; the refresh icon spins for
    // every refresh, so a tap on it doesn't also bring the indicator down.
    var pulled by remember { mutableStateOf(false) }
    LaunchedEffect(refreshing) { if (!refreshing) pulled = false }
    PullToRefreshBox(
        isRefreshing = pulled && refreshing,
        onRefresh = {
            pulled = true
            onRefresh()
        },
        modifier = Modifier.fillMaxSize(),
    ) {
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val skyText = Color(onSkyText(backdropFor(forecast.current.kind, isDay)))
        item { Header(forecast, refreshing, onRefresh, followingDevice, onUseLocation, skyText) }
        item { Hero(forecast, units, skyText) { onPage(DetailPageKind.Temperature) } }
        items(forecast.alerts) { alert -> AlertCard(alert, onDetail) }
        item { HourlyCard(listOfNotNull(nowHour(forecast, isDay)) + forecast.hourly.drop(1), units, onDetail) }
        item { PrecipitationCard(forecast, units, onPage) }
        item { DailyCard(forecast.daily, LocalDate.now(forecast.zone), units, onDetail) }
        item { DetailGrid(forecast, units, onDetail, onPage) }
        if (showNotes && forecast.notes.isNotEmpty()) {
            item { NotesCard(forecast.notes) }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
    }
}

/**
 * The place name, when the forecast was last updated, and the location and refresh buttons. The
 * location button loads the forecast for where the phone is; its icon has a filled centre while
 * [followingDevice], and an empty one while the forecast is for a searched place. The refresh arrow
 * spins while [refreshing], and finishes its turn when the load ends instead of jumping back.
 */
@Composable
private fun Header(
    forecast: Forecast,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    followingDevice: Boolean,
    onUseLocation: () -> Unit,
    text: Color,
) {
    val turn = remember { Animatable(0f) }
    LaunchedEffect(refreshing) {
        if (refreshing) {
            while (true) turn.animateTo(turn.value + 360f, tween(REFRESH_TURN_MS, easing = LinearEasing))
        } else if (turn.value % 360f != 0f) {
            turn.animateTo(ceil(turn.value / 360f) * 360f, tween(REFRESH_SETTLE_MS, easing = FastOutSlowInEasing))
            turn.snapTo(0f)
        }
    }
    val time = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
        .format(forecast.fetchedAt.atZone(ZoneId.systemDefault()))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(forecast.place.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium, color = text)
            Text(
                "Updated $time",
                style = MaterialTheme.typography.bodySmall,
                color = text.copy(alpha = 0.85f),
            )
        }
        IconButton(onClick = onUseLocation) {
            Icon(
                if (followingDevice) Icons.Rounded.MyLocation else Icons.Rounded.LocationSearching,
                contentDescription = if (followingDevice) "Update my location" else "Use my location",
                tint = text,
            )
        }
        IconButton(onClick = onRefresh) {
            Icon(
                Icons.Rounded.Refresh,
                contentDescription = if (refreshing) "Refreshing" else "Refresh",
                tint = text,
                modifier = Modifier.graphicsLayer { rotationZ = turn.value },
            )
        }
    }
}

/**
 * The big temperature, the sky, and today's high and low, in [text], the colour that reads on the
 * sky behind it. Tapping it opens the temperature page.
 */
@Composable
private fun Hero(forecast: Forecast, units: Units, text: Color, onClick: () -> Unit) {
    val c = forecast.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(c.condition, style = MaterialTheme.typography.titleMedium, color = text)
        Text(
            formatTemp(units, c.tempF),
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 96.sp, fontWeight = FontWeight.Light),
            color = text,
        )
        val feels = c.feelsLikeF ?: c.tempF
        if (feels != null) {
            Text(
                "Feels like ${formatTemp(units, feels)}",
                style = MaterialTheme.typography.bodyLarge,
                color = text,
            )
        }
        val range = listOfNotNull(
            c.highF?.let { "H:${formatTemp(units, it)}" },
            c.lowF?.let { "L:${formatTemp(units, it)}" },
        ).joinToString("   ")
        if (range.isNotEmpty()) {
            Text(range, style = MaterialTheme.typography.bodyLarge, color = text)
        }
    }
}

/** When an alert starts or ends, such as "Wed 6:00 AM", in the phone's time zone. */
private val ALERT_END_FORMAT = DateTimeFormatter.ofPattern("EEE h:mm a", Locale.getDefault())

/**
 * The full text of [alert] for its sheet: the description, what to do, and the areas it covers.
 * The weather service wraps its text at fixed widths, so single line breaks are joined back up.
 */
private fun alertText(alert: Alert): String? {
    fun unwrap(text: String) = text.split(Regex("\\n\\s*\\n")).joinToString("\n\n") { it.replace(Regex("\\s*\\n\\s*"), " ").trim() }
    return listOfNotNull(
        (alert.description ?: alert.headline)?.let(::unwrap),
        alert.instruction?.let { "What to do: " + unwrap(it) },
        alert.area?.let { "Areas: $it" },
    ).joinToString("\n\n").ifEmpty { null }
}

/** One active alert from the National Weather Service, in the error colours. Tapping it shows the full text. */
@Composable
private fun AlertCard(alert: Alert, onDetail: (Detail) -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .clickable {
                onDetail(
                    Detail(
                        title = alert.event,
                        lines = listOfNotNull(
                            alert.severity?.let { "Severity" to it },
                            alert.urgency?.let { "Urgency" to it },
                            alert.certainty?.let { "Certainty" to it },
                            // Only worth a line when it hasn't started yet.
                            alert.onset?.takeIf { it.isAfter(Instant.now()) }
                                ?.let { "Starts" to it.atZone(ZoneId.systemDefault()).format(ALERT_END_FORMAT) },
                            alert.ends?.let { "Until" to it.atZone(ZoneId.systemDefault()).format(ALERT_END_FORMAT) },
                        ),
                        body = alertText(alert),
                    ),
                )
            },
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Spacer(Modifier.width(8.dp))
                Text(
                    alert.event,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            alert.headline?.let { headline ->
                Spacer(Modifier.height(4.dp))
                Text(headline, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

/**
 * The next 24 hours in a row you can scroll sideways, the first being now (see [nowHour]). Tapping
 * an hour shows its details.
 */
@Composable
private fun HourlyCard(hours: List<Hour>, units: Units, onDetail: (Detail) -> Unit) {
    GroupedCard {
        SectionLabel("Next 24 hours")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(hours) { index, hour ->
                HourItem(hour, units, isNow = index == 0) {
                    onDetail(
                        Detail(
                            title = if (index == 0) "Now" else hour.time.format(DateTimeFormatter.ofPattern("EEE h a", Locale.getDefault())),
                            lines = listOf(
                                "Temperature" to formatTemp(units, hour.tempF),
                                "Feels like" to formatTemp(units, hour.feelsLikeF),
                                "Sky" to (hour.condition ?: hour.kind.label()),
                                "Cloud cover" to (hour.cloudCover?.let { "$it%" } ?: "--"),
                                "Chance of rain" to (hour.precipChance?.let { "$it%" } ?: "--"),
                                "Chance of thunder" to (hour.thunderChance?.let { "$it%" } ?: "--"),
                                "Visibility" to formatVisibility(units, hour.visibilityMiles),
                                "Humidity" to (hour.humidity?.let { "$it%" } ?: "--"),
                                "Dew point" to formatTemp(units, hour.dewPointF),
                                "Wind" to (formatWind(units, hour.windMph) + (hour.windDirection?.let { " from $it" } ?: "")),
                                "Gusts" to formatWind(units, hour.gustMph),
                            ),
                        ),
                    )
                }
            }
        }
    }
}

/** One hour: its time, the sky, the temperature and the chance of rain when there is one. */
@Composable
private fun HourItem(hour: Hour, units: Units, isNow: Boolean, onClick: () -> Unit) {
    val format = DateTimeFormatter.ofPattern("h a", Locale.getDefault())
    Column(
        Modifier
            .width(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (isNow) "Now" else hour.time.format(format),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.height(8.dp))
        WeatherIcon(hour.kind, 40.dp)
        Spacer(Modifier.height(8.dp))
        Text(formatTemp(units, hour.tempF), style = MaterialTheme.typography.titleMedium)
        Text(
            hour.precipChance?.takeIf { it > 0 }?.let { "$it%" } ?: " ",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Today's chance of rain, the rain and snow expected over the next 24 hours, and the cloud cover now. */
@Composable
private fun PrecipitationCard(forecast: Forecast, units: Units, onPage: (DetailPageKind) -> Unit) {
    val p = forecast.precipitation
    val todayChance = forecast.chanceToday()?.let { "$it%" } ?: "--"
    GroupedCard(onClick = { onPage(DetailPageKind.Precipitation) }) {
        SectionLabel("Precipitation")
        rainTiming(forecast.hourly.take(24))?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 6.dp))
        }
        PrecipRow("Chance today", todayChance)
        PrecipRow("Rain, next 24 hours", formatPrecip(units, p?.liquidInches))
        PrecipRow("Snow, next 24 hours", formatPrecip(units, p?.snowInches))
        // Ice is rare, so it only takes a line when some is expected.
        p?.iceInches?.takeIf { it > 0.0 }?.let { PrecipRow("Ice, next 24 hours", formatPrecip(units, it)) }
        // The current hour's forecast, since stations don't report cloud cover as a percentage.
        PrecipRow("Cloud cover now", forecast.hourly.firstOrNull()?.cloudCover?.let { "$it%" } ?: "--")
    }
}

/** One line of the precipitation card: its label on the left, its value on the right. */
@Composable
private fun PrecipRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

/**
 * The daily list: seven days, or six in the evening when the seventh night has no forecast yet
 * (see [dailyList]). Each day takes two lines, the day's sky and high above the night's sky and low,
 * each with its own wording and chance of rain. [today] is the date at the place.
 */
@Composable
private fun DailyCard(days: List<Day>, today: LocalDate, units: Units, onDetail: (Detail) -> Unit) {
    GroupedCard {
        SectionLabel("Daily forecast")
        val shown = dailyList(days, today)
        shown.forEachIndexed { index, day ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val label = day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            DayRow(day, label, units) {
                val nightKind = day.nightKind ?: day.kind.takeIf { day.high == null }
                onDetail(
                    Detail(
                        title = day.date.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())),
                        body = forecastText(day),
                        lines = listOf(
                            "High" to (day.high?.let { formatTemp(units, it) } ?: "--"),
                            "Low" to (day.low?.let { formatTemp(units, it) } ?: "--"),
                            "Sky, day" to (if (day.high == null) "--" else day.dayCondition ?: day.kind.label()),
                            "Sky, night" to (day.nightCondition ?: nightKind?.label() ?: "--"),
                            "Chance of rain, day" to (dayChance(day)?.let { "$it%" } ?: "--"),
                            "Chance of rain, night" to (nightChance(day)?.let { "$it%" } ?: "--"),
                            "Wind, day" to formatWindRange(units, day.dayWind),
                            "Wind, night" to formatWindRange(units, day.nightWind),
                        ),
                    ),
                )
            }
        }
    }
}

/**
 * The day's own chance of rain. A forecast saved before the day and night chances were kept
 * separately has only the shared one, which is the day's whenever the day gave one.
 */
private fun dayChance(day: Day): Int? =
    if (day.high == null) null else day.dayChance ?: day.precipChance.takeIf { day.nightCondition == null }

/** The night's own chance of rain; for a day that starts at night, the shared chance is the night's. */
private fun nightChance(day: Day): Int? =
    day.nightChance ?: day.precipChance.takeIf { day.high == null }

/**
 * The weather service's full wording for [day], day and night, or null when it gave none. The
 * wording names its own units (°F and mph), whatever the app's units setting is.
 */
private fun forecastText(day: Day): String? =
    listOfNotNull(day.dayText?.let { "Day: $it" }, day.nightText?.let { "Night: $it" })
        .joinToString("\n\n")
        .ifEmpty { null }

/**
 * One day of the daily list: the day's line, then the night's. A day that starts at night has
 * only the night's line. Tapping either shows the day's details.
 */
@Composable
private fun DayRow(day: Day, label: String, units: Units, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (day.high != null) {
            HalfDayLine(
                lead = label,
                kind = day.kind,
                words = day.dayCondition ?: day.kind.label(),
                chance = dayChance(day),
                temp = formatTemp(units, day.high),
                isNight = false,
            )
        }
        // Forecasts saved before nights had their own sky show the night's line with the low only.
        val nightKind = day.nightKind ?: day.kind.takeIf { day.high == null }
        if (nightKind != null || day.low != null) {
            HalfDayLine(
                lead = if (day.high == null) label else "",
                kind = nightKind,
                words = day.nightCondition ?: nightKind?.label(),
                chance = nightChance(day),
                temp = day.low?.let { formatTemp(units, it) },
                isNight = true,
            )
        }
    }
}

/**
 * One line of a day in the daily list: [lead] (the weekday, or blank under it), the sky's icon and
 * wording, the chance of rain and the temperature. The night's line is drawn in the quieter color
 * so the two halves read apart.
 */
@Composable
private fun HalfDayLine(lead: String, kind: WeatherKind?, words: String?, chance: Int?, temp: String?, isNight: Boolean) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(lead, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.width(56.dp), maxLines = 1)
        if (kind != null) WeatherIcon(kind, 32.dp) else Spacer(Modifier.size(32.dp))
        Text(
            words ?: "",
            style = MaterialTheme.typography.bodyMedium,
            color = if (isNight) quiet else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        Text(
            chance?.takeIf { it > 0 }?.let { "$it%" } ?: "",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(44.dp),
            textAlign = TextAlign.Center,
        )
        Text(
            temp ?: "",
            style = MaterialTheme.typography.bodyLarge,
            color = if (isNight) quiet else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(48.dp),
            textAlign = TextAlign.End,
        )
    }
}

/** A time of day in the phone's time zone, such as "6:52 AM". */
private fun clock(instant: Instant): String =
    DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()).format(instant.atZone(ZoneId.systemDefault()))

/** A value shown in a detail card, with its caption, its icon and what a tap shows. */
/**
 * One detail card. [fill] is a level from 0 to 1 that rises from the bottom of the card, and [dial]
 * is a 0 to 1 reading shown as an arc. Either is null when the card has no level to show.
 */
private class Tile(
    val title: String,
    val value: String,
    val caption: String?,
    val icon: ImageVector,
    val detail: Detail,
    val fill: Float? = null,
    val dial: Float? = null,
)

/** The UV, air quality, wind, humidity, visibility, pressure, sun and moon cards, two to a row. */
@Composable
private fun DetailGrid(forecast: Forecast, units: Units, onDetail: (Detail) -> Unit, onPage: (DetailPageKind) -> Unit) {
    val c = forecast.current
    val air = forecast.airQuality
    val today = LocalDate.now(forecast.zone)
    val sun = Astronomy.sun(today, forecast.place.lat, forecast.place.lon)
    val moon = Astronomy.moon(forecast.fetchedAt)
    val uv = forecast.uvToday
    val tendency = pressureTendency(forecast.stationHistory)
    val tiles = listOf(
        Tile(
            "UV index",
            uv?.toString() ?: "--",
            uv?.let { uvCategory(it) } ?: "Today's peak",
            Icons.Rounded.WbSunny,
            Detail(
                "UV index",
                listOf("Today's peak" to (uv?.toString() ?: "--"), "Level" to (uv?.let { uvCategory(it) } ?: "--")),
                "The EPA's forecast peak for today. Higher numbers mean more risk of sunburn, so cover up and use sunscreen at 3 and above.",
            ),
            dial = uv?.let { (it / 11f).coerceIn(0f, 1f) },
        ),
        Tile(
            "Air quality",
            air?.let { it.aqi?.toString() ?: it.category } ?: "--",
            air?.let { listOfNotNull(it.pollutant, it.category).joinToString(" · ") } ?: "Not available",
            Icons.Rounded.Eco,
            Detail(
                "Air quality",
                listOf(
                    "AQI" to (air?.aqi?.toString() ?: "--"),
                    "Category" to (air?.category ?: "--"),
                    "Main pollutant" to (air?.pollutant ?: "--"),
                    "Reporting area" to (air?.reportingArea ?: "--"),
                ),
                "AirNow's forecast for today, for the area around this place, not a reading from a monitor. The index runs from 0 to 500, and under 50 is good.",
            ),
            dial = air?.aqi?.let { (it / 300f).coerceIn(0f, 1f) },
        ),
        Tile(
            "Wind",
            formatWind(units, c.windMph),
            // Gusts matter more than the direction when there are any, and the card has room for one.
            c.gustMph?.let { "Gusts ${formatWind(units, it)}" } ?: c.windDirection?.let { "From $it" },
            Icons.Rounded.Air,
            Detail(
                "Wind",
                listOf(
                    "Speed" to formatWind(units, c.windMph),
                    "Gusts" to formatWind(units, c.gustMph),
                    "Direction" to (c.windDirection?.let { "From $it" } ?: "--"),
                ),
                "Wind at the nearest weather station, or the forecast when no station is reporting.",
            ),
            dial = c.windMph?.let { (it / 40f).coerceIn(0f, 1f) },
        ),
        Tile(
            "Humidity",
            c.humidity?.let { "$it%" } ?: "--",
            c.dewPointF?.let { "Dew point ${formatTemp(units, it)}" },
            Icons.Rounded.WaterDrop,
            Detail(
                "Humidity",
                listOf(
                    "Relative humidity" to (c.humidity?.let { "$it%" } ?: "--"),
                    "Dew point" to formatTemp(units, c.dewPointF),
                ),
                "How much water vapour the air holds, as a share of the most it could hold at this temperature.",
            ),
            fill = c.humidity?.let { it / 100f },
        ),
        Tile(
            "Visibility",
            formatVisibility(units, c.visibilityMiles),
            null,
            Icons.Rounded.Visibility,
            Detail(
                "Visibility",
                listOf("Distance" to formatVisibility(units, c.visibilityMiles)),
                "How far you can see clearly, as measured at the nearest weather station.",
            ),
            fill = c.visibilityMiles?.let { (it / 10.0).toFloat().coerceIn(0f, 1f) },
        ),
        Tile(
            "Pressure",
            formatPressure(units, c.pressureInHg),
            tendency?.trend?.label,
            Icons.Rounded.Speed,
            Detail(
                "Pressure",
                listOf("Pressure" to formatPressure(units, c.pressureInHg), "Trend" to (tendency?.trend?.label ?: "--")),
                "Air pressure at the nearest weather station. Falling pressure often comes before worse weather.",
            ),
            dial = c.pressureInHg?.let { ((it - 28.5) / 2.5).toFloat().coerceIn(0f, 1f) },
        ),
        Tile(
            "Sunrise",
            sun.sunrise?.let { clock(it) } ?: "--",
            sun.sunset?.let { "Sunset ${clock(it)}" } ?: "No sunset today",
            Icons.Rounded.WbTwilight,
            Detail(
                "Sunrise and sunset",
                listOf(
                    "Sunrise" to (sun.sunrise?.let { clock(it) } ?: "--"),
                    "Sunset" to (sun.sunset?.let { clock(it) } ?: "--"),
                    "Day length" to dayLength(sun.sunrise, sun.sunset),
                ),
                "Calculated for this place and today, in your time zone.",
            ),
        ),
        Tile(
            "Moon",
            "${moon.illumination}%",
            moon.name,
            Icons.Rounded.DarkMode,
            Detail(
                "Moon",
                listOf("Phase" to moon.name, "Lit" to "${moon.illumination}%"),
                "Calculated from the average lunar cycle, so it can be off by about a day.",
            ),
            dial = moon.illumination / 100f,
        ),
    )
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { tile ->
                    DetailTile(
                        title = tile.title,
                        value = tile.value,
                        caption = tile.caption,
                        icon = tile.icon,
                        modifier = Modifier.weight(1f),
                        fill = tile.fill,
                        dial = tile.dial,
                        onClick = {
                            val kind = when (tile.title) {
                                "Wind" -> DetailPageKind.Wind
                                "Air quality" -> DetailPageKind.AirQuality
                                "Visibility" -> DetailPageKind.Visibility
                                "UV index" -> DetailPageKind.UvIndex
                                "Humidity" -> DetailPageKind.Humidity
                                "Pressure" -> DetailPageKind.Pressure
                                "Sunrise" -> DetailPageKind.Sun
                                "Moon" -> DetailPageKind.Moon
                                else -> null
                            }
                            if (kind != null) onPage(kind) else onDetail(tile.detail)
                        },
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** The length of the day from sunrise to sunset, such as "9h 12m", or "--" when either is missing. */
private fun dayLength(sunrise: Instant?, sunset: Instant?): String {
    if (sunrise == null || sunset == null) return "--"
    val minutes = Duration.between(sunrise, sunset).toMinutes()
    return "${minutes / 60}h ${minutes % 60}m"
}

/** Anything that couldn't be loaded, in plain words, so an empty card is explained. */
@Composable
private fun NotesCard(notes: List<String>) {
    GroupedCard {
        SectionLabel("Notes")
        notes.forEach { note ->
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A centred message with one button, for loading, permission and error states. */
@Composable
private fun Message(text: String, action: String, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAction) { Text(action) }
    }
}

/** How long one full turn of the refresh arrow takes while a refresh runs. */
private const val REFRESH_TURN_MS = 900

/** How long the refresh arrow takes to finish its turn once the refresh is done. */
private const val REFRESH_SETTLE_MS = 400

/** How often the forecast screen checks whether an hour has passed or the sun has risen or set while it's open. */
private const val DAYLIGHT_CHECK_MS = 60_000L

/**
 * [forecast] without what's over (see [upcoming]), kept current while the screen is showing: checked
 * when the app comes back to the screen and once a minute, so the hourly list moves on with the
 * clock. Only changes when something has passed, so the screen isn't redrawn every minute.
 */
@Composable
private fun rememberUpcoming(forecast: Forecast?): Forecast? {
    var current by remember(forecast) { mutableStateOf(forecast?.upcoming()) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val started = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    LaunchedEffect(forecast, started) {
        if (forecast == null || !started) return@LaunchedEffect
        while (true) {
            current = forecast.upcoming()
            delay(DAYLIGHT_CHECK_MS)
        }
    }
    return current
}

/**
 * Whether the sun is up at the place of [forecast], kept current while the screen is showing.
 * Checked again each time the app comes back to the screen and once a minute while it stays there,
 * so the sky and the "Now" hour turn to night at sunset like the live wallpaper does, instead of
 * keeping whatever was true when the screen was last drawn. Only changes when day turns to night or
 * back, so the screen isn't redrawn every minute. True when there's no forecast yet.
 */
@Composable
private fun rememberDaylight(forecast: Forecast?): Boolean {
    var isDay by remember(forecast) { mutableStateOf(forecast?.let { isDaylight(it) } ?: true) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val started = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    LaunchedEffect(forecast, started) {
        if (forecast == null || !started) return@LaunchedEffect
        while (true) {
            isDay = isDaylight(forecast)
            delay(DAYLIGHT_CHECK_MS)
        }
    }
    return isDay
}

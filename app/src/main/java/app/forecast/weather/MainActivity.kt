package app.forecast.weather

import android.Manifest
import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.forecast.weather.data.DeviceLocation
import app.forecast.weather.ui.SearchScreen
import app.forecast.weather.ui.SettingsScreen
import app.forecast.weather.ui.WeatherScreen
import app.forecast.weather.ui.WeatherViewModel
import app.forecast.weather.ui.theme.WeatherTheme
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import app.forecast.weather.wallpaper.ForecastWallpaperService

/**
 * The app's only activity. It asks for location once, when it opens, and switches between the
 * three screens: the forecast, search and settings. Everything else lives in [WeatherViewModel]
 * and the data layer.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WeatherTheme { WeatherApp() }
        }
    }
}

/** The screens the app can show. The system back button returns from search and settings. */
private enum class Screen { Forecast, Search, Settings }

/**
 * Connects the screens to the view model. When the location permission is already granted it
 * loads the forecast straight away, unless the saved one is only minutes old; otherwise it asks for
 * the permission first. Either way the
 * answer goes to the view model, which shows a request for location if it's still missing. The
 * location button, "Use my location" in Settings and "Allow location" also ask for the permission
 * when it's missing, then switch the forecast to where the phone is.
 */
@Composable
private fun WeatherApp(vm: WeatherViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()
    val refreshMinutes by vm.refreshMinutes.collectAsStateWithLifecycle()
    val widgetTransparent by vm.widgetTransparent.collectAsStateWithLifecycle()
    val widgetWhiteIcons by vm.widgetWhiteIcons.collectAsStateWithLifecycle()
    val showNotes by vm.showNotes.collectAsStateWithLifecycle()
    val followingDevice by vm.followingDevice.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    // Kept here, not in the forecast screen, so a note sent while Settings is open still shows on return.
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(it) }
    }
    val searchState by vm.searchState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var screen by rememberSaveable { mutableStateOf(Screen.Forecast) }
    val permissions = arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.refresh()
    }
    // Apart from the one above, whose answer reloads whichever place the app follows.
    val useLocationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.useDeviceLocation()
    }
    val useMyLocation = {
        if (DeviceLocation(context).hasPermission()) vm.useDeviceLocation() else useLocationLauncher.launch(permissions)
    }

    var backgroundAllowed by rememberSaveable { mutableStateOf(DeviceLocation(context).hasBackgroundPermission()) }
    val backgroundLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        backgroundAllowed = DeviceLocation(context).hasBackgroundPermission()
    }

    // Back leaves search and settings for the forecast. On the forecast itself it sends the app to
    // the background, so the home screen returns instead of the app's previous screen. Detail pages
    // register their own handler inside WeatherScreen, which runs first and closes the page.
    BackHandler {
        if (screen != Screen.Forecast) {
            vm.clearSearch()
            screen = Screen.Forecast
        } else {
            (context as? Activity)?.moveTaskToBack(true)
        }
    }

    // Remembered through a rotation, so the question isn't asked again each time the phone turns.
    var askedForLocation by rememberSaveable { mutableStateOf(false) }

    // Coming back to the app doesn't recreate it, so pick up any forecast the background refresh
    // saved meanwhile; otherwise the screen could show older weather than the wallpaper and widgets.
    // Then load a new one if that's more than a few minutes old.
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val started = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    LaunchedEffect(started) {
        if (!started) return@LaunchedEffect
        vm.showLatestSaved()
        if (DeviceLocation(context).hasPermission() || askedForLocation) {
            vm.refreshIfStale()
        } else {
            askedForLocation = true
            launcher.launch(permissions)
        }
    }

    // The text colour of every screen is the theme's on-background colour; without this,
    // text with no colour set falls back to black on the dark theme.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        when (screen) {
            Screen.Forecast -> WeatherScreen(
                state = state,
                units = units,
                onRefresh = { vm.refresh() },
                onGrant = useMyLocation,
                onUseLocation = useMyLocation,
                followingDevice = followingDevice,
                onSearch = { screen = Screen.Search },
                onSettings = { screen = Screen.Settings },
                showNotes = showNotes,
                refreshing = refreshing,
                snackbarHostState = snackbar,
            )
            Screen.Search -> SearchScreen(
                state = searchState,
                onSearch = { vm.search(it) },
                onPick = { place ->
                    vm.choose(place)
                    screen = Screen.Forecast
                },
                onBack = {
                    vm.clearSearch()
                    screen = Screen.Forecast
                },
            )
            Screen.Settings -> SettingsScreen(
                units = units,
                refreshMinutes = refreshMinutes,
                widgetTransparent = widgetTransparent,
                showNotes = showNotes,
                onShowNotes = { vm.setShowNotes(it) },
                onWidgetTransparent = { vm.setWidgetTransparent(it) },
                widgetWhiteIcons = widgetWhiteIcons,
                onWidgetWhiteIcons = { vm.setWidgetWhiteIcons(it) },
                searchedPlace = vm.searchedPlace,
                airQualityConfigured = BuildConfig.AIR_QUALITY_RELAY.isNotBlank(),
                versionName = BuildConfig.VERSION_NAME,
                onUnits = { vm.setUnits(it) },
                onRefreshMinutes = { vm.setRefreshMinutes(it) },
                onUseDeviceLocation = {
                    useMyLocation()
                    screen = Screen.Forecast
                },
                foregroundAllowed = DeviceLocation(context).hasPermission(),
                onLiveWallpaper = { openLiveWallpaper(context) },
                backgroundAllowed = backgroundAllowed,
                onBackgroundLocation = { backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION) },
                onBack = { screen = Screen.Forecast },
            )
        }
    }
}

/** Opens the system screen for choosing this app's live wallpaper, or the general chooser when that screen isn't there. */
private fun openLiveWallpaper(context: Context) {
    val pick = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
        .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(context, ForecastWallpaperService::class.java))
    runCatching { context.startActivity(pick) }.onFailure {
        runCatching { context.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)) }
    }
}

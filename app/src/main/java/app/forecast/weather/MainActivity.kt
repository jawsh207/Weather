package app.forecast.weather

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.forecast.weather.data.DeviceLocation
import app.forecast.weather.ui.WeatherScreen
import app.forecast.weather.ui.WeatherViewModel
import app.forecast.weather.ui.theme.WeatherTheme

/**
 * The app's only screen. It asks for location once, when it opens, then shows the forecast for
 * where the phone is. Everything else lives in [WeatherViewModel] and the data layer.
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

/**
 * Connects the screen to the view model. When the location permission is already granted it
 * loads the forecast straight away; otherwise it asks for the permission first. Either way the
 * answer goes to the view model, which shows a request for location if it's still missing.
 */
@Composable
private fun WeatherApp(vm: WeatherViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissions = arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.refresh()
    }
    LaunchedEffect(Unit) {
        if (DeviceLocation(context).hasPermission()) vm.refresh() else launcher.launch(permissions)
    }
    WeatherScreen(
        state = state,
        onRefresh = { vm.refresh() },
        onGrant = { launcher.launch(permissions) },
    )
}

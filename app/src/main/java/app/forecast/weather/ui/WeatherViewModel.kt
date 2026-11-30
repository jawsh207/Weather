package app.forecast.weather.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.forecast.weather.BuildConfig
import app.forecast.weather.data.DeviceLocation
import app.forecast.weather.data.Forecast
import app.forecast.weather.data.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Holds the forecast for the screen and survives rotation. It finds the phone's position, loads
 * the forecast for it, and keeps the last good forecast on screen while a refresh runs, so the
 * screen never blanks out just because a refresh is in progress.
 */
class WeatherViewModel(application: Application) : AndroidViewModel(application) {
    private val location = DeviceLocation(application)
    private val repository = WeatherRepository(BuildConfig.AIRNOW_API_KEY)
    private val _state = MutableStateFlow<UiState>(UiState.Loading)

    /** What the screen shows right now. */
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** Asks for the forecast again: reads the position, then loads every service. */
    fun refresh() {
        viewModelScope.launch {
            if (!location.hasPermission()) {
                _state.value = UiState.NeedsPermission
                return@launch
            }
            if (_state.value !is UiState.Ready) _state.value = UiState.Loading
            try {
                val here = location.current()
                if (here == null) {
                    _state.value = UiState.Failed("Turn on location to see the forecast where you are.")
                    return@launch
                }
                _state.value = UiState.Ready(repository.forecastFor(here.latitude, here.longitude))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Keep the last good forecast on screen if there is one; otherwise say what failed.
                val kept = _state.value as? UiState.Ready
                _state.value = kept ?: UiState.Failed(e.message ?: "The forecast couldn't be loaded.")
            }
        }
    }
}

/** What the forecast screen can show: loading, a request for location, an error, or the forecast. */
sealed interface UiState {
    /** Nothing loaded yet. */
    data object Loading : UiState

    /** The app doesn't have the location permission it needs. */
    data object NeedsPermission : UiState

    /** A load failed with nothing to fall back on; [message] says why in plain words. */
    data class Failed(val message: String) : UiState

    /** The forecast is loaded and on screen. */
    data class Ready(val forecast: Forecast) : UiState
}

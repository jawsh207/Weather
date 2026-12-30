package app.forecast.weather.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.forecast.weather.BuildConfig
import app.forecast.weather.data.CensusApi
import app.forecast.weather.data.DeviceLocation
import app.forecast.weather.data.ForecastRefresh
import app.forecast.weather.data.ForecastStore
import app.forecast.weather.widget.WidgetRefresh
import app.forecast.weather.data.Forecast
import app.forecast.weather.data.Place
import app.forecast.weather.data.PlaceCache
import app.forecast.weather.data.isFresh
import app.forecast.weather.data.Prefs
import app.forecast.weather.data.Units
import app.forecast.weather.data.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Holds what the screens show and survives rotation: the forecast, the units, the address search
 * and the searched place. The forecast follows the searched place when there is one and otherwise
 * the phone's location. The last good forecast stays on screen while a refresh runs.
 */
class WeatherViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = Prefs(application)
    private val location = DeviceLocation(application)
    private val repository = WeatherRepository(BuildConfig.AIR_QUALITY_RELAY, PlaceCache(application))

    private val store = ForecastStore(application)
    private val _state = MutableStateFlow<UiState>(UiState.Loading)

    /** The forecast screen's state. */
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        // Show the last saved forecast at once; a refresh replaces it if it isn't new.
        store.load()?.let { _state.value = UiState.Ready(it) }
        ForecastRefresh.schedule(application, prefs.refreshMinutes, replace = false)
    }

    private val _widgetTransparent = MutableStateFlow(prefs.widgetTransparent)

    /** Whether home-screen widgets draw without a card behind them, changed from Settings. */
    val widgetTransparent: StateFlow<Boolean> = _widgetTransparent.asStateFlow()

    private val _widgetWhiteIcons = MutableStateFlow(prefs.widgetWhiteIcons)

    /** Whether widget icons are white instead of colour, changed from Settings. */
    val widgetWhiteIcons: StateFlow<Boolean> = _widgetWhiteIcons.asStateFlow()

    private val _showNotes = MutableStateFlow(prefs.showNotes)

    /** Whether the forecast shows its Notes card, changed by eight taps on the About card. */
    val showNotes: StateFlow<Boolean> = _showNotes.asStateFlow()

    /** Shows or hides the Notes card and saves the choice. */
    fun setShowNotes(show: Boolean) {
        prefs.showNotes = show
        _showNotes.value = show
    }

    /** Changes whether widgets have a card, saves it and redraws the widgets. */
    fun setWidgetTransparent(transparent: Boolean) {
        prefs.widgetTransparent = transparent
        _widgetTransparent.value = transparent
        WidgetRefresh.request(getApplication<Application>())
    }

    /** Changes whether widget icons are white or colour, saves it and redraws the widgets. */
    fun setWidgetWhiteIcons(white: Boolean) {
        prefs.widgetWhiteIcons = white
        _widgetWhiteIcons.value = white
        WidgetRefresh.request(getApplication<Application>())
    }

    private val _refreshMinutes = MutableStateFlow(prefs.refreshMinutes)

    /** How often the forecast refreshes in the background, in minutes. */
    val refreshMinutes: StateFlow<Int> = _refreshMinutes.asStateFlow()

    private val _units = MutableStateFlow(prefs.units)

    /** The units the screens show, changed from Settings. */
    val units: StateFlow<Units> = _units.asStateFlow()

    private val _searchState = MutableStateFlow<SearchState>(SearchState.Idle)

    /** The search screen's state. */
    val searchState: StateFlow<SearchState> = _searchState.asStateFlow()

    /** The place picked from search, or null when the forecast follows the phone's location. */
    val searchedPlace: Place?
        get() = prefs.searchedPlace

    private val _followingDevice = MutableStateFlow(prefs.searchedPlace == null)

    /** Whether the forecast follows the phone's location rather than a searched place. */
    val followingDevice: StateFlow<Boolean> = _followingDevice.asStateFlow()

    private val _refreshing = MutableStateFlow(false)

    /**
     * Whether a forecast load is running, from any refresh: opening the app, the refresh button,
     * pulling down, or choosing a place. The screen spins the refresh icon while it's true.
     */
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private var refreshJob: Job? = null
    private var searchJob: Job? = null

    /** When the forecast this screen last loaded itself was fetched, or null before it has loaded one. */
    private var loadedAt: Instant? = null

    /** Whether the newest load, running or finished, is for the phone's location. */
    private var loadingDevice = false

    private val _messages = Channel<String>(Channel.BUFFERED)

    /**
     * Short notes for the user, each shown once at the bottom of the forecast screen. Sent when a
     * refresh fails while a forecast is already on screen: the old forecast stays, and this says it
     * didn't update.
     */
    val messages: Flow<String> = _messages.receiveAsFlow()

    /**
     * Loads the forecast for the searched place, or for the phone's location when none is set.
     * Asks the user for location first when it's needed and missing. Does nothing while a load is
     * already running, so tapping refresh again or pulling down mid-refresh doesn't start a second.
     */
    fun refresh() {
        if (refreshJob?.isActive == true) return
        startRefresh()
    }

    /**
     * Loads the forecast unless the one on screen is for the followed place and only minutes old.
     * Called each time the app comes to the screen, so turning the phone or coming straight back
     * doesn't load it again, while coming back after a few hours does.
     */
    fun refreshIfStale() {
        val shown = (_state.value as? UiState.Ready)?.forecast
        val searched = prefs.searchedPlace
        val followed = shown != null && if (searched != null) {
            searched.lat == shown.place.lat && searched.lon == shown.place.lon
        } else {
            // Without background location, a background refresh used the last place the phone was
            // seen, which may not be where it is now. Only the app's own load is sure to be for here.
            shown.fetchedAt == loadedAt || location.hasBackgroundPermission()
        }
        if (shown != null && followed && isFresh(shown.fetchedAt, Instant.now())) return
        refresh()
    }

    /**
     * Starts a load, stopping any that's running. Used when the place changes, so a load for the
     * old place can't finish last and replace the new one. [device] says whether to load the phone's
     * location; left out, it's whichever place the app follows now.
     */
    private fun startRefresh(device: Boolean = prefs.searchedPlace == null) {
        refreshJob?.cancel()
        loadingDevice = device
        _refreshing.value = true
        val job = viewModelScope.launch { if (device) loadDeviceLocation() else loadSearchedPlace() }
        refreshJob = job
        // A load stopped by a newer one leaves the flag to the newer one.
        job.invokeOnCompletion { if (refreshJob === job) _refreshing.value = false }
    }

    /** Loads the forecast for the searched place. */
    private suspend fun loadSearchedPlace() {
        val saved = prefs.searchedPlace ?: return
        load(saved.lat, saved.lon, saved.name)
    }

    /**
     * Loads the forecast for the phone's location. A searched place is forgotten only once that
     * forecast has loaded, so when there's no permission, no fix or no connection, the app keeps
     * following the place that's still on screen.
     */
    private suspend fun loadDeviceLocation() {
        if (!location.hasPermission()) {
            if (_state.value is UiState.Ready && prefs.searchedPlace != null) {
                _messages.trySend("Allow location for Weather in your phone's settings to use where you are.")
            } else {
                _state.value = UiState.NeedsPermission
            }
            return
        }
        val here = location.current()
        if (here == null) {
            // With a forecast already on screen, keep it and say why it didn't update.
            if (_state.value is UiState.Ready) _messages.trySend("Couldn't refresh. Turn on location and try again.")
            else _state.value = UiState.Failed("Turn on location to see the forecast where you are.")
        } else {
            prefs.lastDeviceLocation = here.latitude to here.longitude
            if (load(here.latitude, here.longitude, null)) {
                prefs.searchedPlace = null
                _followingDevice.value = true
            }
        }
    }

    /**
     * Shows the saved forecast when it's newer than the one on screen. The background refresh saves
     * new forecasts while the app is closed, and the live wallpaper and widgets draw from that saved
     * copy, so this is called each time the app comes back to the screen to keep it in step with them.
     */
    fun showLatestSaved() {
        val saved = store.load() ?: return
        val shown = (_state.value as? UiState.Ready)?.forecast
        if (shown == null || saved.fetchedAt.isAfter(shown.fetchedAt)) _state.value = UiState.Ready(saved)
    }

    /** Runs the address search for [query]. An empty query clears the results. */
    fun search(query: String) {
        val text = query.trim()
        if (text.isEmpty()) {
            clearSearch()
            return
        }
        // A slow answer to an earlier search mustn't replace this one's.
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _searchState.value = SearchState.Searching
            _searchState.value = try {
                SearchState.Results(withContext(Dispatchers.IO) { CensusApi.search(text) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SearchState.Failed("Search isn't available right now. Check your connection and try again.")
            }
        }
    }

    /** Stops any search and forgets the results, for when the search screen closes. */
    fun clearSearch() {
        searchJob?.cancel()
        _searchState.value = SearchState.Idle
    }

    /** Makes [place] the place the forecast follows, and loads it. */
    fun choose(place: Place) {
        prefs.searchedPlace = place
        _followingDevice.value = false
        clearSearch()
        startRefresh()
    }

    /**
     * Reads the phone's location and loads its forecast, and stops following a searched place once
     * that has loaded. Does nothing while such a load is already running, so tapping again during a
     * slow fix doesn't start the wait over.
     */
    fun useDeviceLocation() {
        if (refreshJob?.isActive == true && loadingDevice) return
        startRefresh(device = true)
    }

    /** Changes the units, saves the choice and redraws the widgets in the new units. */
    fun setUnits(units: Units) {
        prefs.units = units
        _units.value = units
        WidgetRefresh.request(getApplication<Application>())
    }

    /** Changes how often the forecast refreshes in the background, and saves the choice. */
    fun setRefreshMinutes(minutes: Int) {
        prefs.refreshMinutes = minutes
        _refreshMinutes.value = prefs.refreshMinutes
        ForecastRefresh.schedule(getApplication<Application>(), prefs.refreshMinutes, replace = true)
    }

    /**
     * Loads the forecast for one coordinate into [state], keeping the last good one on failure.
     * Returns whether it loaded.
     */
    private suspend fun load(lat: Double, lon: Double, name: String?): Boolean {
        if (_state.value !is UiState.Ready) _state.value = UiState.Loading
        return try {
            val forecast = repository.forecastFor(lat, lon, name)
            withContext(Dispatchers.IO) { runCatching { store.save(forecast) } }
            loadedAt = forecast.fetchedAt
            _state.value = UiState.Ready(forecast)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val kept = _state.value as? UiState.Ready
            if (kept != null) _messages.trySend("Couldn't refresh. Check your connection and try again.")
            else _state.value = UiState.Failed(e.message ?: "The forecast couldn't be loaded.")
            false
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

/** What the search screen can show: nothing yet, a search in progress, matches, or a failure. */
sealed interface SearchState {
    /** Nothing has been searched for yet. */
    data object Idle : SearchState

    /** A search is running. */
    data object Searching : SearchState

    /** The places the geocoder matched; empty when nothing matched. */
    data class Results(val places: List<Place>) : SearchState

    /** The search couldn't run; [message] says why in plain words. */
    data class Failed(val message: String) : SearchState
}

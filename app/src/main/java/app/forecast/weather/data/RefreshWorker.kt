package app.forecast.weather.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.forecast.weather.BuildConfig
import app.forecast.weather.widget.WidgetRefresh
import kotlinx.coroutines.CancellationException
import java.time.Instant

/**
 * The background refresh. It loads the forecast for the searched place, or for the phone's current
 * location, and saves it with [ForecastStore]. With background location allowed, each run reads the
 * location again and saves it; otherwise the last saved position is used. A run does nothing when
 * the app has only just loaded the same forecast. A load that fails for a passing reason, such as a
 * dropped connection, is tried again a few times; after that, or when trying again can't help, it
 * waits for the next scheduled run, so a long outage doesn't drain the battery.
 */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    /** Refreshes the saved forecast once. Succeeds without doing anything when no place is known yet. */
    override suspend fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        val store = ForecastStore(applicationContext)
        val searched = prefs.searchedPlace
        val (lat, lon) = searched?.let { it.lat to it.lon } ?: currentPosition(prefs) ?: return Result.success()
        val saved = store.load()
        if (saved != null && isNear(saved.place.lat, saved.place.lon, lat, lon) && isFresh(saved.fetchedAt, Instant.now())) {
            return Result.success()
        }
        return try {
            val forecast = WeatherRepository(BuildConfig.AIR_QUALITY_RELAY, PlaceCache(applicationContext))
                .forecastFor(lat, lon, searched?.name)
            // Another place may have been chosen while this one loaded; the app loads that one itself.
            if (prefs.searchedPlace == searched) store.saveIfNewest(forecast)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val worthRetrying = (e as? HttpException)?.isTemporary ?: true
            if (worthRetrying && runAttemptCount < MAX_RETRIES) {
                Result.retry()
            } else {
                // The forecast didn't change, but the hours it covers moved on.
                WidgetRefresh.request(applicationContext)
                Result.failure()
            }
        }
    }

    /**
     * The phone's position, saved for the next run; otherwise the last saved one. The location is only
     * looked up when Android allows it in the background, and only on a run's first try.
     */
    private suspend fun currentPosition(prefs: Prefs): Pair<Double, Double>? {
        val location = DeviceLocation(applicationContext)
        if (runAttemptCount == 0 && location.hasBackgroundPermission()) {
            location.current(DeviceLocation.BACKGROUND_RECENT_MS)?.let { prefs.lastDeviceLocation = it.latitude to it.longitude }
        }
        return prefs.lastDeviceLocation
    }

    private companion object {
        /** How many times a failed run is tried again before waiting for the next scheduled one. */
        const val MAX_RETRIES = 3
    }
}

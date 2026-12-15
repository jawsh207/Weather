package app.forecast.weather.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.forecast.weather.BuildConfig
import kotlinx.coroutines.CancellationException

/**
 * The background refresh. It loads the forecast for the searched place, or for the phone's current
 * location, and saves it with [ForecastStore]. Each run reads the current location again and saves
 * it; if that can't be read in the background (the app doesn't request background location), the
 * last saved position is used. A failed load is retried later rather than reported.
 */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    /** Refreshes the saved forecast once. Succeeds without doing anything when no place is known yet. */
    override suspend fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        val searched = prefs.searchedPlace
        val (lat, lon) = searched?.let { it.lat to it.lon } ?: currentPosition(prefs) ?: return Result.success()
        return try {
            val forecast = WeatherRepository(BuildConfig.AIR_QUALITY_RELAY).forecastFor(lat, lon, searched?.name)
            ForecastStore(applicationContext).save(forecast)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
        }
    }

    /** The phone's position right now, saved for the next run; otherwise the last saved one. */
    private suspend fun currentPosition(prefs: Prefs): Pair<Double, Double>? {
        val here = DeviceLocation(applicationContext).current()
        if (here != null) prefs.lastDeviceLocation = here.latitude to here.longitude
        return prefs.lastDeviceLocation
    }
}

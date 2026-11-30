package app.forecast.weather.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.forecast.weather.BuildConfig
import kotlinx.coroutines.CancellationException

/**
 * The background refresh. It loads the forecast for the searched place, or for the last known
 * phone location, and saves it with [ForecastStore]. It doesn't ask for location itself: the app
 * never requests background location, so it uses the position saved when the app last ran with
 * permission. A failed load is retried later rather than reported.
 */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    /** Refreshes the saved forecast once. Succeeds without doing anything when no place is known yet. */
    override suspend fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        val searched = prefs.searchedPlace
        val (lat, lon) = searched?.let { it.lat to it.lon } ?: prefs.lastDeviceLocation ?: return Result.success()
        return try {
            val forecast = WeatherRepository(BuildConfig.AIRNOW_API_KEY).forecastFor(lat, lon, searched?.name)
            ForecastStore(applicationContext).save(forecast)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
        }
    }
}

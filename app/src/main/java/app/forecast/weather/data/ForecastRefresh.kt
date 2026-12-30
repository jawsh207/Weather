package app.forecast.weather.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.forecast.weather.widget.WidgetRefresh
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/** How long a forecast counts as new, so opening the app or turning the phone doesn't load it again. */
private val FRESH_FOR: Duration = Duration.ofMinutes(15)

/** Whether a forecast loaded at [fetchedAt] is still new enough at [now] to skip loading it again. */
fun isFresh(fetchedAt: Instant, now: Instant): Boolean = Duration.between(fetchedAt, now).let { !it.isNegative && it < FRESH_FOR }

/**
 * Schedules the background refresh of the saved forecast. It runs about once an hour by default;
 * Settings lets the user choose another rate from [OPTIONS]. It only runs when the phone has a
 * network connection. Android may run it later than planned to save battery, and it never runs
 * sooner than every 15 minutes.
 */
object ForecastRefresh {

    /** The refresh intervals offered in Settings, in minutes. */
    val OPTIONS: List<Int> = listOf(30, 60, 120, 180, 360)

    /** The name of the one scheduled refresh, so scheduling again replaces it rather than adding one. */
    private const val NAME = "forecast-refresh"

    /**
     * Schedules the refresh every [minutes] minutes. With [replace] the new rate takes effect now;
     * without it an existing schedule is kept as it is, which is what happens at each app start.
     */
    fun schedule(context: Context, minutes: Int, replace: Boolean) {
        val request = PeriodicWorkRequestBuilder<RefreshWorker>(minutes.toLong(), TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        val policy = if (replace) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, policy, request)
        // A forecast kept for hours, or while offline, still has to move on to the next hour on the widgets.
        WidgetRefresh.scheduleHourly(context)
    }
}

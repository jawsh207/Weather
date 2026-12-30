package app.forecast.weather.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Asks for every home-screen widget to be redrawn from the saved forecast. It runs as background
 * work, so it's safe to call from the refresh, from Settings or from the wallpaper's saves.
 */
object WidgetRefresh {
    private const val WORK_NAME = "widget-refresh"
    private const val HOURLY_NAME = "widget-hourly"

    /** Queues one redraw of all widgets. A new request replaces one that hasn't started yet. */
    fun request(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<WidgetUpdateWorker>().build(),
        )
    }

    /**
     * Redraws the widgets every hour when [on], so the hourly forecast, the day and the sun or moon
     * keep up when the forecast itself refreshes less often than that. It uses no network. Turned off
     * when an hourly refresh, or a faster one, already redraws them.
     */
    fun scheduleHourly(context: Context, on: Boolean) {
        val work = WorkManager.getInstance(context)
        if (on) {
            work.enqueueUniquePeriodicWork(
                HOURLY_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<WidgetUpdateWorker>(1, TimeUnit.HOURS).build(),
            )
        } else {
            work.cancelUniqueWork(HOURLY_NAME)
        }
    }
}

/**
 * Redraws every widget. Widgets already on screen are told to read the saved forecast and the
 * widget settings again; the rest read them when they start.
 *
 * Each widget's copies are found from the system's own list for its receiver, rather than from
 * Glance's saved record of which widget class belongs to which receiver. That record could be
 * left wrong by an earlier build, and then no widget was redrawn.
 */
class WidgetUpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): androidx.work.ListenableWorker.Result {
        val context = applicationContext
        WidgetData.changed()
        val system = AppWidgetManager.getInstance(context)
        val glance = GlanceAppWidgetManager(context)
        widgetReceivers().forEach { (widget, receiver) ->
            system.getAppWidgetIds(ComponentName(context, receiver)).forEach { appWidgetId ->
                // One widget failing to draw shouldn't stop the others.
                runCatching { widget.update(context, glance.getGlanceIdBy(appWidgetId)) }
            }
        }
        runCatching {
            TileService.requestListeningState(context, ComponentName(context, WeatherTileService::class.java))
        }
        return androidx.work.ListenableWorker.Result.success()
    }
}

/** Every widget the app offers with the receiver the manifest declares for it, in picker order. */
fun widgetReceivers(): List<Pair<GlanceAppWidget, Class<out GlanceAppWidgetReceiver>>> = listOf(
    TemperatureWidget() to TemperatureWidgetReceiver::class.java,
    CurrentWidget() to CurrentWidgetReceiver::class.java,
    FiveDayWidget() to FiveDayWidgetReceiver::class.java,
    HourlyWidget() to HourlyWidgetReceiver::class.java,
    RainAndUvWidget() to RainAndUvWidgetReceiver::class.java,
    SunAndMoonWidget() to SunAndMoonWidgetReceiver::class.java,
)

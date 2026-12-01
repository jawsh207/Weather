package app.forecast.weather.widget

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters

/**
 * Asks for every home-screen widget to be redrawn from the saved forecast. It runs as background
 * work, so it's safe to call from the refresh, from Settings or from the wallpaper's saves.
 */
object WidgetRefresh {
    private const val WORK_NAME = "widget-refresh"

    /** Queues one redraw of all widgets. A new request replaces one that hasn't started yet. */
    fun request(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<WidgetUpdateWorker>().build(),
        )
    }
}

/**
 * Redraws every widget. Widgets already on screen are told to read the saved forecast and the
 * widget settings again; the rest read them when they start.
 */
class WidgetUpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): androidx.work.ListenableWorker.Result {
        WidgetData.changed()
        allWidgets().forEach { it.updateAll(applicationContext) }
        TileService.requestListeningState(applicationContext, ComponentName(applicationContext, WeatherTileService::class.java))
        return androidx.work.ListenableWorker.Result.success()
    }
}

/** Every widget the app offers, in the order they appear in the widget picker. */
fun allWidgets(): List<GlanceAppWidget> = listOf(
    TemperatureWidget(),
    CurrentWidget(),
    FiveDayWidget(),
    HourlyWidget(),
    RainAndUvWidget(),
    SunAndMoonWidget(),
)

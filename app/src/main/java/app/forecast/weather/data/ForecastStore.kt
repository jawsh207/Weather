package app.forecast.weather.data

import android.content.Context
import app.forecast.weather.widget.WidgetRefresh
import java.io.File

/**
 * Keeps the last forecast in the app's private storage, so it can be shown straight away when the
 * app opens and read later by the home-screen widgets. The file is written in full each time, by
 * writing a copy and then renaming it, so a reader never sees half a forecast. The forecast is also
 * kept in memory, shared by the app, the wallpaper and every widget, so only the first of them to
 * ask reads the file.
 */
class ForecastStore(context: Context) {
    private val file = File(context.filesDir, "forecast.json")
    private val appContext = context.applicationContext

    /** Saves [forecast], replacing the one kept before. Writes a file: call it from a background dispatcher. */
    fun save(forecast: Forecast) {
        // One at a time: the app and the background refresh can finish together, and both write the same copy.
        synchronized(lock) {
            val copy = File(file.parentFile, "forecast.json.tmp")
            copy.writeText(ForecastJson.encode(forecast))
            if (!copy.renameTo(file)) {
                file.writeText(copy.readText())
                copy.delete()
            }
            latest = forecast
        }
        WidgetRefresh.request(appContext)
    }

    /** The saved forecast, or null when none has been saved or the saved copy can't be read. */
    fun load(): Forecast? = latest ?: synchronized(lock) {
        latest ?: runCatching {
            if (file.exists()) ForecastJson.decode(file.readText()) else null
        }.getOrNull()?.also { latest = it }
    }

    private companion object {
        val lock = Any()

        /** The saved forecast, once it has been read or written since the app started. */
        @Volatile
        var latest: Forecast? = null
    }
}

package app.forecast.weather.data

import android.content.Context
import app.forecast.weather.widget.WidgetRefresh
import java.io.File

/**
 * Keeps the last forecast in the app's private storage, so it can be shown straight away when the
 * app opens and read later by the home-screen widgets. The file is written in full each time, by
 * writing a copy and then renaming it, so a reader never sees half a forecast.
 */
class ForecastStore(context: Context) {
    private val file = File(context.filesDir, "forecast.json")
    private val appContext = context.applicationContext

    /** Saves [forecast], replacing the one kept before. */
    fun save(forecast: Forecast) {
        val copy = File(file.parentFile, "forecast.json.tmp")
        copy.writeText(ForecastJson.encode(forecast))
        if (!copy.renameTo(file)) {
            file.writeText(copy.readText())
            copy.delete()
        }
        WidgetRefresh.request(appContext)
    }

    /** The saved forecast, or null when none has been saved or the saved copy can't be read. */
    fun load(): Forecast? = runCatching {
        if (file.exists()) ForecastJson.decode(file.readText()) else null
    }.getOrNull()
}

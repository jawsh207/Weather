package app.forecast.weather.widget

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.forecast.weather.MainActivity
import app.forecast.weather.R
import app.forecast.weather.data.ForecastStore
import app.forecast.weather.data.Prefs
import app.forecast.weather.data.currentKind
import app.forecast.weather.data.formatTemp
import app.forecast.weather.data.upcoming
import app.forecast.weather.ui.components.monoArtwork

/**
 * The Quick Settings tile. Its icon is the current conditions, and its subtitle shows the
 * feels-like temperature where the system has room for it. A tap opens the app. Before any forecast is saved, the tile is greyed out with a prompt to open the app.
 */
class WeatherTileService : TileService() {
    /** Draws the tile from the saved forecast each time the Quick Settings panel opens or the tile is refreshed. */
    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        val forecast = ForecastStore(this).load()?.upcoming()
        if (forecast == null) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.label = getString(R.string.app_name)
            tile.subtitle = "Open the app"
            tile.icon = Icon.createWithResource(this, R.drawable.weather_cloudy_mono)
        } else {
            val prefs = Prefs(this)
            val current = forecast.current
            tile.state = Tile.STATE_ACTIVE
            tile.label = "${shortCondition(current.condition)} ${formatTemp(prefs.units, current.tempF)}"
            tile.subtitle = "Feels like ${formatTemp(prefs.units, current.feelsLikeF ?: current.tempF)}"
            tile.icon = Icon.createWithResource(this, currentKind(forecast).monoArtwork())
        }
        tile.updateTile()
    }

    /** Opens the app and closes the Quick Settings panel. */
    override fun onClick() {
        val intent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        startActivityAndCollapse(pending)
    }
}

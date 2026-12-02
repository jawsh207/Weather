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
import app.forecast.weather.data.WeatherKind
import app.forecast.weather.data.formatTemp

/**
 * The Quick Settings tile. Its icon is the current conditions, and its subtitle shows the
 * feels-like temperature where the system has room for it. A tap opens the app. Before any forecast is saved, the tile is greyed out with a prompt to open the app.
 */
class WeatherTileService : TileService() {
    /** Draws the tile from the saved forecast each time the Quick Settings panel opens or the tile is refreshed. */
    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        val forecast = ForecastStore(this).load()
        if (forecast == null) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.label = getString(R.string.app_name)
            tile.subtitle = "Open the app"
            tile.icon = Icon.createWithResource(this, R.drawable.weather_cloudy_mono)
        } else {
            val prefs = Prefs(this)
            val current = forecast.current
            tile.state = Tile.STATE_ACTIVE
            tile.label = "${current.condition} ${formatTemp(prefs.units, current.tempF)}"
            tile.subtitle = "Feels like ${formatTemp(prefs.units, current.feelsLikeF ?: current.tempF)}"
            tile.icon = Icon.createWithResource(this, monoArtwork(currentKind(forecast)))
        }
        tile.updateTile()
    }

    /** Opens the app and closes the Quick Settings panel. */
    override fun onClick() {
        val intent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        startActivityAndCollapse(pending)
    }

    /**
     * A white silhouette of the condition. Android tints tile icons itself, so these are plain
     * single-colour vectors, kept small so the app doesn't grow.
     */
    private fun monoArtwork(kind: WeatherKind): Int = when (kind) {
        WeatherKind.Sunny -> R.drawable.weather_sunny_mono
        WeatherKind.ClearNight -> R.drawable.weather_clear_night_mono
        WeatherKind.PartlyCloudy -> R.drawable.weather_partly_cloudy_mono
        WeatherKind.PartlyCloudyNight -> R.drawable.weather_partly_cloudy_night_mono
        WeatherKind.MostlyCloudy -> R.drawable.weather_mostly_cloudy_mono
        WeatherKind.MostlyCloudyNight -> R.drawable.weather_mostly_cloudy_night_mono
        WeatherKind.Cloudy -> R.drawable.weather_cloudy_mono
        WeatherKind.Windy -> R.drawable.weather_windy_mono
        WeatherKind.Fog -> R.drawable.weather_fog_mono
        WeatherKind.Haze -> R.drawable.weather_haze_mono
        WeatherKind.HazeNight -> R.drawable.weather_haze_night_mono
        WeatherKind.Drizzle -> R.drawable.weather_drizzle_mono
        WeatherKind.Rain -> R.drawable.weather_rain_mono
        WeatherKind.Showers -> R.drawable.weather_showers_mono
        WeatherKind.ShowersNight -> R.drawable.weather_showers_night_mono
        WeatherKind.Storm -> R.drawable.weather_storm_mono
        WeatherKind.Snow -> R.drawable.weather_snow_mono
        WeatherKind.SnowShowers -> R.drawable.weather_snow_showers_mono
        WeatherKind.SnowShowersNight -> R.drawable.weather_snow_showers_night_mono
        WeatherKind.Sleet -> R.drawable.weather_sleet_mono
        WeatherKind.FreezingRain -> R.drawable.weather_freezing_rain_mono
        WeatherKind.RainAndSnow -> R.drawable.weather_rain_and_snow_mono
        WeatherKind.Hail -> R.drawable.weather_hail_mono
    }
}

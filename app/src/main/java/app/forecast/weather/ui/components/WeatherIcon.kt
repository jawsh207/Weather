package app.forecast.weather.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import app.forecast.weather.R
import app.forecast.weather.data.WeatherKind

/** The icon for a sky [kind] at [size], drawn from the app's own colour artwork. */
@Composable
fun WeatherIcon(kind: WeatherKind, size: Dp, modifier: Modifier = Modifier) {
    Image(painterResource(kind.colourArtwork()), contentDescription = null, modifier = modifier.size(size))
}

/**
 * The colour artwork for a sky kind, shared by the screens and the widgets. The drawables are made
 * by scripts/weather-icons.py.
 */
fun WeatherKind.colourArtwork(): Int = when (this) {
    WeatherKind.Sunny -> R.drawable.weather_sunny
    WeatherKind.ClearNight -> R.drawable.weather_clear_night
    WeatherKind.PartlyCloudy -> R.drawable.weather_partly_cloudy
    WeatherKind.PartlyCloudyNight -> R.drawable.weather_partly_cloudy_night
    WeatherKind.MostlyCloudy -> R.drawable.weather_mostly_cloudy
    WeatherKind.MostlyCloudyNight -> R.drawable.weather_mostly_cloudy_night
    WeatherKind.Cloudy -> R.drawable.weather_cloudy
    WeatherKind.Windy -> R.drawable.weather_windy
    WeatherKind.Fog -> R.drawable.weather_fog
    WeatherKind.Haze -> R.drawable.weather_haze
    WeatherKind.HazeNight -> R.drawable.weather_haze_night
    WeatherKind.Drizzle -> R.drawable.weather_drizzle
    WeatherKind.Rain -> R.drawable.weather_rain
    WeatherKind.Showers -> R.drawable.weather_showers
    WeatherKind.ShowersNight -> R.drawable.weather_showers_night
    WeatherKind.Storm -> R.drawable.weather_storm
    WeatherKind.Snow -> R.drawable.weather_snow
    WeatherKind.SnowShowers -> R.drawable.weather_snow_showers
    WeatherKind.SnowShowersNight -> R.drawable.weather_snow_showers_night
    WeatherKind.Sleet -> R.drawable.weather_sleet
    WeatherKind.FreezingRain -> R.drawable.weather_freezing_rain
    WeatherKind.RainAndSnow -> R.drawable.weather_rain_and_snow
    WeatherKind.Hail -> R.drawable.weather_hail
}

/**
 * The white, one-colour artwork for a sky kind: for the Quick Settings tile, which Android tints
 * itself, and for widgets set to white icons. Made by scripts/weather-icons.py.
 */
fun WeatherKind.monoArtwork(): Int = when (this) {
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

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

/** The colour artwork for a sky kind, shared by the screens and the widgets. */
fun WeatherKind.colourArtwork(): Int = when (this) {
    WeatherKind.Sunny -> R.drawable.weather_sunny
    WeatherKind.ClearNight -> R.drawable.weather_clear_night
    WeatherKind.PartlyCloudy -> R.drawable.weather_partly_cloudy
    WeatherKind.PartlyCloudyNight -> R.drawable.weather_partly_cloudy_night
    WeatherKind.Cloudy -> R.drawable.weather_cloudy
    WeatherKind.Rain -> R.drawable.weather_rain
    WeatherKind.Storm -> R.drawable.weather_storm
    WeatherKind.Snow -> R.drawable.weather_snow
    WeatherKind.Fog -> R.drawable.weather_fog
}

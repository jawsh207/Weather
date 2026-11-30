package app.forecast.weather.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.forecast.weather.R
import app.forecast.weather.data.WeatherKind

/**
 * Whether weather icons are drawn in colour (the default, in the style of the stock Pixel weather
 * app) or as single-colour icons tinted with the theme. Settings sets it; the forecast screen
 * provides it to every icon below.
 */
val LocalColourIcons = compositionLocalOf { true }

/**
 * The icon for a sky [kind] at [size]. In colour it draws the app's own colour artwork; in
 * monochrome it draws the Material icon tinted with the theme's primary colour.
 */
@Composable
fun WeatherIcon(kind: WeatherKind, size: Dp, modifier: Modifier = Modifier) {
    if (LocalColourIcons.current) {
        Image(painterResource(kind.colourDrawable()), contentDescription = null, modifier = modifier.size(size))
    } else {
        Icon(
            kind.icon(),
            contentDescription = null,
            modifier = modifier.size(size),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

/** The colour drawable for a sky [WeatherKind]. */
private fun WeatherKind.colourDrawable(): Int = when (this) {
    WeatherKind.Sunny -> R.drawable.weather_sunny
    WeatherKind.ClearNight -> R.drawable.weather_clear_night
    WeatherKind.PartlyCloudy -> R.drawable.weather_partly_cloudy
    WeatherKind.Cloudy -> R.drawable.weather_cloudy
    WeatherKind.Rain -> R.drawable.weather_rain
    WeatherKind.Storm -> R.drawable.weather_storm
    WeatherKind.Snow -> R.drawable.weather_snow
    WeatherKind.Fog -> R.drawable.weather_fog
}

package app.forecast.weather.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.forecast.weather.data.WeatherKind

/**
 * A rounded card on surfaceBright, the way the stock weather app groups each block of
 * information. [content] is laid out in a column with the card's inner padding.
 */
@Composable
fun GroupedCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

/** A card's heading: small, medium weight, in the theme colour, as in Calendar and Contacts. */
@Composable
fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

/**
 * One of the square detail cards (UV, air quality, wind and so on): a small title, the value
 * large, and a line of caption under it.
 */
@Composable
fun DetailTile(title: String, value: String, caption: String?, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.height(136.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium)
            if (caption != null) {
                Spacer(Modifier.height(4.dp))
                Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The icon for a [WeatherKind], drawn from the Material rounded set. */
fun WeatherKind.icon(): ImageVector = when (this) {
    WeatherKind.Sunny -> Icons.Rounded.WbSunny
    WeatherKind.ClearNight -> Icons.Rounded.DarkMode
    WeatherKind.PartlyCloudy -> Icons.Rounded.WbCloudy
    WeatherKind.Cloudy -> Icons.Rounded.Cloud
    WeatherKind.Rain -> Icons.Rounded.Grain
    WeatherKind.Storm -> Icons.Rounded.Thunderstorm
    WeatherKind.Snow -> Icons.Rounded.AcUnit
    WeatherKind.Fog -> Icons.Rounded.Air
}

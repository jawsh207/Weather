package app.forecast.weather.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.forecast.weather.data.WeatherKind
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * A rounded card on surfaceBright, the way the stock weather app groups each block of
 * information. [content] is laid out in a column with the card's inner padding.
 */
@Composable
fun GroupedCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).clickable(enabled = onClick != null) { onClick?.invoke() },
        shape = RoundedCornerShape(28.dp),
        color = LocalCardColor.current ?: MaterialTheme.colorScheme.surfaceBright,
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
 * One of the square detail cards (UV, air quality, wind and so on): a small title with an icon
 * badge beside it, the value large, and a line of caption under it.
 */
@Composable
fun DetailTile(
    title: String,
    value: String,
    caption: String?,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.height(136.dp).clip(RoundedCornerShape(28.dp)).clickable(enabled = onClick != null) { onClick?.invoke() },
        shape = RoundedCornerShape(28.dp),
        color = LocalCardColor.current ?: MaterialTheme.colorScheme.surfaceBright,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                DetailBadge(title, icon)
            }
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium)
            if (caption != null) {
                Spacer(Modifier.height(4.dp))
                Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The Material Expressive shapes a detail card's badge can be cut into. */
private val BADGE_SHAPES = listOf(
    MaterialShapes.Cookie9Sided,
    MaterialShapes.Cookie12Sided,
    MaterialShapes.Sunny,
    MaterialShapes.Pill,
    MaterialShapes.Clover4Leaf,
    MaterialShapes.Flower,
    MaterialShapes.Burst,
    MaterialShapes.Gem,
    MaterialShapes.Pentagon,
    MaterialShapes.Oval,
    MaterialShapes.Ghostish,
)

/**
 * The icon badge on a detail card, cut into a shape picked at random. The shape is chosen once
 * per card ([key] is the card's title), so it doesn't change when the screen redraws.
 */
@Composable
private fun DetailBadge(key: String, icon: ImageVector) {
    val polygon = remember(key) { BADGE_SHAPES.random() }
    val shape = polygon.toShape()
    Box(
        Modifier
            .size(36.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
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

/**
 * The fill of the grouped cards and detail tiles. Null means the normal surface colour; the forecast
 * screen sets a see-through colour so the sky shows behind its cards.
 */
val LocalCardColor = compositionLocalOf<Color?> { null }

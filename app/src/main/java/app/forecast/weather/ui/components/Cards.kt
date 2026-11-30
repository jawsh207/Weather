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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.forecast.weather.data.WeatherKind

/**
 * A rounded card on surfaceBright, the way the stock weather app groups each block of
 * information. [content] is laid out in a column with the card's inner padding.
 */
@Composable
fun GroupedCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).clickable(enabled = onClick != null) { onClick?.invoke() },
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
 * One of the detail cards (UV, air quality, wind and so on): a small title with an icon badge
 * beside it, the value large, and a line of caption under it. The card itself is cut into one of
 * the favourite Expressive shapes from Dialtone and Contacts, picked from the title so it stays
 * the same each time the screen redraws.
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
    val shape = FAVORITE_SHAPES[(title.hashCode() and Int.MAX_VALUE) % FAVORITE_SHAPES.size].toShape()
    Surface(
        modifier = modifier.height(136.dp).clip(shape).clickable(enabled = onClick != null) { onClick?.invoke() },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                DetailBadge(icon)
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

/** The favourite shapes from Dialtone and Contacts, in the same order, so the cards match them. */
private val FAVORITE_SHAPES = listOf(
    MaterialShapes.Cookie9Sided,
    MaterialShapes.Cookie7Sided,
    MaterialShapes.Sunny,
    MaterialShapes.Clover4Leaf,
    MaterialShapes.Pentagon,
    MaterialShapes.Arch,
    MaterialShapes.Gem,
    MaterialShapes.Puffy,
)

/** The icon on a detail card, in a plain circle so the card's own shape is the only shape. */
@Composable
private fun DetailBadge(icon: ImageVector) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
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

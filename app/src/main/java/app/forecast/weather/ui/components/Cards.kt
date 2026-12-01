package app.forecast.weather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
 * One of the square detail cards (UV, air quality, wind and so on): an icon badge, the title, the
 * value large, and a line of caption, all centred. The card is cut into one of the favourite
 * Expressive shapes from Dialtone and Contacts, picked from the title so it stays the same each
 * time the screen redraws. Square keeps those shapes from being stretched.
 */
@Composable
fun DetailTile(
    title: String,
    value: String,
    caption: String?,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    fill: Float? = null,
    dial: Float? = null,
    onClick: (() -> Unit)? = null,
) {
    val shape = FAVORITE_SHAPES[(title.hashCode() and Int.MAX_VALUE) % FAVORITE_SHAPES.size].toShape()
    Surface(
        modifier = modifier.aspectRatio(1f).clip(shape).clickable(enabled = onClick != null) { onClick?.invoke() },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        // Square tiles keep the shapes true. Content is centred and inset so it stays inside the curves.
        Box(Modifier.fillMaxSize()) {
        TileGraphic(shape, fill, dial)
        Column(
            Modifier.fillMaxSize().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            DetailBadge(icon)
            Spacer(Modifier.height(4.dp))
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium), textAlign = TextAlign.Center)
            if (caption != null) {
                Text(
                    caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
        }
        }
    }
}

/**
 * The level and dial drawn behind a detail card's text. [fill] rises from the bottom inside the
 * card's own [shape], with a soft wavy top like a liquid level. [dial] runs round the same shape
 * as a stroke, filling clockwise from where the outline starts. Either is skipped when null.
 */
@Composable
private fun TileGraphic(shape: Shape, fill: Float?, dial: Float?) {
    val fillColor = MaterialTheme.colorScheme.secondaryContainer
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val progress = MaterialTheme.colorScheme.tertiary
    Canvas(Modifier.fillMaxSize()) {
        if (fill != null) {
            val card = shape.createOutline(size, layoutDirection, this)
            if (card is Outline.Generic) {
                val top = size.height * (1f - fill)
                val wave = size.width / 3f
                val bump = 6.dp.toPx()
                val level = Path().apply {
                    moveTo(0f, size.height)
                    lineTo(0f, top)
                    var x = 0f
                    while (x < size.width) {
                        quadraticTo(x + wave / 2f, top - bump, x + wave, top)
                        x += wave
                    }
                    lineTo(size.width, size.height)
                    close()
                }
                clipPath(card.path) { drawPath(level, fillColor) }
            }
        }
        if (dial != null) {
            val stroke = 8.dp.toPx()
            val inset = 16.dp.toPx() + stroke / 2f
            val inner = Size(size.width - inset * 2f, size.height - inset * 2f)
            val outline = shape.createOutline(inner, layoutDirection, this)
            if (outline is Outline.Generic) {
                val style = Stroke(width = stroke, cap = StrokeCap.Round)
                translate(inset, inset) {
                    drawPath(outline.path, track, style = style)
                    val measure = PathMeasure()
                    measure.setPath(outline.path, true)
                    val partial = Path()
                    measure.getSegment(0f, measure.length * dial, partial, true)
                    drawPath(partial, progress, style = style)
                }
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

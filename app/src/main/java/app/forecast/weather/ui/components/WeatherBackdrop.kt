package app.forecast.weather.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import app.forecast.weather.data.Astronomy
import app.forecast.weather.data.Backdrop
import app.forecast.weather.data.Body
import app.forecast.weather.data.Motif
import app.forecast.weather.data.SKY_SCRIM
import java.time.Instant
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * The animated sky behind the forecast: a gradient in the sky's colours with its motif drawn over
 * it. Clouds, stars and the sun move slowly over a minute; rain, snow and fog use the same minute
 * but at their own pace. Every motion loops back to where it started, so it never jumps. A dark
 * scrim keeps the text readable on the lighter skies. [backdrop] comes from backdropFor().
 */
@Composable
fun WeatherBackdrop(backdrop: Backdrop, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "sky")
    val slow by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(60_000, easing = LinearEasing)),
        label = "slow",
    )
    val fast by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3_000, easing = LinearEasing)),
        label = "fast",
    )
    val seeds = remember { SkySeeds() }
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(Color(backdrop.top), Color(backdrop.bottom))))
        when (backdrop.body) {
            Body.Sun -> drawSun(slow)
            Body.Moon -> drawMoon()
            Body.None -> Unit
        }
        when (backdrop.motif) {
            Motif.Sun -> drawSun(slow)
            Motif.Stars -> drawStars(seeds.stars, slow)
            Motif.Clouds -> drawClouds(seeds.clouds, slow)
            Motif.FewClouds -> drawClouds(seeds.clouds.take(3), slow)
            Motif.Rain -> drawRain(seeds.drops, fast)
            Motif.Storm -> {
                drawRain(seeds.drops, fast)
                drawFlash(slow)
            }
            Motif.Snow -> drawSnow(seeds.flakes, slow)
            Motif.Fog -> drawFog(seeds.bands, slow)
        }
        drawRect(Color.Black.copy(alpha = SKY_SCRIM))
    }
}

/** Fixed random positions for the motifs, so the sky looks the same each time it's drawn. */
private class SkySeeds {
    private val random = Random(20261130)
    private fun points(count: Int) = List(count) { floatArrayOf(random.nextFloat(), random.nextFloat(), random.nextFloat()) }
    val stars = points(70)
    val clouds = points(9)
    val drops = points(90)
    val flakes = points(60)
    val bands = points(5)
}

private val TWO_PI = (2 * PI).toFloat()

/** A soft sun that breathes in and out over a minute, high on the right. */
private fun DrawScope.drawSun(phase: Float) {
    val pulse = 1f + 0.04f * sin(phase * TWO_PI)
    val centre = Offset(size.width * BODY_X, size.height * BODY_Y)
    val radius = size.width * 0.55f * pulse
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFF1B0L), Color(0x00FFF1B0L)),
            center = centre,
            radius = radius,
        ),
        radius = radius,
        center = centre,
    )
}

/** A pale moon with a soft halo, high on the right where the sun sits by day. */
private fun DrawScope.drawMoon() {
    val centre = Offset(size.width * BODY_X, size.height * BODY_Y)
    val radius = size.width * 0.09f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0x66EFF3FFL), Color(0x00EFF3FFL)),
            center = centre,
            radius = radius * 3f,
        ),
        radius = radius * 3f,
        center = centre,
    )
    drawMoonPhase(centre, radius, Astronomy.moon(Instant.now()).age)
}

/**
 * The moon's lit part: a faint disc for the whole moon, with the lit side drawn over it. The
 * edge between light and dark is a half-ellipse whose width follows the phase, so the shape
 * stays a simple outline instead of a full crescent drawing.
 */
private fun DrawScope.drawMoonPhase(centre: Offset, radius: Float, age: Double) {
    drawCircle(Color(0x2EEFF3FFL), radius = radius, center = centre)
    val c = cos(2 * PI * age).toFloat()
    val side = if (age < 0.5) 1f else -1f
    val edge = radius * abs(c)
    val path = Path().apply {
        moveTo(centre.x, centre.y - radius)
        arcTo(Rect(centre.x - radius, centre.y - radius, centre.x + radius, centre.y + radius), -90f, 180f * side, false)
        arcTo(
            Rect(centre.x - edge, centre.y - radius, centre.x + edge, centre.y + radius),
            90f,
            if (c >= 0f) -180f * side else 180f * side,
            false,
        )
        close()
    }
    drawPath(path, Color(0xFFEFF3FFL))
    // A few faint craters, kept to the lit part so the dark side stays plain.
    clipPath(path) {
        MOON_CRATERS.forEach { (x, y, k) ->
            drawCircle(Color(0x3394A0B8L), radius = radius * k, center = centre + Offset(x * radius, y * radius))
        }
    }
}

/**
 * Where the sun and moon sit, as fractions of the screen's width and height: low enough to clear the
 * search bar and left enough to clear the refresh button. The wallpaper uses the same position.
 */
private const val BODY_X = 0.75f

/** See [BODY_X]. */
private const val BODY_Y = 0.2f

/** Crater positions and sizes on the moon, as fractions of its radius from the centre. */
private val MOON_CRATERS = listOf(Triple(-0.35f, -0.2f, 0.22f), Triple(0.12f, 0.28f, 0.16f), Triple(0.3f, -0.38f, 0.1f))

/** Stars in the upper part of the sky, each twinkling at its own speed. */
private fun DrawScope.drawStars(stars: List<FloatArray>, phase: Float) {
    stars.forEach { s ->
        val cycles = 1 + (s[2] * 2).toInt()
        val twinkle = 0.5f + 0.5f * sin(phase * cycles * TWO_PI + s[2] * TWO_PI)
        drawCircle(
            color = Color.White.copy(alpha = 0.35f + 0.6f * twinkle),
            radius = 1.dp.toPx() * (0.8f + s[2]),
            center = Offset(s[0] * size.width, s[1] * size.height * 0.6f),
        )
    }
}

/** Soft white clouds drifting slowly from left to right and wrapping round. */
private fun DrawScope.drawClouds(clouds: List<FloatArray>, phase: Float) {
    clouds.forEach { c ->
        val x = ((c[0] + phase) % 1f) * (size.width + 240.dp.toPx()) - 120.dp.toPx()
        val y = c[1] * size.height * 0.55f
        val w = 150.dp.toPx() + c[2] * 120.dp.toPx()
        drawCloudShape(x, y, w)
    }
}

/**
 * One cloud: three rounded bumps of different sizes on a flat, rounded base, about [width] wide.
 * Drawn at a fixed shape so it reads as a cloud rather than a blob.
 */
private fun DrawScope.drawCloudShape(left: Float, top: Float, width: Float) {
    val h = width * 0.42f
    val colour = Color.White.copy(alpha = 0.22f)
    drawRoundRect(
        colour,
        topLeft = Offset(left, top + h * 0.45f),
        size = Size(width, h * 0.55f),
        cornerRadius = CornerRadius(h * 0.275f),
    )
    listOf(Triple(0.26f, 0.52f, 0.36f), Triple(0.5f, 0.36f, 0.5f), Triple(0.76f, 0.56f, 0.32f)).forEach { (cx, cy, r) ->
        drawCircle(colour, radius = h * r, center = Offset(left + width * cx, top + h * cy))
    }
}

/** Falling streaks of rain. Some fall one screen in three seconds, others twice as fast. */
private fun DrawScope.drawRain(drops: List<FloatArray>, phase: Float) {
    drops.forEach { d ->
        val cycles = if (d[2] < 0.5f) 1f else 2f
        val y = ((d[1] + phase * cycles) % 1f) * size.height
        val x = d[0] * size.width
        drawLine(
            color = Color(0xFFCFE6FFL).copy(alpha = 0.5f),
            start = Offset(x, y),
            end = Offset(x - 6.dp.toPx(), y + 16.dp.toPx()),
            strokeWidth = 1.5f.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/** A brief lightning flash, six times a minute. */
private fun DrawScope.drawFlash(phase: Float) {
    if ((phase * 6f) % 1f < 0.04f) drawRect(Color.White.copy(alpha = 0.25f))
}

/** Snow drifting down and swaying gently from side to side. */
private fun DrawScope.drawSnow(flakes: List<FloatArray>, phase: Float) {
    flakes.forEach { f ->
        val y = ((f[1] + phase * 6f) % 1f) * size.height
        val sway = sin(phase * 2f * TWO_PI + f[2] * TWO_PI) * 12.dp.toPx()
        val x = f[0] * size.width + sway
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = (1.5f + f[2] * 2.5f).dp.toPx(),
            center = Offset(x, y),
        )
    }
}

/** Soft bands of mist drifting across the sky. */
private fun DrawScope.drawFog(bands: List<FloatArray>, phase: Float) {
    val band = size.width * 0.8f
    bands.forEach { b ->
        val y = (0.15f + b[1] * 0.7f) * size.height
        val x = ((b[0] + phase) % 1f) * (size.width + band) - band
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.Transparent),
                startX = x,
                endX = x + band,
            ),
            topLeft = Offset(x, y),
            size = Size(band, 60.dp.toPx()),
        )
    }
}

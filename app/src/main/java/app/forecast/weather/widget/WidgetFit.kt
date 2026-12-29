package app.forecast.weather.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Paint
import android.graphics.Typeface
import android.util.TypedValue
import kotlin.math.ceil
import kotlin.math.floor

/** The smallest text the widgets shrink to, in sp. Below this it can't be read, so it's cut off instead. */
const val SMALLEST_TEXT = 8

/** Room left at the end of each line, in dp, so its last character isn't clipped by rounding. */
private const val LINE_END_ROOM = 2f

/** How much smaller all the text gets on each try while looking for a size that fits the height. */
private const val SHRINK_STEP = 0.02f

/**
 * Measures widget text in dp as the phone will draw it. An interface, so the sizing below can be
 * tested without a phone.
 */
interface TextRuler {
    /** The width in dp of [text] on one line at [size] sp. */
    fun width(text: String, size: Int, bold: Boolean): Float

    /** The height in dp that one line of text at [size] sp takes up. */
    fun height(size: Int, bold: Boolean): Float
}

/**
 * Text that shares one size and is drawn on single lines. [texts] can sit side by side (the
 * temperatures of five days) or one under the other (sunrise and sunset); [rows] is how many lines
 * they stack to. [size] is the size in sp to use when everything fits.
 */
data class TextGroup(val texts: List<String>, val size: Int, val bold: Boolean = false, val rows: Int = 1) {
    constructor(text: String, size: Int, bold: Boolean = false) : this(listOf(text), size, bold)
}

/**
 * The size in sp for each of [groups], stacked in a space [width] by [height] dp. A group too wide
 * for the space shrinks on its own, so a long condition doesn't make the other lines small. If the
 * stack is then too tall, all the text shrinks together. Text never grows past the size it asks for.
 */
fun fitText(groups: List<TextGroup>, width: Float, height: Float, ruler: TextRuler): List<Int> {
    val sizes = groups.map { group ->
        (group.size downTo SMALLEST_TEXT).firstOrNull { size ->
            group.texts.all { ruler.width(it, size, group.bold) + LINE_END_ROOM <= width }
        } ?: SMALLEST_TEXT
    }
    var scale = 1f
    var fitted = sizes
    while (stackHeight(groups, fitted, ruler) > height && fitted.any { it > SMALLEST_TEXT }) {
        scale -= SHRINK_STEP
        fitted = sizes.map { (it * scale).toInt().coerceAtLeast(SMALLEST_TEXT) }
    }
    return fitted
}

/** The height in dp of [groups] stacked at [sizes]. */
fun stackHeight(groups: List<TextGroup>, sizes: List<Int>, ruler: TextRuler): Float =
    groups.zip(sizes).sumOf { (group, size) -> (ruler.height(size, group.bold) * group.rows).toDouble() }.toFloat()

/**
 * The air quality [category] in words short enough for a small widget. Only the longest name is
 * changed: "Unhealthy for sensitive groups" would have to shrink too far to read.
 */
fun shortAirCategory(category: String): String =
    if (category.equals("Unhealthy for sensitive groups", ignoreCase = true)) "Unhealthy for some" else category

/**
 * The weather service's [condition] in fewer words, such as "Light Rain, Fog" for "Light Rain and
 * Fog/Mist". The widgets and the Quick Settings tile always use it, whether or not the full wording
 * would fit, so every phone reads the same. Rain is dropped beside a thunderstorm, which implies it,
 * unless it's heavy or freezing. "Light" is dropped from freezing rain, because any of it is a hazard.
 * Wording that no rule covers is kept as it is.
 */
fun shortCondition(condition: String): String = CONDITION_RULES.fold(condition.trim()) { words, (pattern, short) ->
    words.replace(pattern, short)
}

/** The rules behind [shortCondition], applied in order. Joining words turn into commas first, so the rest only look for commas. */
private val CONDITION_RULES: List<Pair<Regex, String>> = listOf(
    "\\s+and\\s+|\\s*,\\s*" to ", ",
    "\\bFog/Mist\\b" to "Fog",
    "\\bThunderstorms? in (?:the )?Vicinity\\b" to "Storms Nearby",
    "\\bThunderstorms?,? (?:Light )?Rain\\b" to "Thunderstorms",
    "\\bLight Freezing Rain\\b" to "Freezing Rain",
    // The service can run a storm and what falls with it together, as in "Thunderstorm Heavy Rain".
    "\\b(Thunderstorms?|Storms Nearby) (?=\\w)(?!in\\b)" to "$1, ",
).map { (pattern, short) -> Regex(pattern, RegexOption.IGNORE_CASE) to short }

/**
 * Measures with the phone's own font, and follows its font size and bold text settings, which the
 * launcher applies when it draws the widget.
 */
class PhoneRuler(context: Context) : TextRuler {
    private val metrics = context.resources.displayMetrics
    private val extraWeight = context.resources.configuration.fontWeightAdjustment
        .takeIf { it != Configuration.FONT_WEIGHT_ADJUSTMENT_UNDEFINED } ?: 0

    private fun paint(size: Int, bold: Boolean) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size.toFloat(), metrics)
        val weight = (if (bold) 700 else 400) + extraWeight
        typeface = Typeface.create(Typeface.DEFAULT, weight.coerceIn(1, 1000), false)
    }

    override fun width(text: String, size: Int, bold: Boolean): Float =
        paint(size, bold).measureText(text) / metrics.density

    /** Uses the font's full top to bottom, because a text view keeps that padding around its lines. */
    override fun height(size: Int, bold: Boolean): Float {
        val font = paint(size, bold).fontMetrics
        return (ceil(font.bottom) - floor(font.top)) / metrics.density
    }
}

package app.forecast.weather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * A line chart with a labelled scale, so its numbers can be read off it. The left edge shows the
 * highest and lowest values on the scale, and the bottom names some of the points (an empty label
 * names none). The dot marks the latest reading. [values] may contain nulls, which are skipped along
 * the line. With [fromZero] the scale starts at zero, which suits amounts such as visibility; without
 * it the scale fits the readings, which suits values that barely change, such as pressure. [axisLabel]
 * writes a value in the page's units.
 */
@Composable
fun TrendChart(
    values: List<Float?>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    emptyText: String = "No forecast for these hours.",
    fromZero: Boolean = true,
    axisLabel: (Float) -> String = { it.toInt().toString() },
) {
    val known = values.filterNotNull()
    if (known.size < 2) {
        Text(emptyText, style = MaterialTheme.typography.bodyMedium)
        return
    }
    val highest = if (fromZero) known.max().coerceAtLeast(0.001f) else known.max()
    val lowest = if (fromZero) 0f else known.min()
    // A little room above and below the readings, so the line doesn't touch the rules.
    val pad = when {
        fromZero -> 0f
        highest - lowest < 0.000001f -> 0.5f
        else -> (highest - lowest) * 0.15f
    }
    val drawLow = lowest - pad
    val drawHigh = highest + pad
    val span = (drawHigh - drawLow).coerceAtLeast(0.001f)
    val colours = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = colours.onSurfaceVariant)
    val lastIndex = values.indexOfLast { it != null }
    Canvas(modifier.fillMaxWidth().height(200.dp)) {
        val highLabel = measurer.measure(axisLabel(highest), labelStyle)
        val lowLabel = measurer.measure(axisLabel(lowest), labelStyle)
        val gutter = max(highLabel.size.width, lowLabel.size.width) + 10.dp.toPx()
        val footer = 28.dp.toPx()
        val chartWidth = size.width - gutter
        val chartHeight = size.height - footer
        val step = chartWidth / (values.size - 1).coerceAtLeast(1)
        fun xAt(i: Int) = gutter + i * step
        fun yAt(v: Float) = chartHeight - ((v - drawLow) / span) * chartHeight

        // The scale: a rule and a label at the highest and lowest values.
        val rule = 1.dp.toPx()
        val highY = yAt(highest)
        val lowY = yAt(lowest)
        drawLine(colours.outlineVariant, Offset(gutter, highY), Offset(size.width, highY), strokeWidth = rule)
        drawLine(colours.outlineVariant, Offset(gutter, lowY), Offset(size.width, lowY), strokeWidth = rule)
        val gap = 6.dp.toPx()
        drawText(
            highLabel,
            topLeft = Offset(gutter - highLabel.size.width - gap, (highY - highLabel.size.height / 2f).coerceAtLeast(0f)),
        )
        drawText(
            lowLabel,
            topLeft = Offset(
                gutter - lowLabel.size.width - gap,
                (lowY - lowLabel.size.height / 2f).coerceIn(0f, chartHeight - lowLabel.size.height),
            ),
        )

        val points = values.mapIndexedNotNull { i, v -> v?.let { Offset(xAt(i), yAt(it)) } }
        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val fill = Path().apply {
            moveTo(points.first().x, chartHeight)
            points.forEach { lineTo(it.x, it.y) }
            lineTo(points.last().x, chartHeight)
            close()
        }
        drawPath(fill, colours.primary.copy(alpha = 0.18f))
        drawPath(line, colours.primary, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        values.getOrNull(lastIndex)?.let { v ->
            drawCircle(colours.primary, radius = 5.dp.toPx(), center = Offset(xAt(lastIndex), yAt(v)))
        }

        // Point names along the bottom, kept inside the chart's edges.
        labels.take(values.size).forEachIndexed { i, text ->
            if (text.isEmpty()) return@forEachIndexed
            val label = measurer.measure(text, labelStyle)
            val left = (xAt(i) - label.size.width / 2f)
                .coerceIn(gutter, max(gutter, size.width - label.size.width))
            drawText(label, topLeft = Offset(left, chartHeight + 6.dp.toPx()))
        }
    }
}

/** One row of a scale table: a name on the left and its range on the right. */
@Composable
fun ScaleRow(name: String, range: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(range, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

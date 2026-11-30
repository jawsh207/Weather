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
 * top value and zero, and the bottom names some of the points (an empty label names none). The
 * dot marks the latest reading. [values] may contain nulls, which are skipped along the line.
 * [axisLabel] writes a value in the page's units, for the scale.
 */
@Composable
fun TrendChart(
    values: List<Float?>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    emptyText: String = "No forecast for these hours.",
    axisLabel: (Float) -> String = { it.toInt().toString() },
) {
    val known = values.filterNotNull()
    if (known.size < 2) {
        Text(emptyText, style = MaterialTheme.typography.bodyMedium)
        return
    }
    val top = known.max().coerceAtLeast(0.001f)
    val colours = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = colours.onSurfaceVariant)
    val lastIndex = values.indexOfLast { it != null }
    Canvas(modifier.fillMaxWidth().height(200.dp)) {
        val topLabel = measurer.measure(axisLabel(top), labelStyle)
        val zeroLabel = measurer.measure(axisLabel(0f), labelStyle)
        val gutter = max(topLabel.size.width, zeroLabel.size.width) + 10.dp.toPx()
        val footer = 28.dp.toPx()
        val chartWidth = size.width - gutter
        val chartHeight = size.height - footer
        val step = chartWidth / (values.size - 1).coerceAtLeast(1)
        fun xAt(i: Int) = gutter + i * step
        fun yAt(v: Float) = chartHeight - (v / top) * chartHeight

        // The scale: a rule and a label at the top value and at zero.
        val rule = 1.dp.toPx()
        drawLine(colours.outlineVariant, Offset(gutter, 0f), Offset(size.width, 0f), strokeWidth = rule)
        drawLine(colours.outlineVariant, Offset(gutter, chartHeight), Offset(size.width, chartHeight), strokeWidth = rule)
        drawText(topLabel, topLeft = Offset(gutter - topLabel.size.width - 6.dp.toPx(), 0f))
        drawText(zeroLabel, topLeft = Offset(gutter - zeroLabel.size.width - 6.dp.toPx(), chartHeight - zeroLabel.size.height))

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

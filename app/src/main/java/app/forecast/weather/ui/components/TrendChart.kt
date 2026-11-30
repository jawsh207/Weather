package app.forecast.weather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A simple line chart with a soft fill under it, for a run of values such as the next 24 hours.
 * [values] may contain nulls, which leave a gap. [labels] sits under the chart, one per value;
 * empty labels are left blank so only some hours are named.
 */
@Composable
fun TrendChart(values: List<Float?>, labels: List<String>, modifier: Modifier = Modifier, emptyText: String = "No forecast for these hours.") {
    val known = values.filterNotNull()
    if (known.size < 2) {
        Text(emptyText, style = MaterialTheme.typography.bodyMedium)
        return
    }
    val top = (known.maxOrNull() ?: 1f).coerceAtLeast(1f) * 1.15f
    val color = MaterialTheme.colorScheme.primary
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val stepX = size.width / (values.size - 1).coerceAtLeast(1)
            val points = values.mapIndexedNotNull { i, v ->
                v?.let { Offset(i * stepX, size.height - (it / top) * size.height) }
            }
            val line = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            val fill = Path().apply {
                moveTo(points.first().x, size.height)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, size.height)
                close()
            }
            drawPath(fill, color.copy(alpha = 0.18f))
            drawPath(line, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { label ->
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f),
                )
            }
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

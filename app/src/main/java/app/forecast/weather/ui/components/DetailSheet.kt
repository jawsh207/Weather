package app.forecast.weather.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * What a detail sheet shows when a card is tapped: a [title], an optional [body] explaining the
 * number, and labelled [lines] such as "Sunrise" and "6:52 AM".
 */
data class Detail(val title: String, val lines: List<Pair<String, String>> = emptyList(), val body: String? = null)

/** The bottom sheet that shows a [Detail]. Dragging it down or tapping outside it calls [onDismiss]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailSheet(detail: Detail, onDismiss: () -> Unit) {
    // Opens all the way, so nothing is hidden below the fold; content taller than the screen scrolls.
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        // Scrolls, since a day's full forecast wording can be longer than the sheet.
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp)) {
            Text(detail.title, style = MaterialTheme.typography.headlineSmall)
            detail.body?.let { body ->
                Spacer(Modifier.height(8.dp))
                Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (detail.lines.isNotEmpty()) Spacer(Modifier.height(16.dp))
            detail.lines.forEach { (label, value) ->
                // The label keeps its width and the value wraps beside it, right-aligned, so a long
                // value such as a night's full wording can't squeeze the label into one letter a line.
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, softWrap = false)
                    Text(
                        value,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f).padding(start = 16.dp),
                    )
                }
            }
        }
    }
}

package app.forecast.weather.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import app.forecast.weather.data.Place
import app.forecast.weather.ui.components.GroupedCard
import app.forecast.weather.ui.components.StatusBarIcons

/**
 * The search screen: a text box for a street address, and the places the Census geocoder matches.
 * Tapping a match makes it the place the forecast follows. [onSearch] runs the search when the
 * keyboard's search key is pressed; [onPick] gets the chosen place; [onBack] closes the screen.
 */
@Composable
fun SearchScreen(
    state: SearchState,
    onSearch: (String) -> Unit,
    onPick: (Place) -> Unit,
    onBack: () -> Unit,
) {
    StatusBarIcons()
    var query by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = CircleShape,
                placeholder = { Text("Street address in the US") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
            )
        }
        Spacer(Modifier.height(12.dp))
        when (state) {
            SearchState.Idle -> Hint("Type a street address in the United States, then press search on the keyboard.")
            SearchState.Searching -> CircularProgressIndicator(Modifier.padding(16.dp))
            is SearchState.Failed -> Hint(state.message)
            is SearchState.Results -> if (state.places.isEmpty()) {
                Hint("No matches. Try the full street address, with the city and state.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.places) { place -> PlaceRow(place, onPick) }
                }
            }
        }
    }
}

/** One search match: its name and a pin, in a card that picks the place when tapped. */
@Composable
private fun PlaceRow(place: Place, onPick: (Place) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onPick(place) },
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.LocationOn, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(place.name, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** A short line of guidance or an explanation, centred under the search box. */
@Composable
private fun Hint(text: String) {
    GroupedCard {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

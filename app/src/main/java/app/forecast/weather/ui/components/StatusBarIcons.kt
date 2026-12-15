package app.forecast.weather.ui.components

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Sets the clock and icons in the status bar to [dark] or light, so they can be read against what
 * is behind them. Left out, they follow the phone's theme: dark icons on the light theme's page.
 * All the screens share one window, which keeps the last colour it was given, so every screen has
 * to call this; otherwise it inherits the colour the forecast's sky needed.
 */
@Composable
fun StatusBarIcons(dark: Boolean = !isSystemInDarkTheme()) {
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = dark
    }
}

package app.forecast.weather.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Finds where the phone is, without Google Play services. A position the phone already has is used
 * when it's recent, since a new fix costs battery. Otherwise it asks the network and then GPS for a
 * fresh one, each with its own time limit so a stalled network lookup still leaves GPS its turn. If
 * neither answers it uses the last known position. Needs the location permission; without it, [current] returns null.
 */
class DeviceLocation(private val context: Context) {

    /**
     * The phone's current position, or null when location is off or no provider has any fix. A known
     * position no older than [maxAgeMs] counts as current.
     */
    @SuppressLint("MissingPermission")
    suspend fun current(maxAgeMs: Long = RECENT_MS): Location? {
        if (!hasPermission()) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val known = manager.getProviders(true).mapNotNull { manager.getLastKnownLocation(it) }
            .maxByOrNull { it.elapsedRealtimeNanos }
        if (known != null && known.elapsedRealtimeAgeMillis <= maxAgeMs) return known
        return fresh(manager, LocationManager.NETWORK_PROVIDER, NETWORK_TIMEOUT_MS)
            ?: fresh(manager, LocationManager.GPS_PROVIDER, GPS_TIMEOUT_MS)
            ?: known
    }

    /** A new fix from [provider], or null when it's off or takes longer than [timeoutMs]. */
    private suspend fun fresh(manager: LocationManager, provider: String, timeoutMs: Long): Location? =
        if (!manager.isProviderEnabled(provider)) null
        else withTimeoutOrNull(timeoutMs) { fresh(manager, provider) }

    /**
     * Asks one provider for a new fix. The callback arrives on the main thread; the coroutine
     * is cancelled with the caller, which also cancels the request.
     */
    @SuppressLint("MissingPermission")
    private suspend fun fresh(manager: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            manager.getCurrentLocation(provider, signal, context.mainExecutor) { location ->
                if (cont.isActive) cont.resume(location)
            }
        }

    /** True when either location permission has been granted. */
    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    /**
     * True when the app may read the position while it's in the background (Android's "Allow all
     * the time"). The background refresh uses it; without it the last saved location is used.
     */
    fun hasBackgroundPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    companion object {
        /** How old a known position can be while the app is open: two minutes. */
        const val RECENT_MS = 2 * 60_000L

        /** How old a known position can be for the background refresh: 20 minutes. */
        const val BACKGROUND_RECENT_MS = 20 * 60_000L

        /** How long to wait for the network's fix before trying GPS. */
        private const val NETWORK_TIMEOUT_MS = 8_000L

        /** How long to wait for GPS before using the last known position. */
        private const val GPS_TIMEOUT_MS = 15_000L
    }
}

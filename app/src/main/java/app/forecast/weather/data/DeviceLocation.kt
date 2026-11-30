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
 * Finds where the phone is, without Google Play services. It asks the network and then GPS for a
 * fresh fix, giving up after [FIX_TIMEOUT_MS]; if no fresh fix arrives in time it uses the last
 * known position. Needs the location permission; without it, [current] returns null.
 */
class DeviceLocation(private val context: Context) {

    /** The phone's current position, or null when location is off or no provider has any fix. */
    @SuppressLint("MissingPermission")
    suspend fun current(): Location? {
        if (!hasPermission()) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { manager.isProviderEnabled(it) }
        val fresh = withTimeoutOrNull(FIX_TIMEOUT_MS) {
            providers.firstNotNullOfOrNull { fresh(manager, it) }
        }
        return fresh ?: providers.firstNotNullOfOrNull { manager.getLastKnownLocation(it) }
    }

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

    private companion object {
        /** How long to wait for a fresh fix before using the last known position. */
        const val FIX_TIMEOUT_MS = 20_000L
    }
}

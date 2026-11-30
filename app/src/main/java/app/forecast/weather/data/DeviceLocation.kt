package app.forecast.weather.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Finds where the phone is, without Google Play services. It tries the last known position
 * first, since that's instant, then asks the network and then GPS for a fresh one. Needs the
 * location permission; without it, [current] returns null.
 */
class DeviceLocation(private val context: Context) {

    /** The phone's position, or null when location is off or no provider has a fix. */
    @SuppressLint("MissingPermission")
    suspend fun current(): Location? {
        if (!hasPermission()) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { manager.isProviderEnabled(it) }
        providers.forEach { provider ->
            manager.getLastKnownLocation(provider)?.let { return it }
        }
        providers.forEach { provider ->
            fresh(manager, provider)?.let { return it }
        }
        return null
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
}

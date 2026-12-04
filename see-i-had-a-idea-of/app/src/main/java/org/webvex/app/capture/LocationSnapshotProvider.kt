package org.webvex.app.capture

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.webvex.app.capability.PermissionGate
import org.webvex.app.security.RedactingLogger
import kotlin.coroutines.resume

data class LocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?
)

/**
 * Permission-gated location lookup using platform [LocationManager] (no Google Play Services dependency).
 */
class LocationSnapshotProvider(private val context: Context) {

    @SuppressLint("MissingPermission")
    suspend fun getBestAvailableSnapshot(): LocationSnapshot? {
        if (!PermissionGate.hasLocationPermission(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null

        val lastKnown = getFreshestLastKnown(manager)
        if (lastKnown != null && isRecentEnough(lastKnown)) {
            return lastKnown.toSnapshot()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val fresh = withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
                requestCurrentLocationApi30(manager)
            }
            if (fresh != null) return fresh.toSnapshot()
        }

        return lastKnown?.toSnapshot()
    }

    @SuppressLint("MissingPermission")
    private fun getFreshestLastKnown(manager: LocationManager): Location? {
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            val loc = try {
                manager.getLastKnownLocation(provider)
            } catch (_: Exception) {
                null
            }
            if (loc != null && (best == null || loc.time > best.time)) {
                best = loc
            }
        }
        return best
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestCurrentLocationApi30(manager: LocationManager): Location? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val provider = when {
            PermissionGate.hasFineLocationPermission(context) &&
                manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> return null
        }

        return suspendCancellableCoroutine { cont ->
            try {
                manager.getCurrentLocation(
                    provider,
                    null,
                    ContextCompat.getMainExecutor(context)
                ) { location ->
                    if (cont.isActive) cont.resume(location)
                }
            } catch (ex: Exception) {
                RedactingLogger.w("LocationSnapshotProvider", "Current location lookup failed")
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private fun isRecentEnough(location: Location): Boolean {
        val ageMs = System.currentTimeMillis() - location.time
        return ageMs in 0..MAX_STALE_MS
    }

    private fun Location.toSnapshot(): LocationSnapshot =
        LocationSnapshot(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = if (hasAccuracy()) accuracy else null
        )

    companion object {
        private const val LOCATION_TIMEOUT_MS = 2_500L
        private const val MAX_STALE_MS = 5 * 60 * 1000L
    }
}

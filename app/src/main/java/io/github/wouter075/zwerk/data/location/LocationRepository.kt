package io.github.wouter075.zwerk.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import io.github.wouter075.zwerk.domain.GeoPoint
import io.github.wouter075.zwerk.domain.UserLocation
import android.os.CancellationSignal
import kotlin.coroutines.resume

/**
 * Locatie via de Android [LocationManager] (geen Google Play Services).
 * Zonder toestemming of fix wordt De Bilt gebruikt.
 */
class LocationRepository(
    private val context: Context,
    /** Wordt aangeroepen bij elke echte locatiebepaling (bijv. om hem op te slaan voor de widget). */
    private val onFix: suspend (GeoPoint) -> Unit = {},
) {

    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val _location = MutableStateFlow(UserLocation.FALLBACK)
    val location: StateFlow<UserLocation> = _location.asStateFlow()

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /** Werk de locatie bij. Geeft de (mogelijk ongewijzigde) locatie terug. */
    suspend fun refresh(): UserLocation {
        val fix = if (hasPermission()) currentFix() else null
        val result = if (fix != null) UserLocation(GeoPoint(fix.latitude, fix.longitude), isFallback = false)
        else if (!hasPermission()) UserLocation.FALLBACK
        else _location.value // toestemming maar (nog) geen fix: houd de vorige locatie aan
        _location.value = result
        if (fix != null) onFix(result.point)
        return result
    }

    @SuppressLint("MissingPermission")
    private suspend fun currentFix(): Location? {
        val providers = manager.getProviders(true)
        val last = providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        // Een recente bekende locatie (< 10 min) is goed genoeg voor het weer.
        if (last != null && System.currentTimeMillis() - last.time < 10 * 60_000) return last

        val provider = when {
            LocationManager.NETWORK_PROVIDER in providers -> LocationManager.NETWORK_PROVIDER
            LocationManager.GPS_PROVIDER in providers -> LocationManager.GPS_PROVIDER
            else -> return last
        }
        val fresh = withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                LocationManagerCompat.getCurrentLocation(
                    manager, provider, signal, ContextCompat.getMainExecutor(context),
                ) { loc -> if (cont.isActive) cont.resume(loc) }
            }
        }
        return fresh ?: last
    }
}

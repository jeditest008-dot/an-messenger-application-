package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.roundToInt

data class DeviceLocation(
    val latitude: Double,
    val longitude: Double,
    val cityLabel: String,
)

object FlashLocationProvider {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(context: Context): Result<DeviceLocation> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasLocationPermission(context)) {
                error("Location permission not granted")
            }

            val fusedClient = runCatching {
                LocationServices.getFusedLocationProviderClient(context)
            }.getOrNull()

            var resolved: Location? = null
            if (fusedClient != null) {
                resolved = withTimeoutOrNull(6500L) {
                    runCatching {
                        val cts = CancellationTokenSource()
                        fusedClient.getCurrentLocation(
                            Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                            cts.token
                        ).await()
                    }.getOrNull()
                }
                if (resolved == null) {
                    resolved = withTimeoutOrNull(2500L) {
                        runCatching { fusedClient.lastLocation.await() }.getOrNull()
                    }
                }
            }

            if (resolved == null) {
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                if (lm != null) {
                    val providers = listOf(
                        LocationManager.GPS_PROVIDER,
                        LocationManager.NETWORK_PROVIDER,
                        LocationManager.PASSIVE_PROVIDER
                    )
                    resolved = providers
                        .mapNotNull { provider ->
                            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
                        }
                        .maxByOrNull { it.time }
                }
            }

            val finalLoc = resolved
                ?: error("Unable to get GPS fix yet. Enable Location on your device or emulator and retry.")

            val city = resolveCityLabel(context, finalLoc.latitude, finalLoc.longitude)
            DeviceLocation(
                latitude = finalLoc.latitude,
                longitude = finalLoc.longitude,
                cityLabel = city
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveCityLabel(context: Context, lat: Double, lng: Double): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val geocoder = Geocoder(context, Locale.getDefault())
                var label: String? = null
                val lock = Object()
                geocoder.getFromLocation(lat, lng, 1) { addresses ->
                    val addr = addresses.firstOrNull()
                    label = formatAddress(addr)
                    synchronized(lock) { lock.notifyAll() }
                }
                synchronized(lock) {
                    if (label == null) lock.wait(1200L)
                }
                label ?: formatCoordFallback(lat, lng)
            } else {
                val geocoder = Geocoder(context, Locale.getDefault())
                val addr = geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
                formatAddress(addr) ?: formatCoordFallback(lat, lng)
            }
        } catch (_: Exception) {
            formatCoordFallback(lat, lng)
        }.take(80)
    }

    private fun formatAddress(addr: android.location.Address?): String? {
        if (addr == null) return null
        val locality = addr.locality?.takeIf { it.isNotBlank() }
            ?: addr.subAdminArea?.takeIf { it.isNotBlank() }
        val region = addr.adminArea?.takeIf { it.isNotBlank() }
            ?: addr.countryCode?.takeIf { it.isNotBlank() }
        return listOfNotNull(locality, region).joinToString(", ").ifBlank { null }
    }

    private fun formatCoordFallback(lat: Double, lng: Double): String {
        val latDir = if (lat >= 0) "N" else "S"
        val lngDir = if (lng >= 0) "E" else "W"
        val latAbs = kotlin.math.abs(lat)
        val lngAbs = kotlin.math.abs(lng)
        return String.format(Locale.US, "%.2f°%s, %.2f°%s", latAbs, latDir, lngAbs, lngDir)
    }

    fun formatDistanceBetween(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double,
    ): String {
        val results = FloatArray(1)
        Location.distanceBetween(lat1, lng1, lat2, lng2, results)
        val meters = results[0]
        return when {
            meters < 60f -> "Right here"
            meters < 1000f -> "${(meters / 10f).roundToInt() * 10} m away"
            meters < 10_000f -> String.format(Locale.US, "%.1f km away", meters / 1000f)
            else -> "${(meters / 1000f).roundToInt()} km away"
        }
    }
}

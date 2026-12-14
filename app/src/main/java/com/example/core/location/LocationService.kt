package com.example.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GpsReading(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val timestampMillis: Long,
    val isManualOverride: Boolean = false
)

class LocationService(context: Context) {
    private val appContext = context.applicationContext
    private val fusedClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        LocationServices.getFusedLocationProviderClient(appContext)
    }

    companion object {
        fun hasPermission(context: Context): Boolean {
            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            return fine || coarse
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(): Result<GpsReading> {
        if (!hasPermission(appContext)) {
            return Result.failure(SecurityException("Location permission not granted. Grant location permission or pin coordinates manually on the map."))
        }
        return suspendCancellableCoroutine { cont ->
            try {
                fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                    .addOnSuccessListener { location: Location? ->
                        if (location != null) {
                            if (cont.isActive) {
                                cont.resume(
                                    Result.success(
                                        GpsReading(
                                            latitude = location.latitude,
                                            longitude = location.longitude,
                                            accuracyMeters = location.accuracy,
                                            timestampMillis = location.time.takeIf { it > 0 } ?: System.currentTimeMillis()
                                        )
                                    )
                                )
                            }
                        } else {
                            fusedClient.lastLocation
                                .addOnSuccessListener { lastLoc ->
                                    if (cont.isActive) {
                                        if (lastLoc != null) {
                                            cont.resume(
                                                Result.success(
                                                    GpsReading(
                                                        latitude = lastLoc.latitude,
                                                        longitude = lastLoc.longitude,
                                                        accuracyMeters = lastLoc.accuracy,
                                                        timestampMillis = lastLoc.time.takeIf { it > 0 } ?: System.currentTimeMillis()
                                                    )
                                                )
                                            )
                                        } else {
                                            cont.resume(Result.failure(IllegalStateException("GPS fix unavailable. Ensure device location is enabled or tap the map to pin coordinates.")))
                                        }
                                    }
                                }
                                .addOnFailureListener { err ->
                                    if (cont.isActive) cont.resume(Result.failure(err))
                                }
                        }
                    }
                    .addOnFailureListener { err ->
                        if (cont.isActive) cont.resume(Result.failure(err))
                    }
            } catch (se: SecurityException) {
                if (cont.isActive) cont.resume(Result.failure(se))
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun observeForegroundUpdates(intervalMs: Long = 10_000L): Flow<GpsReading> = callbackFlow {
        if (!hasPermission(appContext)) {
            close(SecurityException("Location permission not granted for live GPS updates."))
            return@callbackFlow
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(5_000L)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                trySend(
                    GpsReading(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        accuracyMeters = loc.accuracy,
                        timestampMillis = loc.time.takeIf { it > 0 } ?: System.currentTimeMillis()
                    )
                )
            }
        }
        try {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (se: SecurityException) {
            close(se)
            return@callbackFlow
        }
        awaitClose {
            runCatching { fusedClient.removeLocationUpdates(callback) }
        }
    }
}

object GeoMath {
    private const val EARTH_RADIUS_KM = 6371.0

    fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_KM * c
    }

    fun estimateRoadTravelMinutes(distanceKm: Double, disasterAdjustedSpeedKmh: Double = 32.0): Int {
        if (distanceKm <= 0.05) return 1
        return ((distanceKm / disasterAdjustedSpeedKmh) * 60.0).toInt().coerceAtLeast(1)
    }

    fun boundingBoxAreaSqKm(minLat: Double, maxLat: Double, minLng: Double, maxLng: Double): Double {
        val heightKm = haversineKm(minLat, minLng, maxLat, minLng)
        val midLat = (minLat + maxLat) / 2.0
        val widthKm = haversineKm(midLat, minLng, midLat, maxLng)
        return (heightKm * widthKm).coerceAtLeast(0.0)
    }
}

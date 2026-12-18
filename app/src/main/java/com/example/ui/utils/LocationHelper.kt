package com.example.ui.utils

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(
    val lat: Double,
    val lng: Double
)

object LocationHelper {
    val defaultSantiagoOrigin = GeoPoint(lat = -33.4526, lng = -70.6803)

    private fun isValidGeoPoint(point: GeoPoint?): Boolean {
        if (point == null) return false
        if (point.lat.isNaN() || point.lng.isNaN()) return false
        if (abs(point.lat) < 0.0001 && abs(point.lng) < 0.0001) return false
        if (point.lat !in -90.0..90.0 || point.lng !in -180.0..180.0) return false
        return true
    }

    private fun isWithinLocalZone(point: GeoPoint): Boolean {
        return rawDistanceKm(defaultSantiagoOrigin, point) <= 250.0
    }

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
    fun fetchCurrentLocation(
        context: Context,
        onResult: (GeoPoint?, String) -> Unit
    ) {
        if (!hasLocationPermission(context)) {
            onResult(null, "Sin permiso GPS; usando referencia en Santiago.")
            return
        }

        fun handleCandidate(candidate: GeoPoint?, label: String): Boolean {
            if (!isValidGeoPoint(candidate)) return false
            return if (isWithinLocalZone(candidate!!)) {
                onResult(candidate, label)
                true
            } else {
                onResult(null, "GPS fuera de zona local (emulador); usando Santiago.")
                true
            }
        }

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()

        fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { loc: Location? ->
                val candidate = loc?.let { GeoPoint(it.latitude, it.longitude) }
                if (!handleCandidate(candidate, "GPS real actualizado")) {
                    fusedClient.lastLocation
                        .addOnSuccessListener { lastLoc: Location? ->
                            val lastCandidate = lastLoc?.let { GeoPoint(it.latitude, it.longitude) }
                            if (!handleCandidate(lastCandidate, "Última ubicación GPS válida")) {
                                fallbackLocationManager(context, onResult)
                            }
                        }
                        .addOnFailureListener {
                            fallbackLocationManager(context, onResult)
                        }
                }
            }
            .addOnFailureListener {
                fallbackLocationManager(context, onResult)
            }
    }

    @SuppressLint("MissingPermission")
    private fun fallbackLocationManager(
        context: Context,
        onResult: (GeoPoint?, String) -> Unit
    ) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        val rawBest = providers.firstNotNullOfOrNull { provider ->
            val loc = runCatching { lm?.getLastKnownLocation(provider) }.getOrNull()
            val pt = loc?.let { GeoPoint(it.latitude, it.longitude) }
            if (isValidGeoPoint(pt)) pt else null
        }

        when {
            rawBest == null -> onResult(null, "GPS sin señal; usando referencia en Santiago.")
            isWithinLocalZone(rawBest) -> onResult(rawBest, "Ubicación GPS/Red")
            else -> onResult(null, "GPS fuera de zona local (emulador); usando Santiago.")
        }
    }

    private fun rawDistanceKm(from: GeoPoint, to: GeoPoint): Double {
        val r = 6371.0
        val dLat = Math.toRadians(to.lat - from.lat)
        val dLng = Math.toRadians(to.lng - from.lng)
        val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(from.lat)) * cos(Math.toRadians(to.lat)) *
                sin(dLng / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    fun distanceKm(from: GeoPoint, to: GeoPoint): Double {
        val safeFrom = if (isValidGeoPoint(from) && isWithinLocalZone(from)) from else defaultSantiagoOrigin
        val safeTo = if (isValidGeoPoint(to)) to else defaultSantiagoOrigin
        return rawDistanceKm(safeFrom, safeTo)
    }
}
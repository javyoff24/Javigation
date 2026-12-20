package com.example.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.core.model.GeoPoint
import com.example.core.model.LocationState
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LocationTracker(private val context: Context) {
    private val fusedClient: FusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(context)
    private val locationManager: LocationManager? = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _locationState = MutableStateFlow<LocationState>(LocationState.PermissionRequired)
    val locationState: StateFlow<LocationState> = _locationState.asStateFlow()

    private val _lastKnownPoint = MutableStateFlow<GeoPoint?>(null)
    val lastKnownPoint: StateFlow<GeoPoint?> = _lastKnownPoint.asStateFlow()

    private var isTracking = false
    private var locationCallback: LocationCallback? = null
    private var fallbackListener: LocationListener? = null

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isLocationServiceEnabled(): Boolean {
        val lm = locationManager ?: return false
        return runCatching {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(false)
    }

    fun markPermissionPermanentlyDenied() { _locationState.value = LocationState.PermissionPermanentlyDenied }

    fun refreshPermissionState() {
        if (!hasLocationPermission()) {
            stopTracking()
            if (_locationState.value !is LocationState.PermissionPermanentlyDenied) {
                _locationState.value = LocationState.PermissionRequired
            }
            return
        }
        if (!isLocationServiceEnabled()) {
            _locationState.value = LocationState.Disabled
            return
        }
        if (_locationState.value !is LocationState.Active) {
            _locationState.value = LocationState.WaitingForFix
        }
    }

    @SuppressLint("MissingPermission")
    fun startTracking(highAccuracy: Boolean = true) {
        if (!hasLocationPermission()) { _locationState.value = LocationState.PermissionRequired; return }
        if (!isLocationServiceEnabled()) { _locationState.value = LocationState.Disabled; return }
        if (isTracking) return
        isTracking = true
        if (_locationState.value !is LocationState.Active) _locationState.value = LocationState.WaitingForFix

        runCatching { fusedClient.lastLocation.addOnSuccessListener { it?.let(::emitLocation) } }

        val request = LocationRequest.Builder(
            if (highAccuracy) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY,
            if (highAccuracy) 1500L else 4000L
        ).setMinUpdateIntervalMillis(if (highAccuracy) 800L else 2000L)
            .setMinUpdateDistanceMeters(if (highAccuracy) 2f else 10f)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) { result.lastLocation?.let(::emitLocation) }
        }
        locationCallback = callback
        runCatching { fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper()) }
            .onFailure { startLegacyLocationFallback() }
    }

    @SuppressLint("MissingPermission")
    private fun startLegacyLocationFallback() {
        val lm = locationManager ?: return
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) = emitLocation(location)
            override fun onProviderDisabled(provider: String) {
                if (!isLocationServiceEnabled()) _locationState.value = LocationState.Disabled
            }
            override fun onProviderEnabled(provider: String) {
                if (_locationState.value is LocationState.Disabled) _locationState.value = LocationState.WaitingForFix
            }
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
        fallbackListener = listener
        runCatching {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 2f, listener, Looper.getMainLooper())
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 4000L, 10f, listener, Looper.getMainLooper())
            }
        }
    }

    fun stopTracking() {
        isTracking = false
        locationCallback?.let { runCatching { fusedClient.removeLocationUpdates(it) } }
        locationCallback = null
        fallbackListener?.let { runCatching { locationManager?.removeUpdates(it) } }
        fallbackListener = null
    }

    private fun emitLocation(location: Location) {
        val point = GeoPoint(location.latitude, location.longitude)
        _lastKnownPoint.value = point
        _locationState.value = LocationState.Active(
            point = point,
            speedMps = if (location.hasSpeed()) location.speed else 0f,
            bearingDegrees = if (location.hasBearing()) location.bearing else 0f,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else 0f,
            timestampMillis = location.time
        )
    }
}

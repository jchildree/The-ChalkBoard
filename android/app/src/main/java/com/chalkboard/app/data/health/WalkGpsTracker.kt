package com.chalkboard.app.data.health

import android.annotation.SuppressLint
import android.location.Location
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

const val METERS_PER_MILE = 1609.344

fun metersToMiles(m: Double): Double = m / METERS_PER_MILE

class WalkGpsTracker(private val client: FusedLocationProviderClient) {

    private val _liveMiles = MutableStateFlow(0.0)
    val liveMiles: StateFlow<Double> = _liveMiles.asStateFlow()

    private var meters = 0.0
    private var last: Location? = null

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (next in result.locations) {
                last?.let { meters += it.distanceTo(next) }
                last = next
            }
            _liveMiles.value = metersToMiles(meters)
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        meters = 0.0
        last = null
        _liveMiles.value = 0.0
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3_000L)
            .setMinUpdateDistanceMeters(5f)
            .build()
        client.requestLocationUpdates(request, callback, null)
    }

    fun stop(): Double {
        client.removeLocationUpdates(callback)
        val miles = metersToMiles(meters)
        return miles
    }
}

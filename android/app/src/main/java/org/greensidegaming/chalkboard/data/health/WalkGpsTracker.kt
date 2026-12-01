package org.greensidegaming.chalkboard.data.health

import android.annotation.SuppressLint
import android.location.Location
import android.os.Looper
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority

const val METERS_PER_MILE = 1609.344

fun metersToMiles(m: Double): Double = m / METERS_PER_MILE

// Fixes worse than this are mostly indoor or cell-tower guesses.
const val MAX_ACCURACY_M = 25f
private const val MIN_STEP_M = 5f

fun isUsableFix(accuracyM: Float): Boolean = accuracyM <= MAX_ACCURACY_M

/** Smaller moves are GPS jitter while standing still. */
fun isRealMove(distanceM: Float): Boolean = distanceM >= MIN_STEP_M

/** Adds up distance from GPS fixes. Needs no network. */
class WalkGpsTracker(
    private val client: FusedLocationProviderClient,
    private val onUpdate: (meters: Double) -> Unit,
) {
    private var meters = 0.0
    private var last: Location? = null

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (next in result.locations) {
                if (!next.hasAccuracy() || !isUsableFix(next.accuracy)) continue
                val from = last
                if (from == null) {
                    last = next
                } else {
                    val step = from.distanceTo(next)
                    if (!isRealMove(step)) continue
                    meters += step
                    last = next
                }
                onUpdate(meters)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        meters = 0.0
        last = null
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3_000L).build()
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
    }

    fun stop(): Double {
        client.removeLocationUpdates(callback)
        return metersToMiles(meters)
    }
}

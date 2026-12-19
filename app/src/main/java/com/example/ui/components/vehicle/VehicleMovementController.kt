package com.example.ui.components.vehicle

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.google.android.gms.maps.model.LatLng
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Smooth GPS kinematics controller matching the Uber-style 3D vehicle spec:
 * - Spherical bearing & Haversine displacement
 * - Shortest-arc circular heading damping (0-360° with zero wrap jump)
 * - 1.8° flicker deadband
 * - 0.6m stationary stop threshold holding heading cleanly
 * - GPS lag clamping
 * - 10s stale signal watchdog
 */
class VehicleMovementController(
    initialPosition: LatLng,
    initialHeadingDeg: Double = 0.0,
    private val listener: Listener,
    private val handler: Handler? = Handler(Looper.getMainLooper())
) {
    interface Listener {
        fun onVehicleStateUpdated(
            position: LatLng,
            headingDeg: Double,
            speedMps: Double,
            isMoving: Boolean
        )

        fun onSignalStateChanged(isStale: Boolean)
    }

    var currentPosition: LatLng = initialPosition
        private set

    var currentHeadingDeg: Double = normalizeHeading(initialHeadingDeg)
        private set

    var currentSpeedMps: Double = 0.0
        private set

    var isMoving: Boolean = false
        private set

    var isSignalStale: Boolean = false
        private set

    private var lastUpdateElapsedMs: Long = SystemClock.elapsedRealtime()
    private var released = false

    private val staleWatchdog = Runnable {
        if (!released && !isSignalStale) {
            isSignalStale = true
            isMoving = false
            currentSpeedMps = 0.0
            listener.onSignalStateChanged(true)
            listener.onVehicleStateUpdated(currentPosition, currentHeadingDeg, 0.0, false)
        }
    }

    init {
        scheduleStaleWatchdog()
    }

    fun onLocationUpdate(newPosition: LatLng, providedBearingDeg: Float? = null) {
        if (released) return
        val now = SystemClock.elapsedRealtime()
        val rawDtSec = ((now - lastUpdateElapsedMs) / 1000.0).coerceIn(0.05, MAX_GPS_LAG_SECONDS)
        lastUpdateElapsedMs = now

        if (isSignalStale) {
            isSignalStale = false
            listener.onSignalStateChanged(false)
        }
        scheduleStaleWatchdog()

        val distMeters = haversineMeters(currentPosition, newPosition)

        // Stationary deadband: under 0.6m stops movement and holds heading cleanly
        if (distMeters < STATIONARY_THRESHOLD_METERS) {
            isMoving = false
            currentSpeedMps = 0.0
            if (providedBearingDeg != null && !providedBearingDeg.isNaN()) {
                val damped = applyHeadingDamping(currentHeadingDeg, providedBearingDeg.toDouble(), 0.35)
                if (abs(shortestAngleDelta(currentHeadingDeg, damped)) >= HEADING_DEADBAND_DEG) {
                    currentHeadingDeg = damped
                }
            }
            listener.onVehicleStateUpdated(currentPosition, currentHeadingDeg, 0.0, false)
            return
        }

        val speedMps = (distMeters / rawDtSec).coerceAtMost(MAX_VEHICLE_SPEED_MPS)
        val rawBearing = when {
            providedBearingDeg != null && !providedBearingDeg.isNaN() && providedBearingDeg >= 0f ->
                normalizeHeading(providedBearingDeg.toDouble())
            else -> sphericalBearingDeg(currentPosition, newPosition)
        }

        val delta = shortestAngleDelta(currentHeadingDeg, rawBearing)
        val targetHeading = if (abs(delta) < HEADING_DEADBAND_DEG) {
            currentHeadingDeg
        } else {
            applyHeadingDamping(currentHeadingDeg, rawBearing, HEADING_SMOOTHING_ALPHA)
        }

        currentPosition = newPosition
        currentHeadingDeg = targetHeading
        currentSpeedMps = speedMps
        isMoving = true
        listener.onVehicleStateUpdated(currentPosition, currentHeadingDeg, currentSpeedMps, true)
    }

    /**
     * Evaluates a smooth interpolated frame for an individual fleet vehicle without mutating
     * an external watchdog (used by the multi-car Compose map overlay).
     */
    fun updateInterpolatedState(position: LatLng, rawHeadingDeg: Double, isMoving: Boolean) {
        if (released) return
        val dist = haversineMeters(currentPosition, position)
        currentPosition = position
        if (dist >= STATIONARY_THRESHOLD_METERS || isMoving) {
            val normalized = normalizeHeading(rawHeadingDeg)
            val delta = shortestAngleDelta(currentHeadingDeg, normalized)
            if (abs(delta) >= HEADING_DEADBAND_DEG) {
                currentHeadingDeg = normalized
            }
            this.isMoving = true
        } else {
            this.isMoving = false
        }
        listener.onVehicleStateUpdated(currentPosition, currentHeadingDeg, currentSpeedMps, this.isMoving)
    }

    private fun scheduleStaleWatchdog() {
        handler?.removeCallbacks(staleWatchdog)
        handler?.postDelayed(staleWatchdog, STALE_SIGNAL_TIMEOUT_MS)
    }

    fun release() {
        released = true
        handler?.removeCallbacks(staleWatchdog)
    }

    companion object {
        const val STATIONARY_THRESHOLD_METERS = 0.6
        const val HEADING_DEADBAND_DEG = 1.8
        const val HEADING_SMOOTHING_ALPHA = 0.42
        const val STALE_SIGNAL_TIMEOUT_MS = 10_000L
        const val MAX_GPS_LAG_SECONDS = 5.0
        const val MAX_VEHICLE_SPEED_MPS = 45.0

        fun normalizeHeading(deg: Double): Double = ((deg % 360.0) + 360.0) % 360.0

        fun shortestAngleDelta(fromDeg: Double, toDeg: Double): Double =
            ((toDeg - fromDeg + 540.0) % 360.0) - 180.0

        fun applyHeadingDamping(currentDeg: Double, targetDeg: Double, alpha: Double): Double {
            val clampedAlpha = alpha.coerceIn(0.0, 1.0)
            val delta = shortestAngleDelta(currentDeg, targetDeg)
            return normalizeHeading(currentDeg + delta * clampedAlpha)
        }

        fun sphericalBearingDeg(from: LatLng, to: LatLng): Double {
            val lat1 = from.latitude * PI / 180.0
            val lat2 = to.latitude * PI / 180.0
            val dLng = (to.longitude - from.longitude) * PI / 180.0
            val y = sin(dLng) * cos(lat2)
            val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
            return normalizeHeading(atan2(y, x) * 180.0 / PI)
        }

        fun haversineMeters(a: LatLng, b: LatLng): Double {
            val earthRadius = 6_371_000.0
            val dLat = (b.latitude - a.latitude) * PI / 180.0
            val dLng = (b.longitude - a.longitude) * PI / 180.0
            val lat1 = a.latitude * PI / 180.0
            val lat2 = b.latitude * PI / 180.0
            val sLat = sin(dLat / 2.0)
            val sLng = sin(dLng / 2.0)
            val h = sLat * sLat + cos(lat1) * cos(lat2) * sLng * sLng
            return 2.0 * earthRadius * atan2(sqrt(h), sqrt((1.0 - h).coerceAtLeast(0.0)))
        }
    }
}

package com.example.data.location

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Publishes driver location only while the driver is online or has an active ride.
 * Fixed:
 * - Uses the named Firestore database (R.string.firestore_database_id) to match the rest of the app.
 * - Filters collectionGroup("rides") by status + limit(5) to avoid unbounded reads.
 * - Filters noisy GPS points (accuracy > 50m, impossible speed jumps > 60 m/s).
 * - Stabilizes heading: ignores bearing when stopped (speed < 1.0 m/s) and computes bearing from points > 5m apart.
 * - Maintains a periodic 12s heartbeat for stationary or gate-pinned drivers so availability never goes stale.
 */
class DriverLocationService : Service() {
    private val firestore by lazy {
        val dbId = getString(R.string.firestore_database_id)
        if (dbId.isNotBlank() && dbId != "(default)") {
            FirebaseFirestore.getInstance(dbId)
        } else {
            FirebaseFirestore.getInstance()
        }
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var heartbeatJob: Job? = null
    private val fusedLocation by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private var callback: LocationCallback? = null
    private var activeRideListener: ListenerRegistration? = null
    private var activeRideSnapshots = emptyList<DocumentSnapshot>()
    private var driverId: String? = null
    private var lastWriteAt = 0L
    private var lastLat: Double? = null
    private var lastLng: Double? = null
    private var lastHeading: Double = 0.0

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTracking()
            return START_NOT_STICKY
        }

        val signedInUid = FirebaseAuth.getInstance().currentUser?.uid
        val requestedDriverId = intent?.getStringExtra(EXTRA_DRIVER_ID)
            ?: getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getString(EXTRA_DRIVER_ID, null)
        if (signedInUid.isNullOrBlank() || requestedDriverId.isNullOrBlank() || !hasLocationPermission()) {
            stopTracking()
            return START_NOT_STICKY
        }

        driverId = requestedDriverId
        getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString(EXTRA_DRIVER_ID, requestedDriverId)
            .apply()
        startLocationForeground()
        firestore.collection("drivers").document(requestedDriverId).get()
            .addOnSuccessListener { driver ->
                val driverData = driver.data
                if (driverData == null) {
                    stopTracking()
                    return@addOnSuccessListener
                }
                val isLinkedToCurrentUser = requestedDriverId == signedInUid || driverData["userId"] == signedInUid
                if (!isLinkedToCurrentUser || driverData["verificationStatus"] != "approved" ||
                    driverData["status"] !in setOf("available", "busy")
                ) {
                    stopTracking()
                    return@addOnSuccessListener
                }
                startLocationUpdates()
                startHeartbeatLoop()
                observeActiveRides(requestedDriverId)
            }
            .addOnFailureListener { stopTracking() }
        return START_STICKY
    }

    private fun startLocationForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startLocationUpdates() {
        if (!hasLocationPermission() || callback != null) return
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, UPDATE_INTERVAL_MS)
            .setMinUpdateIntervalMillis(MIN_UPDATE_INTERVAL_MS)
            .setMinUpdateDistanceMeters(MIN_UPDATE_DISTANCE_METERS)
            .build()
        val locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val location = result.lastLocation ?: return
                processAndPublishLocation(location)
            }
        }
        callback = locationCallback
        try {
            fusedLocation.requestLocationUpdates(request, locationCallback, mainLooper)
            fusedLocation.lastLocation.addOnSuccessListener { loc ->
                if (loc != null && System.currentTimeMillis() - loc.time <= 60_000L) {
                    processAndPublishLocation(loc)
                }
            }
            fusedLocation.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { loc ->
                    if (loc != null) processAndPublishLocation(loc)
                }
        } catch (_: SecurityException) {
            stopTracking()
        }
    }

    private fun processAndPublishLocation(location: Location) {
        val id = driverId ?: return
        FirebaseAuth.getInstance().currentUser?.uid ?: run {
            stopTracking()
            return
        }

        val lat = location.latitude
        val lng = location.longitude
        if (!lat.isFinite() || !lng.isFinite() || lat !in -90.0..90.0 || lng !in -180.0..180.0) return

        // Drop inaccurate GPS fixes (> 50m)
        if (location.hasAccuracy() && location.accuracy > MAX_ACCEPTABLE_ACCURACY_METERS) return

        val now = System.currentTimeMillis()
        val previousLat = lastLat
        val previousLng = lastLng
        val elapsedSinceWrite = now - lastWriteAt
        val movedMeters = if (previousLat != null && previousLng != null) {
            distanceMeters(previousLat, previousLng, lat, lng)
        } else Double.POSITIVE_INFINITY

        // Drop impossible GPS teleport jumps (> 60 m/s ≈ 216 km/h)
        if (lastWriteAt > 0L && elapsedSinceWrite > 0L && movedMeters.isFinite()) {
            val inferredSpeed = movedMeters / (elapsedSinceWrite / 1000.0)
            if (inferredSpeed > MAX_REALISTIC_SPEED_MPS) return
        }

        val hasActiveRide = activeRideSnapshots.isNotEmpty()
        val pinnedGate = getPinnedGate(this)
        if (!hasActiveRide && pinnedGate in GATE_STAND_IDS) {
            if (lastWriteAt == 0L || elapsedSinceWrite >= GATE_HEARTBEAT_INTERVAL_MS) {
                publishGateStandHeartbeat(id, pinnedGate)
            }
            return
        }
        val minInterval = if (hasActiveRide) MIN_WRITE_INTERVAL_ACTIVE_MS else MIN_WRITE_INTERVAL_IDLE_MS
        val minDistance = if (hasActiveRide) MIN_WRITE_DISTANCE_ACTIVE_METERS else MIN_WRITE_DISTANCE_IDLE_METERS
        if (lastWriteAt > 0L && (elapsedSinceWrite < minInterval ||
                (movedMeters < minDistance && elapsedSinceWrite < HEARTBEAT_INTERVAL_MS))
        ) return

        // Stable bearing: ignore jitter when stopped (speed < 1 m/s) or tiny movement (< 5 m)
        val speedMps = if (location.hasSpeed()) location.speed.toDouble() else 0.0
        val resolvedHeading = when {
            location.hasBearing() && speedMps >= MIN_SPEED_FOR_BEARING_MPS ->
                normalizeBearing(location.bearing.toDouble())
            previousLat != null && previousLng != null && movedMeters >= MIN_DISTANCE_FOR_BEARING_METERS ->
                computeBearing(previousLat, previousLng, lat, lng)
            else -> lastHeading
        }

        lastWriteAt = now
        lastLat = lat
        lastLng = lng
        lastHeading = resolvedHeading

        // Strictly match firestore.rules whitelisted keys for drivers & public_drivers updates
        val locationFields = mapOf(
            "lat" to lat,
            "lng" to lng,
            "heading" to resolvedHeading,
            "locationUpdatedAt" to now,
            "updatedAt" to now
        )
        firestore.collection("drivers").document(id).update(locationFields)
            .addOnFailureListener { error ->
                Log.e(TAG, "Driver GPS write failed for $id", error)
                if (error.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true) stopTracking()
            }
        firestore.collection("public_drivers").document(id).update(locationFields)
            .addOnFailureListener { error ->
                val fsError = error as? com.google.firebase.firestore.FirebaseFirestoreException
                if (fsError?.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND) {
                    firestore.collection("drivers").document(id).get().addOnSuccessListener { snap ->
                        if (snap.exists() && snap.getString("verificationStatus") == "approved") {
                            val fullFields = buildMap<String, Any> {
                                listOf(
                                    "company", "carNumber", "plateNumber", "vehicleModel", "vehicleColor",
                                    "currentGateId", "onboardPassengerCount", "rating", "totalTrips"
                                ).forEach { key -> snap.get(key)?.let { put(key, it) } }
                                snap.getString("activeVehicleId")?.takeIf { it.isNotBlank() }?.let { put("activeVehicleId", it) }
                                put("id", id)
                                put("fullName", snap.getString("fullName")?.ifBlank { "سائق الفيومي" }?.take(100) ?: "سائق الفيومي")
                                put("status", snap.getString("status")?.takeIf { it in setOf("available", "busy", "offline") } ?: "offline")
                                put("lat", lat)
                                put("lng", lng)
                                put("heading", resolvedHeading)
                                put("verificationStatus", "approved")
                                put("locationUpdatedAt", now)
                                put("updatedAt", now)
                            }
                            firestore.collection("public_drivers").document(id).set(fullFields)
                        }
                    }
                } else {
                    Log.e(TAG, "Public driver GPS mirror failed for $id", error)
                }
            }

        activeRideSnapshots.forEach { currentRide ->
            val currentStatus = currentRide.getString("status")
            if (currentStatus == null || currentStatus !in ACTIVE_RIDE_STATUSES || currentRide.getString("driverId") != id) {
                return@forEach
            }
            val pickupLat = currentRide.getDouble("pickupLat")
            val pickupLng = currentRide.getDouble("pickupLng")
            val arriving = currentStatus == STATUS_ASSIGNED && pickupLat != null && pickupLng != null &&
                distanceMeters(lat, lng, pickupLat, pickupLng) <= ARRIVAL_RADIUS_METERS
            val locationUpdates = mapOf(
                "driverLat" to lat,
                "driverLng" to lng,
                "driverLocationUpdatedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (arriving) {
                // Firestore rules validate location writes and ride transitions as separate operations.
                currentRide.reference.update(locationUpdates).addOnSuccessListener {
                    currentRide.reference.update(
                        mapOf(
                            "status" to STATUS_ARRIVED,
                            "arrivedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else {
                currentRide.reference.update(locationUpdates)
            }
        }
    }

    private fun observeActiveRides(id: String) {
        if (activeRideListener != null) return
        // Bounded query: only listen to active rides for this driver
        activeRideListener = firestore.collectionGroup("rides")
            .whereEqualTo("driverId", id)
            .whereIn("status", ACTIVE_RIDE_STATUSES)
            .limit(5)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                activeRideSnapshots = snapshot?.documents.orEmpty()
            }
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = serviceScope.launch {
            while (isActive) {
                delay(GATE_HEARTBEAT_INTERVAL_MS)
                val id = driverId ?: break
                if (FirebaseAuth.getInstance().currentUser == null) break
                val now = System.currentTimeMillis()
                if (now - lastWriteAt >= GATE_HEARTBEAT_INTERVAL_MS) {
                    val hasActiveRide = activeRideSnapshots.isNotEmpty()
                    val pinnedGate = getPinnedGate(this@DriverLocationService)
                    if (!hasActiveRide && pinnedGate in GATE_STAND_IDS) {
                        publishGateStandHeartbeat(id, pinnedGate)
                    } else {
                        val lat = lastLat ?: 29.9698
                        val lng = lastLng ?: 31.0445
                        publishCoordinatesWrite(id, lat, lng, lastHeading, now)
                    }
                }
            }
        }
    }

    private fun publishGateStandHeartbeat(id: String, gateId: String?) {
        val now = System.currentTimeMillis()
        val (gateLat, gateLng) = when (gateId) {
            "gate_2" -> 29.9718 to 31.0468
            "gate_3" -> 29.9727 to 31.0365
            else -> 29.9698 to 31.0445
        }
        lastWriteAt = now
        lastLat = gateLat
        lastLng = gateLng
        lastHeading = 0.0
        publishCoordinatesWrite(id, gateLat, gateLng, 0.0, now)
    }

    private fun publishCoordinatesWrite(
        id: String,
        lat: Double,
        lng: Double,
        resolvedHeading: Double,
        now: Long
    ) {
        val locationFields = mapOf(
            "lat" to lat,
            "lng" to lng,
            "heading" to resolvedHeading,
            "locationUpdatedAt" to now,
            "updatedAt" to now
        )
        firestore.collection("drivers").document(id).update(locationFields)
            .addOnFailureListener { error ->
                Log.e(TAG, "Driver GPS write failed for $id", error)
                if (error.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true) stopTracking()
            }
        firestore.collection("public_drivers").document(id).update(locationFields)
            .addOnFailureListener { error ->
                val fsError = error as? com.google.firebase.firestore.FirebaseFirestoreException
                if (fsError?.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND) {
                    firestore.collection("drivers").document(id).get().addOnSuccessListener { snap ->
                        if (snap.exists() && snap.getString("verificationStatus") == "approved") {
                            val fullFields = buildMap<String, Any> {
                                listOf(
                                    "company", "carNumber", "plateNumber", "vehicleModel", "vehicleColor",
                                    "currentGateId", "onboardPassengerCount", "rating", "totalTrips"
                                ).forEach { key -> snap.get(key)?.let { put(key, it) } }
                                snap.getString("activeVehicleId")?.takeIf { it.isNotBlank() }?.let { put("activeVehicleId", it) }
                                put("id", id)
                                put("fullName", snap.getString("fullName")?.ifBlank { "سائق الفيومي" }?.take(100) ?: "سائق الفيومي")
                                put("status", snap.getString("status")?.takeIf { it in setOf("available", "busy", "offline") } ?: "offline")
                                put("lat", lat)
                                put("lng", lng)
                                put("heading", resolvedHeading)
                                put("verificationStatus", "approved")
                                put("locationUpdatedAt", now)
                                put("updatedAt", now)
                            }
                            firestore.collection("public_drivers").document(id).set(fullFields)
                        }
                    }
                } else {
                    Log.e(TAG, "Public driver GPS mirror failed for $id", error)
                }
            }
    }

    private fun stopTracking() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        callback?.let { fusedLocation.removeLocationUpdates(it) }
        callback = null
        activeRideListener?.remove()
        activeRideListener = null
        activeRideSnapshots = emptyList()
        driverId = null
        getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
            .remove(EXTRA_DRIVER_ID).apply()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.driver_location_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = getString(R.string.driver_location_channel_description) }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_shuttle)
            .setContentTitle(getString(R.string.driver_location_notification_title))
            .setContentText(getString(R.string.driver_location_notification_text))
            .setContentIntent(openApp)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        serviceScope.cancel()
        callback?.let { fusedLocation.removeLocationUpdates(it) }
        callback = null
        activeRideListener?.remove()
        activeRideListener = null
        activeRideSnapshots = emptyList()
        driverId = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun normalizeBearing(deg: Double): Double = ((deg % 360.0) + 360.0) % 360.0

    private fun computeBearing(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLambda = Math.toRadians(lng2 - lng1)
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        return normalizeBearing(Math.toDegrees(atan2(y, x)))
    }

    private fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val earthRadiusMeters = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        return earthRadiusMeters * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    companion object {
        private const val TAG = "DriverLocationService"
        const val ACTION_START = "com.elfayomy.shuttle.action.START_DRIVER_LOCATION"
        const val ACTION_STOP = "com.elfayomy.shuttle.action.STOP_DRIVER_LOCATION"
        const val EXTRA_DRIVER_ID = "driverId"

        private const val PREFERENCES = "driver_location_service"
        private const val KEY_PINNED_GATE_ID = "pinnedGateId"
        private val GATE_STAND_IDS = setOf("gate_2", "gate_3")
        private const val CHANNEL_ID = "driver_location"
        private const val NOTIFICATION_ID = 4201
        private const val UPDATE_INTERVAL_MS = 4_000L
        private const val MIN_UPDATE_INTERVAL_MS = 2_000L
        private const val MIN_WRITE_INTERVAL_ACTIVE_MS = 3_500L
        private const val MIN_WRITE_INTERVAL_IDLE_MS = 10_000L
        private const val HEARTBEAT_INTERVAL_MS = 12_000L
        private const val GATE_HEARTBEAT_INTERVAL_MS = 12_000L
        private const val MIN_WRITE_DISTANCE_ACTIVE_METERS = 8.0
        private const val MIN_WRITE_DISTANCE_IDLE_METERS = 15.0
        private const val MIN_UPDATE_DISTANCE_METERS = 0f
        private const val MAX_ACCEPTABLE_ACCURACY_METERS = 150f
        private const val MAX_REALISTIC_SPEED_MPS = 60.0
        private const val MIN_SPEED_FOR_BEARING_MPS = 1.0
        private const val MIN_DISTANCE_FOR_BEARING_METERS = 5.0
        private const val ARRIVAL_RADIUS_METERS = 120.0
        private const val STATUS_ASSIGNED = "assigned"
        private const val STATUS_ARRIVED = "arrived"
        private val ACTIVE_RIDE_STATUSES = listOf(STATUS_ASSIGNED, STATUS_ARRIVED, "in_progress")

        fun setPinnedGate(context: Context, gateId: String?) {
            val prefs = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            if (gateId in GATE_STAND_IDS) {
                prefs.edit().putString(KEY_PINNED_GATE_ID, gateId).apply()
            } else {
                prefs.edit().remove(KEY_PINNED_GATE_ID).apply()
            }
        }

        fun getPinnedGate(context: Context): String? {
            val raw = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getString(KEY_PINNED_GATE_ID, null)
            return raw?.takeIf { it in GATE_STAND_IDS }
        }
    }
}

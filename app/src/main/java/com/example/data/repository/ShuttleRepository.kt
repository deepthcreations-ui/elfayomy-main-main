package com.example.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.auth.DeviceBindingManager
import com.example.data.auth.DeviceLockState
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.location.DriverLocationService
import com.example.data.model.AddressCategory
import com.example.data.model.ChatTypingStatus
import com.example.data.model.DriverApplication
import com.example.data.model.DriverVehicle
import com.example.data.model.DriverGoalSettings
import com.example.data.model.ResidentNotification
import com.example.data.model.ResidentProfile
import com.example.data.model.RideBooking
import com.example.data.model.RideChatMessage
import com.example.data.notifications.ElfayoumiFirebaseMessagingService
import com.example.data.model.RideCreationResult
import com.example.data.model.RideMode
import com.example.data.model.RideRating
import com.example.data.model.RideStatus
import com.example.data.model.SafetyPurgeSummary
import com.example.data.model.ShuttleDriver
import com.example.data.model.DreamlandCatalog
import com.example.data.model.OfficialTariffItem
import com.example.data.model.SafetyAudioRecording
import com.example.data.model.SavedAddress
import com.example.data.model.VehicleTier
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.SecureRandom
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.round

private const val DRIVER_LOCATION_STALE_AFTER_MS = 180_000L
private const val MAX_DECLINED_DRIVERS_PER_RIDE = 20
private const val SEARCHING_RIDE_MAX_AGE_MS = 5 * 60_000L
private const val MAX_RAW_IMAGE_BYTES = 20L * 1024L * 1024L
private const val MAX_COMPRESSED_IMAGE_BYTES = 5 * 1024 * 1024
private const val MAX_IMAGE_DIMENSION_PX = 1280
private val ALLOWED_IMAGE_MIME_TYPES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")

private val sharedUploadClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
}

class ShuttleRepository(
    private val db: FirebaseFirestore,
    private val context: Context,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        context
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "يجب تسجيل الدخول بحساب Google قبل تنفيذ هذه العملية." }
        return uid
    }

    private fun readAndCompressImage(uri: Uri): ByteArray {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_RAW_IMAGE_BYTES) {
                    throw IOException("حجم الصورة كبير جداً (الحد الأقصى 20 ميجابايت).")
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        } ?: throw IOException("تعذر فتح ملف الصورة")

        if (rawBytes.isEmpty()) throw IOException("ملف الصورة فارغ")

        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("الملف المختار ليس صورة صالحة")
        }

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_IMAGE_DIMENSION_PX * 2 ||
            bounds.outHeight / sampleSize > MAX_IMAGE_DIMENSION_PX * 2
        ) {
            sampleSize *= 2
        }

        val decodeOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = android.graphics.BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: throw IOException("تعذر معالجة الصورة المختارة")

        val scale = minOf(
            1f,
            MAX_IMAGE_DIMENSION_PX.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
        )
        val targetBitmap = if (scale < 0.99f) {
            android.graphics.Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            ).also { if (it !== decoded) decoded.recycle() }
        } else decoded

        val compressedStream = java.io.ByteArrayOutputStream()
        var quality = 82
        targetBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, compressedStream)
        while (compressedStream.size() > MAX_COMPRESSED_IMAGE_BYTES && quality > 50) {
            compressedStream.reset()
            quality -= 10
            targetBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, compressedStream)
        }
        targetBitmap.recycle()

        val finalBytes = compressedStream.toByteArray()
        if (finalBytes.size > MAX_COMPRESSED_IMAGE_BYTES) {
            throw IOException("حجم الصورة بعد الضغط ما زال أكبر من 5 ميجابايت.")
        }
        return finalBytes
    }

    suspend fun uploadDriverDocument(uri: Uri, documentType: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            require(documentType in setOf(
                "profile", "id_front", "id_back", "criminal_record", "license",
                "vehicle_front", "vehicle_rear", "vehicle_left", "vehicle_right", "vehicle_interior"
            ))
            val isVehiclePhoto = documentType.startsWith("vehicle_")
            val rawMime = context.contentResolver.getType(uri)?.lowercase(Locale.ROOT)
            if (rawMime != null && rawMime !in ALLOWED_IMAGE_MIME_TYPES) {
                throw IOException("نوع الملف غير مدعوم. يرجى اختيار صورة JPG أو PNG أو WebP.")
            }

            val rawCloud = com.example.BuildConfig.CLOUDINARY_CLOUD_NAME.trim()
            val rawPreset = com.example.BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim()
            val cloudName = if (
                rawCloud.isBlank() ||
                rawCloud.contains("your_") ||
                rawCloud.equals("elfayomy", ignoreCase = true)
            ) "pqmibwen" else rawCloud
            val uploadPreset = if (rawPreset.isBlank() || rawPreset.contains("your_")) "elfayomy" else rawPreset
            check(cloudName.isNotBlank() && uploadPreset.isNotBlank()) {
                "إعداد رفع الصور غير مكتمل. تحقق من متغيرات Cloudinary في ملف .env."
            }

            val imageBytes = readAndCompressImage(uri)
            val fileBody = okhttp3.RequestBody.create("image/jpeg".toMediaTypeOrNull(), imageBytes)
            val multipartBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", "$documentType.jpg", fileBody)
                .addFormDataPart("upload_preset", uploadPreset)
                .addFormDataPart("folder", if (isVehiclePhoto) "driver_vehicles/$uid" else "driver_kyc/$uid")
                .build()
            val request = Request.Builder()
                .url("https://api.cloudinary.com/v1_1/$cloudName/image/upload")
                .post(multipartBody)
                .build()

            var lastError: Exception? = null
            for (attempt in 1..2) {
                try {
                    val secureUrl = sharedUploadClient.newCall(request).execute().use { response ->
                        val responseBody = response.body?.string().orEmpty()
                        val json = if (responseBody.isBlank()) JSONObject() else JSONObject(responseBody)
                        if (!response.isSuccessful) {
                            val cloudError = json.optJSONObject("error")?.optString("message")
                                ?.takeIf { it.isNotBlank() }
                                ?: response.header("X-Cld-Error").orEmpty()
                            val friendly = when {
                                cloudError.contains("Unknown API key", ignoreCase = true) ->
                                    "رفض Cloudinary رفع الصورة (Unknown API key): تأكد أن upload_preset مضبوط كـ Unsigned ومطابق لقيم Secrets."
                                response.code == 404 || cloudError.contains("not found", ignoreCase = true) ->
                                    "تعذر العثور على خدمة/إعدادات رفع الصور في Cloudinary (cloud=$cloudName, preset=$uploadPreset). راجع إعدادات Secrets."
                                else ->
                                    cloudError.ifBlank { "تعذر رفع المستند (${response.code})" }
                            }
                            if (response.code in 500..599 && attempt == 1) {
                                throw IOException("RETRY:$friendly")
                            }
                            throw IOException(friendly)
                        }
                        json.optString("secure_url").takeIf { it.startsWith("https://") }
                            ?: throw IOException("لم تُرجع خدمة الصور رابطاً آمناً")
                    }
                    return@withContext Result.success(secureUrl)
                } catch (e: IOException) {
                    lastError = e
                    val retryable = attempt == 1 && (
                        e.message?.startsWith("RETRY:") == true ||
                            e is java.net.SocketTimeoutException ||
                            e is java.net.UnknownHostException
                        )
                    if (!retryable) throw if (e.message?.startsWith("RETRY:") == true) IOException(e.message?.removePrefix("RETRY:")) else e
                    kotlinx.coroutines.delay(900L)
                }
            }
            Result.failure(lastError ?: IOException("تعذر رفع الصورة، حاول مرة أخرى"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadUserProfilePhoto(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val rawMime = context.contentResolver.getType(uri)?.lowercase(Locale.ROOT)
            if (rawMime != null && rawMime !in ALLOWED_IMAGE_MIME_TYPES) {
                throw IOException("نوع الملف غير مدعوم. يرجى اختيار صورة JPG أو PNG أو WebP.")
            }

            val rawCloud = com.example.BuildConfig.CLOUDINARY_CLOUD_NAME.trim()
            val rawPreset = com.example.BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim()
            val cloudName = if (
                rawCloud.isBlank() ||
                rawCloud.contains("your_") ||
                rawCloud.equals("elfayomy", ignoreCase = true)
            ) "pqmibwen" else rawCloud
            val uploadPreset = if (rawPreset.isBlank() || rawPreset.contains("your_")) "elfayomy" else rawPreset

            val imageBytes = readAndCompressImage(uri)
            val fileBody = okhttp3.RequestBody.create("image/jpeg".toMediaTypeOrNull(), imageBytes)
            val multipartBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", "avatar_${System.currentTimeMillis()}.jpg", fileBody)
                .addFormDataPart("upload_preset", uploadPreset)
                .addFormDataPart("folder", "resident_profiles/$uid")
                .build()
            val request = Request.Builder()
                .url("https://api.cloudinary.com/v1_1/$cloudName/image/upload")
                .post(multipartBody)
                .build()

            val secureUrl = sharedUploadClient.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                val json = if (responseBody.isBlank()) JSONObject() else JSONObject(responseBody)
                if (!response.isSuccessful) {
                    val cloudError = json.optJSONObject("error")?.optString("message")
                        ?.takeIf { it.isNotBlank() }
                        ?: response.header("X-Cld-Error").orEmpty()
                    throw IOException(cloudError.ifBlank { "تعذر رفع الصورة الشخصية (${response.code})" })
                }
                json.optString("secure_url").takeIf { it.startsWith("https://") }
                    ?: throw IOException("لم تُرجع خدمة الصور رابطاً آمناً")
            }
            Result.success(secureUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun handleStreamError(error: Throwable, path: String, activeUid: String): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == activeUid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        return firestoreError ?: error
    }

    fun observeProfile(userId: String): Flow<ResidentProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "تعارض في هوية المستخدم" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            ResidentProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    throw handleStreamError(error, path, uid)
                }
        )
    }

    fun observeRides(userId: String): Flow<List<RideBooking>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "تعارض في هوية المستخدم" }
        val path = "users/$uid/rides"
        emitAll(
            db.collection("users").document(uid).collection("rides")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { document ->
                        val ride = document.toObject(
                            RideBooking::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: return@mapNotNull null
                        if (ride.statusEnum in setOf(RideStatus.SEARCHING, RideStatus.ASSIGNED, RideStatus.ARRIVED)) {
                            val pin = runCatching {
                                document.reference.collection("private").document("pickup_pin")
                                    .get().await().getString("code")
                            }.getOrNull().orEmpty()
                            ride.copy(pickupPin = pin)
                        } else ride.copy(pickupPin = "")
                    }
                }
                .catch { error ->
                    throw handleStreamError(error, path, uid)
                }
        )
    }

    suspend fun expireSearchingRideIfTimedOut(ride: RideBooking): Result<Boolean> = try {
        val uid = requireUserId()
        check(ride.userId == uid) { "لا يمكن إنهاء طلب مستخدم آخر" }
        val ref = db.collection("users").document(uid).collection("rides").document(ride.id)
        val expired = db.runTransaction { tx ->
            val current = tx.get(ref)
            if (current.getString("status") != RideStatus.SEARCHING.wireValue) return@runTransaction false
            val createdAtMs = current.getTimestamp("createdAt")?.toDate()?.time ?: return@runTransaction false
            if (System.currentTimeMillis() - createdAtMs < SEARCHING_RIDE_MAX_AGE_MS) return@runTransaction false
            tx.update(ref, mapOf(
                "status" to RideStatus.NO_DRIVERS_AVAILABLE.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            ))
            true
        }.await()
        Result.success(expired)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private suspend fun resolveDriverDocId(uid: String): String {
        val claimDriverId = runCatching {
            auth.currentUser?.getIdToken(false)?.await()?.claims?.get("driverId") as? String
        }.getOrNull()?.takeIf { it.isNotBlank() }
        if (claimDriverId != null) return claimDriverId

        val linkedId = runCatching {
            db.collection("users").document(uid)
                .collection("driverApplications").document("current")
                .get().await().getString("linkedDriverId")
        }.getOrNull()?.takeIf { it.isNotBlank() }
        return linkedId ?: uid
    }

    fun observeDriverRides(driverId: String): Flow<List<RideBooking>> = flow {
        val uid = requireUserId()
        check(uid == driverId) { "تعارض في هوية السائق" }
        val resolvedDriverId = resolveDriverDocId(uid)
        emitAll(
            db.collectionGroup("rides")
                .whereEqualTo("driverId", resolvedDriverId)
                .limit(40)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            RideBooking::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.let { parsed ->
                            val fallbackUserId = doc.reference.parent.parent?.id.orEmpty()
                            parsed.copy(
                                id = parsed.id.ifBlank { doc.id },
                                userId = parsed.userId.ifBlank { fallbackUserId }
                            )
                        }
                    }
                }
                .catch { error -> throw handleStreamError(error, "users/*/rides", uid) }
        )
    }

    fun observeFleetDrivers(): Flow<List<ShuttleDriver>> = flow {
        val uid = requireUserId()
        emitAll(db.collection("public_drivers")
            .snapshots()
            .map { snapshot ->
                val now = System.currentTimeMillis()
                snapshot.documents.mapNotNull { document ->
                    document.toObject(ShuttleDriver::class.java)?.copy(id = document.id)
                }.filter { driver -> now - driver.locationUpdatedAt in 0..DRIVER_LOCATION_STALE_AFTER_MS }
            }
            .catch { error -> throw handleStreamError(error, "public_drivers", uid) })
    }

    fun observeDriverOnline(uid: String): Flow<Boolean> = flow {
        check(requireUserId() == uid)
        val resolvedDriverId = resolveDriverDocId(uid)
        emitAll(db.collection("drivers").document(resolvedDriverId).snapshots()
            .map { it.getString("status") in setOf("available", "busy") })
    }

    fun observeDriverProfile(uid: String): Flow<ShuttleDriver?> = flow {
        check(requireUserId() == uid)
        val resolvedDriverId = resolveDriverDocId(uid)
        emitAll(
            db.collection("drivers").document(resolvedDriverId).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) snapshot.toObject(ShuttleDriver::class.java) else null
                }
        )
    }

    fun observeSearchingRides(): Flow<List<RideBooking>> = flow {
        requireUserId()
        emitAll(
            db.collectionGroup("rides")
                .whereEqualTo("status", RideStatus.SEARCHING.wireValue)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    val cutoffMs = System.currentTimeMillis() - SEARCHING_RIDE_MAX_AGE_MS
                    snapshot.toObjects(
                        RideBooking::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { ride ->
                        val createdMs = ride.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        createdMs >= cutoffMs
                    }
                }
        )
    }

    suspend fun acceptRideRequest(ride: RideBooking): Result<Unit> = try {
        val uid = requireUserId()
        // Use cached token first for low latency; refresh and retry once only on PERMISSION_DENIED.
        auth.currentUser?.getIdToken(false)?.await()
        val resolvedDriverId = resolveDriverDocId(uid)
        refreshDriverLocationIfStale(uid, resolvedDriverId)
        val driverRef = db.collection("drivers").document(resolvedDriverId)
        val preDriverSnap = driverRef.get().await()
        if (preDriverSnap.getString("status") == "busy") {
            val activeDriverRidesSnap = db.collectionGroup("rides")
                .whereEqualTo("driverId", resolvedDriverId)
                .whereIn("status", listOf(RideStatus.ASSIGNED.wireValue, RideStatus.ARRIVED.wireValue, RideStatus.IN_PROGRESS.wireValue))
                .limit(1)
                .get()
                .await()
            if (activeDriverRidesSnap.isEmpty) {
                driverRef.update(mapOf("status" to "available", "updatedAt" to System.currentTimeMillis())).await()
                runCatching { syncPublicDriver(resolvedDriverId) }
            }
        }
        val rideRef = db.collection("users").document(ride.userId).collection("rides").document(ride.id)
        suspend fun executeAcceptTransaction() {
            db.runTransaction { tx ->
                val driverSnap = tx.get(driverRef)
                val rideSnap = tx.get(rideRef)
                check(driverSnap.getString("verificationStatus") == "approved") { "حساب السائق غير مفعل" }
                check(driverSnap.getString("status") == "available") { "يجب أن تكون متاحاً لقبول الرحلة" }
                check(System.currentTimeMillis() - (driverSnap.getLong("locationUpdatedAt") ?: 0L) in 0..DRIVER_LOCATION_STALE_AFTER_MS) {
                    "موقعك غير محدث. فعّل الموقع وحاول مرة أخرى"
                }
                check(rideSnap.getString("status") == RideStatus.SEARCHING.wireValue) { "تم إسناد هذه الرحلة لسائق آخر" }
                val declinedDriverIds = (rideSnap.get("declinedDriverIds") as? List<*>).orEmpty()
                    .filterIsInstance<String>()
                check(resolvedDriverId !in declinedDriverIds) { "سبق أن اعتذرت عن هذا الطلب" }
                val offeredDriver = rideSnap.getString("targetDriverId")
                val offerExpiresAt = rideSnap.getTimestamp("targetDriverExpiresAt")?.toDate()?.time
                check(offeredDriver.isNullOrBlank() || offeredDriver == resolvedDriverId ||
                    (offerExpiresAt != null && offerExpiresAt <= System.currentTimeMillis())) {
                    "هذا الطلب موجّه إلى عربية أخرى"
                }
                val driver = driverSnap.toObject(ShuttleDriver::class.java) ?: error("بيانات السائق غير مكتملة")
                val assignedVehicleId = driverSnap.getString("activeVehicleId")?.takeIf { it.isNotBlank() }
                tx.update(
                    rideRef,
                    mapOf(
                        "status" to RideStatus.ASSIGNED.wireValue,
                        "driverId" to resolvedDriverId,
                        "driverName" to driver.fullName.ifBlank { "سائق الفيومي" }.take(80),
                        "vehiclePlate" to driver.plateNumber.take(30),
                        "vehicleModel" to "${driver.vehicleModel} • عربية ${driver.carNumber}".take(60),
                        "driverLat" to driver.lat.coerceIn(-90.0, 90.0),
                        "driverLng" to driver.lng.coerceIn(-180.0, 180.0),
                        "driverLocationUpdatedAt" to FieldValue.serverTimestamp(),
                        "vehicleId" to assignedVehicleId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    driverRef,
                    mapOf(
                        "status" to "busy",
                        "currentGateId" to null,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
            }.await()
        }
        try {
            executeAcceptTransaction()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                auth.currentUser?.getIdToken(true)?.await()
                executeAcceptTransaction()
            } else throw e
        }
        DriverLocationService.setPinnedGate(context, null)
        // Keep the public fleet card in sync without failing an already-accepted ride.
        runCatching { syncPublicDriver(resolvedDriverId) }
            .onFailure { Log.w("ShuttleRepository", "Could not sync public driver after accepting ride", it) }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun declineRideRequest(ride: RideBooking): Result<Unit> = try {
        val uid = requireUserId()
        auth.currentUser?.getIdToken(false)?.await()
        val driverId = resolveDriverDocId(uid)
        val ref = db.collection("users").document(ride.userId).collection("rides").document(ride.id)
        suspend fun executeDeclineTransaction() {
            db.runTransaction { tx ->
                val current = tx.get(ref)
                check(current.getString("status") == RideStatus.SEARCHING.wireValue) { "الطلب لم يعد قيد البحث" }
                val currentTarget = current.getString("targetDriverId")
                val expiresAt = current.getTimestamp("targetDriverExpiresAt")?.toDate()?.time
                check(currentTarget.isNullOrBlank() || currentTarget == driverId ||
                    (expiresAt != null && expiresAt <= System.currentTimeMillis())) {
                    "هذا الطلب موجه إلى سائق آخر"
                }
                val declinedIds = (current.get("declinedDriverIds") as? List<*>).orEmpty()
                    .filterIsInstance<String>()
                    .toMutableList()
                if (driverId in declinedIds) return@runTransaction
                check(declinedIds.size < MAX_DECLINED_DRIVERS_PER_RIDE) {
                    "وصل الطلب إلى الحد الأقصى من محاولات الرفض. اطلب من الراكب إنشاء طلب جديد."
                }
                declinedIds += driverId
                tx.update(ref, mapOf(
                    "declinedDriverIds" to declinedIds,
                    "targetDriverId" to null,
                    "targetDriverExpiresAt" to null,
                    "nearestDriverId" to null,
                    "vehicleId" to null,
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
            }.await()
        }
        try {
            executeDeclineTransaction()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                auth.currentUser?.getIdToken(true)?.await()
                executeDeclineTransaction()
            } else throw e
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseFirestoreException) {
        val message = if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            "تعذر تسجيل الرفض (صلاحيات Firestore). تأكد أن السائق معتمد وحالته متاح وأن قواعد Firestore محدّثة."
        } else {
            e.localizedMessage ?: "تعذر رفض الطلب حالياً"
        }
        Result.failure(IllegalStateException(message, e))
    } catch (e: Exception) {
        Result.failure(e)
    }

    @SuppressLint("MissingPermission")
    private suspend fun refreshDriverLocationIfStale(uid: String, resolvedDriverId: String) {
        val driverRef = db.collection("drivers").document(resolvedDriverId)
        val driverSnap = driverRef.get().await()
        fun hasFreshStoredLocation(snapshot: com.google.firebase.firestore.DocumentSnapshot): Boolean {
            val age = System.currentTimeMillis() - (snapshot.getLong("locationUpdatedAt") ?: 0L)
            val lat = snapshot.getDouble("lat")
            val lng = snapshot.getDouble("lng")
            return age in 0..DRIVER_LOCATION_STALE_AFTER_MS && lat != null && lng != null &&
                lat.isFinite() && lng.isFinite() && lat in -90.0..90.0 && lng in -180.0..180.0 &&
                (lat != 0.0 || lng != 0.0)
        }
        if (hasFreshStoredLocation(driverSnap)) return

        val freshLoc = fetchFreshDeviceLocation()
        val heading = if (freshLoc.hasBearing()) freshLoc.bearing else 0f
        val publishResult = publishDriverLocation(uid, freshLoc.latitude, freshLoc.longitude, heading)
        if (publishResult.isFailure) {
            throw (publishResult.exceptionOrNull()
                ?: IllegalStateException("تعذر حفظ موقعك الحالي. تحقق من الاتصال وحاول مرة أخرى."))
        }
        val savedSnapshot = driverRef.get().await()
        check(hasFreshStoredLocation(savedSnapshot)) {
            "تم تحديد موقعك لكن لم يصل تحديثه للخادم. تحقق من الإنترنت ثم أعد المحاولة."
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchFreshDeviceLocation(): Location {
        val appCtx = context.applicationContext
        val hasFine = ContextCompat.checkSelfPermission(appCtx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(appCtx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        check(hasFine || hasCoarse) { "إذن الموقع غير مفعّل للتطبيق. اسمح بالوصول للموقع ثم حاول مرة أخرى." }

        val lm = appCtx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val gpsEnabled = lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true
        val netEnabled = lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
        check(gpsEnabled || netEnabled) { "خدمة تحديد الموقع مقفولة على الهاتف. فعّل GPS وحاول مرة أخرى." }

        val fusedClient = LocationServices.getFusedLocationProviderClient(appCtx)
        val cts = CancellationTokenSource()
        var freshLoc: Location? = withTimeoutOrNull(8_000L) {
            runCatching {
                fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
            }.getOrNull()
        }
        if (freshLoc == null) {
            cts.cancel()
            val balancedCts = CancellationTokenSource()
            freshLoc = withTimeoutOrNull(6_000L) {
                runCatching {
                    fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, balancedCts.token).await()
                }.getOrNull()
            }
            balancedCts.cancel()
        }
        if (freshLoc == null) {
            freshLoc = runCatching { fusedClient.lastLocation.await() }.getOrNull()
                ?.takeIf { System.currentTimeMillis() - it.time in 0..(DRIVER_LOCATION_STALE_AFTER_MS * 2) }
        }
        check(freshLoc != null) {
            "إذن الموقع موجود، لكن الهاتف لم يحدد موقعاً حديثاً بعد. فعّل GPS وانتظر ثوانٍ ثم أعد المحاولة."
        }
        check(
            freshLoc.latitude.isFinite() && freshLoc.longitude.isFinite() &&
                freshLoc.latitude in -90.0..90.0 && freshLoc.longitude in -180.0..180.0 &&
                (freshLoc.latitude != 0.0 || freshLoc.longitude != 0.0)
        ) { "تعذر الحصول على إحداثيات صحيحة من الهاتف. أعد المحاولة بعد تحديث GPS." }
        check(!freshLoc.hasAccuracy() || freshLoc.accuracy <= 500f) {
            "إشارة GPS ضعيفة حالياً. انتقل لمكان مفتوح وانتظر تحسن دقة الموقع ثم أعد المحاولة."
        }
        return freshLoc
    }

    suspend fun markDriverArrived(ride: RideBooking): Result<Unit> = try {
        val uid = requireUserId()
        val resolvedDriverId = resolveDriverDocId(uid)
        require(ride.driverId == resolvedDriverId || ride.driverId == uid) { "هذه الرحلة غير مسندة إلى حسابك" }
        val ref = db.collection("users").document(ride.userId).collection("rides").document(ride.id)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            check(snap.getString("driverId") == resolvedDriverId || snap.getString("driverId") == uid)
            check(snap.getString("status") == RideStatus.ASSIGNED.wireValue) { "الحالة الحالية لا تسمح بتأكيد الوصول" }
            tx.update(
                ref,
                mapOf(
                    "status" to RideStatus.ARRIVED.wireValue,
                    "arrivedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun cancelDriverRide(ride: RideBooking): Result<Boolean> = try {
        val uid = requireUserId()
        val resolvedDriverId = resolveDriverDocId(uid)
        require(ride.driverId == resolvedDriverId || ride.driverId == uid) { "هذه الرحلة غير مسندة إلى حسابك" }
        val ref = db.collection("users").document(ride.userId).collection("rides").document(ride.id)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            val assignedId = snap.getString("driverId")
            check(assignedId == resolvedDriverId || assignedId == uid)
            val current = snap.getString("status")
            check(current in setOf(RideStatus.ASSIGNED.wireValue, RideStatus.ARRIVED.wireValue, RideStatus.IN_PROGRESS.wireValue))
            val updates = mutableMapOf<String, Any>(
                "status" to RideStatus.CANCELLED.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (current == RideStatus.ARRIVED.wireValue) {
                val arrivedAt = snap.getTimestamp("arrivedAt")
                updates["waitingDurationSeconds"] = arrivedAt?.let {
                    ((System.currentTimeMillis() - it.toDate().time) / 1_000L).coerceIn(0L, 86_400L)
                } ?: 0L
            }
            tx.update(ref, updates)
        }.await()

        // Cancel the rider's booking first. Updating driver availability and its public
        // mirror are follow-up operations and must not make a successful cancellation
        // look like a permission-denied ride write.
        val availabilityUpdated = runCatching {
            db.collection("drivers").document(resolvedDriverId).update(
                mapOf("status" to "available", "updatedAt" to System.currentTimeMillis())
            ).await()
            runCatching { syncPublicDriver(resolvedDriverId) }
                .onFailure { Log.w("ShuttleRepository", "Could not refresh public driver after ride cancellation", it) }
            true
        }.onFailure {
            Log.w("ShuttleRepository", "Ride cancelled, but driver availability could not be updated", it)
        }.getOrDefault(false)
        Result.success(availabilityUpdated)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun releaseDriverBusyIfIdle(uid: String): Result<Boolean> = try {
        require(uid == requireUserId())
        val resolvedDriverId = resolveDriverDocId(uid)
        val driverRef = db.collection("drivers").document(resolvedDriverId)
        val snap = driverRef.get().await()
        if (snap.getString("status") == "busy") {
            val activeSnap = db.collectionGroup("rides")
                .whereEqualTo("driverId", resolvedDriverId)
                .whereIn("status", listOf(RideStatus.ASSIGNED.wireValue, RideStatus.ARRIVED.wireValue, RideStatus.IN_PROGRESS.wireValue))
                .limit(1)
                .get()
                .await()
            if (activeSnap.isEmpty) {
                driverRef.update(
                    mapOf("status" to "available", "updatedAt" to System.currentTimeMillis())
                ).await()
                runCatching { syncPublicDriver(resolvedDriverId) }
                Result.success(true)
            } else {
                Result.success(false)
            }
        } else {
            Result.success(false)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateDriverGateQueue(uid: String, gateId: String?): Result<Pair<Double, Double>?> = try {
        require(uid == requireUserId())
        val resolvedDriverId = resolveDriverDocId(uid)
        val normalizedGateId = gateId?.takeIf { it == "gate_2" || it == "gate_3" }
        val gateCoords: Pair<Double, Double>? = when (normalizedGateId) {
            "gate_2" -> 29.9718 to 31.0468
            "gate_3" -> 29.9727 to 31.0365
            else -> null
        }
        DriverLocationService.setPinnedGate(context, normalizedGateId)
        val now = System.currentTimeMillis()
        if (gateCoords != null && normalizedGateId != null) {
            val gateUpdates = mapOf(
                "currentGateId" to normalizedGateId,
                "lat" to gateCoords.first,
                "lng" to gateCoords.second,
                "heading" to 0.0,
                "locationUpdatedAt" to now,
                "updatedAt" to now
            )
            db.collection("drivers").document(resolvedDriverId).update(gateUpdates).await()
            runCatching { syncPublicDriver(resolvedDriverId) }
            Result.success(gateCoords)
        } else {
            db.collection("drivers").document(resolvedDriverId).update(
                mapOf(
                    "currentGateId" to null,
                    "updatedAt" to now
                )
            ).await()
            val liveCoords = runCatching {
                val loc = fetchFreshDeviceLocation()
                val heading = if (loc.hasBearing()) loc.bearing else 0f
                publishDriverLocation(uid, loc.latitude, loc.longitude, heading)
                loc.latitude to loc.longitude
            }.getOrNull()
            if (liveCoords == null) {
                runCatching { syncPublicDriver(resolvedDriverId) }
            }
            Result.success(liveCoords)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateOnboardPassengerCount(uid: String, count: Int): Result<Unit> = try {
        require(uid == requireUserId())
        val resolvedDriverId = resolveDriverDocId(uid)
        val clamped = count.coerceIn(0, 4)
        db.collection("drivers").document(resolvedDriverId).update(
            mapOf(
                "onboardPassengerCount" to clamped,
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeMyRideRatings(uid: String): Flow<List<RideRating>> = flow {
        requireUserId()
        emitAll(
            db.collection("ride_ratings")
                .whereEqualTo("residentId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RideRating::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
        )
    }

    fun observeAdminRideRatings(): Flow<List<RideRating>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("ride_ratings")
                .limit(300)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        runCatching {
                            val createdRaw = doc.get(
                                "createdAt",
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                            val createdTimestamp = when (createdRaw) {
                                is com.google.firebase.Timestamp -> createdRaw
                                is Number -> {
                                    val ms = createdRaw.toLong()
                                    com.google.firebase.Timestamp(ms / 1000L, ((ms % 1000L) * 1_000_000L).toInt())
                                }
                                else -> null
                            }
                            RideRating(
                                id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id,
                                rideId = doc.getString("rideId")?.takeIf { it.isNotBlank() } ?: doc.id,
                                residentId = doc.getString("residentId").orEmpty(),
                                residentName = doc.getString("residentName").orEmpty(),
                                driverId = doc.getString("driverId").orEmpty(),
                                driverName = doc.getString("driverName").orEmpty(),
                                carNumber = doc.getString("carNumber").orEmpty(),
                                pickupName = doc.getString("pickupName").orEmpty(),
                                destinationName = doc.getString("destinationName").orEmpty(),
                                stars = (doc.get("stars") as? Number)?.toInt()?.coerceIn(1, 5) ?: 5,
                                comment = doc.getString("comment").orEmpty(),
                                lowRatingReason = doc.getString("lowRatingReason").orEmpty(),
                                createdAt = createdTimestamp
                            )
                        }.getOrNull()
                    }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    throw handleStreamError(error, "ride_ratings", uid)
                }
        )
    }

    suspend fun submitRideRating(
        ride: RideBooking,
        residentName: String,
        stars: Int,
        comment: String,
        lowRatingReason: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val clampedStars = stars.coerceIn(1, 5)
        val trimmedComment = comment.trim().take(500)
        val trimmedReason = lowRatingReason.trim().take(500)
        require(clampedStars > 2 || trimmedReason.length >= 3) {
            "يرجى توضيح سبب التقييم المنخفض (3 أحرف على الأقل)"
        }
        val driverId = ride.driverId?.takeIf { it.isNotBlank() }
            ?: error("لا توجد بيانات كابتن مرتبطة بهذه الرحلة")
        val carNumber = ride.vehicleModel?.let { Regex("\\d+").find(it)?.value }.orEmpty()
        val docRef = db.collection("ride_ratings").document(ride.id)
        docRef.set(
            mapOf(
                "id" to ride.id,
                "rideId" to ride.id,
                "residentId" to uid,
                "residentName" to residentName.trim().ifBlank { "ساكن دريم لاند" }.take(100),
                "driverId" to driverId,
                "driverName" to ride.driverName.orEmpty().ifBlank { "كابتن الفيومي" }.take(100),
                "carNumber" to carNumber.take(24),
                "pickupName" to ride.pickupName.take(160),
                "destinationName" to ride.destinationName.take(160),
                "stars" to clampedStars,
                "comment" to trimmedComment,
                "lowRatingReason" to trimmedReason,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "ride_ratings/${ride.id}")
        Result.failure(e)
    }

    private fun DocumentSnapshot.extractEstimatedTimestamp(field: String): com.google.firebase.Timestamp? {
        val raw = get(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        return when (raw) {
            is com.google.firebase.Timestamp -> raw
            is Number -> {
                val ms = raw.toLong()
                com.google.firebase.Timestamp(ms / 1000L, ((ms % 1000L) * 1_000_000L).toInt())
            }
            else -> null
        }
    }

    suspend fun registerCurrentFcmToken(token: String) {
        val uid = auth.currentUser?.uid ?: return
        if (token.isBlank()) return
        ElfayoumiFirebaseMessagingService.syncFcmToken(
            db = db,
            uid = uid,
            token = token,
            deviceId = DeviceBindingManager.getOrCreateDeviceId(context)
        )
    }

    fun observeRideMessages(
        rideOwnerUid: String,
        rideId: String,
        pageLimit: Int = 60
    ): Flow<Pair<List<RideChatMessage>, Boolean>> = flow {
        val uid = requireUserId()
        if (rideOwnerUid.isBlank() || rideId.isBlank()) {
            emit(emptyList<RideChatMessage>() to false)
            return@flow
        }
        val clampedLimit = pageLimit.coerceIn(30, 500)
        emitAll(
            db.collection("users").document(rideOwnerUid)
                .collection("rides").document(rideId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(clampedLimit.toLong())
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.documents.mapNotNull { doc ->
                        runCatching {
                            RideChatMessage(
                                id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id,
                                rideId = doc.getString("rideId")?.takeIf { it.isNotBlank() } ?: rideId,
                                senderId = doc.getString("senderId").orEmpty(),
                                receiverId = doc.getString("receiverId").orEmpty(),
                                senderRole = doc.getString("senderRole").orEmpty(),
                                senderName = doc.getString("senderName").orEmpty(),
                                text = doc.getString("text").orEmpty(),
                                messageType = doc.getString("messageType")?.ifBlank { "text" } ?: "text",
                                status = doc.getString("status")?.ifBlank { "sent" } ?: "sent",
                                clientMsgId = doc.getString("clientMsgId").orEmpty(),
                                deliveredAt = doc.extractEstimatedTimestamp("deliveredAt"),
                                readAt = doc.extractEstimatedTimestamp("readAt"),
                                createdAt = doc.extractEstimatedTimestamp("createdAt")
                            )
                        }.getOrNull()
                    }.sortedWith(
                        compareBy<RideChatMessage> { msg ->
                            msg.createdAt?.toDate()?.time ?: Long.MAX_VALUE
                        }.thenBy { it.id }
                    )
                    list to (snapshot.size() >= clampedLimit)
                }
                .catch { error ->
                    throw handleStreamError(error, "users/$rideOwnerUid/rides/$rideId/messages", uid)
                }
        )
    }

    fun observeTypingStatus(rideOwnerUid: String, rideId: String): Flow<List<ChatTypingStatus>> = flow {
        val uid = requireUserId()
        if (rideOwnerUid.isBlank() || rideId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").document(rideOwnerUid)
                .collection("rides").document(rideId)
                .collection("typing")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        runCatching {
                            ChatTypingStatus(
                                userId = doc.getString("userId")?.takeIf { it.isNotBlank() } ?: doc.id,
                                userRole = doc.getString("userRole").orEmpty(),
                                isTyping = doc.getBoolean("isTyping") ?: false,
                                lastTypingAt = doc.extractEstimatedTimestamp("lastTypingAt")
                            )
                        }.getOrNull()
                    }
                }
                .catch { error ->
                    throw handleStreamError(error, "users/$rideOwnerUid/rides/$rideId/typing", uid)
                }
        )
    }

    suspend fun setTypingStatus(
        rideOwnerUid: String,
        rideId: String,
        userRole: String,
        isTyping: Boolean
    ) {
        val uid = auth.currentUser?.uid ?: return
        if (rideOwnerUid.isBlank() || rideId.isBlank()) return
        val normalizedRole = if (userRole == "driver") "driver" else "passenger"
        runCatching {
            val typingRef = db.collection("users").document(rideOwnerUid)
                .collection("rides").document(rideId)
                .collection("typing").document(uid)
            if (isTyping) {
                typingRef.set(
                    mapOf(
                        "userId" to uid,
                        "userRole" to normalizedRole,
                        "isTyping" to true,
                        "lastTypingAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                typingRef.delete().await()
            }
        }
    }

    suspend fun markMessagesDelivered(
        rideOwnerUid: String,
        rideId: String,
        messages: List<RideChatMessage>
    ) {
        if (rideOwnerUid.isBlank() || rideId.isBlank() || messages.isEmpty()) return
        runCatching {
            val messagesCol = db.collection("users").document(rideOwnerUid)
                .collection("rides").document(rideId)
                .collection("messages")
            val batch = db.batch()
            var hasWrites = false
            messages.take(30).forEach { msg ->
                if (msg.status == "sent" && msg.deliveredAt == null && msg.id.isNotBlank()) {
                    batch.update(
                        messagesCol.document(msg.id),
                        mapOf(
                            "status" to "delivered",
                            "deliveredAt" to FieldValue.serverTimestamp()
                        )
                    )
                    hasWrites = true
                }
            }
            if (hasWrites) batch.commit().await()
        }
    }

    suspend fun markMessagesRead(
        rideOwnerUid: String,
        rideId: String,
        messages: List<RideChatMessage>,
        readerRole: String
    ) {
        if (rideOwnerUid.isBlank() || rideId.isBlank()) return
        runCatching {
            val rideRef = db.collection("users").document(rideOwnerUid)
                .collection("rides").document(rideId)
            val messagesCol = rideRef.collection("messages")
            val batch = db.batch()
            var hasWrites = false
            messages.take(40).forEach { msg ->
                if (msg.status != "read" && msg.readAt == null && msg.id.isNotBlank()) {
                    val updates = mutableMapOf<String, Any>(
                        "status" to "read",
                        "readAt" to FieldValue.serverTimestamp()
                    )
                    if (msg.deliveredAt == null) {
                        updates["deliveredAt"] = FieldValue.serverTimestamp()
                    }
                    batch.update(messagesCol.document(msg.id), updates)
                    hasWrites = true
                }
            }
            val unreadField = if (readerRole == "driver") "driverUnreadCount" else "passengerUnreadCount"
            batch.set(
                rideRef.collection("chat").document("summary"),
                mapOf(
                    "rideId" to rideId,
                    unreadField to 0,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
            batch.commit().await()
        }
    }

    suspend fun sendRideMessage(
        ride: RideBooking,
        senderRole: String,
        senderName: String,
        text: String,
        clientMsgId: String = "",
        messageType: String = "text"
    ): Result<String> = try {
        val uid = requireUserId()
        val trimmedText = text.trim().take(400)
        require(trimmedText.isNotBlank()) { "اكتب رسالة قبل الإرسال" }
        val resolvedRideOwnerUid = ride.userId.ifBlank {
            if (senderRole == "passenger") uid else ""
        }
        require(resolvedRideOwnerUid.isNotBlank() && ride.id.isNotBlank()) {
            "بيانات الرحلة غير مكتملة؛ تعذر تحديد المحادثة."
        }
        val normalizedRole = if (senderRole == "driver") "driver" else "passenger"
        val resolvedName = senderName.trim().ifBlank {
            if (normalizedRole == "driver") "الكابتن" else "الراكب"
        }.take(80)
        val resolvedReceiverId = if (normalizedRole == "driver") {
            resolvedRideOwnerUid
        } else {
            ride.driverId.orEmpty()
        }
        val sanitizedClientId = clientMsgId.trim()
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(100)
        val messagesCol = db.collection("users").document(resolvedRideOwnerUid)
            .collection("rides").document(ride.id)
            .collection("messages")
        val msgRef = if (sanitizedClientId.isNotBlank()) {
            messagesCol.document(sanitizedClientId)
        } else {
            messagesCol.document()
        }
        val payload = hashMapOf<String, Any>(
            "id" to msgRef.id,
            "rideId" to ride.id,
            "senderId" to uid,
            "senderRole" to normalizedRole,
            "senderName" to resolvedName,
            "text" to trimmedText,
            "messageType" to if (messageType in setOf("text", "quick_reply", "system")) messageType else "text",
            "status" to "sent",
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (resolvedReceiverId.isNotBlank()) {
            payload["receiverId"] = resolvedReceiverId.take(128)
        }
        if (sanitizedClientId.isNotBlank()) {
            payload["clientMsgId"] = sanitizedClientId
        }
        try {
            msgRef.set(payload).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                auth.currentUser?.getIdToken(true)?.await()
                msgRef.set(payload).await()
            } else {
                throw e
            }
        }
        // Best-effort clear own typing state immediately
        runCatching {
            db.collection("users").document(resolvedRideOwnerUid)
                .collection("rides").document(ride.id)
                .collection("typing").document(uid)
                .delete().await()
        }
        Result.success(msgRef.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseFirestoreException) {
        Log.e("ShuttleRepository", "sendRideMessage failed (${e.code})", e)
        val friendly = when (e.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "لا تملك صلاحية إرسال الرسالة لهذه الرحلة. تأكد أن الرحلة نشطة وحسابك مسجل بشكل صحيح."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "لا يوجد اتصال بالخادم حالياً. تحقق من الإنترنت وحاول مرة أخرى."
            else -> e.localizedMessage ?: "تعذر إرسال الرسالة"
        }
        Result.failure(IOException(friendly, e))
    } catch (e: Exception) {
        Log.e("ShuttleRepository", "sendRideMessage unexpected failure", e)
        Result.failure(e)
    }

    suspend fun updateDriverRideStatus(ride: RideBooking, status: RideStatus): Result<Unit> = try {
        val uid = requireUserId()
        val resolvedDriverId = resolveDriverDocId(uid)
        require(status == RideStatus.COMPLETED) { "بدء الرحلة يحتاج إلى التحقق من رمز الراكب على الخادم" }
        require(ride.driverId == resolvedDriverId || ride.driverId == uid) { "هذه الرحلة غير مسندة إلى حسابك" }
        val ref = db.collection("users").document(ride.userId).collection("rides").document(ride.id)
        db.runTransaction { tx ->
            val snapshot = tx.get(ref)
            val assignedId = snapshot.getString("driverId")
            check(assignedId == resolvedDriverId || assignedId == uid)
            check(snapshot.getString("status") == RideStatus.IN_PROGRESS.wireValue)
            val updates = mutableMapOf<String, Any>(
                "status" to status.wireValue,
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )
            if (status == RideStatus.COMPLETED) updates["fareCollected"] = true
            tx.update(ref, updates)
            if (status == RideStatus.COMPLETED) {
                tx.update(db.collection("drivers").document(resolvedDriverId), "status", "available", "updatedAt", System.currentTimeMillis())
            }
        }.await()
        if (status == RideStatus.COMPLETED) {
            runCatching { syncPublicDriver(resolvedDriverId) }
                .onFailure { Log.w("ShuttleRepository", "Could not sync public driver after completing ride", it) }
            runCatching { dispatchPendingRidesTo(resolvedDriverId) }
        }
        Result.success(Unit)
    } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }

    suspend fun startRideWithPin(ride: RideBooking, pin: String): Result<Unit> {
        if (!pin.matches(Regex("^[0-9]{4}$"))) return Result.failure(IllegalArgumentException("أدخل رمز الراكب المكوّن من 4 أرقام"))
        return try {
            val uid = requireUserId()
            val driverId = resolveDriverDocId(uid)
            require(ride.id.isNotBlank() && ride.userId.isNotBlank()) { "بيانات الرحلة غير مكتملة" }
            val rideRef = db.collection("users").document(ride.userId).collection("rides").document(ride.id)
            val pinRef = rideRef.collection("private").document("pickup_pin")
            val current = rideRef.get().await()
            require(current.getString("driverId") == driverId || current.getString("driverId") == uid) {
                "هذه الرحلة غير مسندة إلى حسابك"
            }
            require(current.getString("status") == RideStatus.ARRIVED.wireValue) {
                "يجب تأكيد الوصول قبل بدء الرحلة"
            }
            val attempts = (current.getLong("pinAttempts") ?: 0L).coerceIn(0L, 5L)
            require(attempts < 5L) { "تم إيقاف المحاولات مؤقتاً بعد 5 محاولات" }
            val arrivedAt = current.getTimestamp("arrivedAt")?.toDate()?.time ?: System.currentTimeMillis()
            val waitingSeconds = ((System.currentTimeMillis() - arrivedAt) / 1_000L).coerceIn(0L, 86_400L)
            val successBatch = db.batch()
            successBatch.update(rideRef, mapOf(
                "status" to RideStatus.IN_PROGRESS.wireValue,
                "waitingDurationSeconds" to waitingSeconds,
                "pinAttempt" to pin,
                "pinAttempts" to attempts,
                "updatedAt" to FieldValue.serverTimestamp()
            ))
            successBatch.delete(pinRef)
            try {
                successBatch.commit().await()
                Result.success(Unit)
            } catch (writeError: FirebaseFirestoreException) {
                if (writeError.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw writeError
                val nextAttempts = attempts + 1L
                rideRef.update(mapOf(
                    "pinAttempt" to pin,
                    "pinAttempts" to nextAttempts,
                    "pinLastAttemptAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )).await()
                Result.failure(IllegalArgumentException("رمز الراكب غير صحيح • المحاولة $nextAttempts من 5"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refreshAuthToken(): Boolean = runCatching {
        auth.currentUser?.getIdToken(true)?.await()
        true
    }.getOrDefault(false)

    suspend fun ensureApprovedDriverProfile(uid: String): Result<Unit> = try {
        require(uid == requireUserId())
        val resolvedDriverId = resolveDriverDocId(uid)
        val driverRef = db.collection("drivers").document(resolvedDriverId)
        val existing = runCatching { driverRef.get().await() }.getOrNull()
        val callerEmail = auth.currentUser?.email?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
        if (existing?.exists() == true && existing.getString("verificationStatus") == "approved") {
            ensureLegacyPrimaryVehicleDoc(driverRef, existing)
            runCatching { syncPublicDriver(resolvedDriverId) }
            return Result.success(Unit)
        }
        val appRef = db.collection("users").document(uid).collection("driverApplications").document("current")
        val application = appRef.get().await()
        require(application.getString("status") == "approved") { "حساب السائق لم يُعتمد بعد" }
        val targetDriverId = application.getString("linkedDriverId")?.takeIf { it.isNotBlank() } ?: uid
        val targetRef = db.collection("drivers").document(targetDriverId)
        val targetSnap = targetRef.get().await()
        if (!targetSnap.exists()) {
            val fullName = listOf("firstName", "fatherName", "grandfatherName", "familyName")
                .mapNotNull(application::getString).filter(String::isNotBlank).joinToString(" ")
            val fleetNumber = application.getString("fleetNumber").orEmpty().ifBlank { "DL-${uid.take(6)}" }
            val now = System.currentTimeMillis()
            val newDoc = buildMap<String, Any> {
                put("id", targetDriverId)
                put("userId", uid)
                put("fullName", fullName.ifBlank { "سائق دريم لاند" })
                put("phoneNumber", application.getString("phoneNumber").orEmpty())
                (application.getString("email")?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() } ?: callerEmail)?.let {
                    put("email", it)
                }
                put("company", "elfayomy")
                put("carNumber", fleetNumber)
                put("plateNumber", application.getString("plateNumber").orEmpty())
                put("vehicleModel", application.getString("vehicleModel").orEmpty().ifBlank { "سوزوكي إسبريسو" })
                put("vehicleColor", application.getString("vehicleColor").orEmpty().ifBlank { "أزرق" })
                put("activeVehicleId", "legacy_primary")
                application.getString("nationalId")?.takeIf { it.isNotBlank() }?.let { put("nationalId", it) }
                application.getString("idFrontUrl")?.takeIf { it.isNotBlank() }?.let { put("idFrontUrl", it) }
                application.getString("idBackUrl")?.takeIf { it.isNotBlank() }?.let { put("idBackUrl", it) }
                application.getString("criminalRecordUrl")?.takeIf { it.isNotBlank() }?.let { put("criminalRecordUrl", it) }
                application.getString("licenseUrl")?.takeIf { it.isNotBlank() }?.let { put("licenseUrl", it) }
                put("status", "offline")
                put("lat", DreamlandCatalog.DREAMLAND_CENTER_LAT)
                put("lng", DreamlandCatalog.DREAMLAND_CENTER_LNG)
                put("heading", 0.0)
                put("shiftId", "shift_06")
                put("verificationStatus", "approved")
                put("locationUpdatedAt", now)
                put("updatedAt", now)
            }
            try {
                targetRef.set(newDoc).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    refreshAuthToken()
                    targetRef.set(newDoc).await()
                } else throw e
            }
        }
        val refreshedTarget = runCatching { targetRef.get().await() }.getOrNull()
        if (refreshedTarget != null && refreshedTarget.exists()) {
            ensureLegacyPrimaryVehicleDoc(targetRef, refreshedTarget)
        }
        runCatching { syncPublicDriver(targetDriverId) }
        Result.success(Unit)
    } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }

    private suspend fun ensureLegacyPrimaryVehicleDoc(
        driverRef: com.google.firebase.firestore.DocumentReference,
        driverSnap: DocumentSnapshot
    ) {
        val activeVehicleId = driverSnap.getString("activeVehicleId").orEmpty()
        val vehicleIdToCheck = activeVehicleId.ifBlank { "legacy_primary" }
        val vehicleRef = driverRef.collection("vehicles").document(vehicleIdToCheck)
        val existingVehicle = runCatching { vehicleRef.get().await() }.getOrNull()
        if (existingVehicle?.exists() != true && vehicleIdToCheck == "legacy_primary") {
            val carNum = driverSnap.getString("carNumber").orEmpty().ifBlank { "DL-${driverRef.id.take(5)}" }
            val plateNum = driverSnap.getString("plateNumber").orEmpty().ifBlank { "غير محددة" }
            val model = driverSnap.getString("vehicleModel").orEmpty().ifBlank { "سوزوكي إسبريسو" }
            val color = driverSnap.getString("vehicleColor").orEmpty().ifBlank { "أزرق" }
            runCatching {
                vehicleRef.set(
                    mapOf(
                        "driverId" to driverRef.id,
                        "driverName" to driverSnap.getString("fullName").orEmpty(),
                        "driverPhone" to driverSnap.getString("phoneNumber").orEmpty(),
                        "vehicleModel" to model,
                        "vehicleColor" to color,
                        "carNumber" to carNum,
                        "plateNumber" to plateNum,
                        "status" to "approved",
                        "isLegacy" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
        if (activeVehicleId.isBlank() && driverSnap.getString("status") == "offline") {
            runCatching {
                driverRef.update(
                    mapOf(
                        "activeVehicleId" to "legacy_primary",
                        "carNumber" to driverSnap.getString("carNumber").orEmpty().ifBlank { "DL-${driverRef.id.take(5)}" },
                        "plateNumber" to driverSnap.getString("plateNumber").orEmpty().ifBlank { "غير محددة" },
                        "vehicleModel" to driverSnap.getString("vehicleModel").orEmpty().ifBlank { "سوزوكي إسبريسو" },
                        "vehicleColor" to driverSnap.getString("vehicleColor").orEmpty().ifBlank { "أزرق" },
                        "updatedAt" to System.currentTimeMillis()
                    )
                ).await()
            }
        }
    }

    suspend fun setDriverOnline(uid: String, online: Boolean): Result<Unit> = try {
        require(uid == requireUserId())
        auth.currentUser?.getIdToken(false)?.await()
        val resolvedDriverId = resolveDriverDocId(uid)
        val driverRef = db.collection("drivers").document(resolvedDriverId)
        val existingSnap = runCatching { driverRef.get().await() }.getOrNull()
        if (existingSnap == null || !existingSnap.exists()) {
            ensureApprovedDriverProfile(uid)
        }
        val latestSnap = runCatching { driverRef.get().await() }.getOrNull()
        if (latestSnap != null && latestSnap.exists()) {
            ensureLegacyPrimaryVehicleDoc(driverRef, latestSnap)
        }

        val now = System.currentTimeMillis()
        if (!online) {
            DriverLocationService.setPinnedGate(context, null)
        }
        val pinnedGate = DriverLocationService.getPinnedGate(context)
        val fallbackLat = latestSnap?.getDouble("lat")
            ?.takeIf { it.isFinite() && it in -90.0..90.0 && !(it == 0.0) }
            ?: when (pinnedGate) {
                "gate_2" -> 29.9718
                "gate_3" -> 29.9727
                else -> DreamlandCatalog.DREAMLAND_CENTER_LAT
            }
        val fallbackLng = latestSnap?.getDouble("lng")
            ?.takeIf { it.isFinite() && it in -180.0..180.0 && !(it == 0.0) }
            ?: when (pinnedGate) {
                "gate_2" -> 31.0468
                "gate_3" -> 31.0365
                else -> DreamlandCatalog.DREAMLAND_CENTER_LNG
            }
        val fallbackHeading = (latestSnap?.getDouble("heading") ?: 0.0).coerceIn(0.0, 360.0)

        val statusAndLocationUpdates = buildMap<String, Any?> {
            put("status", if (online) "available" else "offline")
            put("lat", fallbackLat)
            put("lng", fallbackLng)
            put("heading", fallbackHeading)
            put("locationUpdatedAt", now)
            put("updatedAt", now)
            if (!online) put("currentGateId", null)
        }
        try {
            driverRef.update(statusAndLocationUpdates).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                refreshAuthToken()
                driverRef.update(statusAndLocationUpdates).await()
            } else throw e
        }
        // Best-effort shift metadata update (non-fatal if legacy profile fails strict validator).
        if (online) {
            runCatching {
                driverRef.update(
                    mapOf("shiftStartedAt" to now, "shiftId" to "shift_$now")
                ).await()
            }
        }
        runCatching { syncPublicDriver(resolvedDriverId) }
        Result.success(Unit)
    } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }

    private suspend fun dispatchPendingRidesTo(driverId: String) {
        val driverRef = db.collection("drivers").document(driverId)
        val driverSnapshot = driverRef.get().await()
        if (driverSnapshot.getString("status") != "available" || driverSnapshot.getString("verificationStatus") != "approved" ||
            System.currentTimeMillis() - (driverSnapshot.getLong("locationUpdatedAt") ?: 0L) !in 0..DRIVER_LOCATION_STALE_AFTER_MS
        ) return
        val driver = driverSnapshot.toObject(ShuttleDriver::class.java) ?: return
        val waiting = db.collectionGroup("rides").whereEqualTo("status", RideStatus.SEARCHING.wireValue).get().await()
        val eligible = waiting.documents.filter { doc ->
            val declinedIds = (doc.get("declinedDriverIds") as? List<*>).orEmpty().filterIsInstance<String>()
            driverId !in declinedIds &&
                (doc.getString("targetDriverId").isNullOrBlank() || doc.getString("targetDriverId") == driverId)
        }
        val nearest = eligible.minByOrNull { doc ->
            DreamlandCatalog.haversineKm(
                driver.lat, driver.lng,
                doc.getDouble("pickupLat") ?: driver.lat,
                doc.getDouble("pickupLng") ?: driver.lng
            )
        } ?: return
        db.runTransaction { tx ->
            val ride = tx.get(nearest.reference)
            val latestDriver = tx.get(driverRef)
            check(ride.getString("status") == RideStatus.SEARCHING.wireValue)
            check(latestDriver.getString("status") == "available")
            val declinedIds = (ride.get("declinedDriverIds") as? List<*>).orEmpty().filterIsInstance<String>()
            check(driverId !in declinedIds) { "سبق أن اعتذرت عن هذا الطلب" }
            val offeredDriver = ride.getString("targetDriverId")
            val offerExpiresAt = ride.getTimestamp("targetDriverExpiresAt")?.toDate()?.time
            check(offeredDriver.isNullOrBlank() || offeredDriver == driverId ||
                (offerExpiresAt != null && offerExpiresAt <= System.currentTimeMillis()))
            check(System.currentTimeMillis() - (latestDriver.getLong("locationUpdatedAt") ?: 0L) in 0..DRIVER_LOCATION_STALE_AFTER_MS)
            tx.update(nearest.reference, mapOf(
                "status" to RideStatus.ASSIGNED.wireValue, "driverId" to driverId,
                "driverName" to driver.fullName.ifBlank { "سائق الفيومي" }.take(80),
                "vehiclePlate" to driver.plateNumber.take(30),
                "vehicleModel" to "${driver.vehicleModel} • عربية ${driver.carNumber}".take(60),
                "vehicleId" to latestDriver.getString("activeVehicleId")?.takeIf { it.isNotBlank() },
                "driverLat" to driver.lat.coerceIn(-90.0, 90.0),
                "driverLng" to driver.lng.coerceIn(-180.0, 180.0),
                "driverLocationUpdatedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            ))
            tx.update(driverRef, "status", "busy", "updatedAt", System.currentTimeMillis())
        }.await()
        runCatching { syncPublicDriver(driverId) }
    }

    suspend fun publishDriverLocation(uid: String, lat: Double, lng: Double, heading: Float): Result<Unit> = try {
        require(uid == requireUserId())
        val resolvedDriverId = resolveDriverDocId(uid)
        val locationNow = System.currentTimeMillis()
        val safeLat = lat.coerceIn(-90.0, 90.0)
        val safeLng = lng.coerceIn(-180.0, 180.0)
        val normalizedHeading = if (heading.isFinite()) ((heading.toDouble() % 360.0) + 360.0) % 360.0 else 0.0
        val location = mapOf(
            "lat" to safeLat,
            "lng" to safeLng,
            "heading" to normalizedHeading,
            "locationUpdatedAt" to locationNow,
            "updatedAt" to locationNow
        )
        try {
            db.collection("drivers").document(resolvedDriverId).update(location).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                auth.currentUser?.getIdToken(true)?.await()
                db.collection("drivers").document(resolvedDriverId).update(location).await()
            } else throw e
        }
        runCatching { syncPublicDriver(resolvedDriverId) }
        val assigned = runCatching {
            db.collectionGroup("rides").whereEqualTo("driverId", resolvedDriverId).get().await()
        }.getOrNull()
        assigned?.documents?.filter { it.getString("status") in setOf(
            RideStatus.ASSIGNED.wireValue, RideStatus.ARRIVED.wireValue, RideStatus.IN_PROGRESS.wireValue
        ) }?.forEach { doc ->
            runCatching {
                doc.reference.update(
                    "driverLat", safeLat,
                    "driverLng", safeLng,
                    "driverLocationUpdatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp(),
                    "updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp()
                ).await()
                val pickupLat = doc.getDouble("pickupLat") ?: safeLat
                val pickupLng = doc.getDouble("pickupLng") ?: safeLng
                if (doc.getString("status") == RideStatus.ASSIGNED.wireValue &&
                    DreamlandCatalog.haversineKm(safeLat, safeLng, pickupLat, pickupLng) <= 0.2) {
                    doc.reference.update(
                        "status", RideStatus.ARRIVED.wireValue,
                        "arrivedAt", com.google.firebase.firestore.FieldValue.serverTimestamp(),
                        "updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp()
                    ).await()
                }
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }

    private suspend fun syncPublicDriver(uid: String) {
        val snapshot = db.collection("drivers").document(uid).get().await()
        if (!snapshot.exists() || snapshot.getString("verificationStatus") != "approved") return
        val status = snapshot.getString("status")?.takeIf { it in setOf("available", "busy", "offline") } ?: "offline"
        val safeFields = buildMap<String, Any> {
            listOf(
                "company", "carNumber", "plateNumber", "vehicleModel", "vehicleColor",
                "currentGateId", "onboardPassengerCount", "rating", "totalTrips"
            ).forEach { key ->
                snapshot.get(key)?.let { put(key, it) }
            }
            snapshot.getString("activeVehicleId")?.takeIf { it.isNotBlank() }?.let { put("activeVehicleId", it) }
            val updatedAt = snapshot.getLong("updatedAt")?.takeIf { it > 0L } ?: System.currentTimeMillis()
            val locationUpdatedAt = snapshot.getLong("locationUpdatedAt")?.takeIf { it > 0L } ?: updatedAt
            put("id", uid)
            put("fullName", snapshot.getString("fullName")?.ifBlank { "سائق الفيومي" }?.take(100) ?: "سائق الفيومي")
            put("status", status)
            put("lat", (snapshot.getDouble("lat") ?: DreamlandCatalog.DREAMLAND_CENTER_LAT).coerceIn(-90.0, 90.0))
            put("lng", (snapshot.getDouble("lng") ?: DreamlandCatalog.DREAMLAND_CENTER_LNG).coerceIn(-180.0, 180.0))
            put("heading", (snapshot.getDouble("heading") ?: 0.0).coerceIn(0.0, 360.0))
            put("verificationStatus", "approved")
            put("locationUpdatedAt", locationUpdatedAt)
            put("updatedAt", updatedAt)
        }
        db.collection("public_drivers").document(uid).set(safeFields).await()
    }

    suspend fun assignNearestAvailableDriver(rideId: String, pickupLat: Double, pickupLng: Double): Result<ShuttleDriver?> = try {
        val uid = requireUserId()
        val rideRef = db.collection("users").document(uid).collection("rides").document(rideId)
        val candidates = db.collection("public_drivers").whereEqualTo("status", "available").get().await()
            .documents.mapNotNull { doc ->
                doc.toObject(ShuttleDriver::class.java)?.copy(id = doc.id)
            }.filter {
                it.verificationStatus == "approved" &&
                    System.currentTimeMillis() - it.locationUpdatedAt in 0..DRIVER_LOCATION_STALE_AFTER_MS
            }
        val rideSnapshot = rideRef.get().await()
        check(rideSnapshot.getString("status") == RideStatus.SEARCHING.wireValue) { "الطلب لم يعد قيد البحث" }
        val declinedIds = (rideSnapshot.get("declinedDriverIds") as? List<*>).orEmpty().filterIsInstance<String>().toSet()
        val driver = candidates.filterNot { it.id in declinedIds }
            .minByOrNull { DreamlandCatalog.haversineKm(it.lat, it.lng, pickupLat, pickupLng) }
        if (driver != null) {
            val driverRef = db.collection("drivers").document(driver.id)
            db.runTransaction { tx ->
                val ride = tx.get(rideRef)
                val latestDriver = tx.get(driverRef)
                check(ride.getString("status") == RideStatus.SEARCHING.wireValue)
                check(latestDriver.getString("status") == "available")
                val latestDeclines = (ride.get("declinedDriverIds") as? List<*>).orEmpty().filterIsInstance<String>()
                check(latestDriver.id !in latestDeclines) { "سبق أن اعتذر هذا السائق عن الطلب" }
                val offeredDriver = ride.getString("targetDriverId")
                val offerExpiresAt = ride.getTimestamp("targetDriverExpiresAt")?.toDate()?.time
                check(offeredDriver.isNullOrBlank() || offeredDriver == latestDriver.id ||
                    (offerExpiresAt != null && offerExpiresAt <= System.currentTimeMillis()))
                check(System.currentTimeMillis() - (latestDriver.getLong("locationUpdatedAt") ?: 0L) in 0..DRIVER_LOCATION_STALE_AFTER_MS)
                tx.update(rideRef, mapOf(
                    "status" to RideStatus.ASSIGNED.wireValue, "driverId" to driver.id,
                    "driverName" to driver.fullName.ifBlank { "سائق الفيومي" }.take(80),
                    "vehiclePlate" to driver.plateNumber.take(30),
                    "vehicleModel" to "${driver.vehicleModel} • عربية ${driver.carNumber}".take(60),
                    "vehicleId" to latestDriver.getString("activeVehicleId")?.takeIf { it.isNotBlank() },
                    "driverLat" to driver.lat.coerceIn(-90.0, 90.0),
                    "driverLng" to driver.lng.coerceIn(-180.0, 180.0),
                    "driverLocationUpdatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                ))
                tx.update(driverRef, mapOf("status" to "busy", "updatedAt" to System.currentTimeMillis()))
            }.await()
            runCatching { syncPublicDriver(driver.id) }
        }
        Result.success(driver)
    } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }

    fun observeAddresses(userId: String): Flow<List<SavedAddress>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "تعارض في هوية المستخدم" }
        val path = "users/$uid/addresses"
        emitAll(
            db.collection("users").document(uid).collection("addresses")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedAddress::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    throw handleStreamError(error, path, uid)
                }
        )
    }

    fun observeNotifications(userId: String): Flow<List<ResidentNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "تعارض في هوية المستخدم" }
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ResidentNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    throw handleStreamError(error, path, uid)
                }
        )
    }

    suspend fun ensureInitialProfile(
        displayName: String,
        email: String?,
        phoneNumber: String? = null
    ): Result<ResidentProfile> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val parsed = existing.toObject(
                    ResidentProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: ResidentProfile(userId = uid, displayName = displayName)
                val safeEmail = (email ?: auth.currentUser?.email)?.trim()?.lowercase(Locale.ROOT)?.take(120)?.takeIf { it.isNotEmpty() }
                if (safeEmail != null && parsed.email.isNullOrBlank()) {
                    runCatching {
                        docRef.update(
                            mapOf(
                                "email" to safeEmail,
                                "lastLoginMethod" to "google",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                Result.success(if (safeEmail != null && parsed.email.isNullOrBlank()) parsed.copy(email = safeEmail) else parsed)
            } else {
                val safeName = displayName.trim().ifBlank { "مقيم الفيومي" }.take(80)
                val safeEmail = (email ?: auth.currentUser?.email)?.trim()?.lowercase(Locale.ROOT)?.take(120)?.takeIf { it.isNotEmpty() }
                val safePhone = phoneNumber?.trim()?.take(24)?.takeIf { it.isNotEmpty() }
                val loginMethod = if (safeEmail != null) "google" else "phone"
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (safeEmail != null) put("email", safeEmail)
                    if (safePhone != null) put("phoneNumber", safePhone)
                    put("phoneVerified", safePhone != null)
                    put("city", "دريم لاند")
                    put("totalTrips", 0L)
                    put("passkeyEnabled", false)
                    put("driverModeActive", false)
                    put("notificationsEnabled", true)
                    put("lastLoginMethod", loginMethod)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
                val welcomeNotifRef = docRef.collection("notifications").document()
                welcomeNotifRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to "مرحباً بك في الفيومي ترانسبورت",
                        "body" to "تم تجهيز حسابك بنجاح. يمكنك الآن متابعة سيارات الشاتل في دريم لاند ومول مصر والفردوس.",
                        "category" to "system",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(
                    ResidentProfile(
                        id = uid,
                        userId = uid,
                        displayName = safeName,
                        email = safeEmail,
                        phoneNumber = safePhone,
                        phoneVerified = safePhone != null,
                        city = "دريم لاند",
                        lastLoginMethod = loginMethod
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileFields(
        displayName: String? = null,
        phoneNumber: String? = null,
        phoneVerified: Boolean? = null,
        city: String? = null,
        passkeyEnabled: Boolean? = null,
        driverModeActive: Boolean? = null,
        emergencyContactName: String? = null,
        emergencyContactPhone: String? = null,
        notificationsEnabled: Boolean? = null,
        photoUrl: String? = null
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val updates = buildMap<String, Any> {
                displayName?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    require(it.length <= 80) { "الاسم طويل جداً" }
                    put("displayName", it)
                }
                phoneNumber?.trim()?.let {
                    require(it.length <= 24) { "رقم الهاتف غير صالح" }
                    put("phoneNumber", it)
                }
                phoneVerified?.let { put("phoneVerified", it) }
                city?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    require(it.length <= 60) { "اسم المدينة غير صالح" }
                    put("city", it)
                }
                passkeyEnabled?.let { put("passkeyEnabled", it) }
                driverModeActive?.let { put("driverModeActive", it) }
                emergencyContactName?.trim()?.let {
                    require(it.length <= 80) { "اسم جهة الطوارئ طويل جداً" }
                    put("emergencyContactName", it)
                }
                emergencyContactPhone?.trim()?.let {
                    require(it.length <= 24) { "رقم جهة الطوارئ غير صالح" }
                    put("emergencyContactPhone", it)
                }
                notificationsEnabled?.let { put("notificationsEnabled", it) }
                photoUrl?.trim()?.takeIf { it.startsWith("https://") }?.let {
                    require(it.length <= 500) { "رابط الصورة طويل جداً" }
                    put("photoUrl", it)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createRideBooking(
        pickupName: String,
        pickupLat: Double,
        pickupLng: Double,
        destinationName: String,
        destinationLat: Double,
        destinationLng: Double,
        distanceKm: Double,
        durationMinutes: Long,
        fareEgp: Double,
        vehicleTier: VehicleTier,
        rideMode: RideMode = RideMode.PRIVATE,
        buildingDetails: String = "",
        targetDriverId: String? = null,
        vehicleId: String? = null
    ): Result<RideCreationResult> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rides"
        return try {
            val uid = requireUserId()
            // Prevent duplicate active ride requests for the same rider (S070)
            val existingActive = db.collection("users").document(uid).collection("rides")
                .whereIn("status", listOf(
                    RideStatus.SEARCHING.wireValue,
                    RideStatus.ASSIGNED.wireValue,
                    RideStatus.ARRIVED.wireValue,
                    RideStatus.IN_PROGRESS.wireValue
                ))
                .limit(1)
                .get()
                .await()
            check(existingActive.isEmpty) { "لديك طلب رحلة نشط بالفعل. أكمل الرحلة الحالية أو ألغِها أولاً." }

            val cleanPickup = pickupName.trim().take(120)
            val cleanDest = destinationName.trim().take(120)
            val cleanBuilding = buildingDetails.trim().take(80)
            require(cleanPickup.isNotEmpty()) { "يرجى تحديد نقطة الانطلاق" }
            require(cleanDest.isNotEmpty()) { "يرجى تحديد الوجهة" }
            // Recompute route metrics from coordinates; fare is provided by the local
            // official fare table and constrained to the published fare values in rules.

            require(
                DreamlandCatalog.isInsideDreamlandCorridor(pickupLat, pickupLng) &&
                    DreamlandCatalog.isInsideDreamlandCorridor(destinationLat, destinationLng)
            ) {
                "نقطة الانطلاق أو الوجهة خارج نطاق الخدمة"
            }
            val allowedFares = if (rideMode == RideMode.SHARED) {
                setOf(10.0, 20.0, 25.0)
            } else {
                setOf(20.0, 30.0, 35.0, 40.0, 50.0, 55.0, 60.0, 75.0)
            }
            require(fareEgp in allowedFares) {
                "التعريفة المحسوبة غير معتمدة"
            }
            val calculatedDistance = round(max(0.6, DreamlandCatalog.haversineKm(
                pickupLat, pickupLng, destinationLat, destinationLng
            )) * 1.25 * 10.0) / 10.0
            val calculatedDuration = max(3, (calculatedDistance * 2.6 + 3.0).toInt())
            val now = System.currentTimeMillis()
            val rideRef = db.collection("users").document(uid).collection("rides").document()
            val pinRef = rideRef.collection("private").document("pickup_pin")
            val pin = (SecureRandom().nextInt(9_000) + 1_000).toString()
            val ride = buildMap<String, Any> {
                put("userId", uid)
                put("pickupName", cleanPickup)
                put("pickupLat", pickupLat)
                put("pickupLng", pickupLng)
                put("destinationName", cleanDest)
                put("destinationLat", destinationLat)
                put("destinationLng", destinationLng)
                put("distanceKm", calculatedDistance)
                put("durationMinutes", calculatedDuration.toLong())
                put("fareEgp", fareEgp)
                put("vehicleType", vehicleTier.wireValue)
                put("rideMode", rideMode.wireValue)
                put("passengerCount", 1)
                put("seatsAvailable", 4)
                put("pinVersion", 2)
                put("pinAttempts", 0L)
                put("buildingDetails", cleanBuilding)
                put("status", RideStatus.SEARCHING.wireValue)
                if (!targetDriverId.isNullOrBlank()) {
                    put("targetDriverId", targetDriverId)
                    put("targetDriverExpiresAt", com.google.firebase.Timestamp(now / 1_000L + 30L, 0))
                    put("nearestDriverId", targetDriverId)
                }
                if (!vehicleId.isNullOrBlank()) put("vehicleId", vehicleId)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            val batch = db.batch()
            batch.set(rideRef, ride)
            batch.set(pinRef, mapOf(
                "code" to pin,
                "attempts" to 0,
                "createdAt" to FieldValue.serverTimestamp()
            ))
            batch.commit().await()
            Result.success(RideCreationResult(rideRef.id, fareEgp, calculatedDistance, calculatedDuration.toLong(), targetDriverId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun assignDriverToRide(
        rideId: String,
        driverName: String,
        vehiclePlate: String,
        vehicleModel: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rides/$rideId"
        return try {
            val uid = requireUserId()
            require(rideId.isNotBlank()) { "معرف الرحلة مطلوب" }
            val docRef = db.collection("users").document(uid).collection("rides").document(rideId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to RideStatus.ASSIGNED.wireValue,
                    "driverName" to driverName.trim().take(80),
                    "vehiclePlate" to vehiclePlate.trim().take(30),
                    "vehicleModel" to vehicleModel.trim().take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRideStatus(
        rideId: String,
        newStatus: RideStatus
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rides/$rideId"
        return try {
            val uid = requireUserId()
            require(rideId.isNotBlank()) { "معرف الرحلة مطلوب" }
            val userRef = db.collection("users").document(uid)
            val docRef = userRef.collection("rides").document(rideId)
            path = docRef.path
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == RideStatus.CANCELLED) {
                val currentRide = docRef.get().await()
                if (currentRide.getString("status") == RideStatus.ARRIVED.wireValue) {
                    val arrivedAt = currentRide.getTimestamp("arrivedAt")
                    updates["waitingDurationSeconds"] = arrivedAt?.let {
                        ((System.currentTimeMillis() - it.toDate().time) / 1_000L).coerceIn(0L, 86_400L)
                    } ?: 0L
                }
            }
            docRef.update(updates).await()
            if (newStatus == RideStatus.COMPLETED) {
                userRef.update(
                    mapOf(
                        "totalTrips" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAddress(
        label: String,
        addressText: String,
        category: AddressCategory,
        latitude: Double,
        longitude: Double
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/addresses"
        return try {
            val uid = requireUserId()
            val cleanLabel = label.trim().take(60)
            val cleanAddress = addressText.trim().take(200)
            require(cleanLabel.isNotEmpty()) { "يرجى كتابة اسم العنوان" }
            require(cleanAddress.isNotEmpty()) { "يرجى كتابة تفاصيل العنوان" }
            val docRef = db.collection("users").document(uid).collection("addresses").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "label" to cleanLabel,
                    "addressText" to cleanAddress,
                    "category" to category.wireValue,
                    "latitude" to latitude,
                    "longitude" to longitude,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAddress(addressId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/addresses/$addressId"
        return try {
            val uid = requireUserId()
            require(addressId.isNotBlank()) { "معرف العنوان غير صالح" }
            val docRef = db.collection("users").document(uid).collection("addresses").document(addressId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            require(notificationId.isNotBlank()) { "معرف الإشعار غير صالح" }
            val docRef = db.collection("users").document(uid).collection("notifications").document(notificationId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllNotifications(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications"
        return try {
            val uid = requireUserId()
            val collection = db.collection("users").document(uid).collection("notifications")
            path = collection.path
            val snapshot = collection.get().await()
            snapshot.documents.chunked(400).forEach { docs ->
                val batch = db.batch()
                docs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addRideNotification(title: String, body: String, category: String = "ride"): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notifications").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(100),
                    "body" to body.trim().take(300),
                    "category" to category,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitSupportTicket(
        subject: String,
        message: String,
        category: String = "safety"
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/supportTickets"
        return try {
            val uid = requireUserId()
            val cleanSubject = subject.trim().take(120)
            val cleanMessage = message.trim().take(1000)
            require(cleanSubject.isNotEmpty()) { "يرجى إدخال عنوان الرسالة" }
            require(cleanMessage.isNotEmpty()) { "يرجى كتابة تفاصيل رسالتك" }
            val docRef = db.collection("users").document(uid).collection("supportTickets").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "subject" to cleanSubject,
                    "message" to cleanMessage,
                    "category" to category,
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSafetyAudioSetting(enabled: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).set(
                mapOf(
                    "safetyAudioEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun disableRideSafetyRecordingByRider(rideId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rides/$rideId"
        return try {
            val uid = requireUserId()
            require(rideId.isNotBlank()) { "معرف الرحلة مطلوب" }
            val docRef = db.collection("users").document(uid).collection("rides").document(rideId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "safetyAudioDisabledByRider" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSafetyAudioRecording(
        rideId: String,
        localFilePath: String,
        storageUrl: String?,
        durationSeconds: Long,
        status: String = if (storageUrl != null) "uploaded" else "pending_upload",
        uploadError: String? = null,
        rideOwnerUserId: String = ""
    ): Result<String> {
        val path = "admin_safety_recordings"
        return try {
            val uid = requireUserId()
            val normalizedRideId = if (rideId.isBlank() || rideId == "manual") "" else rideId.trim()
            val effectiveOwnerId = rideOwnerUserId.trim().ifBlank { uid }
            val rideSnap = if (normalizedRideId.isNotBlank()) {
                runCatching {
                    db.collection("users").document(effectiveOwnerId).collection("rides").document(normalizedRideId).get().await()
                }.getOrNull()
            } else null

            val ride = rideSnap?.toObject(RideBooking::class.java)
            val passengerSnap = runCatching {
                db.collection("users").document(effectiveOwnerId).get().await()
            }.getOrNull()
            val driverId = ride?.driverId.orEmpty().ifBlank {
                if (effectiveOwnerId != uid) uid else ""
            }.take(120)
            var driverName = ride?.driverName.orEmpty().take(120)
            var carNumber = ride?.vehicleModel?.let { Regex("\\d+").find(it)?.value }.orEmpty().take(30)
            val pickupName = ride?.pickupName.orEmpty().take(120)
            val destinationName = ride?.destinationName.orEmpty().take(120)
            val buildingDetails = ride?.buildingDetails.orEmpty().take(120)
            val passengerName = passengerSnap?.getString("displayName")
                ?.takeIf { it.isNotBlank() }
                ?: (if (effectiveOwnerId == uid) auth.currentUser?.displayName else null).orEmpty().take(120)
            val passengerPhone = passengerSnap?.getString("phoneNumber")
                ?.takeIf { it.isNotBlank() }
                ?: (if (effectiveOwnerId == uid) auth.currentUser?.phoneNumber else null).orEmpty().take(40)
            val rideStatus = ride?.status.orEmpty().take(40)

            var driverPhone = ""
            if (driverId.isNotBlank()) {
                val driverSnap = runCatching {
                    db.collection("drivers").document(driverId).get().await()
                }.getOrNull()
                driverPhone = driverSnap?.getString("phoneNumber").orEmpty().take(30)
                if (driverName.isBlank()) driverName = driverSnap?.getString("fullName").orEmpty().take(120)
                if (carNumber.isBlank()) carNumber = driverSnap?.getString("carNumber").orEmpty().take(30)
            }

            val docRef = db.collection("admin_safety_recordings").document()
            val payload = hashMapOf<String, Any?>(
                "userId" to uid,
                "rideOwnerUserId" to effectiveOwnerId.takeIf { it.isNotBlank() },
                "rideId" to normalizedRideId,
                "storageUrl" to storageUrl,
                "durationSeconds" to durationSeconds,
                "status" to status,
                "driverId" to driverId.ifBlank { null },
                "driverName" to driverName.ifBlank { null },
                "driverPhone" to driverPhone.ifBlank { null },
                "carNumber" to carNumber.ifBlank { null },
                "pickupName" to pickupName.ifBlank { null },
                "destinationName" to destinationName.ifBlank { null },
                "buildingDetails" to buildingDetails.ifBlank { null },
                "passengerName" to passengerName.take(120).ifBlank { null },
                "passengerPhone" to passengerPhone.take(40).ifBlank { null },
                "rideStatus" to rideStatus.ifBlank { null },
                "uploadError" to uploadError?.take(120),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            if (normalizedRideId.isNotBlank() && storageUrl != null && uid == effectiveOwnerId) {
                runCatching {
                    db.collection("users").document(uid).collection("rides").document(normalizedRideId)
                        .update(
                            mapOf(
                                "safetyAudioUrl" to storageUrl,
                                "safetyAudioDurationSec" to durationSeconds,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSafetyAudioRecordingUpload(
        recordingId: String,
        rideId: String,
        storageUrl: String?,
        durationSeconds: Long,
        status: String,
        uploadError: String?
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("admin_safety_recordings").document(recordingId)
                .update(
                    mapOf(
                        "storageUrl" to storageUrl,
                        "status" to status,
                        "uploadError" to uploadError?.take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            if (rideId.isNotBlank() && rideId != "manual" && storageUrl != null) {
                runCatching {
                    db.collection("users").document(uid).collection("rides").document(rideId)
                        .update(
                            mapOf(
                                "safetyAudioUrl" to storageUrl,
                                "safetyAudioDurationSec" to durationSeconds,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeDriverApplication(userId: String): Flow<DriverApplication?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "تعارض في هوية المستخدم" }
        val path = "users/$uid/driverApplications/current"
        emitAll(
            db.collection("users").document(uid)
                .collection("driverApplications").document("current")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            DriverApplication::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    throw handleStreamError(error, path, uid)
                }
        )
    }

    suspend fun submitDriverApplication(application: DriverApplication): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/driverApplications/current"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("driverApplications").document("current")
            path = docRef.path
            val authEmail = auth.currentUser?.email?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
                ?: application.email?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
            docRef.set(
                buildMap<String, Any?> {
                    put("userId", uid)
                    put("firstName", application.firstName.trim())
                    put("fatherName", application.fatherName.trim())
                    put("grandfatherName", application.grandfatherName.trim())
                    put("familyName", application.familyName.trim())
                    put("birthDate", application.birthDate.trim())
                    put("nationalId", application.nationalId.trim())
                    put("phoneNumber", application.phoneNumber.trim())
                    if (authEmail != null) put("email", authEmail)
                    put("vehicleType", application.vehicleType)
                    put("vehicleModel", application.vehicleModel.trim())
                    put("vehicleColor", application.vehicleColor.trim())
                    put("plateNumber", application.plateNumber.trim())
                    put("fleetNumber", application.fleetNumber.trim())
                    put("profilePhotoUrl", application.profilePhotoUrl)
                    put("idFrontUrl", application.idFrontUrl)
                    put("idBackUrl", application.idBackUrl)
                    put("criminalRecordUrl", application.criminalRecordUrl)
                    put("licenseUrl", application.licenseUrl)
                    put("status", "pending_review")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
            ).await()
            addRideNotification(
                title = "تم استلام طلب الانضمام كسائق",
                body = "طلبك قيد المراجعة الآن، وسيتم إشعارك فور تفعيل حساب الكابتن.",
                category = "driver"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAllDriverApplications(): Flow<List<DriverApplication>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collectionGroup("driverApplications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DriverApplication::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> throw handleStreamError(error, "driverApplications", uid) }
        )
    }

    fun observeDriverVehicles(uid: String): Flow<List<DriverVehicle>> = flow {
        val callerUid = requireUserId()
        require(uid == callerUid)
        val driverId = resolveDriverDocId(uid)
        emitAll(
            db.collection("drivers").document(driverId).collection("vehicles").snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { document ->
                        runCatching {
                            document.toObject(DriverVehicle::class.java)?.copy(id = document.id)
                        }.getOrNull()
                    }.sortedWith(compareBy<DriverVehicle>({ it.status != "approved" }, { it.carNumber }))
                }
                .catch { error -> throw handleStreamError(error, "drivers/$driverId/vehicles", callerUid) }
        )
    }

    fun observePendingDriverVehicleRequests(): Flow<List<DriverVehicle>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collectionGroup("vehicles")
                .whereIn("status", listOf("pending_review", "removal_requested"))
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { document ->
                        runCatching {
                            document.toObject(DriverVehicle::class.java)?.copy(id = document.id)
                        }.getOrNull()
                    }.sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error -> throw handleStreamError(error, "vehicles", uid) }
        )
    }

    suspend fun submitDriverVehicle(
        vehicleModel: String,
        vehicleColor: String,
        carNumber: String,
        plateNumber: String,
        photos: Map<String, String>
    ): Result<String> = try {
        val uid = requireUserId()
        val cleanModel = vehicleModel.trim().take(100)
        val cleanColor = vehicleColor.trim().take(40)
        val cleanCarNumber = carNumber.trim().take(24)
        val cleanPlateNumber = plateNumber.trim().take(32)
        require(cleanModel.length >= 2 && cleanColor.isNotEmpty() && cleanCarNumber.isNotEmpty() && cleanPlateNumber.length >= 3) {
            "أكمل نوع السيارة ولونها وكودها ورقم اللوحة بشكل صحيح."
        }
        val requiredPhotoKeys = setOf("front", "rear", "left", "right", "interior")
        require(photos.keys.containsAll(requiredPhotoKeys) && requiredPhotoKeys.all { photos[it]?.startsWith("https://") == true }) {
            "ارفع صور العربية من الأمام والخلف والجانبين والصالون قبل الإرسال"
        }

        ensureApprovedDriverProfile(uid)
        val driverId = resolveDriverDocId(uid)
        val driverRef = db.collection("drivers").document(driverId)
        val driverSnap = driverRef.get().await()
        check(driverSnap.exists()) {
            "ملف الكابتن غير مفعل بعد. تأكد من اعتماد حساب السائق أولاً."
        }
        val driverName = driverSnap.getString("fullName").orEmpty().take(100)
        val driverPhone = driverSnap.getString("phoneNumber").orEmpty().take(24)

        val vehiclesCol = driverRef.collection("vehicles")
        val existingSnap = vehiclesCol.get().await()
        val normalizedNew = cleanCarNumber.lowercase(Locale.ROOT).replace(Regex("\\s+"), "")
        val duplicate = existingSnap.documents.firstOrNull { doc ->
            val existingCode = doc.getString("carNumber").orEmpty().trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), "")
            val status = doc.getString("status").orEmpty()
            val isLegacy = doc.getBoolean("isLegacy") == true
            existingCode == normalizedNew && status !in setOf("rejected", "removed") && !isLegacy
        }
        if (duplicate != null) {
            val dupStatus = duplicate.getString("status").orEmpty()
            if (dupStatus == "pending_review") {
                return Result.success(duplicate.id)
            }
            error("كود العربية مسجل بالفعل في طلباتك أو في عربياتك المعتمدة.")
        }

        val vehicleRef = vehiclesCol.document()
        vehicleRef.set(
            mapOf(
                "driverId" to driverId,
                "driverName" to driverName,
                "driverPhone" to driverPhone,
                "vehicleModel" to cleanModel,
                "vehicleColor" to cleanColor,
                "carNumber" to cleanCarNumber,
                "plateNumber" to cleanPlateNumber,
                "frontPhotoUrl" to photos.getValue("front").take(500),
                "rearPhotoUrl" to photos.getValue("rear").take(500),
                "leftPhotoUrl" to photos.getValue("left").take(500),
                "rightPhotoUrl" to photos.getValue("right").take(500),
                "interiorPhotoUrl" to photos.getValue("interior").take(500),
                "status" to "pending_review",
                "isLegacy" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(vehicleRef.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "drivers/*/vehicles")
        Result.failure(e)
    }

    suspend fun requestDriverVehicleRemoval(vehicleId: String): Result<Unit> = try {
        val uid = requireUserId()
        require(vehicleId.isNotBlank()) { "العربية المطلوبة غير محددة." }
        val driverId = resolveDriverDocId(uid)
        val driverRef = db.collection("drivers").document(driverId)
        val vehicleRef = driverRef.collection("vehicles").document(vehicleId)
        db.runTransaction { tx ->
            val driverSnap = tx.get(driverRef)
            val vehicleSnap = tx.get(vehicleRef)
            check(vehicleSnap.exists() && vehicleSnap.getString("status") == "approved") {
                "العربية غير معتمدة أو تم إزالتها بالفعل."
            }
            check(driverSnap.getString("status") == "offline") {
                "أوقف استقبال الرحلات قبل طلب إزالة العربية."
            }
            check(driverSnap.getString("activeVehicleId") != vehicleId) {
                "اختر عربية أخرى للعمل قبل طلب إزالة العربية الحالية."
            }
            tx.update(
                vehicleRef,
                mapOf(
                    "status" to "removal_requested",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "drivers/*/vehicles/$vehicleId")
        Result.failure(e)
    }

    suspend fun setActiveDriverVehicle(vehicleId: String): Result<Unit> = try {
        val uid = requireUserId()
        require(vehicleId.isNotBlank()) { "اختر عربية معتمدة." }
        val driverId = resolveDriverDocId(uid)
        val activeRidesSnap = db.collectionGroup("rides")
            .whereEqualTo("driverId", driverId)
            .whereIn("status", listOf(RideStatus.ASSIGNED.wireValue, RideStatus.ARRIVED.wireValue, RideStatus.IN_PROGRESS.wireValue))
            .limit(1)
            .get()
            .await()
        check(activeRidesSnap.isEmpty) { "أكمل الرحلة الحالية قبل تغيير العربية." }

        val driverRef = db.collection("drivers").document(driverId)
        val vehicleRef = driverRef.collection("vehicles").document(vehicleId)
        db.runTransaction { tx ->
            val driverSnap = tx.get(driverRef)
            val vehicleSnap = tx.get(vehicleRef)
            check(vehicleSnap.exists() && vehicleSnap.getString("status") == "approved") {
                "لا يمكن اختيار عربية قبل اعتمادها."
            }
            check(driverSnap.getString("status") == "offline") {
                "اذهب إلى وضع غير متاح قبل تغيير العربية."
            }
            tx.update(
                driverRef,
                mapOf(
                    "activeVehicleId" to vehicleId,
                    "carNumber" to vehicleSnap.getString("carNumber").orEmpty(),
                    "plateNumber" to vehicleSnap.getString("plateNumber").orEmpty(),
                    "vehicleModel" to vehicleSnap.getString("vehicleModel").orEmpty(),
                    "vehicleColor" to vehicleSnap.getString("vehicleColor").orEmpty(),
                    "updatedAt" to System.currentTimeMillis()
                )
            )
        }.await()
        runCatching { syncPublicDriver(driverId) }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "drivers/*")
        Result.failure(e)
    }

    suspend fun reviewDriverVehicle(vehicle: DriverVehicle, approve: Boolean, reason: String = ""): Result<Unit> = try {
        requireUserId()
        require(vehicle.driverId.isNotBlank() && vehicle.id.isNotBlank()) {
            "بيانات طلب العربية غير مكتملة."
        }
        val driverRef = db.collection("drivers").document(vehicle.driverId)
        val vehicleRef = driverRef.collection("vehicles").document(vehicle.id)
        val cleanReason = reason.trim().take(250)
        var shouldSyncPublic = false

        db.runTransaction { tx ->
            val driverSnap = tx.get(driverRef)
            val vehicleSnap = tx.get(vehicleRef)
            check(driverSnap.exists() && vehicleSnap.exists()) { "طلب العربية غير موجود." }
            val currentStatus = vehicleSnap.getString("status").orEmpty()
            val activeVehicleId = driverSnap.getString("activeVehicleId").orEmpty()
            val driverStatus = driverSnap.getString("status").orEmpty()

            when (currentStatus) {
                "pending_review" -> {
                    if (approve) {
                        tx.update(
                            vehicleRef,
                            mapOf(
                                "status" to "approved",
                                "rejectionReason" to null,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (activeVehicleId.isBlank() || activeVehicleId == "legacy_primary") {
                            tx.update(
                                driverRef,
                                mapOf(
                                    "activeVehicleId" to vehicle.id,
                                    "carNumber" to vehicleSnap.getString("carNumber").orEmpty(),
                                    "plateNumber" to vehicleSnap.getString("plateNumber").orEmpty(),
                                    "vehicleModel" to vehicleSnap.getString("vehicleModel").orEmpty(),
                                    "vehicleColor" to vehicleSnap.getString("vehicleColor").orEmpty(),
                                    "updatedAt" to System.currentTimeMillis()
                                )
                            )
                            shouldSyncPublic = true
                        }
                    } else {
                        tx.update(
                            vehicleRef,
                            mapOf(
                                "status" to "rejected",
                                "rejectionReason" to cleanReason.ifBlank { "يرجى مراجعة بيانات العربية والصور." },
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                "removal_requested" -> {
                    if (approve) {
                        check(driverStatus == "offline" && activeVehicleId != vehicle.id) {
                            "لا يمكن إزالة عربية متصلة أو مختارة للعمل."
                        }
                        tx.update(
                            vehicleRef,
                            mapOf(
                                "status" to "removed",
                                "rejectionReason" to null,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.update(
                            vehicleRef,
                            mapOf(
                                "status" to "approved",
                                "rejectionReason" to cleanReason.ifBlank { "تم رفض طلب إزالة العربية." },
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                else -> error("تمت مراجعة هذا الطلب بالفعل.")
            }
        }.await()

        if (shouldSyncPublic) {
            runCatching { syncPublicDriver(vehicle.driverId) }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "drivers/${vehicle.driverId}/vehicles/${vehicle.id}")
        Result.failure(e)
    }

    suspend fun approveDriverApplication(
        application: DriverApplication,
        vehicleColorOverride: String,
        fleetNumberOverride: String
    ): Result<Unit> = try {
        requireUserId()
        val targetUid = application.userId.ifBlank { application.id }
        require(targetUid.isNotBlank()) { "معرف مقدم الطلب غير صالح" }
        val finalColor = vehicleColorOverride.trim().ifBlank { application.vehicleColor }
        val finalFleet = fleetNumberOverride.trim().ifBlank { application.fleetNumber.ifBlank { "DL-${targetUid.take(5)}" } }
        val fullName = listOf(application.firstName, application.fatherName, application.grandfatherName, application.familyName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "سائق دريم لاند" }

        val appRef = db.collection("users").document(targetUid).collection("driverApplications").document("current")
        val driverRef = db.collection("drivers").document(targetUid)
        val userEmail = runCatching {
            application.email?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
                ?: db.collection("users").document(targetUid).get().await().getString("email")?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
        }.getOrNull()
        val batch = db.batch()
        val approvedAt = application.approvedAt.takeIf { it > 0L }
            ?: if (application.status == "approved") {
                application.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
            } else {
                System.currentTimeMillis()
            }
        batch.update(
            appRef,
            mapOf(
                "status" to "approved",
                "rejectionReason" to null,
                "vehicleColor" to finalColor,
                "fleetNumber" to finalFleet,
                "approvedAt" to approvedAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            driverRef,
            mapOf(
                "id" to targetUid,
                "userId" to targetUid,
                "fullName" to fullName,
                "phoneNumber" to application.phoneNumber,
                "email" to userEmail,
                "company" to "elfayomy",
                "carNumber" to finalFleet,
                "plateNumber" to application.plateNumber,
                "vehicleModel" to application.vehicleModel.ifBlank { "سوزوكي إسبريسو" },
                "vehicleColor" to finalColor,
                "activeVehicleId" to "legacy_primary",
                "nationalId" to application.nationalId,
                "idFrontUrl" to application.idFrontUrl,
                "idBackUrl" to application.idBackUrl,
                "criminalRecordUrl" to application.criminalRecordUrl,
                "licenseUrl" to application.licenseUrl,
                "status" to "offline",
                "lat" to DreamlandCatalog.DREAMLAND_CENTER_LAT,
                "lng" to DreamlandCatalog.DREAMLAND_CENTER_LNG,
                "heading" to 0.0,
                "shiftId" to "shift_06",
                "verificationStatus" to "approved",
                "approvedAt" to approvedAt,
                "locationUpdatedAt" to approvedAt,
                "updatedAt" to approvedAt
            ).filterValues { it != null }
        )
        batch.set(
            driverRef.collection("vehicles").document("legacy_primary"),
            mapOf(
                "driverId" to targetUid,
                "driverName" to fullName,
                "driverPhone" to application.phoneNumber,
                "vehicleModel" to application.vehicleModel.ifBlank { "سوزوكي إسبريسو" },
                "vehicleColor" to finalColor,
                "carNumber" to finalFleet,
                "plateNumber" to application.plateNumber,
                "status" to "approved",
                "isLegacy" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        runCatching { syncPublicDriver(targetUid) }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun rejectDriverApplication(
        application: DriverApplication,
        reason: String
    ): Result<Unit> = try {
        requireUserId()
        val targetUid = application.userId.ifBlank { application.id }
        require(targetUid.isNotBlank()) { "معرف مقدم الطلب غير صالح" }
        db.collection("users").document(targetUid)
            .collection("driverApplications").document("current")
            .delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeSafetyAudioRecordings(): Flow<List<SafetyAudioRecording>> = flow {
        requireUserId()
        emitAll(
            db.collection("admin_safety_recordings")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        runCatching {
                            val createdRaw = doc.get("createdAt", com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            val createdTimestamp = when (createdRaw) {
                                is com.google.firebase.Timestamp -> createdRaw
                                is Number -> com.google.firebase.Timestamp(createdRaw.toLong() / 1000L, ((createdRaw.toLong() % 1000L) * 1_000_000L).toInt())
                                else -> null
                            }
                            SafetyAudioRecording(
                                id = doc.id,
                                rideId = doc.getString("rideId").orEmpty(),
                                userId = doc.getString("userId").orEmpty(),
                                localFilePath = doc.getString("localFilePath").orEmpty(),
                                localFallbackPath = doc.getString("localFallbackPath").orEmpty(),
                                storageUrl = doc.getString("storageUrl")?.takeIf { it.isNotBlank() },
                                durationSeconds = (doc.get("durationSeconds") as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
                                status = doc.getString("status").orEmpty().ifBlank { "pending_upload" },
                                driverId = doc.getString("driverId").orEmpty(),
                                driverName = doc.getString("driverName").orEmpty(),
                                driverPhone = doc.getString("driverPhone").orEmpty(),
                                carNumber = doc.getString("carNumber").orEmpty(),
                                pickupName = doc.getString("pickupName").orEmpty(),
                                destinationName = doc.getString("destinationName").orEmpty(),
                                buildingDetails = doc.getString("buildingDetails").orEmpty(),
                                passengerName = doc.getString("passengerName").orEmpty(),
                                passengerPhone = doc.getString("passengerPhone").orEmpty(),
                                rideStatus = doc.getString("rideStatus").orEmpty(),
                                uploadError = doc.getString("uploadError")?.takeIf { it.isNotBlank() },
                                createdAt = createdTimestamp
                            )
                        }.getOrNull()
                    }
                }
        )
    }

    fun observeTariffOverrides(): Flow<Map<Int, Int>> = flow {
        requireUserId()
        emitAll(
            db.collection("tariffs").snapshots().map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    val num = doc.id.toIntOrNull() ?: return@mapNotNull null
                    val fare = doc.getLong("fareEgp")?.toInt() ?: return@mapNotNull null
                    num to fare
                }.toMap()
            }
        )
    }

    suspend fun updateOfficialTariff(item: OfficialTariffItem, newFareEgp: Int): Result<Unit> = try {
        requireUserId()
        require(newFareEgp in 5..500) { "قيمة التعريفة غير صالحة" }
        db.collection("tariffs").document(item.number.toString()).set(
            mapOf(
                "number" to item.number,
                "route" to item.route,
                "rideType" to item.rideType,
                "fareEgp" to newFareEgp,
                "isShared" to item.isShared,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeAdminCompletedRides(): Flow<List<RideBooking>> = flow {
        requireUserId()
        emitAll(
            db.collectionGroup("rides")
                .whereEqualTo("status", "completed")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RideBooking::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                }
        )
    }

    fun observeDriverGoalSettings(): Flow<DriverGoalSettings> = flow {
        requireUserId()
        emitAll(
            db.collection("admin_settings").document("driver_goals")
                .snapshots()
                .map { doc ->
                    doc.toObject(DriverGoalSettings::class.java) ?: DriverGoalSettings()
                }
        )
    }

    suspend fun updateDriverGoalSettings(settings: DriverGoalSettings): Result<Unit> = try {
        requireUserId()
        db.collection("admin_settings").document("driver_goals").set(
            mapOf(
                "targetEarningsEgp" to settings.targetEarningsEgp.coerceIn(50, 50_000),
                "targetCompletedRides" to settings.targetCompletedRides.coerceIn(1, 200),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun ensureOfficialTariffsSeeded(): Result<Unit> = try {
        requireUserId()
        val collection = db.collection("tariffs")
        val snapshot = collection.get().await()
        val existingIds = snapshot.documents.mapTo(mutableSetOf()) { it.id }
        val missing = DreamlandCatalog.officialTariffList.filter { it.number.toString() !in existingIds }
        if (missing.isNotEmpty()) {
            val batch = db.batch()
            missing.forEach { item ->
                batch.set(
                    collection.document(item.number.toString()),
                    mapOf(
                        "number" to item.number,
                        "route" to item.route,
                        "rideType" to item.rideType,
                        "fareEgp" to item.fareEgp,
                        "isShared" to item.isShared,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // ===== Phase 2: Mapbox Directions API =====
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val mapboxToken: String by lazy { context.getString(R.string.mapbox_access_token) }

    /**
     * Fetch real road route polyline from Mapbox Directions API
     * Returns list of (lat, lng) points for the route
     */
    suspend fun fetchRoutePolyline(
        originLat: Double, originLng: Double,
        destLat: Double, destLng: Double,
        alternatives: Boolean = false
    ): Result<List<Pair<Double, Double>>> = withContext(Dispatchers.IO) {
        try {
            val url = "https://api.mapbox.com/directions/v5/mapbox/driving/" +
                "$originLng,$originLat;$destLng,$destLat" +
                "?geometries=polyline&overview=full&steps=true&annotations=distance,duration,speed" +
                "&alternatives=${if (alternatives) "true" else "false"}" +
                "&access_token=$mapboxToken"

            val request = Request.Builder().url(url).build()
            val response = httpClient.newCall(request).execute()
            
            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception("Directions API error: ${response.code} ${response.message}"))
            }
            
            val body = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response"))
            val json = JSONObject(body)
            val routes = json.getJSONArray("routes")
            
            if (routes.length() == 0) {
                return@withContext Result.failure(Exception("No routes found"))
            }
            
            // Use first route (best route)
            val geometry = routes.getJSONObject(0).getString("geometry")
            
            // Decode polyline using Google Maps Android Utils algorithm
            val points = decodePolyline(geometry)
            Result.success(points)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Decode Google polyline string to list of (lat, lng) pairs
     */
    private fun decodePolyline(encoded: String): List<Pair<Double, Double>> {
        val poly = mutableListOf<Pair<Double, Double>>()
        var index = 0
        var lat = 0L
        var lng = 0L
        
        while (index < encoded.length) {
            var b: Int
            var shift = 0
            var result = 0L
            do {
                b = encoded[index].toInt() - 63
                index++
                result = result or ((b and 0x1F).toLong() shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLat = if ((result and 1) != 0L) (result shr 1).inv() else (result shr 1)
            lat += dLat
            
            shift = 0
            result = 0L
            do {
                b = encoded[index].toInt() - 63
                index++
                result = result or ((b and 0x1F).toLong() shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLng = if ((result and 1) != 0L) (result shr 1).inv() else (result shr 1)
            lng += dLng
            
            poly.add((lat * 1e-5) to (lng * 1e-5))
        }
        return poly
    }

    // ===== Phase 2: Shift Summary Report (PDF/Excel) =====
    
    enum class ReportFormat { PDF, EXCEL }

    data class ShiftReportData(
        val driverName: String,
        val carNumber: String,
        val plateNumber: String,
        val shiftDate: String,
        val shiftStart: String?,
        val shiftEnd: String?,
        val rides: List<RideBooking>,
        val totalEarnings: Double,
        val totalDistance: Double,
        val totalTrips: Int,
        val privateTrips: Int,
        val sharedTrips: Int
    )

    /**
     * Generate shift report as PDF or Excel and save to Downloads
     */
    suspend fun generateShiftReport(
        driverId: String,
        shiftId: String,
        format: ReportFormat,
        context: Context
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val driverDoc = db.collection("drivers").document(driverId).get().await()
            if (!driverDoc.exists()) {
                return@withContext Result.failure(Exception("Driver not found"))
            }
            val driver = driverDoc.toObject(ShuttleDriver::class.java) ?: return@withContext Result.failure(Exception("Invalid driver data"))
            
            // Get rides for this shift (using driver's shift start time or today)
            val ridesQuery = db.collectionGroup("rides")
                .whereEqualTo("driverId", driverId)
                .whereEqualTo("status", RideStatus.COMPLETED.wireValue)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(500)
            
            val ridesSnapshot = ridesQuery.get().await()
            val rides = ridesSnapshot.toObjects(RideBooking::class.java)
            
            // Filter by shift if shiftStartedAt exists
            val shiftStartMs = driverDoc.getLong("shiftStartedAt") ?: java.util.Calendar.getInstance().run {
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
                timeInMillis
            }
            val shiftRides = rides.filter { ride ->
                (ride.createdAt?.seconds?.let { it * 1000L } ?: 0L) >= shiftStartMs
            }
            
            val totalEarnings = shiftRides.sumOf { it.fareEgp }
            val totalDistance = shiftRides.sumOf { it.distanceKm }
            val privateTrips = shiftRides.count { it.rideModeEnum == RideMode.PRIVATE }
            val sharedTrips = shiftRides.count { it.rideModeEnum == RideMode.SHARED }
            
            val reportData = ShiftReportData(
                driverName = driver.fullName,
                carNumber = driver.carNumber,
                plateNumber = driver.plateNumber,
                shiftDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(shiftStartMs)),
                shiftStart = driverDoc.getLong("shiftStartedAt")?.let { 
                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it)) 
                },
                shiftEnd = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
                rides = shiftRides,
                totalEarnings = totalEarnings,
                totalDistance = totalDistance,
                totalTrips = shiftRides.size,
                privateTrips = privateTrips,
                sharedTrips = sharedTrips
            )
            
            val fileName = "shift_report_${shiftId}_${System.currentTimeMillis()}.${if (format == ReportFormat.PDF) "pdf" else "xlsx"}"
            
            val file = when (format) {
                ReportFormat.PDF -> createPdfReport(reportData, fileName)
                ReportFormat.EXCEL -> createExcelReport(reportData, fileName)
            }
            
            // Save to Downloads using MediaStore
            val uri = saveToDownloads(context, file, fileName)
            Result.success(uri)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun createPdfReport(data: ShiftReportData, fileName: String): File {
        val tempFile = File.createTempFile("shift_report_", ".pdf")
        
        com.itextpdf.kernel.pdf.PdfWriter(tempFile.absolutePath).use { writer ->
            val pdf = com.itextpdf.kernel.pdf.PdfDocument(writer)
            val document = com.itextpdf.layout.Document(pdf)
            
            // Embed the bundled Arabic-capable font for PDF viewers that lack Arabic fonts.
            val arabicFontBytes = context.resources.openRawResource(R.font.cairo_regular).use { it.readBytes() }
            val font = com.itextpdf.kernel.font.PdfFontFactory.createFont(
                arabicFontBytes,
                com.itextpdf.io.font.PdfEncodings.IDENTITY_H,
                com.itextpdf.kernel.font.PdfFontFactory.EmbeddingStrategy.PREFER_EMBEDDED
            )
            val boldFont = com.itextpdf.kernel.font.PdfFontFactory.createFont(
                arabicFontBytes,
                com.itextpdf.io.font.PdfEncodings.IDENTITY_H,
                com.itextpdf.kernel.font.PdfFontFactory.EmbeddingStrategy.PREFER_EMBEDDED
            )
            
            // Helper to add RTL text
            fun addRtlParagraph(document: com.itextpdf.layout.Document, text: String, font: com.itextpdf.kernel.font.PdfFont, size: Float = 12f) {
                val paragraph = com.itextpdf.layout.element.Paragraph(text)
                    .setFont(font)
                    .setFontSize(size)
                    .setTextAlignment(com.itextpdf.layout.properties.TextAlignment.RIGHT)
                    .setBaseDirection(com.itextpdf.layout.properties.BaseDirection.RIGHT_TO_LEFT)
                document.add(paragraph)
            }
            
            // Header
            addRtlParagraph(document, "تقرير وردية شاتل دريم لاند", boldFont, 18f)
            addRtlParagraph(document, "الفيومي ترانسبورت - نظام إدارة الأسطول", font, 12f)
            document.add(com.itextpdf.layout.element.Paragraph("\n"))
            
            // Driver Info Table
            val driverTable = com.itextpdf.layout.element.Table(4).useAllAvailableWidth()
            val headerCells = listOf("الكابتن", "العربية", "اللوحة", "التاريخ")
            headerCells.forEach { driverTable.addHeaderCell(
                com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph(it).setFont(boldFont).setFontSize(10f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER))
            ) }
            driverTable.addCell(com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph(data.driverName).setFont(font).setFontSize(10f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER)))
            driverTable.addCell(com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph("شاتل ${data.carNumber}").setFont(font).setFontSize(10f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER)))
            driverTable.addCell(com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph(data.plateNumber).setFont(font).setFontSize(10f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER)))
            driverTable.addCell(com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph(data.shiftDate).setFont(font).setFontSize(10f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER)))
            document.add(driverTable)
            
            document.add(com.itextpdf.layout.element.Paragraph("\n"))
            
            // Shift Times
            addRtlParagraph(document, "بداية الوردية: ${data.shiftStart ?: "—"}    |    نهاية الوردية: ${data.shiftEnd ?: "—"}", font, 11f)
            document.add(com.itextpdf.layout.element.Paragraph("\n"))
            
            // Summary
            addRtlParagraph(document, "ملخص الوردية", boldFont, 14f)
            val summaryTable = com.itextpdf.layout.element.Table(2).useAllAvailableWidth()
            val summaryData = listOf(
                "إجمالي الرحلات" to data.totalTrips.toString(),
                "رحلات مخصوص" to data.privateTrips.toString(),
                "رحلات تحميل للفرد" to data.sharedTrips.toString(),
                "إجمالي الكيلومترات" to String.format(Locale.getDefault(), "%.1f كم", data.totalDistance),
                "إجمالي التحصيل (ج.م)" to data.totalEarnings.toInt().toString(),
                "متوسط الأجرة/رحلة" to if (data.totalTrips > 0) (data.totalEarnings / data.totalTrips).toInt().toString() else "0"
            )
            summaryData.forEach { (label, value) ->
                summaryTable.addCell(com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph(label).setFont(boldFont).setFontSize(10f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.RIGHT)))
                summaryTable.addCell(com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph(value).setFont(font).setFontSize(10f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER)))
            }
            document.add(summaryTable)
            
            document.add(com.itextpdf.layout.element.Paragraph("\n"))
            
            // Rides Detail Table
            if (data.rides.isNotEmpty()) {
                addRtlParagraph(document, "تفاصيل الرحلات", boldFont, 14f)
                val ridesTable = com.itextpdf.layout.element.Table(7).useAllAvailableWidth()
                val rideHeaders = listOf("#", "الالتقاط", "الوجهة", "المسافة", "النوع", "الأجرة", "الوقت")
                rideHeaders.forEach { ridesTable.addHeaderCell(
                    com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph(it).setFont(boldFont).setFontSize(8f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER))
                ) }
                
                data.rides.forEachIndexed { index, ride ->
                    val dateStr = ride.createdAt?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(it.toDate()) } ?: "—"
                    ridesTable.addCell(com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph("${index + 1}").setFont(font).setFontSize(8f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER)))
                    ridesTable.addCell(com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph(ride.pickupName).setFont(font).setFontSize(8f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER)))
                    ridesTable.addCell(com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph(ride.destinationName).setFont(font).setFontSize(8f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER)))
                    ridesTable.addCell(com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph("${ride.distanceKm} كم").setFont(font).setFontSize(8f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER)))
                    ridesTable.addCell(com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph(ride.rideModeEnum.arabicLabel).setFont(font).setFontSize(8f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER)))
                    ridesTable.addCell(com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph("${ride.fareEgp.toInt()} ج.م").setFont(font).setFontSize(8f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER)))
                    ridesTable.addCell(com.itextpdf.layout.element.Cell().add(com.itextpdf.layout.element.Paragraph(dateStr).setFont(font).setFontSize(8f).setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER)))
                }
                document.add(ridesTable)
            }
            
            document.add(com.itextpdf.layout.element.Paragraph("\n\n"))
            addRtlParagraph(document, "تم إنشاء التقرير تلقائياً بواسطة نظام الفيومي ترانسبورت", font, 10f)
            addRtlParagraph(document, "تاريخ الإنشاء: ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())}", font, 10f)
            
            document.close()
        }
        return tempFile
    }

    private fun createExcelReport(data: ShiftReportData, fileName: String): File {
        val tempFile = File.createTempFile("shift_report_", ".xlsx")
        
        val workbook = org.apache.poi.xssf.usermodel.XSSFWorkbook()
        val sheet = workbook.createSheet("تقرير الوردية")
        
        // Styles
        val headerStyle = workbook.createCellStyle()
        val headerFont = workbook.createFont()
        headerFont.setBold(true)
        headerFont.fontHeightInPoints = 12
        headerStyle.setFont(headerFont)
        headerStyle.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER)
        headerStyle.setFillForegroundColor(org.apache.poi.ss.usermodel.IndexedColors.LIGHT_BLUE.index)
        headerStyle.setFillPattern(org.apache.poi.ss.usermodel.FillPatternType.SOLID_FOREGROUND)
        
        val titleStyle = workbook.createCellStyle()
        val titleFont = workbook.createFont()
        titleFont.setBold(true)
        titleFont.fontHeightInPoints = 16
        titleStyle.setFont(titleFont)
        
        val dataStyle = workbook.createCellStyle()
        dataStyle.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER)
        
        var rowIdx = 0
        
        // Title
        var row = sheet.createRow(rowIdx++)
        var cell = row.createCell(0)
        cell.setCellValue("تقرير وردية شاتل دريم لاند")
        cell.setCellStyle(titleStyle)
        sheet.addMergedRegion(org.apache.poi.ss.util.CellRangeAddress(0, 0, 0, 6))
        
        row = sheet.createRow(rowIdx++)
        cell = row.createCell(0)
        cell.setCellValue("الفيومي ترانسبورت - نظام إدارة الأسطول")
        sheet.addMergedRegion(org.apache.poi.ss.util.CellRangeAddress(1, 1, 0, 6))
        
        rowIdx++ // empty row
        
        // Driver Info
        val driverHeaders = arrayOf("الكابتن", "العربية", "اللوحة", "التاريخ", "بداية الوردية", "نهاية الوردية", "")
        row = sheet.createRow(rowIdx++)
        driverHeaders.forEachIndexed { i, h ->
            cell = row.createCell(i)
            cell.setCellValue(h)
            cell.setCellStyle(headerStyle)
        }
        
        row = sheet.createRow(rowIdx++)
        val driverValues = arrayOf(
            data.driverName, "شاتل ${data.carNumber}", data.plateNumber, data.shiftDate,
            data.shiftStart ?: "—", data.shiftEnd ?: "—", ""
        )
        driverValues.forEachIndexed { i, v ->
            cell = row.createCell(i)
            cell.setCellValue(v)
            cell.setCellStyle(dataStyle)
        }
        
        rowIdx++ // empty row
        
        // Summary
        val summaryHeaders = arrayOf("البند", "القيمة", "", "", "", "", "")
        row = sheet.createRow(rowIdx++)
        summaryHeaders.forEachIndexed { i, h ->
            cell = row.createCell(i)
            cell.setCellValue(h)
            cell.setCellStyle(headerStyle)
        }
        
        val summaryData = listOf(
            "إجمالي الرحلات" to data.totalTrips.toString(),
            "رحلات مخصوص" to data.privateTrips.toString(),
            "رحلات تحميل للفرد" to data.sharedTrips.toString(),
            "إجمالي الكيلومترات" to String.format(Locale.getDefault(), "%.1f كم", data.totalDistance),
            "إجمالي التحصيل (ج.م)" to data.totalEarnings.toInt().toString(),
            "متوسط الأجرة/رحلة" to if (data.totalTrips > 0) (data.totalEarnings / data.totalTrips).toInt().toString() else "0"
        )
        
        summaryData.forEach { (label, value) ->
            row = sheet.createRow(rowIdx++)
            row.createCell(0).apply { setCellValue(label); setCellStyle(dataStyle) }
            row.createCell(1).apply { setCellValue(value); setCellStyle(dataStyle) }
        }
        
        rowIdx++ // empty row
        
        // Rides Detail
        if (data.rides.isNotEmpty()) {
            val rideHeaders = arrayOf("#", "الالتقاط", "الوجهة", "المسافة (كم)", "النوع", "الأجرة (ج.م)", "الوقت")
            row = sheet.createRow(rowIdx++)
            rideHeaders.forEachIndexed { i, h ->
                cell = row.createCell(i)
                cell.setCellValue(h)
                cell.setCellStyle(headerStyle)
            }
            
            data.rides.forEachIndexed { index, ride ->
                row = sheet.createRow(rowIdx++)
                val dateStr = ride.createdAt?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(it.toDate()) } ?: "—"
                val rideValues = arrayOf(
                    (index + 1).toString(),
                    ride.pickupName,
                    ride.destinationName,
                    ride.distanceKm.toString(),
                    ride.rideModeEnum.arabicLabel,
                    ride.fareEgp.toInt().toString(),
                    dateStr
                )
                rideValues.forEachIndexed { i, v ->
                    cell = row.createCell(i)
                    cell.setCellValue(v)
                    cell.setCellStyle(dataStyle)
                }
            }
        }
        
        rowIdx += 2
        row = sheet.createRow(rowIdx++)
        cell = row.createCell(0)
        cell.setCellValue("تم إنشاء التقرير تلقائياً بواسطة نظام الفيومي ترانسبورت - ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())}")
        sheet.addMergedRegion(org.apache.poi.ss.util.CellRangeAddress(rowIdx - 1, rowIdx - 1, 0, 6))
        
        // Auto-size columns
        (0..6).forEach { sheet.autoSizeColumn(it) }
        
        FileOutputStream(tempFile).use { fos -> workbook.write(fos) }
        workbook.close()
        
        return tempFile
    }

    private fun saveToDownloads(context: Context, file: File, fileName: String): Uri {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val downloadsDirectory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadsDirectory.exists() && !downloadsDirectory.mkdirs()) {
                throw IOException("Could not create the Downloads directory")
            }
            val destination = File(downloadsDirectory, fileName)
            file.copyTo(destination, overwrite = true)
            return androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                destination
            )
        }

        val resolver = context.contentResolver
        val contentValues = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, if (fileName.endsWith(".pdf")) "application/pdf" else "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
            put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)!!
        resolver.openOutputStream(uri).use { outputStream ->
            file.inputStream().use { inputStream -> inputStream.copyTo(outputStream!!) }
        }
        return uri
    }

    fun observeAllFleetDriversForAdmin(): Flow<List<ShuttleDriver>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("drivers")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        runCatching { doc.toObject(ShuttleDriver::class.java)?.copy(id = doc.id) }.getOrNull()
                    }.sortedWith(
                        compareByDescending<ShuttleDriver> { it.status in setOf("available", "busy") }
                            .thenByDescending { it.verificationStatus == "approved" }
                            .thenByDescending { it.updatedAt }
                    )
                }
                .catch { error -> throw handleStreamError(error, "drivers", uid) }
        )
    }

    fun observeAllUsersForAdmin(): Flow<List<ResidentProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        runCatching {
                            doc.toObject(
                                ResidentProfile::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )?.copy(id = doc.id)
                        }.getOrNull()
                    }.sortedByDescending { it.boundAt ?: it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> throw handleStreamError(error, "users", uid) }
        )
    }

    suspend fun ensureAndVerifyDeviceBinding(): Result<DeviceLockState> = try {
        val user = auth.currentUser ?: return Result.success(DeviceLockState.Idle)
        val uid = user.uid
        val deviceId = DeviceBindingManager.getOrCreateDeviceId(context)
        val deviceLabel = DeviceBindingManager.getDeviceLabel()
        val rawEmail = DeviceBindingManager.normalizeEmail(user.email)

        if (DeviceBindingManager.isAdminExempt(rawEmail)) {
            return Result.success(DeviceLockState.Unlocked)
        }

        val now = System.currentTimeMillis()
        val userRef = db.collection("users").document(uid)
        val userSnap = runCatching { userRef.get().await() }.getOrNull()
        val effectiveEmail = rawEmail.ifBlank {
            DeviceBindingManager.normalizeEmail(userSnap?.getString("email"))
        }

        if (effectiveEmail.isNotBlank()) {
            val emailHash = DeviceBindingManager.hashEmail(effectiveEmail)
            val lockRef = db.collection("email_device_locks").document(emailHash)
            val lockSnap = runCatching { lockRef.get().await() }.getOrNull()
            val boundDevice = lockSnap?.getString("boundDeviceId")?.takeIf { it.isNotBlank() }
            if (boundDevice != null && boundDevice != deviceId) {
                val boundLabel = lockSnap.getString("boundDeviceLabel").orEmpty().ifBlank { "جهاز آخر مسجل" }
                val boundAt = lockSnap.getLong("boundAt") ?: now
                return Result.success(DeviceLockState.Locked(effectiveEmail, boundLabel, boundAt))
            }

            if (boundDevice == null) {
                if (lockSnap?.exists() == true) {
                    lockRef.update(
                        mapOf(
                            "ownerUid" to uid,
                            "boundDeviceId" to deviceId,
                            "boundDeviceLabel" to deviceLabel,
                            "boundAt" to now,
                            "updatedAt" to now
                        )
                    ).await()
                } else {
                    lockRef.set(
                        mapOf(
                            "emailHash" to emailHash,
                            "email" to effectiveEmail,
                            "ownerUid" to uid,
                            "boundDeviceId" to deviceId,
                            "boundDeviceLabel" to deviceLabel,
                            "boundAt" to now,
                            "updatedAt" to now
                        )
                    ).await()
                }
            }

            if (userSnap?.exists() == true) {
                val existingUserBound = userSnap.getString("boundDeviceId")?.takeIf { it.isNotBlank() }
                if (existingUserBound != null && existingUserBound != deviceId) {
                    val boundLabel = userSnap.getString("boundDeviceLabel").orEmpty().ifBlank { "جهاز آخر مسجل" }
                    val boundAt = userSnap.getLong("boundAt") ?: now
                    return Result.success(DeviceLockState.Locked(effectiveEmail, boundLabel, boundAt))
                }
                if (existingUserBound == null) {
                    runCatching {
                        userRef.update(
                            mapOf(
                                "boundDeviceId" to deviceId,
                                "boundDeviceLabel" to deviceLabel,
                                "boundDeviceEmail" to effectiveEmail,
                                "boundAt" to now,
                                "lastLoginMethod" to "google",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            return Result.success(DeviceLockState.Unlocked)
        }

        // Phone-only user device check
        if (userSnap?.exists() == true) {
            val existingUserBound = userSnap.getString("boundDeviceId")?.takeIf { it.isNotBlank() }
            if (existingUserBound != null && existingUserBound != deviceId) {
                val identifier = userSnap.getString("phoneNumber").orEmpty().ifBlank { userSnap.getString("displayName").orEmpty() }
                val boundLabel = userSnap.getString("boundDeviceLabel").orEmpty().ifBlank { "جهاز آخر مسجل" }
                val boundAt = userSnap.getLong("boundAt") ?: now
                return Result.success(DeviceLockState.Locked(identifier, boundLabel, boundAt))
            }
            if (existingUserBound == null) {
                runCatching {
                    userRef.update(
                        mapOf(
                            "boundDeviceId" to deviceId,
                            "boundDeviceLabel" to deviceLabel,
                            "boundAt" to now,
                            "lastLoginMethod" to "phone",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }
        Result.success(DeviceLockState.Unlocked)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("ShuttleRepository", "verifyDeviceBinding failed", e)
        Result.failure(e)
    }

    suspend fun adminUnlockUserDevice(profile: ResidentProfile): Result<Unit> = try {
        requireUserId()
        val now = System.currentTimeMillis()
        val userRef = db.collection("users").document(profile.userId)
        userRef.update(
            mapOf(
                "boundDeviceId" to null,
                "boundDeviceLabel" to null,
                "boundDeviceEmail" to null,
                "boundAt" to null,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val candidateEmails = listOfNotNull(profile.boundDeviceEmail, profile.email)
            .map { DeviceBindingManager.normalizeEmail(it) }
            .filter { it.isNotBlank() }
            .distinct()
        for (email in candidateEmails) {
            val lockRef = db.collection("email_device_locks").document(DeviceBindingManager.hashEmail(email))
            runCatching {
                val snap = lockRef.get().await()
                if (snap.exists()) {
                    lockRef.update(
                        mapOf(
                            "boundDeviceId" to null,
                            "boundDeviceLabel" to null,
                            "boundAt" to null,
                            "updatedAt" to now
                        )
                    ).await()
                }
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteAllSafetyAudioRecordings(): Result<SafetyPurgeSummary> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            var firestoreDeleted = 0
            while (true) {
                val snap = db.collection("admin_safety_recordings").limit(300).get().await()
                if (snap.isEmpty) break
                val batch = db.batch()
                snap.documents.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
                firestoreDeleted += snap.size()
            }

            var cloudinaryDeleted = 0
            var cloudinaryMsg: String? = null
            val token = runCatching { auth.currentUser?.getIdToken(true)?.await()?.token }.getOrNull()
            if (!token.isNullOrBlank()) {
                val endpoint = "https://europe-west1-elfayomy-8a5b1.cloudfunctions.net/deleteAllSafetyRecordingsCloudinary"
                val request = Request.Builder()
                    .url(endpoint)
                    .addHeader("Authorization", "Bearer $token")
                    .post("{}".toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                    .build()
                runCatching {
                    sharedUploadClient.newCall(request).execute().use { resp ->
                        val raw = resp.body?.string().orEmpty()
                        val json = runCatching { JSONObject(raw) }.getOrNull()
                        cloudinaryDeleted = json?.optInt("cloudinaryDeleted", 0) ?: 0
                        val serverFs = json?.optInt("firestoreDeleted", 0) ?: 0
                        firestoreDeleted += serverFs
                        cloudinaryMsg = json?.optString("message")?.takeIf { it.isNotBlank() }
                    }
                }.onFailure { err ->
                    Log.w("ShuttleRepository", "Cloudinary purge endpoint unreachable for $uid: ${err.message}")
                    cloudinaryMsg = "تم تصفير قاعدة البيانات بنجاح. لتصفير ملفات Cloudinary تلقائياً يلزم نشر الدالة السحابية وتهيئة مفاتيح Cloudinary Admin."
                }
            }
            Result.success(
                SafetyPurgeSummary(
                    firestoreDeletedCount = firestoreDeleted,
                    cloudinaryDeletedCount = cloudinaryDeleted,
                    cloudinaryMessage = cloudinaryMsg
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}


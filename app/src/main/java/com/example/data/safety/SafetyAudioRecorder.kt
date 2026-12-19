package com.example.data.safety

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import com.example.BuildConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class RecordedAudioResult(
    val file: File,
    val durationSeconds: Long
)

/**
 * Manages compressed AAC/M4A audio recording for ride safety (supports long 1-3 hour rides cleanly)
 * and optional upload to Firebase Storage.
 */
class SafetyAudioRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startTimeMs: Long = 0L

    val isRecording: Boolean
        get() = recorder != null

    fun startRecording(rideId: String): Result<File> {
        if (recorder != null) {
            currentFile?.let { return Result.success(it) }
        }
        return try {
            val dir = File(context.noBackupFilesDir, "safety_recordings").apply { mkdirs() }
            val safeRide = rideId.ifBlank { "manual" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val file = File(dir, "ride_${safeRide}_${System.currentTimeMillis()}.m4a")

            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(22050)
                setAudioEncodingBitRate(32000) // ~14 MB per hour, suitable for long 1-3h rides
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            currentFile = file
            startTimeMs = System.currentTimeMillis()
            Result.success(file)
        } catch (e: Exception) {
            releaseRecorder()
            Result.failure(e)
        }
    }

    fun discardRecording() {
        val mr = recorder
        val file = currentFile
        currentFile = null
        if (mr != null) {
            runCatching { mr.stop() }
        }
        releaseRecorder()
        if (file != null) {
            runCatching { file.delete() }
        }
    }

    fun stopRecording(): RecordedAudioResult? {
        val mr = recorder ?: return null
        val file = currentFile
        currentFile = null
        val elapsedSec = ((System.currentTimeMillis() - startTimeMs) / 1000L).coerceAtLeast(1L)
        return try {
            mr.stop()
            releaseRecorder()
            if (file != null && file.exists() && file.length() > 1024L && elapsedSec >= 2L) {
                RecordedAudioResult(file = file, durationSeconds = elapsedSec)
            } else {
                file?.let { runCatching { it.delete() } }
                null
            }
        } catch (_: Exception) {
            releaseRecorder()
            if (file != null && file.exists() && file.length() > 1024L && elapsedSec >= 2L) {
                RecordedAudioResult(file = file, durationSeconds = elapsedSec)
            } else {
                file?.let { runCatching { it.delete() } }
                null
            }
        }
    }

    fun elapsedSeconds(): Long {
        if (recorder == null || startTimeMs <= 0L) return 0L
        return ((System.currentTimeMillis() - startTimeMs) / 1000L).coerceAtLeast(0L)
    }

    private fun releaseRecorder() {
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
        startTimeMs = 0L
    }

    private val uploadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    suspend fun uploadRecordingToStorage(userId: String, rideId: String, file: File): Result<String> {
        return withContext(Dispatchers.IO) {
            val rawCloud = BuildConfig.CLOUDINARY_CLOUD_NAME.trim()
            val cloudName = if (
                rawCloud.isBlank() ||
                rawCloud.contains("your_") ||
                rawCloud.equals("elfayomy", ignoreCase = true)
            ) "pqmibwen" else rawCloud
            val rawPreset = BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim()
            val uploadPreset = if (rawPreset.isBlank() || rawPreset.contains("your_")) "elfayomy" else rawPreset
            if (!file.isFile || file.length() == 0L) {
                return@withContext Result.failure(IOException("ملف التسجيل غير موجود أو فارغ"))
            }
            val safeUserId = userId.ifBlank { "anonymous" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val safeFolder = "elfayomy/safety_recordings/$safeUserId"
            // Cloudinary classifies audio (.m4a/AAC) under the "video" resource_type.
            val endpoints = listOf(
                "https://api.cloudinary.com/v1_1/$cloudName/video/upload",
                "https://api.cloudinary.com/v1_1/$cloudName/auto/upload"
            )
            var lastError: Exception? = null
            for (endpoint in endpoints) {
                repeat(2) { attempt ->
                    try {
                        val fileBody = object : RequestBody() {
                            override fun contentType() = "audio/mp4".toMediaTypeOrNull()
                            override fun contentLength() = file.length()
                            override fun writeTo(sink: BufferedSink) {
                                file.source().use { source -> sink.writeAll(source) }
                            }
                        }
                        val body = MultipartBody.Builder()
                            .setType(MultipartBody.FORM)
                            .addFormDataPart("file", file.name, fileBody)
                            .addFormDataPart("upload_preset", uploadPreset)
                            .addFormDataPart("folder", safeFolder)
                            .build()
                        val request = Request.Builder()
                            .url(endpoint)
                            .post(body)
                            .build()
                        val secureUrl = uploadClient.newCall(request).execute().use { response ->
                            val responseText = response.body?.string().orEmpty()
                            if (!response.isSuccessful) {
                                val detail = runCatching {
                                    JSONObject(responseText).optJSONObject("error")?.optString("message")
                                }.getOrNull().orEmpty()
                                val friendly = if (detail.contains("Unknown API key", ignoreCase = true)) {
                                    "رفض Cloudinary الرفع (Unknown API key): الرفع بدون مفتاح يتطلب تحويل upload_preset إلى Unsigned والتأكد من تطابق VITE_CLOUDINARY_CLOUD_NAME وVITE_CLOUDINARY_UPLOAD_PRESET في Secrets."
                                } else {
                                    detail.takeIf { it.isNotBlank() } ?: "فشل رفع الملف (${response.code})"
                                }
                                throw IOException(friendly)
                            }
                            JSONObject(responseText).optString("secure_url")
                                .takeIf { it.startsWith("https://") }
                                ?: throw IOException("لم يُرجع الخادم رابطاً صالحاً للتشغيل")
                        }
                        runCatching { file.delete() }
                        return@withContext Result.success(secureUrl)
                    } catch (error: Exception) {
                        lastError = error
                        if (attempt == 0) delay(900L)
                    }
                }
            }
            Result.failure(lastError ?: IOException("تعذر رفع التسجيل"))
        }
    }

    data class PendingSafetyUpload(
        val recordingId: String,
        val rideId: String,
        val localFilePath: String,
        val durationSeconds: Long,
        val rideOwnerUserId: String = ""
    )

    private val prefs by lazy {
        context.getSharedPreferences("safety_audio_pending_uploads", Context.MODE_PRIVATE)
    }

    fun enqueuePendingUpload(
        recordingId: String,
        rideId: String,
        localFilePath: String,
        durationSeconds: Long,
        rideOwnerUserId: String = ""
    ) {
        val json = JSONObject().apply {
            put("recordingId", recordingId)
            put("rideId", rideId)
            put("localFilePath", localFilePath)
            put("durationSeconds", durationSeconds)
            put("rideOwnerUserId", rideOwnerUserId)
        }.toString()
        prefs.edit().putString(recordingId, json).apply()
    }

    fun getPendingUploads(): List<PendingSafetyUpload> {
        return prefs.all.values.mapNotNull { raw ->
            val str = raw as? String ?: return@mapNotNull null
            runCatching {
                val obj = JSONObject(str)
                PendingSafetyUpload(
                    recordingId = obj.getString("recordingId"),
                    rideId = obj.optString("rideId", ""),
                    localFilePath = obj.getString("localFilePath"),
                    durationSeconds = obj.optLong("durationSeconds", 0L),
                    rideOwnerUserId = obj.optString("rideOwnerUserId", "")
                )
            }.getOrNull()
        }
    }

    fun removePendingUpload(recordingId: String) {
        prefs.edit().remove(recordingId).apply()
    }
}

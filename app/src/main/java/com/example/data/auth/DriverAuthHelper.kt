package com.example.data.auth

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val DRIVER_LINK_ENDPOINT =
    "https://europe-west1-elfayomy-8a5b1.cloudfunctions.net/linkExistingDriver"

sealed interface DriverLinkOutcome {
    data class Success(
        val driverId: String,
        val fullName: String,
        val carNumber: String
    ) : DriverLinkOutcome

    data class NotApproved(val message: String) : DriverLinkOutcome
    data class NeedsAdminReview(val message: String) : DriverLinkOutcome
    data class GenericDenied(val message: String) : DriverLinkOutcome
    data class Error(val message: String) : DriverLinkOutcome
}

object OtpRateLimiter {
    private const val PREFS = "shuttle_otp_rate_limit"
    private const val KEY_LAST_SENT_AT = "last_sent_ms"
    private const val KEY_WINDOW_START = "window_start_ms"
    private const val KEY_ATTEMPTS = "window_attempts"
    private const val COOLDOWN_MS = 60_000L
    private const val WINDOW_MS = 15 * 60_000L
    private const val MAX_ATTEMPTS_PER_WINDOW = 5

    fun checkCanSend(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastSent = prefs.getLong(KEY_LAST_SENT_AT, 0L)
        val remainingCooldownSec = ((COOLDOWN_MS - (now - lastSent)) / 1000L).coerceAtLeast(0L)
        if (lastSent > 0L && now - lastSent < COOLDOWN_MS) {
            return "يرجى الانتظار $remainingCooldownSec ثانية قبل إعادة إرسال رمز التحقق."
        }
        val windowStart = prefs.getLong(KEY_WINDOW_START, 0L)
        val attempts = if (now - windowStart > WINDOW_MS) 0 else prefs.getInt(KEY_ATTEMPTS, 0)
        if (attempts >= MAX_ATTEMPTS_PER_WINDOW) {
            return "تم تجاوز الحد المسموح لمحاولات الإرسال مؤقتاً. حاول مرة أخرى بعد 15 دقيقة."
        }
        return null
    }

    fun recordAttempt(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val windowStart = prefs.getLong(KEY_WINDOW_START, 0L)
        val inSameWindow = now - windowStart <= WINDOW_MS
        val nextAttempts = if (inSameWindow) prefs.getInt(KEY_ATTEMPTS, 0) + 1 else 1
        prefs.edit()
            .putLong(KEY_LAST_SENT_AT, now)
            .putLong(KEY_WINDOW_START, if (inSameWindow) windowStart else now)
            .putInt(KEY_ATTEMPTS, nextAttempts)
            .apply()
    }
}

suspend fun linkExistingDriverViaBackend(confirmName: String? = null): DriverLinkOutcome =
    withContext(Dispatchers.IO) {
        val user = Firebase.auth.currentUser
            ?: return@withContext DriverLinkOutcome.Error("يرجى تسجيل الدخول بالهاتف أو البريد الإلكتروني أولاً.")

        val token = runCatching { user.getIdToken(false).await()?.token }.getOrNull()
        if (token.isNullOrBlank()) {
            return@withContext DriverLinkOutcome.Error("تعذر قراءة جلسة الدخول الحالية، أعد المحاولة.")
        }

        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()

        val payload = JSONObject().apply {
            if (!confirmName.isNullOrBlank()) {
                put("confirmName", confirmName.trim())
            }
        }.toString()

        val request = Request.Builder()
            .url(DRIVER_LINK_ENDPOINT)
            .addHeader("Authorization", "Bearer $token")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                val code = json?.optString("code").orEmpty()
                val message = json?.optString("message").orEmpty()

                if (response.isSuccessful && json?.optBoolean("ok") == true) {
                    // Refresh Firebase ID token so updated custom claims (driver=true, driverId) take effect immediately
                    runCatching { user.getIdToken(true).await() }
                    return@withContext DriverLinkOutcome.Success(
                        driverId = json.optString("driverId"),
                        fullName = json.optString("fullName"),
                        carNumber = json.optString("carNumber")
                    )
                }

                when (code) {
                    "NOT_APPROVED" -> DriverLinkOutcome.NotApproved(
                        message.ifBlank { "حساب السائق غير معتمد أو موقوف حالياً. يرجى مراجعة الإدارة." }
                    )
                    "DUPLICATE_REVIEW", "ACCOUNT_CONFLICT" -> DriverLinkOutcome.NeedsAdminReview(
                        message.ifBlank { "تعذر إتمام الربط تلقائياً، يرجى مراجعة الإدارة." }
                    )
                    "GENERIC_DENIED" -> DriverLinkOutcome.GenericDenied(
                        message.ifBlank { "تعذر مطابقة بيانات السائق. تأكد من الرقم المسجل أو تواصل مع الإدارة." }
                    )
                    else -> DriverLinkOutcome.Error(
                        message.ifBlank {
                            if (response.code == 404) {
                                "خدمة ربط السائقين غير منشورة بعد على الخادم."
                            } else {
                                "تعذر إتمام التحقق من السائق حالياً (${response.code})."
                            }
                        }
                    )
                }
            }
        } catch (_: IOException) {
            DriverLinkOutcome.Error("تعذر الاتصال بالخادم، تحقق من الإنترنت وحاول مجدداً.")
        } catch (_: Exception) {
            DriverLinkOutcome.Error("حدث خطأ غير متوقع أثناء التحقق من حساب السائق.")
        }
    }

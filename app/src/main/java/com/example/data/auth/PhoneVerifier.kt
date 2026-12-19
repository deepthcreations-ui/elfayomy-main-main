package com.example.data.auth

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

/**
 * Provider-agnostic free phone verification contract.
 * Implementations:
 *  - [TelegramContactVerifier]: 100% free via Telegram bot contact-share + Cloudflare Worker.
 *  - [DebugFakePhoneVerifier]: DEBUG builds only (never active in release).
 */
interface PhoneVerifier {
    suspend fun start(phoneE164: String): Result<VerificationSession>
    suspend fun pollUntilVerified(
        session: VerificationSession,
        timeoutMs: Long = 180_000L,
        onStatusUpdate: (String) -> Unit = {}
    ): Result<String>
}

data class VerificationSession(
    val nonce: String,
    val pollSecret: String,
    val phoneE164: String,
    val deepLink: String?,
    val expiresInSeconds: Int = 600
)

private val sharedVerifyHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
}

private fun generatePollSecret(): String {
    val bytes = ByteArray(24)
    SecureRandom().nextBytes(bytes)
    return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
}

/**
 * Launches the Telegram bot deep link safely (works with Android 11+ <queries> visibility).
 * Falls back to the browser if Telegram is not installed.
 */
fun launchTelegramVerificationLink(context: Context, deepLink: String): Boolean {
    val uri = Uri.parse(deepLink)
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

/**
 * Free Telegram contact-share verifier backed by Cloudflare Workers (free tier).
 * Set [baseUrl] to your deployed worker URL once created via wrangler deploy.
 */
class TelegramContactVerifier(
    private val baseUrl: String
) : PhoneVerifier {

    override suspend fun start(phoneE164: String): Result<VerificationSession> = withContext(Dispatchers.IO) {
        val normalized = EgyptPhoneValidator.normalizeToE164(phoneE164)
            ?: return@withContext Result.failure(IllegalArgumentException("يرجى إدخال رقم موبايل مصري صحيح."))
        val endpoint = baseUrl.trimEnd('/')
        if (endpoint.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("رابط خدمة التحقق المجانية (Telegram Worker) غير مضبوط بعد.")
            )
        }

        val pollSecret = generatePollSecret()
        val payload = JSONObject()
            .put("phone", normalized)
            .put("pollSecret", pollSecret)
            .toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url("$endpoint/v1/verify/start")
            .post(payload)
            .build()

        try {
            sharedVerifyHttpClient.newCall(request).execute().use { resp ->
                val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                if (resp.isSuccessful && json?.optBoolean("ok") == true) {
                    val nonce = json.optString("nonce")
                    val deepLink = json.optString("deepLink").takeIf { it.startsWith("https://t.me/") }
                    val expires = json.optInt("expiresInSeconds", 600)
                    Result.success(
                        VerificationSession(
                            nonce = nonce,
                            pollSecret = pollSecret,
                            phoneE164 = normalized,
                            deepLink = deepLink,
                            expiresInSeconds = expires
                        )
                    )
                } else {
                    val message = json?.optString("message")?.takeIf { it.isNotBlank() }
                        ?: when (resp.code) {
                            429 -> "تم إرسال طلبات كثيرة. انتظر دقيقة وحاول مجدداً."
                            else -> "تعذر بدء التحقق عبر تيليجرام (${resp.code})."
                        }
                    Result.failure(IllegalStateException(message))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Result.failure(IllegalStateException("تعذر الاتصال بخدمة التحقق. تحقق من الإنترنت."))
        }
    }

    override suspend fun pollUntilVerified(
        session: VerificationSession,
        timeoutMs: Long,
        onStatusUpdate: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val endpoint = baseUrl.trimEnd('/')
        val deadline = System.currentTimeMillis() + timeoutMs
        var backoffMs = 2_000L

        while (System.currentTimeMillis() < deadline) {
            val url = Uri.parse("$endpoint/v1/verify/status").buildUpon()
                .appendQueryParameter("nonce", session.nonce)
                .appendQueryParameter("pollSecret", session.pollSecret)
                .build()
                .toString()
            val req = Request.Builder().url(url).get().build()
            try {
                sharedVerifyHttpClient.newCall(req).execute().use { resp ->
                    val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                    when {
                        resp.code == 410 -> return@withContext Result.failure(
                            IllegalStateException("انتهت صلاحية جلسة التحقق. ابدأ من جديد.")
                        )
                        resp.isSuccessful && json?.optString("status") == "verified" -> {
                            val token = json.optString("customToken").takeIf { it.isNotBlank() }
                                ?: return@withContext Result.failure(
                                    IllegalStateException("لم يُرجع الخادم رمز جلسة صالح.")
                                )
                            return@withContext Result.success(token)
                        }
                        else -> onStatusUpdate("في انتظار تأكيد الرقم من بوت تيليجرام...")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                onStatusUpdate("انقطع الاتصال مؤقتاً، جاري إعادة المحاولة...")
            }
            delay(backoffMs)
            backoffMs = (backoffMs + 500L).coerceAtMost(5_000L)
        }
        Result.failure(IllegalStateException("انتهت مهلة انتظار تأكيد تيليجرام. حاول مجدداً."))
    }

    suspend fun signInWithVerifiedToken(customToken: String): Result<Unit> = try {
        Firebase.auth.signInWithCustomToken(customToken).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

/**
 * Debug-only verifier so UI flows can be tested locally without deploying Telegram yet.
 * Strictly guarded by BuildConfig.DEBUG and fails closed in release builds.
 */
class DebugFakePhoneVerifier : PhoneVerifier {
    override suspend fun start(phoneE164: String): Result<VerificationSession> {
        if (!BuildConfig.DEBUG) {
            return Result.failure(SecurityException("Debug verifier is disabled in release builds."))
        }
        val normalized = EgyptPhoneValidator.normalizeToE164(phoneE164)
            ?: return Result.failure(IllegalArgumentException("رقم غير صالح"))
        return Result.success(
            VerificationSession(
                nonce = "debug_${System.currentTimeMillis()}",
                pollSecret = generatePollSecret(),
                phoneE164 = normalized,
                deepLink = null
            )
        )
    }

    override suspend fun pollUntilVerified(
        session: VerificationSession,
        timeoutMs: Long,
        onStatusUpdate: (String) -> Unit
    ): Result<String> {
        if (!BuildConfig.DEBUG) {
            return Result.failure(SecurityException("Debug verifier is disabled in release builds."))
        }
        onStatusUpdate("وضع التطوير فقط — محاكاة التحقق")
        delay(800L)
        return Result.failure(
            IllegalStateException("وضع التطوير: اربط TELEGRAM_VERIFY_WORKER_URL لإصدار توكن Firebase حقيقي.")
        )
    }
}

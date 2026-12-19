package com.example.data.auth

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

object EgyptPhoneValidator {
    /**
     * Normalizes Egyptian mobile numbers into E.164 (+201XXXXXXXXX).
     * Accepts: 01012345678, 1012345678, +201012345678, 201012345678.
     */
    fun normalizeToE164(rawInput: String): String? {
        val digits = rawInput.filter { it.isDigit() }
        val localTenDigits = when {
            digits.startsWith("20") && digits.length == 12 -> digits.substring(2)
            digits.startsWith("0") && digits.length == 11 -> digits.substring(1)
            digits.length == 10 -> digits
            else -> return null
        }
        val validPrefix = localTenDigits.startsWith("10") ||
            localTenDigits.startsWith("11") ||
            localTenDigits.startsWith("12") ||
            localTenDigits.startsWith("15")
        return if (validPrefix && localTenDigits.length == 10) "+20$localTenDigits" else null
    }

    fun maskE164(e164: String): String {
        if (e164.length < 8) return e164
        val prefix = e164.take(5)
        val suffix = e164.takeLast(2)
        return "$prefix••••••$suffix"
    }
}

sealed interface PhoneVerificationResult {
    data class CodeSent(
        val verificationId: String,
        val resendToken: PhoneAuthProvider.ForceResendingToken
    ) : PhoneVerificationResult

    data object AutoVerified : PhoneVerificationResult
    data class Failed(val arabicMessage: String) : PhoneVerificationResult
}

fun startFirebasePhoneVerification(
    context: Context,
    phoneE164: String,
    resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    onAutoSignedIn: () -> Unit,
    onCodeSent: (String, PhoneAuthProvider.ForceResendingToken) -> Unit,
    onError: (String) -> Unit
) {
    val activity = context.findActivity()
    if (activity == null) {
        onError("تعذر بدء التحقق من رقم الهاتف في هذه الشاشة")
        return
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            Firebase.auth.signInWithCredential(credential)
                .addOnSuccessListener { onAutoSignedIn() }
                .addOnFailureListener { exc ->
                    Log.e("PhoneAuth", "Auto sign-in failed", exc)
                    onError(mapPhoneAuthError(exc))
                }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.e("PhoneAuth", "Phone verification failed", e)
            onError(mapPhoneAuthError(e))
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId, token)
        }
    }

    runCatching { Firebase.auth.setLanguageCode("ar") }

    val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(phoneE164)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)

    if (resendToken != null) {
        builder.setForceResendingToken(resendToken)
    }

    try {
        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    } catch (e: Exception) {
        Log.e("PhoneAuth", "Phone verification invocation failed", e)
        onError(mapPhoneAuthError(e))
    }
}

suspend fun verifyFirebaseOtpCode(
    verificationId: String,
    smsCode: String
): Result<Unit> {
    return try {
        val credential = PhoneAuthProvider.getCredential(verificationId, smsCode.trim())
        Firebase.auth.signInWithCredential(credential).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("PhoneAuth", "OTP verification failed", e)
        Result.failure(IllegalStateException(mapPhoneAuthError(e)))
    }
}

internal fun shouldSuggestGoogleFallback(errorMessage: String?): Boolean {
    if (errorMessage.isNullOrBlank()) return false
    return errorMessage.contains("Google")
}

internal fun mapPhoneAuthError(e: Exception): String {
    val authCode = (e as? FirebaseAuthException)?.errorCode
    val rawMessage = e.message.orEmpty()
    return when {
        e is FirebaseNetworkException ->
            "تعذر الاتصال بالإنترنت. يرجى التحقق من الشبكة والمحاولة مرة أخرى."
        e is FirebaseTooManyRequestsException ->
            "تم إرسال طلبات كثيرة خلال وقت قصير. يرجى الانتظار قليلاً ثم المحاولة."
        e is FirebaseAuthInvalidCredentialsException -> {
            if (authCode == "ERROR_INVALID_VERIFICATION_CODE") {
                "رمز التأكيد غير صحيح، تأكد من الأرقام وأعد المحاولة."
            } else if (authCode == "ERROR_SESSION_EXPIRED") {
                "انتهت صلاحية رمز التأكيد. اضغط إعادة إرسال للحصول على رمز جديد."
            } else {
                "رقم الهاتف أو رمز التأكيد غير صالح."
            }
        }
        authCode == "ERROR_OPERATION_NOT_ALLOWED" ||
            rawMessage.contains("17006") ||
            rawMessage.contains("operation is not allowed", ignoreCase = true) ||
            rawMessage.contains("provider is disabled", ignoreCase = true) ->
            "خدمة التحقق برقم الهاتف غير مفعّلة حالياً في Firebase Console لهذا المشروع. فعّل Phone من Authentication ← Sign-in method أو سجّل الدخول بحساب Google."
        authCode in setOf(
            "ERROR_MISSING_CLIENT_IDENTIFIER",
            "ERROR_CAPTCHA_CHECK_FAILED",
            "ERROR_APP_NOT_AUTHORIZED"
        ) ||
            rawMessage.contains("Integrity API", ignoreCase = true) ||
            rawMessage.contains("reCAPTCHA", ignoreCase = true) ||
            rawMessage.contains("Play Store", ignoreCase = true) ->
            "تعذر التحقق الأمني من الجهاز (Play Integrity / reCAPTCHA) على هذا المحاكي أو الجهاز. يمكنك المتابعة الآن بحساب Google."
        e is FirebaseAuthException ->
            "تعذر إتمام التحقق ($authCode). تأكد من تفعيل مصادقة الهاتف في Firebase أو استخدم Google."
        else ->
            "حدث خطأ أثناء التحقق من رقم الهاتف. يرجى المحاولة لاحقاً أو المتابعة بحساب Google."
    }
}



private const val TWILIO_SEND_OTP_URL =
    "https://elfayomy-shuttle-auth.chinese-portal.workers.dev/send-twilio-otp"
private const val TWILIO_VERIFY_OTP_URL =
    "https://elfayomy-shuttle-auth.chinese-portal.workers.dev/verify-twilio-otp"

const val TWILIO_BACKEND_SESSION_ID = "twilio_backend_session"

fun startTwilioPhoneVerification(
    scope: CoroutineScope,
    phoneE164: String,
    onCodeSent: () -> Unit,
    onError: (String) -> Unit
) {
    scope.launch {
        sendTwilioOtpViaBackend(phoneE164)
            .onSuccess { onCodeSent() }
            .onFailure { error -> onError(error.message ?: "تعذر إرسال رمز التحقق.") }
    }
}

suspend fun sendTwilioOtpViaBackend(phoneE164: String): Result<String> = withContext(Dispatchers.IO) {
    val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
    val body = JSONObject().put("phoneE164", phoneE164).toString()
        .toRequestBody("application/json; charset=utf-8".toMediaType())
    val req = Request.Builder().url(TWILIO_SEND_OTP_URL).post(body).build()
    try {
        client.newCall(req).execute().use { resp ->
            val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
            val msg = json?.optString("message").orEmpty()
            if (resp.isSuccessful && json?.optBoolean("ok") == true) {
                Result.success(msg.ifBlank { "تم إرسال رمز التحقق إلى هاتفك." })
            } else {
                Result.failure(IllegalStateException(msg.ifBlank { "تعذر إرسال رمز التحقق (${resp.code})." }))
            }
        }
    } catch (_: IOException) {
        Result.failure(IllegalStateException("تعذر الاتصال بالخادم، تحقق من الإنترنت."))
    }
}

suspend fun verifyTwilioOtpViaBackend(phoneE164: String, code: String): Result<Unit> =
    withContext(Dispatchers.IO) {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
        val body = JSONObject()
            .put("phoneE164", phoneE164)
            .put("code", code.trim())
            .toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val req = Request.Builder().url(TWILIO_VERIFY_OTP_URL).post(body).build()
        try {
            val customToken = client.newCall(req).execute().use { resp ->
                val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                val msg = json?.optString("message").orEmpty()
                if (resp.isSuccessful && json?.optBoolean("ok") == true) {
                    json.optString("customToken").takeIf { it.isNotBlank() }
                        ?: throw IllegalStateException("لم يُرجع الخادم رمز جلسة صالح.")
                } else {
                    throw IllegalStateException(msg.ifBlank { "رمز التحقق غير صحيح (${resp.code})." })
                }
            }
            Firebase.auth.signInWithCustomToken(customToken).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "تعذر تأكيد رمز التحقق."))
        }
    }

private const val WHATSAPP_SEND_OTP_URL =
    "https://elfayomy-shuttle-auth.chinese-portal.workers.dev/whatsapp/send-otp"
private const val WHATSAPP_VERIFY_OTP_URL =
    "https://elfayomy-shuttle-auth.chinese-portal.workers.dev/whatsapp/verify-otp"

const val WHATSAPP_BACKEND_SESSION_ID = "whatsapp_backend_session"

sealed interface WhatsappSendOtpOutcome {
    data class Sent(
        val messageId: String,
        val displayMessage: String
    ) : WhatsappSendOtpOutcome

    data class NotReadyFallbackAvailable(
        val code: String,
        val arabicMessage: String
    ) : WhatsappSendOtpOutcome

    data class Failed(
        val arabicMessage: String
    ) : WhatsappSendOtpOutcome
}

suspend fun sendWhatsappOtpViaBackend(phoneE164: String): WhatsappSendOtpOutcome =
    withContext(Dispatchers.IO) {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
        val body = JSONObject()
            .put("phoneE164", phoneE164)
            .toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val req = Request.Builder().url(WHATSAPP_SEND_OTP_URL).post(body).build()
        try {
            client.newCall(req).execute().use { resp ->
                val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                val msg = json?.optString("message").orEmpty()
                val code = json?.optString("code").orEmpty()
                if (resp.isSuccessful && json?.optBoolean("ok") == true) {
                    WhatsappSendOtpOutcome.Sent(
                        messageId = json.optString("messageId"),
                        displayMessage = msg.ifBlank { "تم إرسال رمز التحقق عبر واتساب بنجاح." }
                    )
                } else if (code in setOf(
                        "WHATSAPP_NOT_READY",
                        "COEXISTENCE_REQUIRED",
                        "TEMPLATE_NOT_APPROVED",
                        "META_SEND_FAILED"
                    )
                ) {
                    WhatsappSendOtpOutcome.NotReadyFallbackAvailable(
                        code = code,
                        arabicMessage = msg.ifBlank { "خدمة واتساب قيد التجهيز، يمكنك الإرسال عبر SMS الآن." }
                    )
                } else {
                    WhatsappSendOtpOutcome.Failed(
                        msg.ifBlank { "تعذر إرسال رمز التحقق عبر واتساب (${resp.code})." }
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            WhatsappSendOtpOutcome.Failed("تعذر الاتصال بخادم واتساب، تحقق من الإنترنت.")
        } catch (e: Exception) {
            WhatsappSendOtpOutcome.Failed(e.message ?: "تعذر إرسال رمز التحقق عبر واتساب.")
        }
    }

suspend fun verifyWhatsappOtpViaBackend(phoneE164: String, code: String): Result<Unit> =
    withContext(Dispatchers.IO) {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
        val body = JSONObject()
            .put("phoneE164", phoneE164)
            .put("code", code.trim())
            .toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val req = Request.Builder().url(WHATSAPP_VERIFY_OTP_URL).post(body).build()
        try {
            val customToken = client.newCall(req).execute().use { resp ->
                val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                val msg = json?.optString("message").orEmpty()
                if (resp.isSuccessful && json?.optBoolean("ok") == true) {
                    json.optString("customToken").takeIf { it.isNotBlank() }
                        ?: throw IllegalStateException("لم يُرجع الخادم رمز جلسة صالح.")
                } else {
                    throw IllegalStateException(msg.ifBlank { "رمز التحقق غير صحيح (${resp.code})." })
                }
            }
            Firebase.auth.signInWithCustomToken(customToken).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "تعذر تأكيد رمز التحقق."))
        }
    }


package com.example.data.auth

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

sealed interface DeviceLockState {
    data object Idle : DeviceLockState
    data object Checking : DeviceLockState
    data object Unlocked : DeviceLockState
    data class Locked(
        val email: String,
        val boundDeviceLabel: String,
        val boundAt: Long
    ) : DeviceLockState
    data class Error(val message: String) : DeviceLockState
}

object DeviceBindingManager {
    private const val PREFS_NAME = "elfayomy_device_binding_prefs"
    private const val KEY_DEVICE_ID = "persistent_device_id_v1"
    const val ADMIN_EXEMPT_EMAIL = "yooooosef.tv@gmail.com"

    fun normalizeEmail(email: String?): String =
        email?.trim()?.lowercase(Locale.ROOT).orEmpty()

    fun isAdminExempt(email: String?): Boolean =
        normalizeEmail(email) == ADMIN_EXEMPT_EMAIL

    fun hashEmail(email: String): String =
        sha256Hex(normalizeEmail(email))

    @SuppressLint("HardwareIds")
    fun getOrCreateDeviceId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cached = prefs.getString(KEY_DEVICE_ID, null)?.takeIf { it.length >= 16 }
        if (cached != null) return cached

        val androidId = runCatching {
            Settings.Secure.getString(context.applicationContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()?.trim().orEmpty()

        val rawSeed = if (androidId.length >= 8 && androidId != "9774d56d682e549c") {
            "elfayomy-device-$androidId"
        } else {
            "elfayomy-uuid-${UUID.randomUUID()}"
        }
        val hashed = sha256Hex(rawSeed).take(48)
        prefs.edit().putString(KEY_DEVICE_ID, hashed).apply()
        return hashed
    }

    fun getDeviceLabel(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val combined = when {
            manufacturer.isBlank() && model.isBlank() -> "جهاز أندرويد"
            model.lowercase(Locale.ROOT).startsWith(manufacturer.lowercase(Locale.ROOT)) -> model
            else -> "$manufacturer $model".trim()
        }
        return combined.take(120).ifBlank { "جهاز أندرويد" }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

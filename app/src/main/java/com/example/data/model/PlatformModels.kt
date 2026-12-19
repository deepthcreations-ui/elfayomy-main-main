package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import org.json.JSONObject

/**
 * Multi-tenant-ready domain models for Dispatch, Hardware GPS Tracking,
 * Financial Rules, Price Versioning, Promotions, and Company Branding.
 */
@Keep
@IgnoreExtraProperties
data class DispatchSettings(
    val companyId: String = "elfayomy_dreamland",
    val mode: String = "auto", // auto | manual
    val maxSearchRadiusKm: Double = 8.0,
    val driverResponseTimeoutSec: Int = 45,
    val updatedAtMillis: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class FinancialConfig(
    val companyId: String = "elfayomy_dreamland",
    val pricingVersion: Int = 1,
    val commissionPercent: Double = 15.0,
    val baseFareEgp: Double = 15.0,
    val perKmRateEgp: Double = 8.0,
    val perMinuteRateEgp: Double = 1.0,
    val minimumFareEgp: Double = 20.0,
    val fixedServiceFeeEgp: Double = 0.0,
    val updatedAtMillis: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class PricingRuleVersion(
    @DocumentId val id: String = "",
    val companyId: String = "elfayomy_dreamland",
    val versionNumber: Int = 1,
    val baseFareEgp: Double = 15.0,
    val perKmRateEgp: Double = 8.0,
    val perMinuteRateEgp: Double = 1.0,
    val minimumFareEgp: Double = 20.0,
    val commissionPercent: Double = 15.0,
    val note: String = "",
    val createdBy: String = "",
    val createdAtMillis: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class PromotionRule(
    @DocumentId val id: String = "",
    val companyId: String = "elfayomy_dreamland",
    val code: String = "",
    val title: String = "",
    val targetType: String = "customer", // customer | driver
    val discountType: String = "fixed_egp", // fixed_egp | percent | bonus_egp
    val value: Double = 0.0,
    val minTripsRequired: Int = 0,
    val maxUses: Int = 100,
    val usedCount: Int = 0,
    val active: Boolean = true,
    val startAtMillis: Long = 0L,
    val expiresAtMillis: Long = 0L,
    val createdAtMillis: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class CompanyBrandingConfig(
    val companyId: String = "elfayomy_dreamland",
    val companyName: String = "الفيومي ترانسبورت",
    val supportPhone: String = "",
    val whatsappSupportNumber: String = "",
    val emergencyPhone: String = "",
    val websiteUrl: String = "",
    val facebookUrl: String = "",
    val instagramUrl: String = "",
    val qrBookingUrl: String = "",
    val updatedAtMillis: Long = 0L
)

/**
 * Hardware GPS tracking unit installed inside a vehicle (independent of the driver's phone).
 */
@Keep
@IgnoreExtraProperties
data class GpsDeviceRecord(
    @DocumentId val id: String = "",
    val companyId: String = "elfayomy_dreamland",
    val deviceId: String = "",
    val providerName: String = "generic_webhook",
    val simNumber: String = "",
    val vehicleCode: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val speedKmh: Double = 0.0,
    val heading: Float = 0f,
    val ignitionOn: Boolean = false,
    val lastHeartbeatAtMillis: Long = 0L,
    val connectivityStatus: String = "awaiting_hardware" // online | offline | awaiting_hardware
)

@Keep
@IgnoreExtraProperties
data class GpsAlertEvent(
    @DocumentId val id: String = "",
    val companyId: String = "elfayomy_dreamland",
    val dedupKey: String = "",
    val deviceId: String = "",
    val vehicleCode: String = "",
    val alertType: String = "", // out_of_zone | restricted_zone | overspeed | offline | inactivity
    val message: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val speedKmh: Double = 0.0,
    val resolved: Boolean = false,
    val createdAtMillis: Long = 0L
)

/**
 * Normalized telemetry packet emitted by any external GPS hardware provider adapter.
 */
data class NormalizedGpsTelemetry(
    val deviceId: String,
    val latitude: Double,
    val longitude: Double,
    val speedKmh: Double,
    val heading: Float,
    val ignitionOn: Boolean,
    val timestampMillis: Long
)

interface GpsProviderAdapter {
    val providerKey: String
    fun parseWebhookPayload(jsonBody: String): Result<NormalizedGpsTelemetry>
}

class GenericWebhookGpsAdapter : GpsProviderAdapter {
    override val providerKey: String = "generic_webhook"

    override fun parseWebhookPayload(jsonBody: String): Result<NormalizedGpsTelemetry> = runCatching {
        val obj = JSONObject(jsonBody)
        val deviceId = obj.optString("deviceId").ifBlank { obj.optString("imei") }.trim()
        require(deviceId.isNotEmpty()) { "Missing deviceId/imei" }
        val lat = obj.getDouble("lat")
        val lng = obj.getDouble("lng")
        require(lat in -90.0..90.0 && lng in -180.0..180.0) { "Invalid GPS coordinates" }
        NormalizedGpsTelemetry(
            deviceId = deviceId,
            latitude = lat,
            longitude = lng,
            speedKmh = obj.optDouble("speedKmh", 0.0).coerceAtLeast(0.0),
            heading = obj.optDouble("heading", 0.0).toFloat(),
            ignitionOn = obj.optBoolean("ignition", false),
            timestampMillis = obj.optLong("timestamp", System.currentTimeMillis())
        )
    }
}

/**
 * Meta WhatsApp Cloud API & Business App Coexistence status synced from Firestore (whatsapp_config/status).
 * Never stores app secrets or system-user tokens on client devices.
 */
@Keep
@IgnoreExtraProperties
data class WhatsappCoexistenceConfig(
    val metaAppId: String = "",
    val metaConfigId: String = "",
    val businessPhoneNumber: String = "",
    val wabaId: String = "",
    val phoneNumberId: String = "",
    val displayPhoneNumber: String = "",
    val verifiedName: String = "",
    val coexistenceStatus: String = "needs_configuration",
    val platformType: String = "",
    val isOnBizApp: Boolean = false,
    val codeVerificationStatus: String = "",
    val qualityRating: String = "",
    val accountReviewStatus: String = "",
    val businessVerificationStatus: String = "",
    val eligibilityChecked: Boolean = false,
    val eligibilityPassed: Boolean = false,
    val eligibilityRegionSupported: Boolean = true,
    val eligibilityReason: String = "",
    val migrationLockEnforced: Boolean = true,
    val webhookSubscribed: Boolean = false,
    val webhookUrl: String = "https://europe-west1-elfayomy-8a5b1.cloudfunctions.net/whatsappWebhook",
    val workerWebhookUrl: String = "https://elfayomy-shuttle-auth.chinese-portal.workers.dev/whatsapp/webhook",
    val lastEmbeddedSignupUrl: String = "",
    val templateName: String = "fayoumi_auth_otp",
    val templateLanguage: String = "ar",
    val templateId: String = "",
    val templateStatus: String = "NOT_CREATED",
    val templateRejectionReason: String = "",
    val historySyncStatus: String = "not_requested",
    val lastFinishEventType: String = "",
    val lastWebhookAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class WhatsappOtpLog(
    @DocumentId val id: String = "",
    val wamid: String = "",
    val maskedPhone: String = "",
    val templateName: String = "",
    val status: String = "accepted",
    val errorSummary: String = "",
    val channel: String = "whatsapp_cloud_api",
    val verifiedAtMillis: Long = 0L,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class WhatsappWebhookEvent(
    @DocumentId val id: String = "",
    val wabaId: String = "",
    val field: String = "",
    val eventType: String = "",
    val wamid: String = "",
    val recipientMasked: String = "",
    val summary: String = "",
    val createdAtMillis: Long = 0L
)


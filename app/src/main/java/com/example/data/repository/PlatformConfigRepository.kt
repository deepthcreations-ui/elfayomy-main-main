package com.example.data.repository

import android.util.Log
import com.example.data.location.GeoBoundaryConfig
import com.example.data.location.GeoPoint
import com.example.data.location.GeoZonePolygon
import com.example.data.location.GeographicService
import com.example.data.model.CompanyBrandingConfig
import com.example.data.model.DispatchSettings
import com.example.data.model.FinancialConfig
import com.example.data.model.GpsAlertEvent
import com.example.data.model.GpsDeviceRecord
import com.example.data.model.PricingRuleVersion
import com.example.data.model.PromotionRule
import com.example.data.model.WhatsappCoexistenceConfig
import com.example.data.model.WhatsappOtpLog
import com.example.data.model.WhatsappWebhookEvent
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

private const val TAG_PLATFORM_REPO = "PlatformConfigRepo"

/**
 * Firestore-backed repository for operational platform settings:
 * - Operational GeoJSON boundary (admin_settings/geo_boundary)
 * - Dispatch mode (admin_settings/dispatch_settings)
 * - Financial rules (admin_settings/financial_config) + immutable price versioning (pricing_versions)
 * - Promotions & loyalty rules (promotions)
 * - Company branding & support links (company_branding/default)
 * - External hardware GPS device registry (gps_devices) & deduplicated alerts (gps_alerts)
 */
class PlatformConfigRepository(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val _geoBoundary = MutableStateFlow(GeographicService.getActiveConfig())
    val geoBoundary: StateFlow<GeoBoundaryConfig> = _geoBoundary.asStateFlow()

    private val _dispatchSettings = MutableStateFlow(DispatchSettings())
    val dispatchSettings: StateFlow<DispatchSettings> = _dispatchSettings.asStateFlow()

    private val _financialConfig = MutableStateFlow(FinancialConfig())
    val financialConfig: StateFlow<FinancialConfig> = _financialConfig.asStateFlow()

    private val _pricingVersions = MutableStateFlow<List<PricingRuleVersion>>(emptyList())
    val pricingVersions: StateFlow<List<PricingRuleVersion>> = _pricingVersions.asStateFlow()

    private val _promotions = MutableStateFlow<List<PromotionRule>>(emptyList())
    val promotions: StateFlow<List<PromotionRule>> = _promotions.asStateFlow()

    private val _brandingConfig = MutableStateFlow(CompanyBrandingConfig())
    val brandingConfig: StateFlow<CompanyBrandingConfig> = _brandingConfig.asStateFlow()

    private val _gpsDevices = MutableStateFlow<List<GpsDeviceRecord>>(emptyList())
    val gpsDevices: StateFlow<List<GpsDeviceRecord>> = _gpsDevices.asStateFlow()

    private val _gpsAlerts = MutableStateFlow<List<GpsAlertEvent>>(emptyList())
    val gpsAlerts: StateFlow<List<GpsAlertEvent>> = _gpsAlerts.asStateFlow()

    private val _whatsappConfig = MutableStateFlow(WhatsappCoexistenceConfig())
    val whatsappConfig: StateFlow<WhatsappCoexistenceConfig> = _whatsappConfig.asStateFlow()

    private val _whatsappOtpLogs = MutableStateFlow<List<WhatsappOtpLog>>(emptyList())
    val whatsappOtpLogs: StateFlow<List<WhatsappOtpLog>> = _whatsappOtpLogs.asStateFlow()

    private val _whatsappWebhookEvents = MutableStateFlow<List<WhatsappWebhookEvent>>(emptyList())
    val whatsappWebhookEvents: StateFlow<List<WhatsappWebhookEvent>> = _whatsappWebhookEvents.asStateFlow()

    private val _whatsappActionLoading = MutableStateFlow(false)
    val whatsappActionLoading: StateFlow<Boolean> = _whatsappActionLoading.asStateFlow()

    private val _whatsappSignupLaunchUrl = MutableStateFlow<String?>(null)
    val whatsappSignupLaunchUrl: StateFlow<String?> = _whatsappSignupLaunchUrl.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val functions: FirebaseFunctions by lazy {
        FirebaseFunctions.getInstance("europe-west1")
    }

    private val adminListeners = mutableListOf<ListenerRegistration>()
    private var publicListeners = mutableListOf<ListenerRegistration>()

    fun startPublicListeners() {
        stopPublicListeners()
        publicListeners += firestore.collection("company_branding").document("default")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG_PLATFORM_REPO, "branding listener error", err)
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    _brandingConfig.value = CompanyBrandingConfig(
                        companyId = snap.getString("companyId").orEmpty().ifBlank { "elfayomy_dreamland" },
                        companyName = snap.getString("companyName").orEmpty().ifBlank { "الفيومي ترانسبورت" },
                        supportPhone = snap.getString("supportPhone").orEmpty(),
                        whatsappSupportNumber = snap.getString("whatsappSupportNumber").orEmpty(),
                        emergencyPhone = snap.getString("emergencyPhone").orEmpty(),
                        websiteUrl = snap.getString("websiteUrl").orEmpty(),
                        facebookUrl = snap.getString("facebookUrl").orEmpty(),
                        instagramUrl = snap.getString("instagramUrl").orEmpty(),
                        qrBookingUrl = snap.getString("qrBookingUrl").orEmpty(),
                        updatedAtMillis = snap.getLong("updatedAtMillis") ?: 0L
                    )
                }
            }

        publicListeners += firestore.collection("admin_settings").document("geo_boundary")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    // Non-admins may be denied reading admin_settings; gracefully retain current config
                    Log.d(TAG_PLATFORM_REPO, "geo_boundary listener skipped: ${err.message}")
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    val parsed = mapGeoBoundary(snap.data.orEmpty())
                    GeographicService.updateActiveConfig(parsed)
                    _geoBoundary.value = parsed
                }
            }
    }

    fun startAdminListeners() {
        stopAdminListeners()

        adminListeners += firestore.collection("admin_settings").document("dispatch_settings")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG_PLATFORM_REPO, "dispatch_settings listener error", err)
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    _dispatchSettings.value = DispatchSettings(
                        companyId = snap.getString("companyId").orEmpty().ifBlank { "elfayomy_dreamland" },
                        mode = snap.getString("mode").orEmpty().ifBlank { "auto" },
                        maxSearchRadiusKm = snap.getDouble("maxSearchRadiusKm") ?: 8.0,
                        driverResponseTimeoutSec = (snap.getLong("driverResponseTimeoutSec") ?: 45L).toInt(),
                        updatedAtMillis = snap.getLong("updatedAtMillis") ?: 0L
                    )
                }
            }

        adminListeners += firestore.collection("admin_settings").document("financial_config")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG_PLATFORM_REPO, "financial_config listener error", err)
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    _financialConfig.value = FinancialConfig(
                        companyId = snap.getString("companyId").orEmpty().ifBlank { "elfayomy_dreamland" },
                        pricingVersion = (snap.getLong("pricingVersion") ?: 1L).toInt(),
                        commissionPercent = snap.getDouble("commissionPercent") ?: 15.0,
                        baseFareEgp = snap.getDouble("baseFareEgp") ?: 15.0,
                        perKmRateEgp = snap.getDouble("perKmRateEgp") ?: 8.0,
                        perMinuteRateEgp = snap.getDouble("perMinuteRateEgp") ?: 1.0,
                        minimumFareEgp = snap.getDouble("minimumFareEgp") ?: 20.0,
                        fixedServiceFeeEgp = snap.getDouble("fixedServiceFeeEgp") ?: 0.0,
                        updatedAtMillis = snap.getLong("updatedAtMillis") ?: 0L
                    )
                }
            }

        adminListeners += firestore.collection("pricing_versions")
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .limit(30)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG_PLATFORM_REPO, "pricing_versions listener error", err)
                    return@addSnapshotListener
                }
                _pricingVersions.value = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching {
                        PricingRuleVersion(
                            id = doc.id,
                            companyId = doc.getString("companyId").orEmpty().ifBlank { "elfayomy_dreamland" },
                            versionNumber = (doc.getLong("versionNumber") ?: 1L).toInt(),
                            baseFareEgp = doc.getDouble("baseFareEgp") ?: 15.0,
                            perKmRateEgp = doc.getDouble("perKmRateEgp") ?: 8.0,
                            perMinuteRateEgp = doc.getDouble("perMinuteRateEgp") ?: 1.0,
                            minimumFareEgp = doc.getDouble("minimumFareEgp") ?: 20.0,
                            commissionPercent = doc.getDouble("commissionPercent") ?: 15.0,
                            note = doc.getString("note").orEmpty(),
                            createdBy = doc.getString("createdBy").orEmpty(),
                            createdAtMillis = doc.getLong("createdAtMillis") ?: 0L
                        )
                    }.getOrNull()
                }
            }

        adminListeners += firestore.collection("promotions")
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG_PLATFORM_REPO, "promotions listener error", err)
                    return@addSnapshotListener
                }
                _promotions.value = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching {
                        PromotionRule(
                            id = doc.id,
                            companyId = doc.getString("companyId").orEmpty().ifBlank { "elfayomy_dreamland" },
                            code = doc.getString("code").orEmpty(),
                            title = doc.getString("title").orEmpty(),
                            targetType = doc.getString("targetType").orEmpty().ifBlank { "customer" },
                            discountType = doc.getString("discountType").orEmpty().ifBlank { "fixed_egp" },
                            value = doc.getDouble("value") ?: 0.0,
                            minTripsRequired = (doc.getLong("minTripsRequired") ?: 0L).toInt(),
                            maxUses = (doc.getLong("maxUses") ?: 100L).toInt(),
                            usedCount = (doc.getLong("usedCount") ?: 0L).toInt(),
                            active = doc.getBoolean("active") ?: true,
                            startAtMillis = doc.getLong("startAtMillis") ?: 0L,
                            expiresAtMillis = doc.getLong("expiresAtMillis") ?: 0L,
                            createdAtMillis = doc.getLong("createdAtMillis") ?: 0L
                        )
                    }.getOrNull()
                }
            }

        adminListeners += firestore.collection("gps_devices")
            .limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG_PLATFORM_REPO, "gps_devices listener error", err)
                    return@addSnapshotListener
                }
                _gpsDevices.value = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching {
                        GpsDeviceRecord(
                            id = doc.id,
                            companyId = doc.getString("companyId").orEmpty().ifBlank { "elfayomy_dreamland" },
                            deviceId = doc.getString("deviceId").orEmpty().ifBlank { doc.id },
                            providerName = doc.getString("providerName").orEmpty().ifBlank { "generic_webhook" },
                            simNumber = doc.getString("simNumber").orEmpty(),
                            vehicleCode = doc.getString("vehicleCode").orEmpty(),
                            driverId = doc.getString("driverId").orEmpty(),
                            driverName = doc.getString("driverName").orEmpty(),
                            latitude = doc.getDouble("latitude") ?: 0.0,
                            longitude = doc.getDouble("longitude") ?: 0.0,
                            speedKmh = doc.getDouble("speedKmh") ?: 0.0,
                            heading = (doc.getDouble("heading") ?: 0.0).toFloat(),
                            ignitionOn = doc.getBoolean("ignitionOn") ?: false,
                            lastHeartbeatAtMillis = doc.getLong("lastHeartbeatAtMillis") ?: 0L,
                            connectivityStatus = doc.getString("connectivityStatus").orEmpty().ifBlank { "awaiting_hardware" }
                        )
                    }.getOrNull()
                }
            }

        adminListeners += firestore.collection("gps_alerts")
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG_PLATFORM_REPO, "gps_alerts listener error", err)
                    return@addSnapshotListener
                }
                _gpsAlerts.value = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching {
                        GpsAlertEvent(
                            id = doc.id,
                            companyId = doc.getString("companyId").orEmpty().ifBlank { "elfayomy_dreamland" },
                            dedupKey = doc.getString("dedupKey").orEmpty(),
                            deviceId = doc.getString("deviceId").orEmpty(),
                            vehicleCode = doc.getString("vehicleCode").orEmpty(),
                            alertType = doc.getString("alertType").orEmpty(),
                            message = doc.getString("message").orEmpty(),
                            latitude = doc.getDouble("latitude") ?: 0.0,
                            longitude = doc.getDouble("longitude") ?: 0.0,
                            speedKmh = doc.getDouble("speedKmh") ?: 0.0,
                            resolved = doc.getBoolean("resolved") ?: false,
                            createdAtMillis = doc.getLong("createdAtMillis") ?: 0L
                        )
                    }.getOrNull()
                }
            }

        adminListeners += firestore.collection("whatsapp_config").document("status")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG_PLATFORM_REPO, "whatsapp_config listener error", err)
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    _whatsappConfig.value = WhatsappCoexistenceConfig(
                        metaAppId = snap.getString("metaAppId").orEmpty(),
                        metaConfigId = snap.getString("metaConfigId").orEmpty(),
                        businessPhoneNumber = snap.getString("businessPhoneNumber").orEmpty(),
                        wabaId = snap.getString("wabaId").orEmpty(),
                        phoneNumberId = snap.getString("phoneNumberId").orEmpty(),
                        displayPhoneNumber = snap.getString("displayPhoneNumber").orEmpty(),
                        verifiedName = snap.getString("verifiedName").orEmpty(),
                        coexistenceStatus = snap.getString("coexistenceStatus").orEmpty().ifBlank { "needs_configuration" },
                        platformType = snap.getString("platformType").orEmpty(),
                        isOnBizApp = snap.getBoolean("isOnBizApp") ?: false,
                        codeVerificationStatus = snap.getString("codeVerificationStatus").orEmpty(),
                        qualityRating = snap.getString("qualityRating").orEmpty(),
                        accountReviewStatus = snap.getString("accountReviewStatus").orEmpty(),
                        businessVerificationStatus = snap.getString("businessVerificationStatus").orEmpty(),
                        eligibilityChecked = snap.getBoolean("eligibilityChecked") ?: false,
                        eligibilityPassed = snap.getBoolean("eligibilityPassed") ?: false,
                        eligibilityRegionSupported = snap.getBoolean("eligibilityRegionSupported") ?: true,
                        eligibilityReason = snap.getString("eligibilityReason").orEmpty(),
                        migrationLockEnforced = snap.getBoolean("migrationLockEnforced") ?: true,
                        webhookSubscribed = snap.getBoolean("webhookSubscribed") ?: false,
                        webhookUrl = snap.getString("webhookUrl").orEmpty().ifBlank {
                            "https://europe-west1-elfayomy-8a5b1.cloudfunctions.net/whatsappWebhook"
                        },
                        workerWebhookUrl = snap.getString("workerWebhookUrl").orEmpty().ifBlank {
                            "https://elfayomy-shuttle-auth.chinese-portal.workers.dev/whatsapp/webhook"
                        },
                        lastEmbeddedSignupUrl = snap.getString("lastEmbeddedSignupUrl").orEmpty(),
                        templateName = snap.getString("templateName").orEmpty().ifBlank { "fayoumi_auth_otp" },
                        templateLanguage = snap.getString("templateLanguage").orEmpty().ifBlank { "ar" },
                        templateId = snap.getString("templateId").orEmpty(),
                        templateStatus = snap.getString("templateStatus").orEmpty().ifBlank { "NOT_CREATED" },
                        templateRejectionReason = snap.getString("templateRejectionReason").orEmpty(),
                        historySyncStatus = snap.getString("historySyncStatus").orEmpty().ifBlank { "not_requested" },
                        lastFinishEventType = snap.getString("lastFinishEventType").orEmpty(),
                        lastWebhookAtMillis = snap.getLong("lastWebhookAtMillis") ?: 0L,
                        updatedAtMillis = snap.getLong("updatedAtMillis") ?: 0L
                    )
                }
            }

        adminListeners += firestore.collection("whatsapp_otp_logs")
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .limit(25)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG_PLATFORM_REPO, "whatsapp_otp_logs listener error", err)
                    return@addSnapshotListener
                }
                _whatsappOtpLogs.value = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching {
                        WhatsappOtpLog(
                            id = doc.id,
                            wamid = doc.getString("wamid").orEmpty().ifBlank { doc.id },
                            maskedPhone = doc.getString("maskedPhone").orEmpty(),
                            templateName = doc.getString("templateName").orEmpty(),
                            status = doc.getString("status").orEmpty().ifBlank { "accepted" },
                            errorSummary = doc.getString("errorSummary").orEmpty(),
                            channel = doc.getString("channel").orEmpty().ifBlank { "whatsapp_cloud_api" },
                            verifiedAtMillis = doc.getLong("verifiedAtMillis") ?: 0L,
                            createdAtMillis = doc.getLong("createdAtMillis") ?: 0L,
                            updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
                        )
                    }.getOrNull()
                }
            }

        adminListeners += firestore.collection("whatsapp_webhook_events")
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .limit(25)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG_PLATFORM_REPO, "whatsapp_webhook_events listener error", err)
                    return@addSnapshotListener
                }
                _whatsappWebhookEvents.value = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching {
                        WhatsappWebhookEvent(
                            id = doc.id,
                            wabaId = doc.getString("wabaId").orEmpty(),
                            field = doc.getString("field").orEmpty(),
                            eventType = doc.getString("eventType").orEmpty(),
                            wamid = doc.getString("wamid").orEmpty(),
                            recipientMasked = doc.getString("recipientMasked").orEmpty(),
                            summary = doc.getString("summary").orEmpty(),
                            createdAtMillis = doc.getLong("createdAtMillis") ?: 0L
                        )
                    }.getOrNull()
                }
            }
    }

    fun stopAdminListeners() {
        adminListeners.forEach { runCatching { it.remove() } }
        adminListeners.clear()
    }

    fun stopPublicListeners() {
        publicListeners.forEach { runCatching { it.remove() } }
        publicListeners.clear()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun consumeWhatsappSignupLaunchUrl() {
        _whatsappSignupLaunchUrl.value = null
    }

    suspend fun saveWhatsappPublicSetup(
        metaAppId: String,
        metaConfigId: String,
        businessPhoneNumber: String,
        wabaId: String,
        phoneNumberId: String,
        templateName: String,
        templateLanguage: String
    ): Result<Unit> = withWhatsappAction("تم حفظ إعدادات Meta العامة بأمان.") {
        functions.getHttpsCallable("saveWhatsappPublicSetup").call(
            mapOf(
                "metaAppId" to metaAppId.trim(),
                "metaConfigId" to metaConfigId.trim(),
                "businessPhoneNumber" to businessPhoneNumber.trim(),
                "wabaId" to wabaId.trim(),
                "phoneNumberId" to phoneNumberId.trim(),
                "templateName" to templateName.trim(),
                "templateLanguage" to templateLanguage.trim()
            )
        ).await()
    }

    suspend fun checkWhatsappCoexistenceEligibility(
        businessPhoneNumber: String,
        wabaId: String,
        phoneNumberId: String
    ): Result<Unit> = withWhatsappAction("تم تحديث فحص أهلية Coexistence.") {
        val result = functions.getHttpsCallable("checkWhatsappCoexistenceEligibility").call(
            mapOf(
                "businessPhoneNumber" to businessPhoneNumber.trim(),
                "wabaId" to wabaId.trim(),
                "phoneNumberId" to phoneNumberId.trim()
            )
        ).await()
        @Suppress("UNCHECKED_CAST")
        val data = result.getData() as? Map<String, Any?>
        val status = data?.get("coexistenceStatus") as? String ?: ""
        if (status == "coexistence_active") {
            _statusMessage.value = "الرقم مؤهل ومتصل بوضع WhatsApp Coexistence بنجاح."
        } else if (status == "migration_blocked_safety") {
            _statusMessage.value = "قفل الأمان مفعّل: لم يتأكد وضع Coexistence، تم منع أي نقل للرقم."
        } else if (status == "eligible_for_onboarding") {
            _statusMessage.value = "الفحص المبدئي سليم؛ يمكنك بدء Meta Embedded Signup الآن."
        }
    }

    suspend fun launchWhatsappEmbeddedSignup(): Result<Unit> = withWhatsappAction(null) {
        val result = functions.getHttpsCallable("createWhatsappSignupSession").call(emptyMap<String, Any>()).await()
        @Suppress("UNCHECKED_CAST")
        val data = result.getData() as? Map<String, Any?>
        val url = (data?.get("signupUrl") as? String).orEmpty()
        require(url.startsWith("https://")) { "لم يُرجع الخادم رابط Embedded Signup صالح." }
        _whatsappSignupLaunchUrl.value = url
        _statusMessage.value = "تم فتح بوابة Meta Embedded Signup (Coexistence) في المتصفح الآمن."
    }

    suspend fun createWhatsappAuthOtpTemplate(
        templateName: String,
        languageCode: String
    ): Result<Unit> = withWhatsappAction("تم إرسال قالب OTP للاعتماد من Meta.") {
        val result = functions.getHttpsCallable("createWhatsappAuthOtpTemplate").call(
            mapOf(
                "templateName" to templateName.trim(),
                "languageCode" to languageCode.trim()
            )
        ).await()
        @Suppress("UNCHECKED_CAST")
        val msg = (result.getData() as? Map<String, Any?>)?.get("message") as? String
        if (!msg.isNullOrBlank()) _statusMessage.value = msg
    }

    suspend fun syncWhatsappTemplateStatus(): Result<Unit> = withWhatsappAction("تم تحديث حالة القالب من Meta.") {
        val result = functions.getHttpsCallable("syncWhatsappTemplateStatus").call(emptyMap<String, Any>()).await()
        @Suppress("UNCHECKED_CAST")
        val msg = (result.getData() as? Map<String, Any?>)?.get("message") as? String
        if (!msg.isNullOrBlank()) _statusMessage.value = msg
    }

    suspend fun sendWhatsappTestOtp(phoneNumber: String): Result<Unit> =
        withWhatsappAction("تم إرسال رسالة OTP التجريبية عبر WhatsApp Cloud API.") {
            val result = functions.getHttpsCallable("sendWhatsappTestOtp").call(
                mapOf("phoneE164" to phoneNumber.trim())
            ).await()
            @Suppress("UNCHECKED_CAST")
            val msg = (result.getData() as? Map<String, Any?>)?.get("message") as? String
            if (!msg.isNullOrBlank()) _statusMessage.value = msg
        }

    private suspend inline fun withWhatsappAction(
        defaultSuccessMsg: String?,
        crossinline block: suspend () -> Unit
    ): Result<Unit> = runCatching {
        _whatsappActionLoading.value = true
        try {
            block()
            if (!defaultSuccessMsg.isNullOrBlank() && _statusMessage.value == null) {
                _statusMessage.value = defaultSuccessMsg
            }
        } finally {
            _whatsappActionLoading.value = false
        }
    }.onFailure { err ->
        _statusMessage.value = err.localizedMessage ?: "تعذر تنفيذ طلب WhatsApp Cloud API."
    }

    suspend fun saveGeoBoundary(config: GeoBoundaryConfig): Result<Unit> = runCatching {
        require(config.points.size >= 3) { "يجب أن يحتوي النطاق على 3 نقاط على الأقل." }
        val now = System.currentTimeMillis()
        val payload = hashMapOf(
            "companyId" to config.companyId,
            "zoneName" to config.zoneName.trim().ifBlank { "نطاق دريم لاند التشغيلي" },
            "points" to config.points.map { mapOf("lat" to it.latitude, "lng" to it.longitude) },
            "restrictedZones" to config.restrictedZones.map { zone ->
                mapOf(
                    "id" to zone.id,
                    "name" to zone.name,
                    "isRestricted" to zone.isRestricted,
                    "isVerifiedSurveyPolygon" to zone.isVerifiedSurveyPolygon,
                    "points" to zone.points.map { mapOf("lat" to it.latitude, "lng" to it.longitude) }
                )
            },
            "maxSpeedKmh" to config.maxSpeedKmh.coerceIn(10.0, 160.0),
            "showOnMap" to config.showOnMap,
            "outOfZonePolicy" to config.outOfZonePolicy,
            "isVerifiedSurveyPolygon" to config.isVerifiedSurveyPolygon,
            "updatedAtMillis" to now
        )
        firestore.collection("admin_settings").document("geo_boundary").set(payload).await()
        val updated = config.copy(updatedAtMillis = now)
        GeographicService.updateActiveConfig(updated)
        _geoBoundary.value = updated
        _statusMessage.value = "تم حفظ الحدود الجغرافية وتحديث التحقق الفوري."
    }.onFailure { err ->
        _statusMessage.value = "تعذر حفظ الحدود: ${err.localizedMessage ?: "تحقق من صلاحية الإدارة."}"
    }

    suspend fun saveDispatchSettings(settings: DispatchSettings): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val payload = hashMapOf(
            "companyId" to settings.companyId,
            "mode" to if (settings.mode == "manual") "manual" else "auto",
            "maxSearchRadiusKm" to settings.maxSearchRadiusKm.coerceIn(0.5, 50.0),
            "driverResponseTimeoutSec" to settings.driverResponseTimeoutSec.coerceIn(15, 180),
            "updatedAtMillis" to now
        )
        firestore.collection("admin_settings").document("dispatch_settings").set(payload).await()
        _dispatchSettings.value = settings.copy(updatedAtMillis = now)
        _statusMessage.value = "تم حفظ إعدادات التوزيع بنجاح."
    }.onFailure { err ->
        _statusMessage.value = "تعذر حفظ إعدادات التوزيع: ${err.localizedMessage ?: "خطأ غير متوقع"}"
    }

    suspend fun saveFinancialConfigAndVersion(config: FinancialConfig, note: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val nextVersion = (_financialConfig.value.pricingVersion).coerceAtLeast(1) + 1
        val payload = hashMapOf(
            "companyId" to config.companyId,
            "pricingVersion" to nextVersion,
            "commissionPercent" to config.commissionPercent.coerceIn(0.0, 60.0),
            "baseFareEgp" to config.baseFareEgp.coerceAtLeast(0.0),
            "perKmRateEgp" to config.perKmRateEgp.coerceAtLeast(0.0),
            "perMinuteRateEgp" to config.perMinuteRateEgp.coerceAtLeast(0.0),
            "minimumFareEgp" to config.minimumFareEgp.coerceAtLeast(0.0),
            "fixedServiceFeeEgp" to config.fixedServiceFeeEgp.coerceAtLeast(0.0),
            "updatedAtMillis" to now
        )
        val versionDoc = hashMapOf(
            "companyId" to config.companyId,
            "versionNumber" to nextVersion,
            "baseFareEgp" to config.baseFareEgp.coerceAtLeast(0.0),
            "perKmRateEgp" to config.perKmRateEgp.coerceAtLeast(0.0),
            "perMinuteRateEgp" to config.perMinuteRateEgp.coerceAtLeast(0.0),
            "minimumFareEgp" to config.minimumFareEgp.coerceAtLeast(0.0),
            "commissionPercent" to config.commissionPercent.coerceIn(0.0, 60.0),
            "note" to note.trim().ifBlank { "تحديث تسعير الإصدار v$nextVersion" },
            "createdBy" to (auth.currentUser?.uid ?: "admin"),
            "createdAtMillis" to now
        )
        firestore.collection("admin_settings").document("financial_config").set(payload).await()
        firestore.collection("pricing_versions").add(versionDoc).await()
        _financialConfig.value = config.copy(pricingVersion = nextVersion, updatedAtMillis = now)
        _statusMessage.value = "تم حفظ القواعد المالية وإنشاء إصدار التسعير v$nextVersion."
    }.onFailure { err ->
        _statusMessage.value = "تعذر حفظ الإعدادات المالية: ${err.localizedMessage ?: "خطأ غير متوقع"}"
    }

    suspend fun savePromotion(promo: PromotionRule): Result<Unit> = runCatching {
        val code = promo.code.trim().uppercase()
        require(code.length >= 3) { "أدخل كود عرض مكون من 3 أحرف على الأقل." }
        require(promo.value > 0.0) { "قيمة الخصم أو المكافأة يجب أن تكون أكبر من صفر." }
        val now = System.currentTimeMillis()
        val payload = hashMapOf(
            "companyId" to promo.companyId,
            "code" to code,
            "title" to promo.title.trim().ifBlank { code },
            "targetType" to if (promo.targetType == "driver") "driver" else "customer",
            "discountType" to promo.discountType,
            "value" to promo.value,
            "minTripsRequired" to promo.minTripsRequired.coerceAtLeast(0),
            "maxUses" to promo.maxUses.coerceAtLeast(1),
            "usedCount" to promo.usedCount.coerceAtLeast(0),
            "active" to promo.active,
            "startAtMillis" to (promo.startAtMillis.takeIf { it > 0L } ?: now),
            "expiresAtMillis" to promo.expiresAtMillis,
            "createdAtMillis" to (promo.createdAtMillis.takeIf { it > 0L } ?: now)
        )
        if (promo.id.isBlank()) {
            firestore.collection("promotions").add(payload).await()
        } else {
            firestore.collection("promotions").document(promo.id).set(payload).await()
        }
        _statusMessage.value = "تم حفظ العرض ($code)."
    }.onFailure { err ->
        _statusMessage.value = "تعذر حفظ العرض: ${err.localizedMessage ?: "خطأ غير متوقع"}"
    }

    suspend fun togglePromotion(promoId: String, active: Boolean): Result<Unit> = runCatching {
        firestore.collection("promotions").document(promoId).update("active", active).await()
    }

    suspend fun deletePromotion(promoId: String): Result<Unit> = runCatching {
        firestore.collection("promotions").document(promoId).delete().await()
        _statusMessage.value = "تم حذف العرض."
    }

    suspend fun saveBrandingConfig(config: CompanyBrandingConfig): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val payload = hashMapOf(
            "companyId" to config.companyId,
            "companyName" to config.companyName.trim().ifBlank { "الفيومي ترانسبورت" },
            "supportPhone" to config.supportPhone.trim(),
            "whatsappSupportNumber" to config.whatsappSupportNumber.trim(),
            "emergencyPhone" to config.emergencyPhone.trim(),
            "websiteUrl" to config.websiteUrl.trim(),
            "facebookUrl" to config.facebookUrl.trim(),
            "instagramUrl" to config.instagramUrl.trim(),
            "qrBookingUrl" to config.qrBookingUrl.trim(),
            "updatedAtMillis" to now
        )
        firestore.collection("company_branding").document("default").set(payload).await()
        _brandingConfig.value = config.copy(updatedAtMillis = now)
        _statusMessage.value = "تم حفظ بيانات الهوية والتواصل."
    }.onFailure { err ->
        _statusMessage.value = "تعذر حفظ بيانات الهوية: ${err.localizedMessage ?: "خطأ غير متوقع"}"
    }

    suspend fun registerGpsDevice(device: GpsDeviceRecord): Result<Unit> = runCatching {
        val cleanId = device.deviceId.trim()
        require(cleanId.length >= 4) { "أدخل معرّف الجهاز / IMEI الصحيح." }
        require(device.vehicleCode.isNotBlank()) { "أدخل رقم أو كود السيارة." }
        val payload = hashMapOf(
            "companyId" to device.companyId,
            "deviceId" to cleanId,
            "providerName" to device.providerName.trim().ifBlank { "generic_webhook" },
            "simNumber" to device.simNumber.trim(),
            "vehicleCode" to device.vehicleCode.trim(),
            "driverId" to device.driverId.trim(),
            "driverName" to device.driverName.trim(),
            "latitude" to device.latitude,
            "longitude" to device.longitude,
            "speedKmh" to device.speedKmh,
            "heading" to device.heading.toDouble(),
            "ignitionOn" to device.ignitionOn,
            "lastHeartbeatAtMillis" to device.lastHeartbeatAtMillis,
            "connectivityStatus" to device.connectivityStatus.ifBlank { "awaiting_hardware" }
        )
        firestore.collection("gps_devices").document(cleanId).set(payload).await()
        _statusMessage.value = "تم تسجيل جهاز التتبع ($cleanId) للسيارة ${device.vehicleCode}."
    }.onFailure { err ->
        _statusMessage.value = "تعذر تسجيل الجهاز: ${err.localizedMessage ?: "خطأ غير متوقع"}"
    }

    suspend fun resolveGpsAlert(alertId: String): Result<Unit> = runCatching {
        firestore.collection("gps_alerts").document(alertId).update("resolved", true).await()
        _statusMessage.value = "تم إغلاق التنبيه."
    }

    suspend fun recordDeduplicatedGpsAlert(alert: GpsAlertEvent): Result<Boolean> = runCatching {
        val key = alert.dedupKey.ifBlank {
            GeographicService.buildIncidentDedupKey(alert.deviceId, alert.alertType)
        }
        val existing = firestore.collection("gps_alerts")
            .whereEqualTo("dedupKey", key)
            .limit(1)
            .get()
            .await()
        if (!existing.isEmpty) {
            return@runCatching false
        }
        val payload = hashMapOf(
            "companyId" to alert.companyId,
            "dedupKey" to key,
            "deviceId" to alert.deviceId,
            "vehicleCode" to alert.vehicleCode,
            "alertType" to alert.alertType,
            "message" to alert.message,
            "latitude" to alert.latitude,
            "longitude" to alert.longitude,
            "speedKmh" to alert.speedKmh,
            "resolved" to false,
            "createdAtMillis" to System.currentTimeMillis()
        )
        firestore.collection("gps_alerts").add(payload).await()
        true
    }

    @Suppress("UNCHECKED_CAST")
    private fun mapGeoBoundary(data: Map<String, Any>): GeoBoundaryConfig {
        val rawPoints = data["points"] as? List<Map<String, Any>> ?: emptyList()
        val parsedPoints = rawPoints.mapNotNull { item ->
            val lat = (item["lat"] as? Number)?.toDouble() ?: (item["latitude"] as? Number)?.toDouble()
            val lng = (item["lng"] as? Number)?.toDouble() ?: (item["longitude"] as? Number)?.toDouble()
            if (lat != null && lng != null && lat.isFinite() && lng.isFinite()) GeoPoint(lat, lng) else null
        }.takeIf { it.size >= 3 } ?: GeographicService.defaultConfigurablePolygon

        val rawRestricted = data["restrictedZones"] as? List<Map<String, Any>> ?: emptyList()
        val restricted = rawRestricted.mapNotNull { zoneMap ->
            val zPts = (zoneMap["points"] as? List<Map<String, Any>>).orEmpty().mapNotNull { item ->
                val lat = (item["lat"] as? Number)?.toDouble() ?: (item["latitude"] as? Number)?.toDouble()
                val lng = (item["lng"] as? Number)?.toDouble() ?: (item["longitude"] as? Number)?.toDouble()
                if (lat != null && lng != null && lat.isFinite() && lng.isFinite()) GeoPoint(lat, lng) else null
            }
            if (zPts.size < 3) null else GeoZonePolygon(
                id = zoneMap["id"] as? String ?: "restricted_${zPts.hashCode()}",
                name = zoneMap["name"] as? String ?: "منطقة محظورة",
                points = zPts,
                isRestricted = zoneMap["isRestricted"] as? Boolean ?: true,
                isVerifiedSurveyPolygon = zoneMap["isVerifiedSurveyPolygon"] as? Boolean ?: false
            )
        }

        return GeoBoundaryConfig(
            companyId = data["companyId"] as? String ?: "elfayomy_dreamland",
            zoneName = data["zoneName"] as? String ?: "نطاق دريم لاند التشغيلي",
            points = parsedPoints,
            restrictedZones = restricted,
            maxSpeedKmh = (data["maxSpeedKmh"] as? Number)?.toDouble() ?: 60.0,
            showOnMap = data["showOnMap"] as? Boolean ?: false,
            outOfZonePolicy = data["outOfZonePolicy"] as? String ?: "warn_and_block",
            isVerifiedSurveyPolygon = data["isVerifiedSurveyPolygon"] as? Boolean ?: false,
            updatedAtMillis = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L
        )
    }
}

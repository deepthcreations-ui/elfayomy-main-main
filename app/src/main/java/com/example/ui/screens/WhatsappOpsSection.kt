package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkChatRead
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Webhook
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.WhatsappCoexistenceConfig
import com.example.data.model.WhatsappOtpLog
import com.example.data.model.WhatsappWebhookEvent
import com.example.ui.components.ShuttleCard
import com.example.ui.components.ShuttlePrimaryButton
import com.example.ui.components.ShuttleSecondaryButton
import com.example.ui.theme.ShuttleTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun WhatsappOpsSection(
    config: WhatsappCoexistenceConfig,
    otpLogs: List<WhatsappOtpLog>,
    webhookEvents: List<WhatsappWebhookEvent>,
    isLoading: Boolean,
    onSaveSetup: (
        metaAppId: String,
        metaConfigId: String,
        businessPhoneNumber: String,
        wabaId: String,
        phoneNumberId: String,
        templateName: String,
        templateLanguage: String
    ) -> Unit,
    onCheckEligibility: (
        businessPhoneNumber: String,
        wabaId: String,
        phoneNumberId: String
    ) -> Unit,
    onLaunchEmbeddedSignup: () -> Unit,
    onCreateOtpTemplate: (templateName: String, languageCode: String) -> Unit,
    onSyncTemplateStatus: () -> Unit,
    onSendTestOtp: (phoneNumber: String) -> Unit
) {
    val colors = ShuttleTheme.colors

    var metaAppId by remember(config.metaAppId) { mutableStateOf(config.metaAppId) }
    var metaConfigId by remember(config.metaConfigId) { mutableStateOf(config.metaConfigId) }
    var businessPhoneNumber by remember(config.businessPhoneNumber) { mutableStateOf(config.businessPhoneNumber) }
    var wabaId by remember(config.wabaId) { mutableStateOf(config.wabaId) }
    var phoneNumberId by remember(config.phoneNumberId) { mutableStateOf(config.phoneNumberId) }
    var templateName by remember(config.templateName) { mutableStateOf(config.templateName.ifBlank { "fayoumi_auth_otp" }) }
    var templateLanguage by remember(config.templateLanguage) { mutableStateOf(config.templateLanguage.ifBlank { "ar" }) }
    var testPhone by remember { mutableStateOf("") }

    LaunchedEffect(config.updatedAtMillis) {
        if (config.metaAppId.isNotBlank() && metaAppId.isBlank()) metaAppId = config.metaAppId
        if (config.metaConfigId.isNotBlank() && metaConfigId.isBlank()) metaConfigId = config.metaConfigId
        if (config.businessPhoneNumber.isNotBlank() && businessPhoneNumber.isBlank()) businessPhoneNumber = config.businessPhoneNumber
        if (config.wabaId.isNotBlank() && wabaId.isBlank()) wabaId = config.wabaId
        if (config.phoneNumberId.isNotBlank() && phoneNumberId.isBlank()) phoneNumberId = config.phoneNumberId
    }

    val statusBadge = when (config.coexistenceStatus) {
        "coexistence_active" -> Triple("متصل • وضع Coexistence نشط", colors.successAccent, colors.successSoft)
        "eligible_for_onboarding" -> Triple("مؤهل لبدء Embedded Signup", colors.accentBlue, colors.blueTint)
        "migration_blocked_safety" -> Triple("متوقف بقفل الحماية (منع فصل الرقم)", colors.errorAccent, colors.errorSoft)
        "onboarding_started" -> Triple("جلسة ربط Meta قيد الإكمال", colors.warningAccent, colors.warningSoft)
        else -> Triple("يحتاج استكمال إعدادات Meta", colors.textSecondary, colors.subtleSurface)
    }

    val templateBadge = when (config.templateStatus.uppercase()) {
        "APPROVED" -> Triple("معتمد من Meta", colors.successAccent, colors.successSoft)
        "PENDING", "IN_APPEAL" -> Triple("قيد المراجعة", colors.warningAccent, colors.warningSoft)
        "REJECTED", "DISABLED", "PAUSED" -> Triple("مرفوض / يحتاج مراجعة", colors.errorAccent, colors.errorSoft)
        else -> Triple("لم يُنشأ بعد", colors.textSecondary, colors.subtleSurface)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Strict Non-Migration Safety Banner
        ShuttleCard(
            containerColor = colors.blueTintSoft,
            borderColor = colors.blueBorder,
            cornerRadius = 18.dp,
            padding = 14.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "حماية رقم WhatsApp Business (Coexistence Only)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.headingInk
                    )
                }
                Text(
                    text = "النظام مصمم بوضع التعايش المشترك (whatsapp_business_app_onboarding • v3) وقفل منع النقل مفعّل دائماً: لن يُفصل الرقم عن تطبيق WhatsApp Business على الموبايل، ولا يُستدعى مسار التسجيل أو الهجرة التقليدي إلا بعد التأكد التام من Coexistence.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(shape = RoundedCornerShape(10.dp), color = statusBadge.third) {
                        Text(
                            text = statusBadge.first,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusBadge.second,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    if (config.isOnBizApp) {
                        Surface(shape = RoundedCornerShape(10.dp), color = colors.successSoft) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = colors.successAccent, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "نشط على تطبيق الموبايل",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.successAccent
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Meta App / Config / Phone Number ID & Eligibility Check
        ShuttleCard(
            containerColor = colors.cardSurface,
            borderColor = colors.borderLight,
            cornerRadius = 18.dp,
            padding = 14.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Security, contentDescription = null, tint = colors.accentBlue)
                    Text(
                        text = "1. بيانات Meta Embedded Signup وربط الرقم",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                }

                OutlinedTextField(
                    value = metaAppId,
                    onValueChange = { metaAppId = it.trim() },
                    label = { Text("Meta App ID") },
                    placeholder = { Text("مثال: 123456789012345") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("wa_meta_app_id_input")
                )

                OutlinedTextField(
                    value = metaConfigId,
                    onValueChange = { metaConfigId = it.trim() },
                    label = { Text("Embedded Signup Config ID (whatsapp_business_app_onboarding)") },
                    placeholder = { Text("معرّف Config الخاص بالربط السريع") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("wa_meta_config_id_input")
                )

                OutlinedTextField(
                    value = businessPhoneNumber,
                    onValueChange = { businessPhoneNumber = it },
                    label = { Text("رقم WhatsApp Business الحالي (+20...)") },
                    placeholder = { Text("+2010XXXXXXXX") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth().testTag("wa_business_phone_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = wabaId,
                        onValueChange = { wabaId = it.trim() },
                        label = { Text("WABA ID") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("wa_waba_id_input")
                    )
                    OutlinedTextField(
                        value = phoneNumberId,
                        onValueChange = { phoneNumberId = it.trim() },
                        label = { Text("Phone Number ID") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("wa_phone_id_input")
                    )
                }

                if (config.displayPhoneNumber.isNotBlank() || config.verifiedName.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.subtleSurface,
                        border = BorderStroke(1.dp, colors.borderLight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Text(
                                text = "الحالة المستلمة من Graph API:",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.headingInk
                            )
                            Text(
                                text = "الاسم الموثق: ${config.verifiedName.ifBlank { "—" }} • الرقم: ${config.displayPhoneNumber.ifBlank { "—" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "المنصة: ${config.platformType.ifBlank { "CLOUD_API" }} • الجودة: ${config.qualityRating.ifBlank { "—" }} • التوثيق: ${config.businessVerificationStatus.ifBlank { "—" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                if (config.eligibilityChecked && config.eligibilityReason.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (config.eligibilityPassed) colors.successSoft else colors.errorSoft,
                        border = BorderStroke(
                            1.dp,
                            (if (config.eligibilityPassed) colors.successAccent else colors.errorAccent).copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Icon(
                                imageVector = if (config.eligibilityPassed) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = if (config.eligibilityPassed) colors.successAccent else colors.errorAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = config.eligibilityReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (config.eligibilityPassed) colors.successAccent else colors.errorAccent
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ShuttleSecondaryButton(
                        text = "حفظ الإعدادات",
                        onClick = {
                            onSaveSetup(
                                metaAppId,
                                metaConfigId,
                                businessPhoneNumber,
                                wabaId,
                                phoneNumberId,
                                templateName,
                                templateLanguage
                            )
                        },
                        enabled = !isLoading,
                        modifier = Modifier.weight(1f),
                        testTag = "wa_save_setup_button"
                    )
                    ShuttlePrimaryButton(
                        text = "فحص أهلية Coexistence",
                        onClick = {
                            onCheckEligibility(businessPhoneNumber, wabaId, phoneNumberId)
                        },
                        isLoading = isLoading,
                        enabled = !isLoading,
                        modifier = Modifier.weight(1.2f),
                        testTag = "wa_check_eligibility_button"
                    )
                }

                ShuttlePrimaryButton(
                    text = "بدء الربط عبر Meta Embedded Signup",
                    onClick = onLaunchEmbeddedSignup,
                    isLoading = isLoading,
                    enabled = !isLoading && metaAppId.isNotBlank() && metaConfigId.isNotBlank(),
                    leadingIcon = Icons.Outlined.Link,
                    testTag = "wa_launch_embedded_signup_button"
                )
            }
        }

        // 3. Authentication OTP Template Card
        ShuttleCard(
            containerColor = colors.cardSurface,
            borderColor = colors.borderLight,
            cornerRadius = 18.dp,
            padding = 14.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, tint = colors.accentBlue)
                        Text(
                            text = "2. قالب Authentication OTP",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.headingInk
                        )
                    }
                    Surface(shape = RoundedCornerShape(10.dp), color = templateBadge.third) {
                        Text(
                            text = templateBadge.first,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = templateBadge.second,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = templateName,
                        onValueChange = { templateName = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' } },
                        label = { Text("اسم القالب") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.5f).testTag("wa_template_name_input")
                    )
                    OutlinedTextField(
                        value = templateLanguage,
                        onValueChange = { templateLanguage = it.trim() },
                        label = { Text("اللغة") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.7f).testTag("wa_template_lang_input")
                    )
                }

                if (config.templateRejectionReason.isNotBlank()) {
                    Text(
                        text = "ملاحظة Meta: ${config.templateRejectionReason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.errorAccent
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ShuttlePrimaryButton(
                        text = "إنشاء واعتماد القالب",
                        onClick = { onCreateOtpTemplate(templateName, templateLanguage) },
                        isLoading = isLoading,
                        enabled = !isLoading && wabaId.isNotBlank(),
                        modifier = Modifier.weight(1.2f),
                        testTag = "wa_create_template_button"
                    )
                    ShuttleSecondaryButton(
                        text = "تحديث الحالة",
                        onClick = onSyncTemplateStatus,
                        enabled = !isLoading && wabaId.isNotBlank(),
                        leadingIcon = Icons.Outlined.Refresh,
                        modifier = Modifier.weight(0.9f),
                        testTag = "wa_sync_template_button"
                    )
                }

                HorizontalDivider(color = colors.divider)

                Text(
                    text = "اختبار إرسال OTP حي",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.headingInk
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = testPhone,
                        onValueChange = { testPhone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                        label = { Text("رقم الموبايل (+20 / 01...)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1.4f).testTag("wa_test_otp_phone_input")
                    )
                    ShuttlePrimaryButton(
                        text = "إرسال",
                        onClick = { onSendTestOtp(testPhone) },
                        enabled = !isLoading && testPhone.isNotBlank(),
                        leadingIcon = Icons.Outlined.Send,
                        modifier = Modifier.weight(0.9f),
                        testTag = "wa_send_test_otp_button"
                    )
                }
            }
        }

        // 4. Webhooks & Live Telemetry Logs
        ShuttleCard(
            containerColor = colors.cardSurface,
            borderColor = colors.borderLight,
            cornerRadius = 18.dp,
            padding = 14.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Webhook, contentDescription = null, tint = colors.accentBlue)
                    Text(
                        text = "3. روابط Webhooks وسجلات التسليم الحية",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                }
                Text(
                    text = "Cloud Functions Webhook:\n${config.webhookUrl}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Text(
                    text = "Cloudflare Worker Proxy:\n${config.workerWebhookUrl}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.blueTintSoft,
                    border = BorderStroke(1.dp, colors.blueBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(16.dp))
                        Text(
                            text = "أسرار الخادم (META_APP_SECRET، META_VERIFY_TOKEN، WHATSAPP_SYSTEM_USER_TOKEN) محفوظة في خادم Cloud Functions / Secrets ولا تدخل في ملفات التطبيق.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.headingInk
                        )
                    }
                }

                if (otpLogs.isNotEmpty()) {
                    HorizontalDivider(color = colors.divider)
                    Text(
                        text = "آخر رسائل OTP (${otpLogs.size})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                    otpLogs.take(8).forEach { log ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.subtleSurface,
                            border = BorderStroke(1.dp, colors.borderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${log.maskedPhone.ifBlank { "رقم مخفي" }} • ${log.templateName}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.headingInk
                                    )
                                    Text(
                                        text = log.errorSummary.ifBlank { formatWaTimestamp(log.createdAtMillis) },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (log.errorSummary.isNotBlank()) colors.errorAccent else colors.textSecondary
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when (log.status.lowercase()) {
                                        "delivered", "read", "verified" -> colors.successSoft
                                        "failed" -> colors.errorSoft
                                        else -> colors.blueTint
                                    }
                                ) {
                                    Text(
                                        text = log.status,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = when (log.status.lowercase()) {
                                            "delivered", "read", "verified" -> colors.successAccent
                                            "failed" -> colors.errorAccent
                                            else -> colors.accentBlue
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (webhookEvents.isNotEmpty()) {
                    HorizontalDivider(color = colors.divider)
                    Text(
                        text = "أحداث Webhook الأخيرة (${webhookEvents.size})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                    webhookEvents.take(8).forEach { ev ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (ev.eventType.contains("fail", true)) Icons.Outlined.WarningAmber else Icons.Outlined.MarkChatRead,
                                contentDescription = null,
                                tint = if (ev.eventType.contains("fail", true)) colors.errorAccent else colors.accentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${ev.field.ifBlank { ev.eventType }} • ${ev.summary.ifBlank { ev.recipientMasked }}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = formatWaTimestamp(ev.createdAtMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatWaTimestamp(ms: Long): String {
    if (ms <= 0L) return "—"
    return runCatching {
        SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("ar-EG")).apply {
            timeZone = TimeZone.getTimeZone("Africa/Cairo")
        }.format(Date(ms))
    }.getOrDefault("—")
}

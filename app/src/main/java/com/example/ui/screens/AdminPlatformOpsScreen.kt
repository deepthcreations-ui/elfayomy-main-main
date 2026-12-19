package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BrandingWatermark
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.location.GeoBoundaryConfig
import com.example.data.model.CompanyBrandingConfig
import com.example.data.model.DispatchSettings
import com.example.data.model.FinancialConfig
import com.example.data.model.GpsAlertEvent
import com.example.data.model.GpsDeviceRecord
import com.example.data.model.PricingRuleVersion
import com.example.data.model.PromotionRule
import com.example.data.model.RideBooking
import com.example.data.model.WhatsappCoexistenceConfig
import com.example.data.model.WhatsappOtpLog
import com.example.data.model.WhatsappWebhookEvent
import com.example.ui.components.ShuttleTopBar
import com.example.ui.theme.ShuttleTheme

private enum class OpsSection(val label: String, val icon: ImageVector, val testTag: String) {
    BOUNDARY("الحدود", Icons.Outlined.Map, "ops_tab_boundary"),
    DISPATCH_GPS("التوزيع وGPS", Icons.Outlined.GpsFixed, "ops_tab_dispatch_gps"),
    FINANCE("المالية", Icons.Outlined.AccountBalanceWallet, "ops_tab_finance"),
    PROMOS("العروض", Icons.Outlined.LocalOffer, "ops_tab_promos"),
    BRANDING("الهوية", Icons.Outlined.BrandingWatermark, "ops_tab_branding"),
    WHATSAPP("واتساب للأعمال", Icons.Outlined.Chat, "ops_tab_whatsapp")
}

data class AdminPlatformOpsState(
    val geoBoundary: GeoBoundaryConfig = GeoBoundaryConfig(),
    val dispatchSettings: DispatchSettings = DispatchSettings(),
    val financialConfig: FinancialConfig = FinancialConfig(),
    val pricingVersions: List<PricingRuleVersion> = emptyList(),
    val promotions: List<PromotionRule> = emptyList(),
    val brandingConfig: CompanyBrandingConfig = CompanyBrandingConfig(),
    val gpsDevices: List<GpsDeviceRecord> = emptyList(),
    val gpsAlerts: List<GpsAlertEvent> = emptyList(),
    val whatsappConfig: WhatsappCoexistenceConfig = WhatsappCoexistenceConfig(),
    val whatsappOtpLogs: List<WhatsappOtpLog> = emptyList(),
    val whatsappWebhookEvents: List<WhatsappWebhookEvent> = emptyList(),
    val whatsappActionLoading: Boolean = false,
    val statusMessage: String? = null
)

data class AdminPlatformOpsCallbacks(
    val onSaveGeoBoundary: (GeoBoundaryConfig) -> Unit = {},
    val onSaveDispatchSettings: (DispatchSettings) -> Unit = {},
    val onSaveFinancialConfig: (FinancialConfig, String) -> Unit = { _, _ -> },
    val onSavePromotion: (PromotionRule) -> Unit = {},
    val onTogglePromotion: (String, Boolean) -> Unit = { _, _ -> },
    val onDeletePromotion: (String) -> Unit = {},
    val onSaveBrandingConfig: (CompanyBrandingConfig) -> Unit = {},
    val onRegisterGpsDevice: (GpsDeviceRecord) -> Unit = {},
    val onResolveGpsAlert: (String) -> Unit = {},
    val onSaveWhatsappSetup: (String, String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _ -> },
    val onCheckWhatsappEligibility: (String, String, String) -> Unit = { _, _, _ -> },
    val onLaunchWhatsappEmbeddedSignup: () -> Unit = {},
    val onCreateWhatsappOtpTemplate: (String, String) -> Unit = { _, _ -> },
    val onSyncWhatsappTemplateStatus: () -> Unit = {},
    val onSendWhatsappTestOtp: (String) -> Unit = {},
    val onDismissStatus: () -> Unit = {}
)

@Composable
fun AdminPlatformOpsScreen(
    state: AdminPlatformOpsState,
    completedRides: List<RideBooking>,
    callbacks: AdminPlatformOpsCallbacks,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var activeSection by remember { mutableStateOf(OpsSection.BOUNDARY) }
    val colors = ShuttleTheme.colors

    Scaffold(
        containerColor = colors.appBackground,
        topBar = {
            ShuttleTopBar(
                title = "مركز العمليات والإعدادات",
                subtitle = "إدارة النطاق الجغرافي، التوزيع، GPS، المالية، والعروض",
                onBackClick = onBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            state.statusMessage?.let { message ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.blueTint,
                    border = BorderStroke(1.dp, colors.accentBlue.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = colors.headingInk,
                            modifier = Modifier.weight(1f)
                        )
                        androidx.compose.material3.TextButton(
                            onClick = callbacks.onDismissStatus,
                            modifier = Modifier.testTag("ops_dismiss_status_button")
                        ) {
                            Text("حسناً", color = colors.accentBlue)
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                OpsSection.entries.forEach { section ->
                    val selected = section == activeSection
                    FilterChip(
                        selected = selected,
                        onClick = { activeSection = section },
                        label = {
                            Text(
                                text = section.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = section.icon,
                                contentDescription = section.label,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.blueTint,
                            selectedLabelColor = colors.accentBlue,
                            selectedLeadingIconColor = colors.accentBlue
                        ),
                        modifier = Modifier.testTag(section.testTag)
                    )
                }
            }

            AnimatedContent(
                targetState = activeSection,
                label = "ops_section_content",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { section ->
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        when (section) {
                            OpsSection.BOUNDARY -> GeoBoundaryOpsSection(
                                config = state.geoBoundary,
                                onSave = callbacks.onSaveGeoBoundary
                            )
                            OpsSection.DISPATCH_GPS -> DispatchAndGpsOpsSection(
                                dispatchSettings = state.dispatchSettings,
                                devices = state.gpsDevices,
                                alerts = state.gpsAlerts,
                                onSaveDispatch = callbacks.onSaveDispatchSettings,
                                onRegisterDevice = callbacks.onRegisterGpsDevice,
                                onResolveAlert = callbacks.onResolveGpsAlert
                            )
                            OpsSection.FINANCE -> FinanceOpsSection(
                                config = state.financialConfig,
                                versions = state.pricingVersions,
                                completedRides = completedRides,
                                onSave = callbacks.onSaveFinancialConfig
                            )
                            OpsSection.PROMOS -> PromotionsOpsSection(
                                promotions = state.promotions,
                                onSave = callbacks.onSavePromotion,
                                onToggle = callbacks.onTogglePromotion,
                                onDelete = callbacks.onDeletePromotion
                            )
                            OpsSection.BRANDING -> BrandingOpsSection(
                                config = state.brandingConfig,
                                onSave = callbacks.onSaveBrandingConfig
                            )
                            OpsSection.WHATSAPP -> WhatsappOpsSection(
                                config = state.whatsappConfig,
                                otpLogs = state.whatsappOtpLogs,
                                webhookEvents = state.whatsappWebhookEvents,
                                isLoading = state.whatsappActionLoading,
                                onSaveSetup = callbacks.onSaveWhatsappSetup,
                                onCheckEligibility = callbacks.onCheckWhatsappEligibility,
                                onLaunchEmbeddedSignup = callbacks.onLaunchWhatsappEmbeddedSignup,
                                onCreateOtpTemplate = callbacks.onCreateWhatsappOtpTemplate,
                                onSyncTemplateStatus = callbacks.onSyncWhatsappTemplateStatus,
                                onSendTestOtp = callbacks.onSendWhatsappTestOtp
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}

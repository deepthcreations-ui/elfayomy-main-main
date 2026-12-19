package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ResidentProfile
import com.example.ui.components.ShuttleCard
import com.example.ui.components.ShuttleEmergencyButton
import com.example.ui.components.ShuttlePrimaryButton
import com.example.ui.components.ShuttleTextField
import com.example.ui.components.ShuttleTokens
import com.example.ui.components.ShuttleTopBar
import com.example.ui.theme.BrandNavyDeep
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.PrimaryNavyDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme
import com.example.ui.theme.SoftBlue

data class ProtectionTopic(
    val id: String,
    val title: String,
    val summary: String,
    val steps: List<String>,
    val icon: ImageVector
)

val safetyProtectionTopics = listOf(
    ProtectionTopic(
        id = "proactive",
        title = "دعم السلامة الاستباقي",
        summary = "مراقبة مسار الرحلة والتنبيه التلقائي عند التوقف غير المعتاد أو تغيير المسار.",
        steps = listOf(
            "رصد توقف المركبة لفترة غير متوقعة أثناء الرحلة.",
            "تنبيه سريع للتحقق من سلامة الراكب والكابتن.",
            "إمكانية مشاركة مسار الرحلة المباشر مع جهة اتصال الطوارئ."
        ),
        icon = Icons.Outlined.VerifiedUser
    ),
    ProtectionTopic(
        id = "driver_verification",
        title = "التحقق من السائقين",
        summary = "مراجعة كاملة لهوية الكابتن ورخصة القيادة وفحص المركبات قبل الانضمام للفيومي شاتل.",
        steps = listOf(
            "مطابقة بطاقة الهوية القومية ورخصة القيادة السارية.",
            "فحص فني دوري لحالة المركبة ونظافتها ومكيف الهواء.",
            "تحقق من لوحة السيارة واسم الكابتن الظاهرين في التطبيق قبل الركوب."
        ),
        icon = Icons.Outlined.Badge
    ),
    ProtectionTopic(
        id = "privacy",
        title = "حماية خصوصيتك",
        summary = "حماية بياناتك الشخصية وأرقام تواصلك وتخزين تفاصيل رحلاتك بعزل تام لكل مستخدم.",
        steps = listOf(
            "بيانات حسابك ورحلاتك وعناوينك محمية ومقصورة على حسابك فقط.",
            "إخفاء تفاصيل الاتصال الحساسة عند مشاركة حالة الوصول.",
            "إدارة كاملة لجهات اتصال الطوارئ والعناوين من داخل التطبيق."
        ),
        icon = Icons.Outlined.Lock
    ),
    ProtectionTopic(
        id = "stay_safe",
        title = "البقاء آمناً في كل رحلة",
        summary = "إرشادات عملية للتحقق من السيارة وحزام الأمان طوال مسار رحلتك في دريم لاند.",
        steps = listOf(
            "تأكد من مطابقة رقم اللوحة ونوع الشاتل قبل الصعود.",
            "اربط حزام الأمان في المقاعد الأمامية والخلفية.",
            "تواصل مع الدعم مباشرة عند ملاحظة أي سلوك قيادة غير آمن."
        ),
        icon = Icons.Outlined.HealthAndSafety
    ),
    ProtectionTopic(
        id = "accidents",
        title = "الحوادث: خطوات يجب اتخاذها",
        summary = "إجراءات فورية للتصرف بأمان وطلب المساعدة عند وقوع أي حادث مروري لا قدر الله.",
        steps = listOf(
            "انتقل إلى مكان آمن بعيداً عن حركة المرور إن أمكن.",
            "استخدم زر الطوارئ للاتصال بالنجدة أو الإسعاف فوراً.",
            "أرسل بلاغاً عبر قسم الدعم لتسجيل تفاصيل الواقعة ومتابعتها."
        ),
        icon = Icons.Outlined.WarningAmber
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetyCenterScreen(
    profile: ResidentProfile?,
    hasActiveRide: Boolean = false,
    isAudioRecording: Boolean = false,
    recordingSeconds: Long = 0L,
    onToggleAutoAudioRecording: (Boolean) -> Unit = {},
    onToggleManualAudioRecording: () -> Unit = {},
    onBack: () -> Unit,
    onSaveEmergencyContact: (String, String) -> Unit,
    onSubmitSupportTicket: (String, String) -> Unit,
    onOpenTopicDetail: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val colors = ShuttleTheme.colors

    var showWelcome by remember { mutableStateOf(true) }
    var showEmergencyDialog by remember { mutableStateOf(false) }
    var showContactsSheet by remember { mutableStateOf(false) }
    var showSupportSheet by remember { mutableStateOf(false) }

    AnimatedContent(targetState = showWelcome, label = "safety_welcome_transition") { isWelcome ->
        if (isWelcome) {
            SafetyWelcomeScreen(
                hasEmergencyContact = !profile?.emergencyContactPhone.isNullOrBlank(),
                safetyAudioEnabled = profile?.safetyAudioEnabled == true,
                onContinue = { showWelcome = false },
                onBack = onBack
            )
        } else {
    Scaffold(
        containerColor = colors.appBackground,
        topBar = {
            ShuttleTopBar(
                title = "السلامة",
                subtitle = "حماية ودعم على مدار الرحلة",
                onBackClick = onBack
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = ShuttleTokens.MaxContentWidth)
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                // Protective Blue Gradient Hero Banner
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ShuttleTokens.NavyHeaderGradient)
                            .padding(16.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(PureWhite.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "أمانك أولويتنا في كل مشوار",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = if (!profile?.emergencyContactName.isNullOrBlank()) {
                                    "جهة الطوارئ: ${profile.emergencyContactName}"
                                } else {
                                    "أضف جهة اتصال طوارئ لتعزيز حمايتك"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftBlue
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Safe-Mode Audio Recording Card (automatic & manual)
                val autoAudioEnabled = profile?.safetyAudioEnabled == true
                ShuttleCard(
                    containerColor = if (isAudioRecording) colors.errorSoft else colors.blueTintSoft,
                    borderColor = if (isAudioRecording) colors.errorAccent.copy(alpha = 0.45f) else colors.blueBorder,
                    cornerRadius = 20.dp,
                    padding = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("safety_audio_recording_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isAudioRecording) colors.errorAccent.copy(alpha = 0.14f) else colors.blueTint)
                        ) {
                            Icon(
                                imageVector = if (isAudioRecording) Icons.Outlined.StopCircle else Icons.Outlined.Mic,
                                contentDescription = null,
                                tint = if (isAudioRecording) colors.errorAccent else colors.accentBlue,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تسجيل صوتي للرحلة (الوضع الآمن)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.headingInk
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (hasActiveRide && isAudioRecording) {
                                    "الوضع الآمن نشط ومقفل طوال الرحلة — يتوقف تلقائياً عند الانتهاء أو الإلغاء."
                                } else {
                                    "يسجل الصوت طوال مدة الرحلة ويحفظه تلقائياً في سيرفر الإدارة."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Switch(
                            checked = autoAudioEnabled,
                            enabled = !(hasActiveRide && isAudioRecording),
                            onCheckedChange = onToggleAutoAudioRecording,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = colors.accentBlue
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val mins = recordingSeconds / 60
                    val secs = recordingSeconds % 60
                    ShuttlePrimaryButton(
                        text = when {
                            hasActiveRide && isAudioRecording -> "الوضع الآمن نشط (${"%02d:%02d".format(mins, secs)})"
                            isAudioRecording -> "إيقاف وحفظ التسجيل (${"%02d:%02d".format(mins, secs)})"
                            else -> "بدء تسجيل صوتي فوري"
                        },
                        enabled = !(hasActiveRide && isAudioRecording),
                        onClick = onToggleManualAudioRecording,
                        leadingIcon = if (hasActiveRide && isAudioRecording) {
                            Icons.Outlined.Lock
                        } else if (isAudioRecording) {
                            Icons.Outlined.StopCircle
                        } else {
                            Icons.Outlined.Mic
                        }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Top two side-by-side quick action cards
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                ) {
                    ShuttleCard(
                        onClick = { showContactsSheet = true },
                        containerColor = colors.cardSurface,
                        borderColor = colors.borderLight,
                        cornerRadius = 20.dp,
                        padding = 16.dp,
                        elevation = 1.dp,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 132.dp)
                            .testTag("safety_emergency_contacts_card")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.blueTint)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Group,
                                        contentDescription = null,
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                                if (!profile?.emergencyContactPhone.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = colors.successSoft
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircle,
                                            contentDescription = "محفوظة",
                                            tint = colors.successAccent,
                                            modifier = Modifier
                                                .padding(4.dp)
                                                .size(14.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "جهات الاتصال في حالات الطوارئ",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                        }
                    }

                    ShuttleCard(
                        onClick = { showSupportSheet = true },
                        containerColor = colors.cardSurface,
                        borderColor = colors.borderLight,
                        cornerRadius = 20.dp,
                        padding = 16.dp,
                        elevation = 1.dp,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 132.dp)
                            .testTag("safety_support_card")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.blueTint)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "الدعم",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "إرسال بلاغ أو استفسار",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // High-visibility Emergency Red CTA
                ShuttleEmergencyButton(
                    text = "اتصل بالطوارئ",
                    leadingIcon = Icons.Outlined.PhoneInTalk,
                    onClick = { showEmergencyDialog = true },
                    testTag = "safety_call_emergency_button"
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "كيف تتم حمايتك",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Two-column Protection Grid
                val rows = safetyProtectionTopics.chunked(2)
                rows.forEach { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max)
                            .padding(bottom = 12.dp)
                    ) {
                        pair.forEach { topic ->
                            ShuttleCard(
                                onClick = { onOpenTopicDetail(topic.id) },
                                containerColor = colors.cardSurface,
                                borderColor = colors.borderLight,
                                cornerRadius = 20.dp,
                                padding = 14.dp,
                                elevation = 1.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 134.dp)
                                    .testTag("protection_card_${topic.id}")
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.blueTint)
                                    ) {
                                        Icon(
                                            imageVector = topic.icon,
                                            contentDescription = null,
                                            tint = colors.accentBlue,
                                            modifier = Modifier.size(25.dp)
                                        )
                                    }
                                    Text(
                                        text = topic.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
        }
    }

    if (showEmergencyDialog) {
        AlertDialog(
            onDismissRequest = { showEmergencyDialog = false },
            containerColor = colors.cardSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "الاتصال بخدمات الطوارئ",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.errorAccent
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "سيتم فتح تطبيق الهاتف لطلب شرطة النجدة (122) أو الإسعاف (123). يرجى التأكد من الرقم حسب منطقتك قبل الإطلاق النهائي.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                    if (!profile?.emergencyContactPhone.isNullOrBlank()) {
                        ShuttleCard(containerColor = colors.blueTint, borderColor = colors.blueBorder) {
                            Text(
                                text = "جهة الطوارئ المحفوظة: ${profile.emergencyContactName ?: ""} (${profile.emergencyContactPhone})",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.headingInk
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEmergencyDialog = false
                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:122"))
                        context.startActivity(dialIntent)
                    }
                ) {
                    Text("اتصال بـ 122", color = colors.errorAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmergencyDialog = false }) {
                    Text("إغلاق", color = colors.textSecondary)
                }
            }
        )
    }

    if (showContactsSheet) {
        var contactName by remember { mutableStateOf(profile?.emergencyContactName.orEmpty()) }
        var contactPhone by remember { mutableStateOf(profile?.emergencyContactPhone.orEmpty()) }
        ModalBottomSheet(
            onDismissRequest = { showContactsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.cardSurface,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "جهات الاتصال في حالات الطوارئ",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "أضف شخصاً موثوقاً لمشاركة بيانات رحلتك معه في الحالات الطارئة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(16.dp))
                ShuttleTextField(
                    value = contactName,
                    onValueChange = { contactName = it },
                    label = "الاسم",
                    placeholder = "مثال: محمد أحمد",
                    testTag = "emergency_contact_name_input"
                )
                Spacer(modifier = Modifier.height(12.dp))
                ShuttleTextField(
                    value = contactPhone,
                    onValueChange = { contactPhone = it.filter { ch -> ch.isDigit() || ch == '+' } },
                    label = "رقم الهاتف",
                    placeholder = "010XXXXXXXX",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    testTag = "emergency_contact_phone_input"
                )
                Spacer(modifier = Modifier.height(18.dp))
                ShuttlePrimaryButton(
                    text = "حفظ جهة الاتصال",
                    enabled = contactName.isNotBlank() && contactPhone.length >= 8,
                    onClick = {
                        onSaveEmergencyContact(contactName, contactPhone)
                        showContactsSheet = false
                    },
                    testTag = "save_emergency_contact_button"
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showSupportSheet) {
        var subject by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showSupportSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.cardSurface,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "تواصل مع دعم الفيومي",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "أرسل استفسارك أو بلاغ السلامة وسيقوم فريقنا بمراجعته فوراً.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(16.dp))
                ShuttleTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = "موضوع الرسالة",
                    placeholder = "مثال: استفسار عن مسار أو بلاغ",
                    testTag = "support_subject_input"
                )
                Spacer(modifier = Modifier.height(12.dp))
                ShuttleTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = "التفاصيل",
                    placeholder = "اكتب رسالتك هنا...",
                    singleLine = false,
                    maxLines = 4,
                    testTag = "support_message_input"
                )
                Spacer(modifier = Modifier.height(18.dp))
                ShuttlePrimaryButton(
                    text = "إرسال للدعم",
                    enabled = subject.isNotBlank() && message.isNotBlank(),
                    onClick = {
                        onSubmitSupportTicket(subject, message)
                        showSupportSheet = false
                    },
                    testTag = "submit_support_button"
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun SafetyTopicDetailScreen(
    topicId: String,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = ShuttleTheme.colors
    val topic = remember(topicId) {
        safetyProtectionTopics.firstOrNull { it.id == topicId } ?: safetyProtectionTopics.first()
    }

    Scaffold(
        containerColor = colors.appBackground,
        topBar = {
            ShuttleTopBar(
                title = topic.title,
                onBackClick = onBack
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = ShuttleTokens.MaxContentWidth)
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, colors.borderLight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(186.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_safety_shield_1797178426835),
                            contentDescription = topic.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, PrimaryNavyDeep.copy(alpha = 0.65f))
                                    )
                                )
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.cardSurface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, colors.blueBorder),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = topic.icon,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "إرشادات السلامة المعتمدة",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = topic.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = topic.summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(20.dp))
                topic.steps.forEachIndexed { index, stepText ->
                    ShuttleCard(
                        containerColor = colors.cardSurface,
                        borderColor = colors.borderLight,
                        cornerRadius = 18.dp,
                        padding = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.blueTint)
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.accentBlue
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stepText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SafetyWelcomeScreen(
    hasEmergencyContact: Boolean,
    safetyAudioEnabled: Boolean,
    onContinue: () -> Unit,
    onBack: () -> Unit
) {
    val colors = ShuttleTheme.colors
    Scaffold(
        containerColor = colors.appBackground,
        topBar = {
            ShuttleTopBar(
                title = "مركز السلامة",
                subtitle = "حماية الفيومي ترانسبورت",
                onBackClick = onBack
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = ShuttleTokens.MaxContentWidth)
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(listOf(BrandNavyDeep, PrimaryNavyDeep))
                            )
                            .padding(horizontal = 20.dp, vertical = 28.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(PureWhite.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "مرحباً بك في مركز السلامة",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "كل رحلة داخل دريم لاند وخارجها محمية بأدوات أمان ذكية ومباشرة.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftBlue
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                SafetyWelcomeFeatureCard(
                    icon = Icons.Outlined.Mic,
                    title = "التسجيل الصوتي الآمن (للإدارة فقط)",
                    subtitle = if (safetyAudioEnabled) {
                        "مفعّل تلقائياً • يبدأ مع كل رحلة ويُحفظ سرياً للإدارة"
                    } else {
                        "تسجيل مضغوط تلقائي أو يدوي يُحفظ بسيرفر الإدارة فقط"
                    },
                    badge = if (safetyAudioEnabled) "مفعّل" else "اختياري",
                    badgeGreen = safetyAudioEnabled
                )

                Spacer(modifier = Modifier.height(10.dp))

                SafetyWelcomeFeatureCard(
                    icon = Icons.Outlined.PhoneInTalk,
                    title = "طوارئ واتصال فوري (122 / 123)",
                    subtitle = "وصول سريع لشرطة النجدة والإسعاف وجهات الطوارئ الخاصة بك",
                    badge = if (hasEmergencyContact) "جهة طوارئ جاهزة" else "أضف جهة طوارئ",
                    badgeGreen = hasEmergencyContact
                )

                Spacer(modifier = Modifier.height(10.dp))

                SafetyWelcomeFeatureCard(
                    icon = Icons.Outlined.VerifiedUser,
                    title = "سائقون معتمدون ومشاركة مسارك",
                    subtitle = "مشاركة رابط Google Maps المباشر وتفاصيل الكابتن ورقم العربية",
                    badge = "حماية 24/7",
                    badgeGreen = true
                )

                Spacer(modifier = Modifier.weight(1f, fill = false))
                Spacer(modifier = Modifier.height(22.dp))

                ShuttlePrimaryButton(
                    text = "دخول إلى مركز السلامة",
                    onClick = onContinue,
                    testTag = "safety_welcome_continue_button"
                )
            }
        }
    }
}

@Composable
private fun SafetyWelcomeFeatureCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String,
    badgeGreen: Boolean
) {
    val colors = ShuttleTheme.colors
    ShuttleCard(
        containerColor = colors.cardSurface,
        borderColor = colors.borderLight,
        cornerRadius = 18.dp,
        padding = 14.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.blueTint)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(23.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (badgeGreen) colors.successSoft else colors.blueTintSoft
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (badgeGreen) colors.successAccent else colors.accentBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

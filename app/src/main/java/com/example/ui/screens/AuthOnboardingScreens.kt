package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.auth.DriverLinkOutcome
import com.example.data.auth.EgyptPhoneValidator
import com.example.data.auth.OtpRateLimiter
import com.example.data.auth.WHATSAPP_BACKEND_SESSION_ID
import com.example.data.auth.WhatsappSendOtpOutcome
import com.example.data.auth.attemptAutoSignIn
import com.example.data.auth.linkExistingDriverViaBackend
import com.example.data.auth.onGoogleSignInClicked
import com.example.data.auth.onPasskeyOrSavedAccountSignInClicked
import com.example.data.auth.sendWhatsappOtpViaBackend
import com.example.data.auth.shouldSuggestGoogleFallback
import com.example.data.auth.signOut
import com.example.data.auth.startFirebasePhoneVerification
import com.example.data.auth.verifyFirebaseOtpCode
import com.example.data.auth.verifyWhatsappOtpViaBackend
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.data.model.DreamlandCatalog
import com.example.data.model.ResidentProfile
import com.example.ui.components.AuthLoadingStateBanner
import com.example.ui.components.DriverWelcomeSpotCard
import com.example.ui.components.LoginHeroEditorialScene
import com.example.ui.components.ShuttleCard
import com.example.ui.components.ShuttlePrimaryButton
import com.example.ui.components.ShuttleSecondaryButton
import com.example.ui.components.ShuttleTextField
import com.example.ui.components.ShuttleTokens
import com.example.ui.components.ShuttleTopBar
import com.example.ui.theme.ActionBlue
import com.example.ui.theme.LightBlue
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme
import com.example.ui.theme.SoftBlue
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthSubScreen {
    WELCOME,
    PHONE_ENTRY,
    OTP_VERIFY,
    DRIVER_CHOICE,
    DRIVER_PHONE_ENTRY,
    DRIVER_OTP_VERIFY
}

@Composable
fun BrandedSplashScreen() {
    val scaleAnim = remember { Animatable(0.84f) }
    val alphaAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
            )
        }
        launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 400)
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ShuttleTokens.NavyHeaderGradient)
            .drawBehind {
                drawCircle(
                    color = LightBlue.copy(alpha = 0.14f),
                    radius = size.minDimension * 0.55f,
                    center = Offset(size.width * 0.85f, size.height * 0.16f)
                )
                drawCircle(
                    color = ActionBlue.copy(alpha = 0.18f),
                    radius = size.minDimension * 0.48f,
                    center = Offset(size.width * 0.12f, size.height * 0.86f)
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("splash_screen_container")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp)
                .scale(scaleAnim.value)
                .alpha(alphaAnim.value)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(120.dp)
                    .clip(RoundedCornerShape(34.dp))
                    .background(PureWhite.copy(alpha = 0.12f))
                    .padding(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = PureWhite,
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Outlined.DirectionsBus,
                            contentDescription = "شعار الفيومي ترانسبورت",
                            tint = PrimaryNavy,
                            modifier = Modifier.size(54.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "الفيومي ترانسبورت",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = PureWhite,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = PureWhite.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, SoftBlue.copy(alpha = 0.25f))
            ) {
                Text(
                    text = "مشوارك يبدأ معانا",
                    style = MaterialTheme.typography.titleMedium,
                    color = SoftBlue,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 38.dp)
                .alpha(alphaAnim.value)
        ) {
            CircularProgressIndicator(
                color = PureWhite,
                trackColor = LightBlue.copy(alpha = 0.25f),
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "جاري تجهيز تجربتك الذكية...",
                style = MaterialTheme.typography.bodySmall,
                color = SoftBlue
            )
        }
    }
}

@Composable
fun WelcomeAuthScreen(
    onAuthSuccess: () -> Unit,
    onExistingDriverAuthSuccess: () -> Unit = onAuthSuccess,
    onJoinDriverAfterAuth: () -> Unit = onAuthSuccess,
    onOpenLocalDriverDemo: () -> Unit = {}
) {
    val colors = ShuttleTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var subScreen by remember { mutableStateOf(AuthSubScreen.WELCOME) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var rawPhoneInput by remember { mutableStateOf("") }
    var normalizedE164 by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var otpCode by remember { mutableStateOf("") }
    var resendSessionKey by remember { mutableIntStateOf(0) }
    var showGoogleConsentDialog by remember { mutableStateOf(false) }
    var driverConfirmName by remember { mutableStateOf("") }
    var driverJoinMode by remember { mutableStateOf(false) }
    var driverExistingGoogleMode by remember { mutableStateOf(false) }
    var otpChannel by remember { mutableStateOf("whatsapp") }
    var whatsappStatusNote by remember { mutableStateOf<String?>(null) }
    var canFallbackToSms by remember { mutableStateOf(false) }

    val launchGoogleSignIn = {
        errorMessage = null
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                when {
                    driverExistingGoogleMode -> {
                        driverExistingGoogleMode = false
                        scope.launch {
                            when (val outcome = linkExistingDriverViaBackend(driverConfirmName)) {
                                is DriverLinkOutcome.Success -> {
                                    isLoading = false
                                    onExistingDriverAuthSuccess()
                                }
                                is DriverLinkOutcome.NotApproved -> {
                                    isLoading = false
                                    signOut(credentialManager, scope)
                                    errorMessage = outcome.message
                                }
                                is DriverLinkOutcome.NeedsAdminReview -> {
                                    isLoading = false
                                    signOut(credentialManager, scope)
                                    errorMessage = outcome.message
                                }
                                is DriverLinkOutcome.GenericDenied -> {
                                    isLoading = false
                                    signOut(credentialManager, scope)
                                    errorMessage = outcome.message
                                }
                                is DriverLinkOutcome.Error -> {
                                    isLoading = false
                                    errorMessage = outcome.message
                                }
                            }
                        }
                    }
                    driverJoinMode -> {
                        isLoading = false
                        driverJoinMode = false
                        onJoinDriverAfterAuth()
                    }
                    else -> {
                        isLoading = false
                        onAuthSuccess()
                    }
                }
            },
            onAuthError = { msg ->
                driverExistingGoogleMode = false
                isLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                driverExistingGoogleMode = false
                isLoading = false
            }
        )
    }

    if (showGoogleConsentDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showGoogleConsentDialog = false },
            containerColor = colors.cardSurface,
            icon = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.blueTint)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(26.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "المتابعة باستخدام Google",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.headingInk,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = "تعني المتابعة أن Google ستشارك اسمك وعنوان بريدك الإلكتروني وصورة ملفك الشخصي مع تطبيق الفيومي ترانسبورت. راجع سياسة الخصوصية وشروط الاستخدام قبل المتابعة.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                ShuttlePrimaryButton(
                    text = "الموافقة والمشاركة",
                    onClick = {
                        showGoogleConsentDialog = false
                        launchGoogleSignIn()
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showGoogleConsentDialog = false }) {
                    Text("إلغاء", color = colors.textSecondary)
                }
            }
        )
    }

    BackHandler(enabled = subScreen != AuthSubScreen.WELCOME) {
        errorMessage = null
        isLoading = false
        subScreen = when (subScreen) {
            AuthSubScreen.OTP_VERIFY -> {
                otpCode = ""
                AuthSubScreen.PHONE_ENTRY
            }
            AuthSubScreen.PHONE_ENTRY -> AuthSubScreen.WELCOME
            AuthSubScreen.DRIVER_CHOICE -> AuthSubScreen.WELCOME
            AuthSubScreen.DRIVER_PHONE_ENTRY -> AuthSubScreen.DRIVER_CHOICE
            AuthSubScreen.DRIVER_OTP_VERIFY -> {
                otpCode = ""
                AuthSubScreen.DRIVER_PHONE_ENTRY
            }
            AuthSubScreen.WELCOME -> AuthSubScreen.WELCOME
        }
    }

    AnimatedContent(targetState = subScreen, label = "auth_sub_screen") { screen ->
        when (screen) {
            AuthSubScreen.WELCOME -> WelcomeMainAuthContent(
                isLoading = isLoading,
                errorMessage = errorMessage,
                onOpenLocalDriverDemo = onOpenLocalDriverDemo,
                onGoogleClick = {
                    driverJoinMode = false
                    showGoogleConsentDialog = true
                },
                onPhoneClick = {
                    driverJoinMode = false
                    errorMessage = null
                    isLoading = false
                    subScreen = AuthSubScreen.PHONE_ENTRY
                },
                onPasskeyClick = {
                    driverJoinMode = false
                    errorMessage = null
                    isLoading = true
                    onPasskeyOrSavedAccountSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorMessage = msg
                        },
                        scope = scope,
                        onAuthCancelled = { isLoading = false }
                    )
                },
                onDriverModeClick = {
                    errorMessage = null
                    isLoading = false
                    subScreen = AuthSubScreen.DRIVER_CHOICE
                }
            )

            AuthSubScreen.PHONE_ENTRY -> PhoneEntryAuthContent(
                rawPhoneInput = rawPhoneInput,
                onPhoneInputChange = { updated ->
                    errorMessage = null
                    canFallbackToSms = false
                    rawPhoneInput = updated.filter { it.isDigit() || it == '+' }.take(15)
                },
                otpChannel = otpChannel,
                onOtpChannelChange = { next ->
                    otpChannel = next
                    errorMessage = null
                    canFallbackToSms = false
                },
                canFallbackToSms = canFallbackToSms,
                isLoading = isLoading,
                errorMessage = errorMessage,
                onBack = {
                    errorMessage = null
                    canFallbackToSms = false
                    isLoading = false
                    subScreen = AuthSubScreen.WELCOME
                },
                onSwitchToSmsNow = {
                    otpChannel = "sms"
                    canFallbackToSms = false
                    val normalized = EgyptPhoneValidator.normalizeToE164(rawPhoneInput)
                    if (normalized != null) {
                        errorMessage = null
                        normalizedE164 = normalized
                        isLoading = true
                        startFirebasePhoneVerification(
                            context = context,
                            phoneE164 = normalized,
                            resendToken = null,
                            onAutoSignedIn = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onCodeSent = { verId, token ->
                                isLoading = false
                                verificationId = verId
                                resendToken = token
                                whatsappStatusNote = null
                                otpCode = ""
                                resendSessionKey++
                                subScreen = AuthSubScreen.OTP_VERIFY
                            },
                            onError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            }
                        )
                    }
                },
                onSubmitPhone = {
                    val normalized = EgyptPhoneValidator.normalizeToE164(rawPhoneInput)
                    if (normalized == null) {
                        errorMessage = "يرجى إدخال رقم موبايل مصري صحيح (مثال: 01012345678)"
                    } else {
                        errorMessage = null
                        canFallbackToSms = false
                        normalizedE164 = normalized
                        isLoading = true
                        if (otpChannel == "whatsapp") {
                            scope.launch {
                                when (val outcome = sendWhatsappOtpViaBackend(normalized)) {
                                    is WhatsappSendOtpOutcome.Sent -> {
                                        isLoading = false
                                        verificationId = WHATSAPP_BACKEND_SESSION_ID
                                        whatsappStatusNote = outcome.displayMessage
                                        otpCode = ""
                                        resendSessionKey++
                                        subScreen = AuthSubScreen.OTP_VERIFY
                                    }
                                    is WhatsappSendOtpOutcome.NotReadyFallbackAvailable -> {
                                        isLoading = false
                                        canFallbackToSms = true
                                        errorMessage = outcome.arabicMessage
                                    }
                                    is WhatsappSendOtpOutcome.Failed -> {
                                        isLoading = false
                                        errorMessage = outcome.arabicMessage
                                    }
                                }
                            }
                        } else {
                            startFirebasePhoneVerification(
                                context = context,
                                phoneE164 = normalized,
                                resendToken = null,
                                onAutoSignedIn = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onCodeSent = { verId, token ->
                                    isLoading = false
                                    verificationId = verId
                                    resendToken = token
                                    whatsappStatusNote = null
                                    otpCode = ""
                                    resendSessionKey++
                                    subScreen = AuthSubScreen.OTP_VERIFY
                                },
                                onError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                }
                            )
                        }
                    }
                },
                onSwitchToGoogle = {
                    showGoogleConsentDialog = true
                }
            )

            AuthSubScreen.OTP_VERIFY -> OtpVerifyAuthContent(
                maskedPhone = EgyptPhoneValidator.maskE164(normalizedE164),
                otpChannel = if (verificationId == WHATSAPP_BACKEND_SESSION_ID) "whatsapp" else otpChannel,
                statusNote = whatsappStatusNote,
                otpCode = otpCode,
                onOtpCodeChange = { next ->
                    errorMessage = null
                    otpCode = next.filter(Char::isDigit).take(6)
                },
                resendSessionKey = resendSessionKey,
                isLoading = isLoading,
                errorMessage = errorMessage,
                onBack = {
                    errorMessage = null
                    isLoading = false
                    otpCode = ""
                    subScreen = AuthSubScreen.PHONE_ENTRY
                },
                onVerifyClick = {
                    val verId = verificationId
                    if (verId.isNullOrBlank()) {
                        errorMessage = "انتهت جلسة التحقق، يرجى طلب رمز جديد"
                    } else if (otpCode.length < 6) {
                        errorMessage = "يرجى إدخال رمز التأكيد المكوّن من 6 أرقام"
                    } else {
                        errorMessage = null
                        isLoading = true
                        scope.launch {
                            val res = if (verId == WHATSAPP_BACKEND_SESSION_ID) {
                                verifyWhatsappOtpViaBackend(normalizedE164, otpCode)
                            } else {
                                verifyFirebaseOtpCode(verId, otpCode)
                            }
                            isLoading = false
                            res.onSuccess {
                                onAuthSuccess()
                            }.onFailure { err ->
                                errorMessage = err.message ?: "تعذر تأكيد الرمز"
                            }
                        }
                    }
                },
                onResendClick = {
                    if (normalizedE164.isNotBlank()) {
                        errorMessage = null
                        isLoading = true
                        if (verificationId == WHATSAPP_BACKEND_SESSION_ID || otpChannel == "whatsapp") {
                            scope.launch {
                                when (val outcome = sendWhatsappOtpViaBackend(normalizedE164)) {
                                    is WhatsappSendOtpOutcome.Sent -> {
                                        isLoading = false
                                        verificationId = WHATSAPP_BACKEND_SESSION_ID
                                        whatsappStatusNote = outcome.displayMessage
                                        otpCode = ""
                                        resendSessionKey++
                                    }
                                    is WhatsappSendOtpOutcome.NotReadyFallbackAvailable -> {
                                        isLoading = false
                                        errorMessage = outcome.arabicMessage
                                    }
                                    is WhatsappSendOtpOutcome.Failed -> {
                                        isLoading = false
                                        errorMessage = outcome.arabicMessage
                                    }
                                }
                            }
                        } else {
                            startFirebasePhoneVerification(
                                context = context,
                                phoneE164 = normalizedE164,
                                resendToken = resendToken,
                                onAutoSignedIn = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onCodeSent = { verId, token ->
                                    isLoading = false
                                    verificationId = verId
                                    resendToken = token
                                    whatsappStatusNote = null
                                    otpCode = ""
                                    resendSessionKey++
                                },
                                onError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                }
                            )
                        }
                    }
                }
            )

            AuthSubScreen.DRIVER_CHOICE -> DriverChoiceAuthContent(
                onBack = {
                    errorMessage = null
                    isLoading = false
                    subScreen = AuthSubScreen.WELCOME
                },
                onJoinUsClick = {
                    driverJoinMode = true
                    errorMessage = null
                    isLoading = false
                    if (Firebase.auth.currentUser != null) {
                        onJoinDriverAfterAuth()
                    } else {
                        subScreen = AuthSubScreen.PHONE_ENTRY
                    }
                },
                onExistingDriverClick = {
                    driverJoinMode = false
                    errorMessage = null
                    canFallbackToSms = false
                    isLoading = false
                    rawPhoneInput = ""
                    driverConfirmName = ""
                    otpCode = ""
                    subScreen = AuthSubScreen.DRIVER_PHONE_ENTRY
                }
            )

            AuthSubScreen.DRIVER_PHONE_ENTRY -> DriverPhoneEntryAuthContent(
                rawPhoneInput = rawPhoneInput,
                onPhoneInputChange = { updated ->
                    errorMessage = null
                    canFallbackToSms = false
                    rawPhoneInput = updated.filter { it.isDigit() || it == '+' }.take(15)
                },
                confirmName = driverConfirmName,
                onConfirmNameChange = { next ->
                    errorMessage = null
                    driverConfirmName = next.take(60)
                },
                otpChannel = otpChannel,
                onOtpChannelChange = { next ->
                    otpChannel = next
                    errorMessage = null
                    canFallbackToSms = false
                },
                canFallbackToSms = canFallbackToSms,
                isLoading = isLoading,
                errorMessage = errorMessage,
                onBack = {
                    errorMessage = null
                    canFallbackToSms = false
                    isLoading = false
                    driverExistingGoogleMode = false
                    subScreen = AuthSubScreen.DRIVER_CHOICE
                },
                onGoogleDriverLoginClick = {
                    driverJoinMode = false
                    driverExistingGoogleMode = true
                    showGoogleConsentDialog = true
                },
                onSwitchToSmsNow = {
                    otpChannel = "sms"
                    canFallbackToSms = false
                    val normalized = EgyptPhoneValidator.normalizeToE164(rawPhoneInput)
                    if (normalized != null) {
                        errorMessage = null
                        normalizedE164 = normalized
                        isLoading = true
                        OtpRateLimiter.recordAttempt(context)
                        startFirebasePhoneVerification(
                            context = context,
                            phoneE164 = normalized,
                            resendToken = null,
                            onAutoSignedIn = {
                                scope.launch {
                                    when (val outcome = linkExistingDriverViaBackend(driverConfirmName)) {
                                        is DriverLinkOutcome.Success -> {
                                            isLoading = false
                                            onExistingDriverAuthSuccess()
                                        }
                                        is DriverLinkOutcome.NotApproved -> {
                                            isLoading = false
                                            signOut(credentialManager, scope)
                                            errorMessage = outcome.message
                                        }
                                        is DriverLinkOutcome.NeedsAdminReview -> {
                                            isLoading = false
                                            signOut(credentialManager, scope)
                                            errorMessage = outcome.message
                                        }
                                        is DriverLinkOutcome.GenericDenied -> {
                                            isLoading = false
                                            signOut(credentialManager, scope)
                                            errorMessage = outcome.message
                                        }
                                        is DriverLinkOutcome.Error -> {
                                            isLoading = false
                                            errorMessage = outcome.message
                                        }
                                    }
                                }
                            },
                            onCodeSent = { verId, token ->
                                isLoading = false
                                verificationId = verId
                                resendToken = token
                                whatsappStatusNote = null
                                otpCode = ""
                                resendSessionKey++
                                subScreen = AuthSubScreen.DRIVER_OTP_VERIFY
                            },
                            onError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            }
                        )
                    }
                },
                onSubmitPhone = {
                    val normalized = EgyptPhoneValidator.normalizeToE164(rawPhoneInput)
                    if (normalized == null) {
                        errorMessage = "يرجى إدخال رقم موبايل مصري صحيح (مثال: 01012345678)"
                    } else {
                        val rateLimitMsg = OtpRateLimiter.checkCanSend(context)
                        if (rateLimitMsg != null) {
                            errorMessage = rateLimitMsg
                        } else {
                            errorMessage = null
                            canFallbackToSms = false
                            normalizedE164 = normalized
                            isLoading = true
                            OtpRateLimiter.recordAttempt(context)
                            if (otpChannel == "whatsapp") {
                                scope.launch {
                                    when (val outcome = sendWhatsappOtpViaBackend(normalized)) {
                                        is WhatsappSendOtpOutcome.Sent -> {
                                            isLoading = false
                                            verificationId = WHATSAPP_BACKEND_SESSION_ID
                                            whatsappStatusNote = outcome.displayMessage
                                            otpCode = ""
                                            resendSessionKey++
                                            subScreen = AuthSubScreen.DRIVER_OTP_VERIFY
                                        }
                                        is WhatsappSendOtpOutcome.NotReadyFallbackAvailable -> {
                                            isLoading = false
                                            canFallbackToSms = true
                                            errorMessage = outcome.arabicMessage
                                        }
                                        is WhatsappSendOtpOutcome.Failed -> {
                                            isLoading = false
                                            errorMessage = outcome.arabicMessage
                                        }
                                    }
                                }
                            } else {
                                startFirebasePhoneVerification(
                                    context = context,
                                    phoneE164 = normalized,
                                    resendToken = null,
                                    onAutoSignedIn = {
                                        scope.launch {
                                            when (val outcome = linkExistingDriverViaBackend(driverConfirmName)) {
                                                is DriverLinkOutcome.Success -> {
                                                    isLoading = false
                                                    onExistingDriverAuthSuccess()
                                                }
                                                is DriverLinkOutcome.NotApproved -> {
                                                    isLoading = false
                                                    signOut(credentialManager, scope)
                                                    errorMessage = outcome.message
                                                }
                                                is DriverLinkOutcome.NeedsAdminReview -> {
                                                    isLoading = false
                                                    signOut(credentialManager, scope)
                                                    errorMessage = outcome.message
                                                }
                                                is DriverLinkOutcome.GenericDenied -> {
                                                    isLoading = false
                                                    signOut(credentialManager, scope)
                                                    errorMessage = outcome.message
                                                }
                                                is DriverLinkOutcome.Error -> {
                                                    isLoading = false
                                                    errorMessage = outcome.message
                                                }
                                            }
                                        }
                                    },
                                    onCodeSent = { verId, token ->
                                        isLoading = false
                                        verificationId = verId
                                        resendToken = token
                                        whatsappStatusNote = null
                                        otpCode = ""
                                        resendSessionKey++
                                        subScreen = AuthSubScreen.DRIVER_OTP_VERIFY
                                    },
                                    onError = { msg ->
                                        isLoading = false
                                        errorMessage = msg
                                    }
                                )
                            }
                        }
                    }
                }
            )

            AuthSubScreen.DRIVER_OTP_VERIFY -> DriverOtpVerifyAuthContent(
                maskedPhone = EgyptPhoneValidator.maskE164(normalizedE164),
                otpChannel = if (verificationId == WHATSAPP_BACKEND_SESSION_ID) "whatsapp" else otpChannel,
                statusNote = whatsappStatusNote,
                otpCode = otpCode,
                onOtpCodeChange = { next ->
                    errorMessage = null
                    otpCode = next.filter(Char::isDigit).take(6)
                },
                resendSessionKey = resendSessionKey,
                isLoading = isLoading,
                errorMessage = errorMessage,
                onBack = {
                    errorMessage = null
                    isLoading = false
                    otpCode = ""
                    subScreen = AuthSubScreen.DRIVER_PHONE_ENTRY
                },
                onVerifyClick = {
                    val verId = verificationId
                    if (verId.isNullOrBlank()) {
                        errorMessage = "انتهت جلسة التحقق، يرجى طلب رمز جديد"
                    } else if (otpCode.length < 6) {
                        errorMessage = "يرجى إدخال رمز التأكيد المكوّن من 6 أرقام"
                    } else {
                        errorMessage = null
                        isLoading = true
                        scope.launch {
                            val res = if (verId == WHATSAPP_BACKEND_SESSION_ID) {
                                verifyWhatsappOtpViaBackend(normalizedE164, otpCode)
                            } else {
                                verifyFirebaseOtpCode(verId, otpCode)
                            }
                            if (res.isFailure) {
                                isLoading = false
                                errorMessage = res.exceptionOrNull()?.message ?: "تعذر تأكيد الرمز"
                                return@launch
                            }
                            when (val outcome = linkExistingDriverViaBackend(driverConfirmName)) {
                                is DriverLinkOutcome.Success -> {
                                    isLoading = false
                                    onExistingDriverAuthSuccess()
                                }
                                is DriverLinkOutcome.NotApproved -> {
                                    isLoading = false
                                    signOut(credentialManager, scope)
                                    errorMessage = outcome.message
                                }
                                is DriverLinkOutcome.NeedsAdminReview -> {
                                    isLoading = false
                                    signOut(credentialManager, scope)
                                    errorMessage = outcome.message
                                }
                                is DriverLinkOutcome.GenericDenied -> {
                                    isLoading = false
                                    signOut(credentialManager, scope)
                                    errorMessage = outcome.message
                                }
                                is DriverLinkOutcome.Error -> {
                                    isLoading = false
                                    errorMessage = outcome.message
                                }
                            }
                        }
                    }
                },
                onResendClick = {
                    if (normalizedE164.isNotBlank()) {
                        val rateLimitMsg = OtpRateLimiter.checkCanSend(context)
                        if (rateLimitMsg != null) {
                            errorMessage = rateLimitMsg
                        } else {
                            errorMessage = null
                            isLoading = true
                            OtpRateLimiter.recordAttempt(context)
                            if (verificationId == WHATSAPP_BACKEND_SESSION_ID || otpChannel == "whatsapp") {
                                scope.launch {
                                    when (val outcome = sendWhatsappOtpViaBackend(normalizedE164)) {
                                        is WhatsappSendOtpOutcome.Sent -> {
                                            isLoading = false
                                            verificationId = WHATSAPP_BACKEND_SESSION_ID
                                            whatsappStatusNote = outcome.displayMessage
                                            otpCode = ""
                                            resendSessionKey++
                                        }
                                        is WhatsappSendOtpOutcome.NotReadyFallbackAvailable -> {
                                            isLoading = false
                                            errorMessage = outcome.arabicMessage
                                        }
                                        is WhatsappSendOtpOutcome.Failed -> {
                                            isLoading = false
                                            errorMessage = outcome.arabicMessage
                                        }
                                    }
                                }
                            } else {
                                startFirebasePhoneVerification(
                                    context = context,
                                    phoneE164 = normalizedE164,
                                    resendToken = resendToken,
                                    onAutoSignedIn = {
                                        scope.launch {
                                            when (val outcome = linkExistingDriverViaBackend(driverConfirmName)) {
                                                is DriverLinkOutcome.Success -> {
                                                    isLoading = false
                                                    onExistingDriverAuthSuccess()
                                                }
                                                is DriverLinkOutcome.NotApproved -> {
                                                    isLoading = false
                                                    signOut(credentialManager, scope)
                                                    errorMessage = outcome.message
                                                }
                                                is DriverLinkOutcome.NeedsAdminReview -> {
                                                    isLoading = false
                                                    signOut(credentialManager, scope)
                                                    errorMessage = outcome.message
                                                }
                                                is DriverLinkOutcome.GenericDenied -> {
                                                    isLoading = false
                                                    signOut(credentialManager, scope)
                                                    errorMessage = outcome.message
                                                }
                                                is DriverLinkOutcome.Error -> {
                                                    isLoading = false
                                                    errorMessage = outcome.message
                                                }
                                            }
                                        }
                                    },
                                    onCodeSent = { verId, token ->
                                        isLoading = false
                                        verificationId = verId
                                        resendToken = token
                                        whatsappStatusNote = null
                                        otpCode = ""
                                        resendSessionKey++
                                    },
                                    onError = { msg ->
                                        isLoading = false
                                        errorMessage = msg
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun WelcomeMainAuthContent(
    isLoading: Boolean,
    errorMessage: String?,
    onOpenLocalDriverDemo: () -> Unit,
    onGoogleClick: () -> Unit,
    onPhoneClick: () -> Unit,
    onPasskeyClick: () -> Unit,
    onDriverModeClick: () -> Unit
) {
    val colors = ShuttleTheme.colors
    Surface(
        color = colors.appBackground,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.blueTintSoft,
                            colors.appBackground,
                            colors.appBackground
                        )
                    )
                )
                .drawBehind {
                    drawCircle(
                        color = colors.accentBlue.copy(alpha = 0.08f),
                        radius = size.width * 0.55f,
                        center = Offset(size.width * 0.88f, size.height * 0.06f)
                    )
                    drawCircle(
                        color = colors.accentBlue.copy(alpha = 0.05f),
                        radius = size.width * 0.42f,
                        center = Offset(size.width * 0.08f, size.height * 0.28f)
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = ShuttleTokens.MaxContentWidth)
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.cardSurface,
                                border = BorderStroke(1.dp, colors.blueBorder),
                                shadowElevation = 2.dp
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_brand_logo_art),
                                    contentDescription = "شعار الفيومي ترانسبورت",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .padding(4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "الفيومي ترانسبورت",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = colors.headingInk
                                )
                                Text(
                                    text = "مشوارك داخل دريم لاند أسهل وأأمن",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = colors.cardSurface,
                            border = BorderStroke(1.dp, colors.blueBorder)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(colors.successAccent)
                                )
                                Text(
                                    text = "دريم لاند",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk
                                )
                            }
                        }
                    }

                    LoginHeroEditorialScene()

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "رحلتك أسهل وأأمن",
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.headingInk
                        )
                        Text(
                            text = "سجّل دخولك بأمان لطلب شاتل الفيومي في ثوانٍ، وتابع الكابتن مباشرة على الخريطة بتعريفة واضحة.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TrustPillChip(
                            icon = Icons.Outlined.VerifiedUser,
                            label = "سائقون موثوقون",
                            modifier = Modifier.weight(1f)
                        )
                        TrustPillChip(
                            icon = Icons.Outlined.LocationOn,
                            label = "خريطة مباشرة",
                            modifier = Modifier.weight(1f)
                        )
                        TrustPillChip(
                            icon = Icons.Outlined.Shield,
                            label = "مركز سلامة متكامل",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.75f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AuthErrorBanner(errorMessage = errorMessage)
                        if (isLoading) {
                            AuthLoadingStateBanner(message = "جاري تسجيل الدخول بأمان...")
                        }

                        ShuttlePrimaryButton(
                            text = "المتابعة برقم الهاتف",
                            onClick = onPhoneClick,
                            enabled = !isLoading,
                            leadingIcon = Icons.Outlined.Phone,
                            testTag = "phone_sign_in_button"
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = onGoogleClick,
                                enabled = !isLoading,
                                shape = RoundedCornerShape(ShuttleTokens.ButtonRadius),
                                border = BorderStroke(1.dp, colors.blueBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = colors.subtleSurface,
                                    contentColor = colors.headingInk,
                                    disabledContainerColor = colors.appBackground,
                                    disabledContentColor = colors.textSecondary
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .testTag("google_sign_in_button")
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_google_g),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "حساب Google",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            ShuttleOutlinedAuthButton(
                                text = "مفتاح المرور",
                                onClick = onPasskeyClick,
                                enabled = !isLoading,
                                leadingIcon = Icons.Outlined.Fingerprint,
                                testTag = "passkey_sign_in_button",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Surface(
                            onClick = onDriverModeClick,
                            enabled = !isLoading,
                            shape = RoundedCornerShape(16.dp),
                            color = colors.blueTintSoft,
                            border = BorderStroke(1.dp, colors.blueBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("driver_mode_entry_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(colors.cardSurface)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DirectionsBus,
                                        contentDescription = null,
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "هل أنت سائق؟ وضع السائق",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = colors.headingInk
                                    )
                                    Text(
                                        text = "دخول الكباتن المعتمدين أو انضم إلينا",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Text(
                            text = "تسجيل دخول آمن ومشفّر • بالمتابعة فإنك توافق على شروط الخدمة وسياسة الخصوصية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneEntryAuthContent(
    rawPhoneInput: String,
    onPhoneInputChange: (String) -> Unit,
    otpChannel: String,
    onOtpChannelChange: (String) -> Unit,
    canFallbackToSms: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onSwitchToSmsNow: () -> Unit,
    onSubmitPhone: () -> Unit,
    onSwitchToGoogle: () -> Unit
) {
    val colors = ShuttleTheme.colors
    val isValidPreview = EgyptPhoneValidator.normalizeToE164(rawPhoneInput) != null
    val borderHighlight by animateColorAsState(
        targetValue = if (isValidPreview) colors.successAccent else colors.borderLight,
        label = "phone_border_color"
    )

    Surface(color = colors.appBackground, modifier = Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .widthIn(max = ShuttleTokens.MaxContentWidth)
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                ShuttleTopBar(
                    title = "تسجيل الدخول برقم الهاتف",
                    subtitle = "الخطوة 1 من 2",
                    onBackClick = onBack
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 22.dp)
                ) {
                    DriverWelcomeSpotCard(badgeText = "دخول آمن برقم الهاتف")

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "أهلاً بيك في الفيومي",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.headingInk
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "سجّل رقم موبايلك المصري لنرسل لك رمز تحقق سريع وآمن.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "رقم الموبايل المصري",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(ShuttleTokens.InputRadius),
                                color = colors.blueTint,
                                border = BorderStroke(1.dp, colors.blueBorder),
                                modifier = Modifier.height(56.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                ) {
                                    Text(
                                        text = "EG  +20",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.headingInk
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            OutlinedTextField(
                                value = rawPhoneInput,
                                onValueChange = onPhoneInputChange,
                                placeholder = {
                                    Text(
                                        text = "01012345678",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.textSecondary
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                shape = RoundedCornerShape(ShuttleTokens.InputRadius),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = colors.cardSurface,
                                    unfocusedContainerColor = colors.subtleSurface,
                                    focusedTextColor = colors.textPrimary,
                                    unfocusedTextColor = colors.textPrimary,
                                    focusedBorderColor = if (isValidPreview) colors.successAccent else colors.accentBlue,
                                    unfocusedBorderColor = borderHighlight,
                                    cursorColor = colors.accentBlue
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .testTag("phone_number_input")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = if (isValidPreview) {
                            if (otpChannel == "whatsapp") {
                                "رقم موبايل صحيح، اضغط متابعة لإرسال الرمز عبر واتساب الرسمي للفيومي."
                            } else {
                                "رقم موبايل صحيح، اضغط متابعة لإرسال رمز التحقق عبر SMS."
                            }
                        } else {
                            "يدعم أرقام الشبكات المصرية (010 / 011 / 012 / 015)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isValidPreview) colors.successAccent else colors.textSecondary
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "طريقة استلام رمز التحقق (OTP)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = otpChannel == "whatsapp",
                            onClick = { onOtpChannelChange("whatsapp") },
                            label = { Text("واتساب (WhatsApp)") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.cardSurface,
                                labelColor = colors.textSecondary,
                                selectedContainerColor = colors.blueTint,
                                selectedLabelColor = colors.headingInk
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = otpChannel == "whatsapp",
                                borderColor = colors.borderLight,
                                selectedBorderColor = colors.accentBlue
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("otp_channel_whatsapp_chip")
                        )
                        FilterChip(
                            selected = otpChannel == "sms",
                            onClick = { onOtpChannelChange("sms") },
                            label = { Text("رسالة نصية (SMS)") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.cardSurface,
                                labelColor = colors.textSecondary,
                                selectedContainerColor = colors.blueTint,
                                selectedLabelColor = colors.headingInk
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = otpChannel == "sms",
                                borderColor = colors.borderLight,
                                selectedBorderColor = colors.accentBlue
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("otp_channel_sms_chip")
                        )
                    }
                    if (otpChannel == "whatsapp") {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "يصل الرمز عبر WhatsApp Cloud API الرسمي لشركة الفيومي مع خيار التحويل الفوري إلى SMS عند الحاجة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    AuthErrorBanner(errorMessage = errorMessage)
                    if (isLoading) {
                        AuthLoadingStateBanner(
                            message = if (otpChannel == "whatsapp") {
                                "جاري إرسال رمز التحقق عبر واتساب..."
                            } else {
                                "جاري إرسال رمز التحقق إلى هاتفك..."
                            }
                        )
                    }
                    if (canFallbackToSms) {
                        ShuttleSecondaryButton(
                            text = "إرسال عبر رسالة نصية SMS الآن",
                            onClick = onSwitchToSmsNow,
                            enabled = !isLoading,
                            leadingIcon = Icons.AutoMirrored.Outlined.ArrowForward,
                            testTag = "phone_fallback_sms_button"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    if (shouldSuggestGoogleFallback(errorMessage)) {
                        ShuttleSecondaryButton(
                            text = "المتابعة بحساب Google الآن",
                            onClick = onSwitchToGoogle,
                            enabled = !isLoading,
                            leadingIcon = Icons.AutoMirrored.Outlined.ArrowForward,
                            testTag = "phone_fallback_google_button"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    ShuttlePrimaryButton(
                        text = "متابعة",
                        onClick = onSubmitPhone,
                        enabled = rawPhoneInput.isNotBlank(),
                        isLoading = isLoading,
                        testTag = "phone_next_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun OtpVerifyAuthContent(
    maskedPhone: String,
    otpChannel: String,
    statusNote: String?,
    otpCode: String,
    onOtpCodeChange: (String) -> Unit,
    resendSessionKey: Int,
    isLoading: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onVerifyClick: () -> Unit,
    onResendClick: () -> Unit
) {
    val colors = ShuttleTheme.colors
    var secondsRemaining by remember(resendSessionKey) { mutableIntStateOf(60) }

    LaunchedEffect(resendSessionKey) {
        secondsRemaining = 60
        while (secondsRemaining > 0) {
            delay(1000L)
            secondsRemaining--
        }
    }

    Surface(color = colors.appBackground, modifier = Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .widthIn(max = ShuttleTokens.MaxContentWidth)
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                ShuttleTopBar(
                    title = "تأكيد رقم الموبايل",
                    subtitle = "الخطوة 2 من 2",
                    onBackClick = onBack
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 22.dp)
                ) {
                    DriverWelcomeSpotCard(badgeText = "الخطوة الأخيرة للانطلاق")

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "تأكيد رقم الموبايل",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.headingInk
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = statusNote?.takeIf { it.isNotBlank() }
                            ?: if (otpChannel == "whatsapp") {
                                "أرسلنا رمز التحقق إلى تطبيق واتساب على رقمك المسجل."
                            } else {
                                "بعتنالك رمز تأكيد على رقمك لإتمام الدخول بأمان."
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (otpChannel == "whatsapp") colors.successAccent else colors.textSecondary
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.blueTintSoft,
                        border = BorderStroke(1.dp, colors.blueBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = maskedPhone,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk
                                )
                            }
                            TextButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("otp_change_phone_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "تغيير رقم الموبايل",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.accentBlue
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    Text(
                        text = "أدخل رمز التحقق (6 أرقام)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        BasicTextField(
                            value = otpCode,
                            onValueChange = onOtpCodeChange,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            cursorBrush = SolidColor(colors.accentBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("otp_code_input"),
                            decorationBox = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    repeat(6) { index ->
                                        val char = otpCode.getOrNull(index)?.toString() ?: ""
                                        val isFocused = otpCode.length == index ||
                                            (otpCode.length == 6 && index == 5)
                                        val boxBg by animateColorAsState(
                                            targetValue = if (char.isNotEmpty()) colors.blueTint else colors.subtleSurface,
                                            label = "otp_bg_$index"
                                        )
                                        val boxBorder by animateColorAsState(
                                            targetValue = if (isFocused) colors.accentBlue else colors.borderLight,
                                            label = "otp_border_$index"
                                        )
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(56.dp)
                                                .clip(RoundedCornerShape(15.dp))
                                                .background(boxBg)
                                                .border(
                                                    width = if (isFocused) 2.dp else 1.dp,
                                                    color = boxBorder,
                                                    shape = RoundedCornerShape(15.dp)
                                                )
                                        ) {
                                            Text(
                                                text = char,
                                                style = MaterialTheme.typography.titleLarge.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = colors.headingInk
                                            )
                                        }
                                    }
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (secondsRemaining > 0) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.subtleSurface,
                                border = BorderStroke(1.dp, colors.borderLight)
                            ) {
                                Text(
                                    text = "إعادة إرسال الرمز خلال $secondsRemaining ثانية",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        } else {
                            TextButton(
                                onClick = onResendClick,
                                enabled = !isLoading,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("otp_resend_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "إعادة إرسال الرمز",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.accentBlue
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    AuthErrorBanner(errorMessage = errorMessage)
                    if (isLoading) {
                        AuthLoadingStateBanner(message = "جاري التحقق من الرمز وتأمين جلستك...")
                    }
                    ShuttlePrimaryButton(
                        text = "تأكيد الرمز",
                        onClick = onVerifyClick,
                        enabled = otpCode.length == 6,
                        isLoading = isLoading,
                        testTag = "otp_verify_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthErrorBanner(errorMessage: String?) {
    if (!errorMessage.isNullOrBlank()) {
        val colors = ShuttleTheme.colors
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.errorSoft,
            border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = colors.errorAccent,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun ShuttleOutlinedAuthButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    testTag: String = "outlined_auth_button"
) {
    val colors = ShuttleTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.975f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "outlined_press_scale"
    )

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(ShuttleTokens.ButtonRadius),
        border = BorderStroke(1.dp, colors.borderLight),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = colors.subtleSurface,
            contentColor = colors.headingInk,
            disabledContainerColor = colors.appBackground,
            disabledContentColor = colors.textSecondary
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 13.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag(testTag)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = colors.accentBlue,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WelcomeFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val colors = ShuttleTheme.colors
    ShuttleCard(
        containerColor = colors.subtleSurface,
        borderColor = colors.borderLight,
        cornerRadius = 18.dp,
        padding = 12.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.blueTint)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
fun OnboardingWizardScreen(
    profile: ResidentProfile,
    isSubmitting: Boolean,
    onComplete: (
        displayName: String,
        phoneNumber: String,
        phoneVerified: Boolean,
        city: String,
        passkeyEnabled: Boolean
    ) -> Unit,
    onSkip: () -> Unit,
    onLocationGranted: () -> Unit
) {
    val context = LocalContext.current
    var stepIndex by remember { mutableIntStateOf(0) }
    var phoneInput by remember { mutableStateOf(profile.phoneNumber.orEmpty()) }
    var nameInput by remember { mutableStateOf(profile.displayName.ifBlank { "مقيم الفيومي" }) }
    var selectedCity by remember { mutableStateOf(profile.city.ifBlank { "دريم لاند" }) }
    var passkeyEnabled by remember { mutableStateOf(profile.passkeyEnabled) }
    var locationGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        locationGranted = granted
        if (granted) onLocationGranted()
        onComplete(nameInput, phoneInput, profile.phoneVerified, selectedCity, passkeyEnabled)
    }

    val totalSteps = 3

    BackHandler(enabled = stepIndex > 0) {
        stepIndex = (stepIndex - 1).coerceAtLeast(0)
    }

    val colors = ShuttleTheme.colors

    Surface(color = colors.appBackground, modifier = Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .widthIn(max = ShuttleTokens.MaxContentWidth)
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.blueTint
                        ) {
                            Text(
                                text = "الخطوة ${stepIndex + 1} من $totalSteps",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.accentBlue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (stepIndex + 1) / totalSteps.toFloat() },
                        color = colors.accentBlue,
                        trackColor = colors.blueTint,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Spacer(modifier = Modifier.height(24.dp))

                    AnimatedContent(targetState = stepIndex, label = "onboarding_step") { step ->
                        when (step) {
                            0 -> Column {
                                val hasVerifiedEmail = !profile.email.isNullOrBlank()
                                OnboardingHeader(
                                    icon = Icons.Outlined.Person,
                                    title = "إكمال الملف الشخصي",
                                    subtitle = if (hasVerifiedEmail) {
                                        "بريدك الإلكتروني مسجل وموثّق (${profile.email}). يمكنك تأكيد اسمك وإضافة رقم الهاتف اختيارياً."
                                    } else {
                                        "يرجى إدخال اسمك ورقم هاتفك الصحيح لضمان التواصل الفوري مع الكابتن وبدء الرحلات."
                                    }
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                ShuttleTextField(
                                    value = nameInput,
                                    onValueChange = { nameInput = it },
                                    label = "الاسم الكامل (إجباري)",
                                    placeholder = "الاسم الثلاثي",
                                    leadingIcon = Icons.Outlined.Person,
                                    testTag = "onboarding_name_input"
                                )
                                if (hasVerifiedEmail) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    ShuttleCard(
                                        containerColor = colors.blueTintSoft,
                                        borderColor = colors.blueBorder
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Outlined.VerifiedUser,
                                                contentDescription = null,
                                                tint = colors.accentBlue,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = "البريد الإلكتروني المرتبط بالحساب",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.textSecondary
                                                )
                                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                    Text(
                                                        text = profile.email.orEmpty(),
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                        color = colors.headingInk
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                if (profile.phoneVerified && !profile.phoneNumber.isNullOrBlank()) {
                                    ShuttleCard(
                                        containerColor = colors.successSoft,
                                        borderColor = colors.successAccent.copy(alpha = 0.35f)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                tint = colors.successAccent,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = "رقم الهاتف موثّق ومؤمّن",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = colors.textPrimary
                                                )
                                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                    Text(
                                                        text = profile.phoneNumber,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = colors.successAccent
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    ShuttleTextField(
                                        value = phoneInput,
                                        onValueChange = {
                                            phoneInput = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15)
                                        },
                                        label = if (hasVerifiedEmail) "رقم الموبايل للتواصل (اختياري)" else "رقم الموبايل للتواصل (إجباري)",
                                        placeholder = "010XXXXXXXX",
                                        leadingIcon = Icons.Outlined.Phone,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        testTag = "onboarding_phone_input"
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "المنطقة في دريم لاند",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(DreamlandCatalog.operatingAreas) { area ->
                                        val selected = area == selectedCity
                                        FilterChip(
                                            selected = selected,
                                            onClick = { selectedCity = area },
                                            label = { Text(area) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = colors.cardSurface,
                                                labelColor = colors.textSecondary,
                                                selectedContainerColor = colors.blueTint,
                                                selectedLabelColor = colors.headingInk
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selected,
                                                borderColor = colors.borderLight,
                                                selectedBorderColor = colors.accentBlue
                                            )
                                        )
                                    }
                                }
                            }

                            1 -> Column {
                                OnboardingHeader(
                                    icon = Icons.Outlined.Fingerprint,
                                    title = "إعداد مفتاح المرور والدخول السريع",
                                    subtitle = "فعّل التعرّف التلقائي الآمن عبر مدير بيانات الاعتماد لتسجيل الدخول بشكل أسرع في المرات القادمة."
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                ShuttleCard(
                                    containerColor = if (passkeyEnabled) colors.blueTint else colors.subtleSurface,
                                    borderColor = if (passkeyEnabled) colors.accentBlue else colors.borderLight
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (passkeyEnabled) colors.cardSurface else colors.blueTint)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Fingerprint,
                                                contentDescription = null,
                                                tint = colors.accentBlue,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "تفعيل الدخول السريع الآمن",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.headingInk
                                            )
                                            Text(
                                                text = "حفظ تفضيل التحقق عبر مفتاح المرور على هذا الجهاز",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textSecondary
                                            )
                                        }
                                        Switch(
                                            checked = passkeyEnabled,
                                            onCheckedChange = { passkeyEnabled = it },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = PureWhite,
                                                checkedTrackColor = colors.accentBlue
                                            )
                                        )
                                    }
                                }
                            }

                            else -> Column {
                                OnboardingHeader(
                                    icon = Icons.Outlined.LocationOn,
                                    title = "اسمح للتطبيق بالوصول لموقعك",
                                    subtitle = "علشان نقدر نحدد مكانك ونجيبلك أقرب عربية ونحسب مسارك."
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                ShuttleCard(
                                    containerColor = if (locationGranted) colors.successSoft else colors.blueTintSoft,
                                    borderColor = if (locationGranted) colors.successAccent.copy(alpha = 0.35f) else colors.blueBorder
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (locationGranted) Icons.Outlined.CheckCircle else Icons.Outlined.LocationOn,
                                            contentDescription = null,
                                            tint = if (locationGranted) colors.successAccent else colors.accentBlue,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = if (locationGranted) "تم منح صلاحية الموقع بالفعل" else "يتم استخدام الموقع فقط لتحديد نقطة الانطلاق وإظهار أقرب سيارات الفيومي.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.headingInk
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    when (stepIndex) {
                        0 -> ShuttlePrimaryButton(
                            text = "التالي",
                            onClick = { stepIndex = 1 },
                            enabled = nameInput.isNotBlank() && (profile.phoneVerified || !profile.email.isNullOrBlank() || phoneInput.isNotBlank()),
                            testTag = "onboarding_profile_next_button"
                        )

                        1 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShuttlePrimaryButton(
                                text = "متابعة",
                                onClick = {
                                    passkeyEnabled = true
                                    com.example.data.auth.BiometricAuthHelper.setQuickUnlockEnabled(context, true)
                                    stepIndex = 2
                                },
                                testTag = "onboarding_passkey_next_button"
                            )
                        }

                        else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ShuttlePrimaryButton(
                                text = if (locationGranted) "بدء استخدام الفيومي ترانسبورت" else "تفعيل الموقع",
                                onClick = {
                                    if (locationGranted) {
                                        onComplete(
                                            nameInput,
                                            phoneInput,
                                            profile.phoneVerified,
                                            selectedCity,
                                            passkeyEnabled
                                        )
                                    } else {
                                        locationLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                },
                                isLoading = isSubmitting,
                                testTag = "onboarding_location_allow_button"
                            )
                            if (!locationGranted) {
                                ShuttleSecondaryButton(
                                    text = "تخطي",
                                    onClick = {
                                        onComplete(
                                            nameInput,
                                            phoneInput,
                                            profile.phoneVerified,
                                            selectedCity,
                                            passkeyEnabled
                                        )
                                    },
                                    testTag = "onboarding_finish_without_location"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingHeader(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val colors = ShuttleTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(62.dp)
            .clip(CircleShape)
            .background(colors.blueTint)
            .border(1.5.dp, colors.blueBorder, CircleShape)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accentBlue,
            modifier = Modifier.size(30.dp)
        )
    }
    Spacer(modifier = Modifier.height(16.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        color = colors.textPrimary
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyLarge,
        color = colors.textSecondary
    )
}


@Composable
private fun TrustPillChip(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    val colors = ShuttleTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.blueTintSoft,
        border = BorderStroke(1.dp, colors.blueBorder),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colors.cardSurface)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.headingInk,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Post-login welcome screen shown right after signing in (distinct from app-launch splash).
 * Ready to play a dedicated post-login welcome audio cue when supplied.
 */
@Composable
fun PostLoginWelcomeScreen(
    onContinue: () -> Unit
) {
    val colors = ShuttleTheme.colors
    val reduceMotion = com.example.ui.components.rememberReduceMotion()
    val alphaAnim = remember { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!reduceMotion) {
            alphaAnim.animateTo(1f, animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing))
        }
        delay(2800L)
        onContinue()
    }

    Surface(
        color = colors.appBackground,
        modifier = Modifier
            .fillMaxSize()
            .alpha(alphaAnim.value)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.blueTintSoft,
                            colors.appBackground,
                            colors.blueTintSoft.copy(alpha = 0.5f)
                        )
                    )
                )
                .drawBehind {
                    drawCircle(
                        color = colors.accentBlue.copy(alpha = 0.08f),
                        radius = size.width * 0.5f,
                        center = Offset(size.width * 0.5f, size.height * 0.22f)
                    )
                    drawCircle(
                        color = colors.successAccent.copy(alpha = 0.07f),
                        radius = size.width * 0.35f,
                        center = Offset(size.width * 0.15f, size.height * 0.8f)
                    )
                }
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.widthIn(max = ShuttleTokens.MaxContentWidth)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.blueBorder),
                    shadowElevation = 4.dp
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_brand_logo_art),
                        contentDescription = "شعار الفيومي ترانسبورت",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(72.dp)
                            .padding(8.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.successAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, colors.successAccent.copy(alpha = 0.35f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = colors.successAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "تم تسجيل الدخول بنجاح",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.successAccent
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                DriverWelcomeSpotCard(badgeText = "أهلاً بك في الفيومي ترانسبورت")
                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = "نوّرت الفيومي ترانسبورت!",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.headingInk,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "رحلتك القادمة داخل دريم لاند ومحيطها جاهزة الآن بأمان ووضوح.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(26.dp))
                ShuttlePrimaryButton(
                    text = "ابدأ رحلتك",
                    onClick = onContinue,
                    leadingIcon = Icons.AutoMirrored.Outlined.ArrowForward,
                    testTag = "post_login_welcome_continue"
                )
            }
        }
    }
}


@Composable
private fun DriverChoiceAuthContent(
    onBack: () -> Unit,
    onJoinUsClick: () -> Unit,
    onExistingDriverClick: () -> Unit
) {
    val colors = ShuttleTheme.colors
    Surface(color = colors.appBackground, modifier = Modifier.fillMaxSize()) {
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(colors.blueTintSoft, colors.appBackground, colors.appBackground)
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = ShuttleTokens.MaxContentWidth)
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                ShuttleTopBar(
                    title = "وضع السائق",
                    subtitle = "بوابة الكباتن المعتمدة",
                    onBackClick = onBack
                )

                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        // Sleek Captain Hero Banner
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(colors.headingInk, colors.accentBlue)
                                    )
                                )
                                .drawBehind {
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.08f),
                                        radius = size.height * 0.85f,
                                        center = Offset(size.width * 0.08f, size.height * 0.15f)
                                    )
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.06f),
                                        radius = size.height * 0.55f,
                                        center = Offset(size.width * 0.88f, size.height * 0.95f)
                                    )
                                }
                                .padding(18.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(alpha = 0.16f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DirectionsBus,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "بوابة كباتن الفيومي",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "اختر طريقة الدخول المناسبة حسب حالة حسابك لدى الإدارة.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.86f)
                                    )
                                }
                            }
                        }

                        DriverWelcomeSpotCard(badgeText = "كابتن معتمد في دريم لاند")

                        // Existing Driver Card
                        ShuttleCard(
                            containerColor = colors.cardSurface,
                            borderColor = colors.blueBorder,
                            cornerRadius = 22.dp,
                            padding = 18.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.blueTint)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.VerifiedUser,
                                            contentDescription = null,
                                            tint = colors.accentBlue,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "سائق مسجل ومعتمد مسبقاً",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.headingInk
                                        )
                                        Text(
                                            text = "ادخل برقم هاتفك أو بريدك الإلكتروني المسجل لاستعادة ملفك ومركبتك.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                                ShuttlePrimaryButton(
                                    text = "أنا بالفعل سائق",
                                    onClick = onExistingDriverClick,
                                    leadingIcon = Icons.Outlined.DirectionsBus,
                                    testTag = "driver_existing_login_button"
                                )
                            }
                        }

                        // Join Us Card
                        ShuttleCard(
                            containerColor = colors.blueTintSoft,
                            borderColor = colors.accentBlue.copy(alpha = 0.45f),
                            cornerRadius = 22.dp,
                            padding = 18.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.cardSurface)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Person,
                                            contentDescription = null,
                                            tint = colors.accentBlue,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "سائق جديد؟ انضم لفريقنا",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.headingInk
                                        )
                                        Text(
                                            text = "قدّم طلب انضمام وارفَع مستنداتك لمراجعتها وتفعيل حسابك بسرعة.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    listOf("١. البيانات", "٢. المستندات", "٣. التفعيل").forEach { stepLabel ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = colors.cardSurface,
                                            border = BorderStroke(1.dp, colors.blueBorder),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = stepLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = colors.headingInk,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                                ShuttleSecondaryButton(
                                    text = "انضم إلينا",
                                    onClick = onJoinUsClick,
                                    leadingIcon = Icons.AutoMirrored.Outlined.ArrowForward,
                                    testTag = "driver_join_us_button"
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.cardSurface,
                        border = BorderStroke(1.dp, colors.borderLight),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = colors.accentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "لا ينشئ دخول السائق الموجود أي طلب جديد، ويتم التحقق عبر رقم الهاتف أو حساب Google المسجل.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DriverPhoneEntryAuthContent(
    rawPhoneInput: String,
    onPhoneInputChange: (String) -> Unit,
    confirmName: String,
    onConfirmNameChange: (String) -> Unit,
    otpChannel: String,
    onOtpChannelChange: (String) -> Unit,
    canFallbackToSms: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onGoogleDriverLoginClick: () -> Unit,
    onSwitchToSmsNow: () -> Unit,
    onSubmitPhone: () -> Unit
) {
    val colors = ShuttleTheme.colors
    val isValidPreview = EgyptPhoneValidator.normalizeToE164(rawPhoneInput) != null
    val borderHighlight by animateColorAsState(
        targetValue = if (isValidPreview) colors.successAccent else colors.borderLight,
        label = "driver_phone_border_color"
    )

    Surface(color = colors.appBackground, modifier = Modifier.fillMaxSize()) {
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(colors.blueTintSoft, colors.appBackground, colors.appBackground)
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = ShuttleTokens.MaxContentWidth)
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                ShuttleTopBar(
                    title = "دخول السائق الموجود",
                    subtitle = "الخطوة 1 من 2",
                    onBackClick = onBack
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    // Step indicator pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LinearProgressIndicator(
                            progress = { 0.5f },
                            color = colors.accentBlue,
                            trackColor = colors.blueBorder.copy(alpha = 0.45f),
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.blueTint,
                            border = BorderStroke(1.dp, colors.blueBorder)
                        ) {
                            Text(
                                text = "1 / 2",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.accentBlue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    DriverWelcomeSpotCard(badgeText = "توثيق رقم السائق المسجل")

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "أهلاً كابتن الفيومي",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.headingInk
                        )
                        Text(
                            text = "أدخل رقم هاتفك المسجل لدى الإدارة لإرسال رمز التحقق وفتح حسابك الحالي.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }

                    ShuttleCard(
                        containerColor = colors.cardSurface,
                        borderColor = colors.blueBorder.copy(alpha = 0.8f),
                        cornerRadius = 22.dp,
                        padding = 16.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "رقم الموبايل المسجل",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.headingInk
                            )

                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(ShuttleTokens.InputRadius),
                                        color = colors.blueTint,
                                        border = BorderStroke(1.dp, colors.blueBorder),
                                        modifier = Modifier.height(56.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        ) {
                                            Text(
                                                text = "EG  +20",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = colors.headingInk
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    OutlinedTextField(
                                        value = rawPhoneInput,
                                        onValueChange = onPhoneInputChange,
                                        placeholder = {
                                            Text(
                                                text = "01012345678",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = colors.textSecondary
                                            )
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        textStyle = MaterialTheme.typography.titleMedium.copy(
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        shape = RoundedCornerShape(ShuttleTokens.InputRadius),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = colors.cardSurface,
                                            unfocusedContainerColor = colors.subtleSurface,
                                            focusedTextColor = colors.textPrimary,
                                            unfocusedTextColor = colors.textPrimary,
                                            focusedBorderColor = if (isValidPreview) colors.successAccent else colors.accentBlue,
                                            unfocusedBorderColor = borderHighlight,
                                            cursorColor = colors.accentBlue
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 56.dp)
                                            .testTag("driver_phone_input")
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = confirmName,
                                onValueChange = onConfirmNameChange,
                                label = { Text("الاسم المسجل (اختياري للتأكيد)") },
                                placeholder = { Text("مثال: أحمد محمد") },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = colors.accentBlue
                                    )
                                },
                                shape = RoundedCornerShape(ShuttleTokens.InputRadius),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = colors.cardSurface,
                                    unfocusedContainerColor = colors.subtleSurface,
                                    focusedTextColor = colors.textPrimary,
                                    unfocusedTextColor = colors.textPrimary,
                                    focusedBorderColor = colors.accentBlue,
                                    unfocusedBorderColor = colors.borderLight,
                                    cursorColor = colors.accentBlue
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("driver_confirm_name_input")
                            )

                            Text(
                                text = "طريقة استلام الرمز للكابتن",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.headingInk
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilterChip(
                                    selected = otpChannel == "whatsapp",
                                    onClick = { onOtpChannelChange("whatsapp") },
                                    label = { Text("واتساب (WhatsApp)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = colors.cardSurface,
                                        labelColor = colors.textSecondary,
                                        selectedContainerColor = colors.blueTint,
                                        selectedLabelColor = colors.headingInk
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("driver_otp_channel_whatsapp_chip")
                                )
                                FilterChip(
                                    selected = otpChannel == "sms",
                                    onClick = { onOtpChannelChange("sms") },
                                    label = { Text("رسالة نصية (SMS)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = colors.cardSurface,
                                        labelColor = colors.textSecondary,
                                        selectedContainerColor = colors.blueTint,
                                        selectedLabelColor = colors.headingInk
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("driver_otp_channel_sms_chip")
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "لا يمكن تغيير رقم السائق من هذه الشاشة؛ في حال تغيير الرقم يرجى مراجعة الإدارة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = colors.cardSurface,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        AuthErrorBanner(errorMessage = errorMessage)
                        if (isLoading) {
                            AuthLoadingStateBanner(
                                message = if (otpChannel == "whatsapp") {
                                    "جاري إرسال رمز واتساب لرقم السائق..."
                                } else {
                                    "جاري إرسال رمز التحقق لرقم السائق..."
                                }
                            )
                        }
                        if (canFallbackToSms) {
                            ShuttleSecondaryButton(
                                text = "إرسال عبر رسالة نصية SMS الآن",
                                onClick = onSwitchToSmsNow,
                                enabled = !isLoading,
                                leadingIcon = Icons.AutoMirrored.Outlined.ArrowForward,
                                testTag = "driver_phone_fallback_sms_button"
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        ShuttlePrimaryButton(
                            text = "إرسال رمز التحقق",
                            onClick = onSubmitPhone,
                            enabled = rawPhoneInput.isNotBlank(),
                            isLoading = isLoading,
                            testTag = "driver_phone_next_button"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onGoogleDriverLoginClick,
                            enabled = !isLoading,
                            shape = RoundedCornerShape(ShuttleTokens.ButtonRadius),
                            border = BorderStroke(1.dp, colors.blueBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = colors.subtleSurface,
                                contentColor = colors.headingInk
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("driver_existing_google_login_button")
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_google_g),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "دخول الكابتن بالبريد الإلكتروني (Google)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DriverOtpVerifyAuthContent(
    maskedPhone: String,
    otpChannel: String,
    statusNote: String?,
    otpCode: String,
    onOtpCodeChange: (String) -> Unit,
    resendSessionKey: Int,
    isLoading: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onVerifyClick: () -> Unit,
    onResendClick: () -> Unit
) {
    val colors = ShuttleTheme.colors
    var secondsRemaining by remember(resendSessionKey) { mutableIntStateOf(60) }

    LaunchedEffect(resendSessionKey) {
        secondsRemaining = 60
        while (secondsRemaining > 0) {
            delay(1000L)
            secondsRemaining--
        }
    }

    Surface(color = colors.appBackground, modifier = Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .widthIn(max = ShuttleTokens.MaxContentWidth)
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                ShuttleTopBar(
                    title = "تأكيد دخول السائق",
                    subtitle = "الخطوة 2 من 2",
                    onBackClick = onBack
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                ) {
                    DriverWelcomeSpotCard(badgeText = "التحقق الآمن من حساب الكابتن")

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "أدخل رمز التحقق",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.headingInk
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = statusNote?.takeIf { it.isNotBlank() }
                            ?: if (otpChannel == "whatsapp") {
                                "تم إرسال رمز مكوّن من 6 أرقام إلى واتساب الخاص بك."
                            } else {
                                "تم إرسال رمز مكوّن من 6 أرقام إلى رقمك المسجل."
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (otpChannel == "whatsapp") colors.successAccent else colors.textSecondary
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.blueTintSoft,
                        border = BorderStroke(1.dp, colors.blueBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = maskedPhone,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk
                                )
                            }
                            TextButton(
                                onClick = onBack,
                                enabled = !isLoading
                            ) {
                                Text("تعديل الرقم", color = colors.accentBlue)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        BasicTextField(
                            value = otpCode,
                            onValueChange = onOtpCodeChange,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            cursorBrush = SolidColor(colors.accentBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("driver_otp_input"),
                            decorationBox = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    repeat(6) { index ->
                                        val char = otpCode.getOrNull(index)?.toString() ?: ""
                                        val isFocused = otpCode.length == index ||
                                            (otpCode.length == 6 && index == 5)
                                        val boxBg by animateColorAsState(
                                            targetValue = if (char.isNotEmpty()) colors.blueTint else colors.subtleSurface,
                                            label = "driver_otp_bg_$index"
                                        )
                                        val boxBorder by animateColorAsState(
                                            targetValue = if (isFocused) colors.accentBlue else colors.borderLight,
                                            label = "driver_otp_border_$index"
                                        )
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(56.dp)
                                                .clip(RoundedCornerShape(15.dp))
                                                .background(boxBg)
                                                .border(
                                                    width = if (isFocused) 2.dp else 1.dp,
                                                    color = boxBorder,
                                                    shape = RoundedCornerShape(15.dp)
                                                )
                                        ) {
                                            Text(
                                                text = char,
                                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                                color = colors.headingInk
                                            )
                                        }
                                    }
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (secondsRemaining > 0) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.subtleSurface,
                                border = BorderStroke(1.dp, colors.borderLight)
                            ) {
                                Text(
                                    text = "إعادة إرسال الرمز خلال $secondsRemaining ثانية",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        } else {
                            TextButton(
                                onClick = onResendClick,
                                enabled = !isLoading,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("driver_otp_resend_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "إعادة إرسال الرمز",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.accentBlue
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    AuthErrorBanner(errorMessage = errorMessage)
                    if (isLoading) {
                        AuthLoadingStateBanner(message = "جاري التحقق من الرمز وربط ملف السائق...")
                    }
                    ShuttlePrimaryButton(
                        text = "تأكيد ودخول السائق",
                        onClick = onVerifyClick,
                        enabled = otpCode.length == 6,
                        isLoading = isLoading,
                        testTag = "driver_otp_verify_button"
                    )
                }
            }
        }
    }
}

@Composable
fun DeviceLockedScreen(
    identifier: String,
    lockedDeviceLabel: String,
    lockedAtMillis: Long,
    isChecking: Boolean,
    errorMessage: String?,
    onRetryVerify: () -> Unit,
    onSignOut: () -> Unit
) {
    val colors = ShuttleTheme.colors
    Surface(
        color = colors.appBackground,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("device_locked_screen")
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
            ShuttleCard(
                containerColor = colors.cardSurface,
                borderColor = colors.errorAccent.copy(alpha = 0.35f),
                cornerRadius = 24.dp,
                padding = 22.dp,
                modifier = Modifier.widthIn(max = ShuttleTokens.MaxContentWidth)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(colors.errorSoft)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "حساب مرتبط بجهاز آخر",
                            tint = colors.errorAccent,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = "هذا الحساب مرتبط بجهاز آخر",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.headingInk,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "حمايةً لحسابك، يُسمح بالدخول من جهاز واحد فقط. تواصل مع الإدارة لفك ارتباط الجهاز السابق قبل الدخول من هذا الهاتف.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    ShuttleCard(
                        containerColor = colors.subtleSurface,
                        borderColor = colors.borderLight,
                        cornerRadius = 16.dp,
                        padding = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (identifier.isNotBlank()) {
                                Text(
                                    text = "الحساب: $identifier",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk
                                )
                            }
                            Text(
                                text = "الجهاز المربوط حالياً: ${lockedDeviceLabel.ifBlank { "جهاز آخر مسجل" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            if (lockedAtMillis > 0L) {
                                val formatted = java.text.SimpleDateFormat("dd/MM/yyyy - HH:mm", java.util.Locale.forLanguageTag("ar-EG"))
                                    .format(java.util.Date(lockedAtMillis))
                                Text(
                                    text = "وقت الربط: $formatted",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                    if (!errorMessage.isNullOrBlank()) {
                        AuthErrorBanner(errorMessage = errorMessage)
                    }
                    ShuttlePrimaryButton(
                        text = "إعادة التحقق الآن",
                        onClick = onRetryVerify,
                        isLoading = isChecking,
                        leadingIcon = Icons.Outlined.Refresh,
                        testTag = "device_locked_retry_button"
                    )
                    ShuttleSecondaryButton(
                        text = "تسجيل الخروج",
                        onClick = onSignOut,
                        enabled = !isChecking,
                        testTag = "device_locked_sign_out_button"
                    )
                }
            }
        }
    }
}


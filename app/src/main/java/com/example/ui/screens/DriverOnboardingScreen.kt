package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.model.DriverApplication
import com.example.data.model.DreamlandCatalog
import com.example.data.model.RideBooking
import com.example.data.model.RideStatus
import com.example.data.model.ResidentProfile
import com.example.ui.components.FourBoxBluePinInput
import com.example.ui.components.ShuttleCard
import com.example.ui.components.ShuttlePrimaryButton
import com.example.ui.components.ShuttleSecondaryButton
import com.example.ui.components.ShuttleTextField
import com.example.ui.components.ShuttleTokens
import com.example.ui.components.ShuttleTopBar
import com.example.ui.components.VehicleColorCatalog
import com.example.ui.components.VehicleColorPreviewImage
import com.example.ui.theme.LightBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme
import com.example.ui.theme.SoftBlue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

private enum class DriverDocSlot {
    SELFIE,
    ID_FRONT,
    ID_BACK,
    CRIMINAL_RECORD,
    DRIVER_LICENSE
}

private data class CountryPhoneSpec(
    val code: String,
    val label: String,
    val localLength: Int,
    val prefixes: List<String>
)

private val DRIVER_COUNTRY_CODES = listOf(
    CountryPhoneSpec("+20", "مصر 🇪🇬", 11, listOf("010", "011", "012", "015")),
    CountryPhoneSpec("+966", "السعودية 🇸🇦", 9, listOf("05", "5")),
    CountryPhoneSpec("+971", "الإمارات 🇦🇪", 9, listOf("05", "5")),
    CountryPhoneSpec("+974", "قطر 🇶🇦", 8, listOf("3", "5", "6", "7")),
    CountryPhoneSpec("+965", "الكويت 🇰🇼", 8, listOf("5", "6", "9")),
    CountryPhoneSpec("+973", "البحرين 🇧🇭", 8, listOf("3", "6", "9")),
    CountryPhoneSpec("+968", "عمان 🇴🇲", 8, listOf("7", "9")),
    CountryPhoneSpec("+212", "المغرب 🇲🇦", 9, listOf("6", "7")),
    CountryPhoneSpec("+213", "الجزائر 🇩🇿", 9, listOf("5", "6", "7")),
    CountryPhoneSpec("+216", "تونس 🇹🇳", 8, listOf("2", "4", "5", "9"))
)

private val ARABIC_MONTHS = listOf(
    1 to "يناير (1)",
    2 to "فبراير (2)",
    3 to "مارس (3)",
    4 to "أبريل (4)",
    5 to "مايو (5)",
    6 to "يونيو (6)",
    7 to "يوليو (7)",
    8 to "أغسطس (8)",
    9 to "سبتمبر (9)",
    10 to "أكتوبر (10)",
    11 to "نوفمبر (11)",
    12 to "ديسمبر (12)"
)

private const val FIXED_VEHICLE_MODEL = com.example.ui.components.FIXED_SUZUKI_VEHICLE_MODEL
private val ALLOWED_VEHICLE_COLORS = VehicleColorCatalog.options.map { it.wireValue }

private fun createCameraOutputUri(context: Context, slot: DriverDocSlot): Uri {
    val dir = File(context.filesDir, "driver_kyc").apply { mkdirs() }
    val file = File(dir, "${slot.name.lowercase()}_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun validateNationalIdWithBirthDate(
    nationalId: String,
    birthDay: Int?,
    birthMonth: Int?,
    birthYear: Int?
): String? {
    if (nationalId.isEmpty()) return null
    if (nationalId.length != 14) {
        return "الرقم القومي يجب أن يكون 14 رقماً بالضبط (${nationalId.length}/14)"
    }
    if (nationalId[0] != '2' && nationalId[0] != '3') {
        return "الرقم القومي المصري يجب أن يبدأ بـ 2 أو 3"
    }
    if (birthDay != null && birthMonth != null && birthYear != null) {
        val expectedCentury = if (birthYear >= 2000) '3' else '2'
        val yy = (birthYear % 100).toString().padStart(2, '0')
        val mm = birthMonth.toString().padStart(2, '0')
        val dd = birthDay.toString().padStart(2, '0')
        val expectedPrefix = "$expectedCentury$yy$mm$dd"
        if (!nationalId.startsWith(expectedPrefix)) {
            return "الرقم القومي لا يتطابق مع تاريخ الميلاد المختار"
        }
    }
    return null
}

private fun validateLocalPhone(localDigits: String, spec: CountryPhoneSpec): String? {
    if (localDigits.isEmpty()) return null
    if (localDigits.length != spec.localLength) {
        return "رقم الهاتف لـ ${spec.label} يجب أن يكون ${spec.localLength} رقماً (${localDigits.length}/${spec.localLength})"
    }
    if (spec.prefixes.none { localDigits.startsWith(it) }) {
        return "يجب أن يبدأ الرقم بـ ${spec.prefixes.joinToString(" أو ")}"
    }
    return null
}

@Composable
fun DriverOnboardingScreen(
    profile: ResidentProfile?,
    existingApplication: DriverApplication?,
    isSubmitting: Boolean,
    driverRides: List<RideBooking> = emptyList(),
    isDriverOnline: Boolean = false,
    canToggleDriverOnline: Boolean = true,
    onToggleDriverOnline: (Boolean) -> Unit = {},
    onStartTrip: (RideBooking, String) -> Unit = { _, _ -> },
    onCollectFare: (RideBooking) -> Unit = {},
    onSubmitApplication: (DriverApplication) -> Unit,
    onSwitchToRider: () -> Unit,
    onBack: () -> Unit,
    showDemoButton: Boolean = false,
    onOpenLocalDriverDemo: () -> Unit = {}
) {
    val colors = ShuttleTheme.colors
    val context = LocalContext.current
    val isLockedSubmitted = existingApplication != null

    var stepIndex by rememberSaveable { mutableIntStateOf(0) }

    var firstName by rememberSaveable { mutableStateOf("") }
    var fatherName by rememberSaveable { mutableStateOf("") }
    var grandfatherName by rememberSaveable { mutableStateOf("") }
    var familyName by rememberSaveable { mutableStateOf("") }

    var birthDay by rememberSaveable { mutableStateOf<Int?>(null) }
    var birthMonth by rememberSaveable { mutableStateOf<Int?>(null) }
    var birthYear by rememberSaveable { mutableStateOf<Int?>(null) }

    var nationalId by rememberSaveable { mutableStateOf("") }
    var selectedCountryIndex by rememberSaveable { mutableIntStateOf(0) }
    val selectedCountry = DRIVER_COUNTRY_CODES[selectedCountryIndex.coerceIn(DRIVER_COUNTRY_CODES.indices)]
    var localPhone by rememberSaveable(profile?.phoneNumber) {
        mutableStateOf(
            profile?.phoneNumber.orEmpty()
                .removePrefix("+20")
                .filter(Char::isDigit)
                .take(11)
        )
    }

    var vehicleColor by rememberSaveable { mutableStateOf("") }
    var plateNumber by rememberSaveable { mutableStateOf("") }
    var fleetNumber by rememberSaveable { mutableStateOf("") }

    var selfieUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var idFrontUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var idBackUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var criminalRecordUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var driverLicenseUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    var activeSlot by rememberSaveable { mutableStateOf(DriverDocSlot.SELFIE) }
    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var cameraErrorText by rememberSaveable { mutableStateOf<String?>(null) }

    val assignUriToSlot: (DriverDocSlot, Uri) -> Unit = { slot, uri ->
        when (slot) {
            DriverDocSlot.SELFIE -> selfieUri = uri
            DriverDocSlot.ID_FRONT -> idFrontUri = uri
            DriverDocSlot.ID_BACK -> idBackUri = uri
            DriverDocSlot.CRIMINAL_RECORD -> criminalRecordUri = uri
            DriverDocSlot.DRIVER_LICENSE -> driverLicenseUri = uri
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCameraUri
        pendingCameraUri = null
        if (success && captured != null) {
            cameraErrorText = null
            assignUriToSlot(activeSlot, captured)
        }
    }

    val launchCameraForSlot: (DriverDocSlot) -> Unit = { slot ->
        activeSlot = slot
        val outputUri = createCameraOutputUri(context, slot)
        pendingCameraUri = outputUri
        cameraLauncher.launch(outputUri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraErrorText = null
            launchCameraForSlot(activeSlot)
        } else {
            cameraErrorText = "يرجى السماح بصلاحية الكاميرا لالتقاط الصورة المطلوبة"
        }
    }

    val requestCameraCapture: (DriverDocSlot) -> Unit = { slot ->
        activeSlot = slot
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            launchCameraForSlot(slot)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            assignUriToSlot(activeSlot, uri)
        }
    }

    BackHandler {
        if (!isLockedSubmitted && stepIndex > 0) {
            stepIndex -= 1
        } else {
            onBack()
        }
    }

    val nationalIdError = remember(nationalId, birthDay, birthMonth, birthYear) {
        validateNationalIdWithBirthDate(nationalId, birthDay, birthMonth, birthYear)
    }
    val phoneError = remember(localPhone, selectedCountry) {
        validateLocalPhone(localPhone, selectedCountry)
    }
    val isBirthDateComplete = birthDay != null && birthMonth != null && birthYear != null
    val formattedBirthDate = if (isBirthDateComplete) {
        "${birthYear}-${birthMonth.toString().padStart(2, '0')}-${birthDay.toString().padStart(2, '0')}"
    } else ""

    val isPersonalStepValid = firstName.trim().length >= 2 &&
        fatherName.trim().length >= 2 &&
        grandfatherName.trim().length >= 2 &&
        familyName.trim().length >= 2 &&
        isBirthDateComplete &&
        nationalId.length == 14 &&
        nationalIdError == null &&
        localPhone.length == selectedCountry.localLength &&
        phoneError == null &&
        selfieUri != null

    val areAllDocsCaptured = idFrontUri != null &&
        idBackUri != null &&
        criminalRecordUri != null &&
        driverLicenseUri != null

    val isPlateValid = com.example.ui.components.isValidEgyptianPlate(plateNumber)

    val isVehicleStepValid = vehicleColor in ALLOWED_VEHICLE_COLORS && isPlateValid

    Scaffold(
        containerColor = colors.appBackground,
        topBar = {
            ShuttleTopBar(
                title = "بوابة الشريك السائق",
                subtitle = if (isLockedSubmitted) "متابعة حالة الطلب (مُرسل للمراجعة)" else "الخطوة ${stepIndex + 1} من 4",
                onBackClick = {
                    if (!isLockedSubmitted && stepIndex > 0) stepIndex -= 1 else onBack()
                }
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
                    .imePadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                if (showDemoButton) {
                    ShuttleSecondaryButton(
                        text = "تجربة لوحة السائق بدون تسجيل دخول",
                        onClick = onOpenLocalDriverDemo
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                if (isLockedSubmitted && existingApplication != null) {
                    DriverApplicationStatusView(
                        application = existingApplication,
                        driverRides = driverRides,
                        isDriverOnline = isDriverOnline,
                        canToggleDriverOnline = canToggleDriverOnline,
                        onToggleDriverOnline = onToggleDriverOnline,
                        onStartTrip = onStartTrip,
                        onCollectFare = onCollectFare,
                        onSwitchToRider = onSwitchToRider
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { (stepIndex + 1) / 4f },
                        color = colors.accentBlue,
                        trackColor = colors.blueTint,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    if (cameraErrorText != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.errorSoft,
                            border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = cameraErrorText.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.errorAccent
                                )
                                TextButton(onClick = {
                                    context.startActivity(
                                        Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.fromParts("package", context.packageName, null)
                                        }
                                    )
                                }) { Text("فتح إعدادات الصلاحيات", color = colors.accentBlue) }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    ) {
                        AnimatedContent(targetState = stepIndex, label = "driver_onboarding_step") { step ->
                            when (step) {
                                0 -> DriverWelcomeBenefitsStep()
                                1 -> DriverPersonalInfoStep(
                                    firstName = firstName,
                                    onFirstNameChange = { firstName = it },
                                    fatherName = fatherName,
                                    onFatherNameChange = { fatherName = it },
                                    grandfatherName = grandfatherName,
                                    onGrandfatherNameChange = { grandfatherName = it },
                                    familyName = familyName,
                                    onFamilyNameChange = { familyName = it },
                                    birthDay = birthDay,
                                    birthMonth = birthMonth,
                                    birthYear = birthYear,
                                    onBirthDayChange = { birthDay = it },
                                    onBirthMonthChange = { birthMonth = it },
                                    onBirthYearChange = { birthYear = it },
                                    nationalId = nationalId,
                                    onNationalIdChange = { nationalId = it.filter(Char::isDigit).take(14) },
                                    nationalIdError = nationalIdError,
                                    selectedCountry = selectedCountry,
                                    onSelectCountry = { spec ->
                                    selectedCountryIndex = DRIVER_COUNTRY_CODES.indexOf(spec).coerceAtLeast(0)
                                        localPhone = localPhone.take(spec.localLength)
                                    },
                                    localPhone = localPhone,
                                    onLocalPhoneChange = { input ->
                                        localPhone = input.filter(Char::isDigit).take(selectedCountry.localLength)
                                    },
                                    phoneError = phoneError,
                                    selfieUri = selfieUri,
                                    onCaptureSelfie = { requestCameraCapture(DriverDocSlot.SELFIE) }
                                )
                                2 -> DriverDocumentsStep(
                                    idFrontUri = idFrontUri,
                                    idBackUri = idBackUri,
                                    criminalUri = criminalRecordUri,
                                    licenseUri = driverLicenseUri,
                                    onCaptureIdFront = { requestCameraCapture(DriverDocSlot.ID_FRONT) },
                                    onGalleryIdFront = {
                                        activeSlot = DriverDocSlot.ID_FRONT
                                        galleryPicker.launch(arrayOf("image/*"))
                                    },
                                    onCaptureIdBack = { requestCameraCapture(DriverDocSlot.ID_BACK) },
                                    onGalleryIdBack = {
                                        activeSlot = DriverDocSlot.ID_BACK
                                        galleryPicker.launch(arrayOf("image/*"))
                                    },
                                    onCaptureCriminal = { requestCameraCapture(DriverDocSlot.CRIMINAL_RECORD) },
                                    onGalleryCriminal = {
                                        activeSlot = DriverDocSlot.CRIMINAL_RECORD
                                        galleryPicker.launch(arrayOf("image/*"))
                                    },
                                    onCaptureLicense = { requestCameraCapture(DriverDocSlot.DRIVER_LICENSE) },
                                    onGalleryLicense = {
                                        activeSlot = DriverDocSlot.DRIVER_LICENSE
                                        galleryPicker.launch(arrayOf("image/*"))
                                    }
                                )
                                else -> DriverVehicleStep(
                                    vehicleColor = vehicleColor,
                                    onVehicleColorChange = { vehicleColor = it },
                                    plateNumber = plateNumber,
                                    onPlateNumberChange = { plateNumber = it },
                                    fleetNumber = fleetNumber,
                                    onFleetNumberChange = { fleetNumber = it.filter(Char::isDigit).take(4) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    when (stepIndex) {
                        0 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShuttlePrimaryButton(
                                text = "ابدأ التسجيل كسائق الآن",
                                onClick = { stepIndex = 1 },
                                testTag = "driver_start_registration_button"
                            )
                            TextButton(
                                onClick = onSwitchToRider,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text("العودة لوضع الراكب", color = colors.textSecondary)
                            }
                        }
                        1 -> ShuttlePrimaryButton(
                            text = if (isPersonalStepValid) {
                                "التالي: المستندات الرسمية"
                            } else {
                                "أكمل البيانات وصورة الكاميرا للمتابعة"
                            },
                            onClick = { stepIndex = 2 },
                            enabled = isPersonalStepValid,
                            testTag = "driver_personal_next_button"
                        )
                        2 -> ShuttlePrimaryButton(
                            text = if (areAllDocsCaptured) {
                                "التالي: بيانات السيارة"
                            } else {
                                "ارفع الـ 4 مستندات الإلزامية للمتابعة"
                            },
                            onClick = { stepIndex = 3 },
                            enabled = areAllDocsCaptured,
                            testTag = "driver_docs_next_button"
                        )
                        else -> ShuttlePrimaryButton(
                            text = "إرسال الطلب نهائياً للمراجعة",
                            onClick = {
                                val fullPhone = "${selectedCountry.code}$localPhone"
                                onSubmitApplication(
                                    DriverApplication(
                                        firstName = firstName.trim(),
                                        fatherName = fatherName.trim(),
                                        grandfatherName = grandfatherName.trim(),
                                        familyName = familyName.trim(),
                                        birthDate = formattedBirthDate,
                                        nationalId = nationalId,
                                        phoneNumber = fullPhone,
                                        vehicleType = "سيارة",
                                        vehicleModel = FIXED_VEHICLE_MODEL,
                                        vehicleColor = vehicleColor,
                                        plateNumber = plateNumber.trim(),
                                        fleetNumber = fleetNumber.trim(),
                                        profilePhotoUrl = selfieUri?.toString(),
                                        idFrontUrl = idFrontUri?.toString(),
                                        idBackUrl = idBackUri?.toString(),
                                        criminalRecordUrl = criminalRecordUri?.toString(),
                                        licenseUrl = driverLicenseUri?.toString()
                                    )
                                )
                            },
                            enabled = isVehicleStepValid && areAllDocsCaptured && isPersonalStepValid,
                            isLoading = isSubmitting,
                            testTag = "driver_submit_button"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DriverWelcomeBenefitsStep() {
    val colors = ShuttleTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ShuttleTokens.NavyHeaderGradient)
                    .drawBehind {
                        drawCircle(
                            color = LightBlue.copy(alpha = 0.16f),
                            radius = size.minDimension * 0.55f,
                            center = Offset(size.width * 0.15f, size.height * 0.2f)
                        )
                    }
                    .padding(18.dp)
            ) {
                Column {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PureWhite.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = "شريك سائق الفيومي",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "قد معنا بسيارتك داخل دريم لاند",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "دخل مضمون، رحلات متواصلة، وحماية كاملة لكابتن الفيومي ترانسبورت.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftBlue
                    )
                }
            }
        }

        ShuttleCard(
            containerColor = colors.blueTintSoft,
            borderColor = colors.blueBorder,
            cornerRadius = 16.dp,
            padding = 14.dp
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.TwoWheeler,
                    contentDescription = null,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "التسجيل متاح لسيارات سوزوكي إسبريسو فقط (أزرق أو رمادي) — بدون دراجات نارية.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.headingInk
                )
            }
        }

        DriverBenefitCard(
            icon = Icons.Outlined.Payments,
            title = "أجر ثابت ومضمون",
            subtitle = "تعريفة اتحاد شاغلي دريم لاند الرسمية واضحة دون مساومة."
        )
        DriverBenefitCard(
            icon = Icons.Outlined.AccessTime,
            title = "مرونة كاملة في الشيفتات",
            subtitle = "اختر ساعات العمل المناسبة لك داخل الكمبوند ومول مصر."
        )
        DriverBenefitCard(
            icon = Icons.Outlined.Shield,
            title = "أمان وموثوقية 100%",
            subtitle = "مراجعة دقيقة للمستندات وحماية شاملة طوال الرحلات."
        )
    }
}

@Composable
private fun DriverBenefitCard(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val colors = ShuttleTheme.colors
    ShuttleCard(
        containerColor = colors.subtleSurface,
        borderColor = colors.borderLight,
        cornerRadius = 16.dp,
        padding = 14.dp
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.blueTint)
            ) {
                Icon(icon, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
        }
    }
}

@Composable
private fun DriverPersonalInfoStep(
    firstName: String,
    onFirstNameChange: (String) -> Unit,
    fatherName: String,
    onFatherNameChange: (String) -> Unit,
    grandfatherName: String,
    onGrandfatherNameChange: (String) -> Unit,
    familyName: String,
    onFamilyNameChange: (String) -> Unit,
    birthDay: Int?,
    birthMonth: Int?,
    birthYear: Int?,
    onBirthDayChange: (Int) -> Unit,
    onBirthMonthChange: (Int) -> Unit,
    onBirthYearChange: (Int) -> Unit,
    nationalId: String,
    onNationalIdChange: (String) -> Unit,
    nationalIdError: String?,
    selectedCountry: CountryPhoneSpec,
    onSelectCountry: (CountryPhoneSpec) -> Unit,
    localPhone: String,
    onLocalPhoneChange: (String) -> Unit,
    phoneError: String?,
    selfieUri: Uri?,
    onCaptureSelfie: () -> Unit
) {
    val maxBirthYear = remember { Calendar.getInstance().get(Calendar.YEAR) - 21 }
    val years = remember(maxBirthYear) { (maxBirthYear downTo 1950).toList() }

    val colors = ShuttleTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "البيانات الشخصية والصورة بالكاميرا",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.headingInk
        )

        // Camera-only selfie capture (no gallery!)
        ShuttleCard(
            onClick = onCaptureSelfie,
            containerColor = if (selfieUri != null) colors.successSoft else colors.blueTintSoft,
            borderColor = if (selfieUri != null) colors.successAccent.copy(alpha = 0.5f) else colors.blueBorder,
            cornerRadius = 18.dp,
            padding = 14.dp
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                val thumb = rememberUriThumbnail(selfieUri)
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = "الصورة الشخصية",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(colors.blueTint)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CameraAlt,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selfieUri != null) "تم التقاط صورتك بالكاميرا ✓" else "التقط صورة شخصية واضحة بالكاميرا",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (selfieUri != null) colors.successAccent else colors.headingInk
                    )
                    Text(
                        text = "إلزامي بالكاميرا المباشرة فقط (لا يمكن الاختيار من المعرض)",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShuttleTextField(
                value = firstName,
                onValueChange = onFirstNameChange,
                label = "الاسم الأول",
                placeholder = "أحمد",
                leadingIcon = Icons.Outlined.Person,
                modifier = Modifier.weight(1f)
            )
            ShuttleTextField(
                value = fatherName,
                onValueChange = onFatherNameChange,
                label = "اسم الأب",
                placeholder = "محمود",
                leadingIcon = Icons.Outlined.Person,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShuttleTextField(
                value = grandfatherName,
                onValueChange = onGrandfatherNameChange,
                label = "اسم الجد",
                placeholder = "حسن",
                leadingIcon = Icons.Outlined.Person,
                modifier = Modifier.weight(1f)
            )
            ShuttleTextField(
                value = familyName,
                onValueChange = onFamilyNameChange,
                label = "اسم العائلة",
                placeholder = "الفيومي",
                leadingIcon = Icons.Outlined.Person,
                modifier = Modifier.weight(1f)
            )
        }

        // Split Birth Date: Day / Month / Year
        Text(
            text = "تاريخ الميلاد (العمر 21 سنة فأكثر)",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.headingInk
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            DropdownSelectorChip(
                label = "اليوم",
                selectedText = birthDay?.toString() ?: "اليوم",
                options = (1..31).map { it to it.toString() },
                onSelect = onBirthDayChange,
                modifier = Modifier.weight(0.9f)
            )
            DropdownSelectorChip(
                label = "الشهر",
                selectedText = ARABIC_MONTHS.firstOrNull { it.first == birthMonth }?.second ?: "الشهر",
                options = ARABIC_MONTHS,
                onSelect = onBirthMonthChange,
                modifier = Modifier.weight(1.3f)
            )
            DropdownSelectorChip(
                label = "السنة",
                selectedText = birthYear?.toString() ?: "السنة",
                options = years.map { it to it.toString() },
                onSelect = onBirthYearChange,
                modifier = Modifier.weight(1.0f)
            )
        }

        // National ID (14 digits exact)
        Column {
            ShuttleTextField(
                value = nationalId,
                onValueChange = onNationalIdChange,
                label = "الرقم القومي (14 رقم بالضبط)",
                placeholder = "29506150101234",
                leadingIcon = Icons.Outlined.Badge,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            if (nationalIdError != null) {
                Text(
                    text = nationalIdError,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.errorAccent,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
            }
        }

        // Phone with Country Code + exact length validation
        Text(
            text = "رقم الهاتف",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.headingInk
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                DropdownSelectorChip(
                    label = "الدولة",
                    selectedText = "${selectedCountry.code} ${selectedCountry.label.substringAfter(" ")}",
                    options = DRIVER_COUNTRY_CODES.map { it to "${it.label} (${it.code})" },
                    onSelect = onSelectCountry,
                    modifier = Modifier.weight(0.95f)
                )
                ShuttleTextField(
                    value = localPhone,
                    onValueChange = onLocalPhoneChange,
                    placeholder = if (selectedCountry.code == "+20") "01012345678" else "رقم الهاتف",
                    leadingIcon = Icons.Outlined.Phone,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.weight(1.6f)
                )
            }
        }
        if (phoneError != null) {
            Text(
                text = phoneError,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.errorAccent,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

@Composable
private fun <T> DropdownSelectorChip(
    label: String,
    selectedText: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShuttleTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(14.dp),
            color = colors.subtleSurface,
            border = BorderStroke(1.dp, colors.borderLight),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                    Text(
                        text = selectedText,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(colors.cardSurface)
        ) {
            options.forEach { (value, display) ->
                DropdownMenuItem(
                    text = { Text(display, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun DriverDocumentsStep(
    idFrontUri: Uri?,
    idBackUri: Uri?,
    criminalUri: Uri?,
    licenseUri: Uri?,
    onCaptureIdFront: () -> Unit,
    onGalleryIdFront: () -> Unit,
    onCaptureIdBack: () -> Unit,
    onGalleryIdBack: () -> Unit,
    onCaptureCriminal: () -> Unit,
    onGalleryCriminal: () -> Unit,
    onCaptureLicense: () -> Unit,
    onGalleryLicense: () -> Unit
) {
    val colors = ShuttleTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "المستندات الرسمية المطلوبة (4 مستندات إلزامية)",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.headingInk
        )
        Text(
            text = "صوّر المستندات بالكاميرا مباشرة لضمان الوضوح، أو استخدم المعرض إذا كانت محفوظة مسبقاً.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
        DocumentCameraCard(
            title = "1. صورة البطاقة الشخصية (وش)",
            subtitle = "الوجه الأمامي للبطاقة سارية الصلاحية",
            uri = idFrontUri,
            icon = Icons.Outlined.Badge,
            onCameraClick = onCaptureIdFront,
            onGalleryClick = onGalleryIdFront
        )
        DocumentCameraCard(
            title = "2. صورة البطاقة الشخصية (ظهر)",
            subtitle = "الوجه الخلفي للبطاقة واضح البيانات",
            uri = idBackUri,
            icon = Icons.Outlined.Badge,
            onCameraClick = onCaptureIdBack,
            onGalleryClick = onGalleryIdBack
        )
        DocumentCameraCard(
            title = "3. صورة الفيش والتشبيه",
            subtitle = "صحيفة حالة جنائية سارية موجهة للشركة",
            uri = criminalUri,
            icon = Icons.Outlined.VerifiedUser,
            onCameraClick = onCaptureCriminal,
            onGalleryClick = onGalleryCriminal
        )
        DocumentCameraCard(
            title = "4. صورة رخصة القيادة",
            subtitle = "رخصة قيادة سارية واضحة البيانات",
            uri = licenseUri,
            icon = Icons.Outlined.DirectionsCar,
            onCameraClick = onCaptureLicense,
            onGalleryClick = onGalleryLicense
        )
    }
}

@Composable
private fun DocumentCameraCard(
    title: String,
    subtitle: String,
    uri: Uri?,
    icon: ImageVector,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit
) {
    val colors = ShuttleTheme.colors
    val uploaded = uri != null
    val thumb = rememberUriThumbnail(uri)
    ShuttleCard(
        containerColor = if (uploaded) colors.successSoft else colors.subtleSurface,
        borderColor = if (uploaded) colors.successAccent.copy(alpha = 0.45f) else colors.borderLight,
        cornerRadius = 18.dp,
        padding = 14.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCameraClick)
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.blueTint)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (uploaded) "تم التصوير بنجاح • اضغط لإعادة التصوير" else subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uploaded) colors.successAccent else colors.textSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (uploaded) colors.cardSurface else colors.accentBlue
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (uploaded) Icons.Outlined.CheckCircle else Icons.Outlined.CameraAlt,
                            contentDescription = null,
                            tint = if (uploaded) colors.successAccent else PureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (uploaded) "تغيير" else "كاميرا",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (uploaded) colors.successAccent else PureWhite
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onGalleryClick)
                    .padding(vertical = 4.dp, horizontal = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = null,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "أو اختيار من المعرض (لو غير متاح للتصوير الآن)",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accentBlue
                )
            }
        }
    }
}

@Composable
private fun DriverVehicleStep(
    vehicleColor: String,
    onVehicleColorChange: (String) -> Unit,
    plateNumber: String,
    onPlateNumberChange: (String) -> Unit,
    fleetNumber: String,
    onFleetNumberChange: (String) -> Unit
) {
    val colors = ShuttleTheme.colors
    var showPlatePicker by remember { mutableStateOf(false) }

    if (showPlatePicker) {
        com.example.ui.components.EgyptianPlatePickerDialog(
            initialPlate = plateNumber,
            onDismiss = { showPlatePicker = false },
            onConfirm = { formatted ->
                onPlateNumberChange(formatted)
                showPlatePicker = false
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = "بيانات السيارة المعتمدة",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.headingInk
        )

        // Fixed Locked Vehicle Model (Suzuki S-Presso only)
        ShuttleCard(
            containerColor = colors.blueTintSoft,
            borderColor = colors.blueBorder,
            cornerRadius = 16.dp,
            padding = 14.dp
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.cardSurface)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DirectionsCar,
                        contentDescription = null,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "نوع السيارة المعتمد (ثابت)",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                    Text(
                        text = FIXED_VEHICLE_MODEL,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = "ثابت",
                    tint = colors.accentBlue,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Visual Car Color Picker (with real vehicle color images)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "اختر لون العربية",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.headingInk
            )
            VehicleColorCatalog.options.chunked(2).forEach { rowColors ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    rowColors.forEach { option ->
                        val selected = vehicleColor == option.wireValue
                        Surface(
                            onClick = { onVehicleColorChange(option.wireValue) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) colors.blueTint else colors.subtleSurface,
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.accentBlue else colors.borderLight),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("onboarding_color_${option.wireValue}")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                            ) {
                                VehicleColorPreviewImage(
                                    colorName = option.wireValue,
                                    contentDescription = option.displayLabel,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(62.dp)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(13.dp)
                                            .clip(CircleShape)
                                            .background(option.swatchColor)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = option.displayLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) colors.headingInk else colors.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Text(
                text = "ملاحظة: يتم تأكيد اللون واعتماد البيانات من الإدارة عند المراجعة.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }

        // Egyptian License Plate Custom Picker: 2-4 Arabic letters + 3-4 numbers
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "لوحة المرور المصرية (2 إلى 4 حروف + 3 أو 4 أرقام)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.headingInk
            )
            Text(
                text = "اضغط على اللوحة لفتح أداة تكوين الحروف والأرقام المصرية بدقة.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            com.example.ui.components.EgyptianPlatePreviewCard(
                plateNumber = plateNumber,
                onClick = { showPlatePicker = true },
                testTag = "onboarding_egyptian_plate_trigger"
            )
        }

        ShuttleTextField(
            value = fleetNumber,
            onValueChange = onFleetNumberChange,
            label = "رقم العربية بالأسطول (إن وجد)",
            placeholder = "مثال: 12",
            leadingIcon = Icons.Outlined.DirectionsCar,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
    }
}

@Composable
private fun rememberUriThumbnail(uri: Uri?): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = uri) {
        value = if (uri == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }
    return bitmap
}

@Composable
private fun DriverApplicationStatusView(
    application: DriverApplication,
    driverRides: List<RideBooking>,
    isDriverOnline: Boolean,
    canToggleDriverOnline: Boolean,
    onToggleDriverOnline: (Boolean) -> Unit,
    onStartTrip: (RideBooking, String) -> Unit,
    onCollectFare: (RideBooking) -> Unit,
    onSwitchToRider: () -> Unit
) {
    val colors = ShuttleTheme.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        ShuttleCard(
            containerColor = colors.blueTint,
            borderColor = colors.blueBorder,
            cornerRadius = 20.dp,
            padding = 16.dp
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(colors.cardSurface)
                ) {
                    Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(26.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (application.status == "approved") "تم تفعيل حساب الكابتن" else "طلبك قيد المراجعة",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                    Text(
                        text = "تم إرسال بياناتك ومستنداتك للإدارة ولا يمكن تعديلها بعد الإرسال. سيتواصل معك الإدارة خلال 24 ساعة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }

        if (application.status == "approved") {
            ShuttlePrimaryButton(
                text = if (isDriverOnline) "إيقاف استقبال الرحلات" else "ابدأ استقبال الرحلات",
                onClick = { onToggleDriverOnline(!isDriverOnline) },
                enabled = canToggleDriverOnline
            )
            var pinInput by remember { mutableStateOf("") }
            driverRides.filter { it.statusEnum in setOf(RideStatus.ASSIGNED, RideStatus.ARRIVED, RideStatus.IN_PROGRESS) }
                .forEach { ride ->
                    ShuttleCard(containerColor = colors.subtleSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${ride.statusEnum.arabicLabel} • ${ride.fareEgp.toInt()} ج.م", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                            Text("من ${ride.pickupName} إلى ${ride.destinationName}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            if (ride.statusEnum == RideStatus.ASSIGNED && ride.driverLat != null && ride.driverLng != null) {
                                val km = DreamlandCatalog.haversineKm(ride.driverLat, ride.driverLng, ride.pickupLat, ride.pickupLng)
                                Text("المتبقي ${(km * 1000).toInt()} متر • ${kotlin.math.max(1, (km * 2.5).toInt())} د تقريباً", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                            if (ride.statusEnum == RideStatus.ARRIVED) {
                                FourBoxBluePinInput(
                                    pin = pinInput,
                                    onPinChange = { pinInput = it }
                                )
                                ShuttlePrimaryButton(
                                    text = "بدء الرحلة",
                                    onClick = { onStartTrip(ride, pinInput) },
                                    enabled = pinInput.length == 4
                                )
                            } else if (ride.statusEnum == RideStatus.IN_PROGRESS) {
                                ShuttlePrimaryButton(text = "تحصيل ${ride.fareEgp.toInt()} ج.م نقداً وإنهاء الرحلة", onClick = { onCollectFare(ride) })
                            }
                        }
                    }
                }
        }

        ShuttleCard(containerColor = colors.subtleSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "ملخص البيانات المرسلة (مقفلة للمراجعة)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    text = "الاسم: ${application.firstName} ${application.fatherName} ${application.grandfatherName} ${application.familyName}".trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                if (application.birthDate.isNotBlank()) {
                    Text(
                        text = "تاريخ الميلاد: ${application.birthDate}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                Text(
                    text = "الرقم القومي: ${application.nationalId}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Text(
                    text = "الهاتف: ${application.phoneNumber}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Text(
                    text = "السيارة: ${application.vehicleModel} (${application.vehicleColor.ifBlank { "—" }}) • لوحة: ${application.plateNumber}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        ShuttlePrimaryButton(
            text = "العودة لوضع الراكب",
            onClick = onSwitchToRider
        )
    }
}

package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.provider.Settings
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.auth.BiometricAuthHelper
import com.example.data.auth.signOut
import com.example.data.audio.AppSoundPlayer
import com.example.data.location.DriverLocationService
import com.example.data.location.GoogleMapsSearchService
import com.example.data.model.RideStatus
import com.example.data.notifications.ShuttleNotificationHelper
import com.example.data.repository.ShuttleRepository
import com.example.data.rtc.AgoraVoiceCallManager
import com.example.data.safety.SafetyAudioRecorder
import com.example.ui.components.DrawerRoute
import com.example.ui.components.PostRideRatingDialog
import com.example.ui.components.ShuttleSideDrawerOverlay
import com.example.ui.components.ShuttleToastBanner
import com.example.ui.components.VoiceCallControlDialog
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.WelcomeVideoSplashScreen
import com.example.ui.screens.CityPickerSheet
import com.example.ui.screens.DriverOnboardingScreen
import com.example.ui.screens.DriverPortalScreen
import com.example.ui.screens.MainMapScreen
import com.example.ui.screens.LocalDriverDemoScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingWizardScreen
import com.example.ui.screens.RideHistoryScreen
import com.example.ui.screens.SafetyCenterScreen
import com.example.ui.screens.SafetyTopicDetailScreen
import com.example.ui.screens.SavedAddressesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.PostLoginWelcomeScreen
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.screens.WelcomeIntroScreen
import com.example.ui.theme.AlFayoumiTheme
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.ShuttleTheme
import com.example.ui.viewmodel.ShuttleViewModel
import com.example.ui.viewmodel.UiState
import com.example.data.audio.AppSoundCue
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.Granularity
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object ShuttleRoutes {
    const val MAP = "map"
    const val RIDE_HISTORY = "ride_history"
    const val SAVED_ADDRESSES = "saved_addresses"
    const val NOTIFICATIONS = "notifications"
    const val SAFETY = "safety"
    const val SAFETY_TOPIC = "safety_topic/{topicId}"
    const val SETTINGS = "settings"
    const val DRIVER_PORTAL = "driver_portal"
    const val ADMIN_DASHBOARD = "admin_dashboard"

    fun safetyTopic(topicId: String) = "safety_topic/$topicId"
}

private const val APP_UI_PREFERENCES = "alfayoumi_app_ui"
private const val INTRO_COMPLETED_KEY = "intro_completed"
private const val THEME_MODE_KEY = "app_theme_mode"

class MainActivity : FragmentActivity() {
    private var whatsappCoexistenceCallbackStatus by mutableStateOf<String?>(null)

    private fun handleAppIntent(incomingIntent: Intent?) {
        val data = incomingIntent?.data ?: return
        if (data.scheme == "elfayomy" && data.host == "whatsapp-coexistence") {
            whatsappCoexistenceCallbackStatus = data.getQueryParameter("status") ?: "success"
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAppIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleAppIntent(intent)
        setContent {
            val context = LocalContext.current
            val prefs = remember(context) {
                context.getSharedPreferences(APP_UI_PREFERENCES, Context.MODE_PRIVATE)
            }
            var themeMode by remember {
                mutableStateOf(AppThemeMode.fromWire(prefs.getString(THEME_MODE_KEY, null)))
            }
            val isDarkTheme = when (themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            DisposableEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }
            val onSelectThemeMode: (AppThemeMode) -> Unit = remember(prefs) {
                { mode ->
                    themeMode = mode
                    prefs.edit().putString(THEME_MODE_KEY, mode.wireValue).apply()
                }
            }
            AlFayoumiTheme(darkTheme = isDarkTheme) {
                AppContent(
                    themeMode = themeMode,
                    onSelectThemeMode = onSelectThemeMode,
                    whatsappCallbackStatus = whatsappCoexistenceCallbackStatus,
                    onConsumeWhatsappCallback = { whatsappCoexistenceCallbackStatus = null }
                )
            }
        }
        // Pre-warm Maps SDK renderer after first frame settles during splash screen
        window.decorView.post {
            runCatching {
                MapsInitializer.initialize(applicationContext, MapsInitializer.Renderer.LATEST, null)
            }
        }
    }
}

@Composable
fun AppContent(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    whatsappCallbackStatus: String? = null,
    onConsumeWhatsappCallback: () -> Unit = {}
) {
    var showSplash by remember { mutableStateOf(true) }
    var splashVideoFinished by remember { mutableStateOf(false) }
    var splashAudioFinished by remember { mutableStateOf(false) }
    var showPostLoginWelcome by remember { mutableStateOf(false) }
    var pendingDriverRouteAfterAuth by remember { mutableStateOf(false) }
    var showLocalDriverDemo by remember { mutableStateOf(false) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    val context = LocalContext.current
    var showIntro by remember(context) {
        mutableStateOf(user == null)
    }
    val finishIntro = {
        context.getSharedPreferences(APP_UI_PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(INTRO_COMPLETED_KEY, true)
            .apply()
        showIntro = false
    }

    LaunchedEffect(Unit) {
        // Welcome audio no longer blocks splash dismissal; animated splash finishes in ~1.75s
        splashAudioFinished = true
    }

    LaunchedEffect(splashVideoFinished) {
        if (splashVideoFinished) {
            showSplash = false
            AppSoundPlayer.release()
        }
    }

    DisposableEffect(Unit) {
        onDispose { AppSoundPlayer.release() }
    }
    var biometricUnlocked by remember(user?.uid) {
        mutableStateOf(
            user == null ||
                !BiometricAuthHelper.isQuickUnlockEnabled(context) ||
                !BiometricAuthHelper.isBiometricAvailable(context)
        )
    }

    LaunchedEffect(user?.uid, showSplash, biometricUnlocked) {
        if (!showSplash && user != null && !biometricUnlocked) {
            val activity = context as? FragmentActivity
            if (activity != null) {
                BiometricAuthHelper.authenticate(
                    activity = activity,
                    onSuccess = { biometricUnlocked = true },
                    onError = { /* User can retry via button */ }
                )
            } else {
                biometricUnlocked = true
            }
        }
    }

    if (showLocalDriverDemo && BuildConfig.DEBUG) {
        LocalDriverDemoScreen(onBack = { showLocalDriverDemo = false })
    } else when {
        showSplash -> WelcomeVideoSplashScreen(onVideoFinished = { splashVideoFinished = true })
        user == null && showIntro -> WelcomeIntroScreen(onComplete = finishIntro)
        user == null -> {
            WelcomeAuthScreen(
                onAuthSuccess = {
                    pendingDriverRouteAfterAuth = false
                    currentUser = Firebase.auth.currentUser
                    showPostLoginWelcome = true
                },
                onExistingDriverAuthSuccess = {
                    pendingDriverRouteAfterAuth = true
                    currentUser = Firebase.auth.currentUser
                    showPostLoginWelcome = false
                },
                onJoinDriverAfterAuth = {
                    pendingDriverRouteAfterAuth = true
                    currentUser = Firebase.auth.currentUser
                    showPostLoginWelcome = false
                },
                onOpenLocalDriverDemo = { showLocalDriverDemo = true }
            )
        }
        showPostLoginWelcome -> {
            PostLoginWelcomeScreen(
                onContinue = { showPostLoginWelcome = false }
            )
        }
        !biometricUnlocked -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(ShuttleTheme.colors.appBackground)
                    .statusBarsPadding()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 32.dp)) {
                    com.example.ui.components.ShuttlePrimaryButton(
                        text = "فتح التطبيق بالبصمة أو الوجه",
                        onClick = {
                            val activity = context as? FragmentActivity
                            if (activity != null) {
                                BiometricAuthHelper.authenticate(
                                    activity = activity,
                                    onSuccess = { biometricUnlocked = true },
                                    onError = {}
                                )
                            } else {
                                biometricUnlocked = true
                            }
                        }
                    )
                    if (BuildConfig.DEBUG) {
                        Spacer(Modifier.height(10.dp))
                        com.example.ui.components.ShuttleSecondaryButton(
                            text = "تجربة السائق بدون دخول",
                            onClick = { showLocalDriverDemo = true }
                        )
                    }
                }
            }
        }
        else -> {
            key(user.uid) {
                AuthenticatedShuttleRoot(
                    user = user,
                    themeMode = themeMode,
                    onSelectThemeMode = onSelectThemeMode,
                    initialRoute = if (pendingDriverRouteAfterAuth) ShuttleRoutes.DRIVER_PORTAL else ShuttleRoutes.MAP,
                    onConsumeInitialRoute = { pendingDriverRouteAfterAuth = false },
                    onOpenLocalDriverDemo = { showLocalDriverDemo = true }
                )
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun AuthenticatedShuttleRoot(
    user: FirebaseUser,
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    initialRoute: String = ShuttleRoutes.MAP,
    onConsumeInitialRoute: () -> Unit = {},
    onOpenLocalDriverDemo: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val shuttleRepository = remember(context) {
        val databaseId = context.getString(R.string.firestore_database_id)
        ShuttleRepository(FirebaseFirestore.getInstance(databaseId), context.applicationContext)
    }
    val platformConfigRepository = remember(context) {
        val databaseId = context.getString(R.string.firestore_database_id)
        com.example.data.repository.PlatformConfigRepository(FirebaseFirestore.getInstance(databaseId))
    }
    DisposableEffect(platformConfigRepository) {
        platformConfigRepository.startPublicListeners()
        onDispose {
            platformConfigRepository.stopPublicListeners()
            platformConfigRepository.stopAdminListeners()
        }
    }

    val viewModel: ShuttleViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                ShuttleViewModel(
                    repository = shuttleRepository,
                    currentUserId = user.uid,
                    initialDisplayName = user.displayName ?: "مقيم الفيومي",
                    initialEmail = user.email,
                    initialPhoneNumber = user.phoneNumber
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val ridesState by viewModel.ridesState.collectAsStateWithLifecycle()
    val addressesState by viewModel.addressesState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val bookingState by viewModel.bookingState.collectAsStateWithLifecycle()
    val fleetCars by viewModel.fleetCars.collectAsStateWithLifecycle()
    val driverAppState by viewModel.driverApplicationState.collectAsStateWithLifecycle()
    val driverRides by viewModel.driverRidesState.collectAsStateWithLifecycle()
    val driverProfile by viewModel.driverProfileState.collectAsStateWithLifecycle()
    val driverVehicles by viewModel.driverVehiclesState.collectAsStateWithLifecycle()
    val adminVehicleRequests by viewModel.adminVehicleRequestsState.collectAsStateWithLifecycle()
    val fleetDrivers by viewModel.fleetDriversState.collectAsStateWithLifecycle()
    val searchingRides by viewModel.searchingRidesState.collectAsStateWithLifecycle()
    val searchingRidesError by viewModel.searchingRidesErrorState.collectAsStateWithLifecycle()
    val declinedRideIds by viewModel.declinedRideIdsState.collectAsStateWithLifecycle()
    val driverOnline by viewModel.driverOnlineState.collectAsStateWithLifecycle()
    val driverMapRecenterTrigger by viewModel.driverMapRecenterTrigger.collectAsStateWithLifecycle()
    val activeRideMessages by viewModel.activeRideMessagesState.collectAsStateWithLifecycle()
    val unreadChatCount by viewModel.unreadChatCountState.collectAsStateWithLifecycle()
    val chatError by viewModel.chatErrorState.collectAsStateWithLifecycle()
    val isSendingChat by viewModel.isSendingChatMessageState.collectAsStateWithLifecycle()
    val ridePendingRating by viewModel.ridePendingRating.collectAsStateWithLifecycle()
    val deviceLockState by viewModel.deviceLockState.collectAsStateWithLifecycle()
    var pendingEnableDriverTracking by rememberSaveable { mutableStateOf(false) }
    var permissionHelpText by remember { mutableStateOf<String?>(null) }

    val audioRecorder = remember(context) { SafetyAudioRecorder(context.applicationContext) }
    val voiceCallManager = remember(context) { AgoraVoiceCallManager(context.applicationContext) }
    val voiceCallState by voiceCallManager.callState.collectAsStateWithLifecycle()
    var activeVoiceCallTarget by remember { mutableStateOf<Triple<String, String, Int>?>(null) }
    DisposableEffect(voiceCallManager) {
        onDispose { voiceCallManager.destroy() }
    }
    var isAudioRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableLongStateOf(0L) }
    var activeRecordingRideId by remember { mutableStateOf("") }
    var activeRecordingRideOwnerId by remember { mutableStateOf("") }
    var activeRecordingAutoStarted by remember { mutableStateOf(false) }

    LaunchedEffect(user.uid) {
        viewModel.verifyDeviceBinding()
        viewModel.retryPendingSafetyUploads(audioRecorder)
    }

    val stopAndSaveAudioRecording: (String, String, Boolean) -> Unit = remember(audioRecorder, viewModel, user.uid) {
        { rideId, ownerUid, discardOnly ->
            if (audioRecorder.isRecording) {
                val targetRideId = rideId.ifBlank { activeRecordingRideId }
                val targetOwnerId = ownerUid.ifBlank { activeRecordingRideOwnerId }
                if (discardOnly) {
                    audioRecorder.discardRecording()
                    isAudioRecording = false
                    recordingSeconds = 0L
                    activeRecordingRideId = ""
                    activeRecordingRideOwnerId = ""
                    activeRecordingAutoStarted = false
                } else {
                    val recorded = audioRecorder.stopRecording()
                    isAudioRecording = false
                    recordingSeconds = 0L
                    activeRecordingRideId = ""
                    activeRecordingRideOwnerId = ""
                    activeRecordingAutoStarted = false
                    if (recorded != null) {
                        viewModel.saveAndUploadSafetyAudioRecording(
                            recorder = audioRecorder,
                            rideId = targetRideId,
                            file = recorded.file,
                            durationSeconds = recorded.durationSeconds,
                            rideOwnerUserId = targetOwnerId
                        )
                    }
                }
            }
        }
    }

    val startAudioRecordingForRide: (String, String, Boolean) -> Unit = remember(audioRecorder, viewModel) {
        { rideId, ownerUid, autoStarted ->
            if (!audioRecorder.isRecording) {
                val res = audioRecorder.startRecording(rideId)
                if (res.isSuccess) {
                    isAudioRecording = true
                    activeRecordingRideId = rideId
                    activeRecordingRideOwnerId = ownerUid
                    activeRecordingAutoStarted = autoStarted
                    recordingSeconds = 0L
                    viewModel.notifyRideRecordingStarted(rideId)
                } else {
                    viewModel.showToast("تعذر بدء التسجيل الصوتي، تأكد من صلاحية الميكروفون", isError = true)
                }
            }
        }
    }

    var pendingRecordRideId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRecordOwnerId by rememberSaveable { mutableStateOf("") }
    var pendingRecordAutoStarted by rememberSaveable { mutableStateOf(false) }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val rideIdToStart = pendingRecordRideId
        val ownerToStart = pendingRecordOwnerId
        val autoToStart = pendingRecordAutoStarted
        pendingRecordRideId = null
        pendingRecordOwnerId = ""
        pendingRecordAutoStarted = false
        if (granted && rideIdToStart != null) {
            startAudioRecordingForRide(rideIdToStart, ownerToStart, autoToStart)
        } else if (!granted) {
            permissionHelpText = "الميكروفون مطلوب لتسجيل بلاغ الأمان أثناء الرحلة. يمكنك تفعيل الصلاحية من إعدادات التطبيق."
        }
    }

    val toggleAudioRecording: (String, String, Boolean) -> Unit = { rideId, ownerUid, isRiderSide ->
        if (audioRecorder.isRecording) {
            stopAndSaveAudioRecording(rideId, ownerUid, false)
            if (isRiderSide && rideId.isNotBlank() && rideId != "manual") {
                viewModel.disableRideSafetyRecordingByRider(rideId)
            }
        } else {
            val hasAudioPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasAudioPerm) {
                startAudioRecordingForRide(rideId, ownerUid, false)
            } else {
                pendingRecordRideId = rideId
                pendingRecordOwnerId = ownerUid
                pendingRecordAutoStarted = false
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    LaunchedEffect(isAudioRecording) {
        while (isAudioRecording) {
            recordingSeconds = audioRecorder.elapsedSeconds()
            delay(1000L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (audioRecorder.isRecording) {
                audioRecorder.stopRecording()
            }
        }
    }

    val checkLocationPermission = {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }

    var hasLocationPermission by remember { mutableStateOf(checkLocationPermission()) }
    var pendingCenterPickupOnGrant by rememberSaveable { mutableStateOf(false) }
    var locationRequestGeneration by remember { mutableIntStateOf(0) }
    val newestAppliedLocationTime = remember { java.util.concurrent.atomic.AtomicLong(0L) }
    val mainHandler = remember(context) { android.os.Handler(Looper.getMainLooper()) }

    val fetchCurrentLocation: (Boolean) -> Unit = remember(context, viewModel) {
        locationFetch@{ centerAsPickup ->
            val generation = ++locationRequestGeneration
            val granted = checkLocationPermission()
            hasLocationPermission = granted
            if (granted) {
                fun reportFailure(message: String) {
                    if (generation == locationRequestGeneration && centerAsPickup) {
                        viewModel.showToast(message, true)
                    }
                }
                fun applyLocation(loc: android.location.Location, minimumAccuracyMeters: Float): Boolean {
                    val ageMs = System.currentTimeMillis() - loc.time
                    val valid = loc.latitude.isFinite() && loc.longitude.isFinite() &&
                        loc.latitude in -90.0..90.0 && loc.longitude in -180.0..180.0 &&
                        loc.accuracy.isFinite() && loc.accuracy in 0f..minimumAccuracyMeters &&
                        ageMs in 0..45_000L
                    if (!valid || generation != locationRequestGeneration) return false
                    while (true) {
                        val previousTime = newestAppliedLocationTime.get()
                        if (loc.time < previousTime) return false
                        if (newestAppliedLocationTime.compareAndSet(previousTime, loc.time)) break
                    }
                    viewModel.updateLiveGpsLocation(
                        lat = loc.latitude,
                        lng = loc.longitude,
                        centerAsPickup = centerAsPickup
                    )
                    if (centerAsPickup) {
                        val targetLat = loc.latitude
                        val targetLng = loc.longitude
                        scope.launch {
                            val resolved = GoogleMapsSearchService.reverseGeocode(context, targetLat, targetLng)
                            if (generation == locationRequestGeneration) {
                                viewModel.setResolvedGpsPickup(resolved)
                                viewModel.showToast("تم تحديد موقعك: ${resolved.name}")
                            }
                        }
                    }
                    return true
                }
                val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
                val gpsEnabled = runCatching {
                    locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                        locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
                }.getOrDefault(true)
                if (!gpsEnabled) {
                    reportFailure("خدمات الموقع مغلقة. فعّل GPS أو اختر نقطة الانطلاق يدوياً من الخريطة.")
                    return@locationFetch
                }
                val fusedClient = LocationServices.getFusedLocationProviderClient(context)
                val nowMs = System.currentTimeMillis()
                // Only accept cached lastLocation if it is recent (< 45s) and accurate (<= 65m)
                fusedClient.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null && nowMs - loc.time in 0..45_000L) applyLocation(loc, 65f)
                }
                val cts = CancellationTokenSource()
                val currentRequest = CurrentLocationRequest.Builder()
                    .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                    .setGranularity(Granularity.GRANULARITY_FINE)
                    .setMaxUpdateAgeMillis(10_000L)
                    .setDurationMillis(8_000L)
                    .build()
                fusedClient.getCurrentLocation(currentRequest, cts.token)
                    .addOnSuccessListener { loc ->
                        if (loc != null && applyLocation(loc, 250f)) {
                            cts.cancel()
                        } else {
                            // Fallback: request a fresh single high-accuracy GPS update
                            val singleRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
                                .setGranularity(Granularity.GRANULARITY_FINE)
                                .setMaxUpdates(1)
                                .setDurationMillis(8_000L)
                                .build()
                            val completed = java.util.concurrent.atomic.AtomicBoolean(false)
                            var fallbackCallback: LocationCallback? = null
                            val timeout = Runnable {
                                if (completed.compareAndSet(false, true)) {
                                    fallbackCallback?.let(fusedClient::removeLocationUpdates)
                                    reportFailure("تعذر تحديد موقعك الآن. جرّب مرة أخرى أو اختر نقطة الانطلاق يدوياً من الخريطة.")
                                }
                            }
                            fallbackCallback = object : LocationCallback() {
                                override fun onLocationResult(result: LocationResult) {
                                    val fresh = result.lastLocation
                                    if (fresh != null && applyLocation(fresh, 250f)) {
                                        completed.set(true)
                                        mainHandler.removeCallbacks(timeout)
                                        fusedClient.removeLocationUpdates(this)
                                    }
                                }
                            }
                            fusedClient.requestLocationUpdates(
                                singleRequest,
                                checkNotNull(fallbackCallback),
                                Looper.getMainLooper()
                            ).addOnFailureListener {
                                if (completed.compareAndSet(false, true)) {
                                    reportFailure("تعذر الوصول إلى GPS. اختر نقطة الانطلاق يدوياً من الخريطة أو أعد المحاولة.")
                                }
                            }
                            mainHandler.postDelayed(timeout, 10_000L)
                        }
                    }
                    .addOnFailureListener { error ->
                        android.util.Log.w("LocationFlow", "getCurrentLocation failed; requesting one fresh fix", error)
                        if (generation == locationRequestGeneration) {
                            reportFailure("تعذر تحديد موقعك حالياً. تأكد من تفعيل الموقع أو اختر نقطة الانطلاق يدوياً.")
                        }
                    }
            } else if (centerAsPickup) {
                permissionHelpText = "صلاحية الموقع غير مفعّلة. اسمح للتطبيق بالوصول للموقع، أو اختر نقطة الانطلاق يدوياً من الخريطة."
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) {
            fetchCurrentLocation(pendingCenterPickupOnGrant)
            viewModel.showToast("تم تفعيل تحديد الموقع المباشر (GPS)")
            if (pendingEnableDriverTracking) {
                viewModel.setDriverOnline(true)
            }
        } else {
            permissionHelpText = "الموقع مطلوب لتحديد نقطة الالتقاط وتشغيل متابعة الرحلة للكابتن. يمكنك تفعيل الصلاحية من إعدادات التطبيق."
        }
        pendingCenterPickupOnGrant = false
        pendingEnableDriverTracking = false
    }

    // Initial one-shot GPS fix (continuous updates run only during active rides)

    LaunchedEffect(Unit) {
        fetchCurrentLocation(false)
    }

    // Auto-dismiss toast banner
    LaunchedEffect(bookingState.toastMessage) {
        if (!bookingState.toastMessage.isNullOrBlank()) {
            delay(3200L)
            viewModel.dismissToast()
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val rides = (ridesState as? UiState.Success)?.data.orEmpty()
    val addresses = (addressesState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val unreadCount = notifications.count { !it.read }

    val activeRide = remember(rides) {
        rides.firstOrNull {
            it.statusEnum == RideStatus.SEARCHING ||
                it.statusEnum == RideStatus.NO_DRIVERS_AVAILABLE ||
                it.statusEnum == RideStatus.ASSIGNED ||
                it.statusEnum == RideStatus.ARRIVED ||
                it.statusEnum == RideStatus.IN_PROGRESS
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) viewModel.showToast("يمكن تفعيل إشعارات الرحلات من إعدادات التطبيق")
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                // Allow initial Activity SurfaceSyncGroup transaction to complete before dialog overlay
                delay(800L)
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.rideAlertEvents.collect { (title, body) ->
            val notifId = (System.currentTimeMillis() % 100000L).toInt()
            if (title.startsWith("رسالة جديدة")) {
                ShuttleNotificationHelper.showChatNotification(
                    context = context,
                    notificationId = notifId,
                    title = title,
                    body = body
                )
            } else {
                ShuttleNotificationHelper.showRideNotification(
                    context = context,
                    notificationId = notifId,
                    title = title,
                    body = body
                )
            }
            viewModel.showToast(if (body.isNotBlank() && title.startsWith("رسالة جديدة")) "$title: $body" else title)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.soundCueEvents.collect { cue -> AppSoundPlayer.play(context, cue) }
    }

    // Continuous active GPS updates ONLY while a ride is active; automatically stops when ride ends
    DisposableEffect(hasLocationPermission, activeRide != null, context) {
        if (!hasLocationPermission || activeRide == null) {
            onDispose {}
        } else {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4500L)
                .setMinUpdateIntervalMillis(2500L)
                .build()
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val latest = result.lastLocation ?: return
                    viewModel.updateLiveGpsLocation(
                        lat = latest.latitude,
                        lng = latest.longitude,
                        centerAsPickup = false
                    )
                }
            }
            runCatching {
                fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
            }
            onDispose {
                runCatching { fusedClient.removeLocationUpdates(callback) }
            }
        }
    }

    val activeRiderInProgressRide = remember(rides) {
        rides.firstOrNull { it.statusEnum == RideStatus.IN_PROGRESS }
    }
    val activeDriverInProgressRide = remember(driverRides) {
        driverRides.firstOrNull { it.statusEnum == RideStatus.IN_PROGRESS }
    }
    val activeSafetyTrip = remember(
        activeDriverInProgressRide,
        activeRiderInProgressRide,
        profile?.safetyAudioEnabled
    ) {
        when {
            activeDriverInProgressRide != null && !activeDriverInProgressRide.safetyAudioDisabledByRider ->
                activeDriverInProgressRide
            profile?.safetyAudioEnabled == true &&
                activeRiderInProgressRide != null &&
                !activeRiderInProgressRide.safetyAudioDisabledByRider ->
                activeRiderInProgressRide
            else -> null
        }
    }

    LaunchedEffect(
        activeSafetyTrip?.id,
        activeSafetyTrip?.status,
        activeSafetyTrip?.safetyAudioDisabledByRider
    ) {
        val trip = activeSafetyTrip
        if (trip != null && trip.statusEnum == RideStatus.IN_PROGRESS && !trip.safetyAudioDisabledByRider) {
            val hasAudioPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasAudioPerm && !audioRecorder.isRecording) {
                startAudioRecordingForRide(trip.id, trip.userId, true)
            } else if (!hasAudioPerm && activeDriverInProgressRide?.id == trip.id) {
                pendingRecordRideId = trip.id
                pendingRecordOwnerId = trip.userId
                pendingRecordAutoStarted = true
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        } else if (audioRecorder.isRecording && activeRecordingRideId.isNotBlank() && activeRecordingRideId != "manual") {
            val disabledByRider = activeRide?.safetyAudioDisabledByRider == true ||
                driverRides.any { it.id == activeRecordingRideId && it.safetyAudioDisabledByRider }
            val wasCanceledBeforeStart = activeRide?.statusEnum in setOf(
                RideStatus.SEARCHING,
                RideStatus.NO_DRIVERS_AVAILABLE
            ) && activeDriverInProgressRide == null
            if (disabledByRider || activeRecordingAutoStarted) {
                stopAndSaveAudioRecording(
                    activeRecordingRideId,
                    activeRecordingRideOwnerId,
                    wasCanceledBeforeStart
                )
            }
        }
    }

    val hasEmailIdentity = !user.email.isNullOrBlank() || !profile?.email.isNullOrBlank()
    val needsOnboarding = profile != null &&
        (profile.displayName.isBlank() ||
            (profile.phoneNumber.isNullOrBlank() && !profile.phoneVerified && !hasEmailIdentity)) &&
        !bookingState.onboardingDismissedThisSession

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ShuttleRoutes.MAP
    val hasDriverActiveRide = driverRides.any {
        it.statusEnum == RideStatus.ASSIGNED || it.statusEnum == RideStatus.ARRIVED || it.statusEnum == RideStatus.IN_PROGRESS
    }
    var driverLocationServiceStarted by remember { mutableStateOf(false) }
    DisposableEffect(driverOnline, hasDriverActiveRide, hasLocationPermission, driverProfile?.id, user?.uid) {
        val serviceIntent = Intent(context, DriverLocationService::class.java)
        val shouldTrackDriver = driverOnline || hasDriverActiveRide
        val resolvedDriverId = driverProfile?.id?.takeIf(String::isNotBlank) ?: user?.uid
        if (shouldTrackDriver && hasLocationPermission && !resolvedDriverId.isNullOrBlank()) {
            serviceIntent.action = DriverLocationService.ACTION_START
            serviceIntent.putExtra(DriverLocationService.EXTRA_DRIVER_ID, resolvedDriverId)
            ContextCompat.startForegroundService(context, serviceIntent)
            driverLocationServiceStarted = true
        } else if (driverLocationServiceStarted) {
            serviceIntent.action = DriverLocationService.ACTION_STOP
            runCatching { context.startService(serviceIntent) }
            driverLocationServiceStarted = false
        }
        onDispose { }
    }

    var drawerVisible by remember { mutableStateOf(false) }
    var showCitySheet by remember { mutableStateOf(false) }

    val requestOrRecenterGps: (Boolean) -> Unit = { setAsPickup ->
        if (checkLocationPermission()) {
            hasLocationPermission = true
            fetchCurrentLocation(setAsPickup)
            if (!setAsPickup) viewModel.showToast("جاري تحديث الموقع على الخريطة...")
        } else {
            pendingCenterPickupOnGrant = setAsPickup
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(ShuttleTheme.colors.appBackground)) {
        val lockState = deviceLockState
        if (lockState is com.example.data.auth.DeviceLockState.Locked) {
            com.example.ui.screens.DeviceLockedScreen(
                identifier = lockState.email,
                lockedDeviceLabel = lockState.boundDeviceLabel,
                lockedAtMillis = lockState.boundAt,
                isChecking = false,
                errorMessage = null,
                onRetryVerify = { viewModel.verifyDeviceBinding() },
                onSignOut = { signOut(credentialManager = credentialManager, scope = scope) }
            )
        } else if (lockState is com.example.data.auth.DeviceLockState.Checking || (profileState is UiState.Loading && profile == null)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator(color = ShuttleTheme.colors.accentBlue)
            }
        } else if (needsOnboarding) {
            OnboardingWizardScreen(
                profile = checkNotNull(profile),
                isSubmitting = bookingState.isMutating,
                onComplete = { name, phone, verified, city, passkey ->
                    viewModel.completeOnboardingStep(name, phone, verified, city, passkey)
                },
                onSkip = { viewModel.dismissOnboardingForSession() },
                onLocationGranted = {
                    hasLocationPermission = true
                    fetchCurrentLocation(true)
                }
            )
        } else {
            LaunchedEffect(initialRoute) {
                if (initialRoute == ShuttleRoutes.DRIVER_PORTAL) {
                    navController.navigate(ShuttleRoutes.DRIVER_PORTAL) {
                        launchSingleTop = true
                    }
                    onConsumeInitialRoute()
                }
            }

            NavHost(
                navController = navController,
                startDestination = ShuttleRoutes.MAP
            ) {
                composable(ShuttleRoutes.MAP) {
                    LaunchedEffect(Unit) { viewModel.setChatPortalRole(isDriver = false) }
                    MainMapScreen(
                        bookingState = bookingState,
                        fleetCars = fleetCars,
                        profile = profile,
                        activeRide = activeRide,
                        savedAddresses = addresses,
                        unreadNotificationsCount = unreadCount,
                        hasLocationPermission = hasLocationPermission,
                        onOpenDrawer = { drawerVisible = true },
                        onOpenNotifications = { navController.navigate(ShuttleRoutes.NOTIFICATIONS) },
                        onOpenSafety = { navController.navigate(ShuttleRoutes.SAFETY) },
                        onRecenterGps = { requestOrRecenterGps(false) },
                        onUseCurrentGpsAsPickup = { requestOrRecenterGps(true) },
                        onSelectPickup = viewModel::setPickup,
                        onSelectDestination = viewModel::setDestination,
                        onSwapLocations = viewModel::swapLocations,
                        onSelectRideMode = viewModel::selectRideMode,
                        onSelectShuttleCar = viewModel::selectShuttleCar,
                        onConfirmBooking = viewModel::confirmRideBooking,
                        onRetryRideSearch = viewModel::retryRideSearch,
                        onAdvanceRideStatus = { rideId, nextStatus ->
                            if (nextStatus == RideStatus.COMPLETED || nextStatus == RideStatus.CANCELLED) {
                                val discardPreTrip = activeRide?.statusEnum in setOf(
                                    RideStatus.SEARCHING,
                                    RideStatus.NO_DRIVERS_AVAILABLE,
                                    RideStatus.ASSIGNED,
                                    RideStatus.ARRIVED
                                )
                                stopAndSaveAudioRecording(rideId, activeRide?.userId.orEmpty(), discardPreTrip)
                            }
                            viewModel.advanceRideStatus(rideId, nextStatus)
                        },
                        onToggleDriverMode = {
                            viewModel.toggleDriverMode(!(profile?.driverModeActive ?: false))
                        },
                        onUpdateBuildingDetails = viewModel::setBuildingDetails,
                        isAudioRecording = isAudioRecording,
                        recordingSeconds = recordingSeconds,
                        onToggleAudioRecording = {
                            val ride = activeRide
                            if (ride?.statusEnum == RideStatus.IN_PROGRESS || isAudioRecording || ride?.statusEnum in setOf(RideStatus.ASSIGNED, RideStatus.ARRIVED)) {
                                toggleAudioRecording(ride?.id.orEmpty(), ride?.userId.orEmpty(), true)
                            } else {
                                viewModel.showToast("يبدأ التسجيل الصوتي الآمن فور بدء الرحلة فقط", isError = false)
                            }
                        },
                        onShareRide = { ride ->
                            val liveLat = if (bookingState.hasLiveGpsFix) bookingState.currentLocationLat else ride.pickupLat
                            val liveLng = if (bookingState.hasLiveGpsFix) bookingState.currentLocationLng else ride.pickupLng
                            val carNo = ride.vehicleModel?.let { Regex("\\d+").find(it)?.value }
                            val riderName = profile?.displayName?.ifBlank { null } ?: user.displayName ?: "الراكب"
                            val shareText = buildString {
                                appendLine("تتبع رحلتي المباشرة مع الفيومي ترانسبورت:")
                                appendLine("الراكب: $riderName")
                                appendLine("من: ${ride.pickupName}")
                                appendLine("إلى: ${ride.destinationName}")
                                if (!ride.driverName.isNullOrBlank()) appendLine("الكابتن: ${ride.driverName}")
                                if (!carNo.isNullOrBlank()) appendLine("رقم العربية: عربية رقم $carNo")
                                if (!ride.vehiclePlate.isNullOrBlank()) appendLine("لوحة السيارة: ${ride.vehiclePlate}")
                                appendLine("الحالة: ${ride.statusEnum.arabicLabel}")
                                append("الموقع المباشر (Google Maps): https://maps.google.com/?q=$liveLat,$liveLng")
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "مشاركة الرحلة المباشرة"))
                        },
                        onCallDriver = { ride ->
                            val channel = "ride_${ride.id.take(32)}"
                            activeVoiceCallTarget = Triple(channel, ride.driverName ?: "كابتن الفيومي", 1001)
                        },
                        onOpenDriverPortal = {
                            navController.navigate(ShuttleRoutes.DRIVER_PORTAL)
                        },
                        currentUserId = user.uid,
                        chatMessages = activeRideMessages,
                        unreadChatCount = unreadChatCount,
                        onSendChatMessage = { ride, text ->
                            viewModel.sendRideMessage(ride, isDriver = false, text = text)
                        },
                        onChatSheetOpenChange = viewModel::setChatSheetOpen,
                        chatError = chatError,
                        isSendingChat = isSendingChat,
                        onRetryChat = viewModel::retryChatStream,
                        onDismissChatError = viewModel::clearChatError
                    )
                }

                composable(ShuttleRoutes.RIDE_HISTORY) {
                    RideHistoryScreen(
                        ridesState = ridesState,
                        onBack = { navController.popBackStack() },
                        onBookFirstRide = {
                            navController.popBackStack(ShuttleRoutes.MAP, inclusive = false)
                        }
                    )
                }

                composable(ShuttleRoutes.SAVED_ADDRESSES) {
                    SavedAddressesScreen(
                        addressesState = addressesState,
                        onBack = { navController.popBackStack() },
                        onAddAddress = viewModel::addSavedAddress,
                        onDeleteAddress = viewModel::deleteSavedAddress,
                        onUseAddressAsDestination = { loc ->
                            viewModel.setDestination(loc)
                            navController.popBackStack(ShuttleRoutes.MAP, inclusive = false)
                        }
                    )
                }

                composable(ShuttleRoutes.NOTIFICATIONS) {
                    NotificationsScreen(
                        notificationsState = notificationsState,
                        onBack = { navController.popBackStack() },
                        onMarkRead = viewModel::markNotificationRead,
                        onDeleteAll = viewModel::deleteAllNotifications
                    )
                }

                composable(ShuttleRoutes.SAFETY) {
                    SafetyCenterScreen(
                        profile = profile,
                        hasActiveRide = activeRide != null,
                        isAudioRecording = isAudioRecording,
                        recordingSeconds = recordingSeconds,
                        onToggleAutoAudioRecording = { enabled ->
                            if (activeRiderInProgressRide != null && isAudioRecording) {
                                stopAndSaveAudioRecording(activeRiderInProgressRide.id, activeRiderInProgressRide.userId, false)
                                viewModel.disableRideSafetyRecordingByRider(activeRiderInProgressRide.id)
                            }
                            if (enabled) {
                                val hasAudioPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!hasAudioPerm) {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                            viewModel.setSafetyAudioEnabled(enabled)
                        },
                        onToggleManualAudioRecording = {
                            val targetRide = activeRiderInProgressRide
                            toggleAudioRecording(targetRide?.id ?: "manual", targetRide?.userId.orEmpty(), targetRide != null)
                        },
                        onBack = { navController.popBackStack() },
                        onSaveEmergencyContact = viewModel::saveEmergencyContact,
                        onSubmitSupportTicket = { subj, msg ->
                            viewModel.submitSupportTicket(subj, msg, "safety")
                        },
                        onOpenTopicDetail = { topicId ->
                            navController.navigate(ShuttleRoutes.safetyTopic(topicId))
                        }
                    )
                }

                composable(
                    route = ShuttleRoutes.SAFETY_TOPIC,
                    arguments = listOf(navArgument("topicId") { type = NavType.StringType })
                ) { entry ->
                    val topicId = entry.arguments?.getString("topicId") ?: "proactive"
                    SafetyTopicDetailScreen(
                        topicId = topicId,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(ShuttleRoutes.SETTINGS) {
                    SettingsScreen(
                        profile = profile,
                        authPhotoUrl = user.photoUrl?.toString(),
                        isUploadingPhoto = bookingState.isMutating,
                        themeMode = themeMode,
                        onSelectThemeMode = onSelectThemeMode,
                        onBack = { navController.popBackStack() },
                        onUpdateCity = viewModel::updateCity,
                        onUpdateSettings = viewModel::updateProfileSettings,
                        onUploadProfilePhoto = viewModel::uploadProfilePhoto,
                        onSaveEmergencyContact = viewModel::saveEmergencyContact,
                        onToggleSafetyAudio = viewModel::setSafetyAudioEnabled,
                        onSignOut = {
                            signOut(
                                credentialManager = credentialManager,
                                scope = scope
                            )
                        }
                    )
                }

                composable(ShuttleRoutes.DRIVER_PORTAL) {
                    val existingApp = (driverAppState as? UiState.Success)?.data
                    val toggleDriverOnlineHandler: (Boolean) -> Unit = { enabled ->
                        if (enabled && !hasLocationPermission) {
                            pendingEnableDriverTracking = true
                            locationPermissionLauncher.launch(arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            ))
                        } else {
                            viewModel.setDriverOnline(enabled)
                        }
                    }
                    val isApprovedDriver = existingApp?.status == "approved" ||
                        driverProfile?.verificationStatus == "approved"
                    val resolvedApprovedApplication = existingApp ?: driverProfile?.takeIf {
                        it.verificationStatus == "approved"
                    }?.let { prof ->
                        com.example.data.model.DriverApplication(
                            id = "current",
                            userId = user.uid,
                            firstName = prof.fullName,
                            phoneNumber = prof.phoneNumber,
                            email = prof.email,
                            plateNumber = prof.plateNumber,
                            fleetNumber = prof.carNumber,
                            vehicleModel = prof.vehicleModel,
                            vehicleColor = prof.vehicleColor,
                            status = "approved",
                            approvedAt = prof.approvedAt
                        )
                    }
                    if (isApprovedDriver && resolvedApprovedApplication != null) {
                        LaunchedEffect(Unit) { viewModel.setChatPortalRole(isDriver = true) }
                        val scope = rememberCoroutineScope()
                        DriverPortalScreen(
                            application = resolvedApprovedApplication,
                            driverProfile = driverProfile,
                            fleetDrivers = fleetDrivers,
                            fleetCars = fleetCars,
                            driverRides = driverRides,
                            driverVehicles = driverVehicles,
                            searchingRides = searchingRides,
                            searchingRidesError = searchingRidesError,
                            declinedRideIds = declinedRideIds,
                            isDriverOnline = driverOnline,
                            canToggleDriverOnline = !hasDriverActiveRide,
                            isMutating = bookingState.isMutating,
                            currentLat = bookingState.currentLocationLat,
                            currentLng = bookingState.currentLocationLng,
                            hasLiveGpsFix = bookingState.hasLiveGpsFix,
                            hasLocationPermission = hasLocationPermission,
                            currentUserId = user.uid,
                            repository = shuttleRepository,
                            scope = scope,
                            onToggleDriverOnline = toggleDriverOnlineHandler,
                            onSelectGateQueue = { gateId -> viewModel.setDriverGateQueue(gateId) },
                            onUpdateOnboardPassengers = { delta -> viewModel.updateOnboardPassengers(delta) },
                            onAcceptRide = { ride -> viewModel.acceptRideRequest(ride) },
                            onDeclineRide = { rideId -> viewModel.declineRideRequest(rideId) },
                            onMarkArrived = { ride -> viewModel.markDriverArrived(ride) },
                            onStartTrip = { ride, pin -> viewModel.driverAdvanceRide(ride, RideStatus.IN_PROGRESS, pin) },
                            onCollectFare = { ride ->
                                val driverLat = driverProfile?.lat ?: bookingState.currentLocationLat
                                val driverLng = driverProfile?.lng ?: bookingState.currentLocationLng
                                val distToDestKm = com.example.data.model.DreamlandCatalog.haversineKm(
                                    driverLat, driverLng, ride.destinationLat, ride.destinationLng
                                )
                                if (distToDestKm <= 0.1) {
                                    viewModel.driverAdvanceRide(ride, RideStatus.COMPLETED)
                                } else {
                                    val meters = (distToDestKm * 1000).toInt()
                                    viewModel.showToast("يجب الوصول للوجهة أولاً! المتبقي: $meters متر", isError = true)
                                }
                            },
                            onCancelRide = { ride -> viewModel.cancelDriverRide(ride) },
                            onOpenNotifications = { navController.navigate(ShuttleRoutes.NOTIFICATIONS) },
                            onOpenSafety = { navController.navigate(ShuttleRoutes.SAFETY) },
                            onSwitchToRider = {
                                viewModel.toggleDriverMode(false)
                                navController.popBackStack(ShuttleRoutes.MAP, inclusive = false)
                            },
                            onRetrySearchingRides = { viewModel.retrySearchingRides() },
                            onCallRider = { ride ->
                                val channel = "ride_${ride.id.take(32)}"
                                activeVoiceCallTarget = Triple(channel, "راكب الفيومي", 2002)
                            },
                            onSubmitDriverVehicle = { model, color, code, plate, photos ->
                                viewModel.submitDriverVehicle(model, color, code, plate, photos)
                            },
                            onRequestDriverVehicleRemoval = viewModel::requestDriverVehicleRemoval,
                            onSetActiveDriverVehicle = viewModel::setActiveDriverVehicle,
                            externalRecenterTrigger = driverMapRecenterTrigger,
                            chatMessages = activeRideMessages,
                            unreadChatCount = unreadChatCount,
                            onSendChatMessage = { ride, text ->
                                viewModel.sendRideMessage(ride, isDriver = true, text = text)
                            },
                            onChatSheetOpenChange = viewModel::setChatSheetOpen,
                            chatError = chatError,
                            isSendingChat = isSendingChat,
                            onRetryChat = viewModel::retryChatStream,
                            onDismissChatError = viewModel::clearChatError
                        )
                    } else {
                        DriverOnboardingScreen(
                            profile = profile,
                            existingApplication = existingApp,
                            isSubmitting = bookingState.isMutating,
                            showDemoButton = BuildConfig.DEBUG,
                            onOpenLocalDriverDemo = onOpenLocalDriverDemo,
                            driverRides = driverRides,
                            isDriverOnline = driverOnline,
                            canToggleDriverOnline = !hasDriverActiveRide,
                            onToggleDriverOnline = toggleDriverOnlineHandler,
                            onStartTrip = { ride, pin -> viewModel.driverAdvanceRide(ride, RideStatus.IN_PROGRESS, pin) },
                            onCollectFare = { ride ->
                                val driverLat = driverProfile?.lat ?: bookingState.currentLocationLat
                                val driverLng = driverProfile?.lng ?: bookingState.currentLocationLng
                                val distToDestKm = com.example.data.model.DreamlandCatalog.haversineKm(
                                    driverLat, driverLng, ride.destinationLat, ride.destinationLng
                                )
                                if (distToDestKm <= 0.1) {
                                    viewModel.driverAdvanceRide(ride, RideStatus.COMPLETED)
                                } else {
                                    val meters = (distToDestKm * 1000).toInt()
                                    viewModel.showToast("يجب الوصول للوجهة أولاً! المتبقي: $meters متر", isError = true)
                                }
                            },
                            onSubmitApplication = { app ->
                                viewModel.submitDriverApplication(app)
                            },
                            onSwitchToRider = {
                                viewModel.toggleDriverMode(false)
                                navController.popBackStack(ShuttleRoutes.MAP, inclusive = false)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }

                composable(ShuttleRoutes.ADMIN_DASHBOARD) {
                    LaunchedEffect(Unit) { viewModel.ensureOfficialTariffsSeeded() }
                    DisposableEffect(platformConfigRepository) {
                        platformConfigRepository.startAdminListeners()
                        onDispose { platformConfigRepository.stopAdminListeners() }
                    }
                    val applications by viewModel.adminApplicationsState.collectAsStateWithLifecycle()
                    val applicationsError by viewModel.adminApplicationsErrorState.collectAsStateWithLifecycle()
                    val adminFleetDrivers by viewModel.adminFleetDriversState.collectAsStateWithLifecycle()
                    val adminUsers by viewModel.allUsersForAdminState.collectAsStateWithLifecycle()
                    val recordings by viewModel.adminSafetyRecordingsState.collectAsStateWithLifecycle()
                    val recordingsError by viewModel.adminSafetyRecordingsErrorState.collectAsStateWithLifecycle()
                    val adminRatings by viewModel.adminRatingsState.collectAsStateWithLifecycle()
                    val adminRatingsError by viewModel.adminRatingsErrorState.collectAsStateWithLifecycle()
                    val tariffOverrides by viewModel.tariffOverridesState.collectAsStateWithLifecycle()
                    val completedRidesState by viewModel.adminCompletedRidesState.collectAsStateWithLifecycle()
                    val driverGoalSettings by viewModel.driverGoalSettingsState.collectAsStateWithLifecycle()

                    val geoBoundary by platformConfigRepository.geoBoundary.collectAsStateWithLifecycle()
                    val dispatchSettings by platformConfigRepository.dispatchSettings.collectAsStateWithLifecycle()
                    val financialConfig by platformConfigRepository.financialConfig.collectAsStateWithLifecycle()
                    val pricingVersions by platformConfigRepository.pricingVersions.collectAsStateWithLifecycle()
                    val promotions by platformConfigRepository.promotions.collectAsStateWithLifecycle()
                    val brandingConfig by platformConfigRepository.brandingConfig.collectAsStateWithLifecycle()
                    val gpsDevices by platformConfigRepository.gpsDevices.collectAsStateWithLifecycle()
                    val gpsAlerts by platformConfigRepository.gpsAlerts.collectAsStateWithLifecycle()
                    val whatsappConfig by platformConfigRepository.whatsappConfig.collectAsStateWithLifecycle()
                    val whatsappOtpLogs by platformConfigRepository.whatsappOtpLogs.collectAsStateWithLifecycle()
                    val whatsappWebhookEvents by platformConfigRepository.whatsappWebhookEvents.collectAsStateWithLifecycle()
                    val whatsappActionLoading by platformConfigRepository.whatsappActionLoading.collectAsStateWithLifecycle()
                    val whatsappSignupLaunchUrl by platformConfigRepository.whatsappSignupLaunchUrl.collectAsStateWithLifecycle()
                    val opsStatusMessage by platformConfigRepository.statusMessage.collectAsStateWithLifecycle()

                    LaunchedEffect(whatsappSignupLaunchUrl) {
                        val url = whatsappSignupLaunchUrl ?: return@LaunchedEffect
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }.onFailure {
                            viewModel.showToast("تعذر فتح رابط Meta Embedded Signup في المتصفح", isError = true)
                        }
                        platformConfigRepository.consumeWhatsappSignupLaunchUrl()
                    }



                    val opsState = com.example.ui.screens.AdminPlatformOpsState(
                        geoBoundary = geoBoundary,
                        dispatchSettings = dispatchSettings,
                        financialConfig = financialConfig,
                        pricingVersions = pricingVersions,
                        promotions = promotions,
                        brandingConfig = brandingConfig,
                        gpsDevices = gpsDevices,
                        gpsAlerts = gpsAlerts,
                        whatsappConfig = whatsappConfig,
                        whatsappOtpLogs = whatsappOtpLogs,
                        whatsappWebhookEvents = whatsappWebhookEvents,
                        whatsappActionLoading = whatsappActionLoading,
                        statusMessage = opsStatusMessage
                    )
                    val opsCallbacks = com.example.ui.screens.AdminPlatformOpsCallbacks(
                        onSaveGeoBoundary = { cfg -> scope.launch { platformConfigRepository.saveGeoBoundary(cfg) } },
                        onSaveDispatchSettings = { cfg -> scope.launch { platformConfigRepository.saveDispatchSettings(cfg) } },
                        onSaveFinancialConfig = { cfg, note -> scope.launch { platformConfigRepository.saveFinancialConfigAndVersion(cfg, note) } },
                        onSavePromotion = { promo -> scope.launch { platformConfigRepository.savePromotion(promo) } },
                        onTogglePromotion = { id, active -> scope.launch { platformConfigRepository.togglePromotion(id, active) } },
                        onDeletePromotion = { id -> scope.launch { platformConfigRepository.deletePromotion(id) } },
                        onSaveBrandingConfig = { cfg -> scope.launch { platformConfigRepository.saveBrandingConfig(cfg) } },
                        onRegisterGpsDevice = { dev -> scope.launch { platformConfigRepository.registerGpsDevice(dev) } },
                        onResolveGpsAlert = { id -> scope.launch { platformConfigRepository.resolveGpsAlert(id) } },
                        onSaveWhatsappSetup = { appId, cfgId, phone, waba, pid, tpl, lang ->
                            scope.launch {
                                platformConfigRepository.saveWhatsappPublicSetup(appId, cfgId, phone, waba, pid, tpl, lang)
                            }
                        },
                        onCheckWhatsappEligibility = { phone, waba, pid ->
                            scope.launch {
                                platformConfigRepository.checkWhatsappCoexistenceEligibility(phone, waba, pid)
                            }
                        },
                        onLaunchWhatsappEmbeddedSignup = {
                            scope.launch { platformConfigRepository.launchWhatsappEmbeddedSignup() }
                        },
                        onCreateWhatsappOtpTemplate = { name, lang ->
                            scope.launch { platformConfigRepository.createWhatsappAuthOtpTemplate(name, lang) }
                        },
                        onSyncWhatsappTemplateStatus = {
                            scope.launch { platformConfigRepository.syncWhatsappTemplateStatus() }
                        },
                        onSendWhatsappTestOtp = { phone ->
                            scope.launch { platformConfigRepository.sendWhatsappTestOtp(phone) }
                        },
                        onDismissStatus = { platformConfigRepository.clearStatusMessage() }
                    )

                    AdminDashboardScreen(
                        applications = applications,
                        vehicleRequests = adminVehicleRequests,
                        applicationsError = applicationsError,
                        fleetDrivers = adminFleetDrivers.ifEmpty { fleetDrivers },
                        users = adminUsers,
                        safetyRecordings = recordings,
                        safetyRecordingsError = recordingsError,
                        rideRatings = adminRatings,
                        rideRatingsError = adminRatingsError,
                        completedRidesState = completedRidesState,
                        driverGoalSettings = driverGoalSettings,
                        tariffOverrides = tariffOverrides,
                        isMutating = bookingState.isMutating,
                        opsState = opsState,
                        opsCallbacks = opsCallbacks,
                        onApproveDriver = { app, color, fleet -> viewModel.adminApproveDriver(app, color, fleet) },
                        onRejectDriver = { app, reason -> viewModel.adminRejectDriver(app, reason) },
                        onReviewDriverVehicle = { vehicle, approve, reason -> viewModel.adminReviewDriverVehicle(vehicle, approve, reason) },
                        onUpdateTariff = { item, newFare -> viewModel.adminUpdateTariff(item, newFare) },
                        onUpdateDriverGoals = { settings -> viewModel.updateDriverGoalSettings(settings) },
                        onUnlockUserDevice = { profileTarget -> viewModel.adminUnlockUserDevice(profileTarget) },
                        onDeleteAllSafetyRecordings = { viewModel.deleteAllSafetyAudioRecordings() },
                        onRetryRatings = { viewModel.retryAdminRatings() },
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            ridePendingRating?.let { pendingRide ->
                PostRideRatingDialog(
                    ride = pendingRide,
                    isSubmitting = bookingState.isMutating,
                    onSubmitRating = { stars, comment, lowReason ->
                        viewModel.submitRideRating(pendingRide, stars, comment, lowReason)
                    },
                    onDismiss = { viewModel.dismissPendingRating(pendingRide.id) }
                )
            }

            val activeDrawerRoute = when (currentRoute) {
                ShuttleRoutes.RIDE_HISTORY -> DrawerRoute.RIDE_HISTORY
                ShuttleRoutes.SAVED_ADDRESSES -> DrawerRoute.SAVED_ADDRESSES
                ShuttleRoutes.NOTIFICATIONS -> DrawerRoute.NOTIFICATIONS
                ShuttleRoutes.SAFETY, ShuttleRoutes.SAFETY_TOPIC -> DrawerRoute.SAFETY
                ShuttleRoutes.SETTINGS -> DrawerRoute.SETTINGS
                ShuttleRoutes.ADMIN_DASHBOARD -> DrawerRoute.ADMIN_DASHBOARD
                else -> DrawerRoute.MAP
            }

            activeVoiceCallTarget?.let { (channelName, peerName, localUid) ->
                VoiceCallControlDialog(
                    callState = voiceCallState,
                    channelName = channelName,
                    localUid = localUid,
                    peerName = peerName,
                    onStartCall = { appId, token, ch, uid, peer ->
                        voiceCallManager.startVoiceCall(appId, token, ch, uid, peer)
                    },
                    onToggleMute = { voiceCallManager.toggleMute() },
                    onToggleSpeaker = { voiceCallManager.toggleSpeaker() },
                    onLeaveCall = {
                        voiceCallManager.leaveCall()
                        activeVoiceCallTarget = null
                    },
                    onDismiss = {
                        if (!voiceCallState.isInCall) {
                            activeVoiceCallTarget = null
                        }
                    }
                )
            }

            ShuttleSideDrawerOverlay(
                visible = drawerVisible,
                activeRoute = activeDrawerRoute,
                profile = profile,
                photoUrl = profile?.photoUrl?.takeIf { it.isNotBlank() } ?: user.photoUrl?.toString(),
                unreadNotificationsCount = unreadCount,
                themeMode = themeMode,
                onSelectThemeMode = onSelectThemeMode,
                onDismiss = { drawerVisible = false },
                onNavigate = { target ->
                    drawerVisible = false
                    when (target) {
                        DrawerRoute.MAP -> navController.popBackStack(ShuttleRoutes.MAP, inclusive = false)
                        DrawerRoute.CITY -> showCitySheet = true
                        DrawerRoute.RIDE_HISTORY -> navController.navigate(ShuttleRoutes.RIDE_HISTORY)
                        DrawerRoute.SAVED_ADDRESSES -> navController.navigate(ShuttleRoutes.SAVED_ADDRESSES)
                        DrawerRoute.NOTIFICATIONS -> navController.navigate(ShuttleRoutes.NOTIFICATIONS)
                        DrawerRoute.SAFETY -> navController.navigate(ShuttleRoutes.SAFETY)
                        DrawerRoute.SETTINGS -> navController.navigate(ShuttleRoutes.SETTINGS)
                        DrawerRoute.ADMIN_DASHBOARD -> navController.navigate(ShuttleRoutes.ADMIN_DASHBOARD)
                    }
                },
                onToggleDriverMode = {
                    drawerVisible = false
                    navController.navigate(ShuttleRoutes.DRIVER_PORTAL)
                },
                onSignOut = {
                    drawerVisible = false
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )

            if (showCitySheet) {
                CityPickerSheet(
                    currentCity = profile?.city?.ifBlank { "دريم لاند" } ?: "دريم لاند",
                    onSelectCity = viewModel::updateCity,
                    onDismiss = { showCitySheet = false }
                )
            }
        }

        // Global Floating Toast Banner
        ShuttleToastBanner(
            message = bookingState.toastMessage,
            isError = bookingState.toastIsError,
            onDismiss = viewModel::dismissToast,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        )

        permissionHelpText?.let { message ->
            AlertDialog(
                onDismissRequest = { permissionHelpText = null },
                title = { Text("الصلاحية مطلوبة") },
                text = { Text(message) },
                confirmButton = {
                    TextButton(onClick = {
                        permissionHelpText = null
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                        )
                    }) { Text("فتح إعدادات التطبيق") }
                },
                dismissButton = {
                    TextButton(onClick = { permissionHelpText = null }) { Text("لاحقاً") }
                }
            )
        }
    }
}

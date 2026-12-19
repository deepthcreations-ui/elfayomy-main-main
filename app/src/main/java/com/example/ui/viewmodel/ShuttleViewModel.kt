package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.audio.AppSoundCue
import com.example.data.auth.DeviceLockState
import com.example.data.model.AddressCategory
import com.example.data.model.ChatTypingStatus
import com.example.data.model.DriverApplication
import com.example.data.model.DriverVehicle
import com.example.data.model.DriverGoalSettings
import com.example.data.model.DreamlandCatalog
import com.example.data.model.DreamlandLocation
import com.example.data.model.DreamlandZoneTier
import com.example.data.model.OfficialTariffItem
import com.example.data.model.ResidentNotification
import com.example.data.model.ResidentProfile
import com.example.data.model.RideBooking
import com.example.data.model.RideChatMessage
import com.example.data.model.RideMode
import com.example.data.model.RideRating
import com.example.data.model.RideStatus
import com.example.data.model.SafetyAudioRecording
import com.example.data.model.SavedAddress
import com.example.data.model.ShuttleFleetCar
import com.example.data.model.ShuttleDriver
import com.example.data.model.VehicleTier
import com.example.data.notifications.ActiveChatTracker
import com.example.data.repository.ShuttleRepository
import com.example.data.safety.SafetyAudioRecorder
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.FirebaseMessaging
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.max
import kotlin.math.roundToInt

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class BookingDraftState(
    val pickup: DreamlandLocation = DreamlandCatalog.places.first(), // بوابة ١ الرئيسية
    val destination: DreamlandLocation = DreamlandCatalog.places.last(), // مول مصر
    val rideMode: RideMode = RideMode.PRIVATE,
    val selectedCarNumber: String? = null, // null = أقرب عربية متاحة
    val buildingDetails: String = "",
    val currentLocationLat: Double = DreamlandCatalog.DREAMLAND_CENTER_LAT,
    val currentLocationLng: Double = DreamlandCatalog.DREAMLAND_CENTER_LNG,
    val hasLiveGpsFix: Boolean = false,
    val isBookingSubmitting: Boolean = false,
    val isMutating: Boolean = false,
    val toastMessage: String? = null,
    val toastIsError: Boolean = false,
    val onboardingDismissedThisSession: Boolean = false,
    val driverLat: Double? = null,
    val driverLng: Double? = null,
    val driverHeading: Float = 0f,
    val driverCarNumber: String? = null,
    val driverName: String? = null
) {
    val driverDistanceToPickupKm: Double
        get() = if (driverLat != null && driverLng != null) {
            DreamlandCatalog.haversineKm(driverLat, driverLng, pickup.latitude, pickup.longitude)
        } else 0.0

    val driverETAtoPickupMinutes: Int
        get() = max(1, (driverDistanceToPickupKm * 2.5).roundToInt())

    val driverDistanceToDestinationKm: Double
        get() = if (driverLat != null && driverLng != null) {
            DreamlandCatalog.haversineKm(driverLat, driverLng, destination.latitude, destination.longitude)
        } else 0.0

    val driverETAtoDestinationMinutes: Int
        get() = max(1, (driverDistanceToDestinationKm * 2.5).roundToInt())

    val estimatedDistanceKm: Double
        get() {
            val raw = DreamlandCatalog.haversineKm(
                pickup.latitude,
                pickup.longitude,
                destination.latitude,
                destination.longitude
            )
            return ((max(raw, 0.6) * 1.25) * 10.0).roundToInt() / 10.0
        }

    val estimatedDurationMinutes: Long
        get() = max(3L, (estimatedDistanceKm * 2.6 + VehicleTier.SHUTTLE.etaOffsetMin).roundToInt().toLong())

    val estimatedFareEgp: Double
        get() = DreamlandCatalog.calculateOfficialFare(pickup, destination, rideMode)

    val fareRuleLabel: String
        get() = DreamlandCatalog.fareRuleLabel(pickup, destination, rideMode)
}

class ShuttleViewModel(
    private val repository: ShuttleRepository,
    private val currentUserId: String,
    initialDisplayName: String,
    initialEmail: String?,
    initialPhoneNumber: String? = null
) : ViewModel() {

    private val _bookingState = MutableStateFlow(BookingDraftState())
    val bookingState: StateFlow<BookingDraftState> = _bookingState.asStateFlow()

    private val _fleetCars = MutableStateFlow<List<ShuttleFleetCar>>(emptyList())
    val fleetCars: StateFlow<List<ShuttleFleetCar>> = _fleetCars.asStateFlow()

    private val _rideAlertEvents = MutableSharedFlow<Pair<String, String>>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val rideAlertEvents: SharedFlow<Pair<String, String>> = _rideAlertEvents.asSharedFlow()
    private val _soundCueEvents = MutableSharedFlow<AppSoundCue>(
        extraBufferCapacity = 12,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val soundCueEvents: SharedFlow<AppSoundCue> = _soundCueEvents.asSharedFlow()

    private val notifiedApproachingRideIds = mutableSetOf<String>()
    private val notifiedArrivedRideIds = mutableSetOf<String>()
    private val notifiedInProgressRideIds = mutableSetOf<String>()
    private val notifiedCompletedRideIds = mutableSetOf<String>()
    private val notifiedDeclinedRideIds = mutableSetOf<String>()
    private val notifiedNoDriverRideIds = mutableSetOf<String>()
    private var driverRideListenerStarted = false
    private var driverVehicleListenerStarted = false
    private val _driverRides = MutableStateFlow<List<RideBooking>>(emptyList())
    private val _driverProfile = MutableStateFlow<ShuttleDriver?>(null)
    private val _driverVehicles = MutableStateFlow<List<DriverVehicle>>(emptyList())
    private val _fleetDrivers = MutableStateFlow<List<ShuttleDriver>>(emptyList())
    private val _allSearchingRides = MutableStateFlow<List<RideBooking>>(emptyList())
    private val _searchingRides = MutableStateFlow<List<RideBooking>>(emptyList())
    private val _searchingRidesError = MutableStateFlow<String?>(null)
    private val _searchingRidesRetry = MutableStateFlow(0)
    private val _declinedRideIds = MutableStateFlow<Set<String>>(emptySet())
    private val _dismissedRatingRideIds = MutableStateFlow<Set<String>>(emptySet())
    private val _driverMapRecenterTrigger = MutableStateFlow(0)
    private val _isChatSheetOpen = MutableStateFlow(false)
    private val _preferredChatRole = MutableStateFlow<String?>(null)
    private val _unreadChatCount = MutableStateFlow(0)
    private val _chatError = MutableStateFlow<String?>(null)
    val chatErrorState: StateFlow<String?> = _chatError.asStateFlow()
    private val _isSendingChatMessage = MutableStateFlow(false)
    val isSendingChatMessageState: StateFlow<Boolean> = _isSendingChatMessage.asStateFlow()
    private val _pendingChatMessages = MutableStateFlow<List<RideChatMessage>>(emptyList())
    private val _chatStreamRetry = MutableStateFlow(0)
    private val _chatPageLimit = MutableStateFlow(60)
    private val _hasMoreChatMessages = MutableStateFlow(false)
    val hasMoreChatMessagesState: StateFlow<Boolean> = _hasMoreChatMessages.asStateFlow()
    private val _isLoadingOlderChat = MutableStateFlow(false)
    val isLoadingOlderChatState: StateFlow<Boolean> = _isLoadingOlderChat.asStateFlow()
    private val _adminRatingsRetry = MutableStateFlow(0)
    private val _deviceLockState = MutableStateFlow<DeviceLockState>(DeviceLockState.Checking)
    val deviceLockState: StateFlow<DeviceLockState> = _deviceLockState.asStateFlow()
    private val seenChatMessageIds = mutableSetOf<String>()
    private var activeChatRideKey: String? = null
    private var chatInitialSnapshotLoaded = false
    private var typingDebounceJob: Job? = null
    private var typingIdleClearJob: Job? = null
    private var lastTypingSentAtMs: Long = 0L
    private var isLocalTypingActive = false

    val profileState: StateFlow<UiState<ResidentProfile?>> = repository.observeProfile(currentUserId)
        .map<ResidentProfile?, UiState<ResidentProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Profile stream error", root)
            emit(UiState.Error(root.message ?: "تعذر تحميل بيانات الحساب"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val ridesState: StateFlow<UiState<List<RideBooking>>> = repository.observeRides(currentUserId)
        .map<List<RideBooking>, UiState<List<RideBooking>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Rides stream error", root)
            emit(UiState.Error(root.message ?: "تعذر تحميل سجل الرحلات"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val addressesState: StateFlow<UiState<List<SavedAddress>>> = repository.observeAddresses(currentUserId)
        .map<List<SavedAddress>, UiState<List<SavedAddress>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Addresses stream error", root)
            emit(UiState.Error(root.message ?: "تعذر تحميل العناوين"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val notificationsState: StateFlow<UiState<List<ResidentNotification>>> =
        repository.observeNotifications(currentUserId)
            .map<List<ResidentNotification>, UiState<List<ResidentNotification>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Notifications stream error", root)
                emit(UiState.Error(root.message ?: "تعذر تحميل الإشعارات"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val driverApplicationState: StateFlow<UiState<DriverApplication?>> =
        repository.observeDriverApplication(currentUserId)
            .map<DriverApplication?, UiState<DriverApplication?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Driver application stream error", root)
                emit(UiState.Error(root.message ?: "تعذر تحميل بيانات السائق"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val driverRidesState: StateFlow<List<RideBooking>> = _driverRides.asStateFlow()
    val driverProfileState: StateFlow<ShuttleDriver?> = _driverProfile.asStateFlow()
    val driverVehiclesState: StateFlow<List<DriverVehicle>> = _driverVehicles.asStateFlow()
    val fleetDriversState: StateFlow<List<ShuttleDriver>> = _fleetDrivers.asStateFlow()
    val adminFleetDriversState: StateFlow<List<ShuttleDriver>> = repository.observeAllFleetDriversForAdmin()
        .catch { error ->
            Log.w(TAG, "Admin fleet drivers stream error", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val allUsersForAdminState: StateFlow<List<ResidentProfile>> = repository.observeAllUsersForAdmin()
        .catch { error ->
            Log.w(TAG, "Admin users stream error", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val searchingRidesState: StateFlow<List<RideBooking>> = _searchingRides.asStateFlow()
    val searchingRidesErrorState: StateFlow<String?> = _searchingRidesError.asStateFlow()
    val declinedRideIdsState: StateFlow<Set<String>> = _declinedRideIds.asStateFlow()

    val driverOnlineState: StateFlow<Boolean> = repository.observeDriverOnline(currentUserId)
        .catch { emit(false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    private val _adminApplicationsErrorState = MutableStateFlow<String?>(null)
    val adminApplicationsErrorState: StateFlow<String?> = _adminApplicationsErrorState.asStateFlow()

    val adminApplicationsState: StateFlow<List<DriverApplication>> =
        repository.observeAllDriverApplications()
            .onStart { _adminApplicationsErrorState.value = null }
            .catch { error ->
                val fsErr = unwrapFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                Log.e(TAG, "Admin driver application query failed", fsErr ?: error)
                _adminApplicationsErrorState.value = when (fsErr?.code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                        "لا يملك حساب Google الحالي صلاحية إدارة طلبات السائقين. سجّل الدخول بحساب الإدارة المصرّح به."
                    FirebaseFirestoreException.Code.UNAVAILABLE ->
                        "تعذر الاتصال بالخادم لعرض طلبات الانضمام. تحقق من الإنترنت وحاول مجدداً."
                    else -> (fsErr?.message ?: error.message)?.takeIf { it.isNotBlank() }
                        ?: "تعذر تحميل طلبات الانضمام. أعد فتح لوحة الإدارة وحاول مجدداً."
                }
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminVehicleRequestsState: StateFlow<List<DriverVehicle>> = repository.observePendingDriverVehicleRequests()
        .catch { error ->
            Log.e(TAG, "Admin vehicle review query failed", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _adminSafetyRecordingsErrorState = MutableStateFlow<String?>(null)
    val adminSafetyRecordingsErrorState: StateFlow<String?> = _adminSafetyRecordingsErrorState.asStateFlow()

    val adminSafetyRecordingsState: StateFlow<List<SafetyAudioRecording>> =
        repository.observeSafetyAudioRecordings()
            .onStart { _adminSafetyRecordingsErrorState.value = null }
            .catch { error ->
                val fsErr = unwrapFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                Log.e(TAG, "Admin safety recording query failed", fsErr ?: error)
                _adminSafetyRecordingsErrorState.value = when (fsErr?.code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED -> "حساب الإدارة لا يملك صلاحية قراءة تسجيلات الأمان."
                    FirebaseFirestoreException.Code.UNAVAILABLE -> "تعذر الاتصال لتحميل تسجيلات الأمان."
                    else -> "تعذر تحميل تسجيلات الأمان. تحقق من اتصال الإنترنت ثم أعد المحاولة."
                }
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val tariffOverridesState: StateFlow<Map<Int, Int>> =
        repository.observeTariffOverrides()
            .catch { emit(emptyMap()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val adminCompletedRidesState: StateFlow<UiState<List<RideBooking>>> =
        repository.observeAdminCompletedRides()
            .map<List<RideBooking>, UiState<List<RideBooking>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = unwrapFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                Log.w(TAG, "Admin completed rides query failed", fsErr ?: error)
                val msg = when (fsErr?.code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED -> "حساب الإدارة لا يملك صلاحية قراءة الرحلات المكتملة."
                    FirebaseFirestoreException.Code.UNAVAILABLE -> "تعذر الاتصال لتحميل تقارير الأداء."
                    else -> "تعذر تحميل الرحلات المكتملة. تحقق من الاتصال ثم أعد المحاولة."
                }
                emit(UiState.Error(msg))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val driverGoalSettingsState: StateFlow<DriverGoalSettings> =
        repository.observeDriverGoalSettings()
            .catch { emit(DriverGoalSettings()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DriverGoalSettings())

    val driverMapRecenterTrigger: StateFlow<Int> = _driverMapRecenterTrigger.asStateFlow()
    val unreadChatCountState: StateFlow<Int> = _unreadChatCount.asStateFlow()

    val myRatingsState: StateFlow<List<RideRating>> =
        repository.observeMyRideRatings(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val ridePendingRating: StateFlow<RideBooking?> =
        combine(ridesState, myRatingsState, _dismissedRatingRideIds) { ridesUi, ratings, dismissed ->
            val rides = (ridesUi as? UiState.Success)?.data.orEmpty()
            val ratedRideIds = ratings.mapTo(mutableSetOf()) { it.rideId }
            val cutoffMs = System.currentTimeMillis() - 24 * 60 * 60_000L
            rides
                .filter { ride ->
                    ride.statusEnum == RideStatus.COMPLETED &&
                        !ride.driverId.isNullOrBlank() &&
                        ride.id !in ratedRideIds &&
                        ride.id !in dismissed &&
                        ((ride.updatedAt?.toDate()?.time ?: ride.createdAt?.toDate()?.time ?: System.currentTimeMillis()) >= cutoffMs)
                }
                .maxByOrNull { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _adminRatingsErrorState = MutableStateFlow<String?>(null)
    val adminRatingsErrorState: StateFlow<String?> = _adminRatingsErrorState.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val adminRatingsState: StateFlow<List<RideRating>> =
        _adminRatingsRetry
            .flatMapLatest {
                repository.observeAdminRideRatings()
                    .onStart { _adminRatingsErrorState.value = null }
                    .catch { error ->
                        val fsErr = unwrapFirestoreException(error)
                        if (fsErr == null && error is CancellationException) throw error
                        Log.e(TAG, "Admin ride ratings query failed", fsErr ?: error)
                        _adminRatingsErrorState.value = when (fsErr?.code) {
                            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                                "حساب الإدارة لا يملك صلاحية قراءة تقييمات السائقين. تأكد من تسجيل الدخول بحساب الإدارة المعتمد."
                            FirebaseFirestoreException.Code.UNAVAILABLE ->
                                "تعذر الاتصال بالخادم لتحميل التقييمات. تحقق من الإنترنت وأعد المحاولة."
                            else -> fsErr?.message?.takeIf { it.isNotBlank() }
                                ?: error.localizedMessage?.takeIf { it.isNotBlank() }
                                ?: "تعذر تحميل التقييمات الآن."
                        }
                        emit(emptyList())
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val activeChatRideFlow: StateFlow<RideBooking?> =
        combine(ridesState, _driverRides, _preferredChatRole) { riderUi, driverRides, preferredRole ->
            val activeStatuses = setOf(RideStatus.ASSIGNED, RideStatus.ARRIVED, RideStatus.IN_PROGRESS)
            val riderActive = (riderUi as? UiState.Success)?.data?.firstOrNull { it.statusEnum in activeStatuses }
            val driverActive = driverRides.firstOrNull { it.statusEnum in activeStatuses }
            when (preferredRole) {
                "passenger" -> riderActive ?: driverActive
                "driver" -> driverActive ?: riderActive
                else -> driverActive ?: riderActive
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeChatCanSendState: StateFlow<Boolean> = activeChatRideFlow
        .map { ride ->
            ride?.statusEnum in setOf(RideStatus.ASSIGNED, RideStatus.ARRIVED, RideStatus.IN_PROGRESS)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val confirmedRideMessagesFlow: StateFlow<Pair<String?, List<RideChatMessage>>?> =
        combine(
            activeChatRideFlow.distinctUntilChanged { old, new -> old?.id == new?.id && old?.userId == new?.userId },
            _chatStreamRetry,
            _chatPageLimit
        ) { ride, _, limit -> ride to limit }
            .flatMapLatest { (ride, limit) ->
                if (ride == null) {
                    _chatError.value = null
                    _hasMoreChatMessages.value = false
                    _isLoadingOlderChat.value = false
                    flowOf(null to emptyList())
                } else {
                    val rideKey = "${ride.userId}:${ride.id}"
                    repository.observeRideMessages(ride.userId, ride.id, pageLimit = limit)
                        .onStart { _chatError.value = null }
                        .map<Pair<List<RideChatMessage>, Boolean>, Pair<String?, List<RideChatMessage>>?> { (msgs, hasMore) ->
                            _chatError.value = null
                            _hasMoreChatMessages.value = hasMore
                            _isLoadingOlderChat.value = false
                            rideKey to msgs
                        }
                        .catch { error ->
                            _isLoadingOlderChat.value = false
                            val fsErr = unwrapFirestoreException(error)
                            if (fsErr == null && error is CancellationException) throw error
                            Log.e(TAG, "observeRideMessages failed for $rideKey", fsErr ?: error)
                            _chatError.value = when (fsErr?.code) {
                                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                                    "تعذر تحميل المحادثة بسبب الصلاحيات. تأكد من تحديث قواعد Firestore وحسابك."
                                FirebaseFirestoreException.Code.UNAVAILABLE ->
                                    "تعذر الاتصال بالخادم لتحميل الرسائل. تحقق من الإنترنت وأعد المحاولة."
                                else -> "تعذر تحميل رسائل المحادثة حالياً."
                            }
                            emit(null)
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val chatTypingStatusesFlow: StateFlow<List<ChatTypingStatus>> =
        combine(
            activeChatRideFlow.distinctUntilChanged { old, new -> old?.id == new?.id && old?.userId == new?.userId },
            _chatStreamRetry
        ) { ride, _ -> ride }
            .flatMapLatest { ride ->
                if (ride == null) {
                    flowOf(emptyList())
                } else {
                    repository.observeTypingStatus(ride.userId, ride.id)
                        .catch { emit(emptyList()) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val typingClockFlow = kotlinx.coroutines.flow.flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_500L)
        }
    }

    val isPeerTypingState: StateFlow<Boolean> =
        combine(chatTypingStatusesFlow, _preferredChatRole, typingClockFlow) { statuses, preferredRole, nowMs ->
            statuses.any { status ->
                val isPeer = status.userId != currentUserId ||
                    (preferredRole != null && status.userRole != preferredRole)
                val tsMs = status.lastTypingAt?.toDate()?.time ?: 0L
                val isFresh = tsMs == 0L || (nowMs - tsMs) in -2_000L..6_500L
                status.isTyping && isPeer && isFresh
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val activeRideMessagesState: StateFlow<List<RideChatMessage>> =
        combine(activeChatRideFlow, confirmedRideMessagesFlow, _pendingChatMessages) { ride, snapshotPair, pending ->
            val currentRideKey = ride?.let { "${it.userId}:${it.id}" }
            val confirmed = if (snapshotPair != null && snapshotPair.first == currentRideKey) {
                snapshotPair.second
            } else {
                emptyList()
            }
            val confirmedIds = confirmed.map { it.id }.toSet()
            val confirmedClientIds = confirmed.mapNotNull { it.clientMsgId.takeIf(String::isNotBlank) }.toSet()
            val ridePending = pending.filter { msg ->
                ride != null && msg.rideId == ride.id &&
                    msg.id !in confirmedIds &&
                    (msg.clientMsgId.isBlank() || msg.clientMsgId !in confirmedClientIds)
            }
            confirmed + ridePending
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    viewModelScope.launch { repository.registerCurrentFcmToken(token) }
                }
            }
        }
        viewModelScope.launch {
            combine(activeChatRideFlow, confirmedRideMessagesFlow) { ride, snapshotPair -> ride to snapshotPair }
                .collect { (ride, snapshotPair) ->
                    val rideKey = ride?.let { "${it.userId}:${it.id}" }
                    if (rideKey != activeChatRideKey) {
                        activeChatRideKey = rideKey
                        chatInitialSnapshotLoaded = false
                        seenChatMessageIds.clear()
                        _unreadChatCount.value = 0
                        _pendingChatMessages.value = emptyList()
                        _chatError.value = null
                        _chatPageLimit.value = 60
                        _hasMoreChatMessages.value = false
                        _isLoadingOlderChat.value = false
                        ActiveChatTracker.setOpenChat(if (_isChatSheetOpen.value) ride?.id else null)
                    }
                    if (ride == null || rideKey == null) return@collect
                    // Only treat emissions matching the current ride as a real Firestore snapshot
                    if (snapshotPair == null || snapshotPair.first != rideKey) return@collect
                    val msgs = snapshotPair.second
                    val preferredRole = _preferredChatRole.value
                    fun isPeerMessage(msg: RideChatMessage): Boolean =
                        msg.senderId != currentUserId || (preferredRole != null && msg.senderRole != preferredRole)

                    // Automatically update delivery/read receipts for peer messages
                    val peerMessages = msgs.filter(::isPeerMessage)
                    if (_isChatSheetOpen.value) {
                        val unreadPeerMsgs = peerMessages.filter { it.status != "read" || it.readAt == null }
                        if (unreadPeerMsgs.isNotEmpty()) {
                            val readerRole = preferredRole ?: if (ride.userId == currentUserId) "passenger" else "driver"
                            launch {
                                repository.markMessagesRead(ride.userId, ride.id, unreadPeerMsgs, readerRole)
                            }
                        }
                    } else {
                        val undeliveredPeerMsgs = peerMessages.filter { it.status == "sent" && it.deliveredAt == null }
                        if (undeliveredPeerMsgs.isNotEmpty()) {
                            launch {
                                repository.markMessagesDelivered(ride.userId, ride.id, undeliveredPeerMsgs)
                            }
                        }
                    }

                    if (!chatInitialSnapshotLoaded) {
                        val recentCutoffMs = System.currentTimeMillis() - 90_000L
                        val recentUnread = msgs.filter { msg ->
                            isPeerMessage(msg) &&
                                msg.status != "read" &&
                                (msg.createdAt?.toDate()?.time ?: Long.MAX_VALUE) >= recentCutoffMs
                        }
                        seenChatMessageIds += msgs.map { it.id }
                        chatInitialSnapshotLoaded = true
                        if (recentUnread.isNotEmpty() && !_isChatSheetOpen.value) {
                            _unreadChatCount.update { it + recentUnread.size }
                            val latest = recentUnread.last()
                            val alertTitle = "رسالة جديدة من ${latest.senderName}"
                            _rideAlertEvents.tryEmit(alertTitle to latest.text)
                            repository.addRideNotification(alertTitle, latest.text, "ride")
                        }
                        return@collect
                    }
                    val unseenFromPeer = msgs.filter { msg ->
                        msg.id !in seenChatMessageIds && isPeerMessage(msg)
                    }
                    if (unseenFromPeer.isNotEmpty()) {
                        seenChatMessageIds += unseenFromPeer.map { it.id }
                        if (!_isChatSheetOpen.value) {
                            _unreadChatCount.update { it + unseenFromPeer.size }
                            val latest = unseenFromPeer.last()
                            val alertTitle = "رسالة جديدة من ${latest.senderName}"
                            _rideAlertEvents.tryEmit(alertTitle to latest.text)
                            repository.addRideNotification(alertTitle, latest.text, "ride")
                        }
                    }
                    seenChatMessageIds += msgs.map { it.id }
                }
        }
        viewModelScope.launch {
            repository.ensureInitialProfile(
                displayName = initialDisplayName,
                email = initialEmail,
                phoneNumber = initialPhoneNumber
            )
        }
        observeLiveFleet()
        viewModelScope.launch {
            while (isActive) {
                _searchingRides.value = eligibleDriverRequests(_allSearchingRides.value, System.currentTimeMillis())
                delay(1_000L)
            }
        }
        viewModelScope.launch {
            val timeoutJobs = mutableMapOf<String, Job>()
            ridesState.collect { state ->
                val rides = (state as? UiState.Success)?.data ?: return@collect
                val searching = rides.filter { it.statusEnum == RideStatus.SEARCHING }
                val searchingIds = searching.mapTo(mutableSetOf()) { it.id }
                timeoutJobs.keys.filterNot(searchingIds::contains).forEach { id ->
                    timeoutJobs.remove(id)?.cancel()
                }
                searching.forEach { ride ->
                    if (ride.id !in timeoutJobs) {
                        val createdAtMs = ride.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        val remainingMs = (createdAtMs + 5 * 60_000L - System.currentTimeMillis()).coerceAtLeast(0L)
                        timeoutJobs[ride.id] = launch {
                            delay(remainingMs)
                            while (isActive) {
                                val result = repository.expireSearchingRideIfTimedOut(ride)
                                if (result.isSuccess) break
                                Log.e(TAG, "Failed to expire unanswered ride ${ride.id}", result.exceptionOrNull())
                                delay(30_000L)
                            }
                            timeoutJobs.remove(ride.id)
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            repository.observeDriverProfile(currentUserId)
                .catch { error -> Log.w(TAG, "Driver profile stream error", error); emit(null) }
                .collect { driverDoc ->
                    _driverProfile.value = driverDoc
                    if (driverDoc?.verificationStatus == "approved") {
                        startApprovedDriverListeners()
                    }
                }
        }
        viewModelScope.launch {
            driverApplicationState.collect { state ->
                val app = (state as? UiState.Success)?.data
                if (app?.status == "approved") {
                    repository.ensureApprovedDriverProfile(currentUserId)
                    startApprovedDriverListeners()
                }
            }
        }
        viewModelScope.launch {
            val previousStatuses = mutableMapOf<String, RideStatus>()
            val previousDeclinedDrivers = mutableMapOf<String, Set<String>>()
            var initialSnapshotSeeded = false
            val activeStatuses = setOf(
                RideStatus.SEARCHING,
                RideStatus.ASSIGNED,
                RideStatus.ARRIVED,
                RideStatus.IN_PROGRESS
            )
            ridesState.collect { state ->
                if (state !is UiState.Success) return@collect
                val rides = state.data
                if (!initialSnapshotSeeded) {
                    rides.forEach { ride ->
                        previousStatuses[ride.id] = ride.statusEnum
                        previousDeclinedDrivers[ride.id] = ride.declinedDriverIds.toSet()
                    }
                    initialSnapshotSeeded = true
                    return@collect
                }
                rides.forEach { ride ->
                    val currentStatus = ride.statusEnum
                    val previousStatus = previousStatuses.put(ride.id, currentStatus)
                    val priorDeclines = previousDeclinedDrivers.put(ride.id, ride.declinedDriverIds.toSet()).orEmpty()
                    val declineEventKey = "${ride.id}:${ride.declinedDriverIds.size}"
                    if (currentStatus == RideStatus.SEARCHING &&
                        ride.declinedDriverIds.any { it !in priorDeclines } &&
                        notifiedDeclinedRideIds.add(declineEventKey)
                    ) {
                        val title = "تم رفض الطلب"
                        val body = "السائق اعتذر عن الطلب، وجاري البحث عن عربية أخرى."
                        _rideAlertEvents.tryEmit(title to body)
                        repository.addRideNotification(title, body, "ride")
                    }
                    // Emit the approach notification when live driver coordinates enter 500 m.
                    // Coordinates update independently of ride status, so this check must run on
                    // every rides snapshot, not only inside the status-transition branch.
                    if (currentStatus == RideStatus.ASSIGNED &&
                        ride.driverLat != null && ride.driverLng != null &&
                        DreamlandCatalog.haversineKm(
                            ride.driverLat, ride.driverLng, ride.pickupLat, ride.pickupLng
                        ) <= 0.5 && notifiedApproachingRideIds.add(ride.id)
                    ) {
                        val title = "العربية قربت توصل"
                        val body = "العربية ${ride.vehicleModel?.let { Regex("\\d+").find(it)?.value } ?: "المخصصة لك"} على بُعد أقل من 500 متر من نقطة الالتقاء."
                        _rideAlertEvents.tryEmit(title to body)
                        repository.addRideNotification(title, body, "ride")
                    }
                    if (previousStatus != null && previousStatus != currentStatus) {
                        when (currentStatus) {
                            RideStatus.ASSIGNED -> {
                                if (previousStatus == RideStatus.SEARCHING) {
                                    _soundCueEvents.tryEmit(AppSoundCue.RIDE_ASSIGNED)
                                }
                            }
                            RideStatus.ARRIVED -> {
                                if (previousStatus in activeStatuses && notifiedArrivedRideIds.add(ride.id)) {
                                    _soundCueEvents.tryEmit(AppSoundCue.DRIVER_ARRIVED)
                                    val title = "السائق وصل إلى نقطة الالتقاء"
                                    val body = "وصل ${ride.driverName ?: "السائق"} إلى ${ride.pickupName}."
                                    _rideAlertEvents.tryEmit(title to body)
                                    repository.addRideNotification(title, body, "ride")
                                }
                            }
                            RideStatus.IN_PROGRESS -> {
                                if (previousStatus in activeStatuses && notifiedInProgressRideIds.add(ride.id)) {
                                    val title = "بدأت رحلتك"
                                    val body = "انطلقت الرحلة إلى ${ride.destinationName}. رحلة آمنة!"
                                    _rideAlertEvents.tryEmit(title to body)
                                    repository.addRideNotification(title, body, "ride")
                                }
                            }
                            RideStatus.COMPLETED -> {
                                if (previousStatus in activeStatuses && notifiedCompletedRideIds.add(ride.id)) {
                                    val title = "اكتملت الرحلة"
                                    val body = "تم تحصيل ${ride.fareEgp.toInt()} ج.م. شكراً لركوبك مع الفيومي ترانسبورت!"
                                    _rideAlertEvents.tryEmit(title to body)
                                    repository.addRideNotification(title, body, "ride")
                                }
                            }
                            RideStatus.CANCELLED -> {
                                if (previousStatus in activeStatuses) {
                                    _soundCueEvents.tryEmit(AppSoundCue.ORDER_CANCELLED)
                                }
                            }
                            RideStatus.NO_DRIVERS_AVAILABLE -> {
                                if (notifiedNoDriverRideIds.add(ride.id)) {
                                    val title = "لا توجد عربيات متاحة حالياً"
                                    val body = "لم يتمكن أي سائق من قبول الطلب. يمكنك إعادة البحث الآن."
                                    _rideAlertEvents.tryEmit(title to body)
                                    repository.addRideNotification(title, body, "ride")
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    private fun observeLiveFleet() {
        viewModelScope.launch {
            repository.observeFleetDrivers().catch { error -> Log.w(TAG, "Live fleet stream error", error); emit(emptyList()) }
                .collect { drivers ->
                    _fleetDrivers.value = drivers
                    _fleetCars.value = drivers.filter { driver ->
                        (driver.status == "available" || driver.status == "busy") &&
                            driver.lat.isFinite() && driver.lng.isFinite() &&
                            driver.lat in -90.0..90.0 && driver.lng in -180.0..180.0 &&
                            (driver.lat != 0.0 || driver.lng != 0.0)
                    }.map { driver ->
                        ShuttleFleetCar(
                            driverId = driver.id,
                            vehicleId = driver.activeVehicleId,
                            carNumber = driver.carNumber,
                            driverName = driver.fullName,
                            plateNumber = driver.plateNumber,
                            vehicleModel = driver.vehicleModel,
                            latitude = driver.lat,
                            longitude = driver.lng,
                            locationUpdatedAtMillis = driver.locationUpdatedAt,
                            heading = driver.heading.toFloat(),
                            currentZoneName = if (driver.status == "busy") "في رحلة" else "متاح الآن",
                            etaMinutes = 0,
                            isAvailable = driver.status == "available",
                            isOnline = driver.status == "available" || driver.status == "busy"
                        )
                    }
                }
        }
    }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    fun showToast(message: String, isError: Boolean = false) {
        _bookingState.update { it.copy(toastMessage = message, toastIsError = isError) }
    }

    fun dismissToast() {
        _bookingState.update { it.copy(toastMessage = null) }
    }

    fun setPickup(location: DreamlandLocation) {
        _bookingState.update { it.copy(pickup = location) }
    }

    fun setDestination(location: DreamlandLocation) {
        _bookingState.update { it.copy(destination = location) }
    }

    fun swapLocations() {
        _bookingState.update {
            it.copy(pickup = it.destination, destination = it.pickup)
        }
    }

    fun selectRideMode(mode: RideMode) {
        _bookingState.update { it.copy(rideMode = mode) }
    }

    fun selectShuttleCar(carNumber: String?) {
        _bookingState.update { it.copy(selectedCarNumber = carNumber) }
    }

    fun updateLiveGpsLocation(lat: Double, lng: Double, centerAsPickup: Boolean = false) {
        if (!lat.isFinite() || !lng.isFinite() || lat !in -90.0..90.0 || lng !in -180.0..180.0) {
            Log.w(TAG, "Ignoring invalid device coordinates")
            return
        }
        val nearestZoneEntry = DreamlandCatalog.places.minByOrNull {
            DreamlandCatalog.haversineKm(lat, lng, it.latitude, it.longitude)
        }
        val nearestDistanceKm = nearestZoneEntry?.let {
            DreamlandCatalog.haversineKm(lat, lng, it.latitude, it.longitude)
        } ?: Double.MAX_VALUE
        val matchedZone = nearestZoneEntry?.takeIf { nearestDistanceKm <= 1.2 }
        val insideCorridor = DreamlandCatalog.isInsideDreamlandCorridor(lat, lng)
        _bookingState.update { state ->
            val updatedPickup = if (centerAsPickup) {
                DreamlandLocation(
                    id = if (insideCorridor && matchedZone != null) matchedZone.id else "gps_current",
                    name = if (insideCorridor && matchedZone != null) {
                        "موقعي الحالي (قرب ${matchedZone.name})"
                    } else if (insideCorridor) {
                        "موقعي الحالي (داخل دريم لاند)"
                    } else {
                        "موقعي الحالي (GPS)"
                    },
                    area = if (insideCorridor) "تحديد دقيق داخل نطاق دريم لاند" else "تم التحديد عبر GPS",
                    latitude = lat,
                    longitude = lng,
                    zoneTier = matchedZone?.zoneTier ?: DreamlandZoneTier.INTERNAL_REGULAR,
                    isInsideDreamland = matchedZone?.isInsideDreamland ?: insideCorridor
                )
            } else {
                state.pickup
            }
            state.copy(
                currentLocationLat = lat,
                currentLocationLng = lng,
                hasLiveGpsFix = true,
                pickup = updatedPickup
            )
        }
    }

    fun setResolvedGpsPickup(resolved: DreamlandLocation) {
        _bookingState.update { state ->
            val currentPickup = state.pickup ?: return@update state
            val distanceKm = DreamlandCatalog.haversineKm(
                currentPickup.latitude,
                currentPickup.longitude,
                resolved.latitude,
                resolved.longitude
            )
            // Avoid overwriting if the user manually picked a different location while geocoding ran
            if (distanceKm > 0.25) return@update state
            state.copy(pickup = resolved)
        }
    }

    /**
     * Update live driver location for real-time tracking UI
     */
    fun updateDriverLiveLocation(
        driverLat: Double,
        driverLng: Double,
        driverHeading: Float,
        driverCarNumber: String,
        driverName: String
    ) {
        _bookingState.update { state ->
            state.copy(
                driverLat = driverLat,
                driverLng = driverLng,
                driverHeading = driverHeading,
                driverCarNumber = driverCarNumber,
                driverName = driverName
            )
        }
    }

    fun clearDriverLiveLocation() {
        _bookingState.update { state ->
            state.copy(
                driverLat = null,
                driverLng = null,
                driverHeading = 0f,
                driverCarNumber = null,
                driverName = null
            )
        }
    }

    fun completeOnboardingStep(
        displayName: String,
        phoneNumber: String,
        phoneVerified: Boolean,
        city: String,
        passkeyEnabled: Boolean
    ) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val result = repository.updateProfileFields(
                displayName = displayName,
                phoneNumber = phoneNumber,
                phoneVerified = phoneVerified,
                city = city,
                passkeyEnabled = passkeyEnabled
            )
            _bookingState.update {
                it.copy(
                    isMutating = false,
                    onboardingDismissedThisSession = result.isSuccess || it.onboardingDismissedThisSession,
                    toastMessage = if (result.isSuccess) "تم حفظ بيانات ملفك الشخصي بنجاح" else "تعذر حفظ البيانات، حاول مجدداً",
                    toastIsError = result.isFailure
                )
            }
        }
    }

    fun dismissOnboardingForSession() {
        _bookingState.update { it.copy(onboardingDismissedThisSession = true) }
    }

    fun confirmRideBooking() {
        val draft = _bookingState.value
        if (draft.isBookingSubmitting) return
        if (draft.pickup.name == draft.destination.name) {
            showToast("يرجى اختيار وجهة مختلفة عن نقطة الانطلاق", isError = true)
            return
        }
        viewModelScope.launch {
            _bookingState.update { it.copy(isBookingSubmitting = true) }
            val selectedCar = draft.selectedCarNumber?.let { number ->
                _fleetCars.value.firstOrNull { it.carNumber == number && it.isAvailable }
            }
            if (draft.selectedCarNumber != null && selectedCar == null) {
                _bookingState.update { it.copy(isBookingSubmitting = false) }
                showToast("العربية المختارة لم تعد متاحة. اختر عربية أخرى أو أقرب عربية.", isError = true)
                return@launch
            }
            val result = repository.createRideBooking(
                pickupName = draft.pickup.name,
                pickupLat = draft.pickup.latitude,
                pickupLng = draft.pickup.longitude,
                destinationName = draft.destination.name,
                destinationLat = draft.destination.latitude,
                destinationLng = draft.destination.longitude,
                distanceKm = draft.estimatedDistanceKm,
                durationMinutes = draft.estimatedDurationMinutes,
                fareEgp = draft.estimatedFareEgp,
                vehicleTier = VehicleTier.SHUTTLE,
                rideMode = draft.rideMode,
                buildingDetails = draft.buildingDetails,
                targetDriverId = selectedCar?.driverId,
                vehicleId = selectedCar?.vehicleId
            )
            _bookingState.update { it.copy(isBookingSubmitting = false) }
            result.onSuccess { createdRide ->
                _soundCueEvents.tryEmit(AppSoundCue.ORDER_PLACED)
                val dispatchTarget = if (selectedCar == null) "أقرب عربية" else "العربية المختارة"
                showToast("تم إرسال الطلب إلى $dispatchTarget • ${createdRide.distanceKm} كم • ${createdRide.fareEgp.toInt()} ج.م")
                repository.addRideNotification(
                    title = "تم استلام طلب الرحلة",
                    body = "من ${draft.pickup.name} إلى ${draft.destination.name} • ${createdRide.fareEgp.toInt()} ج.م (${draft.rideMode.arabicLabel})"
                )
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "تعذر تأكيد الحجز", isError = true)
            }
        }
    }

    fun retryRideSearch(ride: RideBooking) {
        if (_bookingState.value.isBookingSubmitting) return
        viewModelScope.launch {
            _bookingState.update { it.copy(isBookingSubmitting = true) }
            val result = repository.createRideBooking(
                pickupName = ride.pickupName,
                pickupLat = ride.pickupLat,
                pickupLng = ride.pickupLng,
                destinationName = ride.destinationName,
                destinationLat = ride.destinationLat,
                destinationLng = ride.destinationLng,
                distanceKm = ride.distanceKm,
                durationMinutes = ride.durationMinutes,
                fareEgp = ride.fareEgp,
                vehicleTier = ride.vehicleTierEnum,
                rideMode = ride.rideModeEnum,
                buildingDetails = ride.buildingDetails
            )
            _bookingState.update { it.copy(isBookingSubmitting = false) }
            result.onSuccess {
                showToast("بدأنا البحث مرة أخرى عن عربية متاحة")
                repository.addRideNotification("تمت إعادة البحث عن عربية", "طلبك الجديد قيد البحث الآن.", "ride")
            }.onFailure { error -> showToast(error.localizedMessage ?: "تعذرت إعادة البحث", true) }
        }
    }

    private fun eligibleDriverRequests(rides: List<RideBooking>, nowMillis: Long): List<RideBooking> {
        val driverId = _driverProfile.value?.id?.takeIf(String::isNotBlank) ?: currentUserId
        return rides.filter { ride ->
            val expiresAt = ride.targetDriverExpiresAt?.toDate()?.time
            driverId !in ride.declinedDriverIds &&
                (ride.targetDriverId.isNullOrBlank() || ride.targetDriverId == driverId ||
                    (expiresAt != null && expiresAt <= nowMillis))
        }
    }

    fun setDriverOnline(online: Boolean) {
        viewModelScope.launch {
            if (!online && driverRidesState.value.any {
                    it.statusEnum == RideStatus.ASSIGNED || it.statusEnum == RideStatus.ARRIVED || it.statusEnum == RideStatus.IN_PROGRESS
                }) {
                showToast("أكمل الرحلة الحالية قبل إيقاف استقبال الرحلات", true)
                return@launch
            }
            val result = if (online) {
                val alreadyApproved = _driverProfile.value?.verificationStatus == "approved"
                if (alreadyApproved) {
                    repository.setDriverOnline(currentUserId, true)
                } else {
                    val profileResult = repository.ensureApprovedDriverProfile(currentUserId)
                    if (profileResult.isSuccess) repository.setDriverOnline(currentUserId, true) else profileResult
                }
            } else repository.setDriverOnline(currentUserId, false)
            if (result.isSuccess) showToast(if (online) "أنت متاح لاستقبال الرحلات" else "تم إيقاف استقبال الرحلات")
            else {
                val error = result.exceptionOrNull()
                val firestoreError = error?.let(::unwrapFirestoreException)
                Log.e(TAG, "Failed to change driver availability", error)
                val message = when (firestoreError?.code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                        "رفضت قاعدة بيانات Firestore تحديث الحالة (PERMISSION_DENIED). تأكد من وجود عربية معتمدة ومن نشر أحدث ملف firestore.rules، أو سجّل الخروج والدخول لتحديث الصلاحية."
                    FirebaseFirestoreException.Code.UNAVAILABLE ->
                        "تعذر الاتصال بالخادم. حالة استقبال الرحلات لم تتغير؛ تحقق من الإنترنت وحاول مجدداً."
                    else -> error?.localizedMessage ?: "تعذر تحديث حالة السائق"
                }
                showToast(message, true)
            }
        }
    }

    fun submitDriverVehicle(
        vehicleModel: String,
        vehicleColor: String,
        carNumber: String,
        plateNumber: String,
        photoUris: Map<String, android.net.Uri>
    ) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val documentTypes = mapOf(
                "front" to "vehicle_front",
                "rear" to "vehicle_rear",
                "left" to "vehicle_left",
                "right" to "vehicle_right",
                "interior" to "vehicle_interior"
            )
            var error: Throwable? = null
            val photoUrls = linkedMapOf<String, String>()
            for ((key, type) in documentTypes) {
                val uri = photoUris[key]
                if (uri == null) {
                    error = IllegalArgumentException("أكمل صور العربية الخمسة قبل الإرسال")
                    break
                }
                val uploaded = repository.uploadDriverDocument(uri, type)
                if (uploaded.isFailure) {
                    error = uploaded.exceptionOrNull()
                    break
                }
                photoUrls[key] = uploaded.getOrThrow()
            }
            val result = if (error == null) {
                repository.submitDriverVehicle(vehicleModel, vehicleColor, carNumber, plateNumber, photoUrls)
            } else Result.failure(error!!)
            _bookingState.update { it.copy(isMutating = false) }
            if (result.isSuccess) showToast("تم إرسال بيانات العربية وصورها للمراجعة الإدارية")
            else {
                val err = result.exceptionOrNull()
                val raw = err?.localizedMessage.orEmpty()
                val friendly = when {
                    raw.contains("NOT_FOUND", ignoreCase = true) || raw.equals("not found", ignoreCase = true) ->
                        "تعذر إتمام إرسال العربية (لم يتم العثور على ملف السائق أو خدمة الصور)."
                    else -> friendlyDriverError(err, "تعذر إرسال طلب العربية")
                }
                showToast(friendly, isError = true)
            }
        }
    }

    fun requestDriverVehicleRemoval(vehicleId: String) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val result = repository.requestDriverVehicleRemoval(vehicleId)
            _bookingState.update { it.copy(isMutating = false) }
            if (result.isSuccess) showToast("تم إرسال طلب إزالة العربية للمراجعة")
            else showToast(result.exceptionOrNull()?.localizedMessage ?: "تعذر إرسال طلب الإزالة", isError = true)
        }
    }

    fun setActiveDriverVehicle(vehicleId: String) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val result = repository.setActiveDriverVehicle(vehicleId)
            _bookingState.update { it.copy(isMutating = false) }
            if (result.isSuccess) showToast("تم اختيار العربية للعمل")
            else showToast(result.exceptionOrNull()?.localizedMessage ?: "تعذر اختيار العربية", isError = true)
        }
    }

    fun adminReviewDriverVehicle(vehicle: DriverVehicle, approve: Boolean, reason: String = "") {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val result = repository.reviewDriverVehicle(vehicle, approve, reason)
            _bookingState.update { it.copy(isMutating = false) }
            if (result.isSuccess) showToast(if (approve) "تم اعتماد طلب العربية" else "تم رفض طلب العربية")
            else showToast(result.exceptionOrNull()?.localizedMessage ?: "تعذرت مراجعة الطلب", isError = true)
        }
    }

    fun retrySearchingRides() {
        _searchingRidesRetry.update { it + 1 }
    }

    fun publishDriverLocation(lat: Double, lng: Double, heading: Float) {
        viewModelScope.launch { repository.publishDriverLocation(currentUserId, lat, lng, heading) }
    }

    fun driverAdvanceRide(ride: RideBooking, status: RideStatus, pickupPin: String? = null) {
        viewModelScope.launch {
            val result = if (status == RideStatus.IN_PROGRESS && pickupPin != null) {
                repository.startRideWithPin(ride, pickupPin)
            } else {
                repository.updateDriverRideStatus(ride, status)
            }
            if (result.isSuccess) showToast(if (status == RideStatus.IN_PROGRESS) "بدأت الرحلة" else "تم تحصيل التعريفة وإنهاء الرحلة")
            else showToast(friendlyDriverError(result.exceptionOrNull(), "تعذر تحديث الرحلة"), true)
        }
    }

    fun acceptRideRequest(ride: RideBooking) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val result = repository.acceptRideRequest(ride)
            _bookingState.update { it.copy(isMutating = false) }
            if (result.isSuccess) showToast("تم قبول الرحلة • توجه لنقطة الالتقاء")
            else showToast(friendlyDriverError(result.exceptionOrNull(), "تعذر قبول الطلب"), true)
        }
    }

    fun declineRideRequest(rideId: String) {
        if (_bookingState.value.isMutating) return
        _bookingState.update { it.copy(isMutating = true) }
        _declinedRideIds.update { it + rideId }
        viewModelScope.launch {
            try {
                val ride = searchingRidesState.value.firstOrNull { it.id == rideId }
                if (ride == null) {
                    _declinedRideIds.update { it - rideId }
                    showToast("الطلب لم يعد متاحاً", true)
                    return@launch
                }
                val result = repository.declineRideRequest(ride)
                if (result.isSuccess) {
                    showToast("تم رفض الطلب وإتاحته لسائق آخر")
                } else {
                    _declinedRideIds.update { it - rideId }
                    showToast(friendlyDriverError(result.exceptionOrNull(), "تعذر رفض الطلب حالياً"), true)
                }
            } finally {
                _bookingState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun markDriverArrived(ride: RideBooking) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val result = repository.markDriverArrived(ride)
            _bookingState.update { it.copy(isMutating = false) }
            if (result.isSuccess) showToast("تم تأكيد الوصول لنقطة الالتقاء")
            else showToast(friendlyDriverError(result.exceptionOrNull(), "تعذر تحديث الوصول"), true)
        }
    }

    fun cancelDriverRide(ride: RideBooking) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val result = repository.cancelDriverRide(ride)
            _bookingState.update { it.copy(isMutating = false) }
            if (result.isSuccess && result.getOrDefault(false)) showToast("تم إلغاء الرحلة وإتاحة الحساب للطلبات")
            else if (result.isSuccess) showToast("تم إلغاء الرحلة. فعّل التوفر لاستقبال طلبات جديدة")
            else showToast(friendlyDriverError(result.exceptionOrNull(), "تعذر إلغاء الرحلة"), true)
        }
    }

    private fun friendlyDriverError(error: Throwable?, fallback: String): String {
        val firestoreError = error?.let(::unwrapFirestoreException)
        return when (firestoreError?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "تعذرت العملية لعدم اكتمال الصلاحية. تأكد من تفعيل حسابك وعربيتك ثم سجّل الخروج والدخول."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "تعذر الاتصال بالخادم حالياً. تحقق من الإنترنت وحاول مجدداً."
            else -> error?.localizedMessage ?: fallback
        }
    }

    fun setDriverGateQueue(gateId: String?) {
        viewModelScope.launch {
            val result = repository.updateDriverGateQueue(currentUserId, gateId)
            result.onSuccess { coords ->
                if (coords != null) {
                    _bookingState.update {
                        it.copy(
                            currentLocationLat = coords.first,
                            currentLocationLng = coords.second,
                            hasLiveGpsFix = true
                        )
                    }
                }
                _driverMapRecenterTrigger.update { it + 1 }
                val msg = when (gateId) {
                    "gate_2" -> "تم تثبيت موقعك على بوابة 2 والانضمام للطابور"
                    "gate_3" -> "تم تثبيت موقعك على بوابة 3 والانضمام للطابور"
                    else -> "أنت الآن في وضع التجوال الحر (GPS مباشر)"
                }
                showToast(msg)
            }.onFailure { error ->
                Log.e(TAG, "Failed to update driver gate queue", error)
                val code = error.let(::unwrapFirestoreException)?.code
                showToast(
                    when (code) {
                        FirebaseFirestoreException.Code.PERMISSION_DENIED -> "لا تملك صلاحية تحديث طابور البوابة. سجّل الخروج والدخول بعد اعتماد الحساب."
                        FirebaseFirestoreException.Code.UNAVAILABLE -> "الاتصال بالخادم غير متاح؛ لم يتغير طابور البوابة. حاول مجدداً."
                        else -> error.localizedMessage ?: "تعذر تحديث طابور البوابة"
                    },
                    true
                )
            }
        }
    }

    fun setChatPortalRole(isDriver: Boolean) {
        val nextRole = if (isDriver) "driver" else "passenger"
        if (_preferredChatRole.value != nextRole) {
            _preferredChatRole.value = nextRole
        }
    }

    fun retryAdminRatings() {
        _adminRatingsErrorState.value = null
        _adminRatingsRetry.update { it + 1 }
    }

    fun setChatSheetOpen(open: Boolean) {
        _isChatSheetOpen.value = open
        val ride = activeChatRideFlow.value
        ActiveChatTracker.setOpenChat(if (open) ride?.id else null)
        if (open) {
            seenChatMessageIds += activeRideMessagesState.value.map { it.id }
            _unreadChatCount.value = 0
            if (ride != null) {
                val preferredRole = _preferredChatRole.value
                val readerRole = preferredRole ?: if (ride.userId == currentUserId) "passenger" else "driver"
                val unreadPeer = activeRideMessagesState.value.filter { msg ->
                    val isPeer = msg.senderId != currentUserId || (preferredRole != null && msg.senderRole != preferredRole)
                    isPeer && (msg.status != "read" || msg.readAt == null)
                }
                viewModelScope.launch {
                    repository.markMessagesRead(ride.userId, ride.id, unreadPeer, readerRole)
                }
            }
        } else if (ride != null) {
            clearLocalTyping(ride)
        }
    }

    fun loadOlderChatMessages() {
        if (!_hasMoreChatMessages.value || _isLoadingOlderChat.value) return
        _isLoadingOlderChat.value = true
        _chatPageLimit.update { (it + 50).coerceAtMost(400) }
    }

    fun onChatDraftChanged(ride: RideBooking, isDriver: Boolean, draftText: String) {
        typingDebounceJob?.cancel()
        typingIdleClearJob?.cancel()
        if (ride.statusEnum !in setOf(RideStatus.ASSIGNED, RideStatus.ARRIVED, RideStatus.IN_PROGRESS)) {
            clearLocalTyping(ride)
            return
        }
        val role = if (isDriver) "driver" else "passenger"
        if (draftText.isBlank()) {
            clearLocalTyping(ride)
            return
        }
        typingDebounceJob = viewModelScope.launch {
            delay(350L)
            val now = System.currentTimeMillis()
            if (!isLocalTypingActive || (now - lastTypingSentAtMs) > 2_000L) {
                isLocalTypingActive = true
                lastTypingSentAtMs = now
                repository.setTypingStatus(ride.userId, ride.id, role, isTyping = true)
            }
        }
        typingIdleClearJob = viewModelScope.launch {
            delay(2_600L)
            clearLocalTyping(ride)
        }
    }

    private fun clearLocalTyping(ride: RideBooking) {
        typingDebounceJob?.cancel()
        typingIdleClearJob?.cancel()
        if (!isLocalTypingActive) return
        isLocalTypingActive = false
        lastTypingSentAtMs = 0L
        viewModelScope.launch {
            repository.setTypingStatus(ride.userId, ride.id, "passenger", isTyping = false)
        }
    }

    fun retryChatStream() {
        _chatError.value = null
        _chatStreamRetry.update { it + 1 }
    }

    fun clearChatError() {
        _chatError.value = null
    }

    fun dismissFailedChatMessage(messageId: String) {
        _pendingChatMessages.update { list -> list.filterNot { it.id == messageId } }
    }

    fun retryFailedChatMessage(ride: RideBooking, failedMessage: RideChatMessage) {
        sendRideMessage(
            ride = ride,
            isDriver = failedMessage.senderRole == "driver",
            text = failedMessage.text,
            retryClientId = failedMessage.clientMsgId.ifBlank { failedMessage.id }
        )
    }

    fun sendRideMessage(
        ride: RideBooking,
        isDriver: Boolean,
        text: String,
        retryClientId: String? = null,
        messageType: String = "text"
    ) {
        val cleanText = text.trim().take(400)
        if (cleanText.isEmpty()) return
        clearLocalTyping(ride)
        val clientId = retryClientId?.takeIf { it.isNotBlank() }
            ?: "msg_${currentUserId.take(8)}_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val profileName = (profileState.value as? UiState.Success)?.data?.displayName.orEmpty()
        val senderName = if (isDriver) {
            _driverProfile.value?.fullName?.ifBlank { null } ?: profileName.ifBlank { "الكابتن" }
        } else {
            profileName.ifBlank { "الراكب" }
        }
        val pendingMsg = RideChatMessage(
            id = clientId,
            rideId = ride.id,
            senderId = currentUserId,
            receiverId = if (isDriver) ride.userId else ride.driverId.orEmpty(),
            senderRole = if (isDriver) "driver" else "passenger",
            senderName = senderName,
            text = cleanText,
            messageType = messageType,
            status = "sending",
            clientMsgId = clientId,
            createdAt = com.google.firebase.Timestamp.now(),
            isFailedLocal = false
        )
        _chatError.value = null
        _isSendingChatMessage.value = true
        _pendingChatMessages.update { list ->
            list.filterNot { it.id == clientId || it.clientMsgId == clientId } + pendingMsg
        }

        viewModelScope.launch {
            val res = repository.sendRideMessage(
                ride = ride,
                senderRole = if (isDriver) "driver" else "passenger",
                senderName = senderName,
                text = cleanText,
                clientMsgId = clientId,
                messageType = messageType
            )
            _isSendingChatMessage.value = false
            res.onSuccess {
                // Remove optimistic copy shortly after server confirms so Firestore snapshot takes over cleanly
                delay(450L)
                _pendingChatMessages.update { list -> list.filterNot { it.id == clientId } }
            }.onFailure { error ->
                _pendingChatMessages.update { list ->
                    list.map { msg ->
                        if (msg.id == clientId) msg.copy(status = "failed", isFailedLocal = true) else msg
                    }
                }
                val message = error.localizedMessage ?: "تعذر إرسال الرسالة. حاول مرة أخرى."
                _chatError.value = message
                showToast(message, isError = true)
            }
        }
    }

    fun submitRideRating(
        ride: RideBooking,
        stars: Int,
        comment: String,
        lowRatingReason: String
    ) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val residentName = (profileState.value as? UiState.Success)?.data?.displayName.orEmpty()
            val res = repository.submitRideRating(ride, residentName, stars, comment, lowRatingReason)
            _bookingState.update { it.copy(isMutating = false) }
            if (res.isSuccess) {
                _dismissedRatingRideIds.update { it + ride.id }
                showToast("شكراً لتقييمك! يساعدنا رأيك في تحسين الخدمة.")
            } else {
                showToast(res.exceptionOrNull()?.localizedMessage ?: "تعذر إرسال التقييم", isError = true)
            }
        }
    }

    fun dismissPendingRating(rideId: String) {
        _dismissedRatingRideIds.update { it + rideId }
    }

    fun updateOnboardPassengers(delta: Int) {
        val current = _driverProfile.value?.onboardPassengerCount ?: 0
        val next = (current + delta).coerceIn(0, 4)
        if (next == current) return
        viewModelScope.launch {
            val result = repository.updateOnboardPassengerCount(currentUserId, next)
            if (result.isFailure) showToast("تعذر تحديث عدد الركاب", true)
        }
    }

    fun advanceRideStatus(rideId: String, nextStatus: RideStatus) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val res = repository.updateRideStatus(rideId, nextStatus)
            _bookingState.update { it.copy(isMutating = false) }
            res.onSuccess {
                val msg = when (nextStatus) {
                    RideStatus.ARRIVED -> "السائق وصل إلى نقطة الالتقاء"
                    RideStatus.IN_PROGRESS -> "بدأت رحلتك بأمان، نتمنى لك رحلة سعيدة"
                    RideStatus.COMPLETED -> "اكتملت الرحلة وتمت إضافتها إلى سجل الطلبات"
                    RideStatus.CANCELLED -> "تم إلغاء طلب الشاتل"
                    else -> "تم تحديث حالة الرحلة"
                }
                showToast(msg)
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "تعذر تحديث حالة الرحلة", isError = true)
            }
        }
    }

    fun updateCity(city: String) {
        viewModelScope.launch {
            val res = repository.updateProfileFields(city = city)
            if (res.isSuccess) showToast("تم تحديد المنطقة النشطة: $city")
            else showToast("تعذر تحديث المنطقة", isError = true)
        }
    }

    fun toggleDriverMode(enabled: Boolean) {
        viewModelScope.launch {
            val res = repository.updateProfileFields(driverModeActive = enabled)
            if (res.isSuccess) {
                showToast(if (enabled) "تم تفعيل وضع السائق" else "تمت العودة إلى وضع الراكب")
            } else {
                showToast("تعذر تغيير الوضع", isError = true)
            }
        }
    }

    fun updateProfileSettings(
        displayName: String? = null,
        passkeyEnabled: Boolean? = null,
        notificationsEnabled: Boolean? = null
    ) {
        viewModelScope.launch {
            val res = repository.updateProfileFields(
                displayName = displayName,
                passkeyEnabled = passkeyEnabled,
                notificationsEnabled = notificationsEnabled
            )
            if (res.isSuccess) showToast("تم تحديث الإعدادات")
            else showToast("تعذر حفظ الإعدادات", isError = true)
        }
    }

    fun uploadProfilePhoto(uri: Uri) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val uploadResult = repository.uploadUserProfilePhoto(uri)
            val url = uploadResult.getOrNull()
            if (url != null) {
                val saveRes = repository.updateProfileFields(photoUrl = url)
                _bookingState.update { it.copy(isMutating = false) }
                if (saveRes.isSuccess) {
                    showToast("تم تحديث الصورة الشخصية بنجاح")
                } else {
                    showToast("تعذر حفظ رابط الصورة في الحساب", isError = true)
                }
            } else {
                _bookingState.update { it.copy(isMutating = false) }
                showToast(
                    uploadResult.exceptionOrNull()?.localizedMessage ?: "تعذر رفع الصورة الشخصية",
                    isError = true
                )
            }
        }
    }

    fun saveEmergencyContact(name: String, phone: String) {
        viewModelScope.launch {
            val res = repository.updateProfileFields(
                emergencyContactName = name,
                emergencyContactPhone = phone
            )
            if (res.isSuccess) showToast("تم حفظ جهة اتصال الطوارئ")
            else showToast("تعذر حفظ جهة الاتصال", isError = true)
        }
    }

    fun addSavedAddress(
        label: String,
        addressText: String,
        category: AddressCategory,
        latitude: Double,
        longitude: Double
    ) {
        viewModelScope.launch {
            val res = repository.saveAddress(label, addressText, category, latitude, longitude)
            if (res.isSuccess) showToast("تم حفظ العنوان في عناويني")
            else showToast("تعذر حفظ العنوان", isError = true)
        }
    }

    fun deleteSavedAddress(addressId: String) {
        viewModelScope.launch {
            val res = repository.deleteAddress(addressId)
            if (res.isSuccess) showToast("تم حذف العنوان")
            else showToast("تعذر حذف العنوان", isError = true)
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun deleteAllNotifications() {
        viewModelScope.launch {
            val result = repository.deleteAllNotifications()
            showToast(if (result.isSuccess) "تم حذف جميع الإشعارات" else "تعذر حذف الإشعارات", isError = result.isFailure)
        }
    }

    fun setBuildingDetails(details: String) {
        _bookingState.update { it.copy(buildingDetails = details) }
    }

    fun setSafetyAudioEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val res = repository.updateSafetyAudioSetting(enabled)
            if (res.isSuccess) {
                showToast(
                    if (enabled) "تم تفعيل التسجيل الصوتي التلقائي للرحلات (الوضع الآمن)"
                    else "تم إيقاف التسجيل الصوتي التلقائي"
                )
            } else {
                showToast("تعذر تحديث إعداد التسجيل الصوتي", isError = true)
            }
        }
    }

    fun notifyRideRecordingStarted(rideId: String) {
        showToast("يتم الآن تسجيل الرحلة")
        _rideAlertEvents.tryEmit(
            "يتم الآن تسجيل الرحلة" to "يتم الآن تسجيل الرحلة صوتياً لحمايتك وأمانك، ويُرفع تلقائياً للإدارة فقط."
        )
        viewModelScope.launch {
            repository.addRideNotification(
                title = "يتم الآن تسجيل الرحلة",
                body = if (rideId.isNotBlank() && rideId != "manual") {
                    "تم بدء التسجيل الصوتي الآمن لهذه الرحلة ويُحفظ تلقائياً لمراجعة الإدارة عند الحاجة."
                } else {
                    "تم بدء التسجيل الصوتي الآمن ويُحفظ تلقائياً للإدارة."
                },
                category = "safety"
            )
        }
    }

    fun saveSafetyAudioRecording(
        rideId: String,
        localFilePath: String,
        storageUrl: String?,
        durationSeconds: Long
    ) {
        viewModelScope.launch {
            val result = repository.saveSafetyAudioRecording(
                rideId = rideId,
                localFilePath = localFilePath,
                storageUrl = storageUrl,
                durationSeconds = durationSeconds
            )
            if (result.isFailure) {
                showToast("تعذر حفظ تسجيل الأمان في لوحة الإدارة", isError = true)
            } else if (storageUrl != null) {
                showToast("تم رفع تسجيل الأمان وإضافته للوحة الإدارة")
            } else {
                showToast("التسجيل محفوظ محلياً بانتظار إعادة المحاولة للرفع")
            }
        }
    }

    fun disableRideSafetyRecordingByRider(rideId: String) {
        viewModelScope.launch {
            repository.disableRideSafetyRecordingByRider(rideId)
            showToast("تم إيقاف التسجيل الصوتي لهذه الرحلة")
        }
    }

    fun saveAndUploadSafetyAudioRecording(
        recorder: SafetyAudioRecorder,
        rideId: String,
        file: File,
        durationSeconds: Long,
        rideOwnerUserId: String = ""
    ) {
        viewModelScope.launch {
            // 1. Create record in uploading state with ride/driver metadata
            val createResult = repository.saveSafetyAudioRecording(
                rideId = rideId,
                localFilePath = file.absolutePath,
                storageUrl = null,
                durationSeconds = durationSeconds,
                status = "uploading",
                uploadError = null,
                rideOwnerUserId = rideOwnerUserId
            )
            val recordingId = createResult.getOrNull()

            if (recordingId == null) {
                val reason = createResult.exceptionOrNull()?.localizedMessage
                    ?: "تعذر إنشاء سجل الأمان في قاعدة البيانات"
                // Do not upload and report success when the admin record could not be created.
                showToast("تعذر حفظ سجل الأمان: ${reason.take(100)}", isError = true)
                return@launch
            }

            // 2. Upload audio file to storage
            val uploadResult = recorder.uploadRecordingToStorage(currentUserId, rideId, file)
            val url = uploadResult.getOrNull()
            if (url != null) {
                val updateResult = repository.updateSafetyAudioRecordingUpload(
                        recordingId = recordingId,
                        rideId = if (rideOwnerUserId.isBlank() || rideOwnerUserId == currentUserId) rideId else "",
                        storageUrl = url,
                        durationSeconds = durationSeconds,
                        status = "uploaded",
                        uploadError = null
                    )
                if (updateResult.isSuccess) {
                    showToast("تم رفع تسجيل الأمان وإضافته للوحة الإدارة")
                } else {
                    val reason = updateResult.exceptionOrNull()?.localizedMessage ?: "تعذر ربط رابط التسجيل بالسجل"
                    recorder.enqueuePendingUpload(recordingId, rideId, file.absolutePath, durationSeconds, rideOwnerUserId)
                    showToast("رُفع الملف لكن تعذر تحديث سجل الإدارة: ${reason.take(90)}", isError = true)
                }
            } else {
                val errMsg = uploadResult.exceptionOrNull()?.message ?: "تعذر رفع الملف الصوتي"
                val updateResult = repository.updateSafetyAudioRecordingUpload(
                        recordingId = recordingId,
                        rideId = if (rideOwnerUserId.isBlank() || rideOwnerUserId == currentUserId) rideId else "",
                        storageUrl = null,
                        durationSeconds = durationSeconds,
                        status = "upload_failed",
                        uploadError = errMsg
                    )
                recorder.enqueuePendingUpload(recordingId, rideId, file.absolutePath, durationSeconds, rideOwnerUserId)
                if (updateResult.isFailure) {
                    android.util.Log.e(TAG, "Could not mark safety recording upload failure", updateResult.exceptionOrNull())
                }
                showToast("تعذر رفع التسجيل الصوتي: ${errMsg.take(100)}. سيعاد رفعه تلقائياً", isError = true)
            }
        }
    }

    fun retryPendingSafetyUploads(recorder: SafetyAudioRecorder) {
        viewModelScope.launch {
            val pending = recorder.getPendingUploads()
            pending.forEach { entry ->
                val file = File(entry.localFilePath)
                val ownerMatchedRideId = if (entry.rideOwnerUserId.isBlank() || entry.rideOwnerUserId == currentUserId) entry.rideId else ""
                if (!file.isFile || file.length() == 0L) {
                    repository.updateSafetyAudioRecordingUpload(
                        recordingId = entry.recordingId,
                        rideId = ownerMatchedRideId,
                        storageUrl = null,
                        durationSeconds = entry.durationSeconds,
                        status = "upload_failed",
                        uploadError = "الملف المحلي غير موجود على الجهاز"
                    )
                    recorder.removePendingUpload(entry.recordingId)
                    return@forEach
                }
                val uploadRes = recorder.uploadRecordingToStorage(currentUserId, entry.rideId, file)
                val url = uploadRes.getOrNull()
                if (url != null) {
                    repository.updateSafetyAudioRecordingUpload(
                        recordingId = entry.recordingId,
                        rideId = ownerMatchedRideId,
                        storageUrl = url,
                        durationSeconds = entry.durationSeconds,
                        status = "uploaded",
                        uploadError = null
                    )
                    recorder.removePendingUpload(entry.recordingId)
                }
            }
        }
    }

    fun updateDriverGoalSettings(settings: DriverGoalSettings) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val res = repository.updateDriverGoalSettings(settings)
            _bookingState.update { it.copy(isMutating = false) }
            if (res.isSuccess) {
                showToast("تم تحديث الهدف اليومي للسائقين")
            } else {
                showToast("تعذر حفظ الهدف اليومي", isError = true)
            }
        }
    }

    fun submitDriverApplication(application: DriverApplication, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            suspend fun upload(value: String?, type: String): Result<String?> {
                if (value.isNullOrBlank()) return Result.success(null)
                if (!value.startsWith("content:") && !value.startsWith("file:")) return Result.success(value)
                return repository.uploadDriverDocument(Uri.parse(value), type).map { it }
            }
            val uploaded = runCatching {
                application.copy(
                    profilePhotoUrl = upload(application.profilePhotoUrl, "profile").getOrThrow(),
                    idFrontUrl = upload(application.idFrontUrl, "id_front").getOrThrow(),
                    idBackUrl = upload(application.idBackUrl, "id_back").getOrThrow(),
                    criminalRecordUrl = upload(application.criminalRecordUrl, "criminal_record").getOrThrow(),
                    licenseUrl = upload(application.licenseUrl, "license").getOrThrow()
                )
            }
            val res = uploaded.fold(
                onSuccess = { repository.submitDriverApplication(it) },
                onFailure = { Result.failure(it) }
            )
            _bookingState.update { it.copy(isMutating = false) }
            if (res.isSuccess) {
                showToast("تم إرسال طلب التسجيل ككابتن للمراجعة بنجاح")
                onSuccess()
            } else {
                val failure = uploaded.exceptionOrNull() ?: res.exceptionOrNull()
                if (failure != null) Log.e(TAG, "Driver application submission failed", failure)
                val details = generateSequence(failure) { it.cause }
                    .mapNotNull { it.message }
                    .joinToString(" ")
                    .lowercase()
                val message = when {
                    details.contains("cloudinary is not configured") ->
                        "خدمة رفع الصور غير مكتملة الإعداد حالياً. تواصل مع الدعم الفني لإكمالها."
                    details.contains("no default bucket") ||
                        details.contains("storage has not been set up") ||
                        (details.contains("bucket") && (details.contains("not found") || details.contains("does not exist"))) ->
                        "خدمة تخزين صور التحقق غير مفعّلة حالياً؛ لم يُرسل الطلب. تواصل مع مسؤول التطبيق."
                    details.contains("permission_denied") || details.contains("permission denied") ||
                        details.contains("not authorized") ->
                        "تعذر رفع الصور أو حفظ الطلب حالياً. حاول مجدداً بعد قليل."
                    details.contains("network") || details.contains("unavailable") ->
                        "الاتصال بالإنترنت غير مستقر؛ أعد المحاولة لإكمال رفع الصور وإرسال الطلب."
                    else -> "تعذر رفع مستندات الطلب أو حفظها: ${failure?.message?.take(100) ?: "خطأ غير معروف"}"
                }
                showToast(message, isError = true)
            }
        }
    }

    fun submitSupportTicket(subject: String, message: String, category: String = "safety") {
        viewModelScope.launch {
            val res = repository.submitSupportTicket(subject, message, category)
            if (res.isSuccess) showToast("تم إرسال رسالتك لفريق دعم الفيومي بنجاح")
            else showToast("تعذر إرسال الرسالة، يرجى المحاولة مرة أخرى", isError = true)
        }
    }

    fun adminApproveDriver(
        application: DriverApplication,
        vehicleColorOverride: String,
        fleetNumberOverride: String
    ) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val res = repository.approveDriverApplication(application, vehicleColorOverride, fleetNumberOverride)
            _bookingState.update { it.copy(isMutating = false) }
            if (res.isSuccess) showToast("تم اعتماد وتفعيل الكابتن بنجاح")
            else showToast(res.exceptionOrNull()?.localizedMessage ?: "تعذر اعتماد الطلب (تأكد من صلاحيات الأدمن)", isError = true)
        }
    }

    fun adminRejectDriver(application: DriverApplication, reason: String) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val res = repository.rejectDriverApplication(application, reason)
            _bookingState.update { it.copy(isMutating = false) }
            if (res.isSuccess) showToast("تم رفض الطلب وإرسال السبب للمتقدم")
            else showToast(res.exceptionOrNull()?.localizedMessage ?: "تعذر رفض الطلب", isError = true)
        }
    }

    fun adminUpdateTariff(item: OfficialTariffItem, newFareEgp: Int) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val res = repository.updateOfficialTariff(item, newFareEgp)
            _bookingState.update { it.copy(isMutating = false) }
            if (res.isSuccess) showToast("تم تحديث التعريفة الرسمية")
            else showToast(res.exceptionOrNull()?.localizedMessage ?: "تعذر تحديث التعريفة", isError = true)
        }
    }

    fun ensureOfficialTariffsSeeded() {
        viewModelScope.launch {
            val result = repository.ensureOfficialTariffsSeeded()
            if (result.isFailure) {
                Log.e(TAG, "Could not seed official tariffs", result.exceptionOrNull())
                showToast("تعذر تحميل قائمة الأسعار، يرجى المحاولة مجدداً", isError = true)
            }
        }
    }

    private fun startApprovedDriverListeners() {
        if (driverRideListenerStarted) return
        driverRideListenerStarted = true
        viewModelScope.launch {
            repository.observeDriverRides(currentUserId)
                .catch { error -> Log.w(TAG, "Driver rides stream error", error); emit(emptyList()) }
                .collect { _driverRides.value = it }
        }
        viewModelScope.launch {
            combine(_driverProfile, _driverRides) { prof, rides ->
                val hasActive = rides.any {
                    it.statusEnum in setOf(RideStatus.ASSIGNED, RideStatus.ARRIVED, RideStatus.IN_PROGRESS)
                }
                (prof?.status == "busy") && !hasActive
            }.collect { shouldHeal ->
                if (shouldHeal) {
                    delay(1_500L)
                    val stillIdle = _driverProfile.value?.status == "busy" && _driverRides.value.none {
                        it.statusEnum in setOf(RideStatus.ASSIGNED, RideStatus.ARRIVED, RideStatus.IN_PROGRESS)
                    }
                    if (stillIdle) {
                        repository.releaseDriverBusyIfIdle(currentUserId)
                    }
                }
            }
        }
        if (!driverVehicleListenerStarted) {
            driverVehicleListenerStarted = true
            viewModelScope.launch {
                repository.observeDriverVehicles(currentUserId)
                    .catch { error -> Log.w(TAG, "Driver vehicles stream error", error); emit(emptyList()) }
                    .collect { _driverVehicles.value = it }
            }
        }
        viewModelScope.launch {
            var requestListener: Job? = null
            _searchingRidesRetry.collect {
                requestListener?.cancelAndJoin()
                requestListener = launch {
                    var hasInitialRequestSnapshot = false
                    val seenRequestIds = mutableSetOf<String>()
                    repository.observeSearchingRides()
                        .retryWhen { cause, attempt ->
                            val firestoreError = unwrapFirestoreException(cause)
                            when {
                                firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && attempt == 0L -> {
                                    repository.refreshAuthToken()
                                    delay(400L)
                                    true
                                }
                                firestoreError?.code == FirebaseFirestoreException.Code.UNAVAILABLE -> {
                                    _searchingRidesError.value = "الاتصال بخدمة الرحلات غير متاح الآن؛ جاري إعادة المحاولة."
                                    delay((1_000L * (1L shl attempt.coerceAtMost(5L).toInt())).coerceAtMost(30_000L))
                                    true
                                }
                                else -> false
                            }
                        }
                        .onEach { _searchingRidesError.value = null }
                        .catch { error ->
                            val firestoreError = unwrapFirestoreException(error)
                            Log.e(TAG, "Searching rides stream error", firestoreError ?: error)
                            _searchingRidesError.value = when (firestoreError?.code) {
                                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                                    "تعذر قراءة الطلبات (PERMISSION_DENIED). تأكد من نشر قواعد Firestore وأن صلاحية السائق مفعّلة ثم سجّل الخروج والدخول."
                                FirebaseFirestoreException.Code.UNAVAILABLE ->
                                    "الاتصال بخدمة الرحلات غير متاح (UNAVAILABLE). تحقق من الإنترنت ثم أعد المحاولة."
                                FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
                                    "فهرس طلبات الرحلات ما زال قيد التجهيز. اترك الشاشة مفتوحة ثم أعد المحاولة بعد قليل."
                                else -> "تعذر تحميل الطلبات (${firestoreError?.code?.name ?: error.javaClass.simpleName}). اضغط إعادة المحاولة."
                            }
                            emit(emptyList())
                        }
                        .collect { rides ->
                            _allSearchingRides.value = rides
                            val eligible = eligibleDriverRequests(rides, System.currentTimeMillis())
                            if (hasInitialRequestSnapshot && eligible.any { seenRequestIds.add(it.id) }) {
                                _soundCueEvents.tryEmit(AppSoundCue.NEW_RIDE_REQUEST)
                            }
                            seenRequestIds += eligible.map { it.id }
                            hasInitialRequestSnapshot = true
                            _searchingRides.value = eligible
                        }
                }
            }
        }
    }

    fun verifyDeviceBinding() {
        viewModelScope.launch {
            _deviceLockState.value = DeviceLockState.Checking
            val res = repository.ensureAndVerifyDeviceBinding()
            _deviceLockState.value = res.getOrElse { err ->
                Log.w(TAG, "Device binding verification error", err)
                DeviceLockState.Error(err.localizedMessage ?: "تعذر التحقق من أمان الجهاز")
            }
        }
    }

    fun adminUnlockUserDevice(profile: ResidentProfile) {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val res = repository.adminUnlockUserDevice(profile)
            _bookingState.update { it.copy(isMutating = false) }
            if (res.isSuccess) {
                val targetName = profile.displayName.ifBlank { profile.email ?: profile.phoneNumber ?: "المستخدم" }
                showToast("تم فك ارتباط الجهاز لحساب $targetName بنجاح")
            } else {
                showToast(res.exceptionOrNull()?.localizedMessage ?: "تعذر فك ارتباط الجهاز", isError = true)
            }
        }
    }

    fun deleteAllSafetyAudioRecordings() {
        viewModelScope.launch {
            _bookingState.update { it.copy(isMutating = true) }
            val res = repository.deleteAllSafetyAudioRecordings()
            _bookingState.update { it.copy(isMutating = false) }
            res.onSuccess { summary ->
                val msg = buildString {
                    append("تم تصفير التسجيلات من قاعدة البيانات (${summary.firestoreDeletedCount})")
                    if (summary.cloudinaryDeletedCount > 0) {
                        append(" وحذف ${summary.cloudinaryDeletedCount} ملف من Cloudinary")
                    } else if (!summary.cloudinaryMessage.isNullOrBlank()) {
                        append(" • ${summary.cloudinaryMessage}")
                    }
                }
                showToast(msg)
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "تعذر حذف التسجيلات", isError = true)
            }
        }
    }

    private companion object {
        const val TAG = "ShuttleViewModel"
    }
}

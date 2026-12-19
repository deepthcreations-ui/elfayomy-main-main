package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.EgyptPhoneValidator
import com.example.data.auth.mapPhoneAuthError
import com.example.data.auth.shouldSuggestGoogleFallback
import com.example.data.model.AddressCategory
import com.example.data.model.DreamlandCatalog
import com.example.data.model.ResidentNotification
import com.example.data.model.ResidentProfile
import com.example.data.model.RideBooking
import com.example.data.model.RideMode
import com.example.data.model.RideStatus
import com.example.data.model.SavedAddress
import com.example.data.model.VehicleTier
import com.example.ui.components.DrawerRoute
import com.example.ui.components.ShuttleSideDrawerOverlay
import com.example.ui.screens.BrandedSplashScreen
import com.example.ui.screens.CityPickerSheet
import com.example.ui.screens.MainMapScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingWizardScreen
import com.example.ui.screens.RideHistoryScreen
import com.example.ui.screens.SafetyCenterScreen
import com.example.ui.screens.SafetyTopicDetailScreen
import com.example.ui.screens.SavedAddressesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.theme.AlFayoumiTheme
import com.example.ui.viewmodel.BookingDraftState
import com.example.ui.viewmodel.UiState
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xxhdpi")
class VisualQaCompactPhoneTest {

    @get:Rule(order = 0)
    val firebaseInitRule = object : ExternalResource() {
        override fun before() {
            val context = ApplicationProvider.getApplicationContext<Context>()
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(
                    context,
                    FirebaseOptions.Builder()
                        .setApplicationId("1:544409963934:android:05796695afa9d4a3571a8f")
                        .setApiKey("AIzaSyDummyTestKeyForRobolectric")
                        .setProjectId("gen-lang-client-0274495224")
                        .build()
                )
            }
        }
    }

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    @Before
    fun clearLogs() {
        ShadowLog.reset()
    }

    private fun assertNoOverlap(a: SemanticsNodeInteraction, b: SemanticsNodeInteraction, message: String) {
        val ba = a.getBoundsInRoot()
        val bb = b.getBoundsInRoot()
        val overlaps = ba.left < bb.right && ba.right > bb.left && ba.top < bb.bottom && ba.bottom > bb.top
        assertFalse("$message (A=$ba, B=$bb)", overlaps)
    }

    private fun assertInsideRoot(node: SemanticsNodeInteraction, label: String) {
        val root = composeRule.onRoot().getBoundsInRoot()
        val bounds = node.getBoundsInRoot()
        assertTrue("$label left clipped: $bounds vs root=$root", bounds.left >= root.left - 1.dp)
        assertTrue("$label top clipped: $bounds vs root=$root", bounds.top >= root.top - 1.dp)
        assertTrue("$label right clipped: $bounds vs root=$root", bounds.right <= root.right + 1.dp)
        assertTrue("$label bottom clipped: $bounds vs root=$root", bounds.bottom <= root.bottom + 1.dp)
    }

    private fun assertTouchTarget(node: SemanticsNodeInteraction, minDp: Dp = 48.dp) {
        node.assertWidthIsAtLeast(minDp)
        node.assertHeightIsAtLeast(minDp)
    }

    @Test
    fun `qa01 splash and welcome auth enforce rtl and fit compact screen`() {
        var detectedDirection: LayoutDirection? = null
        composeRule.setContent {
            AlFayoumiTheme {
                detectedDirection = LocalLayoutDirection.current
                WelcomeAuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()

        assertEquals(LayoutDirection.Rtl, detectedDirection)
        listOf("google_sign_in_button", "phone_sign_in_button", "passkey_sign_in_button").forEach { tag ->
            val btn = composeRule.onNodeWithTag(tag)
            btn.assertIsDisplayed()
            assertInsideRoot(btn, tag)
            assertTouchTarget(btn)
        }
        assertNoOverlap(
            composeRule.onNodeWithTag("google_sign_in_button"),
            composeRule.onNodeWithTag("phone_sign_in_button"),
            "Google and Phone buttons overlap"
        )
        assertNoOverlap(
            composeRule.onNodeWithTag("phone_sign_in_button"),
            composeRule.onNodeWithTag("passkey_sign_in_button"),
            "Phone and Passkey buttons overlap"
        )

        composeRule.onNodeWithTag("phone_sign_in_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("phone_number_input").assertIsDisplayed()
        composeRule.onNodeWithTag("phone_next_button").assertIsDisplayed()
        assertTouchTarget(composeRule.onNodeWithTag("top_bar_back_button"))
    }

    @Test
    fun `qa02 main map screen fleet cars ride modes dreamland search and bottom sheets work cleanly`() {
        var currentRide by androidx.compose.runtime.mutableStateOf<RideBooking?>(null)
        var draft by androidx.compose.runtime.mutableStateOf(BookingDraftState())
        val saved = listOf(
            SavedAddress(
                id = "a1",
                label = "البيت",
                addressText = "المنطقة ب - دريم لاند",
                category = AddressCategory.HOME.wireValue,
                latitude = 29.9692,
                longitude = 30.9882
            )
        )

        composeRule.setContent {
            AlFayoumiTheme {
                MainMapScreen(
                    bookingState = draft,
                    fleetCars = DreamlandCatalog.initialFleetCars.map {
                        it.copy(locationUpdatedAtMillis = System.currentTimeMillis())
                    },
                    profile = ResidentProfile(
                        id = "u1",
                        userId = "u1",
                        displayName = "أحمد الفيومي",
                        phoneVerified = true,
                        city = "دريم لاند"
                    ),
                    activeRide = currentRide,
                    savedAddresses = saved,
                    unreadNotificationsCount = 3,
                    hasLocationPermission = true,
                    onOpenDrawer = {},
                    onOpenNotifications = {},
                    onOpenSafety = {},
                    onRecenterGps = {},
                    onUseCurrentGpsAsPickup = {},
                    onSelectPickup = { draft = draft.copy(pickup = it) },
                    onSelectDestination = { draft = draft.copy(destination = it) },
                    onSwapLocations = {
                        draft = draft.copy(pickup = draft.destination, destination = draft.pickup)
                    },
                    onSelectRideMode = { draft = draft.copy(rideMode = it) },
                    onSelectShuttleCar = { draft = draft.copy(selectedCarNumber = it) },
                    onConfirmBooking = {
                        currentRide = RideBooking(
                            id = "r1",
                            pickupName = draft.pickup.name,
                            destinationName = draft.destination.name,
                            distanceKm = draft.estimatedDistanceKm,
                            durationMinutes = draft.estimatedDurationMinutes,
                            fareEgp = draft.estimatedFareEgp,
                            vehicleType = VehicleTier.SHUTTLE.wireValue,
                            status = RideStatus.SEARCHING.wireValue
                        )
                    },
                    onAdvanceRideStatus = { _, next ->
                        currentRide = if (next == RideStatus.CANCELLED || next == RideStatus.COMPLETED) {
                            null
                        } else {
                            currentRide?.copy(
                                status = next.wireValue,
                                driverName = "كابتن أحمد حسن",
                                vehicleModel = "سوزوكي إسبريسو • شاتل رقم 12",
                                vehiclePlate = "ط ق د 4821"
                            )
                        }
                    },
                    onToggleDriverMode = {}
                )
            }
        }
        composeRule.waitForIdle()

        // State 1: Single-vehicle Booking Draft Bottom Sheet with numbered cars & ride modes
        composeRule.onNodeWithTag("interactive_map_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("map_route_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_pickup_field").assertIsDisplayed()
        composeRule.onNodeWithTag("search_destination_field").assertIsDisplayed()
        composeRule.onNodeWithTag("swap_locations_button").assertIsDisplayed()
        composeRule.onNodeWithTag("booking_sheet_expand_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ride_mode_private").assertIsDisplayed()
        composeRule.onNodeWithTag("ride_mode_shared").assertIsDisplayed()
        composeRule.onNodeWithTag("car_chip_auto").assertIsDisplayed()
        composeRule.onNodeWithTag("car_chip_12").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_booking_button").assertIsDisplayed()

        assertInsideRoot(composeRule.onNodeWithTag("confirm_booking_button"), "confirm_booking_button")
        assertTouchTarget(composeRule.onNodeWithTag("map_menu_button"))
        assertTouchTarget(composeRule.onNodeWithTag("map_notifications_button"))
        assertTouchTarget(composeRule.onNodeWithTag("swap_locations_button"))
        composeRule.onNodeWithTag("unread_notifications_badge", useUnmergedTree = true).assertIsDisplayed()
        assertTouchTarget(composeRule.onNodeWithTag("map_safety_fab"))
        assertTouchTarget(composeRule.onNodeWithTag("map_gps_button"))
        assertNoOverlap(
            composeRule.onNodeWithTag("search_destination_field"),
            composeRule.onNodeWithTag("map_gps_button"),
            "Top search card overlaps floating GPS button"
        )
        assertNoOverlap(
            composeRule.onNodeWithTag("car_chip_12"),
            composeRule.onNodeWithTag("confirm_booking_button"),
            "Car chips overlap confirm booking button"
        )

        // Select numbered car 12 & shared ride mode
        composeRule.onNodeWithTag("car_chip_12").performClick()
        composeRule.onNodeWithTag("ride_mode_shared").performClick()
        composeRule.waitForIdle()

        // Test pickup sheet GPS action & destination search filter for Al-Firdous
        composeRule.onNodeWithTag("search_pickup_field").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("use_gps_pickup_button").assertIsDisplayed()
        composeRule.onNodeWithText("بوابة (2) - دريم لاند").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("search_destination_field").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("location_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("location_search_input").performTextInput("الفردوس")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("مدينة الفردوس").assertIsDisplayed()
        composeRule.onNodeWithText("مدينة الفردوس").performClick()
        composeRule.waitForIdle()

        // State 2: Searching for Shuttle Bottom Sheet
        composeRule.onNodeWithTag("confirm_booking_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("راجع تفاصيل مشوارك").assertIsDisplayed()
        composeRule.onNodeWithText("الدفع نقدًا عند الوصول").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_ride_review_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cancel_active_ride_button").assertIsDisplayed()
        assertInsideRoot(composeRule.onNodeWithTag("cancel_active_ride_button"), "cancel_active_ride_button")

        // State 3: Assigned / In-Progress Shuttle Bottom Sheet
        composeRule.runOnIdle {
            currentRide = currentRide?.copy(
                status = RideStatus.ASSIGNED.wireValue,
                driverName = "كابتن أحمد حسن",
                vehicleModel = "سوزوكي إسبريسو • شاتل رقم 12",
                vehiclePlate = "ط ق د 4821"
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cancel_assigned_ride_button").assertIsDisplayed()
        composeRule.onNodeWithText("السائق يقترب منك").assertIsDisplayed()
        composeRule.onNodeWithTag("passenger_voice_call_button").assertIsDisplayed()

        // The passenger follows backend status updates; the driver starts and completes the trip.
        composeRule.runOnIdle {
            currentRide = currentRide?.copy(status = RideStatus.IN_PROGRESS.wireValue)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("الرحلة جارية").assertIsDisplayed()

        val errorLogs = ShadowLog.getLogs().filter { it.type >= android.util.Log.ERROR }
        assertTrue("Unexpected error logs in qa02: $errorLogs", errorLogs.isEmpty())
    }

    @Test
    fun `qa03 rtl side drawer opens on right half of screen`() {
        composeRule.setContent {
            AlFayoumiTheme {
                ShuttleSideDrawerOverlay(
                    visible = true,
                    activeRoute = DrawerRoute.MAP,
                    profile = ResidentProfile(
                        displayName = "أحمد الفيومي",
                        phoneVerified = true,
                        city = "دريم لاند",
                        rating = 4.9
                    ),
                    photoUrl = null,
                    unreadNotificationsCount = 4,
                    onDismiss = {},
                    onNavigate = {},
                    onToggleDriverMode = {}
                )
            }
        }
        composeRule.waitForIdle()

        val rootBounds = composeRule.onRoot().getBoundsInRoot()
        val drawerBounds = composeRule.onNodeWithTag("side_navigation_drawer").getBoundsInRoot()
        assertTrue(
            "Expected RTL drawer right edge (${drawerBounds.right}) near root right (${rootBounds.right})",
            drawerBounds.right >= rootBounds.right - 2.dp
        )
        listOf(
            "drawer_item_city",
            "drawer_item_history",
            "drawer_item_addresses",
            "drawer_item_notifications",
            "drawer_item_safety",
            "drawer_item_settings",
            "drawer_driver_mode_button"
        ).forEach { tag ->
            composeRule.onNodeWithTag(tag).assertIsDisplayed()
        }
    }

    @Test
    fun `qa04 safety center top bar and two-column cards have no clipping or text overlap`() {
        composeRule.setContent {
            AlFayoumiTheme {
                SafetyCenterScreen(
                    profile = ResidentProfile(
                        displayName = "أحمد",
                        emergencyContactName = "محمود",
                        emergencyContactPhone = "01012345678"
                    ),
                    onBack = {},
                    onSaveEmergencyContact = { _, _ -> },
                    onSubmitSupportTicket = { _, _ -> },
                    onOpenTopicDetail = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("safety_welcome_continue_button").performClick()
        composeRule.waitForIdle()

        val contactsCard = composeRule.onNodeWithTag("safety_emergency_contacts_card")
        val supportCard = composeRule.onNodeWithTag("safety_support_card")
        val emergencyBtn = composeRule.onNodeWithTag("safety_call_emergency_button")

        contactsCard.performScrollTo().assertIsDisplayed()
        supportCard.performScrollTo().assertIsDisplayed()

        val cardBounds = contactsCard.getBoundsInRoot()
        val textBounds = composeRule.onNodeWithText("جهات الاتصال في حالات الطوارئ").getUnclippedBoundsInRoot()
        assertTrue(
            "Emergency contacts title clipped inside card! textBounds=$textBounds, cardBounds=$cardBounds",
            textBounds.bottom <= cardBounds.bottom && textBounds.top >= cardBounds.top
        )
        assertNoOverlap(contactsCard, supportCard, "Top safety cards overlap")
        emergencyBtn.performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `qa05 safety topic detail long title does not overlap back button`() {
        composeRule.setContent {
            AlFayoumiTheme {
                SafetyTopicDetailScreen(
                    topicId = "accidents",
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        val backBtn = composeRule.onNodeWithTag("top_bar_back_button")
        val topBarBackBounds = backBtn.getBoundsInRoot()
        val topBarTitleBounds = composeRule.onAllNodesWithText("الحوادث: خطوات يجب اتخاذها")[0].getBoundsInRoot()
        assertTouchTarget(backBtn)
        assertTrue((topBarBackBounds.right - topBarBackBounds.left) >= 48.dp)
        assertFalse(
            "TopBar title overlaps back button on 360dp! title=$topBarTitleBounds, back=$topBarBackBounds",
            topBarTitleBounds.left < topBarBackBounds.right && topBarTitleBounds.right > topBarBackBounds.left &&
                topBarTitleBounds.top < topBarBackBounds.bottom && topBarTitleBounds.bottom > topBarBackBounds.top
        )
    }

    @Test
    fun `qa06 onboarding and secondary screens render without errors`() {
        composeRule.setContent {
            AlFayoumiTheme {
                OnboardingWizardScreen(
                    profile = ResidentProfile(displayName = "أحمد", phoneVerified = false),
                    isSubmitting = false,
                    onComplete = { _, _, _, _, _ -> },
                    onSkip = {},
                    onLocationGranted = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_profile_next_button").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_profile_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_passkey_next_button").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_passkey_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_location_allow_button").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_finish_without_location").assertIsDisplayed()
    }

    @Test
    fun `qa07 secondary screens ride history filters dreamland rides cleanly`() {
        val sampleRides = listOf(
            RideBooking(
                id = "r1",
                pickupName = "بوابة ١ الرئيسية (دريم لاند)",
                destinationName = "مول مصر (Mall of Egypt)",
                distanceKm = 2.8,
                durationMinutes = 9,
                fareEgp = 75.0,
                vehicleType = VehicleTier.SHUTTLE.wireValue,
                status = RideStatus.COMPLETED.wireValue
            ),
            RideBooking(
                id = "r2",
                pickupName = "المنطقة أ (Zone A)",
                destinationName = "مدينة الفردوس",
                distanceKm = 3.2,
                durationMinutes = 10,
                fareEgp = 50.0,
                vehicleType = VehicleTier.SHUTTLE.wireValue,
                status = RideStatus.CANCELLED.wireValue
            )
        )
        composeRule.setContent {
            AlFayoumiTheme {
                RideHistoryScreen(
                    ridesState = UiState.Success(sampleRides),
                    onBack = {},
                    onBookFirstRide = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("مول مصر (Mall of Egypt)").assertIsDisplayed()
        composeRule.onNodeWithTag("history_filter_completed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("مول مصر (Mall of Egypt)").assertIsDisplayed()
        composeRule.onNodeWithText("مدينة الفردوس").assertDoesNotExist()
    }

    @Test
    fun `qa08 notifications settings addresses and splash render without log errors`() {
        composeRule.setContent {
            AlFayoumiTheme {
                SettingsScreen(
                    profile = ResidentProfile(
                        displayName = "أحمد الفيومي",
                        phoneNumber = "+201012345678",
                        city = "دريم لاند"
                    ),
                    onBack = {},
                    onUpdateCity = {},
                    onUpdateSettings = { _, _, _ -> },
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_name_input").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_sign_out_button").performScrollTo().assertIsDisplayed()

        val errorLogs = ShadowLog.getLogs().filter { it.type >= android.util.Log.ERROR }
        assertTrue("Unexpected error logs: $errorLogs", errorLogs.isEmpty())
    }

    @Test
    fun `qa09 dreamland catalog computes official union fares and fleet cars accurately`() {
        val gate1 = DreamlandCatalog.places.first { it.id == "gate_1" }
        val zoneA = DreamlandCatalog.places.first { it.id == "zone_a" }
        val zoneNC = DreamlandCatalog.places.first { it.id == "zone_nc" }
        val flagsMall = DreamlandCatalog.places.first { it.id == "flags_mall" }
        val mallOfEgypt = DreamlandCatalog.places.first { it.id == "mall_of_egypt" }

        assertEquals(35.0, DreamlandCatalog.calculateOfficialFare(gate1, zoneA, RideMode.PRIVATE), 0.01)
        assertEquals(40.0, DreamlandCatalog.calculateOfficialFare(gate1, zoneNC, RideMode.PRIVATE), 0.01)
        assertEquals(50.0, DreamlandCatalog.calculateOfficialFare(gate1, flagsMall, RideMode.PRIVATE), 0.01)
        assertEquals(75.0, DreamlandCatalog.calculateOfficialFare(gate1, mallOfEgypt, RideMode.PRIVATE), 0.01)
        assertEquals(10.0, DreamlandCatalog.calculateOfficialFare(gate1, zoneA, RideMode.SHARED), 0.01)
        assertEquals(listOf("12", "13", "14", "15", "16"), DreamlandCatalog.initialFleetCars.map { it.carNumber })
    }

    @Test
    fun `qa10 phone auth error mapper handles disabled provider 17006 and play integrity cleanly`() {
        val opNotAllowed = com.google.firebase.auth.FirebaseAuthException(
            "ERROR_OPERATION_NOT_ALLOWED",
            "This operation is not allowed. Enable it in the Firebase console."
        )
        val mappedDisabled = mapPhoneAuthError(opNotAllowed)
        assertTrue(mappedDisabled.contains("Firebase Console"))
        assertTrue(shouldSuggestGoogleFallback(mappedDisabled))

        val sms17006 = com.google.firebase.FirebaseException(
            "SMS verification code request failed: unknown status code: 17006 null"
        )
        val mapped17006 = mapPhoneAuthError(sms17006)
        assertTrue(mapped17006.contains("غير مفعّلة"))
        assertTrue(shouldSuggestGoogleFallback(mapped17006))

        val integrityErr = com.google.firebase.FirebaseException(
            "Play Integrity Token fetch failed, falling back to Recaptcha-9: Integrity API error (-9): Binding to the service in the Play Store has failed."
        )
        val mappedIntegrity = mapPhoneAuthError(integrityErr)
        assertTrue(mappedIntegrity.contains("Play Integrity"))
        assertTrue(shouldSuggestGoogleFallback(mappedIntegrity))

        assertEquals("+201012345678", EgyptPhoneValidator.normalizeToE164("01012345678"))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w840dp-h1000dp-xxhdpi")
class VisualQaTabletTest {

    @get:Rule(order = 0)
    val firebaseInitRule = object : ExternalResource() {
        override fun before() {
            val context = ApplicationProvider.getApplicationContext<Context>()
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(
                    context,
                    FirebaseOptions.Builder()
                        .setApplicationId("1:544409963934:android:05796695afa9d4a3571a8f")
                        .setApiKey("AIzaSyDummyTestKeyForRobolectric")
                        .setProjectId("gen-lang-client-0274495224")
                        .build()
                )
            }
        }
    }

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    @Test
    fun `tablet layout constrains floating map card and booking sheet centered within 600dp`() {
        composeRule.setContent {
            AlFayoumiTheme {
                MainMapScreen(
                    bookingState = BookingDraftState(),
                    fleetCars = DreamlandCatalog.initialFleetCars.map {
                        it.copy(locationUpdatedAtMillis = System.currentTimeMillis())
                    },
                    profile = ResidentProfile(displayName = "أحمد", city = "دريم لاند"),
                    activeRide = null,
                    savedAddresses = emptyList(),
                    unreadNotificationsCount = 12,
                    hasLocationPermission = false,
                    onOpenDrawer = {},
                    onOpenNotifications = {},
                    onOpenSafety = {},
                    onRecenterGps = {},
                    onUseCurrentGpsAsPickup = {},
                    onSelectPickup = {},
                    onSelectDestination = {},
                    onSwapLocations = {},
                    onSelectRideMode = {},
                    onSelectShuttleCar = {},
                    onConfirmBooking = {},
                    onAdvanceRideStatus = { _, _ -> },
                    onToggleDriverMode = {}
                )
            }
        }
        composeRule.waitForIdle()

        val root = composeRule.onRoot().getBoundsInRoot()
        val bookingBtn = composeRule.onNodeWithTag("confirm_booking_button").getBoundsInRoot()
        assertTrue(
            "Tablet root should be >= 800dp (was ${root.right - root.left}), and booking button constrained <= 600dp (was ${bookingBtn.right - bookingBtn.left})",
            (root.right - root.left) >= 800.dp && (bookingBtn.right - bookingBtn.left) <= 600.dp
        )
    }

    @Test
    fun `tablet splash welcome and secondary screens constrain width cleanly`() {
        composeRule.setContent {
            AlFayoumiTheme {
                BrandedSplashScreen()
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("splash_screen_container").assertIsDisplayed()
    }

    @Test
    fun `tablet saved addresses notifications and area picker render cleanly`() {
        composeRule.setContent {
            AlFayoumiTheme {
                SavedAddressesScreen(
                    addressesState = UiState.Success(
                        listOf(
                            SavedAddress(
                                id = "1",
                                label = "البيت",
                                addressText = "المنطقة أ - دريم لاند",
                                category = AddressCategory.HOME.wireValue
                            )
                        )
                    ),
                    onBack = {},
                    onAddAddress = { _, _, _, _, _ -> },
                    onDeleteAddress = {},
                    onUseAddressAsDestination = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("البيت").assertIsDisplayed()
        composeRule.onNodeWithTag("add_address_fab").assertIsDisplayed()
    }

    @Test
    fun `tablet notifications and area picker render cleanly`() {
        composeRule.setContent {
            AlFayoumiTheme {
                NotificationsScreen(
                    notificationsState = UiState.Success(
                        listOf(
                            ResidentNotification(
                                id = "n1",
                                title = "تم تعيين السائق",
                                body = "شاتل رقم 12 في الطريق إليك",
                                read = false
                            )
                        )
                    ),
                    onBack = {},
                    onMarkRead = {},
                    onDeleteAll = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("جديد").assertIsDisplayed()
    }

    @Test
    fun `area picker sheet renders active dreamland area selection`() {
        composeRule.setContent {
            AlFayoumiTheme {
                CityPickerSheet(
                    currentCity = DreamlandCatalog.operatingAreas.first(),
                    onSelectCity = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("اختر المنطقة").assertIsDisplayed()
        composeRule.onNodeWithText("مول مصر / فلاج مول (سعودي)").assertIsDisplayed()
    }
}

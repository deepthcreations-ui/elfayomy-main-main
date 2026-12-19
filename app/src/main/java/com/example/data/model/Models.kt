package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Keep
@IgnoreExtraProperties
data class ResidentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val phoneNumber: String? = null,
    val phoneVerified: Boolean = false,
    val city: String = "دريم لاند",
    val rating: Double? = null,
    val totalTrips: Long = 0L,
    val passkeyEnabled: Boolean = false,
    val driverModeActive: Boolean = false,
    val emergencyContactName: String? = null,
    val emergencyContactPhone: String? = null,
    val notificationsEnabled: Boolean = true,
    val safetyAudioEnabled: Boolean = false,
    val photoUrl: String? = null,
    val boundDeviceId: String? = null,
    val boundDeviceLabel: String? = null,
    val boundDeviceEmail: String? = null,
    val boundAt: Long? = null,
    val lastLoginMethod: String? = null,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

enum class RideStatus(val wireValue: String, val arabicLabel: String) {
    SEARCHING("searching", "جاري تأكيد طلب الشاتل"),
    ACCEPTED("accepted", "تم قبول الطلب"),
    ASSIGNED("assigned", "الشاتل في الطريق إليك"),
    ARRIVED("arrived", "السائق وصل إلى نقطة الالتقاء"),
    IN_PROGRESS("in_progress", "الرحلة جارية"),
    COMPLETED("completed", "مكتملة"),
    CANCELLED("cancelled", "ملغاة"),
    NO_DRIVERS_AVAILABLE("no_drivers_available", "لا توجد عربيات متاحة");

    companion object {
        fun fromWire(value: String?): RideStatus =
            entries.firstOrNull { it.wireValue == value } ?: SEARCHING
    }
}

enum class VehicleTier(
    val wireValue: String,
    val arabicName: String,
    val subtitle: String,
    val etaOffsetMin: Int
) {
    SHUTTLE(
        wireValue = "shuttle",
        arabicName = "سوزوكي إسبريسو • شاتل الفيومي",
        subtitle = "أسطول دريم لاند الرسمي الموحد",
        etaOffsetMin = 3
    );

    companion object {
        fun fromWire(value: String?): VehicleTier = SHUTTLE
    }
}

enum class RideMode(
    val wireValue: String,
    val arabicLabel: String,
    val description: String
) {
    PRIVATE(
        wireValue = "private",
        arabicLabel = "مخصوص",
        description = "سيارة خاصة حسب تعريفة الاتحاد الرسمية"
    ),
    SHARED(
        wireValue = "shared",
        arabicLabel = "تحميل للفرد",
        description = "10 ج.م للفرد داخل كمبوند دريم لاند"
    )
}

enum class DreamlandZoneTier(val officialPrivateFareEgp: Double, val arabicBadge: String) {
    INTERNAL_REGULAR(35.0, "داخلي دريم لاند"),
    INTERNAL_SPECIAL(40.0, "قطاعات NC / الزيرو / فلاور 2"),
    INTERNAL_FLOWER3(55.0, "فلاور لاند 3 (55 - 60 ج.م)"),
    EXTERNAL_NEAR(50.0, "فلاج مول (سعودي) / الفردوس (50 ج.م)"),
    EXTERNAL_MALL_OF_EGYPT(75.0, "مول مصر (75 ج.م)")
}

@Keep
@IgnoreExtraProperties
data class RideBooking(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pickupName: String = "",
    val pickupLat: Double = DreamlandCatalog.DREAMLAND_CENTER_LAT,
    val pickupLng: Double = DreamlandCatalog.DREAMLAND_CENTER_LNG,
    val destinationName: String = "",
    val destinationLat: Double = 29.9718,
    val destinationLng: Double = 31.0168,
    val distanceKm: Double = 0.0,
    val durationMinutes: Long = 1L,
    val fareEgp: Double = 0.0,
    val rideMode: String = RideMode.PRIVATE.wireValue,
    val passengerCount: Int = 1,
    val seatsAvailable: Int = 4,
    val pickupPin: String = "",
    val driverId: String? = null,
    val targetDriverId: String? = null,
    val targetDriverExpiresAt: Timestamp? = null,
    val declinedDriverIds: List<String> = emptyList(),
    val vehicleId: String? = null,
    val nearestDriverId: String? = null,
    val driverLat: Double? = null,
    val driverLng: Double? = null,
    val driverLocationUpdatedAt: Timestamp? = null,
    val fareCollected: Boolean = false,
    val gateId: String? = null,
    val vehicleType: String = VehicleTier.SHUTTLE.wireValue,
    val status: String = RideStatus.SEARCHING.wireValue,
    val driverName: String? = null,
    val vehiclePlate: String? = null,
    val vehicleModel: String? = null,
    val buildingDetails: String = "",
    val safetyAudioUrl: String? = null,
    val safetyAudioDurationSec: Long = 0L,
    val safetyAudioDisabledByRider: Boolean = false,
    val arrivedAt: Timestamp? = null,
    val waitingDurationSeconds: Long = 0L,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: RideStatus get() = RideStatus.fromWire(status)
    val vehicleTierEnum: VehicleTier get() = VehicleTier.fromWire(vehicleType)
    val rideModeEnum: RideMode
        get() = if (rideMode == RideMode.SHARED.wireValue) RideMode.SHARED else RideMode.PRIVATE
}

@Keep
@IgnoreExtraProperties
data class ShuttleDriver(
    val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val phoneNumber: String = "",
    val email: String? = null,
    val company: String = "elfayomy",
    val carNumber: String = "",
    val plateNumber: String = "",
    val vehicleModel: String = "سوزوكي إسبريسو",
    val vehicleColor: String = "",
    val activeVehicleId: String? = null,
    val status: String = "offline",
    val lat: Double = DreamlandCatalog.DREAMLAND_CENTER_LAT,
    val lng: Double = DreamlandCatalog.DREAMLAND_CENTER_LNG,
    val heading: Double = 0.0,
    val verificationStatus: String = "pending",
    val currentGateId: String? = null,
    val onboardPassengerCount: Int = 0,
    val shiftId: String? = null,
    val rating: Double = 4.9,
    val ratingCount: Int = 0,
    val totalTrips: Long = 0L,
    val approvedAt: Long = 0L,
    val locationUpdatedAt: Long = 0L,
    val updatedAt: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class DriverVehicle(
    @DocumentId val id: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val driverPhone: String = "",
    val vehicleModel: String = "",
    val vehicleColor: String = "",
    val carNumber: String = "",
    val plateNumber: String = "",
    val frontPhotoUrl: String = "",
    val rearPhotoUrl: String = "",
    val leftPhotoUrl: String = "",
    val rightPhotoUrl: String = "",
    val interiorPhotoUrl: String = "",
    val status: String = "pending_review",
    val rejectionReason: String? = null,
    val isLegacy: Boolean = false,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

enum class AddressCategory(val wireValue: String, val arabicLabel: String) {
    HOME("home", "المنزل"),
    WORK("work", "العمل"),
    FAVORITE("favorite", "المفضلة"),
    CUSTOM("custom", "موقع مخصص");

    companion object {
        fun fromWire(value: String?): AddressCategory =
            entries.firstOrNull { it.wireValue == value } ?: CUSTOM
    }
}

@Keep
@IgnoreExtraProperties
data class SavedAddress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val addressText: String = "",
    val category: String = AddressCategory.CUSTOM.wireValue,
    val latitude: Double = DreamlandCatalog.DREAMLAND_CENTER_LAT,
    val longitude: Double = DreamlandCatalog.DREAMLAND_CENTER_LNG,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: AddressCategory get() = AddressCategory.fromWire(category)
}

@Keep
@IgnoreExtraProperties
data class ResidentNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "system",
    val read: Boolean = false,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val message: String = "",
    val category: String = "safety",
    val status: String = "open",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

data class DreamlandLocation(
    val id: String,
    val name: String,
    val area: String,
    val latitude: Double,
    val longitude: Double,
    val zoneTier: DreamlandZoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
    val isInsideDreamland: Boolean = true,
    val aliases: List<String> = emptyList()
)

data class OfficialTariffItem(
    val number: Int,
    val route: String,
    val rideType: String,
    val fareEgp: Int,
    val isShared: Boolean
)

data class ShuttleFleetCar(
    val driverId: String? = null,
    val vehicleId: String? = null,
    val carNumber: String,
    val driverName: String,
    val plateNumber: String,
    val vehicleModel: String = "سوزوكي إسبريسو",
    val latitude: Double,
    val longitude: Double,
    val locationUpdatedAtMillis: Long = 0L,
    val heading: Float = 0f,
    val currentZoneName: String,
    val etaMinutes: Int = 3,
    val isAvailable: Boolean = true,
    val isOnline: Boolean = true,
    val patrolRoute: List<Pair<Double, Double>> = emptyList()
)

data class RideCreationResult(
    val rideId: String,
    val fareEgp: Double,
    val distanceKm: Double,
    val durationMinutes: Long,
    val nearestDriverId: String?
)

object DreamlandCatalog {
    // Verified real-world center of Dreamland Compound (El Wahat Rd, 6th of October City)
    const val DREAMLAND_CENTER_LAT = 29.9690
    const val DREAMLAND_CENTER_LNG = 31.0440

    // Wide corridor covering ALL of Dreamland gates & internal sectors (west entrance past Mall of Egypt
    // to east past Dream Park & Ring Rd), plus Al-Firdous, Flags Mall, Media Production City & Wadi Degla
    const val CORRIDOR_MIN_LAT = 29.9300
    const val CORRIDOR_MAX_LAT = 30.0150
    const val CORRIDOR_MIN_LNG = 30.9300
    const val CORRIDOR_MAX_LNG = 31.0800

    val places = listOf(
        // Dreamland Gates (all main & perimeter entrances along El Wahat Rd & compound ring)
        DreamlandLocation(
            id = "gate_1",
            name = "بوابة (1) الرئيسية - دريم لاند",
            area = "المدخل الرئيسي ودريم بارك - طريق الواحات • دريم لاند",
            latitude = 29.9682,
            longitude = 31.0575,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("بوابة 1", "بوابه 1", "دريم لاند", "دريم بارك", "dreamland", "gate 1")
        ),
        DreamlandLocation(
            id = "gate_2",
            name = "بوابة (2) - دريم لاند",
            area = "المدخل الشرقي - طريق الواحات • دريم لاند",
            latitude = 29.9718,
            longitude = 31.0468,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("بوابة 2", "بوابه 2", "دريم لاند", "dreamland", "gate 2")
        ),
        DreamlandLocation(
            id = "gate_3",
            name = "بوابة (3) - دريم لاند",
            area = "المدخل الغربي - مستشفى دريم • دريم لاند",
            latitude = 29.9727,
            longitude = 31.0365,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("بوابة 3", "بوابه 3", "دريم لاند", "dreamland", "gate 3")
        ),
        DreamlandLocation(
            id = "gate_4",
            name = "بوابة (4) - دريم لاند",
            area = "المدخل الشمالي الغربي - دريم لاند",
            latitude = 29.9735,
            longitude = 31.0285,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("بوابة 4", "بوابه 4", "مدخل 4", "دريم لاند", "dreamland", "gate 4")
        ),
        DreamlandLocation(
            id = "dream_park",
            name = "دريم بارك (Dream Park)",
            area = "القطاع الشرقي - دريم لاند • طريق الواحات",
            latitude = 29.9671,
            longitude = 31.0597,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("دريم بارك", "الملاهي", "dream park", "دريم لاند")
        ),
        DreamlandLocation(
            id = "hilton_pyramids_golf",
            name = "فندق هيلتون بيراميدز جولف",
            area = "منطقة الجولف والمنتجع - دريم لاند",
            latitude = 29.9615,
            longitude = 31.0452,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("هيلتون", "سويس ان", "بيراميدز جولف", "hilton", "swiss inn", "دريم لاند")
        ),
        DreamlandLocation(
            id = "dream_hospital",
            name = "مستشفى دريم (Dream Hospital)",
            area = "قرب بوابة 3 - طريق الواحات • دريم لاند",
            latitude = 29.9721,
            longitude = 31.0380,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("مستشفى دريم", "المستشفى", "dream hospital", "دريم لاند")
        ),
        DreamlandLocation(
            id = "northern_center",
            name = "السنتر الشمالي والقطاعات المحيطة",
            area = "دريم لاند • متاح تحميل للفرد (10 ج) ومخصوص (35 ج)",
            latitude = 29.9712,
            longitude = 31.0422,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("السنتر الشمالي", "سنتر شمالي", "دريم لاند", "تحميل للفرد", "مخصوص")
        ),
        DreamlandLocation(
            id = "western_center",
            name = "السنتر الغربي (دريم لاند)",
            area = "دريم لاند • مخصوص 40 ج",
            latitude = 29.9688,
            longitude = 31.0320,
            zoneTier = DreamlandZoneTier.INTERNAL_SPECIAL,
            isInsideDreamland = true,
            aliases = listOf("السنتر الغربي", "سنتر غربي", "دريم لاند", "مخصوص")
        ),
        DreamlandLocation(
            id = "emerald_market",
            name = "الإميرالد والسوق الغربي",
            area = "دريم لاند • 20 ج من بوابة 3 / 40 ج من بوابة 2",
            latitude = 29.9702,
            longitude = 31.0345,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("الاميرالد", "الإميرالد", "السوق الغربي", "emerald", "دريم لاند")
        ),
        DreamlandLocation(
            id = "zone_nc",
            name = "منطقة NC (إن سي) - دريم لاند",
            area = "القطاع الخاص NC • تحميل للفرد (10 ج) / مخصوص (35-40 ج)",
            latitude = 29.9635,
            longitude = 31.0315,
            zoneTier = DreamlandZoneTier.INTERNAL_SPECIAL,
            isInsideDreamland = true,
            aliases = listOf("nc", "ان سي", "إن سي", "قطاع nc", "دريم لاند", "مخصوص", "تحميل للفرد")
        ),
        DreamlandLocation(
            id = "zone_zero",
            name = "منطقة الزيرو (Zero) - دريم لاند",
            area = "دريم لاند • تحميل للفرد (10 ج) / مخصوص (35-40 ج)",
            latitude = 29.9652,
            longitude = 31.0340,
            zoneTier = DreamlandZoneTier.INTERNAL_SPECIAL,
            isInsideDreamland = true,
            aliases = listOf("الزيرو", "زيرو", "zero", "دريم لاند", "تحميل للفرد", "مخصوص")
        ),
        DreamlandLocation(
            id = "flower_2",
            name = "فلاور لاند (2) - دريم لاند",
            area = "دريم لاند • مخصوص 35-40 ج",
            latitude = 29.9648,
            longitude = 31.0398,
            zoneTier = DreamlandZoneTier.INTERNAL_SPECIAL,
            isInsideDreamland = true,
            aliases = listOf("فلاور 2", "الفلاور 2", "فلاور لاند 2", "flower 2", "دريم لاند")
        ),
        DreamlandLocation(
            id = "flower_3",
            name = "فلاور لاند (3 و 4) - دريم لاند",
            area = "دريم لاند • تحميل للفرد (10 ج) / مخصوص (55-60 ج)",
            latitude = 29.9612,
            longitude = 31.0418,
            zoneTier = DreamlandZoneTier.INTERNAL_FLOWER3,
            isInsideDreamland = true,
            aliases = listOf("فلاور 3", "فلاور 4", "فلاور لاند 3", "فلاور لاند", "flower 3", "flower 4", "دريم لاند")
        ),
        DreamlandLocation(
            id = "schools_hub",
            name = "منطقة المدارس والقطاعات المحيطة",
            area = "القطاع التعليمي والشويفات - دريم لاند • مخصوص 35 ج",
            latitude = 29.9665,
            longitude = 31.0472,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("المدارس", "منطقة المدارس", "الشويفات", "choueifat", "دريم لاند")
        ),
        DreamlandLocation(
            id = "nursery_mashtal",
            name = "المشتل (دريم لاند)",
            area = "دريم لاند • مخصوص 35 ج",
            latitude = 29.9692,
            longitude = 31.0502,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("المشتل", "مشتل", "دريم لاند")
        ),
        DreamlandLocation(
            id = "golf_villas",
            name = "منطقة فيلات الجولف (دريم لاند)",
            area = "فيلات الجولف - دريم لاند • مخصوص 30 ج",
            latitude = 29.9668,
            longitude = 31.0432,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("فيلات الجولف", "الجولف", "golf", "دريم لاند")
        ),
        DreamlandLocation(
            id = "choueifat_school",
            name = "مدرسة الشويفات الدولية (ISC - دريم لاند)",
            area = "القطاع التعليمي - دريم لاند • داخل النطاق",
            latitude = 29.9669,
            longitude = 31.0478,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf(
                "مدرسة الشويفات", "مدرسه الشويفات", "الشويفات", "شويفات",
                "choueifat", "isc", "international school of choueifat", "المدارس", "دريم لاند"
            )
        ),
        DreamlandLocation(
            id = "emerald_school",
            name = "مدرسة الإميرالد الدولية (دريم لاند)",
            area = "القطاع الغربي / الإميرالد - دريم لاند • داخل النطاق",
            latitude = 29.9704,
            longitude = 31.0352,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf(
                "مدرسة الاميرالد", "مدرسة الإميرالد", "مدرسه الاميرالد", "الاميرالد",
                "الإميرالد", "اميرالد", "emerald school", "emerald", "دريم لاند"
            )
        ),
        DreamlandLocation(
            id = "lake_dream",
            name = "ليك دريم (Lake Dream - دريم لاند)",
            area = "منطقة البحيرات - دريم لاند • داخل النطاق",
            latitude = 29.9675,
            longitude = 31.0405,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf(
                "ليك دريم", "ليك دريم لاند", "البحيرات", "بحيرة دريم",
                "lake dream", "lakedream", "dream lake", "دريم لاند"
            )
        ),
        DreamlandLocation(
            id = "northern_villas",
            name = "الفيلات الشمالية والقطاعات المحيطة",
            area = "القطاع الشمالي - دريم لاند • مخصوص 35 ج",
            latitude = 29.9722,
            longitude = 31.0410,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("الفيلات الشمالية", "فيلات شمالية", "دريم لاند")
        ),
        DreamlandLocation(
            id = "north_golf",
            name = "منطقة شمال الجولف والقطاعات المحيطة",
            area = "شمال الجولف - دريم لاند • مخصوص 35 ج",
            latitude = 29.9704,
            longitude = 31.0385,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("شمال الجولف", "الجولف", "دريم لاند")
        ),
        DreamlandLocation(
            id = "zone_a",
            name = "المنطقة أ (Zone A) - دريم لاند",
            area = "فيلات وعمارات دريم لاند",
            latitude = 29.9705,
            longitude = 31.0490,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("zone a", "المنطقة أ", "منطقة أ", "دريم لاند")
        ),
        DreamlandLocation(
            id = "zone_b",
            name = "المنطقة ب (Zone B) - دريم لاند",
            area = "القطاع السكني - دريم لاند",
            latitude = 29.9685,
            longitude = 31.0462,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("zone b", "المنطقة ب", "منطقة ب", "دريم لاند")
        ),
        DreamlandLocation(
            id = "zone_c",
            name = "المنطقة ج (Zone C) - دريم لاند",
            area = "القطاع السكني - دريم لاند",
            latitude = 29.9672,
            longitude = 31.0398,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("zone c", "المنطقة ج", "منطقة ج", "دريم لاند")
        ),
        DreamlandLocation(
            id = "zone_d",
            name = "المنطقة د (Zone D) - دريم لاند",
            area = "القطاع السكني - دريم لاند",
            latitude = 29.9648,
            longitude = 31.0368,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("zone d", "المنطقة د", "منطقة د", "دريم لاند")
        ),
        DreamlandLocation(
            id = "dreamland_club",
            name = "نادي دريم لاند الرياضي",
            area = "نادي الجولف والاجتماعي - دريم لاند",
            latitude = 29.9690,
            longitude = 31.0440,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("نادي دريم لاند", "النادي", "دريم لاند", "club")
        ),
        DreamlandLocation(
            id = "mosque",
            name = "مسجد دريم لاند الكبير",
            area = "المحور الداخلي - دريم لاند",
            latitude = 29.9708,
            longitude = 31.0446,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("مسجد دريم لاند", "المسجد", "دريم لاند")
        ),
        DreamlandLocation(
            id = "medical_center",
            name = "المجمع الطبي (دريم لاند)",
            area = "منطقة الخدمات الطبية - دريم لاند",
            latitude = 29.9719,
            longitude = 31.0432,
            zoneTier = DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = true,
            aliases = listOf("المجمع الطبي", "عيادات", "دريم لاند")
        ),
        DreamlandLocation(
            id = "zone_nd",
            name = "منطقة ND (دريم لاند)",
            area = "القطاع الخاص ND - دريم لاند",
            latitude = 29.9598,
            longitude = 31.0355,
            zoneTier = DreamlandZoneTier.INTERNAL_SPECIAL,
            isInsideDreamland = true,
            aliases = listOf("nd", "ان دي", "قطاع nd", "دريم لاند")
        ),
        DreamlandLocation(
            id = "zone_h",
            name = "منطقة H (دريم لاند)",
            area = "القطاع الغربي الخاص H - دريم لاند",
            latitude = 29.9642,
            longitude = 31.0268,
            zoneTier = DreamlandZoneTier.INTERNAL_SPECIAL,
            isInsideDreamland = true,
            aliases = listOf("h", "اتش", "قطاع h", "دريم لاند")
        ),
        DreamlandLocation(
            id = "paradise_gate",
            name = "منطقة R / بوابة باراديس",
            area = "بوابة باراديس ودريم بارك - دريم لاند",
            latitude = 29.9632,
            longitude = 31.0538,
            zoneTier = DreamlandZoneTier.INTERNAL_SPECIAL,
            isInsideDreamland = true,
            aliases = listOf("باراديس", "دريم بارك", "r", "بوابة باراديس", "دريم لاند")
        ),
        // External Destinations
        DreamlandLocation(
            id = "flags_mall",
            name = "فلاج مول (سعودي ماركت)",
            area = "أمام دريم لاند - طريق الواحات • مخصوص 50 ج",
            latitude = 29.9736,
            longitude = 31.0391,
            zoneTier = DreamlandZoneTier.EXTERNAL_NEAR,
            isInsideDreamland = false,
            aliases = listOf("فلاج مول", "الفلاجز مول", "سعودي", "سعودي ماركت", "flags mall")
        ),
        DreamlandLocation(
            id = "al_firdous",
            name = "مدينة الفردوس",
            area = "أمام دريم لاند - طريق الواحات • مخصوص 50 ج",
            latitude = 29.9752,
            longitude = 31.0380,
            zoneTier = DreamlandZoneTier.EXTERNAL_NEAR,
            isInsideDreamland = false,
            aliases = listOf("الفردوس", "مدينة الفردوس")
        ),
        DreamlandLocation(
            id = "mall_of_egypt",
            name = "مول مصر (Mall of Egypt)",
            area = "طريق الواحات - 6 أكتوبر • مخصوص 75 ج",
            latitude = 29.9717,
            longitude = 31.0171,
            zoneTier = DreamlandZoneTier.EXTERNAL_MALL_OF_EGYPT,
            isInsideDreamland = false,
            aliases = listOf("مول مصر", "mall of egypt", "moe")
        )
    )

    val officialTariffList = listOf(
        OfficialTariffItem(1, "من بوابة (3) إلى السنتر الشمالي (للفرد)", "تحميل للفرد", 10, isShared = true),
        OfficialTariffItem(2, "من بوابة (2) إلى السنتر الشمالي (للفرد)", "تحميل للفرد", 10, isShared = true),
        OfficialTariffItem(3, "من بوابة (3) إلى NC وفلاور لاند 3 و 4 والزيرو (للفرد)", "تحميل للفرد", 10, isShared = true),
        OfficialTariffItem(4, "من بوابة (3) إلى الإميرالد والسوق الغربي", "مخصوص", 20, isShared = false),
        OfficialTariffItem(5, "من بوابة (3) إلى السنتر الشمالي والقطاعات المحيطة", "مخصوص", 35, isShared = false),
        OfficialTariffItem(6, "من بوابة (3) إلى NC", "مخصوص", 35, isShared = false),
        OfficialTariffItem(7, "من بوابة (3) إلى الزيرو", "مخصوص", 35, isShared = false),
        OfficialTariffItem(8, "من بوابة (3) إلى الفلاور (2)", "مخصوص", 35, isShared = false),
        OfficialTariffItem(9, "من بوابة (3) إلى فلاور (3)", "مخصوص", 55, isShared = false),
        OfficialTariffItem(10, "من بوابة (2) إلى بوابة (3)", "مخصوص", 35, isShared = false),
        OfficialTariffItem(11, "من بوابة (2) إلى السنتر الشمالي والقطاعات المحيطة", "مخصوص", 35, isShared = false),
        OfficialTariffItem(12, "من بوابة (2) إلى السنتر الغربي", "مخصوص", 40, isShared = false),
        OfficialTariffItem(13, "من بوابة (2) إلى الإميرالد", "مخصوص", 40, isShared = false),
        OfficialTariffItem(14, "من بوابة (2) إلى NC", "مخصوص", 40, isShared = false),
        OfficialTariffItem(15, "من بوابة (2) إلى الزيرو", "مخصوص", 40, isShared = false),
        OfficialTariffItem(16, "من بوابة (2) إلى الفلاور (2)", "مخصوص", 40, isShared = false),
        OfficialTariffItem(17, "من بوابة (2) إلى الفلاور (3)", "مخصوص", 60, isShared = false),
        OfficialTariffItem(18, "من بوابة (2) إلى منطقة المدارس والقطاعات المحيطة", "مخصوص", 35, isShared = false),
        OfficialTariffItem(19, "من بوابة (2) إلى المشتل", "مخصوص", 35, isShared = false),
        OfficialTariffItem(20, "من بوابة (2) إلى منطقة فيلات الجولف", "مخصوص", 30, isShared = false),
        OfficialTariffItem(21, "من بوابة (2) إلى الفيلات الشمالية والقطاعات المحيطة", "مخصوص", 35, isShared = false),
        OfficialTariffItem(22, "من بوابة (2) إلى منطقة شمال الجولف والقطاعات المحيطة", "مخصوص", 35, isShared = false),
        OfficialTariffItem(23, "من داخل المدينة إلى مول مصر", "مخصوص", 75, isShared = false),
        OfficialTariffItem(24, "من داخل المدينة إلى فلاج مول (سعودي)", "مخصوص", 50, isShared = false)
    )

    val operatingAreas = listOf(
        "دريم لاند",
        "بوابة 1 / 2 / 3 / 4",
        "السنتر الشمالي / الغربي",
        "مناطق NC / ND / H / الزيرو / فلاور",
        "دريم بارك / هيلتون جولف",
        "مدينة الفردوس",
        "مول مصر / فلاج مول (سعودي)"
    )

    val initialFleetCars = listOf(
        ShuttleFleetCar(
            carNumber = "12",
            driverName = "كابتن أحمد حسن",
            plateNumber = "ط ق د 4821",
            latitude = 29.9698,
            longitude = 31.0490,
            heading = 225f,
            currentZoneName = "بوابة ١ ← النادي",
            etaMinutes = 2,
            patrolRoute = listOf(
                29.9682 to 31.0575,
                29.9718 to 31.0468,
                29.9705 to 31.0490,
                29.9690 to 31.0440,
                29.9685 to 31.0462
            )
        ),
        ShuttleFleetCar(
            carNumber = "13",
            driverName = "كابتن كريم محمود",
            plateNumber = "ج هـ س 7193",
            latitude = 29.9726,
            longitude = 31.0285,
            heading = 90f,
            currentZoneName = "مول مصر ← بوابة ٣",
            etaMinutes = 4,
            patrolRoute = listOf(
                29.9717 to 31.0171,
                29.9735 to 31.0285,
                29.9727 to 31.0365,
                29.9712 to 31.0422
            )
        ),
        ShuttleFleetCar(
            carNumber = "14",
            driverName = "كابتن محمود سعيد",
            plateNumber = "ط م ع 3054",
            latitude = 29.9652,
            longitude = 31.0355,
            heading = 160f,
            currentZoneName = "منطقة NC ← منطقة ND",
            etaMinutes = 3,
            patrolRoute = listOf(
                29.9672 to 31.0398,
                29.9648 to 31.0368,
                29.9635 to 31.0315,
                29.9598 to 31.0355,
                29.9648 to 31.0398
            )
        ),
        ShuttleFleetCar(
            carNumber = "15",
            driverName = "كابتن مصطفى عادل",
            plateNumber = "ر ب و 9216",
            latitude = 29.9665,
            longitude = 31.0298,
            heading = 45f,
            currentZoneName = "منطقة H ← بوابة ٣",
            etaMinutes = 4,
            patrolRoute = listOf(
                29.9642 to 31.0268,
                29.9688 to 31.0320,
                29.9727 to 31.0365,
                29.9690 to 31.0440
            )
        ),
        ShuttleFleetCar(
            carNumber = "16",
            driverName = "كابتن طارق نبيل",
            plateNumber = "س ن ق 5408",
            latitude = 29.9658,
            longitude = 31.0510,
            heading = 340f,
            currentZoneName = "بوابة باراديس ← المدارس",
            etaMinutes = 3,
            patrolRoute = listOf(
                29.9632 to 31.0538,
                29.9665 to 31.0472,
                29.9708 to 31.0446,
                29.9719 to 31.0432
            )
        )
    )

    fun isInsideDreamlandCorridor(lat: Double, lng: Double): Boolean =
        com.example.data.location.GeographicService.isInsideOperationalZone(lat, lng)

    fun calculateOfficialFare(
        pickup: DreamlandLocation,
        destination: DreamlandLocation,
        rideMode: RideMode
    ): Double {
        val ids = setOf(pickup.id, destination.id)
        val tiers = listOf(pickup.zoneTier, destination.zoneTier)

        if (rideMode == RideMode.SHARED) {
            return when {
                DreamlandZoneTier.EXTERNAL_MALL_OF_EGYPT in tiers -> 25.0
                DreamlandZoneTier.EXTERNAL_NEAR in tiers -> 20.0
                else -> 10.0
            }
        }

        // Exact official matrix from اتحاد شاغلي دريم لاند (24-route table)
        if (DreamlandZoneTier.EXTERNAL_MALL_OF_EGYPT in tiers) return 75.0
        if (DreamlandZoneTier.EXTERNAL_NEAR in tiers) return 50.0

        if ("gate_3" in ids) {
            return when {
                "emerald_market" in ids -> 20.0
                "flower_3" in ids -> 55.0
                "northern_center" in ids || "zone_nc" in ids || "zone_zero" in ids || "flower_2" in ids || "gate_2" in ids -> 35.0
                else -> 35.0
            }
        }

        if ("gate_2" in ids) {
            return when {
                "golf_villas" in ids -> 30.0
                "flower_3" in ids -> 60.0
                "western_center" in ids || "emerald_market" in ids || "zone_nc" in ids || "zone_zero" in ids || "flower_2" in ids -> 40.0
                "gate_3" in ids || "northern_center" in ids || "schools_hub" in ids || "nursery_mashtal" in ids || "northern_villas" in ids || "north_golf" in ids -> 35.0
                else -> 35.0
            }
        }

        return when {
            DreamlandZoneTier.INTERNAL_FLOWER3 in tiers -> 55.0
            DreamlandZoneTier.INTERNAL_SPECIAL in tiers -> 40.0
            else -> 35.0
        }
    }

    fun fareRuleLabel(pickup: DreamlandLocation, destination: DreamlandLocation, rideMode: RideMode): String {
        if (rideMode == RideMode.SHARED) {
            return if (pickup.isInsideDreamland && destination.isInsideDreamland) {
                "تحميل للفرد • داخل دريم لاند (10 ج.م)"
            } else {
                "تحميل للفرد • خارج البوابات"
            }
        }
        val tiers = listOf(pickup.zoneTier, destination.zoneTier)
        return when {
            DreamlandZoneTier.EXTERNAL_MALL_OF_EGYPT in tiers -> "تعريفة الاتحاد • مول مصر (75 ج.م)"
            DreamlandZoneTier.EXTERNAL_NEAR in tiers -> "تعريفة الاتحاد • فلاج مول سعودي / الفردوس (50 ج.م)"
            DreamlandZoneTier.INTERNAL_FLOWER3 in tiers -> "تعريفة الاتحاد • فلاور 3"
            DreamlandZoneTier.INTERNAL_SPECIAL in tiers -> "تعريفة الاتحاد • NC / الزيرو / فلاور 2"
            else -> "تعريفة الاتحاد • داخل دريم لاند"
        }
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLambda = Math.toRadians(lon2 - lon1)
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        val brng = Math.toDegrees(atan2(y, x))
        return ((brng + 360.0) % 360.0).toFloat()
    }
}

fun buildServerTimestamp(): Any = FieldValue.serverTimestamp()

@Keep
@IgnoreExtraProperties
data class SafetyAudioRecording(
    @DocumentId val id: String = "",
    val rideId: String = "",
    val userId: String = "",
    val localFilePath: String = "",
    val localFallbackPath: String = "",
    val storageUrl: String? = null,
    val durationSeconds: Long = 0L,
    val status: String = "pending_upload",
    val driverId: String = "",
    val driverName: String = "",
    val driverPhone: String = "",
    val carNumber: String = "",
    val pickupName: String = "",
    val destinationName: String = "",
    val buildingDetails: String = "",
    val passengerName: String = "",
    val passengerPhone: String = "",
    val rideStatus: String = "",
    val uploadError: String? = null,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null
) {
    val hasPlayableRemoteFile: Boolean
        get() = !storageUrl.isNullOrBlank() &&
            (storageUrl.startsWith("https://") || storageUrl.startsWith("http://"))
}

@Keep
@IgnoreExtraProperties
data class DriverGoalSettings(
    val targetEarningsEgp: Int = 1000,
    val targetCompletedRides: Int = 12
)

@Keep
@IgnoreExtraProperties
data class DriverApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val firstName: String = "",
    val fatherName: String = "",
    val grandfatherName: String = "",
    val familyName: String = "",
    val birthDate: String = "",
    val nationalId: String = "",
    val phoneNumber: String = "",
    val email: String? = null,
    val vehicleType: String = "سيارة",
    val vehicleModel: String = "",
    val vehicleColor: String = "",
    val plateNumber: String = "",
    val fleetNumber: String = "",
    val profilePhotoUrl: String? = null,
    val idFrontUrl: String? = null,
    val idBackUrl: String? = null,
    val criminalRecordUrl: String? = null,
    val licenseUrl: String? = null,
    val status: String = "pending_review",
    val rejectionReason: String? = null,
    val driverOnline: Boolean = false,
    val currentGateId: String? = null,
    val onboardPassengers: Int = 0,
    val todayEarningsEgp: Double = 0.0,
    val approvedAt: Long = 0L,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RideRating(
    @DocumentId val id: String = "",
    val rideId: String = "",
    val residentId: String = "",
    val residentName: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val carNumber: String = "",
    val pickupName: String = "",
    val destinationName: String = "",
    val stars: Int = 5,
    val comment: String = "",
    val lowRatingReason: String = "",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RideChatMessage(
    @DocumentId val id: String = "",
    val rideId: String = "",
    val senderId: String = "",
    val receiverId: String = "",
    val senderRole: String = "passenger",
    val senderName: String = "",
    val text: String = "",
    val messageType: String = "text",
    val status: String = "sent",
    val clientMsgId: String = "",
    @com.google.firebase.firestore.ServerTimestamp val deliveredAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val readAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    val isFailedLocal: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class ChatTypingStatus(
    @DocumentId val userId: String = "",
    val userRole: String = "passenger",
    val isTyping: Boolean = false,
    @com.google.firebase.firestore.ServerTimestamp val lastTypingAt: Timestamp? = null
)

data class SafetyPurgeSummary(
    val firestoreDeletedCount: Int = 0,
    val cloudinaryDeletedCount: Int = 0,
    val cloudinaryMessage: String? = null
)


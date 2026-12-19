package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.model.DriverVehicle
import com.example.ui.components.ShuttleCard
import com.example.ui.components.ShuttlePrimaryButton
import com.example.ui.components.ShuttleSecondaryButton
import com.example.ui.components.VehicleColorCatalog
import com.example.ui.components.VehicleColorPreviewImage
import com.example.ui.theme.ShuttleTheme
import java.io.File

private val vehiclePhotoSlots = listOf(
    "front" to "الأمام",
    "rear" to "الخلف",
    "left" to "الجانب الأيسر",
    "right" to "الجانب الأيمن",
    "interior" to "الصالون"
)

private fun createVehicleCameraOutputUri(context: Context, slot: String): Uri {
    val dir = File(context.filesDir, "driver_kyc").apply { mkdirs() }
    val file = File(dir, "vehicle_${slot}_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

@Composable
fun DriverVehiclesScreen(
    vehicles: List<DriverVehicle>,
    activeVehicleId: String?,
    isDriverOnline: Boolean,
    isMutating: Boolean,
    onSubmit: (String, String, String, String, Map<String, Uri>) -> Unit,
    onRequestRemoval: (String) -> Unit,
    onSetActive: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = ShuttleTheme.colors
    val vehicleModel = com.example.ui.components.FIXED_SUZUKI_VEHICLE_MODEL
    var vehicleColor by remember { mutableStateOf("") }
    var carNumber by remember { mutableStateOf("") }
    var plateNumber by remember { mutableStateOf("") }
    val selectedPhotos = remember { mutableStateMapOf<String, Uri>() }
    var pendingPhotoSlot by remember { mutableStateOf<String?>(null) }
    var chooserSlot by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showColorPickerDialog by remember { mutableStateOf(false) }
    var showPlatePickerDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var removingVehicle by remember { mutableStateOf<DriverVehicle?>(null) }
    val activeVehicle = vehicles.firstOrNull { it.id == activeVehicleId }

    if (showPlatePickerDialog) {
        com.example.ui.components.EgyptianPlatePickerDialog(
            initialPlate = plateNumber,
            onDismiss = { showPlatePickerDialog = false },
            onConfirm = { formatted ->
                plateNumber = formatted
                showPlatePickerDialog = false
            }
        )
    }

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val slot = pendingPhotoSlot
        if (uri != null && slot != null) {
            selectedPhotos[slot] = uri
            cameraError = null
        }
        pendingPhotoSlot = null
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val slot = pendingPhotoSlot
        val uri = pendingCameraUri
        pendingCameraUri = null
        pendingPhotoSlot = null
        if (success && slot != null && uri != null) {
            selectedPhotos[slot] = uri
            cameraError = null
        }
    }

    val launchCamera: (String) -> Unit = { slot ->
        runCatching {
            val outputUri = createVehicleCameraOutputUri(context, slot)
            pendingPhotoSlot = slot
            pendingCameraUri = outputUri
            cameraLauncher.launch(outputUri)
        }.onFailure {
            cameraError = "تعذر فتح الكاميرا على هذا الجهاز، يمكنك اختيار الصورة من المعرض."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val slot = pendingPhotoSlot
        if (granted && slot != null) {
            launchCamera(slot)
        } else {
            cameraError = "اسمح بصلاحية الكاميرا لتصوير العربية، أو اختر الصورة من المعرض."
            pendingPhotoSlot = null
        }
    }

    val completedPhotoCount = vehiclePhotoSlots.count { it.first in selectedPhotos }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Header Card
        ShuttleCard(
            containerColor = colors.blueTintSoft,
            borderColor = colors.blueBorder.copy(alpha = 0.85f),
            cornerRadius = 22.dp,
            padding = 16.dp
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.cardSurface)
                        .border(1.dp, colors.blueBorder, RoundedCornerShape(16.dp))
                ) {
                    VehicleColorPreviewImage(
                        colorName = activeVehicle?.vehicleColor ?: "أزرق",
                        contentDescription = "معاينة العربية النشطة",
                        modifier = Modifier
                            .size(46.dp)
                            .padding(2.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "عربياتي (${vehicles.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.headingInk
                        )
                        if (activeVehicle != null) {
                            Surface(shape = RoundedCornerShape(8.dp), color = colors.successSoft) {
                                Text(
                                    text = "نشطة • كود ${activeVehicle.carNumber}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.successAccent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "تُراجع كل عربية من الإدارة قبل ظهورها للعملاء واستقبال الطلبات.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }

        if (vehicles.isNotEmpty()) {
            vehicles.forEach { vehicle ->
                DriverVehicleCard(
                    vehicle = vehicle,
                    isActive = vehicle.id == activeVehicleId,
                    isDriverOnline = isDriverOnline,
                    isMutating = isMutating,
                    onRequestRemoval = { removingVehicle = vehicle },
                    onSetActive = { onSetActive(vehicle.id) }
                )
            }
        }

        // Add New Vehicle Card with Visual Color Selector Popup + Camera/Gallery Grid
        ShuttleCard(
            containerColor = colors.cardSurface,
            borderColor = colors.borderLight,
            cornerRadius = 22.dp,
            padding = 16.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "إضافة عربية للمراجعة",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.headingInk
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (completedPhotoCount == 5) colors.successSoft else colors.blueTint
                    ) {
                        Text(
                            text = "$completedPhotoCount / 5 صور",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (completedPhotoCount == 5) colors.successAccent else colors.accentBlue,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { completedPhotoCount / 5f },
                    color = if (completedPhotoCount == 5) colors.successAccent else colors.accentBlue,
                    trackColor = colors.blueTint,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )

                if (activeVehicle != null && activeVehicle.isLegacy) {
                    TextButton(onClick = {
                        vehicleColor = activeVehicle.vehicleColor
                        carNumber = activeVehicle.carNumber
                        plateNumber = activeVehicle.plateNumber
                    }) { Text("إكمال بيانات وصور العربية الحالية", color = colors.accentBlue) }
                }

                // Fixed Locked Vehicle Model (Suzuki S-Presso only)
                ShuttleCard(
                    containerColor = colors.blueTintSoft,
                    borderColor = colors.blueBorder,
                    cornerRadius = 16.dp,
                    padding = 12.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.cardSurface)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DirectionsCar,
                                contentDescription = null,
                                tint = colors.accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "نوع / موديل العربية المعتمد (ثابت)",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                            Text(
                                text = vehicleModel,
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

                val selectedColorSpec = remember(vehicleColor) {
                    vehicleColor.takeIf { it.isNotBlank() }?.let { VehicleColorCatalog.resolve(it) }
                }

                // Stylized Color Selector Trigger opening Popup Color List
                Surface(
                    onClick = { showColorPickerDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selectedColorSpec != null) colors.blueTintSoft else colors.subtleSurface,
                    border = BorderStroke(1.2.dp, if (selectedColorSpec != null) colors.accentBlue else colors.borderLight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("vehicle_color_picker_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        if (selectedColorSpec != null) {
                            VehicleColorPreviewImage(
                                colorName = selectedColorSpec.wireValue,
                                contentDescription = selectedColorSpec.displayLabel,
                                modifier = Modifier.size(width = 52.dp, height = 34.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(selectedColorSpec.swatchColor)
                                    .border(1.dp, colors.borderLight, CircleShape)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "لون العربية: ${selectedColorSpec.displayLabel}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.headingInk,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.blueTint)
                            ) {
                                Icon(Icons.Outlined.Palette, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "اختر لون العربية",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk
                                )
                                Text(
                                    text = "أزرق • أبيض • رمادي • أسود • أورانج • أحمر",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "فتح قائمة الألوان",
                            tint = colors.accentBlue
                        )
                    }
                }

                OutlinedTextField(
                    value = carNumber,
                    onValueChange = { carNumber = it.filter(Char::isDigit).take(12) },
                    label = { Text("كود العربية") },
                    placeholder = { Text("مثال: 12") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "لوحة المرور المصرية (2–4 حروف + 3–4 أرقام):",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.headingInk
                )
                com.example.ui.components.EgyptianPlatePreviewCard(
                    plateNumber = plateNumber,
                    onClick = { showPlatePickerDialog = true },
                    testTag = "vehicle_egyptian_plate_trigger"
                )

                Text(
                    text = "اضغط على كل زاوية لالتقاط صورة بالكاميرا أو اختيارها من المعرض:",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )

                cameraError?.let { msg ->
                    Surface(shape = RoundedCornerShape(12.dp), color = colors.errorSoft, modifier = Modifier.fillMaxWidth()) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = colors.errorAccent, modifier = Modifier.padding(10.dp))
                    }
                }

                // Clean 2-column grid for all 5 vehicle angles
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    vehiclePhotoSlots.chunked(2).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            rowItems.forEach { (key, label) ->
                                val uri = selectedPhotos[key]
                                Surface(
                                    onClick = { chooserSlot = key to label },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (uri != null) colors.blueTintSoft else colors.subtleSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (uri != null) colors.accentBlue else colors.borderLight
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("vehicle_photo_slot_$key")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(10.dp)
                                    ) {
                                        if (uri != null) {
                                            AsyncImage(
                                                model = uri,
                                                contentDescription = label,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(52.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                        } else {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(52.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.accentBlue.copy(alpha = 0.10f))
                                            ) {
                                                Icon(
                                                    Icons.Outlined.AddAPhoto,
                                                    contentDescription = label,
                                                    tint = colors.accentBlue,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = colors.headingInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (uri != null) "تمت الإضافة • تعديل" else "كاميرا / معرض",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (uri != null) colors.successAccent else colors.textSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                ShuttlePrimaryButton(
                    text = if (isMutating) "جاري رفع الصور والإرسال..." else "إرسال العربية للمراجعة",
                    onClick = { onSubmit(vehicleModel, vehicleColor, carNumber, plateNumber, selectedPhotos.toMap()) },
                    enabled = !isMutating &&
                        vehicleColor.isNotBlank() &&
                        carNumber.isNotBlank() &&
                        com.example.ui.components.isValidEgyptianPlate(plateNumber) &&
                        completedPhotoCount == 5,
                    isLoading = isMutating,
                    testTag = "submit_driver_vehicle_button"
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    // Visual Car Color Popup List Dialog (بوب أب ليست الألوان بصور العربيات)
    if (showColorPickerDialog) {
        AlertDialog(
            onDismissRequest = { showColorPickerDialog = false },
            containerColor = colors.cardSurface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Palette, contentDescription = null, tint = colors.accentBlue)
                    Text("اختر لون العربية", color = colors.headingInk, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    VehicleColorCatalog.options.forEach { option ->
                        val isSelected = vehicleColor == option.wireValue
                        Surface(
                            onClick = {
                                vehicleColor = option.wireValue
                                showColorPickerDialog = false
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) colors.blueTint else colors.subtleSurface,
                            border = BorderStroke(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) colors.accentBlue else colors.borderLight
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vehicle_color_option_${option.wireValue}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                VehicleColorPreviewImage(
                                    colorName = option.wireValue,
                                    contentDescription = option.displayLabel,
                                    modifier = Modifier.size(width = 72.dp, height = 46.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(option.swatchColor)
                                        .border(1.dp, colors.borderLight, CircleShape)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = option.displayLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "محدد",
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showColorPickerDialog = false }) {
                    Text("إغلاق", color = colors.textSecondary)
                }
            }
        )
    }

    // Camera vs Gallery Source Dialog
    chooserSlot?.let { (slotKey, slotLabel) ->
        AlertDialog(
            onDismissRequest = { chooserSlot = null },
            containerColor = colors.cardSurface,
            title = { Text("إضافة صورة ($slotLabel)", color = colors.headingInk) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShuttlePrimaryButton(
                        text = "تصوير بالكاميرا الآن",
                        onClick = {
                            chooserSlot = null
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                launchCamera(slotKey)
                            } else {
                                pendingPhotoSlot = slotKey
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        testTag = "vehicle_photo_camera_option"
                    )
                    ShuttleSecondaryButton(
                        text = "اختيار من معرض الصور",
                        onClick = {
                            chooserSlot = null
                            pendingPhotoSlot = slotKey
                            galleryPicker.launch("image/*")
                        },
                        testTag = "vehicle_photo_gallery_option"
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { chooserSlot = null }) {
                    Text("إلغاء", color = colors.textSecondary)
                }
            }
        )
    }

    removingVehicle?.let { vehicle ->
        AlertDialog(
            onDismissRequest = { removingVehicle = null },
            containerColor = colors.cardSurface,
            title = { Text("طلب إزالة العربية", color = colors.headingInk) },
            text = { Text("هنبعت طلب إزالة عربية ${vehicle.carNumber} للإدارة. هتفضل معتمدة لحد ما الإدارة توافق.", color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = { onRequestRemoval(vehicle.id); removingVehicle = null }, enabled = !isMutating) {
                    Text("إرسال الطلب", color = colors.accentBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { removingVehicle = null }) {
                    Text("رجوع", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun DriverVehicleCard(
    vehicle: DriverVehicle,
    isActive: Boolean,
    isDriverOnline: Boolean,
    isMutating: Boolean,
    onRequestRemoval: () -> Unit,
    onSetActive: () -> Unit
) {
    val colors = ShuttleTheme.colors
    val colorSpec = remember(vehicle.vehicleColor) { VehicleColorCatalog.resolve(vehicle.vehicleColor) }
    val (statusLabel, statusColor) = when (vehicle.status) {
        "approved" -> "معتمدة" to colors.successAccent
        "pending_review" -> "بانتظار المراجعة" to colors.accentBlue
        "rejected" -> "مرفوضة" to colors.errorAccent
        "removal_requested" -> "طلب الإزالة قيد المراجعة" to colors.accentBlue
        "removed" -> "تمت الإزالة" to colors.textSecondary
        else -> vehicle.status to colors.textSecondary
    }
    ShuttleCard(
        containerColor = colors.cardSurface,
        borderColor = if (isActive) colors.accentBlue else colors.borderLight,
        cornerRadius = 22.dp,
        padding = 16.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 64.dp, height = 46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.blueTintSoft)
                        .border(1.dp, if (isActive) colors.accentBlue else colors.borderLight, RoundedCornerShape(14.dp))
                ) {
                    VehicleColorPreviewImage(
                        colorName = vehicle.vehicleColor,
                        contentDescription = vehicle.vehicleColor,
                        modifier = Modifier
                            .size(width = 56.dp, height = 38.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "${vehicle.vehicleModel} • ${colorSpec.displayLabel}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.headingInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Text(
                        "كود ${vehicle.carNumber} • لوحة ${vehicle.plateNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Surface(shape = RoundedCornerShape(10.dp), color = if (isActive) colors.successSoft else statusColor.copy(alpha = 0.12f)) {
                    Text(
                        text = if (isActive) "النشطة" else statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isActive) colors.successAccent else statusColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            if (vehicle.rejectionReason?.isNotBlank() == true) {
                Surface(shape = RoundedCornerShape(10.dp), color = colors.errorSoft, modifier = Modifier.fillMaxWidth()) {
                    Text(vehicle.rejectionReason, style = MaterialTheme.typography.bodySmall, color = colors.errorAccent, modifier = Modifier.padding(10.dp))
                }
            }
            val urls = listOf(
                vehicle.frontPhotoUrl,
                vehicle.rearPhotoUrl,
                vehicle.leftPhotoUrl,
                vehicle.rightPhotoUrl,
                vehicle.interiorPhotoUrl
            ).filter(String::isNotBlank)
            if (urls.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    urls.forEach { url ->
                        AsyncImage(
                            model = url,
                            contentDescription = "صورة العربية",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
            } else if (vehicle.isLegacy) {
                Text(
                    "عربية مسجلة قبل إضافة إدارة العربيات. أضف عربية جديدة بصورها لمراجعة الإدارة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            if (vehicle.status == "approved" && !isActive) {
                ShuttleSecondaryButton(
                    text = if (isDriverOnline) "أوقف استقبال الرحلات لتغيير العربية" else "اختيار العربية للعمل",
                    onClick = onSetActive,
                    enabled = !isDriverOnline && !isMutating
                )
                TextButton(onClick = onRequestRemoval, enabled = !isDriverOnline && !isMutating) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = colors.errorAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("طلب إزالة العربية", color = colors.errorAccent)
                }
            }
        }
    }
}

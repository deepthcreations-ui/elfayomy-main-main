package com.example.ui.components.vehicle

import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color

/**
 * Exact compact electric hatchback paint variants exported by create_vehicle.py.
 */
enum class VehicleColor(
    val assetKey: String,
    val labelAr: String,
    val hexColor: String,
    val metallic: Float,
    val roughness: Float,
    val coat: Float
) {
    BLUE(
        assetKey = "blue",
        labelAr = "أزرق",
        hexColor = "#1D6FD8",
        metallic = 0.24f,
        roughness = 0.25f,
        coat = 0.90f
    ),
    ORANGE(
        assetKey = "orange",
        labelAr = "برتقالي",
        hexColor = "#E67912",
        metallic = 0.22f,
        roughness = 0.26f,
        coat = 0.88f
    ),
    RED(
        assetKey = "red",
        labelAr = "أحمر",
        hexColor = "#D61D17",
        metallic = 0.22f,
        roughness = 0.24f,
        coat = 0.92f
    ),
    SILVER(
        assetKey = "silver",
        labelAr = "فضي",
        hexColor = "#A9AEB5",
        metallic = 0.48f,
        roughness = 0.25f,
        coat = 0.85f
    );

    val argbInt: Int
        get() = AndroidColor.parseColor(hexColor)

    val composeColor: Color
        get() = Color(argbInt)

    val glbAssetPath: String
        get() = "vehicles/compact_car_${assetKey}.glb"

    fun spriteAssetPath(directionIndex: Int): String {
        val safeIdx = ((directionIndex % DIRECTION_COUNT) + DIRECTION_COUNT) % DIRECTION_COUNT
        return "vehicles/sprites/vehicle_${assetKey}_dir_${safeIdx.toString().padStart(2, '0')}.png"
    }

    companion object {
        const val DIRECTION_COUNT = 24
        const val DEGREES_PER_DIRECTION = 360.0 / DIRECTION_COUNT
    }
}

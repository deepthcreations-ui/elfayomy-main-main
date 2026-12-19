package com.example.ui.components.vehicle

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val TAG_VEHICLE_ASSET = "VehicleAssetManager"
private const val GLB_MAGIC_GLTF = 0x46546C67 // "glTF" little-endian
private const val GLB_VERSION_2 = 2
private const val DEFAULT_SPRITE_SIZE_PX = 160

/**
 * Validates optional local GLB binary headers, loads pre-rendered Blender PNG sprites
 * from assets/vehicles/sprites/ when available, and seamlessly falls back to the native
 * Kotlin 3D orthographic chase-camera rasterizer built from create_vehicle.py geometry.
 */
class VehicleAssetManager(
    context: Context,
    private val spriteSizePx: Int = DEFAULT_SPRITE_SIZE_PX
) {
    private val appContext = context.applicationContext

    fun validateGlbHeader(color: VehicleColor): Boolean {
        return runCatching {
            appContext.assets.open(color.glbAssetPath).use { stream ->
                val header = ByteArray(12)
                if (stream.read(header) != 12) return@use false
                val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
                val magic = buffer.int
                val version = buffer.int
                val totalLength = buffer.int
                magic == GLB_MAGIC_GLTF && version == GLB_VERSION_2 && totalLength >= 12
            }
        }.onFailure { err ->
            Log.d(TAG_VEHICLE_ASSET, "Optional GLB not bundled (${color.glbAssetPath}): ${err.message}")
        }.getOrDefault(false)
    }

    fun resolveGlbAssetUri(color: VehicleColor): String =
        "file:///android_asset/${color.glbAssetPath}"

    /**
     * Loads the 24-direction transparent PNG sprite for [color] and [directionIndex]
     * from assets if bundled; otherwise renders it directly from the exact 3.65m x 1.68m x 1.52m
     * parametric 3D hatchback mesh.
     */
    fun loadDirectionBitmap(color: VehicleColor, directionIndex: Int): Bitmap {
        val safeIdx = ((directionIndex % VehicleColor.DIRECTION_COUNT) + VehicleColor.DIRECTION_COUNT) %
            VehicleColor.DIRECTION_COUNT
        val fromAssets = runCatching {
            appContext.assets.open(color.spriteAssetPath(safeIdx)).use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()

        if (fromAssets != null) {
            return if (fromAssets.width == spriteSizePx && fromAssets.height == spriteSizePx) {
                fromAssets
            } else {
                Bitmap.createScaledBitmap(fromAssets, spriteSizePx, spriteSizePx, true)
            }
        }

        return Vehicle3DSpriteRenderer.renderDirection(
            color = color,
            directionIndex = safeIdx,
            sizePx = spriteSizePx
        )
    }
}

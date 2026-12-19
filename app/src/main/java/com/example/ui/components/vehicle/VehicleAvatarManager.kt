package com.example.ui.components.vehicle

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Strategy A production Google Maps 3D Vehicle Avatar Manager:
 * - 96-slot LruCache covering 4 paint colors x 24 discrete headings (15° increments)
 * - Discreet directional switching with zero flat-marker distortion
 * - Instant live color switching without changing position or bearing
 */
class VehicleAvatarManager(
    context: Context,
    private val assetManager: VehicleAssetManager = VehicleAssetManager(context),
    initialColor: VehicleColor = VehicleColor.BLUE
) {
    var activeColor: VehicleColor = initialColor
        private set

    private val bitmapCache = LruCache<String, Bitmap>(CACHE_SLOTS)
    private val descriptorCache = LruCache<String, BitmapDescriptor>(CACHE_SLOTS)

    fun setColor(color: VehicleColor) {
        activeColor = color
    }

    fun getBitmap(
        color: VehicleColor = activeColor,
        headingDeg: Double
    ): Bitmap {
        val dirIdx = directionIndexForHeading(headingDeg)
        val key = cacheKey(color, dirIdx)
        bitmapCache.get(key)?.let { return it }
        val rendered = assetManager.loadDirectionBitmap(color, dirIdx)
        bitmapCache.put(key, rendered)
        return rendered
    }

    fun getDescriptor(
        color: VehicleColor = activeColor,
        headingDeg: Double
    ): BitmapDescriptor? {
        val dirIdx = directionIndexForHeading(headingDeg)
        val key = cacheKey(color, dirIdx)
        descriptorCache.get(key)?.let { return it }
        val bmp = getBitmap(color, headingDeg)
        val descriptor = runCatching { BitmapDescriptorFactory.fromBitmap(bmp) }.getOrNull()
        if (descriptor != null) {
            descriptorCache.put(key, descriptor)
        }
        return descriptor
    }

    suspend fun prewarmColor(color: VehicleColor) = withContext(Dispatchers.Default) {
        for (dir in 0 until VehicleColor.DIRECTION_COUNT) {
            val key = cacheKey(color, dir)
            if (bitmapCache.get(key) == null) {
                bitmapCache.put(key, assetManager.loadDirectionBitmap(color, dir))
            }
        }
    }

    fun release() {
        descriptorCache.evictAll()
        bitmapCache.evictAll()
    }

    companion object {
        const val CACHE_SLOTS = 96 // 4 colors x 24 directions

        fun directionIndexForHeading(headingDeg: Double): Int {
            val normalized = VehicleMovementController.normalizeHeading(headingDeg)
            val raw = (normalized / VehicleColor.DEGREES_PER_DIRECTION).roundToInt()
            return ((raw % VehicleColor.DIRECTION_COUNT) + VehicleColor.DIRECTION_COUNT) %
                VehicleColor.DIRECTION_COUNT
        }

        private fun cacheKey(color: VehicleColor, dirIdx: Int): String =
            "${color.assetKey}_dir_${dirIdx.toString().padStart(2, '0')}"
    }
}

package com.example.data.location

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Single source of truth for all operational boundary, point-in-polygon,
 * restricted-zone, speed-limit, and GeoJSON parsing calculations across the app.
 */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

data class GeoZonePolygon(
    val id: String = "dreamland_primary",
    val name: String = "نطاق دريم لاند التشغيلي",
    val points: List<GeoPoint> = emptyList(),
    val isRestricted: Boolean = false,
    val isVerifiedSurveyPolygon: Boolean = false
)

data class GeoBoundaryConfig(
    val companyId: String = "elfayomy_dreamland",
    val zoneName: String = "نطاق دريم لاند التشغيلي",
    val points: List<GeoPoint> = GeographicService.defaultConfigurablePolygon,
    val restrictedZones: List<GeoZonePolygon> = emptyList(),
    val maxSpeedKmh: Double = 60.0,
    val showOnMap: Boolean = false,
    val outOfZonePolicy: String = "warn_and_block", // warn_and_block | warn_only
    val isVerifiedSurveyPolygon: Boolean = false,
    val updatedAtMillis: Long = 0L
)

object GeographicService {

    /**
     * Configurable initial operational envelope covering the existing Dream Land corridor.
     * Note: marked isVerifiedSurveyPolygon = false so admins know to import the exact
     * surveyed GeoJSON polygon from the Geographic Control Center when ready.
     */
    val defaultConfigurablePolygon: List<GeoPoint> = listOf(
        GeoPoint(29.9300, 30.9300),
        GeoPoint(29.9300, 31.0800),
        GeoPoint(30.0150, 31.0800),
        GeoPoint(30.0150, 30.9300)
    )

    @Volatile
    private var activeConfig: GeoBoundaryConfig = GeoBoundaryConfig()

    fun updateActiveConfig(config: GeoBoundaryConfig) {
        if (config.points.size >= 3) {
            activeConfig = config
        }
    }

    fun getActiveConfig(): GeoBoundaryConfig = activeConfig

    /**
     * Standard ray-casting point-in-polygon check (works for convex & concave polygons).
     * Handles edge coordinates safely and never rejects valid finite coordinates near the ring.
     */
    fun isPointInPolygon(lat: Double, lng: Double, polygon: List<GeoPoint>): Boolean {
        if (!lat.isFinite() || !lng.isFinite() || lat !in -90.0..90.0 || lng !in -180.0..180.0) {
            return false
        }
        if (polygon.size < 3) return false
        var inside = false
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            val xi = polygon[i].longitude
            val yi = polygon[i].latitude
            val xj = polygon[j].longitude
            val yj = polygon[j].latitude

            val intersects = ((yi > lat) != (yj > lat)) &&
                (lng < (xj - xi) * (lat - yi) / ((yj - yi).takeIf { it != 0.0 } ?: 1e-12) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    fun isInsideOperationalZone(lat: Double, lng: Double): Boolean {
        return isPointInPolygon(lat, lng, activeConfig.points)
    }

    fun findRestrictedZoneViolation(lat: Double, lng: Double): GeoZonePolygon? {
        return activeConfig.restrictedZones.firstOrNull { zone ->
            zone.isRestricted && isPointInPolygon(lat, lng, zone.points)
        }
    }

    fun isSpeedViolation(speedKmh: Double): Boolean =
        speedKmh.isFinite() && speedKmh > activeConfig.maxSpeedKmh

    fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    /**
     * Parses a GeoJSON Polygon/Feature/FeatureCollection OR simple JSON array of {lat,lng} points.
     * GeoJSON uses [longitude, latitude] coordinate ordering.
     */
    fun parsePolygonInput(raw: String): Result<List<GeoPoint>> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "أدخل بيانات GeoJSON أو قائمة الإحداثيات." }

        val extracted: List<GeoPoint> = if (trimmed.startsWith("{")) {
            val obj = JSONObject(trimmed)
            val coordsArray = when (obj.optString("type")) {
                "FeatureCollection" -> {
                    val features = obj.optJSONArray("features")
                        ?: error("لا توجد عناصر داخل FeatureCollection.")
                    require(features.length() > 0) { "FeatureCollection فارغة." }
                    features.getJSONObject(0).getJSONObject("geometry").getJSONArray("coordinates")
                }
                "Feature" -> obj.getJSONObject("geometry").getJSONArray("coordinates")
                "Polygon" -> obj.getJSONArray("coordinates")
                else -> obj.optJSONArray("points")
                    ?: error("صيغة GeoJSON غير مدعومة (استخدم Polygon أو Feature أو FeatureCollection).")
            }
            if (obj.has("points")) {
                parseLatLngObjectArray(coordsArray)
            } else {
                // Polygon coordinates: [ [ [lng, lat], ... ] ]
                val outerRing = coordsArray.getJSONArray(0)
                buildList {
                    for (i in 0 until outerRing.length()) {
                        val pair = outerRing.getJSONArray(i)
                        val lng = pair.getDouble(0)
                        val lat = pair.getDouble(1)
                        require(lat in -90.0..90.0 && lng in -180.0..180.0) {
                            "إحداثي غير صالح في النقطة ${i + 1}."
                        }
                        add(GeoPoint(lat, lng))
                    }
                }
            }
        } else if (trimmed.startsWith("[")) {
            parseLatLngObjectArray(JSONArray(trimmed))
        } else {
            // Support simple CSV lines: "lat, lng" per line
            trimmed.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapIndexed { idx, line ->
                    val parts = line.split(",", " ", "\t").filter { it.isNotBlank() }
                    require(parts.size >= 2) { "السطر ${idx + 1} لا يحتوي على خط عرض وطول." }
                    val lat = parts[0].toDouble()
                    val lng = parts[1].toDouble()
                    require(lat in -90.0..90.0 && lng in -180.0..180.0) {
                        "إحداثي غير صالح في السطر ${idx + 1}."
                    }
                    GeoPoint(lat, lng)
                }
        }

        val cleaned = if (extracted.size >= 2 && extracted.first() == extracted.last()) {
            extracted.dropLast(1)
        } else {
            extracted
        }
        require(cleaned.size >= 3) { "يجب إدخال 3 نقاط على الأقل لتكوين مضلع جغرافي صحيح." }
        cleaned
    }

    private fun parseLatLngObjectArray(arr: JSONArray): List<GeoPoint> = buildList {
        for (i in 0 until arr.length()) {
            val item = arr.get(i)
            when (item) {
                is JSONObject -> {
                    val lat = if (item.has("lat")) item.getDouble("lat") else item.getDouble("latitude")
                    val lng = if (item.has("lng")) item.getDouble("lng") else item.getDouble("longitude")
                    require(lat in -90.0..90.0 && lng in -180.0..180.0)
                    add(GeoPoint(lat, lng))
                }
                is JSONArray -> {
                    val a = item.getDouble(0)
                    val b = item.getDouble(1)
                    // Heuristic: Egypt lat ~29-31, lng ~30-32; GeoJSON arrays default to [lng, lat]
                    add(GeoPoint(b, a))
                }
            }
        }
    }

    fun exportToGeoJson(config: GeoBoundaryConfig): String {
        val ring = JSONArray()
        val closed = if (config.points.isNotEmpty() && config.points.first() != config.points.last()) {
            config.points + config.points.first()
        } else {
            config.points
        }
        closed.forEach { p ->
            ring.put(JSONArray().put(p.longitude).put(p.latitude))
        }
        val feature = JSONObject()
            .put("type", "Feature")
            .put("properties", JSONObject().put("name", config.zoneName).put("companyId", config.companyId))
            .put(
                "geometry",
                JSONObject()
                    .put("type", "Polygon")
                    .put("coordinates", JSONArray().put(ring))
            )
        return feature.toString(2)
    }

    /**
     * Generates a deterministic incident key for deduplicating geofence/speed/offline alerts
     * within a cooling window so admins never receive repeated spam for the same incident.
     */
    fun buildIncidentDedupKey(vehicleId: String, alertType: String, timeBucketMinutes: Int = 10): String {
        val bucket = System.currentTimeMillis() / (timeBucketMinutes * 60_000L)
        return "${vehicleId.trim()}_${alertType.trim()}_$bucket"
    }
}

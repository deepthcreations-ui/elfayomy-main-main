package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import com.example.R
import com.example.data.model.DreamlandCatalog
import com.example.data.model.DreamlandLocation
import com.google.android.gms.maps.model.LatLng
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal enum class TrafficLevel {
    SMOOTH,
    MODERATE,
    HEAVY
}

internal data class RouteSegment(
    val points: List<LatLng>,
    val trafficLevel: TrafficLevel
)

internal data class RouteWaypoint(
    val position: LatLng,
    val instruction: String,
    val distanceMeters: Double,
    val maneuver: String,
    val streetName: String = "",
    val isMajor: Boolean = false
)

internal data class RouteDirectionArrow(
    val position: LatLng,
    val bearing: Float
)

internal data class RouteOption(
    val points: List<LatLng>,
    val segments: List<RouteSegment> = emptyList(),
    val waypoints: List<RouteWaypoint> = emptyList(),
    val distanceMeters: Double,
    val durationSeconds: Double,
    val trafficDurationSeconds: Double? = null,
    val summary: String = "",
    val label: String = "طريق بديل",
    val isSmartAvoidance: Boolean = false,
    val minutesSavedVsSlowest: Int = 0,
    val congestedDistanceMeters: Double = 0.0,
    val source: String = "OSRM"
) {
    val effectiveDurationSeconds: Double get() = trafficDurationSeconds ?: durationSeconds

    val distanceKmText: String
        get() = if (distanceMeters >= 1000.0) {
            "${"%.1f".format(distanceMeters / 1000.0)} كم"
        } else {
            "${distanceMeters.roundToInt()} م"
        }

    val durationMinText: String
        get() = "${(effectiveDurationSeconds / 60.0).roundToInt().coerceAtLeast(1)} د"

    val hasHeavySegments: Boolean
        get() = segments.any { it.trafficLevel == TrafficLevel.HEAVY }

    val hasModerateSegments: Boolean
        get() = segments.any { it.trafficLevel == TrafficLevel.MODERATE }

    val trafficBadge: String?
        get() {
            val traffic = trafficDurationSeconds
            if (traffic != null && durationSeconds > 0.0) {
                val ratio = traffic / durationSeconds
                return when {
                    ratio <= 1.15 -> "سلس"
                    ratio <= 1.38 -> "زحمة خفيفة"
                    else -> "مزدحم"
                }
            }
            if (segments.isEmpty()) return null
            val congestedRatio = if (distanceMeters > 0.0) congestedDistanceMeters / distanceMeters else 0.0
            return when {
                congestedRatio >= 0.30 -> "مزدحم"
                congestedRatio >= 0.12 || hasHeavySegments -> "زحمة خفيفة"
                else -> "سلس"
            }
        }

    val nextGuidanceWaypoint: RouteWaypoint?
        get() = waypoints.firstOrNull { it.isMajor && it.instruction.isNotBlank() }
            ?: waypoints.firstOrNull { it.instruction.isNotBlank() }

    val majorWaypoints: List<RouteWaypoint>
        get() = waypoints.filter { it.isMajor }.take(6)
}

private data class CachedRoutes(
    val fetchedAtElapsedMs: Long,
    val routes: List<RouteOption>
)

private const val ROUTE_CACHE_TTL_MS = 60_000L
private val routeCache = ConcurrentHashMap<String, CachedRoutes>()

internal fun haversineMeters(a: LatLng, b: LatLng): Double {
    val r = 6_371_000.0
    val dLat = (b.latitude - a.latitude) * PI / 180.0
    val dLng = (b.longitude - a.longitude) * PI / 180.0
    val lat1 = a.latitude * PI / 180.0
    val lat2 = b.latitude * PI / 180.0
    val sinDLat = sin(dLat / 2.0)
    val sinDLng = sin(dLng / 2.0)
    val h = sinDLat * sinDLat + cos(lat1) * cos(lat2) * sinDLng * sinDLng
    return 2.0 * r * atan2(sqrt(h), sqrt((1.0 - h).coerceAtLeast(0.0)))
}

internal fun computeBearingDegrees(from: LatLng, to: LatLng): Float {
    val lat1 = from.latitude * PI / 180.0
    val lat2 = to.latitude * PI / 180.0
    val dLng = (to.longitude - from.longitude) * PI / 180.0
    val y = sin(dLng) * cos(lat2)
    val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
    return (((atan2(y, x) * 180.0 / PI) + 360.0) % 360.0).toFloat()
}

internal fun sampleDirectionArrows(
    points: List<LatLng>,
    spacingMeters: Double = 240.0,
    maxArrows: Int = 10
): List<RouteDirectionArrow> {
    if (points.size < 2) return emptyList()

    var totalLen = 0.0
    for (i in 0 until points.lastIndex) {
        totalLen += haversineMeters(points[i], points[i + 1])
    }
    if (totalLen < 120.0) return emptyList()

    val effectiveSpacing = (totalLen / (maxArrows + 1).toDouble()).coerceAtLeast(spacingMeters)
    val arrows = mutableListOf<RouteDirectionArrow>()
    var nextTarget = effectiveSpacing * 0.75
    var traversed = 0.0

    for (i in 0 until points.lastIndex) {
        val a = points[i]
        val b = points[i + 1]
        val segLen = haversineMeters(a, b)
        if (segLen < 1.0) continue

        while (traversed + segLen >= nextTarget && arrows.size < maxArrows) {
            if (nextTarget > totalLen - 70.0) break
            val frac = ((nextTarget - traversed) / segLen).coerceIn(0.0, 1.0)
            val pos = LatLng(
                a.latitude + (b.latitude - a.latitude) * frac,
                a.longitude + (b.longitude - a.longitude) * frac
            )
            arrows.add(RouteDirectionArrow(pos, computeBearingDegrees(a, b)))
            nextTarget += effectiveSpacing
        }
        traversed += segLen
        if (arrows.size >= maxArrows) break
    }
    return arrows
}

private data class ProjectedLandmark(
    val place: DreamlandLocation,
    val distanceToRouteMeters: Double,
    val routeProgress: Double
)

internal fun findCorridorLandmarks(
    points: List<LatLng>,
    excludeIds: Set<String>,
    maxDistanceMeters: Double = 220.0,
    maxCount: Int = 3
): List<DreamlandLocation> {
    if (points.size < 2) return emptyList()

    val matches = mutableListOf<ProjectedLandmark>()
    val totalSegments = points.lastIndex.toDouble().coerceAtLeast(1.0)

    DreamlandCatalog.places.forEach { place ->
        if (place.id in excludeIds) return@forEach
        val candidate = LatLng(place.latitude, place.longitude)
        var bestDist = Double.MAX_VALUE
        var bestProgress = 0.0
        for (i in 0 until points.lastIndex) {
            val (dist, t) = pointToSegmentDistanceMeters(candidate, points[i], points[i + 1])
            if (dist < bestDist) {
                bestDist = dist
                bestProgress = (i + t) / totalSegments
            }
        }
        if (bestDist <= maxDistanceMeters && bestProgress in 0.06..0.94) {
            matches.add(ProjectedLandmark(place, bestDist, bestProgress))
        }
    }

    return matches
        .sortedBy { it.routeProgress }
        .take(maxCount)
        .map { it.place }
}

private fun pointToSegmentDistanceMeters(p: LatLng, a: LatLng, b: LatLng): Pair<Double, Double> {
    val refLatRad = ((a.latitude + b.latitude) * 0.5) * PI / 180.0
    val metersPerLat = 111_320.0
    val metersPerLng = 111_320.0 * cos(refLatRad)

    val ax = 0.0
    val ay = 0.0
    val bx = (b.longitude - a.longitude) * metersPerLng
    val by = (b.latitude - a.latitude) * metersPerLat
    val px = (p.longitude - a.longitude) * metersPerLng
    val py = (p.latitude - a.latitude) * metersPerLat

    val lenSq = bx * bx + by * by
    val t = if (lenSq <= 0.0001) 0.0 else ((px * bx + py * by) / lenSq).coerceIn(0.0, 1.0)
    val projX = ax + t * bx
    val projY = ay + t * by
    val dx = px - projX
    val dy = py - projY
    return sqrt(dx * dx + dy * dy) to t
}

internal fun shortLandmarkName(fullName: String): String {
    return fullName
        .substringBefore(" - ")
        .substringBefore(" (دريم")
        .trim()
        .take(22)
}

internal fun formatDistanceArabic(meters: Double): String {
    return if (meters >= 1000.0) {
        "${"%.1f".format(meters / 1000.0)} كم"
    } else {
        "${((meters / 10.0).roundToInt() * 10).coerceAtLeast(10)} م"
    }
}

private fun classifyStepTraffic(
    distanceMeters: Double,
    durationSeconds: Double,
    routeTrafficRatio: Double = 1.0
): TrafficLevel {
    if (durationSeconds <= 0.5 || distanceMeters <= 5.0) return TrafficLevel.SMOOTH
    val adjustedDuration = durationSeconds * routeTrafficRatio.coerceIn(0.85, 2.5)
    val speedKmh = (distanceMeters / adjustedDuration) * 3.6
    return when {
        speedKmh < 12.0 -> TrafficLevel.HEAVY
        speedKmh < 22.0 -> TrafficLevel.MODERATE
        else -> TrafficLevel.SMOOTH
    }
}

private fun stripHtmlTags(raw: String): String {
    return raw
        .replace(Regex("<[^>]*>"), " ")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace(Regex("\\s+"), " ")
        .trim()
}

private fun isMajorManeuver(maneuver: String): Boolean {
    val normalized = maneuver.lowercase()
    return normalized.contains("turn") ||
        normalized.contains("roundabout") ||
        normalized.contains("rotary") ||
        normalized.contains("uturn") ||
        normalized.contains("fork") ||
        normalized.contains("ramp") ||
        normalized.contains("merge")
}

private fun buildOsrmArabicInstruction(type: String, modifier: String, streetName: String): String {
    val roadSuffix = if (streetName.isNotBlank()) " إلى $streetName" else ""
    return when (type.lowercase()) {
        "depart" -> if (streetName.isNotBlank()) "اتجه عبر $streetName" else "ابدأ التحرك على المسار"
        "arrive" -> "الوصول إلى الوجهة"
        "roundabout", "rotary" -> "ادخل الدوران$roadSuffix"
        "merge" -> "اندمج$roadSuffix"
        "fork" -> when {
            modifier.contains("right") -> "الزم اليمين عند المفترق$roadSuffix"
            modifier.contains("left") -> "الزم اليسار عند المفترق$roadSuffix"
            else -> "تابع عند المفترق$roadSuffix"
        }
        else -> when (modifier.lowercase()) {
            "uturn" -> "استدر للخلف (U-turn)$roadSuffix"
            "sharp right" -> "انعطف يمينًا بحدة$roadSuffix"
            "right" -> "انعطف يمينًا$roadSuffix"
            "slight right" -> "مل يمينًا قليلًا$roadSuffix"
            "sharp left" -> "انعطف يسارًا بحدة$roadSuffix"
            "left" -> "انعطف يسارًا$roadSuffix"
            "slight left" -> "مل يسارًا قليلًا$roadSuffix"
            else -> if (streetName.isNotBlank()) "تابع السير في $streetName" else "تابع السير للأمام"
        }
    }
}

internal fun mergeAdjacentSegments(segments: List<RouteSegment>): List<RouteSegment> {
    if (segments.isEmpty()) return emptyList()
    val merged = mutableListOf<RouteSegment>()
    segments.forEach { seg ->
        if (seg.points.size < 2) return@forEach
        val prev = merged.lastOrNull()
        if (prev != null && prev.trafficLevel == seg.trafficLevel) {
            val combined = prev.points.toMutableList()
            val tail = prev.points.last()
            val firstNew = seg.points.first()
            if (haversineMeters(tail, firstNew) < 1.5) {
                combined.addAll(seg.points.drop(1))
            } else {
                combined.addAll(seg.points)
            }
            merged[merged.lastIndex] = prev.copy(points = combined)
        } else {
            merged.add(seg)
        }
    }
    return merged
}

private fun labelRankedRoutes(raw: List<RouteOption>): List<RouteOption> {
    if (raw.isEmpty()) return emptyList()
    val sorted = raw.sortedWith(
        compareBy<RouteOption> { it.effectiveDurationSeconds }
            .thenBy { it.congestedDistanceMeters }
            .thenBy { it.distanceMeters }
    ).take(3)

    val shortestIdx = sorted.indices.minByOrNull { sorted[it].distanceMeters } ?: 0
    val slowestSec = sorted.maxOf { it.effectiveDurationSeconds }

    return sorted.mapIndexed { idx, opt ->
        val savedMin = ((slowestSec - opt.effectiveDurationSeconds) / 60.0).roundToInt().coerceAtLeast(0)
        val hasCongestedAlt = sorted.anyIndexed { otherIdx, other ->
            otherIdx != idx && (
                other.congestedDistanceMeters > opt.congestedDistanceMeters + 120.0 ||
                    other.effectiveDurationSeconds > opt.effectiveDurationSeconds + 60.0
                )
        }
        val label = when {
            idx == 0 && sorted.size > 1 -> "الأسرع"
            idx == 0 -> "المسار الأفضل"
            idx == shortestIdx -> "الأقصر"
            else -> "بديل"
        }
        opt.copy(
            label = label,
            isSmartAvoidance = idx == 0 && sorted.size > 1 && hasCongestedAlt,
            minutesSavedVsSlowest = if (idx == 0) savedMin else 0
        )
    }
}

private inline fun <T> List<T>.anyIndexed(predicate: (Int, T) -> Boolean): Boolean {
    for (i in indices) {
        if (predicate(i, this[i])) return true
    }
    return false
}

internal fun fetchAlternativeRoadRoutes(
    originLat: Double,
    originLng: Double,
    destLat: Double,
    destLng: Double,
    googleMapsApiKey: String,
    mapboxToken: String,
    forceRefresh: Boolean = false
): List<RouteOption> {
    val cacheKey = "${"%.4f".format(originLat)},${"%.4f".format(originLng)}->${"%.4f".format(destLat)},${"%.4f".format(destLng)}"
    val now = SystemClock.elapsedRealtime()
    if (!forceRefresh) {
        routeCache[cacheKey]?.let { cached ->
            if (now - cached.fetchedAtElapsedMs <= ROUTE_CACHE_TTL_MS) {
                return cached.routes
            }
        }
    }

    // 1) Google Directions API with real-time traffic, detailed step polylines & Arabic maneuvers
    if (googleMapsApiKey.isNotBlank() && googleMapsApiKey != "MY_MAPS_API_KEY") {
        val googleRoutes = runCatching {
            val url = URL(
                "https://maps.googleapis.com/maps/api/directions/json" +
                    "?origin=$originLat,$originLng" +
                    "&destination=$destLat,$destLng" +
                    "&mode=driving&alternatives=true&departure_time=now" +
                    "&traffic_model=best_guess&language=ar&key=$googleMapsApiKey"
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6500
                readTimeout = 6500
            }
            try {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                if (json.optString("status") != "OK") return@runCatching emptyList()
                val arr = json.optJSONArray("routes") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val r = arr.getJSONObject(i)
                        val leg = r.optJSONArray("legs")?.optJSONObject(0)
                        val dist = leg?.optJSONObject("distance")?.optDouble("value") ?: 0.0
                        val dur = leg?.optJSONObject("duration")?.optDouble("value") ?: 0.0
                        val trafficDur = leg?.optJSONObject("duration_in_traffic")?.optDouble("value")
                        val ratio = if (trafficDur != null && dur > 0.0) trafficDur / dur else 1.0

                        val stepPolylines = mutableListOf<LatLng>()
                        val rawSegments = mutableListOf<RouteSegment>()
                        val waypoints = mutableListOf<RouteWaypoint>()
                        var congestedMeters = 0.0

                        val steps = leg?.optJSONArray("steps")
                        if (steps != null) {
                            for (s in 0 until steps.length()) {
                                val step = steps.getJSONObject(s)
                                val stepEncoded = step.optJSONObject("polyline")?.optString("points").orEmpty()
                                val stepPts = if (stepEncoded.isNotBlank()) decodePolyline(stepEncoded, 1e-5) else emptyList()
                                val stepDist = step.optJSONObject("distance")?.optDouble("value") ?: 0.0
                                val stepDur = step.optJSONObject("duration")?.optDouble("value") ?: 0.0
                                val trafficLevel = classifyStepTraffic(stepDist, stepDur, ratio)

                                if (stepPts.size >= 2) {
                                    if (stepPolylines.isEmpty()) {
                                        stepPolylines.addAll(stepPts)
                                    } else {
                                        val last = stepPolylines.last()
                                        if (haversineMeters(last, stepPts.first()) < 1.5) {
                                            stepPolylines.addAll(stepPts.drop(1))
                                        } else {
                                            stepPolylines.addAll(stepPts)
                                        }
                                    }
                                    rawSegments.add(RouteSegment(stepPts, trafficLevel))
                                    if (trafficLevel != TrafficLevel.SMOOTH) {
                                        congestedMeters += stepDist
                                    }
                                }

                                val startLoc = step.optJSONObject("start_location")
                                val instruction = stripHtmlTags(step.optString("html_instructions"))
                                val maneuver = step.optString("maneuver")
                                if (startLoc != null && instruction.isNotBlank() && s > 0) {
                                    waypoints.add(
                                        RouteWaypoint(
                                            position = LatLng(startLoc.optDouble("lat"), startLoc.optDouble("lng")),
                                            instruction = instruction,
                                            distanceMeters = stepDist,
                                            maneuver = maneuver,
                                            isMajor = isMajorManeuver(maneuver) || s == 1
                                        )
                                    )
                                }
                            }
                        }

                        val finalPts = if (stepPolylines.size >= 2) {
                            stepPolylines
                        } else {
                            val overview = r.optJSONObject("overview_polyline")?.optString("points").orEmpty()
                            if (overview.isNotBlank()) decodePolyline(overview, 1e-5) else emptyList()
                        }

                        if (finalPts.size >= 2) {
                            add(
                                RouteOption(
                                    points = finalPts,
                                    segments = mergeAdjacentSegments(rawSegments),
                                    waypoints = waypoints,
                                    distanceMeters = dist,
                                    durationSeconds = dur,
                                    trafficDurationSeconds = trafficDur,
                                    summary = r.optString("summary"),
                                    congestedDistanceMeters = congestedMeters,
                                    source = "Google"
                                )
                            )
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse { emptyList() }
        if (googleRoutes.isNotEmpty()) {
            val ranked = labelRankedRoutes(googleRoutes)
            routeCache[cacheKey] = CachedRoutes(now, ranked)
            return ranked
        }
    }

    // 2) Free OSRM routing with alternatives & step-by-step maneuvers
    val osrmRoutes = runCatching {
        val osrmUrl = URL(
            "https://router.project-osrm.org/route/v1/driving/" +
                "$originLng,$originLat;$destLng,$destLat" +
                "?overview=full&geometries=polyline&alternatives=true&steps=true"
        )
        val conn = (osrmUrl.openConnection() as HttpURLConnection).apply {
            connectTimeout = 6500
            readTimeout = 6500
            setRequestProperty("User-Agent", "FayoumiTransport-Android/1.2")
        }
        try {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val routes = json.optJSONArray("routes") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until routes.length()) {
                    val r = routes.getJSONObject(i)
                    val overview = r.optString("geometry")
                    val overviewPts = if (overview.isNotBlank()) decodePolyline(overview, 1e-5) else emptyList()
                    val routeDist = r.optDouble("distance")
                    val routeDur = r.optDouble("duration")

                    val rawSegments = mutableListOf<RouteSegment>()
                    val waypoints = mutableListOf<RouteWaypoint>()
                    val stepPtsCombined = mutableListOf<LatLng>()
                    var congestedMeters = 0.0

                    val leg = r.optJSONArray("legs")?.optJSONObject(0)
                    val steps = leg?.optJSONArray("steps")
                    if (steps != null) {
                        for (s in 0 until steps.length()) {
                            val step = steps.getJSONObject(s)
                            val stepEncoded = step.optString("geometry")
                            val stepPts = if (stepEncoded.isNotBlank()) decodePolyline(stepEncoded, 1e-5) else emptyList()
                            val stepDist = step.optDouble("distance")
                            val stepDur = step.optDouble("duration")
                            val trafficLevel = classifyStepTraffic(stepDist, stepDur)

                            if (stepPts.size >= 2) {
                                if (stepPtsCombined.isEmpty()) {
                                    stepPtsCombined.addAll(stepPts)
                                } else {
                                    val last = stepPtsCombined.last()
                                    if (haversineMeters(last, stepPts.first()) < 1.5) {
                                        stepPtsCombined.addAll(stepPts.drop(1))
                                    } else {
                                        stepPtsCombined.addAll(stepPts)
                                    }
                                }
                                rawSegments.add(RouteSegment(stepPts, trafficLevel))
                                if (trafficLevel != TrafficLevel.SMOOTH) {
                                    congestedMeters += stepDist
                                }
                            }

                            val maneuverObj = step.optJSONObject("maneuver")
                            val type = maneuverObj?.optString("type").orEmpty()
                            val modifier = maneuverObj?.optString("modifier").orEmpty()
                            val streetName = step.optString("name").trim()
                            val locArr = maneuverObj?.optJSONArray("location")
                            if (locArr != null && locArr.length() >= 2 && s > 0 && type != "arrive") {
                                val pos = LatLng(locArr.optDouble(1), locArr.optDouble(0))
                                val instruction = buildOsrmArabicInstruction(type, modifier, streetName)
                                waypoints.add(
                                    RouteWaypoint(
                                        position = pos,
                                        instruction = instruction,
                                        distanceMeters = stepDist,
                                        maneuver = "$type $modifier".trim(),
                                        streetName = streetName,
                                        isMajor = isMajorManeuver("$type $modifier") || s == 1
                                    )
                                )
                            }
                        }
                    }

                    val finalPts = if (stepPtsCombined.size >= 2) stepPtsCombined else overviewPts
                    if (finalPts.size >= 2) {
                        add(
                            RouteOption(
                                points = finalPts,
                                segments = mergeAdjacentSegments(rawSegments),
                                waypoints = waypoints,
                                distanceMeters = routeDist,
                                durationSeconds = routeDur,
                                summary = leg?.optString("summary").orEmpty(),
                                congestedDistanceMeters = congestedMeters,
                                source = "OSRM"
                            )
                        )
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }.getOrElse { emptyList() }

    if (osrmRoutes.isNotEmpty()) {
        val ranked = labelRankedRoutes(osrmRoutes)
        routeCache[cacheKey] = CachedRoutes(now, ranked)
        return ranked
    }

    // 3) Final fallback: Mapbox Directions if token configured
    if (mapboxToken.isBlank()) return emptyList()
    return runCatching {
        val url = URL(
            "https://api.mapbox.com/directions/v5/mapbox/driving/" +
                "$originLng,$originLat;$destLng,$destLat" +
                "?geometries=polyline6&overview=full&alternatives=true&steps=true&access_token=$mapboxToken"
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
        }
        try {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val routes = json.optJSONArray("routes") ?: return@runCatching emptyList()
            val list = buildList {
                for (i in 0 until routes.length()) {
                    val r = routes.getJSONObject(i)
                    val pts = decodePolyline(r.optString("geometry"), 1e-6)
                    if (pts.size >= 2) {
                        add(
                            RouteOption(
                                points = pts,
                                distanceMeters = r.optDouble("distance"),
                                durationSeconds = r.optDouble("duration"),
                                source = "Mapbox"
                            )
                        )
                    }
                }
            }
            val ranked = labelRankedRoutes(list)
            if (ranked.isNotEmpty()) routeCache[cacheKey] = CachedRoutes(now, ranked)
            ranked
        } finally {
            conn.disconnect()
        }
    }.getOrElse { emptyList() }
}

internal fun decodePolyline(encoded: String, coordinateScale: Double = 1e-5): List<LatLng> {
    val points = mutableListOf<LatLng>()
    var index = 0
    var lat = 0L
    var lng = 0L
    val len = encoded.length

    while (index < len) {
        var b: Int
        var shift = 0
        var result = 0L
        do {
            if (index >= len) return points
            b = encoded[index].code - 63
            index++
            result = result or ((b and 0x1F).toLong() shl shift)
            shift += 5
        } while (b >= 0x20)
        val dLat = if ((result and 1L) != 0L) (result shr 1).inv() else (result shr 1)
        lat += dLat

        shift = 0
        result = 0L
        do {
            if (index >= len) return points
            b = encoded[index].code - 63
            index++
            result = result or ((b and 0x1F).toLong() shl shift)
            shift += 5
        } while (b >= 0x20)
        val dLng = if ((result and 1L) != 0L) (result shr 1).inv() else (result shr 1)
        lng += dLng

        points.add(LatLng(lat * coordinateScale, lng * coordinateScale))
    }
    return points
}

internal fun createDotPinBitmap(hexColor: String, sizePx: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val r = sizePx / 2f

    paint.color = AndroidColor.WHITE
    canvas.drawCircle(r, r, r - 1f, paint)

    paint.color = AndroidColor.parseColor(hexColor)
    canvas.drawCircle(r, r, r * 0.68f, paint)
    return bitmap
}

/**
 * Small white directional chevron facing North (0°), placed along the active polyline
 * so drivers can instantly verify route travel direction.
 */
internal fun createRouteChevronBitmap(): Bitmap {
    val size = 38
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    val path = Path().apply {
        moveTo(10f, 24f)
        lineTo(19f, 12f)
        lineTo(28f, 24f)
    }

    paint.color = AndroidColor.argb(110, 11, 27, 77)
    paint.strokeWidth = 7f
    canvas.drawPath(path, paint)

    paint.color = AndroidColor.WHITE
    paint.strokeWidth = 4.2f
    canvas.drawPath(path, paint)

    return bitmap
}

/**
 * Compact junction/turn reference marker placed on key route waypoints.
 */
internal fun createWaypointPinBitmap(): Bitmap {
    val size = 30
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val c = size / 2f

    paint.color = AndroidColor.argb(70, 11, 27, 77)
    canvas.drawCircle(c, c + 1f, 11f, paint)

    paint.color = AndroidColor.WHITE
    canvas.drawCircle(c, c, 10f, paint)

    paint.color = AndroidColor.parseColor("#0B1B4D")
    canvas.drawCircle(c, c, 6f, paint)

    paint.color = AndroidColor.WHITE
    canvas.drawCircle(c, c, 2.3f, paint)
    return bitmap
}

/**
 * Clean top-down car bitmap facing North (0°).
 * Rotated smoothly via Google Maps Marker rotation + flat=true.
 */
internal fun createTopDownCarBitmap(): Bitmap {
    val width = 76
    val height = 128
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    paint.color = AndroidColor.argb(55, 11, 27, 77)
    canvas.drawRoundRect(RectF(13f, 16f, 67f, 120f), 22f, 22f, paint)

    paint.color = AndroidColor.WHITE
    canvas.drawRoundRect(RectF(10f, 10f, 66f, 118f), 20f, 20f, paint)

    paint.color = AndroidColor.parseColor("#2563FF")
    canvas.drawRoundRect(RectF(14f, 14f, 62f, 114f), 17f, 17f, paint)

    paint.color = AndroidColor.parseColor("#1E4FD8")
    canvas.drawRoundRect(RectF(6f, 38f, 14f, 50f), 4f, 4f, paint)
    canvas.drawRoundRect(RectF(62f, 38f, 70f, 50f), 4f, 4f, paint)

    paint.color = AndroidColor.parseColor("#0B1B4D")
    canvas.drawRoundRect(RectF(18f, 34f, 58f, 52f), 8f, 8f, paint)

    paint.color = AndroidColor.parseColor("#4D8BFF")
    canvas.drawRoundRect(RectF(19f, 54f, 57f, 84f), 10f, 10f, paint)

    paint.color = AndroidColor.parseColor("#0B1B4D")
    canvas.drawRoundRect(RectF(20f, 86f, 56f, 99f), 7f, 7f, paint)

    paint.color = AndroidColor.parseColor("#EAF1FF")
    canvas.drawRoundRect(RectF(18f, 14f, 29f, 20f), 3f, 3f, paint)
    canvas.drawRoundRect(RectF(47f, 14f, 58f, 20f), 3f, 3f, paint)

    paint.color = AndroidColor.parseColor("#EF4444")
    canvas.drawRoundRect(RectF(18f, 109f, 28f, 113f), 2f, 2f, paint)
    canvas.drawRoundRect(RectF(48f, 109f, 58f, 113f), 2f, 2f, paint)

    return bitmap
}

internal fun createUserAvatarBitmap(): Bitmap {
    val width = 128
    val height = 148
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    val cx = width / 2f
    val cy = 54f

    paint.color = AndroidColor.argb(48, 37, 99, 255)
    canvas.drawCircle(cx, cy, 44f, paint)

    paint.color = AndroidColor.WHITE
    canvas.drawCircle(cx, cy, 32f, paint)

    paint.color = AndroidColor.parseColor("#2563FF")
    canvas.drawCircle(cx, cy, 27f, paint)

    paint.color = AndroidColor.WHITE
    canvas.drawCircle(cx, cy - 7f, 8.5f, paint)
    val shoulders = RectF(cx - 14f, cy + 3f, cx + 14f, cy + 20f)
    canvas.drawArc(shoulders, 180f, 180f, true, paint)

    val pillRect = RectF(cx - 32f, 96f, cx + 32f, 134f)
    paint.color = AndroidColor.parseColor("#0B1B4D")
    canvas.drawRoundRect(pillRect, 18f, 18f, paint)

    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 3f
    paint.color = AndroidColor.WHITE
    canvas.drawRoundRect(pillRect, 18f, 18f, paint)

    paint.style = Paint.Style.FILL
    paint.color = AndroidColor.WHITE
    paint.textSize = 23f
    paint.textAlign = Paint.Align.CENTER
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    canvas.drawText("أنا", cx, 123f, paint)

    return bitmap
}

internal fun load3DCarBitmap(context: Context): Bitmap {
    val size = 140
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    val cx = size / 2f
    val cy = size / 2f

    // Soft ambient drop shadow
    paint.color = AndroidColor.argb(85, 15, 23, 42)
    canvas.drawOval(RectF(cx - 36f, cy - 48f, cx + 36f, cy + 56f), paint)

    // 3D Wheels (4 tires)
    paint.color = AndroidColor.parseColor("#0F172A")
    // Front left tire
    canvas.drawRoundRect(RectF(cx - 46f, cy - 30f, cx - 30f, cy - 10f), 5f, 5f, paint)
    // Front right tire
    canvas.drawRoundRect(RectF(cx + 30f, cy - 30f, cx + 46f, cy - 10f), 5f, 5f, paint)
    // Rear left tire
    canvas.drawRoundRect(RectF(cx - 46f, cy + 10f, cx - 30f, cy + 30f), 5f, 5f, paint)
    // Rear right tire
    canvas.drawRoundRect(RectF(cx + 30f, cy + 10f, cx + 46f, cy + 30f), 5f, 5f, paint)

    // Wheel rims / centers
    paint.color = AndroidColor.parseColor("#F1F5F9")
    canvas.drawCircle(cx - 38f, cy - 20f, 5.5f, paint)
    canvas.drawCircle(cx + 38f, cy - 20f, 5.5f, paint)
    canvas.drawCircle(cx - 38f, cy + 20f, 5.5f, paint)
    canvas.drawCircle(cx + 38f, cy + 20f, 5.5f, paint)

    // Main 3D Glossy Blue Body Chassis
    val bodyRect = RectF(cx - 30f, cy - 54f, cx + 30f, cy + 54f)
    paint.color = AndroidColor.parseColor("#1D4ED8") // Uber Blue
    canvas.drawRoundRect(bodyRect, 26f, 26f, paint)

    // Top hood & trunk gloss highlights
    paint.color = AndroidColor.parseColor("#3B82F6")
    canvas.drawRoundRect(RectF(cx - 26f, cy - 50f, cx + 26f, cy + 50f), 20f, 20f, paint)

    // Cabin / Roof structure
    val cabinRect = RectF(cx - 26f, cy - 24f, cx + 26f, cy + 26f)
    paint.color = AndroidColor.parseColor("#1E40AF")
    canvas.drawRoundRect(cabinRect, 16f, 16f, paint)

    // Front windshield (dark tinted glass)
    paint.color = AndroidColor.parseColor("#0F172A")
    canvas.drawRoundRect(RectF(cx - 23f, cy - 26f, cx + 23f, cy - 10f), 9f, 9f, paint)

    // Rear windshield
    canvas.drawRoundRect(RectF(cx - 23f, cy + 12f, cx + 23f, cy + 24f), 7f, 7f, paint)

    // Side windows (left & right)
    canvas.drawRect(RectF(cx - 28f, cy - 13f, cx - 24f, cy + 13f), paint)
    canvas.drawRect(RectF(cx + 24f, cy - 13f, cx + 28f, cy + 13f), paint)

    // Side mirrors
    paint.color = AndroidColor.parseColor("#0F172A")
    canvas.drawCircle(cx - 31f, cy - 12f, 4.5f, paint)
    canvas.drawCircle(cx + 31f, cy - 12f, 4.5f, paint)

    // Front LED light strip (Bright White)
    paint.color = AndroidColor.parseColor("#FFFFFF")
    canvas.drawRoundRect(RectF(cx - 24f, cy - 55f, cx + 24f, cy - 50f), 3.5f, 3.5f, paint)

    // Rear LED light strip (Bright Red/Orange)
    paint.color = AndroidColor.parseColor("#EF4444")
    canvas.drawRoundRect(RectF(cx - 24f, cy + 50f, cx + 24f, cy + 55f), 3.5f, 3.5f, paint)

    return bitmap
}


package com.example.data.location

import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.example.BuildConfig
import com.example.data.model.DreamlandCatalog
import com.example.data.model.DreamlandLocation
import com.example.data.model.DreamlandZoneTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Google Maps–backed place search and reverse geocoding service for Dreamland & 6th of October.
 * Uses Google Geocoding REST API when a usable key is present, automatically falls back to
 * Android's built-in Google Play Services Geocoder, and enriches Dreamland sector/unit queries
 * (e.g., "NC 5B", "ND 4", "فيلا 12") so residents always get precise, selectable pins.
 */
object GoogleMapsSearchService {

    private fun resolveMapsApiKey(context: Context): String? {
        val metaKey = runCatching {
            val info = context.packageManager.getApplicationInfo(
                context.packageName,
                PackageManager.GET_META_DATA
            )
            info.metaData?.getString("com.google.android.geo.API_KEY")
        }.getOrNull()
        return listOf(metaKey.orEmpty(), BuildConfig.MAPS_API_KEY, BuildConfig.MAPS3D_API_KEY)
            .firstOrNull { key ->
                key.isNotBlank() &&
                    key != "MY_MAPS_API_KEY" &&
                    key != "MY_MAPS3D_API_KEY" &&
                    !key.startsWith("your_")
            }
    }

    suspend fun searchPlaces(
        context: Context,
        rawQuery: String
    ): List<DreamlandLocation> = withContext(Dispatchers.IO) {
        val trimmed = rawQuery.trim()
        if (trimmed.length < 2) return@withContext emptyList()

        val results = mutableListOf<DreamlandLocation>()
        val seenKeys = mutableSetOf<String>()

        fun addUnique(loc: DreamlandLocation) {
            val key = "${loc.name.lowercase(Locale.ROOT)}_${"%.4f".format(Locale.US, loc.latitude)}_${"%.4f".format(Locale.US, loc.longitude)}"
            if (seenKeys.add(key)) results.add(loc)
        }

        // 1. Google Places Text Search + Geocoding REST API biased dynamically to active operational zone
        val apiKey = resolveMapsApiKey(context)
        val biasedQuery = if (trimmed.contains("دريم", ignoreCase = true) ||
            trimmed.contains("dream", ignoreCase = true) ||
            trimmed.contains("أكتوبر", ignoreCase = true) ||
            trimmed.contains("october", ignoreCase = true)
        ) {
            trimmed
        } else {
            "$trimmed, دريم لاند, 6 أكتوبر, الجيزة"
        }

        if (apiKey != null) {
            queryGooglePlacesTextSearch(biasedQuery, apiKey).forEach(::addUnique)
            if (results.size < 4) {
                queryGoogleGeocodingApi(biasedQuery, apiKey).forEach(::addUnique)
            }
        }

        // 2. Android Google Play Services Geocoder fallback (works with restricted keys too)
        if (results.size < 4 && Geocoder.isPresent()) {
            queryAndroidGeocoder(context, biasedQuery, maxResults = 6).forEach(::addUnique)
            if (results.size < 3 && biasedQuery != trimmed) {
                queryAndroidGeocoder(context, "$trimmed, مصر", maxResults = 4).forEach(::addUnique)
            }
        }

        // 3. Smart Dreamland sector/building/villa match (e.g., "NC 5B") as guaranteed fallback if Google didn't return an exact unit pin
        val hasExactGoogleUnit = results.any { it.name.contains(trimmed, ignoreCase = true) || it.area.contains(trimmed, ignoreCase = true) }
        if (!hasExactGoogleUnit) {
            buildDreamlandUnitMatch(trimmed)?.let { unit ->
                if (results.none { it.id == unit.id }) results.add(0, unit)
            }
        }

        results.sortedWith(
            compareByDescending<DreamlandLocation> { it.isInsideDreamland }
                .thenBy {
                    GeographicService.haversineKm(
                        DreamlandCatalog.DREAMLAND_CENTER_LAT,
                        DreamlandCatalog.DREAMLAND_CENTER_LNG,
                        it.latitude,
                        it.longitude
                    )
                }
        ).take(8)
    }

    suspend fun reverseGeocode(
        context: Context,
        lat: Double,
        lng: Double
    ): DreamlandLocation = withContext(Dispatchers.IO) {
        val insideCorridor = DreamlandCatalog.isInsideDreamlandCorridor(lat, lng)
        val nearestEntry = DreamlandCatalog.places.minByOrNull {
            DreamlandCatalog.haversineKm(lat, lng, it.latitude, it.longitude)
        }
        val nearestDistanceKm = nearestEntry?.let {
            DreamlandCatalog.haversineKm(lat, lng, it.latitude, it.longitude)
        } ?: Double.MAX_VALUE
        val matchedZone = nearestEntry?.takeIf { nearestDistanceKm <= 1.2 }

        // 1. Try Google Geocoding REST API
        val apiKey = resolveMapsApiKey(context)
        val googleLabel = if (apiKey != null) {
            reverseGeocodeGoogleApi(lat, lng, apiKey)
        } else {
            null
        }

        // 2. Try Android built-in Google Maps Geocoder
        val finalLabel = googleLabel ?: if (Geocoder.isPresent()) {
            reverseGeocodeAndroid(context, lat, lng)
        } else {
            null
        }

        val displayName = when {
            finalLabel != null && !finalLabel.first.isNullOrBlank() -> finalLabel.first!!
            insideCorridor && matchedZone != null -> "موقعي الحالي (قرب ${matchedZone.name})"
            insideCorridor -> "موقعي الحالي (داخل دريم لاند)"
            else -> "موقعي الحالي (GPS)"
        }
        val displayArea = when {
            finalLabel != null && !finalLabel.second.isNullOrBlank() -> finalLabel.second!!
            insideCorridor && matchedZone != null -> matchedZone.area
            insideCorridor -> "تحديد دقيق داخل نطاق دريم لاند"
            else -> "تم التحديد عبر خرائط Google"
        }

        DreamlandLocation(
            id = if (insideCorridor && matchedZone != null) matchedZone.id else "gps_current",
            name = displayName,
            area = displayArea,
            latitude = lat,
            longitude = lng,
            zoneTier = matchedZone?.zoneTier ?: DreamlandZoneTier.INTERNAL_REGULAR,
            isInsideDreamland = matchedZone?.isInsideDreamland ?: insideCorridor
        )
    }

    private fun buildDreamlandUnitMatch(query: String): DreamlandLocation? {
        val lower = query.lowercase(Locale.ROOT)
        val zone = when {
            Regex("\\bnc\\b|ان سي|إن سي").containsMatchIn(lower) -> DreamlandCatalog.places.firstOrNull { it.id == "zone_nc" }
            Regex("\\bnd\\b|ان دي|إن دي").containsMatchIn(lower) -> DreamlandCatalog.places.firstOrNull { it.id == "zone_nd" }
            Regex("\\bh\\s*\\d|\\bقطاع\\s*h\\b|\\bh\\b").containsMatchIn(lower) && query.length >= 2 -> DreamlandCatalog.places.firstOrNull { it.id == "zone_h" }
            Regex("زيرو|zero").containsMatchIn(lower) -> DreamlandCatalog.places.firstOrNull { it.id == "zone_zero" }
            Regex("فلاور\\s*3|فلاور\\s*4|flower\\s*3|flower\\s*4").containsMatchIn(lower) -> DreamlandCatalog.places.firstOrNull { it.id == "flower_3" }
            Regex("فلاور\\s*2|flower\\s*2").containsMatchIn(lower) -> DreamlandCatalog.places.firstOrNull { it.id == "flower_2" }
            Regex("فيلا|villa|عمارة|عماره|شقة|شقه|apartment|apt").containsMatchIn(lower) ->
                DreamlandCatalog.places.firstOrNull { it.id == "golf_villas" }
            else -> null
        } ?: return null

        // Only synthesize a custom building/unit entry if the query has extra detail (number/letter like "NC 5B" or "فيلا 12")
        val hasUnitDetail = query.any(Char::isDigit) || lower.contains("فيلا") || lower.contains("عمارة") || lower.contains("شقة") || lower.contains("villa") || lower.contains("apt")
        if (!hasUnitDetail) return null

        return DreamlandLocation(
            id = "dl_unit_${query.replace(Regex("[^a-zA-Z0-9\u0600-\u06FF]+"), "_").take(28)}",
            name = query.uppercase(Locale.ROOT).takeIf { Regex("^[a-zA-Z0-9\\s-]+$").matches(query) } ?: query,
            area = "${zone.name} • تحديد مخصص داخل دريم لاند",
            latitude = zone.latitude,
            longitude = zone.longitude,
            zoneTier = zone.zoneTier,
            isInsideDreamland = true
        )
    }

    private fun activeSearchCenterAndRadius(): Triple<Double, Double, Int> {
        val pts = GeographicService.getActiveConfig().points
        if (pts.isEmpty()) {
            return Triple(DreamlandCatalog.DREAMLAND_CENTER_LAT, DreamlandCatalog.DREAMLAND_CENTER_LNG, 8000)
        }
        val minLat = pts.minOf { it.latitude }
        val maxLat = pts.maxOf { it.latitude }
        val minLng = pts.minOf { it.longitude }
        val maxLng = pts.maxOf { it.longitude }
        val cLat = (minLat + maxLat) / 2.0
        val cLng = (minLng + maxLng) / 2.0
        val radiusMeters = (GeographicService.haversineKm(cLat, cLng, maxLat, maxLng) * 1000.0)
            .toInt()
            .coerceIn(3000, 25000)
        return Triple(cLat, cLng, radiusMeters)
    }

    private fun queryGooglePlacesTextSearch(query: String, apiKey: String): List<DreamlandLocation> {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val (cLat, cLng, radiusMeters) = activeSearchCenterAndRadius()
            val urlStr = "https://maps.googleapis.com/maps/api/place/textsearch/json" +
                "?query=$encoded&location=$cLat,$cLng&radius=$radiusMeters&region=eg&language=ar&key=$apiKey"
            val jsonStr = httpGetText(urlStr) ?: return@runCatching emptyList()
            val root = JSONObject(jsonStr)
            if (root.optString("status") != "OK") return@runCatching emptyList()
            val arr = root.optJSONArray("results") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until minOf(arr.length(), 6)) {
                    val item = arr.getJSONObject(i)
                    val location = item.optJSONObject("geometry")?.optJSONObject("location") ?: continue
                    val lat = location.optDouble("lat")
                    val lng = location.optDouble("lng")
                    if (!lat.isFinite() || !lng.isFinite()) continue
                    val name = item.optString("name").ifBlank { query }
                    val formatted = item.optString("formatted_address").ifBlank { "نتائج خرائط Google" }
                    val inside = GeographicService.isInsideOperationalZone(lat, lng)
                    add(
                        DreamlandLocation(
                            id = "gp_${item.optString("place_id", i.toString())}",
                            name = name,
                            area = formatted,
                            latitude = lat,
                            longitude = lng,
                            zoneTier = if (inside) DreamlandZoneTier.INTERNAL_REGULAR else DreamlandZoneTier.EXTERNAL_MALL_OF_EGYPT,
                            isInsideDreamland = inside
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun queryGoogleGeocodingApi(query: String, apiKey: String): List<DreamlandLocation> {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val pts = GeographicService.getActiveConfig().points
            val minLat = pts.minOfOrNull { it.latitude } ?: DreamlandCatalog.CORRIDOR_MIN_LAT
            val maxLat = pts.maxOfOrNull { it.latitude } ?: DreamlandCatalog.CORRIDOR_MAX_LAT
            val minLng = pts.minOfOrNull { it.longitude } ?: DreamlandCatalog.CORRIDOR_MIN_LNG
            val maxLng = pts.maxOfOrNull { it.longitude } ?: DreamlandCatalog.CORRIDOR_MAX_LNG
            val bounds = URLEncoder.encode("$minLat,$minLng|$maxLat,$maxLng", "UTF-8")
            val urlStr = "https://maps.googleapis.com/maps/api/geocode/json" +
                "?address=$encoded&bounds=$bounds&components=country:EG&language=ar&key=$apiKey"
            val jsonStr = httpGetText(urlStr) ?: return@runCatching emptyList()
            val root = JSONObject(jsonStr)
            if (root.optString("status") != "OK") return@runCatching emptyList()
            val arr = root.optJSONArray("results") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until minOf(arr.length(), 6)) {
                    val item = arr.getJSONObject(i)
                    val location = item.optJSONObject("geometry")?.optJSONObject("location") ?: continue
                    val lat = location.optDouble("lat")
                    val lng = location.optDouble("lng")
                    if (!lat.isFinite() || !lng.isFinite()) continue
                    val formatted = item.optString("formatted_address")
                    val components = item.optJSONArray("address_components")
                    val shortTitle = buildList {
                        if (components != null) {
                            for (c in 0 until minOf(components.length(), 2)) {
                                val comp = components.getJSONObject(c)
                                val name = comp.optString("long_name")
                                if (name.isNotBlank()) add(name)
                            }
                        }
                    }.joinToString(" - ").ifBlank {
                        formatted.substringBefore(",").substringBefore("،").ifBlank { query }
                    }
                    val inside = GeographicService.isInsideOperationalZone(lat, lng)
                    add(
                        DreamlandLocation(
                            id = "gm_${item.optString("place_id", i.toString())}",
                            name = shortTitle,
                            area = formatted.ifBlank { "نتائج خرائط Google" },
                            latitude = lat,
                            longitude = lng,
                            zoneTier = if (inside) DreamlandZoneTier.INTERNAL_REGULAR else DreamlandZoneTier.EXTERNAL_MALL_OF_EGYPT,
                            isInsideDreamland = inside
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun reverseGeocodeGoogleApi(lat: Double, lng: Double, apiKey: String): Pair<String?, String?>? {
        return runCatching {
            val urlStr = "https://maps.googleapis.com/maps/api/geocode/json" +
                "?latlng=$lat,$lng&language=ar&key=$apiKey"
            val jsonStr = httpGetText(urlStr) ?: return@runCatching null
            val root = JSONObject(jsonStr)
            if (root.optString("status") != "OK") return@runCatching null
            val arr = root.optJSONArray("results") ?: return@runCatching null
            if (arr.length() == 0) return@runCatching null
            val first = arr.getJSONObject(0)
            val formatted = first.optString("formatted_address")
            val components = first.optJSONArray("address_components")
            val parts = mutableListOf<String>()
            if (components != null) {
                for (i in 0 until components.length()) {
                    val comp = components.getJSONObject(i)
                    val types = comp.optJSONArray("types") ?: continue
                    val typeList = (0 until types.length()).map { types.optString(it) }
                    if (typeList.any { it in setOf("premise", "subpremise", "street_number", "route", "neighborhood", "sublocality", "sublocality_level_1") }) {
                        val name = comp.optString("long_name")
                        if (name.isNotBlank() && name !in parts) parts.add(name)
                    }
                }
            }
            val title = parts.take(2).joinToString(" • ").ifBlank {
                formatted.substringBefore(",").substringBefore("،").takeIf { it.isNotBlank() }
            }
            val area = formatted.takeIf { it.isNotBlank() }
            title to area
        }.getOrNull()
    }

    private suspend fun queryAndroidGeocoder(
        context: Context,
        query: String,
        maxResults: Int
    ): List<DreamlandLocation> {
        val geocoder = Geocoder(context, Locale.forLanguageTag("ar-EG"))
        val addresses = getFromLocationNameCompat(geocoder, query, maxResults)
        return addresses.mapIndexedNotNull { index, addr ->
            val lat = addr.latitude
            val lng = addr.longitude
            if (!lat.isFinite() || !lng.isFinite()) return@mapIndexedNotNull null
            val inside = DreamlandCatalog.isInsideDreamlandCorridor(lat, lng)
            val title = formatAddressTitle(addr) ?: query
            val subtitle = formatAddressSubtitle(addr) ?: "خرائط Google"
            DreamlandLocation(
                id = "gc_${index}_${"%.4f".format(Locale.US, lat)}_${"%.4f".format(Locale.US, lng)}",
                name = title,
                area = subtitle,
                latitude = lat,
                longitude = lng,
                zoneTier = if (inside) DreamlandZoneTier.INTERNAL_REGULAR else DreamlandZoneTier.EXTERNAL_MALL_OF_EGYPT,
                isInsideDreamland = inside
            )
        }
    }

    private suspend fun reverseGeocodeAndroid(
        context: Context,
        lat: Double,
        lng: Double
    ): Pair<String?, String?>? {
        val geocoder = Geocoder(context, Locale.forLanguageTag("ar-EG"))
        val addr = getFromLocationCompat(geocoder, lat, lng, 1).firstOrNull() ?: return null
        return formatAddressTitle(addr) to formatAddressSubtitle(addr)
    }

    private fun formatAddressTitle(addr: Address): String? {
        val pieces = listOfNotNull(
            addr.featureName?.takeIf { it.isNotBlank() && !it.matches(Regex("^\\d+\\.\\d+$")) },
            addr.thoroughfare?.takeIf { it.isNotBlank() && it != addr.featureName },
            addr.subLocality?.takeIf { it.isNotBlank() && it != addr.featureName && it != addr.thoroughfare }
        ).distinct()
        return pieces.take(2).joinToString(" • ").ifBlank {
            addr.getAddressLine(0)?.substringBefore(",")?.substringBefore("،")?.takeIf { it.isNotBlank() }
        }
    }

    private fun formatAddressSubtitle(addr: Address): String? {
        return addr.getAddressLine(0)?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(addr.subLocality, addr.locality, addr.adminArea)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString("، ")
                .takeIf { it.isNotBlank() }
    }

    private fun httpGetText(urlStr: String): String? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 5_000
            requestMethod = "GET"
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun getFromLocationNameCompat(
        geocoder: Geocoder,
        query: String,
        maxResults: Int
    ): List<Address> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    geocoder.getFromLocationName(query, maxResults) { addresses ->
                        if (cont.isActive) cont.resume(addresses)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(emptyList())
                }
            }
        } else {
            runCatching { geocoder.getFromLocationName(query, maxResults).orEmpty() }.getOrDefault(emptyList())
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun getFromLocationCompat(
        geocoder: Geocoder,
        lat: Double,
        lng: Double,
        maxResults: Int
    ): List<Address> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    geocoder.getFromLocation(lat, lng, maxResults) { addresses ->
                        if (cont.isActive) cont.resume(addresses)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(emptyList())
                }
            }
        } else {
            runCatching { geocoder.getFromLocation(lat, lng, maxResults).orEmpty() }.getOrDefault(emptyList())
        }
    }
}

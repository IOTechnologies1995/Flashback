package com.example.data.repository

import android.util.Log
import com.example.data.network.ArchiveNetworkClient
import com.example.model.ArchiveSource
import com.example.model.GeoLocation
import com.example.model.HistoricalPhoto
import com.example.model.LocationSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAG = "HistoricalArchiveRepo"

class HistoricalArchiveRepository {
    private val commonsApi = ArchiveNetworkClient.wikimediaCommonsApi
    private val wikiApi = ArchiveNetworkClient.wikipediaGeoApi
    private val locApi = ArchiveNetworkClient.libraryOfCongressApi
    private val nominatimApi = ArchiveNetworkClient.nominatimApi

    private val htmlTagRegex = Regex("<[^>]*>")
    private val yearRegex = Regex("\\b(18\\d{2}|19\\d{2}|20[0-2]\\d)\\b")

    suspend fun reverseGeocode(lat: Double, lon: Double, isLiveGps: Boolean): GeoLocation =
        withContext(Dispatchers.IO) {
            try {
                val raw = nominatimApi.reverseGeocode(lat, lon).string()
                val json = JSONObject(raw)
                val address = json.optJSONObject("address")
                val road = address?.optString("road").takeUnless { it.isNullOrBlank() }
                val neighbourhood = address?.optString("neighbourhood").takeUnless { it.isNullOrBlank() }
                    ?: address?.optString("suburb").takeUnless { it.isNullOrBlank() }
                    ?: address?.optString("quarter").takeUnless { it.isNullOrBlank() }
                val city = address?.optString("city").takeUnless { it.isNullOrBlank() }
                    ?: address?.optString("town").takeUnless { it.isNullOrBlank() }
                    ?: address?.optString("village").takeUnless { it.isNullOrBlank() }
                    ?: address?.optString("municipality").takeUnless { it.isNullOrBlank() }
                val state = address?.optString("state").takeUnless { it.isNullOrBlank() }
                val country = address?.optString("country").takeUnless { it.isNullOrBlank() }

                val primaryLabel = listOfNotNull(neighbourhood ?: road, city ?: state)
                    .distinct()
                    .joinToString(", ")
                    .ifBlank { json.optString("name").ifBlank { "%.4f, %.4f".format(lat, lon) } }

                GeoLocation(
                    latitude = lat,
                    longitude = lon,
                    placeName = primaryLabel,
                    streetOrDistrict = road ?: neighbourhood,
                    city = city,
                    region = state,
                    country = country,
                    isLiveGps = isLiveGps
                )
            } catch (e: Exception) {
                Log.w(TAG, "Reverse geocoding failed: ${e.message}")
                GeoLocation(
                    latitude = lat,
                    longitude = lon,
                    placeName = "%.4f°, %.4f°".format(lat, lon),
                    isLiveGps = isLiveGps
                )
            }
        }

    suspend fun searchLocations(query: String): List<LocationSearchResult> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            try {
                val raw = nominatimApi.searchPlaces(query.trim()).string()
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    val lat = obj.optString("lat").toDoubleOrNull() ?: return@mapNotNull null
                    val lon = obj.optString("lon").toDoubleOrNull() ?: return@mapNotNull null
                    val display = obj.optString("display_name")
                    val name = obj.optString("name").ifBlank { display.substringBefore(",") }
                    LocationSearchResult(
                        displayName = display,
                        shortTitle = name,
                        latitude = lat,
                        longitude = lon
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Location search failed", e)
                emptyList()
            }
        }

    suspend fun fetchHistoricalArchives(location: GeoLocation): List<HistoricalPhoto> =
        withContext(Dispatchers.IO) {
            val coord = "${location.latitude}|${location.longitude}"
            val placeQuery = listOfNotNull(location.streetOrDistrict, location.city)
                .distinct()
                .joinToString(" ")
                .ifBlank { location.placeName }

            coroutineScope {
                val commonsGeoDeferred = async {
                    fetchWikimediaGeo(coord, location.latitude, location.longitude, 1800)
                        .ifEmpty {
                            fetchWikimediaGeo(coord, location.latitude, location.longitude, 6000)
                        }
                }
                val wikiGeoDeferred = async {
                    fetchWikipediaGeo(coord, location.latitude, location.longitude, 2500)
                }
                val locDeferred = async {
                    if (placeQuery.isNotBlank() && !placeQuery.contains("°")) {
                        fetchLibraryOfCongress(placeQuery)
                    } else {
                        emptyList()
                    }
                }
                val commonsLocalArchiveDeferred = async {
                    val searchAnchor = location.city ?: location.streetOrDistrict
                    if (!searchAnchor.isNullOrBlank()) {
                        fetchWikimediaHistoricSearch(
                            "$searchAnchor historic OR vintage OR old",
                            location.latitude,
                            location.longitude
                        )
                    } else {
                        emptyList()
                    }
                }

                val combined = mutableListOf<HistoricalPhoto>()
                combined += commonsGeoDeferred.await()
                combined += wikiGeoDeferred.await()
                combined += locDeferred.await()

                // Add text-searched local Commons archives if geotagged set is thin
                if (combined.size < 10) {
                    combined += commonsLocalArchiveDeferred.await()
                }

                // Deduplicate by normalized URL / title and rank geotagged historical photos first
                combined
                    .distinctBy { it.thumbnailUrl }
                    .distinctBy { it.title.lowercase().take(40) }
                    .sortedWith(
                        compareBy<HistoricalPhoto>(
                            { it.bearingDegrees == null }, // Geotagged AR-ready photos first
                            { if (it.year != null && it.year < 1995) 0 else 1 }, // Historical eras prioritized
                            { it.distanceMeters ?: 100_000.0 },
                            { it.year ?: 2050 }
                        )
                    )
                    .take(28)
            }
        }

    private suspend fun fetchWikimediaGeo(
        coord: String,
        originLat: Double,
        originLon: Double,
        radiusMeters: Int
    ): List<HistoricalPhoto> {
        return try {
            val raw = commonsApi.geosearchImages(coord = coord, radiusMeters = radiusMeters).string()
            parseWikimediaResponse(raw, originLat, originLon)
        } catch (e: Exception) {
            Log.w(TAG, "Wikimedia Commons geosearch failed: ${e.message}")
            emptyList()
        }
    }

    private suspend fun fetchWikimediaHistoricSearch(
        query: String,
        originLat: Double,
        originLon: Double
    ): List<HistoricalPhoto> {
        return try {
            val raw = commonsApi.searchHistoricalImages(query = query).string()
            parseWikimediaResponse(raw, originLat, originLon)
        } catch (e: Exception) {
            Log.w(TAG, "Wikimedia Commons historic search failed: ${e.message}")
            emptyList()
        }
    }

    private fun parseWikimediaResponse(
        rawJson: String,
        originLat: Double,
        originLon: Double
    ): List<HistoricalPhoto> {
        val root = JSONObject(rawJson)
        val pages = root.optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
        val results = mutableListOf<HistoricalPhoto>()
        val keys = pages.keys()

        while (keys.hasNext()) {
            val key = keys.next()
            val page = pages.optJSONObject(key) ?: continue
            val rawTitle = page.optString("title")
                .removePrefix("File:")
                .substringBeforeLast(".")
                .replace("_", " ")
                .trim()

            val imageInfoArr = page.optJSONArray("imageinfo") ?: continue
            val info = imageInfoArr.optJSONObject(0) ?: continue
            val mime = info.optString("mime").lowercase()
            if (!mime.startsWith("image/") || mime.contains("svg") || mime.contains("gif")) {
                continue
            }

            val thumbUrl = info.optString("thumburl").ifBlank { info.optString("url") }
            val fullUrl = info.optString("url").ifBlank { thumbUrl }
            if (thumbUrl.isBlank()) continue

            val extMeta = info.optJSONObject("extmetadata")
            val rawDesc = extMeta?.optJSONObject("ImageDescription")?.optString("value").orEmpty()
            val cleanDesc = cleanHtml(rawDesc).ifBlank { rawTitle }

            val dateRaw = extMeta?.optJSONObject("DateTimeOriginal")?.optString("value")
                ?: extMeta?.optJSONObject("DateTime")?.optString("value")
                ?: info.optString("timestamp")
            val extractedYear = extractYear(dateRaw) ?: extractYear(rawTitle) ?: extractYear(cleanDesc)
            val dateLabel = extractedYear?.toString() ?: "Archival Record"

            val artist = cleanHtml(extMeta?.optJSONObject("Artist")?.optString("value").orEmpty())
                .takeIf { it.isNotBlank() }
            val license = cleanHtml(extMeta?.optJSONObject("LicenseShortName")?.optString("value").orEmpty())
                .takeIf { it.isNotBlank() }

            val coordsArr = page.optJSONArray("coordinates")
            val coordObj = coordsArr?.optJSONObject(0)
            val lat = coordObj?.optDouble("lat")?.takeIf { !it.isNaN() }
            val lon = coordObj?.optDouble("lon")?.takeIf { !it.isNaN() }

            val dist = if (lat != null && lon != null) haversineMeters(originLat, originLon, lat, lon) else null
            val bearing = if (lat != null && lon != null) initialBearing(originLat, originLon, lat, lon) else null

            results.add(
                HistoricalPhoto(
                    id = "wmc_$key",
                    title = rawTitle.ifBlank { "Archival Photograph" },
                    description = cleanDesc.take(450),
                    imageUrl = fullUrl,
                    thumbnailUrl = thumbUrl,
                    year = extractedYear,
                    dateLabel = dateLabel,
                    source = ArchiveSource.WIKIMEDIA_COMMONS,
                    sourcePageUrl = info.optString("descriptionurl").takeIf { it.isNotBlank() },
                    artistOrCredit = artist?.take(100),
                    license = license,
                    latitude = lat,
                    longitude = lon,
                    distanceMeters = dist,
                    bearingDegrees = bearing
                )
            )
        }
        return results
    }

    private suspend fun fetchWikipediaGeo(
        coord: String,
        originLat: Double,
        originLon: Double,
        radiusMeters: Int
    ): List<HistoricalPhoto> {
        return try {
            val raw = wikiApi.geosearchArticles(coord = coord, radiusMeters = radiusMeters).string()
            val root = JSONObject(raw)
            val pages = root.optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
            val results = mutableListOf<HistoricalPhoto>()
            val keys = pages.keys()

            while (keys.hasNext()) {
                val key = keys.next()
                val page = pages.optJSONObject(key) ?: continue
                val title = page.optString("title").trim()
                val thumbUrl = page.optJSONObject("thumbnail")?.optString("source").orEmpty()
                if (thumbUrl.isBlank() || thumbUrl.endsWith(".svg.png", ignoreCase = true)) continue

                val extract = page.optString("extract").trim()
                val fullUrl = page.optString("fullurl").takeIf { it.isNotBlank() }
                val coordsArr = page.optJSONArray("coordinates")
                val coordObj = coordsArr?.optJSONObject(0)
                val lat = coordObj?.optDouble("lat")?.takeIf { !it.isNaN() }
                val lon = coordObj?.optDouble("lon")?.takeIf { !it.isNaN() }

                val dist = if (lat != null && lon != null) haversineMeters(originLat, originLon, lat, lon) else null
                val bearing = if (lat != null && lon != null) initialBearing(originLat, originLon, lat, lon) else null
                val year = extractYear(extract) ?: extractYear(title)

                results.add(
                    HistoricalPhoto(
                        id = "wiki_$key",
                        title = title,
                        description = extract.ifBlank { "Documented historic landmark at this location." },
                        imageUrl = thumbUrl,
                        thumbnailUrl = thumbUrl,
                        year = year,
                        dateLabel = year?.let { "Est. $it" } ?: "Landmark Archive",
                        source = ArchiveSource.WIKIPEDIA,
                        sourcePageUrl = fullUrl,
                        artistOrCredit = "Wikipedia Open GeoArchive",
                        license = "CC BY-SA",
                        latitude = lat,
                        longitude = lon,
                        distanceMeters = dist,
                        bearingDegrees = bearing
                    )
                )
            }
            results
        } catch (e: Exception) {
            Log.w(TAG, "Wikipedia geosearch failed: ${e.message}")
            emptyList()
        }
    }

    private suspend fun fetchLibraryOfCongress(placeQuery: String): List<HistoricalPhoto> {
        return try {
            val raw = locApi.searchPhotos(query = placeQuery).string()
            val root = JSONObject(raw)
            val arr = root.optJSONArray("results") ?: return emptyList()
            val results = mutableListOf<HistoricalPhoto>()

            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val title = item.optString("title").trim()
                if (title.isBlank()) continue

                val imageUrls = item.optJSONArray("image_url") ?: continue
                var bestImage: String? = null
                for (j in imageUrls.length() - 1 downTo 0) {
                    val candidate = imageUrls.optString(j)
                    if (candidate.startsWith("http") && !candidate.endsWith(".svg")) {
                        bestImage = candidate
                        break
                    }
                }
                if (bestImage.isNullOrBlank()) continue

                val dateRaw = item.optString("date")
                val year = extractYear(dateRaw) ?: extractYear(title)
                val descArr = item.optJSONArray("description")
                val description = buildString {
                    if (descArr != null && descArr.length() > 0) {
                        append(descArr.optString(0))
                    } else {
                        append(title)
                    }
                }.trim()

                val contributorArr = item.optJSONArray("contributor")
                val credit = if (contributorArr != null && contributorArr.length() > 0) {
                    contributorArr.optString(0)
                } else {
                    "Library of Congress Prints & Photographs"
                }

                results.add(
                    HistoricalPhoto(
                        id = "loc_${item.optString("id").hashCode()}_$i",
                        title = title.take(120),
                        description = description.take(450),
                        imageUrl = bestImage,
                        thumbnailUrl = bestImage,
                        year = year,
                        dateLabel = dateRaw.ifBlank { year?.toString() ?: "Historic Archive" }.take(24),
                        source = ArchiveSource.LIBRARY_OF_CONGRESS,
                        sourcePageUrl = item.optString("url").takeIf { it.startsWith("http") },
                        artistOrCredit = credit.take(100),
                        license = "Public Domain / LOC",
                        latitude = null,
                        longitude = null,
                        distanceMeters = null,
                        bearingDegrees = null
                    )
                )
            }
            results
        } catch (e: Exception) {
            Log.w(TAG, "Library of Congress archive query failed: ${e.message}")
            emptyList()
        }
    }

    private fun cleanHtml(input: String): String {
        return input
            .replace(htmlTagRegex, " ")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&nbsp;", " ")
            .replace("&#039;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractYear(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        val match = yearRegex.find(text) ?: return null
        return match.value.toIntOrNull()
    }

    companion object {
        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val earthRadius = 6_371_000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return earthRadius * c
        }

        fun initialBearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
            val phi1 = Math.toRadians(lat1)
            val phi2 = Math.toRadians(lat2)
            val deltaLambda = Math.toRadians(lon2 - lon1)
            val y = sin(deltaLambda) * cos(phi2)
            val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(deltaLambda)
            val theta = Math.toDegrees(atan2(y, x))
            return ((theta + 360.0) % 360.0).toFloat()
        }

        fun cardinalDirection(azimuth: Float): String {
            val normalized = ((azimuth % 360f) + 360f) % 360f
            val directions = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
            val index = (((normalized + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
            return directions[index]
        }
    }
}

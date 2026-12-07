package com.gpsmapcamera.app.util

import com.gpsmapcamera.app.model.GeocodeSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ReverseGeocodeResult(
    val headerTitle: String,
    val fullAddress: String,
    val countryCode: String
)

object NominatimGeocoder {

    private const val USER_AGENT = "GPSMapCameraAndroid/1.0 (https://github.com/SaddamSheikh/gps-map-camera)"
    private const val MIN_INTERVAL_MS = 1_100L

    private val rateLimitMutex = Mutex()
    private var lastRequestTimeMs = 0L

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private suspend fun throttle() {
        rateLimitMutex.withLock {
            val now = System.currentTimeMillis()
            val elapsed = now - lastRequestTimeMs
            if (elapsed < MIN_INTERVAL_MS) {
                delay(MIN_INTERVAL_MS - elapsed)
            }
            lastRequestTimeMs = System.currentTimeMillis()
        }
    }

    suspend fun reverseGeocode(latitude: Double, longitude: Double): ReverseGeocodeResult? =
        withContext(Dispatchers.IO) {
            try {
                throttle()
                val url = "https://nominatim.openstreetmap.org/reverse".toHttpUrl()
                    .newBuilder()
                    .addQueryParameter("format", "jsonv2")
                    .addQueryParameter("lat", String.format(Locale.US, "%.6f", latitude))
                    .addQueryParameter("lon", String.format(Locale.US, "%.6f", longitude))
                    .addQueryParameter("addressdetails", "1")
                    .addQueryParameter("zoom", "18")
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept-Language", "en")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body?.string() ?: return@withContext null
                    val json = JSONObject(body)
                    val address = json.optJSONObject("address")

                    val locality = address?.let {
                        it.optString("village")
                            .ifBlank { it.optString("town") }
                            .ifBlank { it.optString("city") }
                            .ifBlank { it.optString("suburb") }
                            .ifBlank { it.optString("county") }
                    }.orEmpty()

                    val state = address?.optString("state").orEmpty()
                    val country = address?.optString("country").orEmpty()
                    val countryCode = address?.optString("country_code")?.uppercase(Locale.US).orEmpty()
                    val postcode = address?.optString("postcode").orEmpty()
                    val road = address?.optString("road").orEmpty()

                    val headerParts = listOf(locality, state, country).filter { it.isNotBlank() }
                    val headerTitle = if (headerParts.isNotEmpty()) {
                        headerParts.joinToString(", ")
                    } else {
                        json.optString("display_name")
                            .split(",")
                            .take(3)
                            .joinToString(",") { it.trim() }
                    }

                    val stateWithPin = listOf(state, postcode).filter { it.isNotBlank() }.joinToString(" ")
                    val addressParts = listOf(road, locality, stateWithPin, country)
                        .filter { it.isNotBlank() }
                        .distinct()
                    val fullAddress = if (addressParts.isNotEmpty()) {
                        addressParts.joinToString(", ")
                    } else {
                        json.optString("display_name")
                    }

                    ReverseGeocodeResult(
                        headerTitle = headerTitle,
                        fullAddress = fullAddress,
                        countryCode = countryCode
                    )
                }
            } catch (_: Exception) {
                null
            }
        }

    suspend fun searchPlaces(query: String): List<GeocodeSearchResult> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            try {
                throttle()
                val url = "https://nominatim.openstreetmap.org/search".toHttpUrl()
                    .newBuilder()
                    .addQueryParameter("format", "jsonv2")
                    .addQueryParameter("q", query.trim())
                    .addQueryParameter("limit", "6")
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept-Language", "en")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val body = response.body?.string() ?: return@withContext emptyList()
                    val array = JSONArray(body)
                    buildList {
                        for (i in 0 until array.length()) {
                            val obj = array.getJSONObject(i)
                            val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                            val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                            val name = obj.optString("display_name")
                            if (name.isNotBlank()) {
                                add(GeocodeSearchResult(name, lat, lon))
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
}

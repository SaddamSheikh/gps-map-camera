package com.gpsmapcamera.app.util

import android.content.Context
import com.gpsmapcamera.app.model.MapLayer
import com.gpsmapcamera.app.model.SavedLocation
import org.json.JSONArray
import org.json.JSONObject

class SavedLocationsStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(): List<SavedLocation> {
        val raw = prefs.getString(KEY_LOCATIONS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        SavedLocation(
                            id = obj.optString("id"),
                            label = obj.optString("label"),
                            latitude = obj.optDouble("latitude"),
                            longitude = obj.optDouble("longitude"),
                            headerTitle = obj.optString("headerTitle"),
                            countryFlag = obj.optString("countryFlag"),
                            plusCode = obj.optString("plusCode"),
                            fullAddress = obj.optString("fullAddress"),
                            mapZoom = obj.optDouble("mapZoom", 18.0),
                            mapLayerName = obj.optString("mapLayerName", MapLayer.SATELLITE.name)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveAll(locations: List<SavedLocation>) {
        val array = JSONArray()
        locations.forEach { loc ->
            val obj = JSONObject().apply {
                put("id", loc.id)
                put("label", loc.label)
                put("latitude", loc.latitude)
                put("longitude", loc.longitude)
                put("headerTitle", loc.headerTitle)
                put("countryFlag", loc.countryFlag)
                put("plusCode", loc.plusCode)
                put("fullAddress", loc.fullAddress)
                put("mapZoom", loc.mapZoom)
                put("mapLayerName", loc.mapLayerName)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_LOCATIONS, array.toString()).apply()
    }

    fun exportJson(): String {
        return prefs.getString(KEY_LOCATIONS, "[]") ?: "[]"
    }

    fun importJson(raw: String): List<SavedLocation>? {
        return try {
            val array = JSONArray(raw)
            val parsed = buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val lat = obj.optDouble("latitude", Double.NaN)
                    val lng = obj.optDouble("longitude", Double.NaN)
                    if (lat.isNaN() || lng.isNaN()) continue
                    add(
                        SavedLocation(
                            id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                            label = obj.optString("label").ifBlank { "Saved Location" },
                            latitude = lat,
                            longitude = lng,
                            headerTitle = obj.optString("headerTitle"),
                            countryFlag = obj.optString("countryFlag"),
                            plusCode = obj.optString("plusCode"),
                            fullAddress = obj.optString("fullAddress"),
                            mapZoom = obj.optDouble("mapZoom", 18.0),
                            mapLayerName = obj.optString("mapLayerName", MapLayer.SATELLITE.name)
                        )
                    )
                }
            }
            parsed
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "saved_locations_prefs"
        private const val KEY_LOCATIONS = "locations_json"
    }
}

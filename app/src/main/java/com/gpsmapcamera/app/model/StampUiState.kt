package com.gpsmapcamera.app.model

import android.graphics.Bitmap
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class MapLayer(val label: String) {
    SATELLITE("Satellite"),
    HYBRID("Hybrid"),
    STANDARD("Street")
}

enum class MapAttribution(val label: String) {
    SATELLITE("Satellite"),
    GOOGLE("Google"),
    CUSTOM("Custom"),
    HIDDEN("Hidden")
}

enum class StampPosition(val label: String) {
    BOTTOM("Bottom"),
    TOP("Top")
}

data class GeocodeSearchResult(
    val displayName: String,
    val latitude: Double,
    val longitude: Double
)

data class StampUiState(
    // Photo & Map Thumbnail
    val photoUri: Uri? = null,
    val previewBitmap: Bitmap? = null,
    val mapThumbnailBitmap: Bitmap? = null,

    // Coordinates & Map State
    val latitude: Double = 19.562135,
    val longitude: Double = 79.119111,
    val latText: String = "19.562135",
    val lngText: String = "79.119111",
    val mapLayer: MapLayer = MapLayer.SATELLITE,
    val mapZoom: Double = 18.0,
    val lockAddressOnPinMove: Boolean = false,
    val keepLocationOnPhotoPick: Boolean = true,

    // Search & Geocoding
    val searchQuery: String = "",
    val searchResults: List<GeocodeSearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val isReverseGeocoding: Boolean = false,
    val savedLocations: List<SavedLocation> = emptyList(),

    // Editable Stamp Text Fields
    val headerTitle: String = "Himayatnagar, Maharashtra, India",
    val countryFlag: String = "\uD83C\uDDEE\uD83C\uDDF3",
    val showFlag: Boolean = true,
    val plusCode: String = "H469+qqr",
    val fullAddress: String = "Himayatnagar, Maharashtra 442908, India",
    val dateTimeMillis: Long = System.currentTimeMillis(),
    val exifDateTimeMillis: Long? = null,
    val timezoneOffset: String = defaultGmtOffset(),
    val useCustomDateTimeText: Boolean = false,
    val customDateTimeText: String = "",
    val noteText: String = "Captured by GPS Map Camera",
    val showNotePrefix: Boolean = true,
    val showNoteLine: Boolean = true,

    // Branding Badge & Map Thumbnail Controls
    val badgeText: String = "GPS Map Camera",
    val showBadgeIcon: Boolean = true,
    val showBadge: Boolean = true,
    val showMapThumbnail: Boolean = true,
    val mapAttribution: MapAttribution = MapAttribution.GOOGLE,
    val customAttributionText: String = "Satellite",

    // Appearance & Layout
    val stampScale: Float = 1.0f,
    val cardOpacity: Float = 0.72f,
    val cornerRadiusDp: Float = 4f,
    val stampPosition: StampPosition = StampPosition.BOTTOM,

    // Export / Status
    val jpegQuality: Int = 95,
    val filenamePrefix: String = "GPSMapCamera",
    val isExporting: Boolean = false,
    val lastExportedUri: Uri? = null,
    val statusMessage: String? = null
) {
    val formattedCoordinates: String
        get() = String.format(Locale.US, "Lat %.6f\u00B0 Long %.6f\u00B0", latitude, longitude)

    val formattedAddressLine: String
        get() = when {
            plusCode.isNotBlank() && fullAddress.isNotBlank() -> "$plusCode, $fullAddress"
            plusCode.isNotBlank() -> plusCode
            else -> fullAddress
        }

    val formattedTimestamp: String
        get() {
            if (useCustomDateTimeText && customDateTimeText.isNotBlank()) {
                return customDateTimeText
            }
            val sdf = SimpleDateFormat("EEEE, dd/MM/yyyy hh:mm a", Locale.ENGLISH)
            val formattedDate = sdf.format(Date(dateTimeMillis))
            return if (timezoneOffset.isNotBlank()) {
                "$formattedDate $timezoneOffset"
            } else {
                formattedDate
            }
        }

    val formattedNoteLine: String
        get() = if (showNotePrefix) "Note : $noteText" else noteText

    val resolvedAttributionText: String?
        get() = when (mapAttribution) {
            MapAttribution.SATELLITE -> "Satellite"
            MapAttribution.GOOGLE -> "Google"
            MapAttribution.CUSTOM -> customAttributionText.ifBlank { null }
            MapAttribution.HIDDEN -> null
        }

    companion object {
        fun defaultGmtOffset(): String {
            val tz = TimeZone.getDefault()
            val offsetMillis = tz.getOffset(System.currentTimeMillis())
            val totalMinutes = offsetMillis / 60_000
            val sign = if (totalMinutes >= 0) "+" else "-"
            val absMinutes = kotlin.math.abs(totalMinutes)
            val hours = absMinutes / 60
            val minutes = absMinutes % 60
            return String.format(Locale.US, "GMT %s%02d:%02d", sign, hours, minutes)
        }
    }
}

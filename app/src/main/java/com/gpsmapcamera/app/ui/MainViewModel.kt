package com.gpsmapcamera.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gpsmapcamera.app.map.MapThumbnailRenderer
import com.gpsmapcamera.app.model.GeocodeSearchResult
import com.gpsmapcamera.app.model.MapAttribution
import com.gpsmapcamera.app.model.MapLayer
import com.gpsmapcamera.app.model.SavedLocation
import com.gpsmapcamera.app.model.StampPosition
import com.gpsmapcamera.app.model.StampUiState
import com.gpsmapcamera.app.render.PhotoExporter
import com.gpsmapcamera.app.util.CountryFlagUtil
import com.gpsmapcamera.app.util.ExifHelper
import com.gpsmapcamera.app.util.NominatimGeocoder
import com.gpsmapcamera.app.util.PlusCodeUtil
import com.gpsmapcamera.app.util.SavedLocationsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val savedLocationsStore = SavedLocationsStore(application)
    private val _uiState = MutableStateFlow(StampUiState(savedLocations = savedLocationsStore.loadAll()))
    val uiState: StateFlow<StampUiState> = _uiState.asStateFlow()

    private var geocodeJob: Job? = null
    private var thumbnailJob: Job? = null
    private var searchJob: Job? = null

    init {
        scheduleThumbnailRefresh(immediate = true)
    }

    fun onPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val preview = withContext(Dispatchers.IO) {
                ExifHelper.decodeOrientedBitmap(context, uri, maxDimension = 1600)
            }
            val exif = withContext(Dispatchers.IO) {
                ExifHelper.readMetadata(context, uri)
            }

            _uiState.update { current ->
                val newTime = exif.dateTimeMillis ?: System.currentTimeMillis()
                val shouldApplyExifLocation = !current.keepLocationOnPhotoPick &&
                    exif.latitude != null && exif.longitude != null
                if (shouldApplyExifLocation) {
                    current.copy(
                        photoUri = uri,
                        previewBitmap = preview,
                        latitude = exif.latitude!!,
                        longitude = exif.longitude!!,
                        latText = formatCoord(exif.latitude),
                        lngText = formatCoord(exif.longitude),
                        dateTimeMillis = newTime,
                        exifDateTimeMillis = exif.dateTimeMillis,
                        lastExportedUri = null,
                        statusMessage = "Loaded photo & EXIF metadata"
                    )
                } else {
                    val msg = if (current.keepLocationOnPhotoPick && exif.latitude != null) {
                        "Loaded photo (kept your selected location)"
                    } else if (exif.dateTimeMillis != null) {
                        "Loaded photo & EXIF timestamp"
                    } else {
                        "Loaded photo"
                    }
                    current.copy(
                        photoUri = uri,
                        previewBitmap = preview,
                        dateTimeMillis = newTime,
                        exifDateTimeMillis = exif.dateTimeMillis,
                        lastExportedUri = null,
                        statusMessage = msg
                    )
                }
            }

            if (!_uiState.value.keepLocationOnPhotoPick && exif.latitude != null && exif.longitude != null) {
                if (!_uiState.value.lockAddressOnPinMove) {
                    updatePlusCodeFromCoords(exif.latitude, exif.longitude)
                    scheduleReverseGeocode(exif.latitude, exif.longitude, immediate = true)
                }
                scheduleThumbnailRefresh(immediate = true)
            }
        }
    }

    fun onMapPinMoved(latitude: Double, longitude: Double) {
        val current = _uiState.value
        if (kotlin.math.abs(current.latitude - latitude) < 1e-7 &&
            kotlin.math.abs(current.longitude - longitude) < 1e-7
        ) {
            return
        }

        _uiState.update {
            it.copy(
                latitude = latitude,
                longitude = longitude,
                latText = formatCoord(latitude),
                lngText = formatCoord(longitude)
            )
        }

        if (!_uiState.value.lockAddressOnPinMove) {
            updatePlusCodeFromCoords(latitude, longitude)
            scheduleReverseGeocode(latitude, longitude, immediate = false)
        }
        scheduleThumbnailRefresh(immediate = false)
    }

    fun onLatTextChanged(text: String) {
        _uiState.update { it.copy(latText = text) }
        val parsedLat = text.toDoubleOrNull()
        if (parsedLat != null && parsedLat in -90.0..90.0) {
            val lng = _uiState.value.longitude
            _uiState.update { it.copy(latitude = parsedLat) }
            if (!_uiState.value.lockAddressOnPinMove) {
                updatePlusCodeFromCoords(parsedLat, lng)
                scheduleReverseGeocode(parsedLat, lng, immediate = false)
            }
            scheduleThumbnailRefresh(immediate = false)
        }
    }

    fun onLngTextChanged(text: String) {
        _uiState.update { it.copy(lngText = text) }
        val parsedLng = text.toDoubleOrNull()
        if (parsedLng != null && parsedLng in -180.0..180.0) {
            val lat = _uiState.value.latitude
            _uiState.update { it.copy(longitude = parsedLng) }
            if (!_uiState.value.lockAddressOnPinMove) {
                updatePlusCodeFromCoords(lat, parsedLng)
                scheduleReverseGeocode(lat, parsedLng, immediate = false)
            }
            scheduleThumbnailRefresh(immediate = false)
        }
    }

    fun onMapLayerChanged(layer: MapLayer) {
        _uiState.update { it.copy(mapLayer = layer) }
        scheduleThumbnailRefresh(immediate = true)
    }

    fun onMapZoomChanged(zoom: Double) {
        _uiState.update { it.copy(mapZoom = zoom.coerceIn(10.0, 19.0)) }
        scheduleThumbnailRefresh(immediate = false)
    }

    fun onLockAddressToggled(locked: Boolean) {
        _uiState.update { it.copy(lockAddressOnPinMove = locked) }
    }

    fun onKeepLocationOnPhotoPickToggled(keep: Boolean) {
        _uiState.update { it.copy(keepLocationOnPhotoPick = keep) }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(450)
            _uiState.update { it.copy(isSearching = true) }
            val results = NominatimGeocoder.searchPlaces(query)
            _uiState.update { it.copy(searchResults = results, isSearching = false) }
        }
    }

    fun onSearchSubmitted() {
        val query = _uiState.value.searchQuery
        if (query.isBlank()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true) }
            val results = NominatimGeocoder.searchPlaces(query)
            _uiState.update { it.copy(searchResults = results, isSearching = false) }
        }
    }

    fun onSearchResultSelected(result: GeocodeSearchResult) {
        _uiState.update {
            it.copy(
                latitude = result.latitude,
                longitude = result.longitude,
                latText = formatCoord(result.latitude),
                lngText = formatCoord(result.longitude),
                searchResults = emptyList(),
                searchQuery = result.displayName
            )
        }
        if (!_uiState.value.lockAddressOnPinMove) {
            updatePlusCodeFromCoords(result.latitude, result.longitude)
            scheduleReverseGeocode(result.latitude, result.longitude, immediate = true)
        }
        scheduleThumbnailRefresh(immediate = true)
    }

    fun resetFromMapPin() {
        val lat = _uiState.value.latitude
        val lng = _uiState.value.longitude
        updatePlusCodeFromCoords(lat, lng)
        scheduleReverseGeocode(lat, lng, immediate = true)
        scheduleThumbnailRefresh(immediate = true)
    }

    // Individual Manual Field Editors
    fun onHeaderTitleChanged(value: String) = _uiState.update { it.copy(headerTitle = value) }

    fun onCountryFlagChanged(value: String) {
        val converted = if (value.length == 2 && value.all { it.isLetter() }) {
            CountryFlagUtil.toFlagEmoji(value)
        } else {
            value
        }
        _uiState.update { it.copy(countryFlag = converted) }
    }

    fun onShowFlagChanged(show: Boolean) = _uiState.update { it.copy(showFlag = show) }
    fun onPlusCodeChanged(value: String) = _uiState.update { it.copy(plusCode = value) }
    fun onFullAddressChanged(value: String) = _uiState.update { it.copy(fullAddress = value) }
    fun onDateTimeChanged(millis: Long) = _uiState.update { it.copy(dateTimeMillis = millis) }
    fun onTimezoneOffsetChanged(value: String) = _uiState.update { it.copy(timezoneOffset = value) }
    fun onUseCustomDateTimeChanged(useCustom: Boolean) =
        _uiState.update {
            val seed = if (useCustom && it.customDateTimeText.isBlank()) it.formattedTimestamp else it.customDateTimeText
            it.copy(useCustomDateTimeText = useCustom, customDateTimeText = seed)
        }

    fun onCustomDateTimeTextChanged(value: String) = _uiState.update { it.copy(customDateTimeText = value) }
    fun onNoteTextChanged(value: String) = _uiState.update { it.copy(noteText = value) }
    fun onShowNotePrefixChanged(show: Boolean) = _uiState.update { it.copy(showNotePrefix = show) }
    fun onShowNoteLineChanged(show: Boolean) = _uiState.update { it.copy(showNoteLine = show) }

    fun onBadgeTextChanged(value: String) = _uiState.update { it.copy(badgeText = value) }
    fun onShowBadgeIconChanged(show: Boolean) = _uiState.update { it.copy(showBadgeIcon = show) }
    fun onShowBadgeChanged(show: Boolean) = _uiState.update { it.copy(showBadge = show) }

    fun onShowMapThumbnailChanged(show: Boolean) = _uiState.update { it.copy(showMapThumbnail = show) }
    fun onMapAttributionChanged(attr: MapAttribution) = _uiState.update { it.copy(mapAttribution = attr) }
    fun onCustomAttributionTextChanged(text: String) = _uiState.update { it.copy(customAttributionText = text) }

    fun onStampScaleChanged(scale: Float) = _uiState.update { it.copy(stampScale = scale.coerceIn(0.7f, 1.3f)) }
    fun onCardOpacityChanged(opacity: Float) = _uiState.update { it.copy(cardOpacity = opacity.coerceIn(0f, 1f)) }
    fun onCornerRadiusChanged(radiusDp: Float) = _uiState.update { it.copy(cornerRadiusDp = radiusDp.coerceIn(0f, 16f)) }
    fun onStampPositionChanged(position: StampPosition) = _uiState.update { it.copy(stampPosition = position) }
    fun onJpegQualityChanged(quality: Int) = _uiState.update { it.copy(jpegQuality = quality.coerceIn(75, 100)) }
    fun onFilenamePrefixChanged(prefix: String) = _uiState.update { it.copy(filenamePrefix = prefix) }

    fun jumpToCoordinates(latitude: Double, longitude: Double) {
        _uiState.update {
            it.copy(
                latitude = latitude,
                longitude = longitude,
                latText = formatCoord(latitude),
                lngText = formatCoord(longitude),
                statusMessage = "Moved pin to current GPS location"
            )
        }
        if (!_uiState.value.lockAddressOnPinMove) {
            updatePlusCodeFromCoords(latitude, longitude)
            scheduleReverseGeocode(latitude, longitude, immediate = true)
        }
        scheduleThumbnailRefresh(immediate = true)
    }

    fun clearStatusMessage() = _uiState.update { it.copy(statusMessage = null) }

    fun saveCurrentLocation(customLabel: String) {
        val current = _uiState.value
        val label = customLabel.trim().ifBlank {
            current.headerTitle.ifBlank { formatCoord(current.latitude) + ", " + formatCoord(current.longitude) }
        }
        val newLocation = SavedLocation(
            label = label,
            latitude = current.latitude,
            longitude = current.longitude,
            headerTitle = current.headerTitle,
            countryFlag = current.countryFlag,
            plusCode = current.plusCode,
            fullAddress = current.fullAddress,
            mapZoom = current.mapZoom,
            mapLayerName = current.mapLayer.name
        )
        val updated = listOf(newLocation) + current.savedLocations
        savedLocationsStore.saveAll(updated)
        _uiState.update {
            it.copy(
                savedLocations = updated,
                statusMessage = "Saved location: $label"
            )
        }
    }

    fun applySavedLocation(location: SavedLocation) {
        val layer = MapLayer.entries.firstOrNull { it.name == location.mapLayerName } ?: MapLayer.SATELLITE
        _uiState.update {
            it.copy(
                latitude = location.latitude,
                longitude = location.longitude,
                latText = formatCoord(location.latitude),
                lngText = formatCoord(location.longitude),
                headerTitle = location.headerTitle,
                countryFlag = location.countryFlag,
                plusCode = location.plusCode,
                fullAddress = location.fullAddress,
                mapZoom = location.mapZoom,
                mapLayer = layer,
                statusMessage = "Applied location: ${location.label}"
            )
        }
        scheduleThumbnailRefresh(immediate = true)
    }

    fun deleteSavedLocation(id: String) {
        val updated = _uiState.value.savedLocations.filterNot { it.id == id }
        savedLocationsStore.saveAll(updated)
        _uiState.update { it.copy(savedLocations = updated) }
    }

    fun renameSavedLocation(id: String, newLabel: String) {
        val trimmed = newLabel.trim()
        if (trimmed.isBlank()) return
        val updated = _uiState.value.savedLocations.map { loc ->
            if (loc.id == id) loc.copy(label = trimmed) else loc
        }
        savedLocationsStore.saveAll(updated)
        _uiState.update { it.copy(savedLocations = updated, statusMessage = "Renamed to $trimmed") }
    }

    fun exportSavedLocationsToUri(uri: Uri) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(savedLocationsStore.exportJson().toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open output stream")
                }.isSuccess
            }
            _uiState.update {
                it.copy(statusMessage = if (ok) "Exported saved locations backup" else "Backup export failed")
            }
        }
    }

    fun importSavedLocationsFromUri(uri: Uri) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val imported = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = context.contentResolver.openInputStream(uri)?.use {
                        it.bufferedReader().readText()
                    } ?: return@runCatching null
                    savedLocationsStore.importJson(raw)
                }.getOrNull()
            }
            if (imported == null) {
                _uiState.update { it.copy(statusMessage = "Invalid backup file") }
                return@launch
            }
            val existingIds = _uiState.value.savedLocations.map { it.id }.toSet()
            val merged = _uiState.value.savedLocations + imported.filterNot { it.id in existingIds }
            savedLocationsStore.saveAll(merged)
            _uiState.update {
                it.copy(
                    savedLocations = merged,
                    statusMessage = "Imported ${imported.size} locations"
                )
            }
        }
    }

    fun exportPhoto() {
        if (_uiState.value.isExporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, statusMessage = null, lastExportedUri = null) }
            val result = PhotoExporter.exportStampedPhoto(getApplication(), _uiState.value)
            _uiState.update {
                it.copy(
                    isExporting = false,
                    lastExportedUri = result.getOrNull(),
                    statusMessage = result.fold(
                        onSuccess = { "Saved to Pictures/GPSMapCamera" },
                        onFailure = { err -> err.message ?: "Export failed" }
                    )
                )
            }
        }
    }

    fun exportBatchPhotos(uris: List<Uri>) {
        if (uris.isEmpty() || _uiState.value.isExporting) return
        viewModelScope.launch {
            val context = getApplication<Application>()
            val baseState = _uiState.value
            _uiState.update {
                it.copy(
                    isExporting = true,
                    lastExportedUri = null,
                    statusMessage = "Exporting ${uris.size} photos..."
                )
            }
            var successCount = 0
            var lastUri: Uri? = null
            for (uri in uris) {
                val exif = withContext(Dispatchers.IO) { ExifHelper.readMetadata(context, uri) }
                val itemState = baseState.copy(
                    photoUri = uri,
                    dateTimeMillis = exif.dateTimeMillis ?: baseState.dateTimeMillis
                )
                val res = PhotoExporter.exportStampedPhoto(context, itemState)
                if (res.isSuccess) {
                    successCount++
                    lastUri = res.getOrNull()
                }
            }
            _uiState.update {
                it.copy(
                    isExporting = false,
                    lastExportedUri = lastUri,
                    statusMessage = "Batch saved $successCount of ${uris.size} photos to Pictures/GPSMapCamera"
                )
            }
        }
    }

    private fun updatePlusCodeFromCoords(lat: Double, lng: Double) {
        val code = PlusCodeUtil.generateShortPlusCode(lat, lng)
        if (code.isNotBlank()) {
            _uiState.update { it.copy(plusCode = code) }
        }
    }

    private fun scheduleReverseGeocode(lat: Double, lng: Double, immediate: Boolean) {
        geocodeJob?.cancel()
        geocodeJob = viewModelScope.launch {
            if (!immediate) delay(600)
            _uiState.update { it.copy(isReverseGeocoding = true) }
            val result = NominatimGeocoder.reverseGeocode(lat, lng)
            if (result != null) {
                val flag = CountryFlagUtil.toFlagEmoji(result.countryCode)
                _uiState.update {
                    it.copy(
                        headerTitle = result.headerTitle.ifBlank { it.headerTitle },
                        fullAddress = result.fullAddress.ifBlank { it.fullAddress },
                        countryFlag = flag.ifBlank { it.countryFlag },
                        isReverseGeocoding = false
                    )
                }
            } else {
                _uiState.update { it.copy(isReverseGeocoding = false) }
            }
        }
    }

    private fun scheduleThumbnailRefresh(immediate: Boolean) {
        thumbnailJob?.cancel()
        thumbnailJob = viewModelScope.launch {
            if (!immediate) delay(350)
            refreshMapThumbnail()
        }
    }

    private suspend fun refreshMapThumbnail() {
        val s = _uiState.value
        val thumb = MapThumbnailRenderer.renderThumbnail(
            latitude = s.latitude,
            longitude = s.longitude,
            zoom = s.mapZoom,
            layer = s.mapLayer,
            context = getApplication()
        )
        if (thumb != null) {
            _uiState.update { it.copy(mapThumbnailBitmap = thumb) }
        }
    }

    private fun formatCoord(value: Double): String = String.format(Locale.US, "%.6f", value)
}

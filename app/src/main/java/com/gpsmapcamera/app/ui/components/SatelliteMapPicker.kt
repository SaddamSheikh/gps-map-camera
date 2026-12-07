package com.gpsmapcamera.app.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gpsmapcamera.app.map.MapTileSources
import com.gpsmapcamera.app.model.GeocodeSearchResult
import com.gpsmapcamera.app.model.MapLayer
import com.gpsmapcamera.app.model.StampUiState
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.TilesOverlay
import kotlin.math.abs

@Composable
fun SatelliteMapPicker(
    state: StampUiState,
    onMapPinMoved: (Double, Double) -> Unit,
    onMapZoomChanged: (Double) -> Unit,
    onMapLayerChanged: (MapLayer) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSearchSubmitted: () -> Unit,
    onSearchResultSelected: (GeocodeSearchResult) -> Unit,
    onJumpToMyLocation: (Double, Double) -> Unit = { _, _ -> },
    onApplyToPreview: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnPinMoved by rememberUpdatedState(onMapPinMoved)
    val latestOnZoomChanged by rememberUpdatedState(onMapZoomChanged)

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchBestLastKnownLocation(context)?.let { loc ->
                onJumpToMyLocation(loc.latitude, loc.longitude)
            }
        }
    }

    var activeLayer by remember { mutableStateOf<MapLayer?>(null) }
    var isProgrammaticMove by remember { mutableStateOf(false) }

    val mapView = remember {
        MapView(context).apply {
            setMultiTouchControls(true)
            controller.setZoom(state.mapZoom)
            controller.setCenter(GeoPoint(state.latitude, state.longitude))
            addMapListener(object : MapListener {
                override fun onScroll(event: ScrollEvent?): Boolean {
                    if (!isProgrammaticMove) {
                        val center = mapCenter
                        latestOnPinMoved(center.latitude, center.longitude)
                    }
                    return false
                }

                override fun onZoom(event: ZoomEvent?): Boolean {
                    if (!isProgrammaticMove) {
                        val center = mapCenter
                        latestOnPinMoved(center.latitude, center.longitude)
                        event?.zoomLevel?.let { latestOnZoomChanged(it) }
                    }
                    return false
                }
            })
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { view ->
                if (activeLayer != state.mapLayer) {
                    activeLayer = state.mapLayer
                    view.overlays.clear()
                    when (state.mapLayer) {
                        MapLayer.SATELLITE -> {
                            view.setTileSource(MapTileSources.ESRI_WORLD_IMAGERY)
                        }
                        MapLayer.HYBRID -> {
                            view.setTileSource(MapTileSources.ESRI_WORLD_IMAGERY)
                            val labelProvider = MapTileProviderBasic(
                                context,
                                MapTileSources.ESRI_LABELS_OVERLAY
                            )
                            val labelOverlay = TilesOverlay(labelProvider, context).apply {
                                loadingBackgroundColor = android.graphics.Color.TRANSPARENT
                            }
                            view.overlays.add(labelOverlay)
                        }
                        MapLayer.STANDARD -> {
                            view.setTileSource(MapTileSources.OSM_STANDARD)
                        }
                    }
                    view.invalidate()
                }

                val currentCenter = view.mapCenter
                if (abs(currentCenter.latitude - state.latitude) > 0.0001 ||
                    abs(currentCenter.longitude - state.longitude) > 0.0001
                ) {
                    isProgrammaticMove = true
                    view.controller.setCenter(GeoPoint(state.latitude, state.longitude))
                    isProgrammaticMove = false
                }
            }
        )

        // Fixed centered red pin (tip anchored at exact center pixel)
        Canvas(
            modifier = Modifier
                .align(Alignment.Center)
                .size(64.dp)
        ) {
            val tipX = size.width / 2f
            val tipY = size.height / 2f
            val h = 32.dp.toPx()
            val headRadius = h * 0.34f
            val headCenterY = tipY - h + headRadius

            val path = Path().apply {
                moveTo(tipX, tipY)
                cubicTo(
                    tipX - headRadius * 0.35f, tipY - h * 0.35f,
                    tipX - headRadius, headCenterY + headRadius * 0.45f,
                    tipX - headRadius, headCenterY
                )
                arcTo(
                    rect = Rect(
                        tipX - headRadius,
                        headCenterY - headRadius,
                        tipX + headRadius,
                        headCenterY + headRadius
                    ),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = false
                )
                cubicTo(
                    tipX + headRadius, headCenterY + headRadius * 0.45f,
                    tipX + headRadius * 0.35f, tipY - h * 0.35f,
                    tipX, tipY
                )
                close()
            }
            drawPath(path = path, color = Color(0xFFE53935))
            drawCircle(
                color = Color(0xFF7F0000),
                radius = headRadius * 0.36f,
                center = Offset(tipX, headCenterY)
            )
        }

        // Top Search Bar + Layer Switcher
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChanged,
                placeholder = { Text("Search city, village, or landmark...") },
                singleLine = true,
                trailingIcon = {
                    if (state.isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        IconButton(onClick = onSearchSubmitted) {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchSubmitted() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (state.searchResults.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                ) {
                    LazyColumn {
                        items(state.searchResults) { item ->
                            Text(
                                text = item.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSearchResultSelected(item) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .background(
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                MapLayer.entries.forEach { layer ->
                    FilterChip(
                        selected = state.mapLayer == layer,
                        onClick = { onMapLayerChanged(layer) },
                        label = { Text(layer.label) }
                    )
                }
            }
        }

        // Bottom coordinates pill + My Location + Use Location
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmallFloatingActionButton(
                onClick = {
                    val hasFine = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val hasCoarse = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasFine || hasCoarse) {
                        fetchBestLastKnownLocation(context)?.let { loc ->
                            onJumpToMyLocation(loc.latitude, loc.longitude)
                        }
                    } else {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                }
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "My Current Location")
            }
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xCC161616)
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Text(
                    text = state.formattedCoordinates,
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
            androidx.compose.material3.Button(
                onClick = onApplyToPreview,
                shape = RoundedCornerShape(24.dp)
            ) {
                Text("Use")
            }
        }
    }
}

@SuppressLint("MissingPermission")
private fun fetchBestLastKnownLocation(context: Context): Location? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER
    )
    return providers.mapNotNull { provider ->
        runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
    }.maxByOrNull { it.time }
}

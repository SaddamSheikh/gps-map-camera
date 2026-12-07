package com.gpsmapcamera.app.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gpsmapcamera.app.ui.components.EditStampBottomSheet
import com.gpsmapcamera.app.ui.components.SatelliteMapPicker
import com.gpsmapcamera.app.ui.components.SavedLocationsBottomSheet
import com.gpsmapcamera.app.ui.components.StampOverlayPreview

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showSavedLocationsSheet by remember { mutableStateOf(false) }
    var hideStampForCompare by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onPhotoPicked(uri)
        }
    }

    val batchPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.exportBatchPhotos(uris)
        }
    }

    LaunchedEffect(state.statusMessage, state.lastExportedUri) {
        val msg = state.statusMessage
        if (msg != null) {
            val exportedUri = state.lastExportedUri
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = if (exportedUri != null) "Share" else null,
                duration = if (exportedUri != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && exportedUri != null) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, exportedUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share Stamped Photo"))
            }
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        containerColor = Color(0xFF0E0E0E),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "GPS Map Camera",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF141414),
                    titleContentColor = Color.White,
                    actionIconContentColor = Color(0xFFE0E0E0)
                ),
                actions = {
                    IconButton(onClick = { showSavedLocationsSheet = true }) {
                        Icon(Icons.Default.Bookmarks, contentDescription = "Saved Locations")
                    }
                    IconButton(
                        onClick = {
                            batchPhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !state.isExporting
                    ) {
                        Icon(Icons.Default.Collections, contentDescription = "Batch Stamp")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF141414)) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Preview, contentDescription = null) },
                    label = { Text("Preview") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Map, contentDescription = null) },
                    label = { Text("Map") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (selectedTab == 0) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val bitmap = state.previewBitmap
                        if (bitmap != null) {
                            val ratio = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat()
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(ratio)
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onPress = {
                                                hideStampForCompare = true
                                                tryAwaitRelease()
                                                hideStampForCompare = false
                                            }
                                        )
                                    }
                            ) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "Selected Photo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (!hideStampForCompare) {
                                    StampOverlayPreview(
                                        state = state,
                                        onStampClick = { showEditSheet = true }
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(3f / 4f)
                                    .background(Color(0xFF1B1C1E), RoundedCornerShape(12.dp))
                            ) {
                                Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Button(
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                )
                                            )
                                        },
                                        shape = RoundedCornerShape(24.dp)
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Pick Photo")
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "Tap the stamp below to customize",
                                        color = Color.White.copy(alpha = 0.55f),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                StampOverlayPreview(
                                    state = state,
                                    onStampClick = { showEditSheet = true }
                                )
                            }
                        }
                    }

                    // Clean bottom action bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.photoUri != null) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.ImageOnly
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = "Change Photo", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Photo")
                            }
                            FilledTonalButton(
                                onClick = { showEditSheet = true },
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Edit")
                            }
                            Button(
                                onClick = { viewModel.exportPhoto() },
                                enabled = !state.isExporting,
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (state.isExporting) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.isExporting) "Saving..." else "Save")
                            }
                        } else {
                            FilledTonalButton(
                                onClick = { showEditSheet = true },
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Edit Stamp")
                            }
                        }
                    }
                }
            } else {
                SatelliteMapPicker(
                    state = state,
                    onMapPinMoved = viewModel::onMapPinMoved,
                    onMapZoomChanged = viewModel::onMapZoomChanged,
                    onMapLayerChanged = viewModel::onMapLayerChanged,
                    onSearchQueryChanged = viewModel::onSearchQueryChanged,
                    onSearchSubmitted = viewModel::onSearchSubmitted,
                    onSearchResultSelected = viewModel::onSearchResultSelected,
                    onJumpToMyLocation = viewModel::jumpToCoordinates,
                    onApplyToPreview = { selectedTab = 0 }
                )
            }
        }
    }

    if (showEditSheet) {
        EditStampBottomSheet(
            state = state,
            viewModel = viewModel,
            onDismiss = { showEditSheet = false }
        )
    }

    if (showSavedLocationsSheet) {
        SavedLocationsBottomSheet(
            state = state,
            onSaveCurrent = viewModel::saveCurrentLocation,
            onSelectLocation = viewModel::applySavedLocation,
            onRenameLocation = viewModel::renameSavedLocation,
            onDeleteLocation = viewModel::deleteSavedLocation,
            onExportBackup = viewModel::exportSavedLocationsToUri,
            onImportBackup = viewModel::importSavedLocationsFromUri,
            onDismiss = { showSavedLocationsSheet = false }
        )
    }
}

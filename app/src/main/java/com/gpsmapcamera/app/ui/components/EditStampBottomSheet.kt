package com.gpsmapcamera.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gpsmapcamera.app.model.MapAttribution
import com.gpsmapcamera.app.model.StampPosition
import com.gpsmapcamera.app.model.StampUiState
import com.gpsmapcamera.app.ui.MainViewModel
import java.util.Calendar
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditStampBottomSheet(
    state: StampUiState,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    var activeTab by remember { mutableIntStateOf(0) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Customize Stamp",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = { viewModel.resetFromMapPin() }) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Reset Pin")
                }
            }

            TabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Text") }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Location & Time") }
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = { Text("Style & Map") }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    0 -> {
                        OutlinedTextField(
                            value = state.headerTitle,
                            onValueChange = viewModel::onHeaderTitleChanged,
                            label = { Text("Header Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = state.countryFlag,
                                onValueChange = viewModel::onCountryFlagChanged,
                                label = { Text("Flag / ISO (e.g. IN)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            SwitchRow(
                                label = "Show",
                                checked = state.showFlag,
                                onCheckedChange = viewModel::onShowFlagChanged
                            )
                        }

                        OutlinedTextField(
                            value = state.plusCode,
                            onValueChange = viewModel::onPlusCodeChanged,
                            label = { Text("Plus Code") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = state.fullAddress,
                            onValueChange = viewModel::onFullAddressChanged,
                            label = { Text("Full Address") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )

                        HorizontalDivider()

                        OutlinedTextField(
                            value = state.noteText,
                            onValueChange = viewModel::onNoteTextChanged,
                            label = { Text("Note Line") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SwitchRow(
                                label = "\"Note : \" prefix",
                                checked = state.showNotePrefix,
                                onCheckedChange = viewModel::onShowNotePrefixChanged
                            )
                            SwitchRow(
                                label = "Show Note",
                                checked = state.showNoteLine,
                                onCheckedChange = viewModel::onShowNoteLineChanged
                            )
                        }
                    }

                    1 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = state.latText,
                                onValueChange = viewModel::onLatTextChanged,
                                label = { Text("Latitude") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = state.lngText,
                                onValueChange = viewModel::onLngTextChanged,
                                label = { Text("Longitude") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        SwitchRow(
                            label = "Lock custom address when moving map pin",
                            checked = state.lockAddressOnPinMove,
                            onCheckedChange = viewModel::onLockAddressToggled,
                            modifier = Modifier.fillMaxWidth()
                        )

                        SwitchRow(
                            label = "Keep chosen location when picking new photos",
                            checked = state.keepLocationOnPhotoPick,
                            onCheckedChange = viewModel::onKeepLocationOnPhotoPickToggled,
                            modifier = Modifier.fillMaxWidth()
                        )

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Date")
                            }
                            OutlinedButton(
                                onClick = { showTimePicker = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.AccessTime, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Time")
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.onDateTimeChanged(System.currentTimeMillis()) },
                                label = { Text("Now") }
                            )
                            if (state.exifDateTimeMillis != null) {
                                FilterChip(
                                    selected = state.dateTimeMillis == state.exifDateTimeMillis,
                                    onClick = { viewModel.onDateTimeChanged(state.exifDateTimeMillis) },
                                    label = { Text("Photo EXIF") }
                                )
                            }
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.onDateTimeChanged(state.dateTimeMillis - 3_600_000L) },
                                label = { Text("-1 hr") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.onDateTimeChanged(state.dateTimeMillis + 3_600_000L) },
                                label = { Text("+1 hr") }
                            )
                        }

                        OutlinedTextField(
                            value = state.timezoneOffset,
                            onValueChange = viewModel::onTimezoneOffsetChanged,
                            label = { Text("Timezone (e.g. GMT +05:30)") },
                            singleLine = true,
                            enabled = !state.useCustomDateTimeText,
                            modifier = Modifier.fillMaxWidth()
                        )

                        SwitchRow(
                            label = "Raw custom date/time text",
                            checked = state.useCustomDateTimeText,
                            onCheckedChange = viewModel::onUseCustomDateTimeChanged,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (state.useCustomDateTimeText) {
                            OutlinedTextField(
                                value = state.customDateTimeText,
                                onValueChange = viewModel::onCustomDateTimeTextChanged,
                                label = { Text("Custom Timestamp") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    2 -> {
                        OutlinedTextField(
                            value = state.badgeText,
                            onValueChange = viewModel::onBadgeTextChanged,
                            label = { Text("Top-Right Watermark Text") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SwitchRow(
                                label = "Watermark Icon",
                                checked = state.showBadgeIcon,
                                onCheckedChange = viewModel::onShowBadgeIconChanged
                            )
                            SwitchRow(
                                label = "Show Badge",
                                checked = state.showBadge,
                                onCheckedChange = viewModel::onShowBadgeChanged
                            )
                        }

                        HorizontalDivider()

                        SwitchRow(
                            label = "Show Map Thumbnail",
                            checked = state.showMapThumbnail,
                            onCheckedChange = viewModel::onShowMapThumbnailChanged,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (state.showMapThumbnail) {
                            Text("Map Zoom: ${state.mapZoom.roundToInt()}")
                            Slider(
                                value = state.mapZoom.toFloat(),
                                onValueChange = { viewModel.onMapZoomChanged(it.toDouble()) },
                                valueRange = 10f..19f
                            )

                            Text("Map Label", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MapAttribution.entries.forEach { attr ->
                                    FilterChip(
                                        selected = state.mapAttribution == attr,
                                        onClick = { viewModel.onMapAttributionChanged(attr) },
                                        label = { Text(attr.label) }
                                    )
                                }
                            }
                            if (state.mapAttribution == MapAttribution.CUSTOM) {
                                OutlinedTextField(
                                    value = state.customAttributionText,
                                    onValueChange = viewModel::onCustomAttributionTextChanged,
                                    label = { Text("Custom Map Label") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        HorizontalDivider()

                        Text("Stamp Scale: ${(state.stampScale * 100).roundToInt()}%")
                        Slider(
                            value = state.stampScale,
                            onValueChange = viewModel::onStampScaleChanged,
                            valueRange = 0.70f..1.30f
                        )

                        Text("Card Opacity: ${(state.cardOpacity * 100).roundToInt()}%")
                        Slider(
                            value = state.cardOpacity,
                            onValueChange = viewModel::onCardOpacityChanged,
                            valueRange = 0f..1f
                        )

                        Text("Corner Radius: ${state.cornerRadiusDp.roundToInt()}dp")
                        Slider(
                            value = state.cornerRadiusDp,
                            onValueChange = viewModel::onCornerRadiusChanged,
                            valueRange = 0f..16f
                        )

                        Text("Placement", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StampPosition.entries.forEach { pos ->
                                FilterChip(
                                    selected = state.stampPosition == pos,
                                    onClick = { viewModel.onStampPositionChanged(pos) },
                                    label = { Text(pos.label) }
                                )
                            }
                        }

                        HorizontalDivider()

                        Text("Export JPEG Quality: ${state.jpegQuality}%")
                        Slider(
                            value = state.jpegQuality.toFloat(),
                            onValueChange = { viewModel.onJpegQualityChanged(it.roundToInt()) },
                            valueRange = 75f..100f
                        )

                        OutlinedTextField(
                            value = state.filenamePrefix,
                            onValueChange = viewModel::onFilenamePrefixChanged,
                            label = { Text("Export Filename Prefix") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Done")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = state.dateTimeMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = datePickerState.selectedDateMillis
                        if (picked != null) {
                            val currentCal = Calendar.getInstance().apply { timeInMillis = state.dateTimeMillis }
                            val pickedCal = Calendar.getInstance().apply { timeInMillis = picked }
                            currentCal.set(
                                pickedCal.get(Calendar.YEAR),
                                pickedCal.get(Calendar.MONTH),
                                pickedCal.get(Calendar.DAY_OF_MONTH)
                            )
                            viewModel.onDateTimeChanged(currentCal.timeInMillis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val cal = Calendar.getInstance().apply { timeInMillis = state.dateTimeMillis }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        cal.set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                        cal.set(Calendar.MINUTE, timePickerState.minute)
                        viewModel.onDateTimeChanged(cal.timeInMillis)
                        showTimePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            },
            text = {
                TimePicker(state = timePickerState)
            }
        )
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

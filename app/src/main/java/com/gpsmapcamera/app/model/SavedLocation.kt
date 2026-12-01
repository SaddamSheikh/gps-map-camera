package com.gpsmapcamera.app.model

import java.util.UUID

data class SavedLocation(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val headerTitle: String,
    val countryFlag: String,
    val plusCode: String,
    val fullAddress: String,
    val mapZoom: Double,
    val mapLayerName: String
)

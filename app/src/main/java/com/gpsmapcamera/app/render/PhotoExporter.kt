package com.gpsmapcamera.app.render

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.gpsmapcamera.app.map.MapThumbnailRenderer
import com.gpsmapcamera.app.model.StampUiState
import com.gpsmapcamera.app.util.ExifHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object PhotoExporter {

    suspend fun exportStampedPhoto(
        context: Context,
        state: StampUiState
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val photoUri = state.photoUri
                ?: error("Please select a photo first.")

            val fullResBitmap = ExifHelper.decodeOrientedBitmap(context, photoUri, maxDimension = null)
                ?: error("Could not decode the selected image.")

            // Ensure we have an up-to-date map thumbnail if enabled
            val effectiveState = if (state.showMapThumbnail && state.mapThumbnailBitmap == null) {
                val thumb = MapThumbnailRenderer.renderThumbnail(
                    latitude = state.latitude,
                    longitude = state.longitude,
                    zoom = state.mapZoom,
                    layer = state.mapLayer,
                    context = context
                )
                state.copy(mapThumbnailBitmap = thumb)
            } else {
                state
            }

            val stampedBitmap = StampCanvasRenderer.renderStampedBitmap(
                source = fullResBitmap,
                state = effectiveState,
                assets = context.assets,
                resources = context.resources
            )
            if (stampedBitmap !== fullResBitmap) {
                fullResBitmap.recycle()
            }

            val safePrefix = state.filenamePrefix
                .trim()
                .replace(Regex("[^A-Za-z0-9_\\-]"), "_")
                .ifBlank { "GPSMapCamera" }
            val fileName = "${safePrefix}_${System.currentTimeMillis()}.jpg"
            val tempFile = File(context.cacheDir, fileName)
            try {
                FileOutputStream(tempFile).use { out ->
                    stampedBitmap.compress(Bitmap.CompressFormat.JPEG, state.jpegQuality.coerceIn(75, 100), out)
                }
                stampedBitmap.recycle()

                // Write edited GPS coordinates and timestamp into EXIF before publishing
                ExifHelper.writeStampExif(
                    file = tempFile,
                    latitude = state.latitude,
                    longitude = state.longitude,
                    dateTimeMillis = state.dateTimeMillis
                )

                val resolver = context.contentResolver
                val contentValues = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_PICTURES}/GPSMapCamera"
                        )
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }

                val savedUri = resolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    contentValues
                ) ?: error("Failed to create MediaStore entry.")

                resolver.openOutputStream(savedUri)?.use { outputStream ->
                    tempFile.inputStream().use { inputStream ->
                        inputStream.copyTo(outputStream)
                    }
                } ?: error("Failed to write image to MediaStore.")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val doneValues = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    resolver.update(savedUri, doneValues, null, null)
                }

                savedUri
            } finally {
                tempFile.delete()
            }
        }
    }
}

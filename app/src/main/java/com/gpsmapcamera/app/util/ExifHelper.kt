package com.gpsmapcamera.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExifMetadata(
    val latitude: Double?,
    val longitude: Double?,
    val dateTimeMillis: Long?
)

object ExifHelper {

    fun readMetadata(context: Context, uri: Uri): ExifMetadata {
        return try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val exif = ExifInterface(inputStream)
                val latLong = exif.latLong
                val dateTimeStr = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                val parsedMillis = parseExifDate(dateTimeStr)
                ExifMetadata(
                    latitude = latLong?.getOrNull(0),
                    longitude = latLong?.getOrNull(1),
                    dateTimeMillis = parsedMillis
                )
            } ?: ExifMetadata(null, null, null)
        } catch (_: Exception) {
            ExifMetadata(null, null, null)
        }
    }

    fun decodeOrientedBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int? = null
    ): Bitmap? {
        val resolver = context.contentResolver
        val orientation = try {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val options = BitmapFactory.Options().apply {
            inMutable = maxDimension == null
        }
        if (maxDimension != null) {
            options.inJustDecodeBounds = true
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
            options.inSampleSize = calculateInSampleSize(
                options.outWidth,
                options.outHeight,
                maxDimension,
                maxDimension
            )
            options.inJustDecodeBounds = false
        }

        val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: return null

        return applyExifOrientation(rawBitmap, orientation)
    }

    fun writeStampExif(
        file: File,
        latitude: Double,
        longitude: Double,
        dateTimeMillis: Long
    ) {
        val exif = ExifInterface(file.absolutePath)
        exif.setLatLong(latitude, longitude)
        val formatted = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
            .format(Date(dateTimeMillis))
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, formatted)
        exif.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, formatted)
        exif.setAttribute(ExifInterface.TAG_DATETIME, formatted)
        exif.saveAttributes()
    }

    private fun parseExifDate(dateStr: String?): Long? {
        if (dateStr.isNullOrBlank()) return null
        return try {
            SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).parse(dateStr)?.time
        } catch (_: Exception) {
            null
        }
    }

    private fun calculateInSampleSize(
        width: Int,
        height: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) {
            bitmap.recycle()
        }
        return rotated
    }
}

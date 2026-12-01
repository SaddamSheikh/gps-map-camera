package com.gpsmapcamera.app.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.gpsmapcamera.app.model.MapLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Renders an exact centered square map thumbnail around (latitude, longitude)
 * at the given zoom level by stitching Web Mercator 256px tiles.
 */
object MapThumbnailRenderer {

    private const val TILE_SIZE = 256
    private const val OUTPUT_SIZE = 320

    @Volatile
    private var cachedClient: OkHttpClient? = null

    private fun getClient(context: Context?): OkHttpClient {
        cachedClient?.let { return it }
        return synchronized(this) {
            cachedClient ?: OkHttpClient.Builder()
                .apply {
                    if (context != null) {
                        cache(Cache(File(context.cacheDir, "map_tile_cache"), 40L * 1024L * 1024L))
                    }
                }
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .build()
                .also { cachedClient = it }
        }
    }

    suspend fun renderThumbnail(
        latitude: Double,
        longitude: Double,
        zoom: Double,
        layer: MapLayer,
        context: Context? = null
    ): Bitmap? = withContext(Dispatchers.IO) {
        val z = zoom.roundToInt().coerceIn(2, 19)
        val n = 1 shl z

        val latRad = Math.toRadians(latitude.coerceIn(-85.0511, 85.0511))
        val exactTileX = (longitude + 180.0) / 360.0 * n
        val exactTileY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n

        val centerPixelX = exactTileX * TILE_SIZE
        val centerPixelY = exactTileY * TILE_SIZE

        val halfOut = OUTPUT_SIZE / 2.0
        val minTileX = floor((centerPixelX - halfOut) / TILE_SIZE).toInt()
        val maxTileX = floor((centerPixelX + halfOut) / TILE_SIZE).toInt()
        val minTileY = floor((centerPixelY - halfOut) / TILE_SIZE).toInt()
        val maxTileY = floor((centerPixelY + halfOut) / TILE_SIZE).toInt()

        val result = Bitmap.createBitmap(OUTPUT_SIZE, OUTPUT_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(Color.rgb(34, 42, 34))

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val tileCoords = buildList {
            for (ty in minTileY..maxTileY) {
                for (tx in minTileX..maxTileX) {
                    if (ty in 0 until n) {
                        val wrappedX = ((tx % n) + n) % n
                        add(Triple(tx, ty, wrappedX))
                    }
                }
            }
        }

        val client = getClient(context)
        val baseBitmaps = tileCoords.map { (tx, ty, wrappedX) ->
            async {
                val url = baseTileUrl(layer, z, wrappedX, ty)
                Triple(tx, ty, fetchBitmap(client, url))
            }
        }.awaitAll()

        for ((tx, ty, bmp) in baseBitmaps) {
            if (bmp != null) {
                val left = (tx * TILE_SIZE - (centerPixelX - halfOut)).toFloat()
                val top = (ty * TILE_SIZE - (centerPixelY - halfOut)).toFloat()
                canvas.drawBitmap(bmp, left, top, paint)
                bmp.recycle()
            }
        }

        if (layer == MapLayer.HYBRID) {
            val labelBitmaps = tileCoords.map { (tx, ty, wrappedX) ->
                async {
                    val url = "https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/$z/$ty/$wrappedX"
                    Triple(tx, ty, fetchBitmap(client, url))
                }
            }.awaitAll()

            for ((tx, ty, bmp) in labelBitmaps) {
                if (bmp != null) {
                    val left = (tx * TILE_SIZE - (centerPixelX - halfOut)).toFloat()
                    val top = (ty * TILE_SIZE - (centerPixelY - halfOut)).toFloat()
                    canvas.drawBitmap(bmp, left, top, paint)
                    bmp.recycle()
                }
            }
        }

        result
    }

    private fun baseTileUrl(layer: MapLayer, z: Int, x: Int, y: Int): String {
        return when (layer) {
            MapLayer.SATELLITE, MapLayer.HYBRID ->
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
            MapLayer.STANDARD ->
                "https://tile.openstreetmap.org/$z/$x/$y.png"
        }
    }

    private fun fetchBitmap(client: OkHttpClient, url: String): Bitmap? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", MapTileSources.USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.byteStream()?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}

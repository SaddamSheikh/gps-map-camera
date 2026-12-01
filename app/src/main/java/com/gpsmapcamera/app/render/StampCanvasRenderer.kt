package com.gpsmapcamera.app.render

import android.content.res.AssetManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.gpsmapcamera.app.R
import com.gpsmapcamera.app.model.MapAttribution
import com.gpsmapcamera.app.model.StampPosition
import com.gpsmapcamera.app.model.StampUiState
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Renders the GPS Map Camera stamp directly onto a full-resolution mutable Bitmap
 * using android.graphics.Canvas and StaticLayout for crisp multi-line text wrapping.
 */
object StampCanvasRenderer {

    fun renderStampedBitmap(
        source: Bitmap,
        state: StampUiState,
        assets: AssetManager? = null,
        resources: Resources? = null
    ): Bitmap {
        val output = if (source.isMutable && source.config == Bitmap.Config.ARGB_8888) {
            source
        } else {
            source.copy(Bitmap.Config.ARGB_8888, true)
        }
        val canvas = Canvas(output)

        val robotoRegular = try {
            assets?.let { Typeface.createFromAsset(it, "fonts/sfuitext_regular.otf") }
        } catch (_: Exception) {
            null
        } ?: Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

        val robotoMedium = robotoRegular

        // 1080px reference width -> 540 logical dp units (1dp = 2.0px on 1080px)
        val baseUnit = output.width / 540f
        val unit = baseUnit * state.stampScale

        val outerMargin = 14f * unit
        val gap = 8f * unit
        val cardHPad = 10f * unit
        val cardVPad = 7f * unit
        val cardRadius = state.cornerRadiusDp * unit
        val mapRadius = 4f * unit

        val totalContentWidth = output.width - (outerMargin * 2f)

        // Target compact card height (~27% of content width) so long addresses shrink body text instead of inflating stamp size
        val targetCardHeight = totalContentWidth * 0.27f
        val provisionalMapSize = if (state.showMapThumbnail) targetCardHeight else 0f
        val provisionalCardWidth = if (state.showMapThumbnail) {
            totalContentWidth - provisionalMapSize - gap
        } else {
            totalContentWidth
        }

        val textAreaWidth = (provisionalCardWidth - cardHPad * 2f).coerceAtLeast(40f).roundToInt()

        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 21.75f * unit
            typeface = robotoRegular
        }
        val headerWithFlag = buildString {
            append(state.headerTitle)
            if (state.showFlag && state.countryFlag.isNotBlank()) {
                if (isNotEmpty()) append("  ")
                append(state.countryFlag)
            }
        }
        val headerLayout = if (headerWithFlag.isNotBlank()) {
            buildLayout(headerWithFlag, headerPaint, textAreaWidth)
        } else {
            null
        }

        var bodySize = 14.32f
        lateinit var bodyPaint: TextPaint
        lateinit var layouts: List<Pair<StaticLayout, Float>>
        var totalTextHeight = 0f

        while (true) {
            val scaleRatio = bodySize / 14.32f
            val lineSpacingSmall = (1.5f * scaleRatio) * unit
            bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F2F2F2")
                textSize = bodySize * unit
                typeface = robotoRegular
            }
            layouts = buildList {
                if (headerLayout != null) {
                    add(headerLayout to (2f * scaleRatio) * unit)
                }
                if (state.formattedAddressLine.isNotBlank()) {
                    add(buildLayout(state.formattedAddressLine, bodyPaint, textAreaWidth) to lineSpacingSmall)
                }
                add(buildLayout(state.formattedCoordinates, bodyPaint, textAreaWidth) to lineSpacingSmall)
                add(buildLayout(state.formattedTimestamp, bodyPaint, textAreaWidth) to lineSpacingSmall)
                if (state.showNoteLine && state.formattedNoteLine.isNotBlank()) {
                    add(buildLayout(state.formattedNoteLine, bodyPaint, textAreaWidth) to 0f)
                }
            }
            totalTextHeight = layouts.foldIndexed(0f) { index, acc, (layout, spacingAfter) ->
                acc + layout.height + if (index < layouts.lastIndex) spacingAfter else 0f
            }
            if (totalTextHeight + cardVPad * 2f <= targetCardHeight || bodySize <= 8.5f) {
                break
            }
            bodySize -= 0.6f
        }

        val cardHeight = maxOf(totalTextHeight + cardVPad * 2f, targetCardHeight)
        val maxMapSize = totalContentWidth * 0.36f
        val mapSize = if (state.showMapThumbnail) min(cardHeight, maxMapSize) else 0f
        val cardWidth = if (state.showMapThumbnail) {
            totalContentWidth - mapSize - gap
        } else {
            totalContentWidth
        }

        val badgeHeight = if (state.showBadge) 18f * baseUnit else 0f
        val cardTop = when (state.stampPosition) {
            StampPosition.BOTTOM -> output.height - outerMargin - cardHeight
            StampPosition.TOP -> outerMargin + if (state.showBadge) badgeHeight else 0f
        }

        val mapLeft = outerMargin
        val cardLeft = if (state.showMapThumbnail) mapLeft + mapSize + gap else outerMargin
        val cardRight = cardLeft + cardWidth
        val cardBottom = cardTop + cardHeight

        // 1. Draw Top-Right Connected Branding Tab (fixed size relative to image width)
        val hasBadge = state.showBadge && state.badgeText.isNotBlank()
        if (hasBadge) {
            drawBrandingBadge(
                canvas = canvas,
                badgeText = state.badgeText,
                showIcon = state.showBadgeIcon,
                rightEdge = cardRight,
                bottomEdge = cardTop,
                cardOpacity = state.cardOpacity.coerceAtLeast(0.72f),
                typeface = robotoRegular,
                resources = resources,
                unit = baseUnit
            )
        }

        // 2. Draw Left 1:1 Satellite Map Thumbnail
        if (state.showMapThumbnail) {
            val mapTop = cardTop + (cardHeight - mapSize) / 2f
            drawMapThumbnail(
                canvas = canvas,
                thumbnail = state.mapThumbnailBitmap,
                left = mapLeft,
                top = mapTop,
                size = mapSize,
                radius = mapRadius,
                mapAttribution = state.mapAttribution,
                attribution = state.resolvedAttributionText,
                attrTypeface = robotoMedium,
                resources = resources,
                unit = unit
            )
        }

        // 3. Draw Right Translucent Info Card (square top-right corner when badge is attached)
        val cardAlpha = (state.cardOpacity.coerceIn(0f, 1f) * 255f).roundToInt()
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(cardAlpha, 0x16, 0x16, 0x16)
            style = Paint.Style.FILL
        }
        val topRightRadius = if (hasBadge) 0f else cardRadius
        val cardPath = Path().apply {
            addRoundRect(
                RectF(cardLeft, cardTop, cardRight, cardBottom),
                floatArrayOf(
                    cardRadius, cardRadius,
                    topRightRadius, topRightRadius,
                    cardRadius, cardRadius,
                    cardRadius, cardRadius
                ),
                Path.Direction.CW
            )
        }
        canvas.drawPath(cardPath, cardPaint)

        // 4. Draw Text Lines inside Card
        var currentY = cardTop + cardVPad
        val textLeft = cardLeft + cardHPad
        layouts.forEachIndexed { index, (layout, spacingAfter) ->
            canvas.save()
            canvas.translate(textLeft, currentY)
            layout.draw(canvas)
            canvas.restore()
            currentY += layout.height + if (index < layouts.lastIndex) spacingAfter else 0f
        }

        return output
    }

    private fun buildLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.05f)
            .setIncludePad(false)
            .build()
    }

    private fun drawBrandingBadge(
        canvas: Canvas,
        badgeText: String,
        showIcon: Boolean,
        rightEdge: Float,
        bottomEdge: Float,
        cardOpacity: Float,
        typeface: Typeface,
        resources: Resources?,
        unit: Float
    ) {
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F0F0F0")
            textSize = 9.80f * unit
            this.typeface = typeface
        }
        val hPad = 5.5f * unit
        val vPad = 3.2f * unit
        val iconSize = if (showIcon) 11f * unit else 0f
        val iconGap = if (showIcon) 4f * unit else 0f
        val textWidth = textPaint.measureText(badgeText)
        val badgeWidth = hPad * 2f + iconSize + iconGap + textWidth
        val badgeHeight = vPad * 2f + 11.3f * unit

        val left = rightEdge - badgeWidth
        val top = bottomEdge - badgeHeight
        val radius = 4f * unit

        val alpha = (cardOpacity.coerceIn(0f, 1f) * 255f).roundToInt()
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alpha, 0x16, 0x16, 0x16)
        }
        val tabPath = Path().apply {
            addRoundRect(
                RectF(left, top, rightEdge, bottomEdge),
                floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f),
                Path.Direction.CW
            )
        }
        canvas.drawPath(tabPath, bgPaint)

        if (showIcon) {
            val iconLeft = left + hPad
            val iconTop = top + (badgeHeight - iconSize) / 2f
            val logoBitmap = resources?.let { BitmapFactory.decodeResource(it, R.drawable.gps_map_camera_logo) }
            if (logoBitmap != null) {
                val iconRect = RectF(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize)
                canvas.save()
                val clip = Path().apply { addRoundRect(iconRect, 2f * unit, 2f * unit, Path.Direction.CW) }
                canvas.clipPath(clip)
                canvas.drawBitmap(logoBitmap, null, iconRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                canvas.restore()
                logoBitmap.recycle()
            } else {
                drawMiniCameraMapIcon(canvas, iconLeft, iconTop, iconSize)
            }
        }

        val fontMetrics = textPaint.fontMetrics
        val baseline = top + badgeHeight / 2f - (fontMetrics.ascent + fontMetrics.descent) / 2f
        canvas.drawText(badgeText, left + hPad + iconSize + iconGap, baseline, textPaint)
    }

    private fun drawMiniCameraMapIcon(canvas: Canvas, left: Float, top: Float, size: Float) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2B6CB0")
        }
        val radius = size * 0.2f
        canvas.drawRoundRect(RectF(left, top, left + size, top + size), radius, radius, bgPaint)

        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#48BB78")
        }
        canvas.drawCircle(left + size * 0.5f, top + size * 0.5f, size * 0.3f, circlePaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        }
        canvas.drawCircle(left + size * 0.5f, top + size * 0.5f, size * 0.12f, dotPaint)
    }

    private fun drawMapThumbnail(
        canvas: Canvas,
        thumbnail: Bitmap?,
        left: Float,
        top: Float,
        size: Float,
        radius: Float,
        mapAttribution: MapAttribution,
        attribution: String?,
        attrTypeface: Typeface,
        resources: Resources?,
        unit: Float
    ) {
        val rect = RectF(left, top, left + size, top + size)
        canvas.save()
        val clipPath = Path().apply {
            addRoundRect(rect, radius, radius, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)

        if (thumbnail != null) {
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(thumbnail, null, rect, imgPaint)
        } else {
            val fallbackPaint = Paint().apply { color = Color.parseColor("#2C3E2D") }
            canvas.drawRect(rect, fallbackPaint)
        }

        // Draw centered red map pin whose tip points to exact center
        val cx = left + size / 2f
        val cy = top + size / 2f
        drawRedMapPin(canvas, cx, cy, 21f * unit)

        // Draw bottom-center Google logo or attribution text
        if (mapAttribution == MapAttribution.GOOGLE && resources != null) {
            val googleLogo = BitmapFactory.decodeResource(resources, R.drawable.google_map_logo)
            if (googleLogo != null) {
                val targetWidth = size * 0.82f
                val aspect = googleLogo.height.toFloat() / googleLogo.width.coerceAtLeast(1).toFloat()
                val targetHeight = targetWidth * aspect
                val logoLeft = left + (size - targetWidth) / 2f
                val logoTop = top + size - 6f * unit - targetHeight
                canvas.drawBitmap(
                    googleLogo,
                    null,
                    RectF(logoLeft, logoTop, logoLeft + targetWidth, logoTop + targetHeight),
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                )
                googleLogo.recycle()
            }
        } else if (!attribution.isNullOrBlank()) {
            val attrX = left + 5f * unit
            val attrY = top + size - 5f * unit
            val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(220, 0, 0, 0)
                textSize = 22.90f * unit
                typeface = attrTypeface
                style = Paint.Style.STROKE
                strokeWidth = 2.6f * unit
                strokeJoin = Paint.Join.ROUND
            }
            val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 22.90f * unit
                typeface = attrTypeface
                style = Paint.Style.FILL
            }
            canvas.drawText(attribution, attrX, attrY, strokePaint)
            canvas.drawText(attribution, attrX, attrY, fillPaint)
        }

        canvas.restore()
    }

    private fun drawRedMapPin(canvas: Canvas, tipX: Float, tipY: Float, pinHeight: Float) {
        val headRadius = pinHeight * 0.34f
        val headCenterY = tipY - pinHeight + headRadius

        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E53935")
            style = Paint.Style.FILL
            setShadowLayer(pinHeight * 0.12f, 0f, pinHeight * 0.08f, Color.argb(140, 0, 0, 0))
        }

        val path = Path().apply {
            moveTo(tipX, tipY)
            cubicTo(
                tipX - headRadius * 0.35f, tipY - pinHeight * 0.35f,
                tipX - headRadius, headCenterY + headRadius * 0.45f,
                tipX - headRadius, headCenterY
            )
            arcTo(
                RectF(
                    tipX - headRadius,
                    headCenterY - headRadius,
                    tipX + headRadius,
                    headCenterY + headRadius
                ),
                180f,
                180f,
                false
            )
            cubicTo(
                tipX + headRadius, headCenterY + headRadius * 0.45f,
                tipX + headRadius * 0.35f, tipY - pinHeight * 0.35f,
                tipX, tipY
            )
            close()
        }
        canvas.drawPath(path, pinPaint)

        val innerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7F0000")
            style = Paint.Style.FILL
        }
        canvas.drawCircle(tipX, headCenterY, headRadius * 0.36f, innerDotPaint)
    }
}

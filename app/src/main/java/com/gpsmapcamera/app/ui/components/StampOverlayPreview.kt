package com.gpsmapcamera.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gpsmapcamera.app.R
import com.gpsmapcamera.app.model.MapAttribution
import com.gpsmapcamera.app.model.StampPosition
import com.gpsmapcamera.app.model.StampUiState

/**
 * Live Jetpack Compose preview of the GPS Map Camera stamp.
 * Uses the exact same proportional unit system (maxWidth / 432f * stampScale)
 * as StampCanvasRenderer so the preview matches the exported JPEG 1:1.
 */
@Composable
fun StampOverlayPreview(
    state: StampUiState,
    onStampClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val context = LocalContext.current
        val robotoFamily = remember(context) {
            FontFamily(
                Font("fonts/sfuitext_regular.otf", context.assets, FontWeight.Normal),
                Font("fonts/sfuitext_regular.otf", context.assets, FontWeight.Medium)
            )
        }
        val containerWidth = maxWidth
        val density = LocalDensity.current
        val baseUnitPx = with(density) { containerWidth.toPx() / 540f }
        val unitPx = baseUnitPx * state.stampScale
        fun u(value: Float): Dp = with(density) { (value * unitPx).toDp() }
        fun baseU(value: Float): Dp = with(density) { (value * baseUnitPx).toDp() }
        fun spU(value: Float) = with(density) { (value * unitPx).toSp() }
        fun baseSpU(value: Float) = with(density) { (value * baseUnitPx).toSp() }

        val outerMargin = u(14f)
        val gap = u(8f)
        val cardHPad = u(10f)
        val cardVPad = u(7f)
        val cardRadius = u(state.cornerRadiusDp)
        val mapRadius = u(4f)

        val totalContentWidthPx = with(density) { (containerWidth - outerMargin * 2).toPx() }
        val targetCardHeightPx = totalContentWidthPx * 0.27f
        val provisionalMapPx = if (state.showMapThumbnail) targetCardHeightPx else 0f
        val provisionalCardWidthPx = if (state.showMapThumbnail) {
            totalContentWidthPx - provisionalMapPx - with(density) { gap.toPx() }
        } else {
            totalContentWidthPx
        }
        val textAreaWidthPx = (provisionalCardWidthPx - with(density) { (cardHPad * 2).toPx() })
            .coerceAtLeast(40f)
            .toInt()

        val headerWithFlag = buildString {
            append(state.headerTitle)
            if (state.showFlag && state.countryFlag.isNotBlank()) {
                if (isNotEmpty()) append("  ")
                append(state.countryFlag)
            }
        }

        val textMeasurer = rememberTextMeasurer()
        val bodyFontSize = remember(
            headerWithFlag,
            state.formattedAddressLine,
            state.formattedCoordinates,
            state.formattedTimestamp,
            state.formattedNoteLine,
            state.showNoteLine,
            textAreaWidthPx,
            unitPx
        ) {
            val headerHeightPx = if (headerWithFlag.isNotBlank()) {
                textMeasurer.measure(
                    text = headerWithFlag,
                    style = TextStyle(
                        fontFamily = robotoFamily,
                        fontSize = spU(21.75f),
                        fontWeight = FontWeight.Normal,
                        lineHeight = spU(25.77f)
                    ),
                    constraints = Constraints(maxWidth = textAreaWidthPx)
                ).size.height
            } else {
                0
            }

            var candidate = 14.32f
            val cardVPadTotalPx = with(density) { (cardVPad * 2).toPx() }
            while (candidate > 8.5f) {
                val ratio = candidate / 14.32f
                val bodyStyle = TextStyle(
                    fontFamily = robotoFamily,
                    fontSize = spU(candidate),
                    fontWeight = FontWeight.Normal,
                    lineHeight = spU(17.75f * ratio)
                )
                val linesToMeasure = buildList {
                    if (state.formattedAddressLine.isNotBlank()) add(state.formattedAddressLine)
                    add(state.formattedCoordinates)
                    add(state.formattedTimestamp)
                    if (state.showNoteLine && state.formattedNoteLine.isNotBlank()) add(state.formattedNoteLine)
                }
                val bodyHeightPx = linesToMeasure.sumOf { line ->
                    textMeasurer.measure(
                        text = line,
                        style = bodyStyle,
                        constraints = Constraints(maxWidth = textAreaWidthPx)
                    ).size.height
                }
                val spacingPx = (linesToMeasure.size * 1.5f * ratio + if (headerHeightPx > 0) 2f * ratio else 0f) * unitPx
                if (headerHeightPx + bodyHeightPx + spacingPx + cardVPadTotalPx <= targetCardHeightPx) {
                    break
                }
                candidate -= 0.6f
            }
            candidate
        }
        val bodyRatio = bodyFontSize / 14.32f

        val alignment = if (state.stampPosition == StampPosition.BOTTOM) {
            Alignment.BottomCenter
        } else {
            Alignment.TopCenter
        }

        Column(
            modifier = Modifier
                .align(alignment)
                .fillMaxWidth()
                .padding(outerMargin)
                .clickable(onClick = onStampClick),
            horizontalAlignment = Alignment.End
        ) {
            if (state.showBadge && state.badgeText.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .clip(
                            RoundedCornerShape(
                                topStart = baseU(4f),
                                topEnd = baseU(4f),
                                bottomStart = 0.dp,
                                bottomEnd = 0.dp
                            )
                        )
                        .background(Color(0xFF161616).copy(alpha = state.cardOpacity.coerceAtLeast(0.72f)))
                        .padding(horizontal = baseU(5.5f), vertical = baseU(3.2f)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.showBadgeIcon) {
                        Image(
                            painter = painterResource(id = R.drawable.gps_map_camera_logo),
                            contentDescription = "GPS Map Camera Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(baseU(11f))
                                .clip(RoundedCornerShape(baseU(2f)))
                        )
                        Spacer(modifier = Modifier.width(baseU(4f)))
                    }
                    Text(
                        text = state.badgeText,
                        color = Color(0xFFF0F0F0),
                        fontFamily = robotoFamily,
                        fontSize = baseSpU(9.80f),
                        fontWeight = FontWeight.Normal,
                        lineHeight = baseSpU(11.3f)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.showMapThumbnail) {
                    val maxMapSize = (containerWidth - outerMargin * 2) * 0.36f
                    Box(
                        modifier = Modifier
                            .sizeIn(maxWidth = maxMapSize, maxHeight = maxMapSize)
                            .fillMaxHeight()
                            .aspectRatio(1f, matchHeightConstraintsFirst = true)
                            .clip(RoundedCornerShape(mapRadius))
                            .background(Color(0xFF2C3E2D))
                    ) {
                        val thumb = state.mapThumbnailBitmap
                        if (thumb != null) {
                            Image(
                                bitmap = thumb.asImageBitmap(),
                                contentDescription = "Satellite map thumbnail",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Centered red map pin whose tip points to exact center
                        RedMapPinOverlay(
                            pinHeight = u(21f),
                            modifier = Modifier.align(Alignment.Center)
                        )

                        if (state.mapAttribution == MapAttribution.GOOGLE) {
                            Image(
                                painter = painterResource(id = R.drawable.google_map_logo),
                                contentDescription = "Google",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = u(6f))
                                    .fillMaxWidth(0.82f)
                            )
                        } else {
                            val attribution = state.resolvedAttributionText
                            if (!attribution.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(start = u(5f), bottom = u(2f))
                                ) {
                                    // Crisp dark outline behind attribution text
                                    val outlineOffsets = listOf(
                                        Offset(-1.5f, -1.5f), Offset(1.5f, -1.5f),
                                        Offset(-1.5f, 1.5f), Offset(1.5f, 1.5f)
                                    )
                                    outlineOffsets.forEach { off ->
                                        Text(
                                            text = attribution,
                                            style = TextStyle(
                                                color = Color.Black.copy(alpha = 0.85f),
                                                fontFamily = robotoFamily,
                                                fontSize = spU(22.90f),
                                                fontWeight = FontWeight.Medium
                                            ),
                                            modifier = Modifier.offset(
                                                x = with(density) { off.x.toDp() },
                                                y = with(density) { off.y.toDp() }
                                            )
                                        )
                                    }
                                    Text(
                                        text = attribution,
                                        style = TextStyle(
                                            color = Color.White,
                                            fontFamily = robotoFamily,
                                            fontSize = spU(22.90f),
                                            fontWeight = FontWeight.Medium
                                        )
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(gap))
                }

                // Right Translucent Info Card
                val topRightCardRadius = if (state.showBadge && state.badgeText.isNotBlank()) 0.dp else cardRadius
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(
                            RoundedCornerShape(
                                topStart = cardRadius,
                                topEnd = topRightCardRadius,
                                bottomStart = cardRadius,
                                bottomEnd = cardRadius
                            )
                        )
                        .background(Color(0xFF161616).copy(alpha = state.cardOpacity))
                        .padding(horizontal = cardHPad, vertical = cardVPad),
                    verticalArrangement = Arrangement.spacedBy(u(1.5f * bodyRatio), Alignment.CenterVertically)
                ) {
                    if (headerWithFlag.isNotBlank()) {
                        Text(
                            text = headerWithFlag,
                            color = Color.White,
                            fontFamily = robotoFamily,
                            fontSize = spU(21.75f),
                            fontWeight = FontWeight.Normal,
                            lineHeight = spU(25.77f)
                        )
                    }
                    if (state.formattedAddressLine.isNotBlank()) {
                        Text(
                            text = state.formattedAddressLine,
                            color = Color(0xFFF2F2F2),
                            fontFamily = robotoFamily,
                            fontSize = spU(bodyFontSize),
                            fontWeight = FontWeight.Normal,
                            lineHeight = spU(17.75f * bodyRatio)
                        )
                    }
                    Text(
                        text = state.formattedCoordinates,
                        color = Color(0xFFF2F2F2),
                        fontFamily = robotoFamily,
                        fontSize = spU(bodyFontSize),
                        fontWeight = FontWeight.Normal,
                        lineHeight = spU(17.75f * bodyRatio)
                    )
                    Text(
                        text = state.formattedTimestamp,
                        color = Color(0xFFF2F2F2),
                        fontFamily = robotoFamily,
                        fontSize = spU(bodyFontSize),
                        fontWeight = FontWeight.Normal,
                        lineHeight = spU(17.75f * bodyRatio)
                    )
                    if (state.showNoteLine && state.formattedNoteLine.isNotBlank()) {
                        Text(
                            text = state.formattedNoteLine,
                            color = Color(0xFFF2F2F2),
                            fontFamily = robotoFamily,
                            fontSize = spU(bodyFontSize),
                            fontWeight = FontWeight.Normal,
                            lineHeight = spU(17.75f * bodyRatio)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniCameraMapBadgeIcon(size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val r = this.size.width * 0.2f
        drawRoundRect(
            color = Color(0xFF2B6CB0),
            cornerRadius = CornerRadius(r, r)
        )
        drawCircle(
            color = Color(0xFF48BB78),
            radius = this.size.width * 0.3f
        )
        drawCircle(
            color = Color.White,
            radius = this.size.width * 0.12f
        )
    }
}

@Composable
private fun RedMapPinOverlay(
    pinHeight: Dp,
    modifier: Modifier = Modifier
) {
    // Draw in a 2x-tall box where the bottom tip sits at the exact center of the parent
    Canvas(modifier = modifier.size(pinHeight * 2f)) {
        val tipX = size.width / 2f
        val tipY = size.height / 2f
        val h = pinHeight.toPx()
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
}

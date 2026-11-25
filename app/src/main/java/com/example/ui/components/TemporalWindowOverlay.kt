package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.HistoricalPhoto
import com.example.model.ProjectedArPin
import com.example.model.TemporalOverlayMode
import com.example.ui.theme.AmberBright
import com.example.ui.theme.ChronoCyan
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ParchmentInk
import com.example.ui.theme.SlateOptical
import com.example.ui.theme.TemporalAmber
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val SepiaColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 8f,
            0.349f, 0.686f, 0.168f, 0f, 2f,
            0.272f, 0.534f, 0.131f, 0f, -8f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

@Composable
fun CompassTapeHud(
    headingDegrees: Float,
    archiveBearings: List<Float>,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .clipToBounds()
    ) {
        val centerX = size.width / 2f
        val pixelsPerDegree = size.width / 96f
        val baselineY = size.height - 6.dp.toPx()

        // Horizontal optical rail
        drawLine(
            color = ChronoCyan.copy(alpha = 0.28f),
            start = Offset(0f, baselineY),
            end = Offset(size.width, baselineY),
            strokeWidth = 1.dp.toPx()
        )

        // Draw compass ticks every 5 degrees around current heading
        val baseTick = ((headingDegrees / 5f).roundToInt() * 5)
        for (offsetDeg in -55..55 step 5) {
            val tickDeg = baseTick + offsetDeg
            val delta = tickDeg - headingDegrees
            val x = centerX + delta * pixelsPerDegree
            if (x < -10f || x > size.width + 10f) continue

            val normalized = ((tickDeg % 360) + 360) % 360
            val isCardinal = normalized % 90 == 0
            val isMajor = normalized % 15 == 0
            val tickHeight = when {
                isCardinal -> 12.dp.toPx()
                isMajor -> 8.dp.toPx()
                else -> 4.dp.toPx()
            }
            val color = when {
                isCardinal -> TemporalAmber
                isMajor -> ChronoCyan.copy(alpha = 0.85f)
                else -> ParchmentInk.copy(alpha = 0.35f)
            }

            drawLine(
                color = color,
                start = Offset(x, baselineY),
                end = Offset(x, baselineY - tickHeight),
                strokeWidth = if (isCardinal) 2.dp.toPx() else 1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Draw amber diamond blips showing where surrounding historical archives lie
        archiveBearings.forEach { bearing ->
            var diff = (bearing - headingDegrees) % 360f
            if (diff > 180f) diff -= 360f
            if (diff < -180f) diff += 360f
            val x = (centerX + diff * pixelsPerDegree).coerceIn(8.dp.toPx(), size.width - 8.dp.toPx())
            val y = 8.dp.toPx()
            val r = 3.5.dp.toPx()
            val diamond = Path().apply {
                moveTo(x, y - r)
                lineTo(x + r, y)
                lineTo(x, y + r)
                lineTo(x - r, y)
                close()
            }
            drawPath(
                path = diamond,
                color = if (abs(diff) <= 12f) AmberBright else TemporalAmber.copy(alpha = 0.78f)
            )
        }

        // Center heading caret
        val caret = Path().apply {
            moveTo(centerX, baselineY + 1.dp.toPx())
            lineTo(centerX - 5.dp.toPx(), size.height)
            lineTo(centerX + 5.dp.toPx(), size.height)
            close()
        }
        drawPath(path = caret, color = ChronoCyan)
    }
}

@Composable
fun TemporalReticleAndPinsLayer(
    pins: List<ProjectedArPin>,
    lockedCenterPin: ProjectedArPin?,
    hasActiveOverlay: Boolean,
    onSelectPin: (HistoricalPhoto) -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "reticle_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        // Subtle optical framing brackets + center reticle when no overlay is open
        if (!hasActiveOverlay) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height * 0.45f
                val baseRadius = (minOf(size.width, size.height) * 0.16f) * pulseScale
                val ringColor = if (lockedCenterPin != null) TemporalAmber else ChronoCyan.copy(alpha = 0.5f)

                drawCircle(
                    color = ringColor.copy(alpha = 0.25f),
                    radius = baseRadius + 10.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )

                // Four segmented temporal aperture arcs
                val arcSize = Size(baseRadius * 2f, baseRadius * 2f)
                val arcTopLeft = Offset(cx - baseRadius, cy - baseRadius)
                listOf(15f, 105f, 195f, 285f).forEach { startAngle ->
                    drawArc(
                        color = ringColor,
                        startAngle = startAngle,
                        sweepAngle = 55f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Precision crosshair center ticks
                val crossLen = 8.dp.toPx()
                val gap = 5.dp.toPx()
                drawLine(ringColor, Offset(cx - gap - crossLen, cy), Offset(cx - gap, cy), 1.5.dp.toPx())
                drawLine(ringColor, Offset(cx + gap, cy), Offset(cx + gap + crossLen, cy), 1.5.dp.toPx())
                drawLine(ringColor, Offset(cx, cy - gap - crossLen), Offset(cx, cy - gap), 1.5.dp.toPx())
                drawLine(ringColor, Offset(cx, cy + gap), Offset(cx, cy + gap + crossLen), 1.5.dp.toPx())
            }

            // Floating AR Spatial Archive Pins
            pins.forEach { pin ->
                val pinWidthPx = with(density) { 156.dp.toPx() }
                val pinHeightPx = with(density) { 64.dp.toPx() }
                val offsetX = (pin.normalizedX * widthPx - pinWidthPx / 2f)
                    .roundToInt()
                    .coerceIn(12, (widthPx - pinWidthPx - 12).roundToInt().coerceAtLeast(12))
                val offsetY = (pin.normalizedY * heightPx - pinHeightPx / 2f)
                    .roundToInt()
                    .coerceIn(140, (heightPx - pinHeightPx - 220).roundToInt().coerceAtLeast(140))

                ArSpatialPinBadge(
                    pin = pin,
                    onClick = { onSelectPin(pin.photo) },
                    modifier = Modifier
                        .offset { IntOffset(offsetX, offsetY) }
                        .testTag("ar_pin_${pin.photo.id}")
                )
            }
        }
    }
}

@Composable
private fun ArSpatialPinBadge(
    pin: ProjectedArPin,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (pin.isInCenterLock) AmberBright else ChronoCyan.copy(alpha = 0.72f)
    val distanceText = pin.photo.distanceMeters?.let { meters ->
        if (meters < 1000) "${meters.roundToInt()}m" else "${"%.1f".format(meters / 1000.0)}km"
    } ?: pin.photo.source.badgeCode

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianVoid.copy(alpha = if (pin.isInCenterLock) 0.88f else 0.74f),
        border = BorderStroke(if (pin.isInCenterLock) 1.5.dp else 1.dp, borderColor),
        shadowElevation = if (pin.isInCenterLock) 10.dp else 4.dp,
        modifier = modifier
            .width(164.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(6.dp)
        ) {
            AsyncImage(
                model = pin.photo.thumbnailUrl,
                contentDescription = pin.photo.title,
                contentScale = ContentScale.Crop,
                colorFilter = SepiaColorFilter,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, TemporalAmber, CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = pin.photo.year?.toString() ?: "HIST",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberBright,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "· $distanceText",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChronoCyan,
                        maxLines = 1
                    )
                }
                Text(
                    text = pin.photo.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = ParchmentInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun DejaVuTemporalWindow(
    photo: HistoricalPhoto,
    mode: TemporalOverlayMode,
    opacity: Float,
    sepiaTintEnabled: Boolean,
    splitWipeFraction: Float,
    onSplitWipeChange: (Float) -> Unit,
    onInspectPhoto: () -> Unit,
    onCloseWindow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColorFilter = if (sepiaTintEnabled) SepiaColorFilter else null
    val scanTransition = rememberInfiniteTransition(label = "temporal_scan")
    val sweepAngle by scanTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_rotation"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerWidth = maxWidth
        val containerHeight = maxHeight
        val totalWidthPx = with(LocalDensity.current) { containerWidth.toPx() }.coerceAtLeast(1f)

        when (mode) {
            TemporalOverlayMode.PORTAL -> {
                // Iconic Deja Vu circular/elliptical optical temporal window hovering over live camera
                val portalSize = minOf(containerWidth - 36.dp, containerHeight * 0.46f)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 80.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(portalSize + 30.dp)
                    ) {
                        // Rotating optical brass + cyan calibration ring
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val outerR = size.minDimension / 2f - 4.dp.toPx()
                            val innerR = outerR - 10.dp.toPx()

                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        TemporalAmber.copy(alpha = 0.25f),
                                        ChronoCyan.copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    center = Offset(cx, cy),
                                    radius = outerR + 12.dp.toPx()
                                ),
                                radius = outerR + 12.dp.toPx(),
                                center = Offset(cx, cy)
                            )

                            drawCircle(
                                color = TemporalAmber.copy(alpha = 0.85f),
                                radius = innerR,
                                center = Offset(cx, cy),
                                style = Stroke(width = 2.dp.toPx())
                            )

                            // Animated outer cyan surveillance arc
                            drawArc(
                                color = ChronoCyan.copy(alpha = 0.85f),
                                startAngle = sweepAngle,
                                sweepAngle = 82f,
                                useCenter = false,
                                topLeft = Offset(cx - outerR, cy - outerR),
                                size = Size(outerR * 2f, outerR * 2f),
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = AmberBright.copy(alpha = 0.7f),
                                startAngle = sweepAngle + 180f,
                                sweepAngle = 60f,
                                useCenter = false,
                                topLeft = Offset(cx - outerR, cy - outerR),
                                size = Size(outerR * 2f, outerR * 2f),
                                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                            )

                            // Degree calibration ticks around the lens rim
                            for (deg in 0 until 360 step 15) {
                                val rad = Math.toRadians(deg.toDouble())
                                val startR = innerR + 2.dp.toPx()
                                val endR = innerR + if (deg % 45 == 0) 8.dp.toPx() else 4.dp.toPx()
                                drawLine(
                                    color = if (deg % 45 == 0) AmberBright else ChronoCyan.copy(alpha = 0.5f),
                                    start = Offset(
                                        cx + (cos(rad) * startR).toFloat(),
                                        cy + (sin(rad) * startR).toFloat()
                                    ),
                                    end = Offset(
                                        cx + (cos(rad) * endR).toFloat(),
                                        cy + (sin(rad) * endR).toFloat()
                                    ),
                                    strokeWidth = 1.2.dp.toPx()
                                )
                            }
                        }

                        // Historical photo projected inside the circular temporal aperture
                        Box(
                            modifier = Modifier
                                .size(portalSize)
                                .clip(CircleShape)
                                .clickable(onClick = onInspectPhoto)
                        ) {
                            AsyncImage(
                                model = photo.imageUrl,
                                contentDescription = stringResource(id = R.string.cd_historical_overlay),
                                contentScale = ContentScale.Crop,
                                colorFilter = activeColorFilter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(opacity)
                            )
                            // Subtle optical vignette + vintage scanlines inside portal
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val step = 5.dp.toPx()
                                var y = 0f
                                while (y < size.height) {
                                    drawLine(
                                        color = ObsidianVoid.copy(alpha = 0.14f),
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = 1f
                                    )
                                    y += step
                                }
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            ObsidianVoid.copy(alpha = 0.48f)
                                        ),
                                        radius = size.minDimension * 0.58f
                                    )
                                )
                            }
                        }
                    }
                }
            }

            TemporalOverlayMode.GHOST -> {
                // Full-screen translucent historical alignment layer
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = photo.imageUrl,
                        contentDescription = stringResource(id = R.string.cd_historical_overlay),
                        contentScale = ContentScale.Crop,
                        colorFilter = activeColorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(opacity)
                    )
                    // Subtle optical corner crop marks
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val inset = 24.dp.toPx()
                        val corner = 26.dp.toPx()
                        val stroke = 2.dp.toPx()
                        val c = TemporalAmber.copy(alpha = 0.75f)
                        // Top-left
                        drawLine(c, Offset(inset, inset + 96.dp.toPx()), Offset(inset + corner, inset + 96.dp.toPx()), stroke)
                        drawLine(c, Offset(inset, inset + 96.dp.toPx()), Offset(inset, inset + 96.dp.toPx() + corner), stroke)
                        // Top-right
                        drawLine(c, Offset(size.width - inset, inset + 96.dp.toPx()), Offset(size.width - inset - corner, inset + 96.dp.toPx()), stroke)
                        drawLine(c, Offset(size.width - inset, inset + 96.dp.toPx()), Offset(size.width - inset, inset + 96.dp.toPx() + corner), stroke)
                    }
                }
            }

            TemporalOverlayMode.SPLIT_WIPE -> {
                // Interactive horizontal split curtain: Left = Past Archive, Right = Live Present Camera
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, dragAmount ->
                                change.consume()
                                val deltaFraction = dragAmount / totalWidthPx
                                onSplitWipeChange(splitWipeFraction + deltaFraction)
                            }
                        }
                ) {
                    val dividerWidth = containerWidth * splitWipeFraction
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(dividerWidth)
                            .clipToBounds()
                    ) {
                        AsyncImage(
                            model = photo.imageUrl,
                            contentDescription = stringResource(id = R.string.cd_historical_overlay),
                            contentScale = ContentScale.Crop,
                            colorFilter = activeColorFilter,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(opacity.coerceAtLeast(0.65f))
                        )
                    }

                    // Glowing vertical split-time curtain beam + draggable grip
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .offset(x = dividerWidth - 22.dp)
                            .width(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(2.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(ChronoCyan, AmberBright, TemporalAmber, ChronoCyan)
                                    )
                                )
                        )
                        Surface(
                            shape = CircleShape,
                            color = ObsidianVoid.copy(alpha = 0.9f),
                            border = BorderStroke(1.5.dp, AmberBright),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.DragIndicator,
                                    contentDescription = "Drag split time curtain",
                                    tint = AmberBright,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compact floating archival caption plaque above the bottom console
        AnimatedVisibility(
            visible = true,
            enter = fadeIn() + scaleIn(initialScale = 0.95f),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 128.dp, start = 16.dp, end = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateOptical.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, TemporalAmber.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onInspectPhoto)
                    .testTag("active_archive_plaque")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TemporalAmber.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, TemporalAmber.copy(alpha = 0.5f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = AmberBright,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = photo.year?.toString() ?: photo.source.badgeCode,
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberBright,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = photo.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = ParchmentInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${photo.source.displayName} · Tap for record",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChronoCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onInspectPhoto,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("inspect_archive_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Inspect archival metadata",
                            tint = AmberBright
                        )
                    }

                    IconButton(
                        onClick = onCloseWindow,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("close_temporal_window_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(id = R.string.cd_close_overlay),
                            tint = ParchmentInk
                        )
                    }
                }
            }
        }
    }
}

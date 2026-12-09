package com.example.ui.sync

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.sync.UnlockedRegionRect
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Practitioner Host overlay for drawing a rectangular "Unlock Specific Area" box directly
 * over the active interview step, Genogram, or Eco-Map, and displaying a non-blocking
 * visual indicator while an unlocked region is active.
 */
@Composable
fun HostDragBoxSelectionOverlay(
    activeRegion: UnlockedRegionRect,
    isDrawing: Boolean,
    onRegionSelected: (UnlockedRegionRect) -> Unit,
    onStartRedraw: () -> Unit,
    onClearRegion: () -> Unit,
    onCancelDrawing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val scrimColor = MaterialTheme.colorScheme.scrim

    if (isDrawing) {
        var dragRect by remember { mutableStateOf<UnlockedRegionRect?>(null) }
        var tooSmallHint by remember { mutableStateOf(false) }

        Box(
            modifier = modifier
                .fillMaxSize()
                .testTag("host_drag_box_surface")
                .pointerInput(isDrawing) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val startX = (down.position.x / w).coerceIn(0f, 1f)
                        val startY = (down.position.y / h).coerceIn(0f, 1f)
                        tooSmallHint = false
                        var curX = startX
                        var curY = startY
                        dragRect = UnlockedRegionRect(
                            active = true,
                            left = startX,
                            top = startY,
                            right = curX,
                            bottom = curY
                        )
                        down.consume()

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                val candidate = UnlockedRegionRect(
                                    active = true,
                                    left = startX,
                                    top = startY,
                                    right = curX,
                                    bottom = curY
                                ).normalized()
                                dragRect = null
                                if (candidate.active) {
                                    onRegionSelected(candidate)
                                } else {
                                    tooSmallHint = true
                                }
                                break
                            }
                            curX = (change.position.x / w).coerceIn(0f, 1f)
                            curY = (change.position.y / h).coerceAtLeast(0f).coerceAtMost(1f)
                            change.consume()
                            dragRect = UnlockedRegionRect(
                                active = true,
                                left = startX,
                                top = startY,
                                right = curX,
                                bottom = curY
                            )
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rect = dragRect
                if (rect == null) {
                    drawRect(color = scrimColor.copy(alpha = 0.28f))
                } else {
                    val leftPx = minOf(rect.left, rect.right).coerceIn(0f, 1f) * size.width
                    val rightPx = maxOf(rect.left, rect.right).coerceIn(0f, 1f) * size.width
                    val topPx = minOf(rect.top, rect.bottom).coerceIn(0f, 1f) * size.height
                    val bottomPx = maxOf(rect.top, rect.bottom).coerceIn(0f, 1f) * size.height
                    val boxW = (rightPx - leftPx).coerceAtLeast(1f)
                    val boxH = (bottomPx - topPx).coerceAtLeast(1f)

                    // Dim outer regions with 4 non-overlapping rectangles
                    val dim = scrimColor.copy(alpha = 0.42f)
                    drawRect(color = dim, topLeft = Offset.Zero, size = Size(size.width, topPx))
                    drawRect(
                        color = dim,
                        topLeft = Offset(0f, bottomPx),
                        size = Size(size.width, (size.height - bottomPx).coerceAtLeast(0f))
                    )
                    drawRect(color = dim, topLeft = Offset(0f, topPx), size = Size(leftPx, boxH))
                    drawRect(
                        color = dim,
                        topLeft = Offset(rightPx, topPx),
                        size = Size((size.width - rightPx).coerceAtLeast(0f), boxH)
                    )

                    // Calm glowing frame around the dragged selection
                    val corner = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                    drawRoundRect(
                        color = primaryContainerColor.copy(alpha = 0.16f),
                        topLeft = Offset(leftPx, topPx),
                        size = Size(boxW, boxH),
                        cornerRadius = corner
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(leftPx, topPx),
                        size = Size(boxW, boxH),
                        cornerRadius = corner,
                        style = Stroke(width = 3.dp.toPx())
                    )

                    // Crisp corner anchor dots
                    val dotRadius = 5.dp.toPx()
                    listOf(
                        Offset(leftPx, topPx),
                        Offset(rightPx, topPx),
                        Offset(leftPx, bottomPx),
                        Offset(rightPx, bottomPx)
                    ).forEach { cornerPt ->
                        drawCircle(color = primaryColor, radius = dotRadius, center = cornerPt)
                    }
                }
            }

            // Top instruction bar while drawing
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.5.dp, primaryColor),
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 14.dp, start = 16.dp, end = 16.dp)
                    .testTag("host_drag_box_banner")
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CropFree,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                    val drag = dragRect
                    val labelText = when {
                        drag != null -> {
                            val pctW = (abs(drag.right - drag.left) * 100f).roundToInt()
                            val pctH = (abs(drag.bottom - drag.top) * 100f).roundToInt()
                            "Release to unlock this area (${pctW}% × ${pctH}%)"
                        }
                        tooSmallHint -> "Drag a slightly larger box to unlock that part"
                        else -> "Drag a box to unlock only that part for the client"
                    }
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = onCancelDrawing,
                        modifier = Modifier.testTag("cancel_drag_box_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cancel box selection",
                            modifier = Modifier.size(16.dp)
                        )
                        Text("Cancel")
                    }
                }
            }
        }
    } else if (activeRegion.active) {
        // Non-blocking visual outline + floating controls so the practitioner can keep working
        val normalized = activeRegion.normalized()
        Box(modifier = modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val leftPx = normalized.left * size.width
                val topPx = normalized.top * size.height
                val boxW = (normalized.right - normalized.left) * size.width
                val boxH = (normalized.bottom - normalized.top) * size.height

                drawRoundRect(
                    color = primaryColor.copy(alpha = 0.08f),
                    topLeft = Offset(leftPx, topPx),
                    size = Size(boxW, boxH),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                )
                drawRoundRect(
                    color = primaryColor.copy(alpha = 0.78f),
                    topLeft = Offset(leftPx, topPx),
                    size = Size(boxW, boxH),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    )
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.65f)),
                tonalElevation = 4.dp,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 60.dp, end = 12.dp)
                    .testTag("host_unlocked_region_pill")
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Box Unlocked",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = onStartRedraw,
                        modifier = Modifier.testTag("host_redraw_region_button")
                    ) {
                        Text("Redraw", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(
                        onClick = onClearRegion,
                        modifier = Modifier.testTag("host_clear_region_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Lock full screen",
                            modifier = Modifier.size(14.dp)
                        )
                        Text("Lock All", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

/**
 * Calm frosted veil rendered on the locked Client Tablet whenever the Practitioner Host
 * has dragged a box to unlock only a specific part of the screen.
 * Everything outside the box is gently dimmed and non-interactive; the selected area stays crisp.
 */
@Composable
fun ClientRegionLockMaskOverlay(
    unlockedRegion: UnlockedRegionRect,
    modifier: Modifier = Modifier
) {
    val region = unlockedRegion.normalized()
    if (!region.active) return

    val veilColor = MaterialTheme.colorScheme.background.copy(alpha = 0.78f)
    val tintScrim = MaterialTheme.colorScheme.scrim.copy(alpha = 0.14f)
    val borderColor = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("client_region_lock_mask")
    ) {
        val pxWidth = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val pxHeight = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val leftPx = region.left * size.width
            val rightPx = region.right * size.width
            val topPx = region.top * size.height
            val bottomPx = region.bottom * size.height
            val boxW = (rightPx - leftPx).coerceAtLeast(1f)
            val boxH = (bottomPx - topPx).coerceAtLeast(1f)

            // 4 surrounding dimmed veil rectangles leaving the unlocked cutout crystal-clear
            listOf(
                Offset.Zero to Size(size.width, topPx),
                Offset(0f, bottomPx) to Size(size.width, (size.height - bottomPx).coerceAtLeast(0f)),
                Offset(0f, topPx) to Size(leftPx, boxH),
                Offset(rightPx, topPx) to Size((size.width - rightPx).coerceAtLeast(0f), boxH)
            ).forEach { (origin, rectSize) ->
                if (rectSize.width > 0f && rectSize.height > 0f) {
                    drawRect(color = veilColor, topLeft = origin, size = rectSize)
                    drawRect(color = tintScrim, topLeft = origin, size = rectSize)
                }
            }

            // Soft sage border framing the unlocked cutout window
            val corner = CornerRadius(14.dp.toPx(), 14.dp.toPx())
            drawRoundRect(
                color = borderColor.copy(alpha = 0.25f),
                topLeft = Offset(leftPx - 2.dp.toPx(), topPx - 2.dp.toPx()),
                size = Size(boxW + 4.dp.toPx(), boxH + 4.dp.toPx()),
                cornerRadius = corner,
                style = Stroke(width = 5.dp.toPx())
            )
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(leftPx, topPx),
                size = Size(boxW, boxH),
                cornerRadius = corner,
                style = Stroke(width = 2.5.dp.toPx())
            )
        }

        val chipX = (region.left * pxWidth)
            .coerceIn(with(density) { 8.dp.toPx() }, (pxWidth - with(density) { 126.dp.toPx() }).coerceAtLeast(8f))
        val preferredAboveY = region.top * pxHeight - with(density) { 30.dp.toPx() }
        val chipY = if (preferredAboveY >= with(density) { 8.dp.toPx() }) {
            preferredAboveY
        } else {
            (region.top * pxHeight + with(density) { 8.dp.toPx() })
                .coerceAtMost((pxHeight - with(density) { 32.dp.toPx() }).coerceAtLeast(8f))
        }

        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, borderColor.copy(alpha = 0.65f)),
            tonalElevation = 2.dp,
            modifier = Modifier
                .offset { IntOffset(chipX.roundToInt(), chipY.roundToInt()) }
                .testTag("client_unlocked_area_badge")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LockOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "Unlocked Area",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

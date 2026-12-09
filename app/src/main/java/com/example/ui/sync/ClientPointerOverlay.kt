package com.example.ui.sync

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.sync.ClientPointerState
import com.example.sync.ClientViewMode
import com.example.sync.UnlockedRegionRect
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Renders a soft, glowing, calming ripple/pointer at normalized (x, y) coordinates.
 * Fades out smoothly ~2.8 seconds after touch release.
 */
@Composable
fun ClientPointerOverlay(
    pointer: ClientPointerState?,
    expectedViewMode: ClientViewMode,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true
) {
    val matchesView = pointer != null &&
        pointer.clientTimestampMs > 0L &&
        pointer.viewMode == expectedViewMode

    var isVisible by remember { mutableStateOf(false) }

    LaunchedEffect(pointer?.clientTimestampMs, pointer?.active, pointer?.viewMode, expectedViewMode) {
        if (!matchesView) {
            isVisible = false
            return@LaunchedEffect
        }
        isVisible = true
        if (pointer?.active == false) {
            delay(2800L)
            isVisible = false
        }
    }

    val visibilityAlpha by animateFloatAsState(
        targetValue = if (isVisible && matchesView) 1f else 0f,
        animationSpec = tween(durationMillis = if (isVisible) 180 else 650),
        label = "client_pointer_alpha"
    )

    if (visibilityAlpha <= 0.01f || pointer == null) return

    val infiniteTransition = rememberInfiniteTransition(label = "pointer_ripple")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pointer_pulse_progress"
    )

    val pointerCoreColor = MaterialTheme.colorScheme.primary
    val pointerHaloColor = MaterialTheme.colorScheme.primaryContainer
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("client_pointer_overlay")
    ) {
        val pxWidth = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val pxHeight = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val centerX = pointer.x.coerceIn(0f, 1f) * pxWidth
        val centerY = pointer.y.coerceIn(0f, 1f) * pxHeight

        Canvas(modifier = Modifier.fillMaxSize()) {
            val pos = Offset(
                x = pointer.x.coerceIn(0f, 1f) * size.width,
                y = pointer.y.coerceIn(0f, 1f) * size.height
            )
            val baseRadius = 26.dp.toPx()
            val expandingRadius = baseRadius * (1f + pulseProgress * 1.35f)
            val ringAlpha = (1f - pulseProgress) * 0.55f * visibilityAlpha

            // Soft radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        pointerCoreColor.copy(alpha = 0.36f * visibilityAlpha),
                        pointerHaloColor.copy(alpha = 0.22f * visibilityAlpha),
                        pointerCoreColor.copy(alpha = 0f)
                    ),
                    center = pos,
                    radius = baseRadius * 2.4f
                ),
                radius = baseRadius * 2.4f,
                center = pos
            )

            // Calm expanding ripple ring
            drawCircle(
                color = pointerCoreColor.copy(alpha = ringAlpha),
                radius = expandingRadius,
                center = pos,
                style = Stroke(width = 2.5.dp.toPx())
            )

            // Crisp translucent inner disc
            drawCircle(
                color = pointerHaloColor.copy(alpha = 0.72f * visibilityAlpha),
                radius = 12.dp.toPx(),
                center = pos
            )
            drawCircle(
                color = pointerCoreColor.copy(alpha = 0.92f * visibilityAlpha),
                radius = 6.dp.toPx(),
                center = pos
            )
        }

        if (showLabel) {
            val labelOffsetX = (centerX - with(density) { 46.dp.toPx() })
                .coerceIn(with(density) { 12.dp.toPx() }, (pxWidth - with(density) { 120.dp.toPx() }).coerceAtLeast(12f))
            val labelOffsetY = (centerY - with(density) { 48.dp.toPx() })
                .coerceAtLeast(with(density) { 12.dp.toPx() })

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f * visibilityAlpha),
                tonalElevation = 2.dp,
                modifier = Modifier.offset {
                    IntOffset(labelOffsetX.roundToInt(), labelOffsetY.roundToInt())
                }
            ) {
                Text(
                    text = "Client Pointer",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = visibilityAlpha),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * Transparent touch-capture surface placed over read-only Client Viewer content.
 * Reports normalized [0f..1f] coordinates on touch-down, drag, and release without
 * moving or editing underlying prompts, genogram nodes, or eco-map systems.
 */
@Composable
fun InteractivePointerCaptureSurface(
    enabled: Boolean,
    onPointerEvent: (x: Float, y: Float, active: Boolean, force: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    unlockedRegion: UnlockedRegionRect = UnlockedRegionRect()
) {
    val activeRegion = unlockedRegion.normalized()
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("client_pointer_capture_surface")
            .pointerInput(enabled, activeRegion) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val startX = (down.position.x / w).coerceIn(0f, 1f)
                    val startY = (down.position.y / h).coerceIn(0f, 1f)

                    // When the Host has unlocked only a specific dragged box, ignore touches outside it
                    if (activeRegion.active && !activeRegion.contains(startX, startY)) {
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) break
                            change.consume()
                        }
                        return@awaitEachGesture
                    }

                    var lastX = startX
                    var lastY = startY
                    onPointerEvent(lastX, lastY, true, true)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            onPointerEvent(lastX, lastY, false, true)
                            break
                        }
                        val rawX = (change.position.x / w).coerceIn(0f, 1f)
                        val rawY = (change.position.y / h).coerceIn(0f, 1f)
                        lastX = if (activeRegion.active) {
                            rawX.coerceIn(activeRegion.left, activeRegion.right)
                        } else {
                            rawX
                        }
                        lastY = if (activeRegion.active) {
                            rawY.coerceIn(activeRegion.top, activeRegion.bottom)
                        } else {
                            rawY
                        }
                        change.consume()
                        onPointerEvent(lastX, lastY, true, false)
                    }
                }
            }
    )
}

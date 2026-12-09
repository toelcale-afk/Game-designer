package com.example.ui.canvas

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.EcoMapConnectionStrength
import com.example.model.EcoMapEnergyFlow
import com.example.model.EcoMapNode
import com.example.ui.theme.BondConflict
import com.example.ui.theme.BondDistant
import com.example.ui.theme.BondHarmonious
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

@Composable
fun EcoMapCanvas(
    clientLabel: String,
    nodes: List<EcoMapNode>,
    onNodeTapped: (EcoMapNode) -> Unit,
    onAddNodeClick: () -> Unit,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val secondaryContainerColor = MaterialTheme.colorScheme.surfaceVariant
    val textPrimaryArgb = MaterialTheme.colorScheme.onSurface.toArgb()
    val textSecondaryArgb = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
    var hoveredNodeId by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("ecomap_canvas_container")
    ) {
        if (nodes.isEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Hub,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp)
                )
                Text(
                    text = "No Eco-Map Systems Mapped",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Add external systems (friends, faith, work, healthcare, housing) to visualize support strength and energy flow around $clientLabel.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (!readOnly) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onAddNodeClick,
                        modifier = Modifier.testTag("empty_add_ecomap_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Eco-Map System")
                    }
                }
            }
            return
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerHoverIcon(
                    if (!readOnly && hoveredNodeId != null) PointerIcon.Hand else PointerIcon.Default
                )
                .pointerInput(nodes, readOnly) {
                    if (readOnly) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pointerPos = event.changes.firstOrNull()?.position ?: continue
                            when (event.type) {
                                PointerEventType.Move -> {
                                    hoveredNodeId = findEcoNodeAt(
                                        offset = pointerPos,
                                        width = size.width.toFloat(),
                                        height = size.height.toFloat(),
                                        nodes = nodes
                                    )?.id
                                }
                                PointerEventType.Exit -> {
                                    hoveredNodeId = null
                                }
                                PointerEventType.Press -> {
                                    if (event.buttons.isSecondaryPressed) {
                                        val hit = findEcoNodeAt(
                                            offset = pointerPos,
                                            width = size.width.toFloat(),
                                            height = size.height.toFloat(),
                                            nodes = nodes
                                        )
                                        if (hit != null) {
                                            onNodeTapped(hit)
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                .pointerInput(nodes, readOnly) {
                    if (readOnly) return@pointerInput
                    detectTapGestures { tapOffset ->
                        val hit = findEcoNodeAt(
                            offset = tapOffset,
                            width = size.width.toFloat(),
                            height = size.height.toFloat(),
                            nodes = nodes
                        )
                        if (hit != null) {
                            onNodeTapped(hit)
                        }
                    }
                }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val minDim = min(size.width, size.height)
            val centerRadius = (minDim * 0.135f).coerceIn(58f, 92f)
            val orbitRadius = (minDim * 0.34f).coerceAtLeast(centerRadius + 95f)
            val nodeRadius = (minDim * 0.105f).coerceIn(48f, 76f)

            // Subtle concentric blueprint rings
            drawCircle(gridColor, radius = orbitRadius, center = center, style = Stroke(1.5f))
            drawCircle(gridColor, radius = orbitRadius * 0.6f, center = center, style = Stroke(1f))

            val nodeCenters = nodes.mapIndexed { index, _ ->
                val angle = (-PI / 2.0) + (2.0 * PI * index / nodes.size)
                Offset(
                    center.x + (orbitRadius * cos(angle)).toFloat(),
                    center.y + (orbitRadius * sin(angle)).toFloat()
                )
            }

            // 1. Draw connection lines and energy flow arrows
            nodes.forEachIndexed { index, node ->
                val target = nodeCenters[index]
                drawEcoConnection(
                    scope = this,
                    center = center,
                    target = target,
                    centerRadius = centerRadius,
                    targetRadius = nodeRadius,
                    strength = node.strength,
                    energyFlow = node.energyFlow
                )
            }

            // 2. Draw center household/client circle
            drawCircle(primaryContainerColor, radius = centerRadius, center = center)
            drawCircle(primaryColor, radius = centerRadius, center = center, style = Stroke(4f))

            val centerPaint = Paint().apply {
                color = textPrimaryArgb
                textSize = 28f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subPaint = Paint().apply {
                color = textSecondaryArgb
                textSize = 20f
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            val displayClient = if (clientLabel.length > 14) clientLabel.take(13) + "…" else clientLabel
            drawContext.canvas.nativeCanvas.drawText(displayClient, center.x, center.y + 4f, centerPaint)
            drawContext.canvas.nativeCanvas.drawText("Client / Family", center.x, center.y + 28f, subPaint)

            // 3. Draw external system circles
            nodes.forEachIndexed { index, node ->
                val pos = nodeCenters[index]
                val borderColor = when (node.strength) {
                    EcoMapConnectionStrength.STRONG -> BondHarmonious
                    EcoMapConnectionStrength.TENUOUS -> BondDistant
                    EcoMapConnectionStrength.STRESSFUL -> BondConflict
                }

                val isHovered = node.id == hoveredNodeId
                if (isHovered) {
                    drawCircle(primaryColor.copy(alpha = 0.22f), radius = nodeRadius + 11f, center = pos)
                }
                drawCircle(surfaceColor, radius = nodeRadius, center = pos)
                drawCircle(secondaryContainerColor.copy(alpha = 0.5f), radius = nodeRadius, center = pos)
                drawCircle(borderColor, radius = nodeRadius, center = pos, style = Stroke(if (isHovered) 4.5f else 3.5f))

                val labelPaint = Paint().apply {
                    color = textPrimaryArgb
                    textSize = 22f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                }
                val words = node.label.split(" ")
                val line1 = words.take(2).joinToString(" ").take(14)
                val line2 = words.drop(2).joinToString(" ").take(14)

                if (line2.isBlank()) {
                    drawContext.canvas.nativeCanvas.drawText(line1, pos.x, pos.y + 7f, labelPaint)
                } else {
                    drawContext.canvas.nativeCanvas.drawText(line1, pos.x, pos.y - 4f, labelPaint)
                    drawContext.canvas.nativeCanvas.drawText(line2, pos.x, pos.y + 20f, labelPaint)
                }
            }
        }

        // Top Legend Strip
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
            tonalElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("— Strong", style = MaterialTheme.typography.labelSmall, color = BondHarmonious, fontWeight = FontWeight.Bold)
                Text("- - Tenuous", style = MaterialTheme.typography.labelSmall, color = BondDistant, fontWeight = FontWeight.Bold)
                Text("∿ Stressful", style = MaterialTheme.typography.labelSmall, color = BondConflict, fontWeight = FontWeight.Bold)
                if (!readOnly) {
                    Text("• Tap circle to edit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun findEcoNodeAt(
    offset: Offset,
    width: Float,
    height: Float,
    nodes: List<EcoMapNode>
): EcoMapNode? {
    if (nodes.isEmpty() || width <= 0f || height <= 0f) return null
    val center = Offset(width / 2f, height / 2f)
    val minDim = min(width, height)
    val centerRadius = (minDim * 0.135f).coerceIn(58f, 92f)
    val orbitRadius = (minDim * 0.34f).coerceAtLeast(centerRadius + 95f)
    val nodeRadius = (minDim * 0.105f).coerceIn(48f, 76f)

    nodes.forEachIndexed { index, node ->
        val angle = (-PI / 2.0) + (2.0 * PI * index / nodes.size)
        val nodePos = Offset(
            center.x + (orbitRadius * cos(angle)).toFloat(),
            center.y + (orbitRadius * sin(angle)).toFloat()
        )
        if (hypot(offset.x - nodePos.x, offset.y - nodePos.y) <= nodeRadius + 14f) {
            return node
        }
    }
    return null
}

private fun drawEcoConnection(
    scope: DrawScope,
    center: Offset,
    target: Offset,
    centerRadius: Float,
    targetRadius: Float,
    strength: EcoMapConnectionStrength,
    energyFlow: EcoMapEnergyFlow
) {
    val dx = target.x - center.x
    val dy = target.y - center.y
    val dist = hypot(dx, dy)
    if (dist <= centerRadius + targetRadius + 8f) return

    val ux = dx / dist
    val uy = dy / dist
    val start = Offset(center.x + ux * centerRadius, center.y + uy * centerRadius)
    val end = Offset(target.x - ux * targetRadius, target.y - uy * targetRadius)

    val lineColor = when (strength) {
        EcoMapConnectionStrength.STRONG -> BondHarmonious
        EcoMapConnectionStrength.TENUOUS -> BondDistant
        EcoMapConnectionStrength.STRESSFUL -> BondConflict
    }

    when (strength) {
        EcoMapConnectionStrength.STRONG -> {
            scope.drawLine(lineColor, start, end, strokeWidth = 5f, cap = StrokeCap.Round)
        }
        EcoMapConnectionStrength.TENUOUS -> {
            scope.drawLine(
                color = lineColor,
                start = start,
                end = end,
                strokeWidth = 3.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
            )
        }
        EcoMapConnectionStrength.STRESSFUL -> {
            val angle = atan2(end.y - start.y, end.x - start.x)
            val perpX = -sin(angle)
            val perpY = cos(angle)
            val segLen = hypot(end.x - start.x, end.y - start.y)
            val teeth = 6
            val stepLen = segLen / (teeth * 2)
            val path = Path().apply {
                moveTo(start.x, start.y)
                for (i in 1 until teeth * 2) {
                    val baseX = start.x + cos(angle) * (stepLen * i)
                    val baseY = start.y + sin(angle) * (stepLen * i)
                    val sign = if (i % 2 == 0) 1f else -1f
                    lineTo(baseX + perpX * 8f * sign, baseY + perpY * 8f * sign)
                }
                lineTo(end.x, end.y)
            }
            scope.drawPath(path, lineColor, style = Stroke(3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    // Draw directional energy flow arrowheads
    val angle = atan2(end.y - start.y, end.x - start.x)
    val midX = (start.x + end.x) / 2f
    val midY = (start.y + end.y) / 2f

    if (energyFlow == EcoMapEnergyFlow.OUT_FROM_CLIENT || energyFlow == EcoMapEnergyFlow.MUTUAL) {
        val tip = Offset(midX + cos(angle) * 14f, midY + sin(angle) * 14f)
        drawArrowHead(scope, tip, angle, lineColor)
    }
    if (energyFlow == EcoMapEnergyFlow.INTO_CLIENT || energyFlow == EcoMapEnergyFlow.MUTUAL) {
        val tip = Offset(midX - cos(angle) * 14f, midY - sin(angle) * 14f)
        drawArrowHead(scope, tip, angle + PI.toFloat(), lineColor)
    }
}

private fun drawArrowHead(scope: DrawScope, tip: Offset, angle: Float, color: Color) {
    val arrowLen = 14f
    val spread = 0.55f
    val p1 = Offset(
        tip.x - arrowLen * cos(angle - spread),
        tip.y - arrowLen * sin(angle - spread)
    )
    val p2 = Offset(
        tip.x - arrowLen * cos(angle + spread),
        tip.y - arrowLen * sin(angle + spread)
    )
    scope.drawLine(color, tip, p1, strokeWidth = 3.5f, cap = StrokeCap.Round)
    scope.drawLine(color, tip, p2, strokeWidth = 3.5f, cap = StrokeCap.Round)
}

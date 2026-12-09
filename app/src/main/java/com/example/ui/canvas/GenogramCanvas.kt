package com.example.ui.canvas

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.layout.AutoLayoutEngine
import com.example.layout.GenogramLayoutResult
import com.example.layout.LayoutNode
import com.example.layout.LayoutUnion
import com.example.model.EmotionalRelationship
import com.example.model.EmotionalRelationshipType
import com.example.model.Gender
import com.example.model.PsychologicalTag
import com.example.model.UnionType
import com.example.ui.theme.BondAbuse
import com.example.ui.theme.BondClose
import com.example.ui.theme.BondConflict
import com.example.ui.theme.BondCutoff
import com.example.ui.theme.BondDistant
import com.example.ui.theme.BondFused
import com.example.ui.theme.BondHarmonious
import com.example.ui.theme.GenogramDeceased
import com.example.ui.theme.GenogramFemale
import com.example.ui.theme.GenogramIPBorder
import com.example.ui.theme.GenogramMale
import com.example.ui.theme.GenogramOther
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

@Composable
fun GenogramCanvas(
    layoutResult: GenogramLayoutResult,
    emotionalRelationships: List<EmotionalRelationship>,
    selectedPersonId: String?,
    selectedRelationshipId: String?,
    showEmotionalBonds: Boolean,
    showClinicalBadges: Boolean,
    onPersonSelected: (String?) -> Unit,
    onRelationshipSelected: (String?) -> Unit,
    onNodeDragged: (personId: String, newX: Float, newY: Float) -> Unit,
    onNodeDragCommitted: (personId: String, finalX: Float, finalY: Float) -> Unit,
    onResetLayout: () -> Unit,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var fitTrigger by remember { mutableStateOf(0) }

    // Track active drag & desktop hover targets
    var draggingPersonId by remember { mutableStateOf<String?>(null) }
    var dragNodeStartOffset by remember { mutableStateOf(Offset.Zero) }
    var hoveredPersonId by remember { mutableStateOf<String?>(null) }
    var hoveredRelId by remember { mutableStateOf<String?>(null) }

    // Stable key representing the case/membership so we auto-fit when switching cases or resetting layout
    val caseSignature = remember(layoutResult.nodes.keys) {
        layoutResult.nodes.keys.sorted().joinToString("|")
    }

    fun applyFitToBounds() {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return
        val bounds = layoutResult.contentBounds
        if (bounds.width <= 0f || bounds.height <= 0f) return

        // Reserve breathing room for the top hint pill and bottom-right controls
        val padLeft = 40f
        val padRight = 90f
        val padTop = 96f
        val padBottom = 110f

        val availWidth = (canvasSize.width - padLeft - padRight).coerceAtLeast(160f)
        val availHeight = (canvasSize.height - padTop - padBottom).coerceAtLeast(160f)

        val fitScale = min(availWidth / bounds.width, availHeight / bounds.height)
            .coerceIn(0.32f, 1.15f)

        val contentCenterX = (bounds.left + bounds.right) / 2f
        val contentCenterY = (bounds.top + bounds.bottom) / 2f
        val viewCenterX = padLeft + availWidth / 2f
        val viewCenterY = padTop + availHeight / 2f

        scale = fitScale
        panOffset = Offset(
            x = viewCenterX - contentCenterX * fitScale,
            y = viewCenterY - contentCenterY * fitScale
        )
    }

    // Automatically center and frame the genogram when the viewport measures, case changes, or user taps Fit/Reset
    LaunchedEffect(canvasSize, caseSignature, fitTrigger) {
        if (canvasSize.width > 0 && canvasSize.height > 0) {
            applyFitToBounds()
        }
    }

    val isDark = MaterialTheme.colorScheme.background.red < 0.5f
    val gridColor = if (isDark) Color(0x169CB3AE) else Color(0x185F716B)
    val textPrimaryColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val textSecondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val symbolFillColor = MaterialTheme.colorScheme.surface
    val labelBackdropColor = MaterialTheme.colorScheme.background.copy(alpha = 0.88f)
    val substanceFillColor = MaterialTheme.colorScheme.primaryContainer
    val unionBarColor = MaterialTheme.colorScheme.outline
    val hoverHaloColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onSizeChanged { newSize ->
                if (newSize.width > 0 && newSize.height > 0) {
                    canvasSize = newSize
                }
            }
            .testTag("genogram_canvas_container")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerHoverIcon(
                    if (!readOnly && (hoveredPersonId != null || hoveredRelId != null)) {
                        PointerIcon.Hand
                    } else {
                        PointerIcon.Default
                    }
                )
                .pointerInput(layoutResult.nodes, emotionalRelationships, showEmotionalBonds, readOnly) {
                    if (readOnly) return@pointerInput
                    // ChromeOS / Desktop mouse & trackpad: cursor-anchored scroll-wheel zoom, hover feedback, right-click inspect
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pointerPos = event.changes.firstOrNull()?.position ?: continue
                            when (event.type) {
                                PointerEventType.Scroll -> {
                                    val deltaY = event.changes.first().scrollDelta.y
                                    if (deltaY != 0f) {
                                        val oldScale = scale
                                        val zoomStep = if (deltaY < 0f) 1.12f else 0.89f
                                        val newScale = (oldScale * zoomStep).coerceIn(0.25f, 2.5f)
                                        val zoomRatio = newScale / oldScale
                                        panOffset = Offset(
                                            x = pointerPos.x - (pointerPos.x - panOffset.x) * zoomRatio,
                                            y = pointerPos.y - (pointerPos.y - panOffset.y) * zoomRatio
                                        )
                                        scale = newScale
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                                PointerEventType.Move -> {
                                    val transformed = Offset(
                                        (pointerPos.x - panOffset.x) / scale,
                                        (pointerPos.y - panOffset.y) / scale
                                    )
                                    val hitPerson = layoutResult.nodes.values.find { node ->
                                        Rect(
                                            node.position.x - 46f,
                                            node.position.y - 46f,
                                            node.position.x + 46f,
                                            node.position.y + 72f
                                        ).contains(transformed)
                                    }
                                    hoveredPersonId = hitPerson?.person?.id
                                    hoveredRelId = if (hitPerson == null && showEmotionalBonds) {
                                        emotionalRelationships.find { rel ->
                                            val pos1 = layoutResult.nodes[rel.person1Id]?.position
                                            val pos2 = layoutResult.nodes[rel.person2Id]?.position
                                            if (pos1 != null && pos2 != null) {
                                                distanceToSegment(transformed, pos1, pos2) < 24f
                                            } else false
                                        }?.id
                                    } else null
                                }
                                PointerEventType.Exit -> {
                                    hoveredPersonId = null
                                    hoveredRelId = null
                                }
                                PointerEventType.Press -> {
                                    if (event.buttons.isSecondaryPressed) {
                                        val transformed = Offset(
                                            (pointerPos.x - panOffset.x) / scale,
                                            (pointerPos.y - panOffset.y) / scale
                                        )
                                        val hitPerson = layoutResult.nodes.values.find { node ->
                                            Rect(
                                                node.position.x - 46f,
                                                node.position.y - 46f,
                                                node.position.x + 46f,
                                                node.position.y + 72f
                                            ).contains(transformed)
                                        }
                                        if (hitPerson != null) {
                                            onPersonSelected(hitPerson.person.id)
                                            event.changes.forEach { it.consume() }
                                        } else if (showEmotionalBonds) {
                                            val hitRel = emotionalRelationships.find { rel ->
                                                val pos1 = layoutResult.nodes[rel.person1Id]?.position
                                                val pos2 = layoutResult.nodes[rel.person2Id]?.position
                                                if (pos1 != null && pos2 != null) {
                                                    distanceToSegment(transformed, pos1, pos2) < 24f
                                                } else false
                                            }
                                            if (hitRel != null) {
                                                onRelationshipSelected(hitRel.id)
                                                event.changes.forEach { it.consume() }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                .pointerInput(layoutResult.nodes, emotionalRelationships, showEmotionalBonds, readOnly) {
                    if (readOnly) return@pointerInput
                    // Tap detection for selecting nodes & relationships
                    detectTapGestures { tapOffset ->
                        val transformedTap = Offset(
                            (tapOffset.x - panOffset.x) / scale,
                            (tapOffset.y - panOffset.y) / scale
                        )

                        // Check if tapped on a person node
                        val tappedNode = layoutResult.nodes.values.find { node ->
                            val bounds = Rect(
                                node.position.x - 46f,
                                node.position.y - 46f,
                                node.position.x + 46f,
                                node.position.y + 72f
                            )
                            bounds.contains(transformedTap)
                        }

                        if (tappedNode != null) {
                            onPersonSelected(tappedNode.person.id)
                            return@detectTapGestures
                        }

                        // Check if tapped near an emotional relationship line
                        if (showEmotionalBonds) {
                            val tappedRel = emotionalRelationships.find { rel ->
                                val pos1 = layoutResult.nodes[rel.person1Id]?.position
                                val pos2 = layoutResult.nodes[rel.person2Id]?.position
                                if (pos1 != null && pos2 != null) {
                                    distanceToSegment(transformedTap, pos1, pos2) < 24f
                                } else false
                            }
                            if (tappedRel != null) {
                                onRelationshipSelected(tappedRel.id)
                                return@detectTapGestures
                            }
                        }

                        // Tapped on empty space
                        onPersonSelected(null)
                        onRelationshipSelected(null)
                    }
                }
                .pointerInput(layoutResult.nodes, readOnly) {
                    if (readOnly) return@pointerInput
                    // Drag detection for repositioning individual person nodes
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val transformedStart = Offset(
                                (startOffset.x - panOffset.x) / scale,
                                (startOffset.y - panOffset.y) / scale
                            )
                            val target = layoutResult.nodes.values.find { node ->
                                val bounds = Rect(
                                    node.position.x - 40f,
                                    node.position.y - 40f,
                                    node.position.x + 40f,
                                    node.position.y + 40f
                                )
                                bounds.contains(transformedStart)
                            }
                            if (target != null) {
                                draggingPersonId = target.person.id
                                dragNodeStartOffset = target.position
                                onPersonSelected(target.person.id)
                            } else {
                                draggingPersonId = null
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val currentId = draggingPersonId
                            if (currentId != null) {
                                val currentPos = layoutResult.nodes[currentId]?.position ?: dragNodeStartOffset
                                val newX = currentPos.x + (dragAmount.x / scale)
                                val newY = currentPos.y + (dragAmount.y / scale)
                                onNodeDragged(currentId, newX, newY)
                            } else {
                                panOffset += dragAmount
                            }
                        },
                        onDragEnd = {
                            val currentId = draggingPersonId
                            if (currentId != null) {
                                val finalPos = layoutResult.nodes[currentId]?.position
                                if (finalPos != null) {
                                    onNodeDragCommitted(currentId, finalPos.x, finalPos.y)
                                }
                            }
                            draggingPersonId = null
                        },
                        onDragCancel = {
                            draggingPersonId = null
                        }
                    )
                }
                .pointerInput(readOnly) {
                    if (readOnly) return@pointerInput
                    // Zoom & Pan via transform gestures
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val oldScale = scale
                        val newScale = (oldScale * zoom).coerceIn(0.25f, 2.5f)
                        val zoomFactor = newScale / oldScale
                        // Keep zoom anchored smoothly around the pinch centroid
                        panOffset = Offset(
                            x = centroid.x - (centroid.x - panOffset.x) * zoomFactor + pan.x,
                            y = centroid.y - (centroid.y - panOffset.y) * zoomFactor + pan.y
                        )
                        scale = newScale
                    }
                }
        ) {
            // 1. Subtle background grid
            val step = (48f * scale).coerceAtLeast(16f)
            val startX = panOffset.x % step
            val startY = panOffset.y % step

            var x = startX
            while (x < size.width) {
                drawLine(
                    color = gridColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f
                )
                x += step
            }

            var y = startY
            while (y < size.height) {
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
                y += step
            }

            // 2. Draw canvas content in transformed coordinate space
            drawContext.canvas.save()
            drawContext.canvas.translate(panOffset.x, panOffset.y)
            drawContext.canvas.scale(scale, scale)

            // Draw Family Unions (Marriages, Partnerships, Children Drops)
            for (u in layoutResult.unions) {
                drawFamilyUnion(this, u, unionBarColor)
            }

            // Draw Emotional Relationships (McGoldrick Standard) clipped neatly to symbol edges
            if (showEmotionalBonds) {
                val allPositions = layoutResult.nodes.values.map { it.position }
                for (rel in emotionalRelationships) {
                    val p1 = layoutResult.nodes[rel.person1Id]?.position
                    val p2 = layoutResult.nodes[rel.person2Id]?.position
                    if (p1 != null && p2 != null) {
                        val isSelected = rel.id == selectedRelationshipId || rel.id == hoveredRelId
                        val hasObstacleBetween = hasSameRowInterveningNode(p1, p2, allPositions)
                        drawEmotionalRelationshipLine(
                            scope = this,
                            type = rel.type,
                            rawP1 = p1,
                            rawP2 = p2,
                            isSelected = isSelected,
                            arcAboveRow = hasObstacleBetween
                        )
                    }
                }
            }

            // Draw Person Symbols & Labels
            for ((_, node) in layoutResult.nodes) {
                val isSelected = node.person.id == selectedPersonId
                val isHovered = node.person.id == hoveredPersonId
                drawPersonNode(
                    scope = this,
                    node = node,
                    isSelected = isSelected,
                    isHovered = isHovered,
                    hoverHaloColor = hoverHaloColor,
                    showClinicalBadges = showClinicalBadges,
                    symbolFill = symbolFillColor,
                    labelBackdrop = labelBackdropColor,
                    substanceFill = substanceFillColor,
                    textPrimaryColor = textPrimaryColor,
                    textSecondaryColor = textSecondaryColor
                )
            }

            drawContext.canvas.restore()
        }

        // Floating Zoom and Layout Controls (hidden in locked read-only Client Viewer)
        if (!readOnly) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = { scale = (scale * 1.25f).coerceAtMost(2.5f) },
                    modifier = Modifier.testTag("zoom_in_button")
                ) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In")
                }

                SmallFloatingActionButton(
                    onClick = { scale = (scale * 0.8f).coerceAtLeast(0.25f) },
                    modifier = Modifier.testTag("zoom_out_button")
                ) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out")
                }

                SmallFloatingActionButton(
                    onClick = { fitTrigger++ },
                    modifier = Modifier.testTag("fit_screen_button")
                ) {
                    Icon(Icons.Default.FitScreen, contentDescription = "Fit Genogram to Screen")
                }

                FloatingActionButton(
                    onClick = {
                        onResetLayout()
                        fitTrigger++
                    },
                    modifier = Modifier.testTag("auto_layout_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Auto Arrange Layout")
                }
            }
        }
    }
}

// ----------------- Drawing Helpers -----------------

private fun hasSameRowInterveningNode(
    p1: Offset,
    p2: Offset,
    allPositions: List<Offset>
): Boolean {
    if (abs(p1.y - p2.y) > 24f) return false
    val minX = minOf(p1.x, p2.x) + 10f
    val maxX = maxOf(p1.x, p2.x) - 10f
    return allPositions.any { other ->
        abs(other.y - p1.y) < 30f && other.x > minX && other.x < maxX
    }
}

private fun drawFamilyUnion(scope: DrawScope, u: LayoutUnion, barColor: Color) {
    val strokeWidth = 2.6f
    val symbolHalf = AutoLayoutEngine.SYMBOL_SIZE / 2f

    val p1Drop = Offset(u.partner1Pos.x, u.partner1Pos.y + symbolHalf)
    val p2Drop = Offset(u.partner2Pos.x, u.partner2Pos.y + symbolHalf)
    val barY = u.unionBarCenter.y

    // Left partner drop
    scope.drawLine(barColor, p1Drop, Offset(p1Drop.x, barY), strokeWidth, cap = StrokeCap.Round)
    // Right partner drop
    scope.drawLine(barColor, p2Drop, Offset(p2Drop.x, barY), strokeWidth, cap = StrokeCap.Round)
    // Horizontal cross bar
    scope.drawLine(barColor, Offset(p1Drop.x, barY), Offset(p2Drop.x, barY), strokeWidth, cap = StrokeCap.Round)

    // Divorce / Separation notations across the horizontal bar
    val midX = u.unionBarCenter.x
    when (u.union.unionType) {
        UnionType.DIVORCED -> {
            scope.drawLine(BondConflict, Offset(midX - 9f, barY - 11f), Offset(midX - 2f, barY + 11f), 3.2f, cap = StrokeCap.Round)
            scope.drawLine(BondConflict, Offset(midX + 2f, barY - 11f), Offset(midX + 9f, barY + 11f), 3.2f, cap = StrokeCap.Round)
        }
        UnionType.SEPARATED -> {
            scope.drawLine(Color(0xFFC27803), Offset(midX - 5f, barY - 11f), Offset(midX + 5f, barY + 11f), 3.2f, cap = StrokeCap.Round)
        }
        UnionType.ANNULLED -> {
            scope.drawLine(BondConflict, Offset(midX - 7f, barY - 9f), Offset(midX + 7f, barY + 9f), 2.8f, cap = StrokeCap.Round)
            scope.drawLine(BondConflict, Offset(midX - 7f, barY + 9f), Offset(midX + 7f, barY - 9f), 2.8f, cap = StrokeCap.Round)
        }
        else -> Unit
    }

    // Children trunk line branching downwards with generous vertical clearance
    if (u.childrenPositions.isNotEmpty()) {
        val branchY = barY + AutoLayoutEngine.CHILD_BRANCH_DROP
        // Vertical trunk down from union bar
        scope.drawLine(barColor, Offset(midX, barY), Offset(midX, branchY), strokeWidth, cap = StrokeCap.Round)

        val childXs = u.childrenPositions.map { it.x }
        val minChildX = childXs.minOrNull() ?: midX
        val maxChildX = childXs.maxOrNull() ?: midX

        // Horizontal sibling branch spanning all children (and connected to trunk if off-center)
        val spanLeft = minOf(minChildX, midX)
        val spanRight = maxOf(maxChildX, midX)
        scope.drawLine(barColor, Offset(spanLeft, branchY), Offset(spanRight, branchY), strokeWidth, cap = StrokeCap.Round)

        // Vertical drop down to each child
        for (childPos in u.childrenPositions) {
            val childTop = Offset(childPos.x, childPos.y - symbolHalf)
            scope.drawLine(barColor, Offset(childPos.x, branchY), childTop, strokeWidth, cap = StrokeCap.Round)
        }
    }
}

private fun drawEmotionalRelationshipLine(
    scope: DrawScope,
    type: EmotionalRelationshipType,
    rawP1: Offset,
    rawP2: Offset,
    isSelected: Boolean,
    arcAboveRow: Boolean
) {
    val highlightWidth = if (isSelected) 5.5f else 2.6f
    val rawDx = rawP2.x - rawP1.x
    val rawDy = rawP2.y - rawP1.y
    val rawDist = hypot(rawDx, rawDy)
    val edgeInset = AutoLayoutEngine.SYMBOL_SIZE / 2f + 6f
    if (rawDist <= edgeInset * 2f + 8f) return

    // If another family member sits between p1 and p2 on the same row, route gently above the row
    if (arcAboveRow) {
        val start = Offset(rawP1.x, rawP1.y - edgeInset)
        val end = Offset(rawP2.x, rawP2.y - edgeInset)
        val controlY = minOf(rawP1.y, rawP2.y) - AutoLayoutEngine.SYMBOL_SIZE - 46f
        val midX = (start.x + end.x) / 2f
        val arcPath = Path().apply {
            moveTo(start.x, start.y)
            quadraticTo(midX, controlY, end.x, end.y)
        }
        val color = when (type) {
            EmotionalRelationshipType.HARMONIOUS -> BondHarmonious
            EmotionalRelationshipType.CLOSE -> BondClose
            EmotionalRelationshipType.VERY_CLOSE_FUSED -> BondFused
            EmotionalRelationshipType.CONFLICTUAL, EmotionalRelationshipType.FUSED_CONFLICTUAL -> BondConflict
            EmotionalRelationshipType.DISTANT -> BondDistant
            EmotionalRelationshipType.CUT_OFF -> BondCutoff
            EmotionalRelationshipType.PHYSICAL_ABUSE, EmotionalRelationshipType.EMOTIONAL_ABUSE -> BondAbuse
        }
        val pathEffect = if (type == EmotionalRelationshipType.DISTANT) {
            PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
        } else null
        scope.drawPath(
            path = arcPath,
            color = color,
            style = Stroke(width = highlightWidth, cap = StrokeCap.Round, pathEffect = pathEffect)
        )
        return
    }

    // Clip endpoints cleanly to symbol boundaries so lines never pass over the age number
    val ux = rawDx / rawDist
    val uy = rawDy / rawDist
    val p1 = Offset(rawP1.x + ux * edgeInset, rawP1.y + uy * edgeInset)
    val p2 = Offset(rawP2.x - ux * edgeInset, rawP2.y - uy * edgeInset)

    val dx = p2.x - p1.x
    val dy = p2.y - p1.y
    val dist = hypot(dx, dy)
    if (dist < 10f) return

    val angle = atan2(dy, dx)
    val perpX = -sin(angle)
    val perpY = cos(angle)

    when (type) {
        EmotionalRelationshipType.HARMONIOUS -> {
            scope.drawLine(
                color = if (isSelected) Color(0xFF22C55E) else BondHarmonious,
                start = p1,
                end = p2,
                strokeWidth = highlightWidth,
                cap = StrokeCap.Round
            )
        }
        EmotionalRelationshipType.CLOSE -> {
            val offsetDist = 4.5f
            val oX = perpX * offsetDist
            val oY = perpY * offsetDist
            val color = if (isSelected) Color(0xFF10B981) else BondClose
            scope.drawLine(color, Offset(p1.x + oX, p1.y + oY), Offset(p2.x + oX, p2.y + oY), highlightWidth, cap = StrokeCap.Round)
            scope.drawLine(color, Offset(p1.x - oX, p1.y - oY), Offset(p2.x - oX, p2.y - oY), highlightWidth, cap = StrokeCap.Round)
        }
        EmotionalRelationshipType.VERY_CLOSE_FUSED -> {
            val color = if (isSelected) Color(0xFFA855F7) else BondFused
            for (step in listOf(-6.5f, 0f, 6.5f)) {
                val oX = perpX * step
                val oY = perpY * step
                scope.drawLine(color, Offset(p1.x + oX, p1.y + oY), Offset(p2.x + oX, p2.y + oY), highlightWidth, cap = StrokeCap.Round)
            }
        }
        EmotionalRelationshipType.CONFLICTUAL -> {
            drawZigzagPath(scope, p1, p2, if (isSelected) Color(0xFFEF4444) else BondConflict, highlightWidth + 0.8f, amplitude = 8.5f, teethCount = 7)
        }
        EmotionalRelationshipType.FUSED_CONFLICTUAL -> {
            val oX = perpX * 6.5f
            val oY = perpY * 6.5f
            scope.drawLine(BondFused, Offset(p1.x + oX, p1.y + oY), Offset(p2.x + oX, p2.y + oY), highlightWidth, cap = StrokeCap.Round)
            scope.drawLine(BondFused, Offset(p1.x - oX, p1.y - oY), Offset(p2.x - oX, p2.y - oY), highlightWidth, cap = StrokeCap.Round)
            drawZigzagPath(scope, p1, p2, BondConflict, highlightWidth, amplitude = 6.5f, teethCount = 6)
        }
        EmotionalRelationshipType.DISTANT -> {
            scope.drawLine(
                color = if (isSelected) Color(0xFF94A3B8) else BondDistant,
                start = p1,
                end = p2,
                strokeWidth = highlightWidth,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
            )
        }
        EmotionalRelationshipType.CUT_OFF -> {
            val mid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
            val gap = 15f
            val dirX = dx / dist
            val dirY = dy / dist

            val b1 = Offset(mid.x - dirX * gap, mid.y - dirY * gap)
            val b2 = Offset(mid.x + dirX * gap, mid.y + dirY * gap)

            scope.drawLine(BondCutoff, p1, b1, highlightWidth, cap = StrokeCap.Round)
            scope.drawLine(BondCutoff, b2, p2, highlightWidth, cap = StrokeCap.Round)

            val barSpan = 12f
            scope.drawLine(
                BondCutoff,
                Offset(b1.x + perpX * barSpan, b1.y + perpY * barSpan),
                Offset(b1.x - perpX * barSpan, b1.y - perpY * barSpan),
                highlightWidth + 1f,
                cap = StrokeCap.Round
            )
            scope.drawLine(
                BondCutoff,
                Offset(b2.x + perpX * barSpan, b2.y + perpY * barSpan),
                Offset(b2.x - perpX * barSpan, b2.y - perpY * barSpan),
                highlightWidth + 1f,
                cap = StrokeCap.Round
            )
        }
        EmotionalRelationshipType.PHYSICAL_ABUSE -> {
            drawZigzagPath(scope, p1, p2, BondAbuse, highlightWidth + 1.2f, amplitude = 11f, teethCount = 8)
        }
        EmotionalRelationshipType.EMOTIONAL_ABUSE -> {
            drawZigzagPath(scope, p1, p2, BondAbuse, highlightWidth, amplitude = 7.5f, teethCount = 6)
        }
    }
}

private fun drawZigzagPath(
    scope: DrawScope,
    start: Offset,
    end: Offset,
    color: Color,
    strokeWidth: Float,
    amplitude: Float,
    teethCount: Int
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val dist = hypot(dx, dy)
    val angle = atan2(dy, dx)
    val perpX = -sin(angle)
    val perpY = cos(angle)

    val path = Path()
    path.moveTo(start.x, start.y)

    val segmentLength = dist / (teethCount * 2)
    var currentDist = 0f

    for (i in 0 until (teethCount * 2)) {
        currentDist += segmentLength
        val basePointX = start.x + cos(angle) * currentDist
        val basePointY = start.y + sin(angle) * currentDist
        val sign = if (i % 2 == 0) 1f else -1f
        val toothX = basePointX + perpX * (amplitude * sign)
        val toothY = basePointY + perpY * (amplitude * sign)
        path.lineTo(toothX, toothY)
    }

    path.lineTo(end.x, end.y)
    scope.drawPath(path, color, style = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun drawPersonNode(
    scope: DrawScope,
    node: LayoutNode,
    isSelected: Boolean,
    isHovered: Boolean,
    hoverHaloColor: Color,
    showClinicalBadges: Boolean,
    symbolFill: Color,
    labelBackdrop: Color,
    substanceFill: Color,
    textPrimaryColor: Int,
    textSecondaryColor: Int
) {
    val p = node.person
    val pos = node.position
    val size = AutoLayoutEngine.SYMBOL_SIZE
    val half = size / 2f

    val baseColor = when (p.gender) {
        Gender.MALE -> GenogramMale
        Gender.FEMALE -> GenogramFemale
        Gender.NON_BINARY, Gender.UNKNOWN -> GenogramOther
    }

    val strokeWidth = if (isSelected) 4f else if (isHovered) 3.4f else 2.6f
    val borderColor = if (isSelected) GenogramIPBorder else baseColor

    // 0. Subtle desktop hover halo ring
    if (isHovered) {
        scope.drawCircle(
            color = hoverHaloColor,
            radius = half + 12f,
            center = pos
        )
    }

    // 1. Draw Geometric Symbol
    when (p.gender) {
        Gender.MALE -> {
            val topLeft = Offset(pos.x - half, pos.y - half)
            scope.drawRect(symbolFill, topLeft, Size(size, size))

            if (p.psychologicalTags.contains(PsychologicalTag.SUBSTANCE_ABUSE)) {
                scope.drawRect(
                    color = substanceFill,
                    topLeft = Offset(pos.x - half, pos.y),
                    size = Size(size, half)
                )
            }

            scope.drawRect(borderColor, topLeft, Size(size, size), style = Stroke(strokeWidth))

            if (p.isIndexPerson) {
                scope.drawRect(
                    color = GenogramIPBorder,
                    topLeft = Offset(pos.x - half + 5f, pos.y - half + 5f),
                    size = Size(size - 10f, size - 10f),
                    style = Stroke(2f)
                )
            }
        }
        Gender.FEMALE -> {
            scope.drawCircle(symbolFill, half, pos)

            if (p.psychologicalTags.contains(PsychologicalTag.SUBSTANCE_ABUSE)) {
                val semiPath = Path().apply {
                    arcTo(Rect(pos.x - half, pos.y - half, pos.x + half, pos.y + half), 0f, 180f, false)
                    close()
                }
                scope.drawPath(semiPath, substanceFill)
            }

            scope.drawCircle(borderColor, half, pos, style = Stroke(strokeWidth))

            if (p.isIndexPerson) {
                scope.drawCircle(GenogramIPBorder, half - 5f, pos, style = Stroke(2f))
            }
        }
        Gender.NON_BINARY, Gender.UNKNOWN -> {
            val diamondPath = Path().apply {
                moveTo(pos.x, pos.y - half)
                lineTo(pos.x + half, pos.y)
                lineTo(pos.x, pos.y + half)
                lineTo(pos.x - half, pos.y)
                close()
            }
            scope.drawPath(diamondPath, symbolFill)

            if (p.psychologicalTags.contains(PsychologicalTag.SUBSTANCE_ABUSE)) {
                val lowerDiamond = Path().apply {
                    moveTo(pos.x - half, pos.y)
                    lineTo(pos.x, pos.y + half)
                    lineTo(pos.x + half, pos.y)
                    close()
                }
                scope.drawPath(lowerDiamond, substanceFill)
            }

            scope.drawPath(diamondPath, borderColor, style = Stroke(strokeWidth))

            if (p.isIndexPerson) {
                val innerDiamond = Path().apply {
                    moveTo(pos.x, pos.y - half + 6f)
                    lineTo(pos.x + half - 6f, pos.y)
                    lineTo(pos.x, pos.y + half - 6f)
                    lineTo(pos.x - half + 6f, pos.y)
                    close()
                }
                scope.drawPath(innerDiamond, GenogramIPBorder, style = Stroke(2f))
            }
        }
    }

    // 2. Deceased Diagonal X
    if (p.isDeceased) {
        val crossHalf = half - 2f
        scope.drawLine(
            GenogramDeceased,
            Offset(pos.x - crossHalf, pos.y - crossHalf),
            Offset(pos.x + crossHalf, pos.y + crossHalf),
            strokeWidth = 3f
        )
        scope.drawLine(
            GenogramDeceased,
            Offset(pos.x + crossHalf, pos.y - crossHalf),
            Offset(pos.x - crossHalf, pos.y + crossHalf),
            strokeWidth = 3f
        )
    }

    // 3. Central Age Label inside symbol
    val ageText = p.age?.toString() ?: ""
    if (ageText.isNotEmpty()) {
        val nativeCanvas = scope.drawContext.canvas.nativeCanvas
        val paint = Paint().apply {
            color = textPrimaryColor
            textSize = 27f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        nativeCanvas.drawText(ageText, pos.x, pos.y + 9f, paint)
    }

    // 4. Clinical Condition Mini Indicator Dots above symbol
    if (showClinicalBadges && (p.psychologicalTags.isNotEmpty() || p.medicalTags.isNotEmpty())) {
        val dots = mutableListOf<Color>()
        if (p.psychologicalTags.any { it == PsychologicalTag.DEPRESSION || it == PsychologicalTag.ANXIETY }) {
            dots.add(Color(0xFF4A789C))
        }
        if (p.psychologicalTags.any { it == PsychologicalTag.TRAUMA_PTSD }) {
            dots.add(Color(0xFFC25E5E))
        }
        if (p.medicalTags.isNotEmpty()) {
            dots.add(Color(0xFFB58A4B))
        }
        if (dots.isNotEmpty()) {
            val spacing = 12f
            var dotX = pos.x - ((dots.size - 1) * spacing) / 2f
            val dotY = pos.y - half - 10f
            for (dotColor in dots) {
                scope.drawCircle(dotColor, 4.5f, Offset(dotX, dotY))
                dotX += spacing
            }
        }
    }

    // 5. Name and Clinical Tag labels below symbol with subtle readability backdrop pill
    val namePaint = Paint().apply {
        color = textPrimaryColor
        textSize = 23f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, if (p.isIndexPerson) Typeface.BOLD else Typeface.NORMAL)
        isAntiAlias = true
    }

    val primaryTag = p.psychologicalTags.firstOrNull()?.displayName
        ?: p.medicalTags.firstOrNull()?.displayName
    val shortTag = primaryTag?.let { if (it.length > 18) it.take(16) + "…" else it }

    val tagPaint = Paint().apply {
        color = textSecondaryColor
        textSize = 17f
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
    }

    val nameWidth = namePaint.measureText(p.firstName)
    val tagWidth = shortTag?.let { tagPaint.measureText(it) } ?: 0f
    val pillWidth = maxOf(nameWidth, tagWidth) + 18f
    val pillHeight = if (shortTag != null) 46f else 26f
    val pillTop = pos.y + half + 6f

    scope.drawRoundRect(
        color = labelBackdrop,
        topLeft = Offset(pos.x - pillWidth / 2f, pillTop),
        size = Size(pillWidth, pillHeight),
        cornerRadius = CornerRadius(8f, 8f)
    )

    val nativeCanvas = scope.drawContext.canvas.nativeCanvas
    nativeCanvas.drawText(p.firstName, pos.x, pillTop + 20f, namePaint)

    if (shortTag != null) {
        nativeCanvas.drawText(shortTag, pos.x, pillTop + 39f, tagPaint)
    }
}

private fun distanceToSegment(p: Offset, a: Offset, b: Offset): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val l2 = dx * dx + dy * dy
    if (l2 == 0f) return hypot(p.x - a.x, p.y - a.y)
    val t = ((p.x - a.x) * dx + (p.y - a.y) * dy) / l2
    val clampedT = t.coerceIn(0f, 1f)
    val projX = a.x + clampedT * dx
    val projY = a.y + clampedT * dy
    return hypot(p.x - projX, p.y - projY)
}

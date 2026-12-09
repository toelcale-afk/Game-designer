package com.example.layout

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.example.model.FamilyUnion
import com.example.model.Gender
import com.example.model.GenogramCase
import com.example.model.Person
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class LayoutNode(
    val person: Person,
    val position: Offset,
    val bounds: Rect
)

data class LayoutUnion(
    val union: FamilyUnion,
    val partner1Pos: Offset,
    val partner2Pos: Offset,
    val unionBarCenter: Offset,
    val childrenPositions: List<Offset>
)

data class GenogramLayoutResult(
    val nodes: Map<String, LayoutNode>,
    val unions: List<LayoutUnion>,
    val contentBounds: Rect,
    val generationYLevels: Map<Int, Float>
)

object AutoLayoutEngine {

    // Spacious clinical genogram geometry constants
    const val SYMBOL_SIZE = 58f
    const val PARTNER_SPACING = 175f
    const val SIBLING_SPACING = 215f
    const val INTER_BLOCK_SPACING = 210f
    const val GENERATION_SPACING = 290f
    const val UNION_BAR_DROP = 64f
    const val CHILD_BRANCH_DROP = 68f

    private const val BASE_Y_GEN_0 = 140f
    private const val CANVAS_CENTER_X = 600f

    private data class LayoutBlock(
        val members: List<Person>,
        var anchorX: Float, // X coordinate of the left-most member in the block
        val desiredCenterX: Float,
        val sortOrder: Int,
        val birthYearSort: Int
    ) {
        val innerSpan: Float
            get() = if (members.size == 2) PARTNER_SPACING else 0f

        val centerX: Float
            get() = anchorX + innerSpan / 2f

        val rightX: Float
            get() = anchorX + innerSpan
    }

    fun calculateLayout(genogramCase: GenogramCase, forceAuto: Boolean = false): GenogramLayoutResult {
        val members = genogramCase.members
        val unions = genogramCase.unions

        if (members.isEmpty()) {
            return GenogramLayoutResult(
                nodes = emptyMap(),
                unions = emptyList(),
                contentBounds = Rect(0f, 0f, 900f, 900f),
                generationYLevels = emptyMap()
            )
        }

        val memberMap = members.associateBy { it.id }
        val generations = members.map { it.generation }.distinct().sorted()
        val minGen = generations.first()
        val genYMap = generations.associateWith { gen ->
            BASE_Y_GEN_0 + (gen - minGen) * GENERATION_SPACING
        }

        // Map each child ID to the parent union that produced them
        val childToParentUnion = mutableMapOf<String, FamilyUnion>()
        for (u in unions) {
            for (cId in u.childrenIds) {
                childToParentUnion[cId] = u
            }
        }

        val computedPositions = mutableMapOf<String, Offset>()
        val autoBlocksByGen = mutableMapOf<Int, MutableList<LayoutBlock>>()

        // 1. Preserve custom-dragged positions when forceAuto is false
        for (p in members) {
            if (!forceAuto && p.customX != null && p.customY != null) {
                computedPositions[p.id] = Offset(p.customX, p.customY)
            }
        }

        // 2. Top-down generation layout: group couples as indivisible blocks so Pass 2 never collides them
        val membersByGen = members.groupBy { it.generation }
        for (gen in generations) {
            val genMembers = membersByGen[gen] ?: continue
            val genY = genYMap[gen] ?: (BASE_Y_GEN_0 + gen * GENERATION_SPACING)

            val unpositioned = genMembers.filter { it.id !in computedPositions }
            if (unpositioned.isEmpty()) continue

            val genUnions = unions.filter { u ->
                val p1 = memberMap[u.partner1Id]
                val p2 = memberMap[u.partner2Id]
                p1?.generation == gen || p2?.generation == gen
            }

            val handledIds = mutableSetOf<String>()
            val blocks = mutableListOf<LayoutBlock>()

            // Helper to find desired X from upper-generation parent union
            fun desiredXForMembers(group: List<Person>): Float? {
                val parentXs = group.mapNotNull { person ->
                    val parentUnion = childToParentUnion[person.id] ?: return@mapNotNull null
                    val p1Pos = computedPositions[parentUnion.partner1Id]
                    val p2Pos = computedPositions[parentUnion.partner2Id]
                    when {
                        p1Pos != null && p2Pos != null -> (p1Pos.x + p2Pos.x) / 2f
                        p1Pos != null -> p1Pos.x
                        p2Pos != null -> p2Pos.x
                        else -> null
                    }
                }
                return if (parentXs.isNotEmpty()) parentXs.average().toFloat() else null
            }

            // Build couple blocks first
            for (u in genUnions) {
                val p1 = unpositioned.find { it.id == u.partner1Id }
                val p2 = unpositioned.find { it.id == u.partner2Id }
                if (p1 != null && p2 != null) {
                    // Standard clinical convention: male on left, female on right (fallback to union partner order)
                    val ordered = when {
                        p1.gender == Gender.MALE && p2.gender != Gender.MALE -> listOf(p1, p2)
                        p2.gender == Gender.MALE && p1.gender != Gender.MALE -> listOf(p2, p1)
                        else -> listOf(p1, p2)
                    }
                    val desired = desiredXForMembers(ordered) ?: CANVAS_CENTER_X
                    val bloodChild = ordered.firstOrNull { childToParentUnion.containsKey(it.id) } ?: ordered.first()
                    blocks.add(
                        LayoutBlock(
                            members = ordered,
                            anchorX = desired - PARTNER_SPACING / 2f,
                            desiredCenterX = desired,
                            sortOrder = bloodChild.birthOrder,
                            birthYearSort = bloodChild.birthYear ?: 9999
                        )
                    )
                    handledIds.add(p1.id)
                    handledIds.add(p2.id)
                }
            }

            // Build single-person blocks for remaining unpositioned members in this generation
            val singles = unpositioned.filter { it.id !in handledIds }
            for (person in singles) {
                val desired = desiredXForMembers(listOf(person)) ?: CANVAS_CENTER_X
                blocks.add(
                    LayoutBlock(
                        members = listOf(person),
                        anchorX = desired,
                        desiredCenterX = desired,
                        sortOrder = person.birthOrder,
                        birthYearSort = person.birthYear ?: 9999
                    )
                )
            }

            // Group sibling blocks sharing the same parent union and fan them symmetrically under their parent union
            val blocksByParent = blocks.groupBy { block ->
                block.members.firstNotNullOfOrNull { childToParentUnion[it.id]?.id }
            }
            for ((parentId, siblingBlocks) in blocksByParent) {
                if (parentId != null && siblingBlocks.size > 1) {
                    val sortedSibs = siblingBlocks.sortedWith(compareBy({ it.sortOrder }, { it.birthYearSort }))
                    val parentCenterX = sortedSibs.first().desiredCenterX
                    // Calculate total span needed for this sibling group
                    val gaps = (sortedSibs.size - 1) * SIBLING_SPACING
                    val innerSpans = sortedSibs.sumOf { it.innerSpan.toDouble() }.toFloat()
                    val groupTotalSpan = gaps + innerSpans
                    var cursorX = parentCenterX - groupTotalSpan / 2f
                    for (blk in sortedSibs) {
                        blk.anchorX = cursorX
                        cursorX += blk.innerSpan + SIBLING_SPACING
                    }
                }
            }

            // Sort all blocks left-to-right and resolve any horizontal collisions with generous breathing room
            val sortedBlocks = blocks.sortedWith(
                compareBy<LayoutBlock>({ it.centerX }, { it.sortOrder }, { it.birthYearSort })
            ).toMutableList()

            resolveHorizontalCollisions(sortedBlocks, minGap = INTER_BLOCK_SPACING)

            // Gently recenter the row around the mean desired center so the tree stays balanced
            val targetMean = sortedBlocks.map { it.desiredCenterX }.average().toFloat()
            val actualMean = (sortedBlocks.first().anchorX + sortedBlocks.last().rightX) / 2f
            val shiftX = targetMean - actualMean
            for (blk in sortedBlocks) {
                blk.anchorX += shiftX
            }

            // Also push auto blocks away from any manually dragged custom nodes in the same generation
            val fixedXs = genMembers.mapNotNull { p ->
                if (p.id in computedPositions) computedPositions[p.id]?.x else null
            }
            if (fixedXs.isNotEmpty()) {
                for (blk in sortedBlocks) {
                    for (fixedX in fixedXs) {
                        val overlapLeft = blk.anchorX - fixedX
                        if (abs(overlapLeft) < INTER_BLOCK_SPACING * 0.8f) {
                            blk.anchorX = fixedX + INTER_BLOCK_SPACING
                        }
                    }
                }
                resolveHorizontalCollisions(sortedBlocks, minGap = INTER_BLOCK_SPACING)
            }

            // Commit coordinates for this generation
            for (blk in sortedBlocks) {
                if (blk.members.size == 2) {
                    computedPositions[blk.members[0].id] = Offset(blk.anchorX, genY)
                    computedPositions[blk.members[1].id] = Offset(blk.anchorX + PARTNER_SPACING, genY)
                } else {
                    computedPositions[blk.members[0].id] = Offset(blk.anchorX, genY)
                }
            }
            autoBlocksByGen[gen] = sortedBlocks
        }

        // 3. Bottom-up parent recentering pass: align parent couples cleanly above their children's actual span
        for (gen in generations.reversed()) {
            val genBlocks = autoBlocksByGen[gen] ?: continue
            val genY = genYMap[gen] ?: continue
            var movedAny = false

            for (blk in genBlocks) {
                if (blk.members.size == 2) {
                    val m0 = blk.members[0].id
                    val m1 = blk.members[1].id
                    val matchingUnion = unions.find { u ->
                        (u.partner1Id == m0 && u.partner2Id == m1) || (u.partner1Id == m1 && u.partner2Id == m0)
                    }
                    if (matchingUnion != null && matchingUnion.childrenIds.isNotEmpty()) {
                        val childXs = matchingUnion.childrenIds.mapNotNull { computedPositions[it]?.x }
                        if (childXs.isNotEmpty()) {
                            val childrenMidX = (childXs.min() + childXs.max()) / 2f
                            blk.anchorX = childrenMidX - blk.innerSpan / 2f
                            movedAny = true
                        }
                    }
                }
            }

            if (movedAny) {
                genBlocks.sortBy { it.centerX }
                resolveHorizontalCollisions(genBlocks, minGap = INTER_BLOCK_SPACING)
                for (blk in genBlocks) {
                    if (blk.members.size == 2) {
                        computedPositions[blk.members[0].id] = Offset(blk.anchorX, genY)
                        computedPositions[blk.members[1].id] = Offset(blk.anchorX + PARTNER_SPACING, genY)
                    } else {
                        computedPositions[blk.members[0].id] = Offset(blk.anchorX, genY)
                    }
                }
            }
        }

        // 4. Build LayoutNodes & generous contentBounds
        val layoutNodes = mutableMapOf<String, LayoutNode>()
        var minX = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var minY = Float.MAX_VALUE
        var maxY = Float.MIN_VALUE

        for (member in members) {
            val pos = computedPositions[member.id] ?: Offset(CANVAS_CENTER_X, BASE_Y_GEN_0)
            val half = SYMBOL_SIZE / 2f
            val bounds = Rect(pos.x - half, pos.y - half, pos.x + half, pos.y + half)
            layoutNodes[member.id] = LayoutNode(member, pos, bounds)

            minX = min(minX, pos.x - 110f)
            maxX = max(maxX, pos.x + 110f)
            minY = min(minY, pos.y - 90f)
            maxY = max(maxY, pos.y + 130f) // ample room for name & clinical tag pills
        }

        // 5. Build LayoutUnions with union bar sitting cleanly below partner name/tag labels
        val layoutUnions = unions.mapNotNull { u ->
            val p1Pos = computedPositions[u.partner1Id]
            val p2Pos = computedPositions[u.partner2Id]
            if (p1Pos != null && p2Pos != null) {
                val barY = max(p1Pos.y, p2Pos.y) + (SYMBOL_SIZE / 2f) + UNION_BAR_DROP
                val centerX = (p1Pos.x + p2Pos.x) / 2f
                val childrenPos = u.childrenIds.mapNotNull { computedPositions[it] }
                LayoutUnion(
                    union = u,
                    partner1Pos = p1Pos,
                    partner2Pos = p2Pos,
                    unionBarCenter = Offset(centerX, barY),
                    childrenPositions = childrenPos
                )
            } else null
        }

        val contentRect = if (minX < maxX && minY < maxY) {
            Rect(minX - 40f, minY - 40f, maxX + 40f, maxY + 60f)
        } else {
            Rect(0f, 0f, 900f, 900f)
        }

        return GenogramLayoutResult(
            nodes = layoutNodes,
            unions = layoutUnions,
            contentBounds = contentRect,
            generationYLevels = genYMap
        )
    }

    private fun resolveHorizontalCollisions(blocks: List<LayoutBlock>, minGap: Float) {
        if (blocks.size <= 1) return
        for (i in 1 until blocks.size) {
            val prevRight = blocks[i - 1].rightX
            val minAllowedAnchor = prevRight + minGap
            if (blocks[i].anchorX < minAllowedAnchor) {
                blocks[i].anchorX = minAllowedAnchor
            }
        }
    }
}

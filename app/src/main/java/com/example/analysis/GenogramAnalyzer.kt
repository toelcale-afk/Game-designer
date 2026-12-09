package com.example.analysis

import com.example.model.ClinicalInsight
import com.example.model.EmotionalRelationshipType
import com.example.model.GenogramCase
import com.example.model.InsightSeverity
import com.example.model.PsychologicalTag

object GenogramAnalyzer {

    fun analyzeCase(genogramCase: GenogramCase): List<ClinicalInsight> {
        val insights = mutableListOf<ClinicalInsight>()
        val members = genogramCase.members.associateBy { it.id }
        val relationships = genogramCase.emotionalRelationships
        val unions = genogramCase.unions

        // 1. Intergenerational Substance Abuse Check
        val substanceMembers = genogramCase.members.filter {
            it.psychologicalTags.contains(PsychologicalTag.SUBSTANCE_ABUSE)
        }
        val generationsWithSubstance = substanceMembers.map { it.generation }.distinct()
        if (generationsWithSubstance.size >= 2) {
            insights.add(
                ClinicalInsight(
                    title = "Multi-Generational Substance Pattern",
                    description = "Substance/Alcohol dependence appears across ${generationsWithSubstance.size} consecutive generations (${substanceMembers.joinToString { it.firstName }}). Suggests strong hereditary and systemic reinforcement.",
                    category = "Intergenerational Pattern",
                    severity = InsightSeverity.HIGH,
                    memberIds = substanceMembers.map { it.id }
                )
            )
        }

        // 2. Intergenerational Depression / Mood Pattern
        val depressionMembers = genogramCase.members.filter {
            it.psychologicalTags.contains(PsychologicalTag.DEPRESSION) ||
                    it.psychologicalTags.contains(PsychologicalTag.BIPOLAR)
        }
        if (depressionMembers.map { it.generation }.distinct().size >= 2) {
            insights.add(
                ClinicalInsight(
                    title = "Generational Affective/Mood Pattern",
                    description = "Major depression / mood disorders documented across multiple generations (${depressionMembers.joinToString { it.firstName }}). Review genetic vulnerability and relational grief.",
                    category = "Intergenerational Pattern",
                    severity = InsightSeverity.MODERATE,
                    memberIds = depressionMembers.map { it.id }
                )
            )
        }

        // 3. Bowenian Triangulation Detection
        // Case A: pA and pB are in conflict, and a third member pC is caught in the middle:
        // pC has an intense bond (FUSED or CLOSE) with pA, and is also bonded or in conflict with pB
        val conflictRels = relationships.filter {
            it.type == EmotionalRelationshipType.CONFLICTUAL ||
                    it.type == EmotionalRelationshipType.FUSED_CONFLICTUAL
        }

        val detectedTriangles = mutableSetOf<Set<String>>()

        for (conf in conflictRels) {
            val pA = conf.person1Id
            val pB = conf.person2Id

            for (pC in members.keys) {
                if (pC == pA || pC == pB) continue

                val bondWithA = relationships.find { it.involves(pA) && it.involves(pC) }
                val bondWithB = relationships.find { it.involves(pB) && it.involves(pC) }

                // Check if pC is triangulated: e.g. fused with one and linked/conflictual with the other
                val hasIntenseBondWithA = bondWithA?.type == EmotionalRelationshipType.VERY_CLOSE_FUSED || bondWithA?.type == EmotionalRelationshipType.CLOSE
                val hasIntenseBondWithB = bondWithB?.type == EmotionalRelationshipType.VERY_CLOSE_FUSED || bondWithB?.type == EmotionalRelationshipType.CLOSE
                val hasAnyDynamicWithB = bondWithB != null
                val hasAnyDynamicWithA = bondWithA != null

                // Are pC and pB partners in a union?
                val isUnionPartnerWithB = unions.any { (it.partner1Id == pC && it.partner2Id == pB) || (it.partner1Id == pB && it.partner2Id == pC) }
                val isUnionPartnerWithA = unions.any { (it.partner1Id == pC && it.partner2Id == pA) || (it.partner1Id == pA && it.partner2Id == pC) }

                val isTriangulated = (hasIntenseBondWithA && (hasAnyDynamicWithB || isUnionPartnerWithB)) ||
                        (hasIntenseBondWithB && (hasAnyDynamicWithA || isUnionPartnerWithA))

                if (isTriangulated) {
                    val triangleKey = setOf(pA, pB, pC)
                    if (triangleKey !in detectedTriangles) {
                        detectedTriangles.add(triangleKey)
                        val nameA = members[pA]?.firstName ?: "Person A"
                        val nameB = members[pB]?.firstName ?: "Person B"
                        val nameC = members[pC]?.firstName ?: "Person C"
                        insights.add(
                            ClinicalInsight(
                                title = "Bowenian Triangulation Detected",
                                description = "Conflict between $nameA and $nameB is drawing in $nameC (who holds an enmeshed or close bond with one party). High clinical risk of anxiety deflection onto $nameC.",
                                category = "Systemic Triangulation",
                                severity = InsightSeverity.HIGH,
                                memberIds = listOf(pA, pB, pC)
                            )
                        )
                    }
                }
            }
        }

        // Case B: Cross-generational coalition between divorced/conflicted parents where one parent is fused with child and other is cut-off
        for (u in unions) {
            if (u.unionType == com.example.model.UnionType.DIVORCED || u.unionType == com.example.model.UnionType.SEPARATED) {
                for (childId in u.childrenIds) {
                    val bond1 = relationships.find { it.involves(u.partner1Id) && it.involves(childId) }
                    val bond2 = relationships.find { it.involves(u.partner2Id) && it.involves(childId) }

                    val isEnmeshedOneSide = bond1?.type == EmotionalRelationshipType.VERY_CLOSE_FUSED || bond2?.type == EmotionalRelationshipType.VERY_CLOSE_FUSED
                    val isCutoffOtherSide = bond1?.type == EmotionalRelationshipType.CUT_OFF || bond2?.type == EmotionalRelationshipType.CUT_OFF ||
                            bond1?.type == EmotionalRelationshipType.DISTANT || bond2?.type == EmotionalRelationshipType.DISTANT

                    if (isEnmeshedOneSide && isCutoffOtherSide) {
                        val triangleKey = setOf(u.partner1Id, u.partner2Id, childId)
                        if (triangleKey !in detectedTriangles) {
                            detectedTriangles.add(triangleKey)
                            val nameP1 = members[u.partner1Id]?.firstName ?: "Parent 1"
                            val nameP2 = members[u.partner2Id]?.firstName ?: "Parent 2"
                            val nameChild = members[childId]?.firstName ?: "Child"
                            insights.add(
                                ClinicalInsight(
                                    title = "Cross-Generational Triangulation",
                                    description = "Following parental dissolution, $nameChild is triangulated between $nameP1 and $nameP2, with an enmeshed alliance on one side and an estrangement/cut-off on the other.",
                                    category = "Systemic Triangulation",
                                    severity = InsightSeverity.HIGH,
                                    memberIds = listOf(u.partner1Id, u.partner2Id, childId)
                                )
                            )
                        }
                    }
                }
            }
        }

        // 4. Emotional Cut-Offs
        val cutoffs = relationships.filter { it.type == EmotionalRelationshipType.CUT_OFF }
        for (co in cutoffs) {
            val name1 = members[co.person1Id]?.firstName ?: "Member"
            val name2 = members[co.person2Id]?.firstName ?: "Member"
            insights.add(
                ClinicalInsight(
                    title = "Emotional Cut-Off / Estrangement",
                    description = "Severe emotional estrangement between $name1 and $name2. Often masks intense unresolved emotional fusion or systemic boundary breakdown.",
                    category = "Relationship Cut-Off",
                    severity = InsightSeverity.MODERATE,
                    memberIds = listOf(co.person1Id, co.person2Id)
                )
            )
        }

        // 5. Abuse or Domestic Violence Flags
        val abuseRels = relationships.filter {
            it.type == EmotionalRelationshipType.PHYSICAL_ABUSE ||
                    it.type == EmotionalRelationshipType.EMOTIONAL_ABUSE
        }
        for (ab in abuseRels) {
            val name1 = members[ab.person1Id]?.firstName ?: "Member"
            val name2 = members[ab.person2Id]?.firstName ?: "Member"
            insights.add(
                ClinicalInsight(
                    title = "Active / Historical Abuse Dynamic",
                    description = "${ab.type.displayName} noted between $name1 and $name2. Immediate clinical attention to safety planning and boundary integrity indicated.",
                    category = "Safety & Trauma",
                    severity = InsightSeverity.HIGH,
                    memberIds = listOf(ab.person1Id, ab.person2Id)
                )
            )
        }

        // 6. Enmeshment / Fusion Check
        val fusedRels = relationships.filter { it.type == EmotionalRelationshipType.VERY_CLOSE_FUSED }
        for (fused in fusedRels) {
            val name1 = members[fused.person1Id]?.firstName ?: "Member"
            val name2 = members[fused.person2Id]?.firstName ?: "Member"
            insights.add(
                ClinicalInsight(
                    title = "Enmeshed Dyad (Diffused Boundaries)",
                    description = "Severe emotional fusion between $name1 and $name2. Limits individual differentiation and coping independence.",
                    category = "Boundary Dynamics",
                    severity = InsightSeverity.MODERATE,
                    memberIds = listOf(fused.person1Id, fused.person2Id)
                )
            )
        }

        return insights
    }
}

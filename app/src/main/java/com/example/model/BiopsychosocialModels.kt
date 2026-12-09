package com.example.model

import java.util.Calendar
import java.util.UUID

/**
 * Optional follow-up metadata tucked behind progressive disclosure on each prompt.
 */
data class FollowUpDetail(
    val onset: String = "",
    val duration: String = "",
    val frequency: String = "",
    val context: String = ""
) {
    fun hasContent(): Boolean =
        onset.isNotBlank() || duration.isNotBlank() || frequency.isNotBlank() || context.isNotBlank()

    fun formattedSummary(): String {
        val parts = mutableListOf<String>()
        if (onset.isNotBlank()) parts.add("Onset: ${onset.trim()}")
        if (duration.isNotBlank()) parts.add("Duration: ${duration.trim()}")
        if (frequency.isNotBlank()) parts.add("Frequency: ${frequency.trim()}")
        if (context.isNotBlank()) parts.add("Context: ${context.trim()}")
        return parts.joinToString(" • ")
    }
}

enum class PromptStatus(val label: String) {
    UNANSWERED("Not yet asked"),
    ANSWERED("Captured"),
    NA("N/A"),
    REVISIT("Revisit later")
}

/**
 * Stable prompt keys used for progressive-disclosure follow-ups and "Revisit later" flags.
 */
object BiopsychosocialPromptKeys {
    const val PRESENTING_PROBLEM = "presenting_problem"
    const val MENTAL_HEALTH_COPING = "mental_health_coping"
    const val MENTAL_HEALTH_HISTORY = "mental_health_history"

    const val BIO_PHYSICAL_HEALTH = "bio_physical_health"
    const val BIO_MEDICATIONS = "bio_medications"
    const val BIO_LIFESTYLE = "bio_lifestyle"
    const val BIO_FAMILY_MEDICAL = "bio_family_medical"
    const val BIO_SUBSTANCE_USE = "bio_substance_use"

    const val PSYCH_MOOD_AFFECT = "psych_mood_affect"
    const val PSYCH_PSYCHIATRIC_HISTORY = "psych_psychiatric_history"
    const val PSYCH_DEVELOPMENTAL = "psych_developmental"
    const val PSYCH_COPING = "psych_coping"
    const val PSYCH_COGNITIVE = "psych_cognitive"

    const val SOCIAL_FAMILY_SUPPORTS = "social_family_supports"
    const val SOCIAL_MARITAL_STABILITY = "social_marital_stability"
    const val SOCIAL_NETWORK_COMMUNITY = "social_network_community"
    const val SOCIAL_CULTURAL_IDENTITY = "social_cultural_identity"

    const val SPIRITUAL_BELIEFS = "spiritual_beliefs"
    const val SPIRITUAL_COMMUNITY = "spiritual_community"
    const val SPIRITUAL_HOPE_PURPOSE = "spiritual_hope_purpose"

    const val ENV_HOUSING_SAFETY = "env_housing_safety"
    const val ENV_SCHOOL_WORKPLACE = "env_school_workplace"
    const val ENV_FINANCIAL_NEEDS = "env_financial_needs"
    const val ENV_FORMAL_RESOURCES = "env_formal_resources"
    const val ENV_STRESSORS_SAFETY = "env_stressors_safety"

    const val EMP_STATUS_SCHEDULE = "emp_status_schedule"
    const val EMP_WORK_HISTORY = "emp_work_history"
    const val EMP_EDUCATION_TRAINING = "emp_education_training"
    const val EMP_JOB_STRESSORS = "emp_job_stressors"

    const val STRENGTHS_PROTECTIVE = "strengths_protective"
    const val IMPRESSIONS = "impressions"
}

/**
 * Structured representation of the Biopsychosocial Assessment document.
 * All fields default to empty strings so guided intake starts clean with no example values.
 */
data class BiopsychosocialAssessment(
    // Header & Identifying Information
    val clientName: String = "",
    val pronouns: String = "",
    val workerName: String = "",
    val assessmentDate: String = "",
    val birthDate: String = "",
    val ethnicBackground: String = "",
    val gender: Gender? = null,

    // Clinical Context
    val presentingProblem: String = "",
    val mentalHealthStatusOverview: String = "", // Daily functioning, coping, resilience, stress management
    val mentalHealthHistoryDetails: String = "", // History of mental health concerns, symptoms, prior care

    // Biological Determinants
    val physicalHealthConditions: String = "",
    val medicationsAndCompliance: String = "",
    val exerciseNutritionLifestyle: String = "",
    val familyMedicalHistory: String = "",
    val substanceUseHistory: String = "",

    // Psychological Determinants
    val moodAffectRegulation: String = "",
    val psychiatricHistoryAndTreatment: String = "",
    val developmentalStageMilestones: String = "",
    val copingAndStressResponse: String = "",
    val cognitivePerceptionMemory: String = "",

    // Social Determinants
    val familySupportsAndRelationships: String = "",
    val maritalStatusAndStability: String = "",
    val socialNetworkCommunity: String = "",
    val culturalIdentityInfluence: String = "",

    // Spiritual Determinants
    val spiritualBeliefsPractices: String = "",
    val faithCommunityParticipation: String = "",
    val hopeMeaningPurpose: String = "",

    // Environmental Determinants
    val housingSafetyCommunity: String = "",
    val schoolAgencyWorkplace: String = "",
    val financialStabilityBasicNeeds: String = "",
    val formalSupportTransportation: String = "",
    val environmentalStressorsSafety: String = "",

    // Employment History
    val employmentStatusSchedule: String = "",
    val workHistoryTransitions: String = "",
    val educationVocationalTraining: String = "",
    val jobStressorsSatisfaction: String = "",

    // Strengths & Protective Factors
    val strengthsAndProtectiveFactors: String = "",

    // Impressions
    val impressions: String = "",

    // Optional progressive-disclosure follow-ups (onset, duration, frequency, context) keyed by prompt key
    val followUpNotes: Map<String, FollowUpDetail> = emptyMap(),

    // Prompts marked "Revisit later" without inserting sample text
    val revisitPromptKeys: Set<String> = emptySet()
) {
    /**
     * Deterministically parses a 4-digit birth year from MM/DD/YYYY, YYYY-MM-DD, or YYYY.
     */
    fun parsedBirthYear(): Int? {
        val match = Regex("(19\\d{2}|20\\d{2})").find(birthDate)
        return match?.value?.toIntOrNull()
    }

    fun statusFor(promptKey: String, answer: String): PromptStatus {
        if (revisitPromptKeys.contains(promptKey)) return PromptStatus.REVISIT
        val trimmed = answer.trim()
        if (trimmed.isEmpty()) return PromptStatus.UNANSWERED
        if (trimmed.equals("N/A", ignoreCase = true) || trimmed.equals("NA", ignoreCase = true)) {
            return PromptStatus.NA
        }
        return PromptStatus.ANSWERED
    }

    fun toggleRevisit(promptKey: String): BiopsychosocialAssessment {
        val updated = if (revisitPromptKeys.contains(promptKey)) {
            revisitPromptKeys - promptKey
        } else {
            revisitPromptKeys + promptKey
        }
        return copy(revisitPromptKeys = updated)
    }

    fun updateFollowUp(promptKey: String, detail: FollowUpDetail): BiopsychosocialAssessment {
        val updated = followUpNotes.toMutableMap()
        if (detail.hasContent()) {
            updated[promptKey] = detail
        } else {
            updated.remove(promptKey)
        }
        return copy(followUpNotes = updated)
    }

    fun followUpFor(promptKey: String): FollowUpDetail = followUpNotes[promptKey] ?: FollowUpDetail()

    fun isPopulated(): Boolean {
        return listOf(
            clientName, pronouns, workerName, assessmentDate, birthDate, ethnicBackground,
            presentingProblem, mentalHealthStatusOverview, mentalHealthHistoryDetails,
            physicalHealthConditions, medicationsAndCompliance, exerciseNutritionLifestyle,
            familyMedicalHistory, substanceUseHistory,
            moodAffectRegulation, psychiatricHistoryAndTreatment, developmentalStageMilestones,
            copingAndStressResponse, cognitivePerceptionMemory,
            familySupportsAndRelationships, maritalStatusAndStability, socialNetworkCommunity,
            culturalIdentityInfluence,
            spiritualBeliefsPractices, faithCommunityParticipation, hopeMeaningPurpose,
            housingSafetyCommunity, schoolAgencyWorkplace, financialStabilityBasicNeeds,
            formalSupportTransportation, environmentalStressorsSafety,
            employmentStatusSchedule, workHistoryTransitions, educationVocationalTraining,
            jobStressorsSatisfaction, strengthsAndProtectiveFactors, impressions
        ).any { it.isNotBlank() } || gender != null || followUpNotes.isNotEmpty() || revisitPromptKeys.isNotEmpty()
    }
}

enum class EcoMapSystemCategory(val displayName: String) {
    EXTENDED_FAMILY("Extended Family"),
    FRIENDS_SOCIAL("Friends & Social"),
    WORK_EMPLOYMENT("Work / Employment"),
    FAITH_SPIRITUAL("Faith / Spiritual"),
    HEALTHCARE_FORMAL("Healthcare & Services"),
    HOUSING_COMMUNITY("Housing & Community"),
    EDUCATION("School / Education"),
    FINANCIAL_RESOURCES("Financial & Resources")
}

enum class EcoMapConnectionStrength(val displayName: String, val description: String) {
    STRONG("Strong / Supportive", "Solid thick line"),
    TENUOUS("Tenuous / Weak", "Dashed line"),
    STRESSFUL("Stressful / Conflicted", "Jagged red line")
}

enum class EcoMapEnergyFlow(val displayName: String) {
    MUTUAL("Two-way (Mutual)"),
    INTO_CLIENT("Resource -> Client"),
    OUT_FROM_CLIENT("Client -> Resource"),
    NONE("No flow arrows")
}

data class EcoMapNode(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val category: EcoMapSystemCategory,
    val strength: EcoMapConnectionStrength = EcoMapConnectionStrength.STRONG,
    val energyFlow: EcoMapEnergyFlow = EcoMapEnergyFlow.MUTUAL,
    val notes: String = ""
)

object BiopsychosocialHelper {

    fun isMeaningfulAnswer(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return false
        val normalized = trimmed.uppercase()
        return normalized != "N/A" && normalized != "NA" && normalized != "NONE"
    }

    /**
     * Deterministically generates initial Eco-Map external system nodes from the completed
     * Social, Spiritual, Environmental, and Employment responses (no AI API required).
     */
    fun deriveDefaultEcoMapNodes(assessment: BiopsychosocialAssessment): List<EcoMapNode> {
        val nodes = mutableListOf<EcoMapNode>()

        if (isMeaningfulAnswer(assessment.socialNetworkCommunity)) {
            nodes.add(
                EcoMapNode(
                    label = "Social & Community",
                    category = EcoMapSystemCategory.FRIENDS_SOCIAL,
                    strength = EcoMapConnectionStrength.STRONG,
                    energyFlow = EcoMapEnergyFlow.MUTUAL,
                    notes = assessment.socialNetworkCommunity
                )
            )
        }
        if (isMeaningfulAnswer(assessment.faithCommunityParticipation) ||
            isMeaningfulAnswer(assessment.spiritualBeliefsPractices)
        ) {
            val detail = listOf(assessment.faithCommunityParticipation, assessment.spiritualBeliefsPractices)
                .filter { isMeaningfulAnswer(it) }
                .joinToString(" • ")
            nodes.add(
                EcoMapNode(
                    label = "Faith / Spiritual",
                    category = EcoMapSystemCategory.FAITH_SPIRITUAL,
                    strength = EcoMapConnectionStrength.STRONG,
                    energyFlow = EcoMapEnergyFlow.INTO_CLIENT,
                    notes = detail
                )
            )
        }
        if (isMeaningfulAnswer(assessment.employmentStatusSchedule) ||
            isMeaningfulAnswer(assessment.schoolAgencyWorkplace)
        ) {
            val detail = listOf(assessment.employmentStatusSchedule, assessment.schoolAgencyWorkplace)
                .filter { isMeaningfulAnswer(it) }
                .joinToString(" • ")
            nodes.add(
                EcoMapNode(
                    label = "Workplace / School",
                    category = EcoMapSystemCategory.WORK_EMPLOYMENT,
                    strength = if (isMeaningfulAnswer(assessment.jobStressorsSatisfaction)) {
                        EcoMapConnectionStrength.TENUOUS
                    } else {
                        EcoMapConnectionStrength.STRONG
                    },
                    energyFlow = EcoMapEnergyFlow.MUTUAL,
                    notes = detail
                )
            )
        }
        if (isMeaningfulAnswer(assessment.housingSafetyCommunity) ||
            isMeaningfulAnswer(assessment.environmentalStressorsSafety)
        ) {
            val hasStressor = isMeaningfulAnswer(assessment.environmentalStressorsSafety)
            val detail = listOf(assessment.housingSafetyCommunity, assessment.environmentalStressorsSafety)
                .filter { isMeaningfulAnswer(it) }
                .joinToString(" • ")
            nodes.add(
                EcoMapNode(
                    label = "Housing & Neighborhood",
                    category = EcoMapSystemCategory.HOUSING_COMMUNITY,
                    strength = if (hasStressor) EcoMapConnectionStrength.STRESSFUL else EcoMapConnectionStrength.STRONG,
                    energyFlow = if (hasStressor) EcoMapEnergyFlow.OUT_FROM_CLIENT else EcoMapEnergyFlow.INTO_CLIENT,
                    notes = detail
                )
            )
        }
        if (isMeaningfulAnswer(assessment.formalSupportTransportation) ||
            isMeaningfulAnswer(assessment.medicationsAndCompliance)
        ) {
            val detail = listOf(assessment.formalSupportTransportation, assessment.medicationsAndCompliance)
                .filter { isMeaningfulAnswer(it) }
                .joinToString(" • ")
            nodes.add(
                EcoMapNode(
                    label = "Healthcare & Formal Support",
                    category = EcoMapSystemCategory.HEALTHCARE_FORMAL,
                    strength = EcoMapConnectionStrength.STRONG,
                    energyFlow = EcoMapEnergyFlow.INTO_CLIENT,
                    notes = detail
                )
            )
        }
        if (isMeaningfulAnswer(assessment.financialStabilityBasicNeeds)) {
            nodes.add(
                EcoMapNode(
                    label = "Financial & Basic Needs",
                    category = EcoMapSystemCategory.FINANCIAL_RESOURCES,
                    strength = EcoMapConnectionStrength.TENUOUS,
                    energyFlow = EcoMapEnergyFlow.MUTUAL,
                    notes = assessment.financialStabilityBasicNeeds
                )
            )
        }
        if (isMeaningfulAnswer(assessment.educationVocationalTraining)) {
            nodes.add(
                EcoMapNode(
                    label = "Education / Training",
                    category = EcoMapSystemCategory.EDUCATION,
                    strength = EcoMapConnectionStrength.STRONG,
                    energyFlow = EcoMapEnergyFlow.INTO_CLIENT,
                    notes = assessment.educationVocationalTraining
                )
            )
        }

        return nodes
    }

    fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)
}

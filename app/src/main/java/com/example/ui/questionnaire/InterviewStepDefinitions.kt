package com.example.ui.questionnaire

import com.example.model.BiopsychosocialAssessment
import com.example.model.BiopsychosocialPromptKeys
import com.example.model.PromptStatus

enum class MapShortcutType {
    NONE,
    GENOGRAM,
    ECO_MAP,
    BOTH
}

data class InterviewStepMeta(
    val index: Int,
    val domain: String,
    val shortLabel: String,
    val title: String,
    val subtitle: String,
    val interviewerCues: List<String>,
    val mapShortcut: MapShortcutType = MapShortcutType.NONE,
    val promptKeys: List<String> = emptyList()
)

object InterviewCatalog {

    val steps: List<InterviewStepMeta> = listOf(
        InterviewStepMeta(
            index = 0,
            domain = "Identifying Information",
            shortLabel = "Identifying Info",
            title = "Identifying Information",
            subtitle = "Begin calmly with core client details. Leave any unavailable fields blank or mark N/A.",
            interviewerCues = listOf(
                "\"Before we dive in, let's confirm how you'd like your name, pronouns, and background noted here.\"",
                "\"Feel free to let me know if anything doesn't apply or if you'd rather come back to a question later.\""
            )
        ),
        InterviewStepMeta(
            index = 1,
            domain = "Presenting Problem",
            shortLabel = "Presenting Problem",
            title = "Presenting Problem",
            subtitle = "Explore what brings the client in today and how they describe it in their own words.",
            interviewerCues = listOf(
                "\"What brings you here today, or what feels most important to talk through right now?\"",
                "\"If this assessment is for a specific purpose rather than acute distress, how would you like that noted?\""
            ),
            promptKeys = listOf(BiopsychosocialPromptKeys.PRESENTING_PROBLEM)
        ),
        InterviewStepMeta(
            index = 2,
            domain = "Mental Health Status & History",
            shortLabel = "Daily Coping",
            title = "Daily Functioning & Stress Management",
            subtitle = "General coping, resilience, daily functioning, and practical stress management.",
            interviewerCues = listOf(
                "\"How have day-to-day routines and stress been feeling lately?\"",
                "\"What tends to help you steady yourself when a week feels heavy?\""
            ),
            promptKeys = listOf(BiopsychosocialPromptKeys.MENTAL_HEALTH_COPING)
        ),
        InterviewStepMeta(
            index = 3,
            domain = "Mental Health Status & History",
            shortLabel = "MH History",
            title = "Mental Health History",
            subtitle = "Past or ongoing mental health concerns, symptoms, or prior support and care.",
            interviewerCues = listOf(
                "\"Have there been seasons in your life where mental health felt harder to carry, or times you sought support?\"",
                "\"If you've worked with a counselor or clinician before, what was helpful or unhelpful?\""
            ),
            promptKeys = listOf(BiopsychosocialPromptKeys.MENTAL_HEALTH_HISTORY)
        ),
        InterviewStepMeta(
            index = 4,
            domain = "Biological Determinants",
            shortLabel = "Health & Meds",
            title = "Physical Health & Medications",
            subtitle = "Current physical health conditions, illnesses, injuries, medications, and compliance.",
            interviewerCues = listOf(
                "\"Shifting gently to physical health—are there any ongoing conditions, recent injuries, or pain you're managing?\"",
                "\"Are you taking any prescriptions or supplements regularly, and how easy is it to keep up with them?\""
            ),
            promptKeys = listOf(
                BiopsychosocialPromptKeys.BIO_PHYSICAL_HEALTH,
                BiopsychosocialPromptKeys.BIO_MEDICATIONS
            )
        ),
        InterviewStepMeta(
            index = 5,
            domain = "Biological Determinants",
            shortLabel = "Lifestyle & Family Med",
            title = "Lifestyle & Family Medical History",
            subtitle = "Exercise, nutrition, daily habits, and health patterns across the family tree.",
            interviewerCues = listOf(
                "\"How have sleep, meals, and movement been fitting into your routine lately?\"",
                "\"Are there health conditions that tend to run in your family that are worth keeping on our radar?\""
            ),
            mapShortcut = MapShortcutType.GENOGRAM,
            promptKeys = listOf(
                BiopsychosocialPromptKeys.BIO_LIFESTYLE,
                BiopsychosocialPromptKeys.BIO_FAMILY_MEDICAL
            )
        ),
        InterviewStepMeta(
            index = 6,
            domain = "Biological Determinants",
            shortLabel = "Substance Use",
            title = "Substance Use History",
            subtitle = "Alcohol, prescription misuse, and illicit substance history (past or present).",
            interviewerCues = listOf(
                "\"I ask everyone about substances as part of the full picture—do alcohol, prescription medications, or other substances play a role in your life now or in the past?\"",
                "\"Has anyone in your circle ever expressed concern, or have you noticed patterns around stress?\""
            ),
            mapShortcut = MapShortcutType.GENOGRAM,
            promptKeys = listOf(BiopsychosocialPromptKeys.BIO_SUBSTANCE_USE)
        ),
        InterviewStepMeta(
            index = 7,
            domain = "Psychological Determinants",
            shortLabel = "Mood & Psychiatric",
            title = "Mood, Affect & Psychiatric History",
            subtitle = "Current mood, emotional regulation, and history of psychiatric diagnoses or treatment.",
            interviewerCues = listOf(
                "\"How would you describe your emotional weather over the past couple of weeks?\"",
                "\"Have you ever received a formal diagnosis or psychiatric care that feels relevant to include?\""
            ),
            promptKeys = listOf(
                BiopsychosocialPromptKeys.PSYCH_MOOD_AFFECT,
                BiopsychosocialPromptKeys.PSYCH_PSYCHIATRIC_HISTORY
            )
        ),
        InterviewStepMeta(
            index = 8,
            domain = "Psychological Determinants",
            shortLabel = "Development & Coping",
            title = "Development, Coping & Cognition",
            subtitle = "Developmental milestones, stress response strategies, cognitive abilities, perception, and memory.",
            interviewerCues = listOf(
                "\"Looking back across life stages, were there any developmental milestones or transitions that stood out?\"",
                "\"When pressure builds, what coping habits show up automatically—and have you noticed any memory or focus changes?\""
            ),
            promptKeys = listOf(
                BiopsychosocialPromptKeys.PSYCH_DEVELOPMENTAL,
                BiopsychosocialPromptKeys.PSYCH_COPING,
                BiopsychosocialPromptKeys.PSYCH_COGNITIVE
            )
        ),
        InterviewStepMeta(
            index = 9,
            domain = "Social Determinants",
            shortLabel = "Family & Marital",
            title = "Family Supports & Relationship Stability",
            subtitle = "Primary family support systems, family relationships, and marital or partner stability.",
            interviewerCues = listOf(
                "\"Who feels like your primary circle of support in your family, and how steady do those relationships feel?\"",
                "\"How would you describe your current marital or partner relationship, if applicable?\""
            ),
            mapShortcut = MapShortcutType.GENOGRAM,
            promptKeys = listOf(
                BiopsychosocialPromptKeys.SOCIAL_FAMILY_SUPPORTS,
                BiopsychosocialPromptKeys.SOCIAL_MARITAL_STABILITY
            )
        ),
        InterviewStepMeta(
            index = 10,
            domain = "Social Determinants",
            shortLabel = "Community & Culture",
            title = "Social Network & Cultural Identity",
            subtitle = "Friendships, group membership, community involvement, and cultural influences on well-being.",
            interviewerCues = listOf(
                "\"Outside of family, where do you find connection—friends, clubs, neighbors, or community spaces?\"",
                "\"How do your cultural identity, traditions, or values shape how you care for yourself and navigate challenges?\""
            ),
            mapShortcut = MapShortcutType.ECO_MAP,
            promptKeys = listOf(
                BiopsychosocialPromptKeys.SOCIAL_NETWORK_COMMUNITY,
                BiopsychosocialPromptKeys.SOCIAL_CULTURAL_IDENTITY
            )
        ),
        InterviewStepMeta(
            index = 11,
            domain = "Spiritual Determinants",
            shortLabel = "Spiritual",
            title = "Beliefs, Faith Community & Purpose",
            subtitle = "Spiritual beliefs, connection to a higher power, faith group involvement, hope, and meaning.",
            interviewerCues = listOf(
                "\"Do spiritual beliefs, faith practices, or a sense of something larger play a role in your life?\"",
                "\"Even outside formal religion, what gives you a sense of hope, grounding, or personal purpose?\""
            ),
            mapShortcut = MapShortcutType.ECO_MAP,
            promptKeys = listOf(
                BiopsychosocialPromptKeys.SPIRITUAL_BELIEFS,
                BiopsychosocialPromptKeys.SPIRITUAL_COMMUNITY,
                BiopsychosocialPromptKeys.SPIRITUAL_HOPE_PURPOSE
            )
        ),
        InterviewStepMeta(
            index = 12,
            domain = "Environmental Determinants",
            shortLabel = "Housing & Work Env",
            title = "Housing & Daily Environments",
            subtitle = "Housing stability, safety, neighborhood context, and school, agency, or workplace environments.",
            interviewerCues = listOf(
                "\"Does home feel safe, stable, and restful right now?\"",
                "\"How do the spaces where you spend your weekdays—work, school, or community agencies—affect your energy?\""
            ),
            mapShortcut = MapShortcutType.ECO_MAP,
            promptKeys = listOf(
                BiopsychosocialPromptKeys.ENV_HOUSING_SAFETY,
                BiopsychosocialPromptKeys.ENV_SCHOOL_WORKPLACE
            )
        ),
        InterviewStepMeta(
            index = 13,
            domain = "Environmental Determinants",
            shortLabel = "Finances & Safety",
            title = "Finances, Resources & Safety",
            subtitle = "Financial stability, access to food/utilities, formal supports, transportation, and immediate stressors.",
            interviewerCues = listOf(
                "\"Are day-to-day essentials like groceries, utilities, and transportation feeling manageable?\"",
                "\"Are there any environmental stressors or safety concerns in your immediate surroundings we should keep in mind?\""
            ),
            mapShortcut = MapShortcutType.ECO_MAP,
            promptKeys = listOf(
                BiopsychosocialPromptKeys.ENV_FINANCIAL_NEEDS,
                BiopsychosocialPromptKeys.ENV_FORMAL_RESOURCES,
                BiopsychosocialPromptKeys.ENV_STRESSORS_SAFETY
            )
        ),
        InterviewStepMeta(
            index = 14,
            domain = "Employment History",
            shortLabel = "Work & History",
            title = "Employment Status & Work History",
            subtitle = "Current work schedule, career achievements, and major occupational transitions.",
            interviewerCues = listOf(
                "\"What does your current work or daily schedule look like?\"",
                "\"Looking across your work history, are there milestones or transitions that stand out to you?\""
            ),
            mapShortcut = MapShortcutType.ECO_MAP,
            promptKeys = listOf(
                BiopsychosocialPromptKeys.EMP_STATUS_SCHEDULE,
                BiopsychosocialPromptKeys.EMP_WORK_HISTORY
            )
        ),
        InterviewStepMeta(
            index = 15,
            domain = "Employment History",
            shortLabel = "Education & Satisfaction",
            title = "Education & Workplace Satisfaction",
            subtitle = "Educational background, vocational training, job-related stressors, and satisfaction.",
            interviewerCues = listOf(
                "\"What educational path or training brought you to where you are today?\"",
                "\"Overall, how fulfilling—or draining—does your current work environment feel?\""
            ),
            promptKeys = listOf(
                BiopsychosocialPromptKeys.EMP_EDUCATION_TRAINING,
                BiopsychosocialPromptKeys.EMP_JOB_STRESSORS
            )
        ),
        InterviewStepMeta(
            index = 16,
            domain = "Strengths & Protective Factors",
            shortLabel = "Strengths",
            title = "Strengths & Protective Factors",
            subtitle = "Highlight personal strengths, resilience, trusted supports, values, and protective resources.",
            interviewerCues = listOf(
                "\"What personal strengths, habits, or supportive people have helped carry you through hard chapters?\"",
                "\"What are you proud of about how you've handled things so far?\""
            ),
            mapShortcut = MapShortcutType.BOTH,
            promptKeys = listOf(BiopsychosocialPromptKeys.STRENGTHS_PROTECTIVE)
        ),
        InterviewStepMeta(
            index = 17,
            domain = "Clinical Impressions",
            shortLabel = "Impressions",
            title = "Clinician Impressions",
            subtitle = "Synthesize themes, protective factors, strengths, and clinical observations.",
            interviewerCues = listOf(
                "Take a quiet moment to summarize strengths, protective supports, and systemic patterns noticed across the interview."
            ),
            mapShortcut = MapShortcutType.BOTH,
            promptKeys = listOf(BiopsychosocialPromptKeys.IMPRESSIONS)
        ),
        InterviewStepMeta(
            index = 18,
            domain = "Visual Mapping",
            shortLabel = "Eco-Map Systems",
            title = "Eco-Map External Systems",
            subtitle = "Review external supports and stressors derived from your notes, and refine connection strength or energy flow.",
            interviewerCues = listOf(
                "\"Let's map out the key systems around you—which ones feel nourishing, tenuous, or draining?\""
            ),
            mapShortcut = MapShortcutType.ECO_MAP
        ),
        InterviewStepMeta(
            index = 19,
            domain = "Visual Mapping",
            shortLabel = "Family Members",
            title = "Genogram Family Walkthrough",
            subtitle = "Add partner, children, siblings, parents, step-parents, grandparents, and aunts/uncles to automatically lay out the family tree.",
            interviewerCues = listOf(
                "\"Let's walk through each person in your immediate and extended family so we can place them on the genogram.\""
            ),
            mapShortcut = MapShortcutType.GENOGRAM
        ),
        InterviewStepMeta(
            index = 20,
            domain = "Visual Mapping",
            shortLabel = "Dynamics & Finish",
            title = "Emotional Dynamics & Review",
            subtitle = "Tag key relational patterns, check any prompts marked 'Revisit later', and open your completed workspace.",
            interviewerCues = listOf(
                "\"How would you describe the emotional closeness, tension, or distance between the key people we just mapped?\""
            ),
            mapShortcut = MapShortcutType.BOTH
        )
    )

    fun stepStatus(
        meta: InterviewStepMeta,
        bps: BiopsychosocialAssessment,
        ecoMapCount: Int,
        familyCount: Int
    ): PromptStatus {
        return when (meta.index) {
            0 -> if (bps.clientName.isNotBlank()) PromptStatus.ANSWERED else PromptStatus.UNANSWERED
            18 -> if (ecoMapCount > 0) PromptStatus.ANSWERED else PromptStatus.UNANSWERED
            19, 20 -> if (familyCount > 0) PromptStatus.ANSWERED else PromptStatus.UNANSWERED
            else -> {
                if (meta.promptKeys.any { bps.revisitPromptKeys.contains(it) }) {
                    return PromptStatus.REVISIT
                }
                val answers = meta.promptKeys.map { answerForKey(bps, it) }
                if (answers.all { it.isBlank() }) return PromptStatus.UNANSWERED
                if (answers.all { it.trim().equals("N/A", ignoreCase = true) || it.isBlank() }) {
                    return PromptStatus.NA
                }
                PromptStatus.ANSWERED
            }
        }
    }

    fun answerForKey(bps: BiopsychosocialAssessment, key: String): String = when (key) {
        BiopsychosocialPromptKeys.PRESENTING_PROBLEM -> bps.presentingProblem
        BiopsychosocialPromptKeys.MENTAL_HEALTH_COPING -> bps.mentalHealthStatusOverview
        BiopsychosocialPromptKeys.MENTAL_HEALTH_HISTORY -> bps.mentalHealthHistoryDetails
        BiopsychosocialPromptKeys.BIO_PHYSICAL_HEALTH -> bps.physicalHealthConditions
        BiopsychosocialPromptKeys.BIO_MEDICATIONS -> bps.medicationsAndCompliance
        BiopsychosocialPromptKeys.BIO_LIFESTYLE -> bps.exerciseNutritionLifestyle
        BiopsychosocialPromptKeys.BIO_FAMILY_MEDICAL -> bps.familyMedicalHistory
        BiopsychosocialPromptKeys.BIO_SUBSTANCE_USE -> bps.substanceUseHistory
        BiopsychosocialPromptKeys.PSYCH_MOOD_AFFECT -> bps.moodAffectRegulation
        BiopsychosocialPromptKeys.PSYCH_PSYCHIATRIC_HISTORY -> bps.psychiatricHistoryAndTreatment
        BiopsychosocialPromptKeys.PSYCH_DEVELOPMENTAL -> bps.developmentalStageMilestones
        BiopsychosocialPromptKeys.PSYCH_COPING -> bps.copingAndStressResponse
        BiopsychosocialPromptKeys.PSYCH_COGNITIVE -> bps.cognitivePerceptionMemory
        BiopsychosocialPromptKeys.SOCIAL_FAMILY_SUPPORTS -> bps.familySupportsAndRelationships
        BiopsychosocialPromptKeys.SOCIAL_MARITAL_STABILITY -> bps.maritalStatusAndStability
        BiopsychosocialPromptKeys.SOCIAL_NETWORK_COMMUNITY -> bps.socialNetworkCommunity
        BiopsychosocialPromptKeys.SOCIAL_CULTURAL_IDENTITY -> bps.culturalIdentityInfluence
        BiopsychosocialPromptKeys.SPIRITUAL_BELIEFS -> bps.spiritualBeliefsPractices
        BiopsychosocialPromptKeys.SPIRITUAL_COMMUNITY -> bps.faithCommunityParticipation
        BiopsychosocialPromptKeys.SPIRITUAL_HOPE_PURPOSE -> bps.hopeMeaningPurpose
        BiopsychosocialPromptKeys.ENV_HOUSING_SAFETY -> bps.housingSafetyCommunity
        BiopsychosocialPromptKeys.ENV_SCHOOL_WORKPLACE -> bps.schoolAgencyWorkplace
        BiopsychosocialPromptKeys.ENV_FINANCIAL_NEEDS -> bps.financialStabilityBasicNeeds
        BiopsychosocialPromptKeys.ENV_FORMAL_RESOURCES -> bps.formalSupportTransportation
        BiopsychosocialPromptKeys.ENV_STRESSORS_SAFETY -> bps.environmentalStressorsSafety
        BiopsychosocialPromptKeys.EMP_STATUS_SCHEDULE -> bps.employmentStatusSchedule
        BiopsychosocialPromptKeys.EMP_WORK_HISTORY -> bps.workHistoryTransitions
        BiopsychosocialPromptKeys.EMP_EDUCATION_TRAINING -> bps.educationVocationalTraining
        BiopsychosocialPromptKeys.EMP_JOB_STRESSORS -> bps.jobStressorsSatisfaction
        BiopsychosocialPromptKeys.STRENGTHS_PROTECTIVE -> bps.strengthsAndProtectiveFactors
        BiopsychosocialPromptKeys.IMPRESSIONS -> bps.impressions
        else -> ""
    }
}

package com.example.model

import java.util.UUID

enum class Gender(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
    NON_BINARY("Non-Binary / Other"),
    UNKNOWN("Unknown")
}

enum class PsychologicalTag(val displayName: String, val category: String) {
    DEPRESSION("Depression", "Mood"),
    ANXIETY("Anxiety", "Anxiety"),
    SUBSTANCE_ABUSE("Substance / Alcohol Abuse", "Addiction"),
    TRAUMA_PTSD("Trauma / PTSD", "Stress"),
    BIPOLAR("Bipolar Disorder", "Mood"),
    EATING_DISORDER("Eating Disorder", "Behavioral"),
    ADHD("ADHD", "Neurodevelopmental"),
    PANIC_DISORDER("Panic Disorder", "Anxiety"),
    BORDERLINE_PD("Borderline Personality", "Personality"),
    SCHIZOPHRENIA("Psychosis / Schizophrenia", "Thought")
}

enum class MedicalTag(val displayName: String) {
    HEART_DISEASE("Heart Disease"),
    CANCER("Cancer"),
    DIABETES("Diabetes"),
    HYPERTENSION("Hypertension"),
    DEMENTIA_ALZHEIMERS("Dementia / Alzheimer's"),
    STROKE("Stroke"),
    AUTOIMMUNE("Autoimmune"),
    CHRONIC_PAIN("Chronic Pain")
}

enum class UnionType(val displayName: String) {
    MARRIED("Married"),
    COHABITING("Cohabiting / Committed"),
    SEPARATED("Separated"),
    DIVORCED("Divorced"),
    ANNULLED("Annulled")
}

enum class EmotionalRelationshipType(
    val displayName: String,
    val description: String,
    val clinicalCode: String
) {
    HARMONIOUS("Harmonious / Positive", "Solid supportive and warm connection", "HARM"),
    CLOSE("Close Bond", "Strong, supportive relationship", "CLS"),
    VERY_CLOSE_FUSED("Fused / Enmeshed", "Overly dependent, lack of boundaries", "FUS"),
    CONFLICTUAL("Conflictual", "Frequent tension, hostility, or arguing", "CONF"),
    FUSED_CONFLICTUAL("Fused & Conflictual", "Enmeshed with intense chronic conflict", "FUS_CONF"),
    DISTANT("Distant / Poor", "Minimal contact, emotionally detached", "DIST"),
    CUT_OFF("Cut-Off / Estranged", "Complete emotional or physical estrangement", "CUT"),
    PHYSICAL_ABUSE("Physical Abuse", "Physical violence or abuse dynamic", "PHYS_ABUSE"),
    EMOTIONAL_ABUSE("Emotional Abuse", "Psychological hostility, intimidation, manipulation", "EMO_ABUSE")
}

data class Person(
    val id: String = UUID.randomUUID().toString(),
    val caseId: String,
    val firstName: String,
    val lastName: String = "",
    val gender: Gender = Gender.MALE,
    val birthYear: Int? = null,
    val deathYear: Int? = null,
    val isDeceased: Boolean = false,
    val isIndexPerson: Boolean = false, // Identified Patient / Client
    val generation: Int = 2, // 0 = Grandparents, 1 = Parents, 2 = IP Gen, 3 = Children
    val birthOrder: Int = 1,
    val psychologicalTags: List<PsychologicalTag> = emptyList(),
    val medicalTags: List<MedicalTag> = emptyList(),
    val occupation: String = "",
    val notes: String = "",
    val customX: Float? = null,
    val customY: Float? = null
) {
    val fullName: String get() = if (lastName.isNotBlank()) "$firstName $lastName" else firstName
    val age: Int?
        get() {
            val by = birthYear ?: return null
            val endYear = if (isDeceased) (deathYear ?: 2026) else 2026
            return (endYear - by).coerceAtLeast(0)
        }
}

data class FamilyUnion(
    val id: String = UUID.randomUUID().toString(),
    val caseId: String,
    val partner1Id: String,
    val partner2Id: String,
    val unionType: UnionType = UnionType.MARRIED,
    val marriageYear: Int? = null,
    val separationYear: Int? = null,
    val divorceYear: Int? = null,
    val childrenIds: List<String> = emptyList(),
    val notes: String = ""
)

data class EmotionalRelationship(
    val id: String = UUID.randomUUID().toString(),
    val caseId: String,
    val person1Id: String,
    val person2Id: String,
    val type: EmotionalRelationshipType = EmotionalRelationshipType.HARMONIOUS,
    val notes: String = ""
) {
    fun involves(personId: String): Boolean = person1Id == personId || person2Id == personId
    fun otherPerson(personId: String): String = if (person1Id == personId) person2Id else person1Id
}

data class GenogramCase(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val clientCode: String,
    val createdDate: String = "Dec 2026",
    val therapistNotes: String = "",
    val indexPersonId: String? = null,
    val members: List<Person> = emptyList(),
    val unions: List<FamilyUnion> = emptyList(),
    val emotionalRelationships: List<EmotionalRelationship> = emptyList(),
    val biopsychosocial: BiopsychosocialAssessment = BiopsychosocialAssessment(),
    val ecoMapNodes: List<EcoMapNode> = emptyList()
)

data class ClinicalInsight(
    val title: String,
    val description: String,
    val category: String, // "Bowenian Triangulation", "Intergenerational Pattern", "Relationship Cut-off", "Addiction Risk"
    val severity: InsightSeverity = InsightSeverity.INFO,
    val memberIds: List<String> = emptyList()
)

enum class InsightSeverity {
    INFO,
    MODERATE,
    HIGH
}

package com.example.data

import com.example.model.BiopsychosocialAssessment
import com.example.model.EcoMapConnectionStrength
import com.example.model.EcoMapEnergyFlow
import com.example.model.EcoMapNode
import com.example.model.EcoMapSystemCategory
import com.example.model.EmotionalRelationship
import com.example.model.EmotionalRelationshipType
import com.example.model.FamilyUnion
import com.example.model.FollowUpDetail
import com.example.model.Gender
import com.example.model.GenogramCase
import com.example.model.MedicalTag
import com.example.model.Person
import com.example.model.PsychologicalTag
import com.example.model.UnionType
import com.example.ui.questionnaire.ExtendedRelativeRole
import com.example.ui.questionnaire.InterviewDraftState
import com.example.ui.questionnaire.QuestionnaireChildItem
import com.example.ui.questionnaire.QuestionnaireExtendedRelativeItem
import com.example.ui.questionnaire.QuestionnaireSiblingItem
import com.example.ui.questionnaire.QuestionnaireStepParentItem
import java.io.File
import java.util.UUID

data class PersistedWorkspaceSnapshot(
    val cases: List<GenogramCase>,
    val activeCaseId: String,
    val interviewDraft: InterviewDraftState,
    val savedAtMs: Long = System.currentTimeMillis()
)

/**
 * Atomic, app-private offline persistence for all TheraGeno cases and in-progress guided interviews.
 * Uses [PureJsonCodec] so full roundtrips are verified deterministically in JVM unit tests.
 */
object LocalSessionStorage {

    private const val SCHEMA_VERSION = 1

    fun saveSnapshot(file: File, snapshot: PersistedWorkspaceSnapshot): Boolean {
        return try {
            file.parentFile?.mkdirs()
            val payload = encodeSnapshotToJson(snapshot)
            val tmpFile = File(file.parentFile, "${file.name}.tmp")
            tmpFile.writeText(payload, Charsets.UTF_8)
            if (!tmpFile.renameTo(file)) {
                file.writeText(payload, Charsets.UTF_8)
                tmpFile.delete()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun loadSnapshot(file: File): PersistedWorkspaceSnapshot? {
        if (!file.exists() || !file.isFile) return null
        return try {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) return null
            decodeSnapshotFromJson(raw)
        } catch (_: Exception) {
            null
        }
    }

    fun encodeSnapshotToJson(snapshot: PersistedWorkspaceSnapshot): String {
        val root = linkedMapOf<String, Any?>(
            "schemaVersion" to SCHEMA_VERSION,
            "savedAtMs" to snapshot.savedAtMs,
            "activeCaseId" to snapshot.activeCaseId,
            "cases" to snapshot.cases.map { encodeCase(it) },
            "interviewDraft" to encodeDraft(snapshot.interviewDraft)
        )
        return PureJsonCodec.encode(root)
    }

    @Suppress("UNCHECKED_CAST")
    fun decodeSnapshotFromJson(json: String): PersistedWorkspaceSnapshot? {
        val root = PureJsonCodec.decode(json) as? Map<String, Any?> ?: return null
        val cases = (root["cases"] as? List<*>)
            ?.mapNotNull { it as? Map<String, Any?> }
            ?.map { decodeCase(it) }
            ?: emptyList()
        val activeCaseId = (root["activeCaseId"] as? String).orEmpty()
        val draftMap = root["interviewDraft"] as? Map<String, Any?>
        val draft = if (draftMap != null) decodeDraft(draftMap) else InterviewDraftState()
        val savedAtMs = (root["savedAtMs"] as? Number)?.toLong() ?: 0L
        return PersistedWorkspaceSnapshot(
            cases = cases,
            activeCaseId = activeCaseId,
            interviewDraft = draft,
            savedAtMs = savedAtMs
        )
    }

    // ---- Case & Model Encoding ----

    private fun encodeCase(c: GenogramCase): Map<String, Any?> = linkedMapOf(
        "id" to c.id,
        "title" to c.title,
        "clientCode" to c.clientCode,
        "createdDate" to c.createdDate,
        "therapistNotes" to c.therapistNotes,
        "indexPersonId" to c.indexPersonId,
        "members" to c.members.map { encodePerson(it) },
        "unions" to c.unions.map { encodeUnion(it) },
        "emotionalRelationships" to c.emotionalRelationships.map { encodeRelationship(it) },
        "biopsychosocial" to encodeBps(c.biopsychosocial),
        "ecoMapNodes" to c.ecoMapNodes.map { encodeEcoMapNode(it) }
    )

    @Suppress("UNCHECKED_CAST")
    private fun decodeCase(m: Map<String, Any?>): GenogramCase {
        val id = m.str("id").ifBlank { UUID.randomUUID().toString() }
        return GenogramCase(
            id = id,
            title = m.str("title").ifBlank { "Assessment Case" },
            clientCode = m.str("clientCode").ifBlank { "CL-01" },
            createdDate = m.str("createdDate").ifBlank { "Current Session" },
            therapistNotes = m.str("therapistNotes"),
            indexPersonId = m["indexPersonId"] as? String,
            members = (m["members"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }?.map { decodePerson(it, id) } ?: emptyList(),
            unions = (m["unions"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }?.map { decodeUnion(it, id) } ?: emptyList(),
            emotionalRelationships = (m["emotionalRelationships"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }?.map { decodeRelationship(it, id) } ?: emptyList(),
            biopsychosocial = (m["biopsychosocial"] as? Map<String, Any?>)?.let { decodeBps(it) } ?: BiopsychosocialAssessment(),
            ecoMapNodes = (m["ecoMapNodes"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }?.map { decodeEcoMapNode(it) } ?: emptyList()
        )
    }

    private fun encodePerson(p: Person): Map<String, Any?> = linkedMapOf(
        "id" to p.id,
        "caseId" to p.caseId,
        "firstName" to p.firstName,
        "lastName" to p.lastName,
        "gender" to p.gender.name,
        "birthYear" to p.birthYear,
        "deathYear" to p.deathYear,
        "isDeceased" to p.isDeceased,
        "isIndexPerson" to p.isIndexPerson,
        "generation" to p.generation,
        "birthOrder" to p.birthOrder,
        "psychologicalTags" to p.psychologicalTags.map { it.name },
        "medicalTags" to p.medicalTags.map { it.name },
        "occupation" to p.occupation,
        "notes" to p.notes,
        "customX" to p.customX?.toDouble(),
        "customY" to p.customY?.toDouble()
    )

    private fun decodePerson(m: Map<String, Any?>, fallbackCaseId: String): Person = Person(
        id = m.str("id").ifBlank { UUID.randomUUID().toString() },
        caseId = m.str("caseId").ifBlank { fallbackCaseId },
        firstName = m.str("firstName"),
        lastName = m.str("lastName"),
        gender = parseEnum(m.str("gender"), Gender.UNKNOWN),
        birthYear = (m["birthYear"] as? Number)?.toInt(),
        deathYear = (m["deathYear"] as? Number)?.toInt(),
        isDeceased = m.bool("isDeceased"),
        isIndexPerson = m.bool("isIndexPerson"),
        generation = (m["generation"] as? Number)?.toInt() ?: 2,
        birthOrder = (m["birthOrder"] as? Number)?.toInt() ?: 1,
        psychologicalTags = m.strList("psychologicalTags").mapNotNull { parseEnumOrNull<PsychologicalTag>(it) },
        medicalTags = m.strList("medicalTags").mapNotNull { parseEnumOrNull<MedicalTag>(it) },
        occupation = m.str("occupation"),
        notes = m.str("notes"),
        customX = (m["customX"] as? Number)?.toFloat(),
        customY = (m["customY"] as? Number)?.toFloat()
    )

    private fun encodeUnion(u: FamilyUnion): Map<String, Any?> = linkedMapOf(
        "id" to u.id,
        "caseId" to u.caseId,
        "partner1Id" to u.partner1Id,
        "partner2Id" to u.partner2Id,
        "unionType" to u.unionType.name,
        "marriageYear" to u.marriageYear,
        "separationYear" to u.separationYear,
        "divorceYear" to u.divorceYear,
        "childrenIds" to u.childrenIds,
        "notes" to u.notes
    )

    private fun decodeUnion(m: Map<String, Any?>, fallbackCaseId: String): FamilyUnion = FamilyUnion(
        id = m.str("id").ifBlank { UUID.randomUUID().toString() },
        caseId = m.str("caseId").ifBlank { fallbackCaseId },
        partner1Id = m.str("partner1Id"),
        partner2Id = m.str("partner2Id"),
        unionType = parseEnum(m.str("unionType"), UnionType.MARRIED),
        marriageYear = (m["marriageYear"] as? Number)?.toInt(),
        separationYear = (m["separationYear"] as? Number)?.toInt(),
        divorceYear = (m["divorceYear"] as? Number)?.toInt(),
        childrenIds = m.strList("childrenIds"),
        notes = m.str("notes")
    )

    private fun encodeRelationship(r: EmotionalRelationship): Map<String, Any?> = linkedMapOf(
        "id" to r.id,
        "caseId" to r.caseId,
        "person1Id" to r.person1Id,
        "person2Id" to r.person2Id,
        "type" to r.type.name,
        "notes" to r.notes
    )

    private fun decodeRelationship(m: Map<String, Any?>, fallbackCaseId: String): EmotionalRelationship =
        EmotionalRelationship(
            id = m.str("id").ifBlank { UUID.randomUUID().toString() },
            caseId = m.str("caseId").ifBlank { fallbackCaseId },
            person1Id = m.str("person1Id"),
            person2Id = m.str("person2Id"),
            type = parseEnum(m.str("type"), EmotionalRelationshipType.HARMONIOUS),
            notes = m.str("notes")
        )

    private fun encodeEcoMapNode(n: EcoMapNode): Map<String, Any?> = linkedMapOf(
        "id" to n.id,
        "label" to n.label,
        "category" to n.category.name,
        "strength" to n.strength.name,
        "energyFlow" to n.energyFlow.name,
        "notes" to n.notes
    )

    private fun decodeEcoMapNode(m: Map<String, Any?>): EcoMapNode = EcoMapNode(
        id = m.str("id").ifBlank { UUID.randomUUID().toString() },
        label = m.str("label"),
        category = parseEnum(m.str("category"), EcoMapSystemCategory.FRIENDS_SOCIAL),
        strength = parseEnum(m.str("strength"), EcoMapConnectionStrength.STRONG),
        energyFlow = parseEnum(m.str("energyFlow"), EcoMapEnergyFlow.MUTUAL),
        notes = m.str("notes")
    )

    private fun encodeBps(b: BiopsychosocialAssessment): Map<String, Any?> = linkedMapOf(
        "clientName" to b.clientName,
        "pronouns" to b.pronouns,
        "workerName" to b.workerName,
        "assessmentDate" to b.assessmentDate,
        "birthDate" to b.birthDate,
        "ethnicBackground" to b.ethnicBackground,
        "gender" to b.gender?.name,
        "presentingProblem" to b.presentingProblem,
        "mentalHealthStatusOverview" to b.mentalHealthStatusOverview,
        "mentalHealthHistoryDetails" to b.mentalHealthHistoryDetails,
        "physicalHealthConditions" to b.physicalHealthConditions,
        "medicationsAndCompliance" to b.medicationsAndCompliance,
        "exerciseNutritionLifestyle" to b.exerciseNutritionLifestyle,
        "familyMedicalHistory" to b.familyMedicalHistory,
        "substanceUseHistory" to b.substanceUseHistory,
        "moodAffectRegulation" to b.moodAffectRegulation,
        "psychiatricHistoryAndTreatment" to b.psychiatricHistoryAndTreatment,
        "developmentalStageMilestones" to b.developmentalStageMilestones,
        "copingAndStressResponse" to b.copingAndStressResponse,
        "cognitivePerceptionMemory" to b.cognitivePerceptionMemory,
        "familySupportsAndRelationships" to b.familySupportsAndRelationships,
        "maritalStatusAndStability" to b.maritalStatusAndStability,
        "socialNetworkCommunity" to b.socialNetworkCommunity,
        "culturalIdentityInfluence" to b.culturalIdentityInfluence,
        "spiritualBeliefsPractices" to b.spiritualBeliefsPractices,
        "faithCommunityParticipation" to b.faithCommunityParticipation,
        "hopeMeaningPurpose" to b.hopeMeaningPurpose,
        "housingSafetyCommunity" to b.housingSafetyCommunity,
        "schoolAgencyWorkplace" to b.schoolAgencyWorkplace,
        "financialStabilityBasicNeeds" to b.financialStabilityBasicNeeds,
        "formalSupportTransportation" to b.formalSupportTransportation,
        "environmentalStressorsSafety" to b.environmentalStressorsSafety,
        "employmentStatusSchedule" to b.employmentStatusSchedule,
        "workHistoryTransitions" to b.workHistoryTransitions,
        "educationVocationalTraining" to b.educationVocationalTraining,
        "jobStressorsSatisfaction" to b.jobStressorsSatisfaction,
        "strengthsAndProtectiveFactors" to b.strengthsAndProtectiveFactors,
        "impressions" to b.impressions,
        "followUpNotes" to b.followUpNotes.mapValues { (_, v) ->
            linkedMapOf(
                "onset" to v.onset,
                "duration" to v.duration,
                "frequency" to v.frequency,
                "context" to v.context
            )
        },
        "revisitPromptKeys" to b.revisitPromptKeys.toList()
    )

    @Suppress("UNCHECKED_CAST")
    private fun decodeBps(m: Map<String, Any?>): BiopsychosocialAssessment {
        val rawFollowUps = m["followUpNotes"] as? Map<String, Any?> ?: emptyMap()
        val followUps = buildMap {
            for ((k, v) in rawFollowUps) {
                val fm = v as? Map<String, Any?> ?: continue
                val detail = FollowUpDetail(
                    onset = fm.str("onset"),
                    duration = fm.str("duration"),
                    frequency = fm.str("frequency"),
                    context = fm.str("context")
                )
                if (detail.hasContent()) put(k, detail)
            }
        }
        return BiopsychosocialAssessment(
            clientName = m.str("clientName"),
            pronouns = m.str("pronouns"),
            workerName = m.str("workerName"),
            assessmentDate = m.str("assessmentDate"),
            birthDate = m.str("birthDate"),
            ethnicBackground = m.str("ethnicBackground"),
            gender = (m["gender"] as? String)?.let { parseEnumOrNull<Gender>(it) },
            presentingProblem = m.str("presentingProblem"),
            mentalHealthStatusOverview = m.str("mentalHealthStatusOverview"),
            mentalHealthHistoryDetails = m.str("mentalHealthHistoryDetails"),
            physicalHealthConditions = m.str("physicalHealthConditions"),
            medicationsAndCompliance = m.str("medicationsAndCompliance"),
            exerciseNutritionLifestyle = m.str("exerciseNutritionLifestyle"),
            familyMedicalHistory = m.str("familyMedicalHistory"),
            substanceUseHistory = m.str("substanceUseHistory"),
            moodAffectRegulation = m.str("moodAffectRegulation"),
            psychiatricHistoryAndTreatment = m.str("psychiatricHistoryAndTreatment"),
            developmentalStageMilestones = m.str("developmentalStageMilestones"),
            copingAndStressResponse = m.str("copingAndStressResponse"),
            cognitivePerceptionMemory = m.str("cognitivePerceptionMemory"),
            familySupportsAndRelationships = m.str("familySupportsAndRelationships"),
            maritalStatusAndStability = m.str("maritalStatusAndStability"),
            socialNetworkCommunity = m.str("socialNetworkCommunity"),
            culturalIdentityInfluence = m.str("culturalIdentityInfluence"),
            spiritualBeliefsPractices = m.str("spiritualBeliefsPractices"),
            faithCommunityParticipation = m.str("faithCommunityParticipation"),
            hopeMeaningPurpose = m.str("hopeMeaningPurpose"),
            housingSafetyCommunity = m.str("housingSafetyCommunity"),
            schoolAgencyWorkplace = m.str("schoolAgencyWorkplace"),
            financialStabilityBasicNeeds = m.str("financialStabilityBasicNeeds"),
            formalSupportTransportation = m.str("formalSupportTransportation"),
            environmentalStressorsSafety = m.str("environmentalStressorsSafety"),
            employmentStatusSchedule = m.str("employmentStatusSchedule"),
            workHistoryTransitions = m.str("workHistoryTransitions"),
            educationVocationalTraining = m.str("educationVocationalTraining"),
            jobStressorsSatisfaction = m.str("jobStressorsSatisfaction"),
            strengthsAndProtectiveFactors = m.str("strengthsAndProtectiveFactors"),
            impressions = m.str("impressions"),
            followUpNotes = followUps,
            revisitPromptKeys = m.strList("revisitPromptKeys").toSet()
        )
    }

    // ---- Guided Draft Encoding ----

    private fun encodeDraft(d: InterviewDraftState): Map<String, Any?> = linkedMapOf(
        "draftCaseId" to d.draftCaseId,
        "currentStep" to d.currentStep,
        "bps" to encodeBps(d.bps),
        "ipPsychTags" to d.ipPsychTags.map { it.name },
        "ipMedTags" to d.ipMedTags.map { it.name },
        "ecoMapNodes" to d.ecoMapNodes.map { encodeEcoMapNode(it) },
        "hasAutoSeededEcoMap" to d.hasAutoSeededEcoMap,
        "hasPartner" to d.hasPartner,
        "partnerName" to d.partnerName,
        "partnerGender" to d.partnerGender.name,
        "partnerAge" to d.partnerAge,
        "partnerUnionType" to d.partnerUnionType.name,
        "marriageYear" to d.marriageYear,
        "partnerRelationshipType" to d.partnerRelationshipType.name,
        "partnerPsychTags" to d.partnerPsychTags.map { it.name },
        "hasChildren" to d.hasChildren,
        "childrenList" to d.childrenList.map { c ->
            linkedMapOf(
                "id" to c.id,
                "name" to c.name,
                "gender" to c.gender.name,
                "age" to c.age,
                "conditions" to c.conditions.map { it.name },
                "notes" to c.notes
            )
        },
        "hasSiblings" to d.hasSiblings,
        "siblingsList" to d.siblingsList.map { s ->
            linkedMapOf(
                "id" to s.id,
                "name" to s.name,
                "gender" to s.gender.name,
                "age" to s.age,
                "conditions" to s.conditions.map { it.name },
                "relationshipWithClient" to s.relationshipWithClient.name,
                "notes" to s.notes
            )
        },
        "includeParents" to d.includeParents,
        "motherName" to d.motherName,
        "motherAge" to d.motherAge,
        "motherIsDeceased" to d.motherIsDeceased,
        "motherPsychTags" to d.motherPsychTags.map { it.name },
        "fatherName" to d.fatherName,
        "fatherAge" to d.fatherAge,
        "fatherIsDeceased" to d.fatherIsDeceased,
        "fatherPsychTags" to d.fatherPsychTags.map { it.name },
        "parentsUnionType" to d.parentsUnionType.name,
        "clientMotherBond" to d.clientMotherBond.name,
        "clientFatherBond" to d.clientFatherBond.name,
        "parentsBond" to d.parentsBond.name,
        "hasStepParents" to d.hasStepParents,
        "stepParentsList" to d.stepParentsList.map { sp ->
            linkedMapOf(
                "id" to sp.id,
                "name" to sp.name,
                "gender" to sp.gender.name,
                "age" to sp.age,
                "partnerOfParent" to sp.partnerOfParent,
                "isDeceased" to sp.isDeceased,
                "relationshipWithClient" to sp.relationshipWithClient.name
            )
        },
        "hasExtendedFamily" to d.hasExtendedFamily,
        "extendedFamilyList" to d.extendedFamilyList.map { ext ->
            linkedMapOf(
                "id" to ext.id,
                "role" to ext.role.name,
                "name" to ext.name,
                "gender" to ext.gender.name,
                "age" to ext.age,
                "isDeceased" to ext.isDeceased,
                "relationshipWithClient" to ext.relationshipWithClient.name
            )
        }
    )

    @Suppress("UNCHECKED_CAST")
    private fun decodeDraft(m: Map<String, Any?>): InterviewDraftState {
        val children = (m["childrenList"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }?.map { cm ->
            QuestionnaireChildItem(
                id = cm.str("id").ifBlank { UUID.randomUUID().toString() },
                name = cm.str("name"),
                gender = parseEnum(cm.str("gender"), Gender.UNKNOWN),
                age = cm.str("age"),
                conditions = cm.strList("conditions").mapNotNull { parseEnumOrNull<PsychologicalTag>(it) },
                notes = cm.str("notes")
            )
        } ?: emptyList()

        val siblings = (m["siblingsList"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }?.map { sm ->
            QuestionnaireSiblingItem(
                id = sm.str("id").ifBlank { UUID.randomUUID().toString() },
                name = sm.str("name"),
                gender = parseEnum(sm.str("gender"), Gender.UNKNOWN),
                age = sm.str("age"),
                conditions = sm.strList("conditions").mapNotNull { parseEnumOrNull<PsychologicalTag>(it) },
                relationshipWithClient = parseEnum(sm.str("relationshipWithClient"), EmotionalRelationshipType.HARMONIOUS),
                notes = sm.str("notes")
            )
        } ?: emptyList()

        val stepParents = (m["stepParentsList"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }?.map { sp ->
            QuestionnaireStepParentItem(
                id = sp.str("id").ifBlank { UUID.randomUUID().toString() },
                name = sp.str("name"),
                gender = parseEnum(sp.str("gender"), Gender.UNKNOWN),
                age = sp.str("age"),
                partnerOfParent = sp.str("partnerOfParent").ifBlank { "MOTHER" },
                isDeceased = sp.bool("isDeceased"),
                relationshipWithClient = parseEnum(sp.str("relationshipWithClient"), EmotionalRelationshipType.HARMONIOUS)
            )
        } ?: emptyList()

        val extended = (m["extendedFamilyList"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }?.map { ext ->
            val role = parseEnum(ext.str("role"), ExtendedRelativeRole.MATERNAL_GRANDMOTHER)
            QuestionnaireExtendedRelativeItem(
                id = ext.str("id").ifBlank { UUID.randomUUID().toString() },
                role = role,
                name = ext.str("name"),
                gender = parseEnum(ext.str("gender"), role.defaultGender),
                age = ext.str("age"),
                isDeceased = ext.bool("isDeceased"),
                relationshipWithClient = parseEnum(ext.str("relationshipWithClient"), EmotionalRelationshipType.HARMONIOUS)
            )
        } ?: emptyList()

        return InterviewDraftState(
            draftCaseId = m.str("draftCaseId").ifBlank { UUID.randomUUID().toString() },
            currentStep = (m["currentStep"] as? Number)?.toInt() ?: 0,
            bps = (m["bps"] as? Map<String, Any?>)?.let { decodeBps(it) } ?: BiopsychosocialAssessment(),
            ipPsychTags = m.strList("ipPsychTags").mapNotNull { parseEnumOrNull<PsychologicalTag>(it) },
            ipMedTags = m.strList("ipMedTags").mapNotNull { parseEnumOrNull<MedicalTag>(it) },
            ecoMapNodes = (m["ecoMapNodes"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }?.map { decodeEcoMapNode(it) } ?: emptyList(),
            hasAutoSeededEcoMap = m.bool("hasAutoSeededEcoMap"),
            hasPartner = m.bool("hasPartner"),
            partnerName = m.str("partnerName"),
            partnerGender = parseEnum(m.str("partnerGender"), Gender.UNKNOWN),
            partnerAge = m.str("partnerAge"),
            partnerUnionType = parseEnum(m.str("partnerUnionType"), UnionType.MARRIED),
            marriageYear = m.str("marriageYear"),
            partnerRelationshipType = parseEnum(m.str("partnerRelationshipType"), EmotionalRelationshipType.HARMONIOUS),
            partnerPsychTags = m.strList("partnerPsychTags").mapNotNull { parseEnumOrNull<PsychologicalTag>(it) },
            hasChildren = m.bool("hasChildren"),
            childrenList = children,
            hasSiblings = m.bool("hasSiblings"),
            siblingsList = siblings,
            includeParents = m.bool("includeParents"),
            motherName = m.str("motherName"),
            motherAge = m.str("motherAge"),
            motherIsDeceased = m.bool("motherIsDeceased"),
            motherPsychTags = m.strList("motherPsychTags").mapNotNull { parseEnumOrNull<PsychologicalTag>(it) },
            fatherName = m.str("fatherName"),
            fatherAge = m.str("fatherAge"),
            fatherIsDeceased = m.bool("fatherIsDeceased"),
            fatherPsychTags = m.strList("fatherPsychTags").mapNotNull { parseEnumOrNull<PsychologicalTag>(it) },
            parentsUnionType = parseEnum(m.str("parentsUnionType"), UnionType.MARRIED),
            clientMotherBond = parseEnum(m.str("clientMotherBond"), EmotionalRelationshipType.HARMONIOUS),
            clientFatherBond = parseEnum(m.str("clientFatherBond"), EmotionalRelationshipType.HARMONIOUS),
            parentsBond = parseEnum(m.str("parentsBond"), EmotionalRelationshipType.HARMONIOUS),
            hasStepParents = m.bool("hasStepParents"),
            stepParentsList = stepParents,
            hasExtendedFamily = m.bool("hasExtendedFamily"),
            extendedFamilyList = extended
        )
    }

    // ---- Map Helpers ----

    private fun Map<String, Any?>.str(key: String): String = (this[key] as? String).orEmpty()

    private fun Map<String, Any?>.bool(key: String): Boolean = (this[key] as? Boolean) ?: false

    private fun Map<String, Any?>.strList(key: String): List<String> =
        (this[key] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

    private inline fun <reified E : Enum<E>> parseEnum(raw: String, fallback: E): E =
        enumValues<E>().firstOrNull { it.name == raw } ?: fallback

    private inline fun <reified E : Enum<E>> parseEnumOrNull(raw: String): E? =
        enumValues<E>().firstOrNull { it.name == raw }
}

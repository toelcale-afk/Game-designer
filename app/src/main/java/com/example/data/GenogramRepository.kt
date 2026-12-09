package com.example.data

import com.example.model.EcoMapConnectionStrength
import com.example.model.EcoMapEnergyFlow
import com.example.model.EcoMapNode
import com.example.model.EcoMapSystemCategory
import com.example.model.EmotionalRelationship
import com.example.model.EmotionalRelationshipType
import com.example.model.FamilyUnion
import com.example.model.Gender
import com.example.model.GenogramCase
import com.example.model.MedicalTag
import com.example.model.Person
import com.example.model.PsychologicalTag
import com.example.model.UnionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class GenogramRepository {

    private val _cases = MutableStateFlow<List<GenogramCase>>(listOf(createSeedCase()))
    val cases: StateFlow<List<GenogramCase>> = _cases.asStateFlow()

    private val _activeCaseId = MutableStateFlow<String>(_cases.value.first().id)
    val activeCaseId: StateFlow<String> = _activeCaseId.asStateFlow()

    fun getActiveCase(): GenogramCase? {
        val id = _activeCaseId.value
        return _cases.value.find { it.id == id } ?: _cases.value.firstOrNull()
    }

    fun setActiveCase(caseId: String) {
        if (_cases.value.any { it.id == caseId }) {
            _activeCaseId.value = caseId
        }
    }

    fun restoreState(savedCases: List<GenogramCase>, savedActiveCaseId: String) {
        if (savedCases.isEmpty()) return
        _cases.value = savedCases
        _activeCaseId.value = if (savedCases.any { it.id == savedActiveCaseId }) {
            savedActiveCaseId
        } else {
            savedCases.first().id
        }
    }

    fun createNewCase(title: String, clientCode: String, therapistNotes: String = ""): GenogramCase {
        val newCase = GenogramCase(
            id = UUID.randomUUID().toString(),
            title = title.ifBlank { "New Assessment Case" },
            clientCode = clientCode.ifBlank { "CL-${System.currentTimeMillis() % 10000}" },
            createdDate = "Nov 2026",
            therapistNotes = therapistNotes
        )
        _cases.value = _cases.value + newCase
        _activeCaseId.value = newCase.id
        return newCase
    }

    fun saveCase(updated: GenogramCase) {
        val exists = _cases.value.any { it.id == updated.id }
        _cases.value = if (exists) {
            _cases.value.map { if (it.id == updated.id) updated else it }
        } else {
            _cases.value + updated
        }
    }

    fun deleteCase(caseId: String) {
        val updated = _cases.value.filterNot { it.id == caseId }
        _cases.value = if (updated.isEmpty()) listOf(createSeedCase()) else updated
        if (_activeCaseId.value == caseId) {
            _activeCaseId.value = _cases.value.first().id
        }
    }

    fun addOrUpdatePerson(caseId: String, person: Person) {
        val currentCase = _cases.value.find { it.id == caseId } ?: return
        val existingIndex = currentCase.members.indexOfFirst { it.id == person.id }
        val updatedMembers = if (existingIndex >= 0) {
            currentCase.members.toMutableList().apply { set(existingIndex, person) }
        } else {
            currentCase.members + person
        }

        // If this person is designated as the index person, update indexPersonId
        val updatedIndexId = if (person.isIndexPerson) person.id else {
            if (currentCase.indexPersonId == person.id) null else currentCase.indexPersonId
        }

        saveCase(currentCase.copy(members = updatedMembers, indexPersonId = updatedIndexId ?: currentCase.indexPersonId))
    }

    fun deletePerson(caseId: String, personId: String) {
        val currentCase = _cases.value.find { it.id == caseId } ?: return
        val updatedMembers = currentCase.members.filterNot { it.id == personId }
        val updatedUnions = currentCase.unions.filterNot { it.partner1Id == personId || it.partner2Id == personId }
            .map { it.copy(childrenIds = it.childrenIds.filterNot { cId -> cId == personId }) }
        val updatedRels = currentCase.emotionalRelationships.filterNot { it.involves(personId) }

        saveCase(
            currentCase.copy(
                members = updatedMembers,
                unions = updatedUnions,
                emotionalRelationships = updatedRels,
                indexPersonId = if (currentCase.indexPersonId == personId) null else currentCase.indexPersonId
            )
        )
    }

    fun addOrUpdateUnion(caseId: String, union: FamilyUnion) {
        val currentCase = _cases.value.find { it.id == caseId } ?: return
        val existingIndex = currentCase.unions.indexOfFirst { it.id == union.id }
        val updatedUnions = if (existingIndex >= 0) {
            currentCase.unions.toMutableList().apply { set(existingIndex, union) }
        } else {
            currentCase.unions + union
        }
        saveCase(currentCase.copy(unions = updatedUnions))
    }

    fun deleteUnion(caseId: String, unionId: String) {
        val currentCase = _cases.value.find { it.id == caseId } ?: return
        saveCase(currentCase.copy(unions = currentCase.unions.filterNot { it.id == unionId }))
    }

    fun addOrUpdateEmotionalRelationship(caseId: String, rel: EmotionalRelationship) {
        val currentCase = _cases.value.find { it.id == caseId } ?: return
        // Remove existing relationship between these two persons if any
        val filtered = currentCase.emotionalRelationships.filterNot {
            (it.person1Id == rel.person1Id && it.person2Id == rel.person2Id) ||
                    (it.person1Id == rel.person2Id && it.person2Id == rel.person1Id)
        }
        saveCase(currentCase.copy(emotionalRelationships = filtered + rel))
    }

    fun deleteEmotionalRelationship(caseId: String, relId: String) {
        val currentCase = _cases.value.find { it.id == caseId } ?: return
        saveCase(currentCase.copy(emotionalRelationships = currentCase.emotionalRelationships.filterNot { it.id == relId }))
    }

    fun updatePersonPosition(caseId: String, personId: String, x: Float, y: Float) {
        val currentCase = _cases.value.find { it.id == caseId } ?: return
        val updatedMembers = currentCase.members.map {
            if (it.id == personId) it.copy(customX = x, customY = y) else it
        }
        saveCase(currentCase.copy(members = updatedMembers))
    }

    fun resetAutoLayout(caseId: String) {
        val currentCase = _cases.value.find { it.id == caseId } ?: return
        val updatedMembers = currentCase.members.map { it.copy(customX = null, customY = null) }
        saveCase(currentCase.copy(members = updatedMembers))
    }

    fun addOrUpdateEcoMapNode(caseId: String, node: EcoMapNode) {
        val currentCase = _cases.value.find { it.id == caseId } ?: return
        val idx = currentCase.ecoMapNodes.indexOfFirst { it.id == node.id }
        val updatedNodes = if (idx >= 0) {
            currentCase.ecoMapNodes.toMutableList().apply { set(idx, node) }
        } else {
            currentCase.ecoMapNodes + node
        }
        saveCase(currentCase.copy(ecoMapNodes = updatedNodes))
    }

    fun deleteEcoMapNode(caseId: String, nodeId: String) {
        val currentCase = _cases.value.find { it.id == caseId } ?: return
        saveCase(currentCase.copy(ecoMapNodes = currentCase.ecoMapNodes.filterNot { it.id == nodeId }))
    }

    fun exportCaseAsText(c: GenogramCase): String {
        val sb = StringBuilder()
        val bps = c.biopsychosocial
        fun fmt(v: String, key: String? = null): String {
            val base = v.trim().ifBlank { "N/A" }
            val followUp = key?.let { bps.followUpFor(it) }
            val revisitTag = if (key != null && bps.revisitPromptKeys.contains(key)) " [Revisit later]" else ""
            val followUpTag = if (followUp != null && followUp.hasContent()) " (${followUp.formattedSummary()})" else ""
            return "$base$followUpTag$revisitTag"
        }

        sb.appendLine("=========================================")
        sb.appendLine("BIOPSYCHOSOCIAL ASSESSMENT & GENOGRAM REPORT")
        sb.appendLine("Case: ${c.title} (Code: ${c.clientCode})")
        sb.appendLine("Date: ${c.createdDate}")
        sb.appendLine("=========================================\n")

        if (bps.isPopulated()) {
            sb.appendLine("BIOPSYCHOSOCIAL ASSESSMENT")
            sb.appendLine("Client: ${fmt(bps.clientName)} | Pronouns: ${fmt(bps.pronouns)} | Worker: ${fmt(bps.workerName)} | Date: ${fmt(bps.assessmentDate)}")
            sb.appendLine("Identifying Information:")
            sb.appendLine(" • Birth Date: ${fmt(bps.birthDate)} | Ethnic Background: ${fmt(bps.ethnicBackground)} | Gender: ${bps.gender?.label ?: "N/A"}")
            sb.appendLine(" • Presenting Problem: ${fmt(bps.presentingProblem, com.example.model.BiopsychosocialPromptKeys.PRESENTING_PROBLEM)}")
            sb.appendLine(" • Mental Health Status (Daily Functioning & Coping): ${fmt(bps.mentalHealthStatusOverview, com.example.model.BiopsychosocialPromptKeys.MENTAL_HEALTH_COPING)}")
            sb.appendLine(" • Mental Health History & Prior Care: ${fmt(bps.mentalHealthHistoryDetails, com.example.model.BiopsychosocialPromptKeys.MENTAL_HEALTH_HISTORY)}")
            sb.appendLine("\nBiological Determinants:")
            sb.appendLine(" • Physical health conditions/illnesses/injuries: ${fmt(bps.physicalHealthConditions, com.example.model.BiopsychosocialPromptKeys.BIO_PHYSICAL_HEALTH)}")
            sb.appendLine(" • Current medications & compliance: ${fmt(bps.medicationsAndCompliance, com.example.model.BiopsychosocialPromptKeys.BIO_MEDICATIONS)}")
            sb.appendLine(" • Exercise, nutrition, and lifestyle habits: ${fmt(bps.exerciseNutritionLifestyle, com.example.model.BiopsychosocialPromptKeys.BIO_LIFESTYLE)}")
            sb.appendLine(" • Family medical history: ${fmt(bps.familyMedicalHistory, com.example.model.BiopsychosocialPromptKeys.BIO_FAMILY_MEDICAL)}")
            sb.appendLine(" • Substance use history: ${fmt(bps.substanceUseHistory, com.example.model.BiopsychosocialPromptKeys.BIO_SUBSTANCE_USE)}")
            sb.appendLine("\nPsychological Determinants:")
            sb.appendLine(" • Mood, affect, and emotional regulation: ${fmt(bps.moodAffectRegulation, com.example.model.BiopsychosocialPromptKeys.PSYCH_MOOD_AFFECT)}")
            sb.appendLine(" • Psychiatric diagnoses or treatment history: ${fmt(bps.psychiatricHistoryAndTreatment, com.example.model.BiopsychosocialPromptKeys.PSYCH_PSYCHIATRIC_HISTORY)}")
            sb.appendLine(" • Developmental stage & milestones: ${fmt(bps.developmentalStageMilestones, com.example.model.BiopsychosocialPromptKeys.PSYCH_DEVELOPMENTAL)}")
            sb.appendLine(" • Coping strategies & stress response: ${fmt(bps.copingAndStressResponse, com.example.model.BiopsychosocialPromptKeys.PSYCH_COPING)}")
            sb.appendLine(" • Intellectual/cognitive/perception/memory: ${fmt(bps.cognitivePerceptionMemory, com.example.model.BiopsychosocialPromptKeys.PSYCH_COGNITIVE)}")
            sb.appendLine("\nSocial Determinants:")
            sb.appendLine(" • Family supports & relationships: ${fmt(bps.familySupportsAndRelationships, com.example.model.BiopsychosocialPromptKeys.SOCIAL_FAMILY_SUPPORTS)}")
            sb.appendLine(" • Marital / relationship status & stability: ${fmt(bps.maritalStatusAndStability, com.example.model.BiopsychosocialPromptKeys.SOCIAL_MARITAL_STABILITY)}")
            sb.appendLine(" • Social network, friends & community: ${fmt(bps.socialNetworkCommunity, com.example.model.BiopsychosocialPromptKeys.SOCIAL_NETWORK_COMMUNITY)}")
            sb.appendLine(" • Cultural identity & well-being: ${fmt(bps.culturalIdentityInfluence, com.example.model.BiopsychosocialPromptKeys.SOCIAL_CULTURAL_IDENTITY)}")
            sb.appendLine("\nSpiritual Determinants:")
            sb.appendLine(" • Religious/spiritual beliefs & practices: ${fmt(bps.spiritualBeliefsPractices, com.example.model.BiopsychosocialPromptKeys.SPIRITUAL_BELIEFS)}")
            sb.appendLine(" • Faith community participation: ${fmt(bps.faithCommunityParticipation, com.example.model.BiopsychosocialPromptKeys.SPIRITUAL_COMMUNITY)}")
            sb.appendLine(" • Sources of hope, meaning & purpose: ${fmt(bps.hopeMeaningPurpose, com.example.model.BiopsychosocialPromptKeys.SPIRITUAL_HOPE_PURPOSE)}")
            sb.appendLine("\nEnvironmental Determinants:")
            sb.appendLine(" • Housing stability, safety & community: ${fmt(bps.housingSafetyCommunity, com.example.model.BiopsychosocialPromptKeys.ENV_HOUSING_SAFETY)}")
            sb.appendLine(" • School, agency & workplace environments: ${fmt(bps.schoolAgencyWorkplace, com.example.model.BiopsychosocialPromptKeys.ENV_SCHOOL_WORKPLACE)}")
            sb.appendLine(" • Financial stability & basic needs: ${fmt(bps.financialStabilityBasicNeeds, com.example.model.BiopsychosocialPromptKeys.ENV_FINANCIAL_NEEDS)}")
            sb.appendLine(" • Formal support, transportation & resources: ${fmt(bps.formalSupportTransportation, com.example.model.BiopsychosocialPromptKeys.ENV_FORMAL_RESOURCES)}")
            sb.appendLine(" • Environmental stressors or safety concerns: ${fmt(bps.environmentalStressorsSafety, com.example.model.BiopsychosocialPromptKeys.ENV_STRESSORS_SAFETY)}")
            sb.appendLine("\nEmployment History:")
            sb.appendLine(" • Employment status & work schedule: ${fmt(bps.employmentStatusSchedule, com.example.model.BiopsychosocialPromptKeys.EMP_STATUS_SCHEDULE)}")
            sb.appendLine(" • Work history, achievements & transitions: ${fmt(bps.workHistoryTransitions, com.example.model.BiopsychosocialPromptKeys.EMP_WORK_HISTORY)}")
            sb.appendLine(" • Educational background & vocational training: ${fmt(bps.educationVocationalTraining, com.example.model.BiopsychosocialPromptKeys.EMP_EDUCATION_TRAINING)}")
            sb.appendLine(" • Job stressors or workplace satisfaction: ${fmt(bps.jobStressorsSatisfaction, com.example.model.BiopsychosocialPromptKeys.EMP_JOB_STRESSORS)}")
            sb.appendLine("\nStrengths & Protective Factors:")
            sb.appendLine(fmt(bps.strengthsAndProtectiveFactors, com.example.model.BiopsychosocialPromptKeys.STRENGTHS_PROTECTIVE))
            sb.appendLine("\nImpressions:")
            sb.appendLine(fmt(bps.impressions, com.example.model.BiopsychosocialPromptKeys.IMPRESSIONS))
            sb.appendLine("\n-----------------------------------------\n")
        }

        sb.appendLine("ECO-MAP EXTERNAL SYSTEMS (${c.ecoMapNodes.size}):")
        if (c.ecoMapNodes.isEmpty()) {
            sb.appendLine(" None mapped.")
        } else {
            c.ecoMapNodes.forEach { n ->
                val note = if (n.notes.isNotBlank()) " — ${n.notes}" else ""
                sb.appendLine(" • ${n.label} [${n.category.displayName}]: ${n.strength.displayName} (${n.energyFlow.displayName})$note")
            }
        }

        sb.appendLine("\n1. THERAPIST INTAKE NOTES:")
        sb.appendLine(c.therapistNotes.ifBlank { "None documented." })
        sb.appendLine("\n2. FAMILY MEMBERS (${c.members.size}):")
        c.members.sortedWith(compareBy({ it.generation }, { it.birthOrder })).forEach { m ->
            val ipMark = if (m.isIndexPerson) " [IDENTIFIED PATIENT / IP]" else ""
            val decMark = if (m.isDeceased) " (Deceased ${m.deathYear ?: ""})" else ""
            val ageStr = m.age?.let { " - Age $it" } ?: ""
            sb.appendLine(" • [Gen ${m.generation}] ${m.fullName} (${m.gender.label}$ageStr$decMark)$ipMark")
            if (m.psychologicalTags.isNotEmpty()) {
                sb.appendLine("   - Psychological: ${m.psychologicalTags.joinToString { it.displayName }}")
            }
            if (m.medicalTags.isNotEmpty()) {
                sb.appendLine("   - Medical: ${m.medicalTags.joinToString { it.displayName }}")
            }
            if (m.occupation.isNotBlank()) sb.appendLine("   - Occupation: ${m.occupation}")
            if (m.notes.isNotBlank()) sb.appendLine("   - Clinical Notes: ${m.notes}")
        }

        sb.appendLine("\n3. UNIONS & MARRIAGES (${c.unions.size}):")
        val memberMap = c.members.associateBy { it.id }
        c.unions.forEach { u ->
            val p1 = memberMap[u.partner1Id]?.firstName ?: "Partner 1"
            val p2 = memberMap[u.partner2Id]?.firstName ?: "Partner 2"
            val yearStr = u.marriageYear?.let { " (m. $it)" } ?: ""
            val divStr = u.divorceYear?.let { " (div. $it)" } ?: ""
            val childrenStr = if (u.childrenIds.isNotEmpty()) {
                " -> Children: " + u.childrenIds.mapNotNull { memberMap[it]?.firstName }.joinToString()
            } else ""
            sb.appendLine(" • $p1 & $p2: ${u.unionType.displayName}$yearStr$divStr$childrenStr")
        }

        sb.appendLine("\n4. EMOTIONAL RELATIONSHIPS & DYNAMICS (${c.emotionalRelationships.size}):")
        c.emotionalRelationships.forEach { r ->
            val p1 = memberMap[r.person1Id]?.firstName ?: "Person 1"
            val p2 = memberMap[r.person2Id]?.firstName ?: "Person 2"
            val note = if (r.notes.isNotBlank()) " - \"${r.notes}\"" else ""
            sb.appendLine(" • $p1 <---> $p2: [${r.type.displayName}] ($note)")
        }
        sb.appendLine("\n=========================================")
        return sb.toString()
    }

    private fun createSeedCase(): GenogramCase {
        val caseId = "case-miller-torres"

        // Generation 0: Maternal Grandparents
        val gpaArthur = Person(
            id = "arthur-gpa",
            caseId = caseId,
            firstName = "Arthur",
            lastName = "Vance",
            gender = Gender.MALE,
            birthYear = 1938,
            deathYear = 2012,
            isDeceased = true,
            generation = 0,
            birthOrder = 1,
            psychologicalTags = listOf(PsychologicalTag.TRAUMA_PTSD),
            medicalTags = listOf(MedicalTag.HEART_DISEASE, MedicalTag.HYPERTENSION),
            occupation = "Factory Foreman (WWII era veteran)",
            notes = "Strict disciplinarian; combat PTSD history."
        )

        val gmaRuth = Person(
            id = "ruth-gma",
            caseId = caseId,
            firstName = "Ruth",
            lastName = "Vance",
            gender = Gender.FEMALE,
            birthYear = 1942,
            deathYear = 2021,
            isDeceased = true,
            generation = 0,
            birthOrder = 2,
            psychologicalTags = listOf(PsychologicalTag.DEPRESSION),
            medicalTags = listOf(MedicalTag.DEMENTIA_ALZHEIMERS),
            occupation = "Homemaker / Nurse",
            notes = "Chronic caregiver burnout; late-onset dementia."
        )

        // Generation 1: Parents
        val dadRobert = Person(
            id = "robert-dad",
            caseId = caseId,
            firstName = "Robert",
            lastName = "Miller",
            gender = Gender.MALE,
            birthYear = 1964,
            isDeceased = false,
            generation = 1,
            birthOrder = 1,
            psychologicalTags = listOf(PsychologicalTag.SUBSTANCE_ABUSE),
            medicalTags = listOf(MedicalTag.HYPERTENSION, MedicalTag.DIABETES),
            occupation = "Contractor",
            notes = "History of alcohol abuse since mid-30s. Estranged from daughter Sarah for 4 years."
        )

        val momElena = Person(
            id = "elena-mom",
            caseId = caseId,
            firstName = "Elena",
            lastName = "Vance-Miller",
            gender = Gender.FEMALE,
            birthYear = 1966,
            isDeceased = false,
            generation = 1,
            birthOrder = 2,
            psychologicalTags = listOf(PsychologicalTag.ANXIETY, PsychologicalTag.DEPRESSION),
            medicalTags = listOf(MedicalTag.AUTOIMMUNE),
            occupation = "High School Teacher",
            notes = "Intense anxiety; highly dependent/enmeshed with daughter Sarah."
        )

        // Generation 2: Client (Sarah), Sibling (Mark), and Partner (David)
        val ipSarah = Person(
            id = "sarah-ip",
            caseId = caseId,
            firstName = "Sarah",
            lastName = "Miller-Torres",
            gender = Gender.FEMALE,
            birthYear = 1994,
            isDeceased = false,
            isIndexPerson = true,
            generation = 2,
            birthOrder = 1,
            psychologicalTags = listOf(PsychologicalTag.DEPRESSION, PsychologicalTag.ANXIETY, PsychologicalTag.PANIC_DISORDER),
            medicalTags = listOf(MedicalTag.CHRONIC_PAIN),
            occupation = "Speech Therapist",
            notes = "Identified Patient. Presenting with severe generalized anxiety, panic attacks, and feeling torn between mother Elena and husband David."
        )

        val brotherMark = Person(
            id = "mark-brother",
            caseId = caseId,
            firstName = "Mark",
            lastName = "Miller",
            gender = Gender.MALE,
            birthYear = 1997,
            isDeceased = false,
            generation = 2,
            birthOrder = 2,
            psychologicalTags = listOf(PsychologicalTag.SUBSTANCE_ABUSE, PsychologicalTag.ADHD),
            medicalTags = emptyList(),
            occupation = "Graphic Designer",
            notes = "Lives out of state; distant from family drama; cannabis dependency."
        )

        val spouseDavid = Person(
            id = "david-spouse",
            caseId = caseId,
            firstName = "David",
            lastName = "Torres",
            gender = Gender.MALE,
            birthYear = 1992,
            isDeceased = false,
            generation = 2,
            birthOrder = 1,
            psychologicalTags = emptyList(),
            medicalTags = emptyList(),
            occupation = "Software Engineer",
            notes = "Supportive partner but frustrated with in-law boundaries and Sarah's mother calling multiple times a day."
        )

        // Generation 3: Children
        val childLeo = Person(
            id = "leo-child",
            caseId = caseId,
            firstName = "Leo",
            lastName = "Torres",
            gender = Gender.MALE,
            birthYear = 2018,
            isDeceased = false,
            generation = 3,
            birthOrder = 1,
            psychologicalTags = listOf(PsychologicalTag.ADHD),
            medicalTags = emptyList(),
            occupation = "Student (3rd Grade)",
            notes = "Diagnosed with ADHD last semester; highly energetic."
        )

        val childMaya = Person(
            id = "maya-child",
            caseId = caseId,
            firstName = "Maya",
            lastName = "Torres",
            gender = Gender.FEMALE,
            birthYear = 2021,
            isDeceased = false,
            generation = 3,
            birthOrder = 2,
            psychologicalTags = emptyList(),
            medicalTags = emptyList(),
            occupation = "Kindergarten",
            notes = "Observant, sensitive to parents arguing."
        )

        // Unions
        val unionGrandparents = FamilyUnion(
            id = "u-grandparents",
            caseId = caseId,
            partner1Id = gpaArthur.id,
            partner2Id = gmaRuth.id,
            unionType = UnionType.MARRIED,
            marriageYear = 1963,
            childrenIds = listOf(momElena.id),
            notes = "Traditional 49-year marriage until Arthur's passing."
        )

        val unionParents = FamilyUnion(
            id = "u-parents",
            caseId = caseId,
            partner1Id = dadRobert.id,
            partner2Id = momElena.id,
            unionType = UnionType.DIVORCED,
            marriageYear = 1990,
            separationYear = 2008,
            divorceYear = 2010,
            childrenIds = listOf(ipSarah.id, brotherMark.id),
            notes = "Bitter divorce following escalating alcohol abuse and infidelity."
        )

        val unionClient = FamilyUnion(
            id = "u-client",
            caseId = caseId,
            partner1Id = spouseDavid.id,
            partner2Id = ipSarah.id,
            unionType = UnionType.MARRIED,
            marriageYear = 2017,
            childrenIds = listOf(childLeo.id, childMaya.id),
            notes = "Married 9 years. Recent marital strain over mother-in-law boundaries."
        )

        // Emotional Relationships (Complex tagging)
        val rels = listOf(
            // Sarah & Elena: Enmeshed / Fused
            EmotionalRelationship(
                id = "rel-sarah-elena",
                caseId = caseId,
                person1Id = ipSarah.id,
                person2Id = momElena.id,
                type = EmotionalRelationshipType.VERY_CLOSE_FUSED,
                notes = "Elena relies on Sarah for emotional support and validation; daily boundary breaches."
            ),
            // Sarah & Robert (Father): Cut-off / Estranged
            EmotionalRelationship(
                id = "rel-sarah-robert",
                caseId = caseId,
                person1Id = ipSarah.id,
                person2Id = dadRobert.id,
                type = EmotionalRelationshipType.CUT_OFF,
                notes = "Estranged since 2022 after confrontation about drinking."
            ),
            // Robert & Elena: Conflictual
            EmotionalRelationship(
                id = "rel-robert-elena",
                caseId = caseId,
                person1Id = dadRobert.id,
                person2Id = momElena.id,
                type = EmotionalRelationshipType.CONFLICTUAL,
                notes = "High acrimony post-divorce; communicating only through children."
            ),
            // Sarah & David: Conflictual (Marital strain)
            EmotionalRelationship(
                id = "rel-sarah-david",
                caseId = caseId,
                person1Id = ipSarah.id,
                person2Id = spouseDavid.id,
                type = EmotionalRelationshipType.CONFLICTUAL,
                notes = "Frequent arguments centered on boundaries with Elena."
            ),
            // Elena & David: Conflictual (In-law friction)
            EmotionalRelationship(
                id = "rel-elena-david",
                caseId = caseId,
                person1Id = momElena.id,
                person2Id = spouseDavid.id,
                type = EmotionalRelationshipType.CONFLICTUAL,
                notes = "David feels undermined by Elena's unannounced visits."
            ),
            // Sarah & Brother Mark: Distant
            EmotionalRelationship(
                id = "rel-sarah-mark",
                caseId = caseId,
                person1Id = ipSarah.id,
                person2Id = brotherMark.id,
                type = EmotionalRelationshipType.DISTANT,
                notes = "Call only on holidays; Mark avoids family tension."
            ),
            // Sarah & Son Leo: Close
            EmotionalRelationship(
                id = "rel-sarah-leo",
                caseId = caseId,
                person1Id = ipSarah.id,
                person2Id = childLeo.id,
                type = EmotionalRelationshipType.CLOSE,
                notes = "Warm maternal bond; actively managing school accommodations."
            ),
            // David & Son Leo: Harmonious
            EmotionalRelationship(
                id = "rel-david-leo",
                caseId = caseId,
                person1Id = spouseDavid.id,
                person2Id = childLeo.id,
                type = EmotionalRelationshipType.HARMONIOUS,
                notes = "Coaches Leo's weekend soccer."
            )
        )

        val seedEcoNodes = listOf(
            EcoMapNode(
                id = "eco-work",
                label = "Speech Therapy Clinic",
                category = EcoMapSystemCategory.WORK_EMPLOYMENT,
                strength = EcoMapConnectionStrength.STRONG,
                energyFlow = EcoMapEnergyFlow.MUTUAL,
                notes = "Supportive colleagues; demanding caseload"
            ),
            EcoMapNode(
                id = "eco-school",
                label = "Leo's Elementary School",
                category = EcoMapSystemCategory.EDUCATION,
                strength = EcoMapConnectionStrength.TENUOUS,
                energyFlow = EcoMapEnergyFlow.OUT_FROM_CLIENT,
                notes = "Coordinating ADHD IEP meetings"
            ),
            EcoMapNode(
                id = "eco-friends",
                label = "Close Friends Group",
                category = EcoMapSystemCategory.FRIENDS_SOCIAL,
                strength = EcoMapConnectionStrength.STRONG,
                energyFlow = EcoMapEnergyFlow.INTO_CLIENT,
                notes = "Weekly check-ins and childcare support"
            ),
            EcoMapNode(
                id = "eco-healthcare",
                label = "Primary Care & Therapy",
                category = EcoMapSystemCategory.HEALTHCARE_FORMAL,
                strength = EcoMapConnectionStrength.STRONG,
                energyFlow = EcoMapEnergyFlow.INTO_CLIENT,
                notes = "Weekly counseling and chronic pain management"
            )
        )

        return GenogramCase(
            id = caseId,
            title = "The Miller-Torres Family",
            clientCode = "MT-9942",
            createdDate = "Nov 1, 2026",
            therapistNotes = "Intake assessment with Sarah Miller-Torres. Patient presents with severe anxiety, panic symptoms, and somatic complaints. Bowenian family systems evaluation reveals active triangulation between Elena, Sarah, and David, with multi-generational substance abuse from paternal line and affective disorder across maternal line.",
            indexPersonId = ipSarah.id,
            members = listOf(gpaArthur, gmaRuth, dadRobert, momElena, ipSarah, brotherMark, spouseDavid, childLeo, childMaya),
            unions = listOf(unionGrandparents, unionParents, unionClient),
            emotionalRelationships = rels,
            ecoMapNodes = seedEcoNodes
        )
    }
}

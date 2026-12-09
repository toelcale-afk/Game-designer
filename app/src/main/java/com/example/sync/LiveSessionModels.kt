package com.example.sync

import com.example.model.EcoMapConnectionStrength
import com.example.model.EcoMapEnergyFlow
import com.example.model.EcoMapNode
import com.example.model.EcoMapSystemCategory
import com.example.model.EmotionalRelationship
import com.example.model.EmotionalRelationshipType
import com.example.model.FamilyUnion
import com.example.model.Gender
import com.example.model.GenogramCase
import com.example.model.Person
import com.example.model.PsychologicalTag
import com.example.model.UnionType
import com.example.ui.questionnaire.InterviewCatalog
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Calendar

enum class AppDeviceRole(val label: String) {
    PRACTITIONER_HOST("Practitioner Host"),
    CLIENT_VIEWER("Client Viewer")
}

enum class ClientViewMode(val wireValue: String, val displayName: String) {
    GUIDED_STEP("GUIDED_STEP", "Guided Prompt"),
    GENOGRAM("GENOGRAM", "Family Genogram"),
    ECO_MAP("ECO_MAP", "Support Eco-Map");

    companion object {
        fun fromWire(raw: String?): ClientViewMode {
            return entries.firstOrNull { it.wireValue == raw } ?: GUIDED_STEP
        }
    }
}

/**
 * Strictly filtered client-safe representation of a Genogram person.
 * Private practitioner notes, medical/psychological narrative tags, and occupation are intentionally omitted.
 */
data class ClientSafeNode(
    val id: String = "",
    val firstName: String = "",
    val gender: String = Gender.UNKNOWN.name,
    val age: Int? = null,
    val indexPerson: Boolean = false,
    val deceased: Boolean = false,
    val generation: Int = 2,
    val birthOrder: Int = 1,
    val customX: Float? = null,
    val customY: Float? = null,
    val substanceUse: Boolean = false
) {
    fun toMap(): Map<String, Any> = buildMap {
        put("id", id)
        put("firstName", firstName.take(60))
        put("gender", gender)
        if (age != null) put("age", age)
        put("indexPerson", indexPerson)
        put("deceased", deceased)
        put("generation", generation)
        put("birthOrder", birthOrder)
        if (customX != null) put("customX", customX.toDouble())
        if (customY != null) put("customY", customY.toDouble())
        put("substanceUse", substanceUse)
    }

    companion object {
        fun fromMap(map: Map<String, Any?>): ClientSafeNode = ClientSafeNode(
            id = (map["id"] as? String).orEmpty(),
            firstName = (map["firstName"] as? String).orEmpty(),
            gender = (map["gender"] as? String) ?: Gender.UNKNOWN.name,
            age = (map["age"] as? Number)?.toInt(),
            indexPerson = (map["indexPerson"] as? Boolean) ?: false,
            deceased = (map["deceased"] as? Boolean) ?: false,
            generation = (map["generation"] as? Number)?.toInt() ?: 2,
            birthOrder = (map["birthOrder"] as? Number)?.toInt() ?: 1,
            customX = (map["customX"] as? Number)?.toFloat(),
            customY = (map["customY"] as? Number)?.toFloat(),
            substanceUse = (map["substanceUse"] as? Boolean) ?: false
        )
    }
}

data class ClientSafeUnion(
    val id: String = "",
    val partner1Id: String = "",
    val partner2Id: String = "",
    val unionType: String = UnionType.MARRIED.name,
    val childrenIds: List<String> = emptyList()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "partner1Id" to partner1Id,
        "partner2Id" to partner2Id,
        "unionType" to unionType,
        "childrenIds" to childrenIds.take(20)
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): ClientSafeUnion {
            val rawChildren = (map["childrenIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            return ClientSafeUnion(
                id = (map["id"] as? String).orEmpty(),
                partner1Id = (map["partner1Id"] as? String).orEmpty(),
                partner2Id = (map["partner2Id"] as? String).orEmpty(),
                unionType = (map["unionType"] as? String) ?: UnionType.MARRIED.name,
                childrenIds = rawChildren
            )
        }
    }
}

data class ClientSafeRelationship(
    val id: String = "",
    val person1Id: String = "",
    val person2Id: String = "",
    val type: String = EmotionalRelationshipType.HARMONIOUS.name
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "person1Id" to person1Id,
        "person2Id" to person2Id,
        "type" to type
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): ClientSafeRelationship = ClientSafeRelationship(
            id = (map["id"] as? String).orEmpty(),
            person1Id = (map["person1Id"] as? String).orEmpty(),
            person2Id = (map["person2Id"] as? String).orEmpty(),
            type = (map["type"] as? String) ?: EmotionalRelationshipType.HARMONIOUS.name
        )
    }
}

data class ClientSafeEcoMapNode(
    val id: String = "",
    val label: String = "",
    val category: String = EcoMapSystemCategory.FRIENDS_SOCIAL.name,
    val strength: String = EcoMapConnectionStrength.STRONG.name,
    val energyFlow: String = EcoMapEnergyFlow.MUTUAL.name
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "label" to label.take(80),
        "category" to category,
        "strength" to strength,
        "energyFlow" to energyFlow
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): ClientSafeEcoMapNode = ClientSafeEcoMapNode(
            id = (map["id"] as? String).orEmpty(),
            label = (map["label"] as? String).orEmpty(),
            category = (map["category"] as? String) ?: EcoMapSystemCategory.FRIENDS_SOCIAL.name,
            strength = (map["strength"] as? String) ?: EcoMapConnectionStrength.STRONG.name,
            energyFlow = (map["energyFlow"] as? String) ?: EcoMapEnergyFlow.MUTUAL.name
        )
    }
}

/**
 * Normalized `[0f..1f]` rectangular area drawn by the Practitioner Host to unlock
 * only that specific portion of the Client Tablet screen for pointing/viewing.
 */
data class UnlockedRegionRect(
    val active: Boolean = false,
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    fun normalized(): UnlockedRegionRect {
        val l = minOf(left, right).coerceIn(0f, 1f)
        val r = maxOf(left, right).coerceIn(0f, 1f)
        val t = minOf(top, bottom).coerceIn(0f, 1f)
        val b = maxOf(top, bottom).coerceIn(0f, 1f)
        val hasUsableSize = active && (r - l) >= 0.04f && (b - t) >= 0.04f
        return if (hasUsableSize) {
            UnlockedRegionRect(active = true, left = l, top = t, right = r, bottom = b)
        } else {
            UnlockedRegionRect(active = false, left = 0f, top = 0f, right = 1f, bottom = 1f)
        }
    }

    fun contains(x: Float, y: Float): Boolean {
        if (!active) return true
        return x in left..right && y in top..bottom
    }
}

/**
 * Filtered real-time snapshot stored at `sessions/{sessionId}/public/clientView`.
 * Never includes private practitioner notes, clinical impressions, or interviewer cues.
 */
data class ClientViewState(
    val sessionCode: String = "",
    val hostUid: String = "",
    val viewerUid: String = "",
    val passcodeHash: String = "",
    val status: String = "ACTIVE",
    val activeViewMode: ClientViewMode = ClientViewMode.GUIDED_STEP,
    val paused: Boolean = false,
    val allowClientSpelling: Boolean = false,
    val spellingPromptLabel: String = "Type how to spell a name",
    val unlockedRegion: UnlockedRegionRect = UnlockedRegionRect(),
    val domainTitle: String = "",
    val stepTitle: String = "",
    val stepNumber: Int = 1,
    val totalSteps: Int = 21,
    val promptText: String = "",
    val secondaryPromptText: String = "",
    val clientLabel: String = "Client",
    val genogramNodes: List<ClientSafeNode> = emptyList(),
    val genogramUnions: List<ClientSafeUnion> = emptyList(),
    val genogramRelationships: List<ClientSafeRelationship> = emptyList(),
    val ecoMapNodes: List<ClientSafeEcoMapNode> = emptyList()
) {
    fun toReadOnlyGenogramCase(): GenogramCase {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val members = genogramNodes.map { node ->
            val gender = Gender.entries.firstOrNull { it.name == node.gender } ?: Gender.UNKNOWN
            Person(
                id = node.id,
                caseId = sessionCode,
                firstName = node.firstName,
                gender = gender,
                birthYear = node.age?.let { currentYear - it },
                isIndexPerson = node.indexPerson,
                isDeceased = node.deceased,
                generation = node.generation,
                birthOrder = node.birthOrder,
                psychologicalTags = if (node.substanceUse) listOf(PsychologicalTag.SUBSTANCE_ABUSE) else emptyList(),
                customX = node.customX,
                customY = node.customY
            )
        }
        val unions = genogramUnions.map { u ->
            val unionType = UnionType.entries.firstOrNull { it.name == u.unionType } ?: UnionType.MARRIED
            FamilyUnion(
                id = u.id,
                caseId = sessionCode,
                partner1Id = u.partner1Id,
                partner2Id = u.partner2Id,
                unionType = unionType,
                childrenIds = u.childrenIds
            )
        }
        val relationships = genogramRelationships.map { r ->
            val relType = EmotionalRelationshipType.entries.firstOrNull { it.name == r.type }
                ?: EmotionalRelationshipType.HARMONIOUS
            EmotionalRelationship(
                id = r.id,
                caseId = sessionCode,
                person1Id = r.person1Id,
                person2Id = r.person2Id,
                type = relType
            )
        }
        val ecoNodes = ecoMapNodes.map { e ->
            val category = EcoMapSystemCategory.entries.firstOrNull { it.name == e.category }
                ?: EcoMapSystemCategory.FRIENDS_SOCIAL
            val strength = EcoMapConnectionStrength.entries.firstOrNull { it.name == e.strength }
                ?: EcoMapConnectionStrength.STRONG
            val flow = EcoMapEnergyFlow.entries.firstOrNull { it.name == e.energyFlow }
                ?: EcoMapEnergyFlow.MUTUAL
            EcoMapNode(
                id = e.id,
                label = e.label,
                category = category,
                strength = strength,
                energyFlow = flow
            )
        }
        return GenogramCase(
            id = sessionCode,
            title = clientLabel,
            clientCode = sessionCode,
            indexPersonId = members.firstOrNull { it.isIndexPerson }?.id,
            members = members,
            unions = unions,
            emotionalRelationships = relationships,
            ecoMapNodes = ecoNodes
        )
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromFirestoreMap(data: Map<String, Any?>): ClientViewState {
            val nodes = (data["genogramNodes"] as? List<*>)
                ?.mapNotNull { it as? Map<String, Any?> }
                ?.map { ClientSafeNode.fromMap(it) }
                ?: emptyList()
            val unions = (data["genogramUnions"] as? List<*>)
                ?.mapNotNull { it as? Map<String, Any?> }
                ?.map { ClientSafeUnion.fromMap(it) }
                ?: emptyList()
            val rels = (data["genogramRelationships"] as? List<*>)
                ?.mapNotNull { it as? Map<String, Any?> }
                ?.map { ClientSafeRelationship.fromMap(it) }
                ?: emptyList()
            val eco = (data["ecoMapNodes"] as? List<*>)
                ?.mapNotNull { it as? Map<String, Any?> }
                ?.map { ClientSafeEcoMapNode.fromMap(it) }
                ?: emptyList()

            val region = UnlockedRegionRect(
                active = (data["unlockRegionActive"] as? Boolean) ?: false,
                left = (data["unlockRegionLeft"] as? Number)?.toFloat() ?: 0f,
                top = (data["unlockRegionTop"] as? Number)?.toFloat() ?: 0f,
                right = (data["unlockRegionRight"] as? Number)?.toFloat() ?: 1f,
                bottom = (data["unlockRegionBottom"] as? Number)?.toFloat() ?: 1f
            ).normalized()

            return ClientViewState(
                sessionCode = (data["sessionCode"] as? String).orEmpty(),
                hostUid = (data["hostUid"] as? String).orEmpty(),
                viewerUid = (data["viewerUid"] as? String).orEmpty(),
                passcodeHash = (data["passcodeHash"] as? String).orEmpty(),
                status = (data["status"] as? String) ?: "ACTIVE",
                activeViewMode = ClientViewMode.fromWire(data["activeViewMode"] as? String),
                paused = (data["paused"] as? Boolean) ?: false,
                allowClientSpelling = (data["allowClientSpelling"] as? Boolean) ?: false,
                spellingPromptLabel = (data["spellingPromptLabel"] as? String).orEmpty()
                    .ifBlank { "Type how to spell a name" },
                unlockedRegion = region,
                domainTitle = (data["domainTitle"] as? String).orEmpty(),
                stepTitle = (data["stepTitle"] as? String).orEmpty(),
                stepNumber = (data["stepNumber"] as? Number)?.toInt() ?: 1,
                totalSteps = (data["totalSteps"] as? Number)?.toInt() ?: 21,
                promptText = (data["promptText"] as? String).orEmpty(),
                secondaryPromptText = (data["secondaryPromptText"] as? String).orEmpty(),
                clientLabel = (data["clientLabel"] as? String).orEmpty().ifBlank { "Client" },
                genogramNodes = nodes,
                genogramUnions = unions,
                genogramRelationships = rels,
                ecoMapNodes = eco
            )
        }
    }
}

data class ClientSpellingSubmission(
    val text: String = "",
    val submittedAtMs: Long = 0L
)

data class ClientPointerState(
    val hostUid: String = "",
    val viewerUid: String = "",
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val active: Boolean = false,
    val viewMode: ClientViewMode = ClientViewMode.GUIDED_STEP,
    val clientTimestampMs: Long = 0L,
    val spellingText: String = "",
    val spellingTimestampMs: Long = 0L
) {
    companion object {
        fun fromFirestoreMap(data: Map<String, Any?>): ClientPointerState = ClientPointerState(
            hostUid = (data["hostUid"] as? String).orEmpty(),
            viewerUid = (data["viewerUid"] as? String).orEmpty(),
            x = ((data["x"] as? Number)?.toFloat() ?: 0.5f).coerceIn(0f, 1f),
            y = ((data["y"] as? Number)?.toFloat() ?: 0.5f).coerceIn(0f, 1f),
            active = (data["active"] as? Boolean) ?: false,
            viewMode = ClientViewMode.fromWire(data["viewMode"] as? String),
            clientTimestampMs = (data["clientTimestampMs"] as? Number)?.toLong() ?: 0L,
            spellingText = (data["spellingText"] as? String).orEmpty().take(120),
            spellingTimestampMs = (data["spellingTimestampMs"] as? Number)?.toLong() ?: 0L
        )
    }
}

object SessionSyncHelper {
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun generateSessionCode(): String {
        return buildString(6) {
            repeat(6) {
                append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)])
            }
        }
    }

    fun isValidSessionCode(code: String): Boolean {
        return code.length == 6 && code.all { it in 'A'..'Z' || it in '0'..'9' }
    }

    fun isValidPasscode(pin: String): Boolean {
        return pin.length == 4 && pin.all { it.isDigit() }
    }

    fun buildQrJoinUri(sessionCode: String): String = "therageno://join/${sessionCode.uppercase()}"

    fun parseJoinCodeFromInput(raw: String): String {
        val trimmed = raw.trim()
        val afterJoin = if (trimmed.contains("join/", ignoreCase = true)) {
            trimmed.substringAfterLast("join/").substringBefore("?").substringBefore("/")
        } else {
            trimmed
        }
        return afterJoin.uppercase().filter { it.isLetterOrDigit() }.take(6)
    }

    fun hashPasscode(sessionCode: String, pin4: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${sessionCode.uppercase()}:$pin4".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyPasscode(sessionCode: String, enteredPin: String, expectedHash: String): Boolean {
        if (!isValidPasscode(enteredPin) || expectedHash.length != 64) return false
        return hashPasscode(sessionCode, enteredPin) == expectedHash
    }

    /**
     * Produces a strictly client-safe prompt pair for a guided interview step.
     * Deliberately excludes interviewer transition cues, clinical impressions, and practitioner notes.
     */
    fun clientFacingPromptsForStep(stepIndex: Int): Pair<String, String> {
        return when (stepIndex) {
            0 -> "Welcome. We will walk through your background and key supports together at a comfortable pace." to
                "Let's confirm your basic identifying details first."
            1 -> "What brings you here today, or what feels most important to focus on?" to ""
            2 -> "How have you been managing day-to-day stress, routines, and coping lately?" to ""
            3 -> "Have there been any past or ongoing mental health concerns or prior care you would like to share?" to ""
            4 -> "Current physical health conditions, illnesses, or injuries?" to
                "Current medications, use of pharmaceuticals, and how that routine feels?"
            5 -> "How do your daily exercise, nutrition, sleep, and lifestyle habits look?" to
                "Are there any notable medical conditions in your family history?"
            6 -> "What has your experience been with alcohol, prescription medications, or other substances?" to ""
            7 -> "How would you describe your mood, emotions, and emotional balance lately?" to
                "Have you had any past psychiatric diagnoses or counseling/treatment?"
            8 -> "How are things going across life milestones, coping strategies, and day-to-day focus or memory?" to ""
            9 -> "Who are the key people in your family and primary support system?" to
                "How would you describe your primary partnership or relationship stability?"
            10 -> "Who makes up your broader social network, friendships, and community groups?" to
                "How do your cultural identity, traditions, and values influence your well-being?"
            11 -> "What spiritual or religious beliefs, practices, or faith communities feel meaningful to you?" to
                "What gives you hope, meaning, and a sense of purpose?"
            12 -> "How stable and safe do your home and immediate neighborhood feel?" to
                "How are your school, agency, or workplace environments?"
            13 -> "How is your financial stability and access to basics like food, utilities, and transportation?" to
                "Are there any environmental stressors or safety concerns in your surroundings?"
            14 -> "What is your current employment status and typical work schedule?" to
                "What work history, achievements, or career transitions stand out to you?"
            15 -> "What educational background or vocational training have you completed?" to
                "What brings satisfaction or stress in your work life?"
            16 -> "What personal strengths, values, resilience, or protective supports have helped carry you through?" to
                "Take a moment to reflect on what helps keep you grounded."
            // Step 17 is Practitioner Impressions — NEVER share practitioner impressions with the client!
            17 -> "Thank you for sharing openly today. Take a quiet breath while we review our conversation." to
                "You can tap anywhere on the screen if there is something you would like to revisit."
            18 -> "Let's map out the external systems and community supports around you." to
                "Tap any system circle on the screen to point it out."
            19 -> "Let's look at the key people in your family tree together." to
                "Tap any person on the screen if you want to focus on them."
            20 -> "Let's review the family relationships and connections we mapped together." to
                "Tap anywhere on the screen to highlight a person or bond."
            else -> "We are working through your assessment together." to ""
        }
    }

    /**
     * Filters the active practitioner state into a strictly client-safe [ClientViewState].
     * Private notes, impressions, follow-up metadata, and interviewer cues are stripped by design.
     */
    fun buildFilteredClientView(
        sessionCode: String,
        hostUid: String,
        viewerUid: String,
        passcodeHash: String,
        activeViewMode: ClientViewMode,
        paused: Boolean,
        stepIndex: Int,
        activeCase: GenogramCase,
        allowClientSpelling: Boolean = false,
        spellingPromptLabel: String = "Type how to spell a name",
        unlockedRegion: UnlockedRegionRect = UnlockedRegionRect()
    ): ClientViewState {
        val safeStepIndex = stepIndex.coerceIn(0, InterviewCatalog.steps.lastIndex)
        val meta = InterviewCatalog.steps[safeStepIndex]
        val (primaryPrompt, secondaryPrompt) = clientFacingPromptsForStep(safeStepIndex)

        // Never leak "Impressions" domain title — keep client view reflective & calm
        val safeDomain = if (safeStepIndex == 17) "Reflection" else meta.domain
        val safeStepTitle = if (safeStepIndex == 17) "Wrapping Up Together" else meta.title

        val clientFirstName = activeCase.biopsychosocial.clientName
            .trim()
            .split(" ")
            .firstOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: activeCase.members.firstOrNull { it.isIndexPerson }?.firstName
            ?: "Client"

        val safeNodes = activeCase.members.take(40).map { p ->
            ClientSafeNode(
                id = p.id,
                firstName = p.firstName,
                gender = p.gender.name,
                age = p.age,
                indexPerson = p.isIndexPerson,
                deceased = p.isDeceased,
                generation = p.generation,
                birthOrder = p.birthOrder,
                customX = p.customX,
                customY = p.customY,
                substanceUse = p.psychologicalTags.contains(PsychologicalTag.SUBSTANCE_ABUSE)
            )
        }
        val safeUnions = activeCase.unions.take(30).map { u ->
            ClientSafeUnion(
                id = u.id,
                partner1Id = u.partner1Id,
                partner2Id = u.partner2Id,
                unionType = u.unionType.name,
                childrenIds = u.childrenIds.take(20)
            )
        }
        val safeRels = activeCase.emotionalRelationships.take(60).map { r ->
            ClientSafeRelationship(
                id = r.id,
                person1Id = r.person1Id,
                person2Id = r.person2Id,
                type = r.type.name
            )
        }
        val safeEco = activeCase.ecoMapNodes.take(30).map { e ->
            ClientSafeEcoMapNode(
                id = e.id,
                label = e.label,
                category = e.category.name,
                strength = e.strength.name,
                energyFlow = e.energyFlow.name
            )
        }

        return ClientViewState(
            sessionCode = sessionCode,
            hostUid = hostUid,
            viewerUid = viewerUid,
            passcodeHash = passcodeHash,
            status = "ACTIVE",
            activeViewMode = activeViewMode,
            paused = paused,
            allowClientSpelling = allowClientSpelling,
            spellingPromptLabel = spellingPromptLabel.take(120).ifBlank { "Type how to spell a name" },
            unlockedRegion = unlockedRegion.normalized(),
            domainTitle = safeDomain.take(120),
            stepTitle = safeStepTitle.take(160),
            stepNumber = safeStepIndex + 1,
            totalSteps = InterviewCatalog.steps.size,
            promptText = primaryPrompt.take(800),
            secondaryPromptText = secondaryPrompt.take(800),
            clientLabel = clientFirstName.take(120),
            genogramNodes = safeNodes,
            genogramUnions = safeUnions,
            genogramRelationships = safeRels,
            ecoMapNodes = safeEco
        )
    }
}

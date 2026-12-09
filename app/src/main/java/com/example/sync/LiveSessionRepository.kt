package com.example.sync

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.tasks.await

interface LiveSessionTransport {
    suspend fun startHostSession(
        sessionCode: String,
        passcodeHash: String,
        initialView: ClientViewState
    ): Result<Unit>

    suspend fun pushClientView(
        sessionCode: String,
        view: ClientViewState
    ): Result<Unit>

    suspend fun setClientPaused(
        sessionCode: String,
        paused: Boolean
    ): Result<Unit>

    suspend fun setAllowClientSpelling(
        sessionCode: String,
        enabled: Boolean,
        promptLabel: String = "Type how to spell a name"
    ): Result<Unit>

    suspend fun setUnlockedRegion(
        sessionCode: String,
        region: UnlockedRegionRect
    ): Result<Unit>

    suspend fun endHostSession(sessionCode: String): Result<Unit>

    suspend fun joinClientSession(sessionCode: String): Result<ClientViewState>

    fun observeClientView(sessionCode: String): Flow<ClientViewState>

    fun observeClientPointer(sessionCode: String): Flow<ClientPointerState>

    suspend fun updateClientPointer(
        sessionCode: String,
        x: Float,
        y: Float,
        active: Boolean,
        viewMode: ClientViewMode,
        clientTimestampMs: Long
    ): Result<Unit>

    suspend fun sendClientSpelling(
        sessionCode: String,
        text: String,
        timestampMs: Long
    ): Result<Unit>
}

class FirestoreLiveSessionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : LiveSessionTransport {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google before starting or joining a live session.")
        }
        return uid
    }

    private fun sessionRef(sessionCode: String) =
        db.collection("sessions").document(sessionCode)

    private fun clientViewRef(sessionCode: String) =
        db.collection("sessions").document(sessionCode).collection("public").document("clientView")

    private fun pointerRef(sessionCode: String) =
        db.collection("sessions").document(sessionCode).collection("pointer").document("client")

    override suspend fun startHostSession(
        sessionCode: String,
        passcodeHash: String,
        initialView: ClientViewState
    ): Result<Unit> {
        val path = "sessions/$sessionCode"
        return try {
            val uid = requireUserId()
            require(SessionSyncHelper.isValidSessionCode(sessionCode)) { "Session code must be 6 uppercase letters or digits." }
            require(passcodeHash.length == 64) { "Invalid passcode hash." }

            val batch = db.batch()
            val sessionPayload = mapOf(
                "hostUid" to uid,
                "viewerUid" to "",
                "sessionCode" to sessionCode,
                "passcodeHash" to passcodeHash,
                "status" to "ACTIVE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val clientViewPayload = buildClientViewCreateMap(
                uid = uid,
                sessionCode = sessionCode,
                passcodeHash = passcodeHash,
                view = initialView
            )
            val pointerPayload = mapOf(
                "hostUid" to uid,
                "viewerUid" to "",
                "x" to 0.5,
                "y" to 0.5,
                "active" to false,
                "viewMode" to initialView.activeViewMode.wireValue,
                "clientTimestampMs" to 0L,
                "spellingText" to "",
                "spellingTimestampMs" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            batch.set(sessionRef(sessionCode), sessionPayload)
            batch.set(clientViewRef(sessionCode), clientViewPayload)
            batch.set(pointerRef(sessionCode), pointerPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun pushClientView(
        sessionCode: String,
        view: ClientViewState
    ): Result<Unit> {
        val path = "sessions/$sessionCode/public/clientView"
        return try {
            requireUserId()
            require(SessionSyncHelper.isValidSessionCode(sessionCode)) { "Invalid session code." }

            val region = view.unlockedRegion.normalized()
            val updatePayload = mapOf(
                "domainTitle" to view.domainTitle.take(120),
                "stepTitle" to view.stepTitle.take(160),
                "stepNumber" to view.stepNumber.coerceIn(1, 50),
                "totalSteps" to view.totalSteps.coerceIn(1, 50),
                "promptText" to view.promptText.take(800),
                "secondaryPromptText" to view.secondaryPromptText.take(800),
                "activeViewMode" to view.activeViewMode.wireValue,
                "paused" to view.paused,
                "allowClientSpelling" to view.allowClientSpelling,
                "spellingPromptLabel" to view.spellingPromptLabel.take(120),
                "unlockRegionActive" to region.active,
                "unlockRegionLeft" to region.left.toDouble(),
                "unlockRegionTop" to region.top.toDouble(),
                "unlockRegionRight" to region.right.toDouble(),
                "unlockRegionBottom" to region.bottom.toDouble(),
                "clientLabel" to view.clientLabel.take(120),
                "genogramNodes" to view.genogramNodes.take(40).map { it.toMap() },
                "genogramUnions" to view.genogramUnions.take(30).map { it.toMap() },
                "genogramRelationships" to view.genogramRelationships.take(60).map { it.toMap() },
                "ecoMapNodes" to view.ecoMapNodes.take(30).map { it.toMap() },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            clientViewRef(sessionCode).update(updatePayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun setClientPaused(
        sessionCode: String,
        paused: Boolean
    ): Result<Unit> {
        val path = "sessions/$sessionCode/public/clientView"
        return try {
            requireUserId()
            clientViewRef(sessionCode).update(
                mapOf(
                    "paused" to paused,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun setAllowClientSpelling(
        sessionCode: String,
        enabled: Boolean,
        promptLabel: String
    ): Result<Unit> {
        val path = "sessions/$sessionCode/public/clientView"
        return try {
            requireUserId()
            clientViewRef(sessionCode).update(
                mapOf(
                    "allowClientSpelling" to enabled,
                    "spellingPromptLabel" to promptLabel.take(120).ifBlank { "Type how to spell a name" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun setUnlockedRegion(
        sessionCode: String,
        region: UnlockedRegionRect
    ): Result<Unit> {
        val path = "sessions/$sessionCode/public/clientView"
        return try {
            requireUserId()
            val normalized = region.normalized()
            clientViewRef(sessionCode).update(
                mapOf(
                    "unlockRegionActive" to normalized.active,
                    "unlockRegionLeft" to normalized.left.toDouble(),
                    "unlockRegionTop" to normalized.top.toDouble(),
                    "unlockRegionRight" to normalized.right.toDouble(),
                    "unlockRegionBottom" to normalized.bottom.toDouble(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun endHostSession(sessionCode: String): Result<Unit> {
        val path = "sessions/$sessionCode"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                sessionRef(sessionCode),
                mapOf("status" to "ENDED", "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                clientViewRef(sessionCode),
                mapOf("status" to "ENDED", "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun joinClientSession(sessionCode: String): Result<ClientViewState> {
        val normalized = SessionSyncHelper.parseJoinCodeFromInput(sessionCode)
        val path = "sessions/$normalized/public/clientView"
        return try {
            val uid = requireUserId()
            require(SessionSyncHelper.isValidSessionCode(normalized)) {
                "Enter a valid 6-character session code."
            }
            val snap = clientViewRef(normalized).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("No active live session found for code $normalized."))
            }
            val rawData = snap.data ?: return Result.failure(IllegalStateException("Session data is unavailable."))
            val parsed = ClientViewState.fromFirestoreMap(rawData)
            if (parsed.status == "ENDED") {
                return Result.failure(IllegalStateException("This session has already ended."))
            }

            // Claim viewer slot if unclaimed (enables cross-account tablet access while locking out third parties)
            if (parsed.viewerUid.isBlank()) {
                clientViewRef(normalized).update(
                    mapOf(
                        "viewerUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(parsed.copy(viewerUid = parsed.viewerUid.ifBlank { uid }))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override fun observeClientView(sessionCode: String): Flow<ClientViewState> = flow {
        val uid = requireUserId()
        val path = "sessions/$sessionCode/public/clientView"
        emitAll(
            clientViewRef(sessionCode)
                .snapshots()
                .map { snapshot ->
                    val data = snapshot.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: throw IllegalStateException("Live session is no longer available.")
                    ClientViewState.fromFirestoreMap(data)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeClientPointer(sessionCode: String): Flow<ClientPointerState> = flow {
        val uid = requireUserId()
        val path = "sessions/$sessionCode/pointer/client"
        emitAll(
            pointerRef(sessionCode)
                .snapshots()
                .mapNotNull { snapshot ->
                    val data = snapshot.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: return@mapNotNull null
                    ClientPointerState.fromFirestoreMap(data)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun updateClientPointer(
        sessionCode: String,
        x: Float,
        y: Float,
        active: Boolean,
        viewMode: ClientViewMode,
        clientTimestampMs: Long
    ): Result<Unit> {
        val path = "sessions/$sessionCode/pointer/client"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "viewerUid" to uid,
                "x" to x.coerceIn(0f, 1f).toDouble(),
                "y" to y.coerceIn(0f, 1f).toDouble(),
                "active" to active,
                "viewMode" to viewMode.wireValue,
                "clientTimestampMs" to clientTimestampMs.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            pointerRef(sessionCode).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun sendClientSpelling(
        sessionCode: String,
        text: String,
        timestampMs: Long
    ): Result<Unit> {
        val path = "sessions/$sessionCode/pointer/client"
        return try {
            val uid = requireUserId()
            val cleaned = text.trim().take(120)
            val payload = mapOf(
                "viewerUid" to uid,
                "spellingText" to cleaned,
                "spellingTimestampMs" to timestampMs.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            pointerRef(sessionCode).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun buildClientViewCreateMap(
        uid: String,
        sessionCode: String,
        passcodeHash: String,
        view: ClientViewState
    ): Map<String, Any> {
        val region = view.unlockedRegion.normalized()
        return mapOf(
            "hostUid" to uid,
            "viewerUid" to "",
            "sessionCode" to sessionCode,
            "passcodeHash" to passcodeHash,
            "status" to "ACTIVE",
            "activeViewMode" to view.activeViewMode.wireValue,
            "paused" to view.paused,
            "allowClientSpelling" to view.allowClientSpelling,
            "spellingPromptLabel" to view.spellingPromptLabel.take(120),
            "unlockRegionActive" to region.active,
            "unlockRegionLeft" to region.left.toDouble(),
            "unlockRegionTop" to region.top.toDouble(),
            "unlockRegionRight" to region.right.toDouble(),
            "unlockRegionBottom" to region.bottom.toDouble(),
            "domainTitle" to view.domainTitle.take(120),
            "stepTitle" to view.stepTitle.take(160),
            "stepNumber" to view.stepNumber.coerceIn(1, 50),
            "totalSteps" to view.totalSteps.coerceIn(1, 50),
            "promptText" to view.promptText.take(800),
            "secondaryPromptText" to view.secondaryPromptText.take(800),
            "clientLabel" to view.clientLabel.take(120),
            "genogramNodes" to view.genogramNodes.take(40).map { it.toMap() },
            "genogramUnions" to view.genogramUnions.take(30).map { it.toMap() },
            "genogramRelationships" to view.genogramRelationships.take(60).map { it.toMap() },
            "ecoMapNodes" to view.ecoMapNodes.take(30).map { it.toMap() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

/**
 * Offline-only transport used when the practitioner has not signed in to Google Cloud Sync.
 * Never touches Firebase Firestore, enabling 100% offline local sessions, Nearby P2P pairing,
 * and on-device Client Tablet simulation without forcing an upfront login gate.
 */
class OfflineNoOpLiveSessionTransport : LiveSessionTransport {
    override suspend fun startHostSession(sessionCode: String, passcodeHash: String, initialView: ClientViewState): Result<Unit> =
        Result.failure(IllegalStateException("Offline Nearby-only mode (Cloud Sync not signed in)."))

    override suspend fun pushClientView(sessionCode: String, view: ClientViewState): Result<Unit> = Result.success(Unit)
    override suspend fun setClientPaused(sessionCode: String, paused: Boolean): Result<Unit> = Result.success(Unit)
    override suspend fun setAllowClientSpelling(sessionCode: String, enabled: Boolean, promptLabel: String): Result<Unit> = Result.success(Unit)
    override suspend fun setUnlockedRegion(sessionCode: String, region: UnlockedRegionRect): Result<Unit> = Result.success(Unit)
    override suspend fun endHostSession(sessionCode: String): Result<Unit> = Result.success(Unit)
    override suspend fun joinClientSession(sessionCode: String): Result<ClientViewState> =
        Result.failure(IllegalStateException("Scan the Practitioner Host's QR code for offline Nearby pairing, or sign in with Google for Cloud Wi-Fi code join."))

    override fun observeClientView(sessionCode: String): Flow<ClientViewState> = flow { }
    override fun observeClientPointer(sessionCode: String): Flow<ClientPointerState> = flow { }
    override suspend fun updateClientPointer(sessionCode: String, x: Float, y: Float, active: Boolean, viewMode: ClientViewMode, clientTimestampMs: Long): Result<Unit> = Result.success(Unit)
    override suspend fun sendClientSpelling(sessionCode: String, text: String, timestampMs: Long): Result<Unit> = Result.success(Unit)
}

/**
 * Deterministic in-memory transport implementing [LiveSessionTransport] for JVM dual-device
 * connection simulation tests without requiring a network connection.
 */
class InMemoryLiveSessionTransport(
    private val hostUid: String = "host_uid",
    private val viewerUid: String = "viewer_uid"
) : LiveSessionTransport {

    private val clientViews = mutableMapOf<String, MutableStateFlow<ClientViewState>>()
    private val pointers = mutableMapOf<String, MutableStateFlow<ClientPointerState>>()

    override suspend fun startHostSession(
        sessionCode: String,
        passcodeHash: String,
        initialView: ClientViewState
    ): Result<Unit> {
        clientViews[sessionCode] = MutableStateFlow(
            initialView.copy(
                sessionCode = sessionCode,
                hostUid = hostUid,
                viewerUid = "",
                passcodeHash = passcodeHash,
                status = "ACTIVE"
            )
        )
        pointers[sessionCode] = MutableStateFlow(
            ClientPointerState(hostUid = hostUid, viewerUid = "", active = false, viewMode = initialView.activeViewMode)
        )
        return Result.success(Unit)
    }

    override suspend fun pushClientView(sessionCode: String, view: ClientViewState): Result<Unit> {
        val stateFlow = clientViews[sessionCode]
            ?: return Result.failure(IllegalArgumentException("Session $sessionCode not found"))
        val existing = stateFlow.value
        if (existing.status == "ENDED") {
            return Result.failure(IllegalStateException("Session ended"))
        }
        stateFlow.value = view.copy(
            sessionCode = existing.sessionCode,
            hostUid = existing.hostUid,
            viewerUid = existing.viewerUid,
            passcodeHash = existing.passcodeHash,
            status = existing.status
        )
        return Result.success(Unit)
    }

    override suspend fun setClientPaused(sessionCode: String, paused: Boolean): Result<Unit> {
        val stateFlow = clientViews[sessionCode]
            ?: return Result.failure(IllegalArgumentException("Session $sessionCode not found"))
        stateFlow.value = stateFlow.value.copy(paused = paused)
        return Result.success(Unit)
    }

    override suspend fun setAllowClientSpelling(
        sessionCode: String,
        enabled: Boolean,
        promptLabel: String
    ): Result<Unit> {
        val stateFlow = clientViews[sessionCode]
            ?: return Result.failure(IllegalArgumentException("Session $sessionCode not found"))
        stateFlow.value = stateFlow.value.copy(
            allowClientSpelling = enabled,
            spellingPromptLabel = promptLabel.take(120).ifBlank { "Type how to spell a name" }
        )
        return Result.success(Unit)
    }

    override suspend fun setUnlockedRegion(
        sessionCode: String,
        region: UnlockedRegionRect
    ): Result<Unit> {
        val stateFlow = clientViews[sessionCode]
            ?: return Result.failure(IllegalArgumentException("Session $sessionCode not found"))
        stateFlow.value = stateFlow.value.copy(unlockedRegion = region.normalized())
        return Result.success(Unit)
    }

    override suspend fun endHostSession(sessionCode: String): Result<Unit> {
        val stateFlow = clientViews[sessionCode]
            ?: return Result.failure(IllegalArgumentException("Session $sessionCode not found"))
        stateFlow.value = stateFlow.value.copy(status = "ENDED")
        return Result.success(Unit)
    }

    override suspend fun joinClientSession(sessionCode: String): Result<ClientViewState> {
        val normalized = SessionSyncHelper.parseJoinCodeFromInput(sessionCode)
        val stateFlow = clientViews[normalized]
            ?: return Result.failure(IllegalArgumentException("No session for $normalized"))
        if (stateFlow.value.status == "ENDED") {
            return Result.failure(IllegalStateException("Session ended"))
        }
        val claimed = stateFlow.value.copy(viewerUid = stateFlow.value.viewerUid.ifBlank { viewerUid })
        stateFlow.value = claimed
        return Result.success(claimed)
    }

    override fun observeClientView(sessionCode: String): Flow<ClientViewState> {
        return clientViews[sessionCode] ?: flow { throw IllegalArgumentException("Missing session $sessionCode") }
    }

    override fun observeClientPointer(sessionCode: String): Flow<ClientPointerState> {
        return pointers[sessionCode] ?: flow { throw IllegalArgumentException("Missing pointer $sessionCode") }
    }

    override suspend fun updateClientPointer(
        sessionCode: String,
        x: Float,
        y: Float,
        active: Boolean,
        viewMode: ClientViewMode,
        clientTimestampMs: Long
    ): Result<Unit> {
        val stateFlow = pointers[sessionCode]
            ?: return Result.failure(IllegalArgumentException("Session $sessionCode not found"))
        stateFlow.value = stateFlow.value.copy(
            viewerUid = viewerUid,
            x = x.coerceIn(0f, 1f),
            y = y.coerceIn(0f, 1f),
            active = active,
            viewMode = viewMode,
            clientTimestampMs = clientTimestampMs
        )
        return Result.success(Unit)
    }

    override suspend fun sendClientSpelling(
        sessionCode: String,
        text: String,
        timestampMs: Long
    ): Result<Unit> {
        val stateFlow = pointers[sessionCode]
            ?: return Result.failure(IllegalArgumentException("Session $sessionCode not found"))
        stateFlow.value = stateFlow.value.copy(
            viewerUid = viewerUid,
            spellingText = text.trim().take(120),
            spellingTimestampMs = timestampMs
        )
        return Result.success(Unit)
    }
}

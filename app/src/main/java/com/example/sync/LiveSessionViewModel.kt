package com.example.sync

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.GenogramCase
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LiveUiState<out T> {
    data object Idle : LiveUiState<Nothing>
    data object Loading : LiveUiState<Nothing>
    data class Active<T>(val data: T) : LiveUiState<T>
    data class Error(val message: String) : LiveUiState<Nothing>
}

data class HostSessionUiState(
    val isLive: Boolean = false,
    val isBusy: Boolean = false,
    val sessionCode: String = "",
    val qrPairingUri: String = "",
    val lockPasscode: String = "",
    val passcodeHash: String = "",
    val paused: Boolean = false,
    val allowClientSpelling: Boolean = false,
    val spellingPromptLabel: String = "Type how to spell a name",
    val unlockedRegion: UnlockedRegionRect = UnlockedRegionRect(),
    val isDrawingUnlockBox: Boolean = false,
    val clientConnected: Boolean = false,
    val isCloudSyncActive: Boolean = false,
    val nearbyState: NearbyConnectionState = NearbyConnectionState.IDLE,
    val nearbyStatusDetail: String = "",
    val showSimulatedSecondScreen: Boolean = false,
    val lastSyncedView: ClientViewState? = null,
    val errorMessage: String? = null
)

class LiveSessionViewModel(
    private val repository: LiveSessionTransport,
    private val currentUserId: String,
    private val nearbyManager: NearbySessionManager? = null,
    val isCloudSyncAvailable: Boolean = currentUserId.isNotBlank()
) : ViewModel() {

    private val _deviceRole = MutableStateFlow(AppDeviceRole.PRACTITIONER_HOST)
    val deviceRole: StateFlow<AppDeviceRole> = _deviceRole.asStateFlow()

    private val _hasSelectedInitialRole = MutableStateFlow(false)
    val hasSelectedInitialRole: StateFlow<Boolean> = _hasSelectedInitialRole.asStateFlow()

    private val _hostState = MutableStateFlow(HostSessionUiState())
    val hostState: StateFlow<HostSessionUiState> = _hostState.asStateFlow()

    private val _clientJoinBusy = MutableStateFlow(false)
    val clientJoinBusy: StateFlow<Boolean> = _clientJoinBusy.asStateFlow()

    private val _clientJoinError = MutableStateFlow<String?>(null)
    val clientJoinError: StateFlow<String?> = _clientJoinError.asStateFlow()

    private val _isClientLocked = MutableStateFlow(false)
    val isClientLocked: StateFlow<Boolean> = _isClientLocked.asStateFlow()

    private val _joinedSessionCode = MutableStateFlow<String?>(null)
    val joinedSessionCode: StateFlow<String?> = _joinedSessionCode.asStateFlow()

    private val _clientViewState = MutableStateFlow<LiveUiState<ClientViewState>>(LiveUiState.Idle)
    val clientViewState: StateFlow<LiveUiState<ClientViewState>> = _clientViewState.asStateFlow()

    private val _clientPointer = MutableStateFlow<ClientPointerState?>(null)
    val clientPointer: StateFlow<ClientPointerState?> = _clientPointer.asStateFlow()

    private val _incomingClientSpelling = MutableStateFlow<ClientSpellingSubmission?>(null)
    val incomingClientSpelling: StateFlow<ClientSpellingSubmission?> = _incomingClientSpelling.asStateFlow()

    private val _pendingDeepLinkCode = MutableStateFlow<String?>(null)
    val pendingDeepLinkCode: StateFlow<String?> = _pendingDeepLinkCode.asStateFlow()

    private val _nearbyState = MutableStateFlow(NearbyConnectionState.IDLE)
    val nearbyState: StateFlow<NearbyConnectionState> = _nearbyState.asStateFlow()

    private val _nearbyStatusDetail = MutableStateFlow("")
    val nearbyStatusDetail: StateFlow<String> = _nearbyStatusDetail.asStateFlow()

    private var hostViewObserverJob: Job? = null
    private var hostPointerObserverJob: Job? = null
    private var clientViewObserverJob: Job? = null
    private var nearbyStateObserverJob: Job? = null
    private var nearbyViewObserverJob: Job? = null
    private var nearbyPointerObserverJob: Job? = null
    private var nearbySpellingObserverJob: Job? = null
    private var lastPointerPushMs: Long = 0L
    private var lastSeenSpellingTimestampMs: Long = 0L

    init {
        attachNearbyTelemetryObservers()
    }

    private fun attachNearbyTelemetryObservers() {
        val manager = nearbyManager ?: return
        nearbyStateObserverJob?.cancel()
        nearbyStateObserverJob = viewModelScope.launch {
            manager.connectionState.collect { state ->
                _nearbyState.value = state
                _hostState.update { current ->
                    val hasRemoteViewer = current.lastSyncedView?.viewerUid?.isNotBlank() == true
                    current.copy(
                        nearbyState = state,
                        clientConnected = hasRemoteViewer ||
                            state == NearbyConnectionState.CONNECTED ||
                            current.showSimulatedSecondScreen
                    )
                }
            }
        }
        viewModelScope.launch {
            manager.statusDetail.collect { detail ->
                _nearbyStatusDetail.value = detail
                _hostState.update { it.copy(nearbyStatusDetail = detail) }
            }
        }
        nearbyPointerObserverJob?.cancel()
        nearbyPointerObserverJob = viewModelScope.launch {
            manager.incomingClientPointer.collect { pointer ->
                if (pointer != null && _hostState.value.isLive) {
                    _clientPointer.value = pointer
                }
            }
        }
        nearbySpellingObserverJob?.cancel()
        nearbySpellingObserverJob = viewModelScope.launch {
            manager.incomingClientSpelling.collect { submission ->
                if (submission != null && submission.text.isNotBlank() && _hostState.value.isLive) {
                    if (submission.submittedAtMs >= lastSeenSpellingTimestampMs) {
                        lastSeenSpellingTimestampMs = submission.submittedAtMs
                        _incomingClientSpelling.value = submission
                    }
                }
            }
        }
        nearbyViewObserverJob?.cancel()
        nearbyViewObserverJob = viewModelScope.launch {
            manager.incomingClientView.collect { view ->
                if (view != null && _isClientLocked.value) {
                    _clientViewState.value = LiveUiState.Active(view)
                }
            }
        }
    }

    fun selectRole(role: AppDeviceRole) {
        if (_isClientLocked.value && role != AppDeviceRole.CLIENT_VIEWER) return
        _deviceRole.value = role
        _hasSelectedInitialRole.value = true
        _clientJoinError.value = null
    }

    fun openClientViewScanner() {
        if (_isClientLocked.value) return
        _deviceRole.value = AppDeviceRole.CLIENT_VIEWER
        _hasSelectedInitialRole.value = true
        _clientJoinError.value = null
    }

    fun handleDeepLinkJoinCode(rawUriOrCode: String) {
        val payload = PairingQrPayload.parse(rawUriOrCode) ?: return
        _pendingDeepLinkCode.value = payload.toQrUri()
        _deviceRole.value = AppDeviceRole.CLIENT_VIEWER
        _hasSelectedInitialRole.value = true
    }

    fun consumeDeepLinkCode() {
        _pendingDeepLinkCode.value = null
    }

    fun startHostSession(
        lockPasscode: String,
        activeViewMode: ClientViewMode,
        stepIndex: Int,
        activeCase: GenogramCase
    ) {
        val cleanPin = lockPasscode.filter { it.isDigit() }.take(4)
        if (!SessionSyncHelper.isValidPasscode(cleanPin)) {
            _hostState.update { it.copy(errorMessage = "Please enter a 4-digit Client Lock Passcode.") }
            return
        }
        val sessionCode = SessionSyncHelper.generateSessionCode()
        val passcodeHash = SessionSyncHelper.hashPasscode(sessionCode, cleanPin)
        val qrPairingUri = PairingQrPayload(sessionCode, passcodeHash).toQrUri()

        val initialView = SessionSyncHelper.buildFilteredClientView(
            sessionCode = sessionCode,
            hostUid = currentUserId,
            viewerUid = "",
            passcodeHash = passcodeHash,
            activeViewMode = activeViewMode,
            paused = false,
            stepIndex = stepIndex,
            activeCase = activeCase,
            allowClientSpelling = false
        )

        _hostState.update { it.copy(isBusy = true, errorMessage = null) }

        // 1. Start Nearby Connections Advertising (Strategy.P2P_POINT_TO_POINT) immediately if Bluetooth is on
        val nearbyStarted = nearbyManager?.startHostAdvertising(sessionCode, initialView) ?: false

        // 2. Also publish to Cloud Firestore if signed in (or stay in offline Nearby / local preview mode)
        viewModelScope.launch {
            val cloudResult = if (isCloudSyncAvailable) {
                repository.startHostSession(sessionCode, passcodeHash, initialView)
            } else {
                Result.failure(IllegalStateException("Offline mode"))
            }
            val offlineLocalReady = !isCloudSyncAvailable
            if (cloudResult.isSuccess || nearbyStarted || offlineLocalReady) {
                _hostState.value = HostSessionUiState(
                    isLive = true,
                    isBusy = false,
                    sessionCode = sessionCode,
                    qrPairingUri = qrPairingUri,
                    lockPasscode = cleanPin,
                    passcodeHash = passcodeHash,
                    paused = false,
                    allowClientSpelling = false,
                    clientConnected = false,
                    isCloudSyncActive = cloudResult.isSuccess,
                    nearbyState = nearbyManager?.connectionState?.value ?: NearbyConnectionState.IDLE,
                    nearbyStatusDetail = nearbyManager?.statusDetail?.value.orEmpty(),
                    showSimulatedSecondScreen = false,
                    lastSyncedView = initialView,
                    errorMessage = null
                )
                if (cloudResult.isSuccess) {
                    observeHostTelemetry(sessionCode)
                }
            } else {
                val err = cloudResult.exceptionOrNull()
                _hostState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = err?.localizedMessage
                            ?: "Could not start live sharing. Check Bluetooth or Wi-Fi connection."
                    )
                }
            }
        }
    }

    fun startSimulatedDualScreenSession(
        activeViewMode: ClientViewMode,
        stepIndex: Int,
        activeCase: GenogramCase,
        lockPasscode: String = "1234"
    ) {
        val current = _hostState.value
        if (current.isLive && current.sessionCode.isNotBlank()) {
            toggleSimulatedSecondScreen(true)
            return
        }
        val cleanPin = lockPasscode.filter { it.isDigit() }.take(4).ifBlank { "1234" }
        val sessionCode = SessionSyncHelper.generateSessionCode()
        val passcodeHash = SessionSyncHelper.hashPasscode(sessionCode, cleanPin)
        val qrPairingUri = PairingQrPayload(sessionCode, passcodeHash).toQrUri()

        val initialView = SessionSyncHelper.buildFilteredClientView(
            sessionCode = sessionCode,
            hostUid = currentUserId,
            viewerUid = "",
            passcodeHash = passcodeHash,
            activeViewMode = activeViewMode,
            paused = false,
            stepIndex = stepIndex,
            activeCase = activeCase,
            allowClientSpelling = false,
            spellingPromptLabel = "Type how to spell a name",
            unlockedRegion = UnlockedRegionRect()
        )

        val nearbyStarted = nearbyManager?.startHostAdvertising(sessionCode, initialView) ?: false

        _hostState.value = HostSessionUiState(
            isLive = true,
            isBusy = false,
            sessionCode = sessionCode,
            qrPairingUri = qrPairingUri,
            lockPasscode = cleanPin,
            passcodeHash = passcodeHash,
            paused = false,
            allowClientSpelling = false,
            spellingPromptLabel = "Type how to spell a name",
            unlockedRegion = UnlockedRegionRect(),
            isDrawingUnlockBox = false,
            clientConnected = true,
            isCloudSyncActive = false,
            nearbyState = nearbyManager?.connectionState?.value ?: NearbyConnectionState.IDLE,
            nearbyStatusDetail = if (nearbyStarted) {
                nearbyManager?.statusDetail?.value.orEmpty()
            } else {
                "Simulated dual-screen preview active"
            },
            showSimulatedSecondScreen = true,
            lastSyncedView = initialView,
            errorMessage = null
        )

        if (isCloudSyncAvailable) {
            viewModelScope.launch {
                val cloudResult = repository.startHostSession(sessionCode, passcodeHash, initialView)
                if (cloudResult.isSuccess && _hostState.value.sessionCode == sessionCode) {
                    _hostState.update { it.copy(isCloudSyncActive = true) }
                    observeHostTelemetry(sessionCode)
                }
            }
        }
    }

    fun syncHostStateIfLive(
        activeViewMode: ClientViewMode,
        stepIndex: Int,
        activeCase: GenogramCase
    ) {
        val current = _hostState.value
        if (!current.isLive || current.sessionCode.isBlank()) return

        val filtered = SessionSyncHelper.buildFilteredClientView(
            sessionCode = current.sessionCode,
            hostUid = currentUserId,
            viewerUid = current.lastSyncedView?.viewerUid.orEmpty(),
            passcodeHash = current.passcodeHash,
            activeViewMode = activeViewMode,
            paused = current.paused,
            stepIndex = stepIndex,
            activeCase = activeCase,
            allowClientSpelling = current.allowClientSpelling,
            spellingPromptLabel = current.spellingPromptLabel,
            unlockedRegion = current.unlockedRegion
        )
        if (filtered == current.lastSyncedView) return

        _hostState.update { it.copy(lastSyncedView = filtered) }

        // Push filtered JSON Payload.fromBytes(...) over Nearby P2P immediately
        nearbyManager?.sendFilteredClientView(filtered)

        // Also mirror to Cloud Firestore if signed in
        if (current.isCloudSyncActive) {
            viewModelScope.launch {
                repository.pushClientView(current.sessionCode, filtered)
            }
        }
    }

    fun toggleHostPause() {
        val current = _hostState.value
        if (!current.isLive || current.sessionCode.isBlank()) return
        val nextPaused = !current.paused
        val updatedView = current.lastSyncedView?.copy(paused = nextPaused)
        _hostState.update {
            it.copy(
                paused = nextPaused,
                lastSyncedView = updatedView,
                errorMessage = null
            )
        }

        // Send Pause state via Nearby Connections immediately
        if (updatedView != null) {
            nearbyManager?.sendFilteredClientView(updatedView)
        }

        // Mirror to Cloud Firestore if signed in
        if (current.isCloudSyncActive) {
            viewModelScope.launch {
                repository.setClientPaused(current.sessionCode, nextPaused)
            }
        }
    }

    fun toggleClientSpelling(
        enabled: Boolean,
        promptLabel: String = "Type how to spell a name"
    ) {
        val current = _hostState.value
        if (!current.isLive || current.sessionCode.isBlank()) return
        val cleanLabel = promptLabel.take(120).ifBlank { "Type how to spell a name" }
        val updatedView = current.lastSyncedView?.copy(
            allowClientSpelling = enabled,
            spellingPromptLabel = cleanLabel
        )
        _hostState.update {
            it.copy(
                allowClientSpelling = enabled,
                spellingPromptLabel = cleanLabel,
                lastSyncedView = updatedView,
                errorMessage = null
            )
        }
        if (updatedView != null) {
            nearbyManager?.sendFilteredClientView(updatedView)
        }
        if (current.isCloudSyncActive) {
            viewModelScope.launch {
                repository.setAllowClientSpelling(current.sessionCode, enabled, cleanLabel)
            }
        }
    }

    fun setDrawingUnlockBox(enabled: Boolean) {
        if (!_hostState.value.isLive) return
        _hostState.update { it.copy(isDrawingUnlockBox = enabled, errorMessage = null) }
    }

    fun setUnlockedRegion(region: UnlockedRegionRect) {
        val current = _hostState.value
        if (!current.isLive || current.sessionCode.isBlank()) return
        val normalized = region.normalized()
        val updatedView = current.lastSyncedView?.copy(unlockedRegion = normalized)
        _hostState.update {
            it.copy(
                unlockedRegion = normalized,
                isDrawingUnlockBox = false,
                lastSyncedView = updatedView,
                errorMessage = null
            )
        }
        if (updatedView != null) {
            nearbyManager?.sendFilteredClientView(updatedView)
        }
        if (current.isCloudSyncActive) {
            viewModelScope.launch {
                repository.setUnlockedRegion(current.sessionCode, normalized)
            }
        }
    }

    fun clearUnlockedRegion() {
        setUnlockedRegion(UnlockedRegionRect(active = false))
    }

    fun sendClientSpelling(sessionCode: String, text: String) {
        val cleaned = text.trim().take(120)
        if (cleaned.isEmpty() || !SessionSyncHelper.isValidSessionCode(sessionCode)) return
        val now = System.currentTimeMillis()
        val submission = ClientSpellingSubmission(text = cleaned, submittedAtMs = now)

        // Immediately reflect locally (for simulated client tablet preview) & send over Nearby P2P
        if (_hostState.value.isLive && _hostState.value.sessionCode == sessionCode) {
            lastSeenSpellingTimestampMs = now
            _incomingClientSpelling.value = submission
        }
        nearbyManager?.sendClientSpelling(submission)

        // Also sync over Cloud Firestore if available
        if (isCloudSyncAvailable) {
            viewModelScope.launch {
                repository.sendClientSpelling(sessionCode, cleaned, now)
            }
        }
    }

    fun dismissIncomingSpelling() {
        _incomingClientSpelling.value = null
    }

    fun toggleSimulatedSecondScreen(enabled: Boolean) {
        _hostState.update { current ->
            val hasRemoteViewer = current.lastSyncedView?.viewerUid?.isNotBlank() == true
            current.copy(
                showSimulatedSecondScreen = enabled,
                clientConnected = hasRemoteViewer ||
                    current.nearbyState == NearbyConnectionState.CONNECTED ||
                    enabled
            )
        }
    }

    fun endHostSession() {
        val code = _hostState.value.sessionCode
        val wasCloud = _hostState.value.isCloudSyncActive
        stopHostObservers()
        nearbyManager?.endHostSession()
        _clientPointer.value = null
        _incomingClientSpelling.value = null
        _hostState.value = HostSessionUiState()
        if (code.isNotBlank() && wasCloud) {
            viewModelScope.launch {
                repository.endHostSession(code)
            }
        }
    }

    /**
     * Called immediately upon scanning the Chromebook Host's QR code in [QrScannerScreen].
     * Locks the tablet into Passcode-Protected Client View Mode right away and connects over
     * Nearby Connections (`Strategy.P2P_POINT_TO_POINT`) plus Cloud Firestore fallback.
     */
    fun joinFromScannedQr(rawQrText: String) {
        val payload = PairingQrPayload.parse(rawQrText)
        if (payload == null) {
            _clientJoinError.value = "Unrecognized QR code. Please scan the TheraGeno pairing code."
            return
        }

        _clientJoinError.value = null
        _joinedSessionCode.value = payload.sessionCode
        _deviceRole.value = AppDeviceRole.CLIENT_VIEWER
        _hasSelectedInitialRole.value = true

        // If QR carried the passcode hash, lock immediately into ClientViewerScreen right on scan!
        if (payload.passcodeHash.length == 64) {
            _isClientLocked.value = true
            _clientViewState.value = LiveUiState.Active(
                ClientViewState(
                    sessionCode = payload.sessionCode,
                    passcodeHash = payload.passcodeHash,
                    status = "ACTIVE",
                    activeViewMode = ClientViewMode.GUIDED_STEP,
                    domainTitle = "Connecting",
                    stepTitle = "Pairing with Practitioner Host",
                    promptText = "Connected to session ${payload.sessionCode}. Syncing calm client view…",
                    secondaryPromptText = "Your practitioner's active prompt, Genogram, or Eco-Map will appear here automatically."
                )
            )
            // Start Nearby discovery & auto-connect to endpoint "TG:<sessionCode>"
            nearbyManager?.startClientDiscoveryAndConnect(payload.sessionCode, payload.passcodeHash)

            // Also join via Firestore in parallel if signed in for seamless Wi-Fi sync
            if (isCloudSyncAvailable) {
                viewModelScope.launch {
                    val res = repository.joinClientSession(payload.sessionCode)
                    res.onSuccess { view ->
                        if (_isClientLocked.value && _joinedSessionCode.value == payload.sessionCode) {
                            _clientViewState.value = LiveUiState.Active(view)
                            startObservingClientView(payload.sessionCode)
                        }
                    }
                }
            }
        } else {
            // Plain 6-character code without embedded hash: join via Firestore + Nearby
            joinAsClientViewer(payload.sessionCode)
        }
    }

    fun joinAsClientViewer(rawInput: String) {
        val payload = PairingQrPayload.parse(rawInput)
        if (payload == null) {
            _clientJoinError.value = "Please enter a valid 6-character session code or scan the QR code."
            return
        }
        if (payload.passcodeHash.length == 64) {
            joinFromScannedQr(payload.toQrUri())
            return
        }

        val code = payload.sessionCode
        _clientJoinBusy.value = true
        _clientJoinError.value = null

        viewModelScope.launch {
            val result = repository.joinClientSession(code)
            result.fold(
                onSuccess = { initialView ->
                    _clientJoinBusy.value = false
                    _joinedSessionCode.value = code
                    _isClientLocked.value = true
                    _deviceRole.value = AppDeviceRole.CLIENT_VIEWER
                    _hasSelectedInitialRole.value = true
                    _clientViewState.value = LiveUiState.Active(initialView)
                    startObservingClientView(code)
                    // Also try Nearby discovery in case both devices are close by
                    nearbyManager?.startClientDiscoveryAndConnect(code, initialView.passcodeHash)
                },
                onFailure = { err ->
                    _clientJoinBusy.value = false
                    _clientJoinError.value = err.localizedMessage ?: "Unable to join session $code."
                }
            )
        }
    }

    fun attemptUnlockClientViewer(enteredPin: String): Boolean {
        val activeState = (_clientViewState.value as? LiveUiState.Active)?.data
        val sessionCode = _joinedSessionCode.value ?: activeState?.sessionCode.orEmpty()
        val expectedHash = activeState?.passcodeHash.orEmpty()

        val unlocked = activeState?.status == "ENDED" ||
            expectedHash.length != 64 ||
            SessionSyncHelper.verifyPasscode(sessionCode, enteredPin, expectedHash)
        if (unlocked) {
            releaseClientViewerSession()
        }
        return unlocked
    }

    fun releaseClientViewerSession() {
        val code = _joinedSessionCode.value
        val activeMode = (_clientViewState.value as? LiveUiState.Active)?.data?.activeViewMode
            ?: ClientViewMode.GUIDED_STEP
        clientViewObserverJob?.cancel()
        clientViewObserverJob = null
        nearbyManager?.stopAll()
        _isClientLocked.value = false
        _joinedSessionCode.value = null
        _clientViewState.value = LiveUiState.Idle
        _clientPointer.value = null
        _deviceRole.value = AppDeviceRole.PRACTITIONER_HOST

        if (!code.isNullOrBlank() && isCloudSyncAvailable) {
            viewModelScope.launch {
                repository.updateClientPointer(
                    sessionCode = code,
                    x = 0.5f,
                    y = 0.5f,
                    active = false,
                    viewMode = activeMode,
                    clientTimestampMs = System.currentTimeMillis()
                )
            }
        }
    }

    fun sendClientPointer(
        sessionCode: String,
        x: Float,
        y: Float,
        active: Boolean,
        viewMode: ClientViewMode,
        forceSend: Boolean = false
    ) {
        if (!SessionSyncHelper.isValidSessionCode(sessionCode)) return
        val now = System.currentTimeMillis()
        // Always send touch-start/release immediately; throttle drag updates to ~60ms
        if (!forceSend && active && (now - lastPointerPushMs) < 60L) return
        lastPointerPushMs = now

        val clampedX = x.coerceIn(0f, 1f)
        val clampedY = y.coerceIn(0f, 1f)
        val pointer = ClientPointerState(
            hostUid = _hostState.value.lastSyncedView?.hostUid.orEmpty(),
            viewerUid = currentUserId,
            x = clampedX,
            y = clampedY,
            active = active,
            viewMode = viewMode,
            clientTimestampMs = now
        )
        _clientPointer.value = pointer

        // 1. Send over Nearby Connections P2P (`Payload.fromBytes`) for low-latency Bluetooth/Wi-Fi Direct sync
        nearbyManager?.sendClientPointer(pointer)

        // 2. Also send over Cloud Firestore transport if signed in
        if (isCloudSyncAvailable) {
            viewModelScope.launch {
                repository.updateClientPointer(
                    sessionCode = sessionCode,
                    x = clampedX,
                    y = clampedY,
                    active = active,
                    viewMode = viewMode,
                    clientTimestampMs = now
                )
            }
        }
    }

    private fun observeHostTelemetry(sessionCode: String) {
        stopHostObservers()
        hostViewObserverJob = viewModelScope.launch {
            repository.observeClientView(sessionCode)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Host view observer error", firestoreError ?: error)
                }
                .collect { view ->
                    _hostState.update { current ->
                        current.copy(
                            clientConnected = view.viewerUid.isNotBlank() ||
                                current.nearbyState == NearbyConnectionState.CONNECTED ||
                                current.showSimulatedSecondScreen,
                            paused = view.paused,
                            allowClientSpelling = view.allowClientSpelling,
                            spellingPromptLabel = view.spellingPromptLabel,
                            unlockedRegion = view.unlockedRegion,
                            lastSyncedView = view
                        )
                    }
                }
        }
        hostPointerObserverJob = viewModelScope.launch {
            repository.observeClientPointer(sessionCode)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Host pointer observer error", firestoreError ?: error)
                }
                .collect { pointer ->
                    _clientPointer.value = pointer
                    if (pointer.spellingText.isNotBlank() && pointer.spellingTimestampMs > lastSeenSpellingTimestampMs) {
                        lastSeenSpellingTimestampMs = pointer.spellingTimestampMs
                        _incomingClientSpelling.value = ClientSpellingSubmission(
                            text = pointer.spellingText,
                            submittedAtMs = pointer.spellingTimestampMs
                        )
                    }
                }
        }
    }

    private fun startObservingClientView(sessionCode: String) {
        clientViewObserverJob?.cancel()
        clientViewObserverJob = viewModelScope.launch {
            repository.observeClientView(sessionCode)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Client viewer Firestore observer error", firestoreError ?: error)
                    // Only surface error if Nearby P2P isn't actively connected
                    if (nearbyManager?.isConnected != true) {
                        _clientViewState.value = LiveUiState.Error(
                            (firestoreError ?: error).localizedMessage
                                ?: "Connection to the live session was interrupted."
                        )
                    }
                }
                .collect { view ->
                    _clientViewState.value = LiveUiState.Active(view)
                }
        }
    }

    private fun stopHostObservers() {
        hostViewObserverJob?.cancel()
        hostViewObserverJob = null
        hostPointerObserverJob?.cancel()
        hostPointerObserverJob = null
    }

    fun clearHostError() {
        _hostState.update { it.copy(errorMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        stopHostObservers()
        clientViewObserverJob?.cancel()
        nearbyStateObserverJob?.cancel()
        nearbyViewObserverJob?.cancel()
        nearbyPointerObserverJob?.cancel()
        nearbySpellingObserverJob?.cancel()
        nearbyManager?.stopAll()
    }

    private companion object {
        const val TAG = "LiveSessionVM"
    }
}

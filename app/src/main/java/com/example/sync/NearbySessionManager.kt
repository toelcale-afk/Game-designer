package com.example.sync

import android.content.Context
import android.util.Log
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pairing token encoded inside the Chromebook Host QR code and scanned by the Client Tablet.
 * Contains the 6-character session ID and the SHA-256 passcode verification hash (never the raw PIN).
 */
data class PairingQrPayload(
    val sessionCode: String,
    val passcodeHash: String = ""
) {
    fun toQrUri(): String {
        val code = sessionCode.uppercase()
        return if (passcodeHash.isNotBlank()) {
            "therageno://pair?s=$code&h=$passcodeHash"
        } else {
            "therageno://join/$code"
        }
    }

    companion object {
        fun parse(raw: String): PairingQrPayload? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null

            // Format 1: therageno://pair?s=K7M4P2&h=<64-char-hex-hash>
            if (trimmed.contains("s=", ignoreCase = true)) {
                val query = trimmed.substringAfter("?", "")
                val params = query.split("&").mapNotNull { part ->
                    val idx = part.indexOf('=')
                    if (idx > 0) {
                        part.substring(0, idx).lowercase() to part.substring(idx + 1)
                    } else null
                }.toMap()
                val code = params["s"]?.uppercase()?.filter { it.isLetterOrDigit() }?.take(6).orEmpty()
                val hash = params["h"]?.lowercase()?.filter { it in '0'..'9' || it in 'a'..'f' }.orEmpty()
                if (SessionSyncHelper.isValidSessionCode(code)) {
                    return PairingQrPayload(
                        sessionCode = code,
                        passcodeHash = if (hash.length == 64) hash else ""
                    )
                }
            }

            // Format 2: therageno://join/K7M4P2 or plain 6-char code
            val code = SessionSyncHelper.parseJoinCodeFromInput(trimmed)
            return if (SessionSyncHelper.isValidSessionCode(code)) {
                PairingQrPayload(sessionCode = code, passcodeHash = "")
            } else {
                null
            }
        }
    }
}

enum class NearbyConnectionState(val label: String) {
    IDLE("Idle"),
    BLUETOOTH_OFF("Bluetooth Off"),
    ADVERTISING("Advertising via Nearby"),
    DISCOVERING("Searching for Host…"),
    CONNECTING("Pairing with Host…"),
    CONNECTED("Connected via Nearby"),
    ERROR("Nearby Unavailable")
}

sealed interface NearbyWireMessage {
    data class ClientViewUpdate(val view: ClientViewState) : NearbyWireMessage
    data class PointerUpdate(val pointer: ClientPointerState) : NearbyWireMessage
    data class ClientSpellingUpdate(val submission: ClientSpellingSubmission) : NearbyWireMessage
    data class SessionEnded(val sessionCode: String) : NearbyWireMessage
}

/**
 * Pure-Kotlin JSON wire serializer for Nearby Connections `Payload.fromBytes(...)` packets.
 * Strictly client-safe: never serializes private practitioner notes, clinical impressions,
 * follow-up details, or interviewer cues.
 */
object NearbyWireCodec {
    private const val TYPE_CLIENT_VIEW = "CLIENT_VIEW"
    private const val TYPE_POINTER = "POINTER"
    private const val TYPE_CLIENT_SPELLING = "CLIENT_SPELLING"
    private const val TYPE_ENDED = "SESSION_ENDED"

    fun encodeClientViewPacket(view: ClientViewState): ByteArray {
        val region = view.unlockedRegion.normalized()
        val map = linkedMapOf<String, Any?>(
            "type" to TYPE_CLIENT_VIEW,
            "sessionCode" to view.sessionCode,
            "passcodeHash" to view.passcodeHash,
            "status" to view.status,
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
            "stepNumber" to view.stepNumber,
            "totalSteps" to view.totalSteps,
            "promptText" to view.promptText.take(800),
            "secondaryPromptText" to view.secondaryPromptText.take(800),
            "clientLabel" to view.clientLabel.take(120),
            "genogramNodes" to view.genogramNodes.take(40).map { it.toMap() },
            "genogramUnions" to view.genogramUnions.take(30).map { it.toMap() },
            "genogramRelationships" to view.genogramRelationships.take(60).map { it.toMap() },
            "ecoMapNodes" to view.ecoMapNodes.take(30).map { it.toMap() }
        )
        return toJsonString(map).toByteArray(Charsets.UTF_8)
    }

    fun encodePointerPacket(pointer: ClientPointerState): ByteArray {
        val map = linkedMapOf<String, Any?>(
            "type" to TYPE_POINTER,
            "x" to pointer.x.coerceIn(0f, 1f).toDouble(),
            "y" to pointer.y.coerceIn(0f, 1f).toDouble(),
            "active" to pointer.active,
            "viewMode" to pointer.viewMode.wireValue,
            "clientTimestampMs" to pointer.clientTimestampMs
        )
        return toJsonString(map).toByteArray(Charsets.UTF_8)
    }

    fun encodeClientSpellingPacket(submission: ClientSpellingSubmission): ByteArray {
        val map = linkedMapOf<String, Any?>(
            "type" to TYPE_CLIENT_SPELLING,
            "spellingText" to submission.text.trim().take(120),
            "spellingTimestampMs" to submission.submittedAtMs
        )
        return toJsonString(map).toByteArray(Charsets.UTF_8)
    }

    fun encodeSessionEndedPacket(sessionCode: String): ByteArray {
        val map = linkedMapOf<String, Any?>(
            "type" to TYPE_ENDED,
            "sessionCode" to sessionCode
        )
        return toJsonString(map).toByteArray(Charsets.UTF_8)
    }

    @Suppress("UNCHECKED_CAST")
    fun decodePacket(bytes: ByteArray): NearbyWireMessage? {
        return try {
            val parsed = JsonParser(String(bytes, Charsets.UTF_8)).parseValue() as? Map<String, Any?>
                ?: return null
            when (parsed["type"] as? String) {
                TYPE_CLIENT_VIEW -> NearbyWireMessage.ClientViewUpdate(
                    ClientViewState.fromFirestoreMap(parsed)
                )
                TYPE_POINTER -> NearbyWireMessage.PointerUpdate(
                    ClientPointerState.fromFirestoreMap(parsed)
                )
                TYPE_CLIENT_SPELLING -> NearbyWireMessage.ClientSpellingUpdate(
                    ClientSpellingSubmission(
                        text = (parsed["spellingText"] as? String).orEmpty().take(120),
                        submittedAtMs = (parsed["spellingTimestampMs"] as? Number)?.toLong() ?: 0L
                    )
                )
                TYPE_ENDED -> NearbyWireMessage.SessionEnded(
                    (parsed["sessionCode"] as? String).orEmpty()
                )
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun toJsonString(value: Any?): String = buildString {
        appendJsonValue(this, value)
    }

    private fun appendJsonValue(sb: StringBuilder, value: Any?) {
        when (value) {
            null -> sb.append("null")
            is Boolean -> sb.append(if (value) "true" else "false")
            is Number -> sb.append(value.toString())
            is String -> appendEscapedString(sb, value)
            is Map<*, *> -> {
                sb.append('{')
                var first = true
                for ((k, v) in value) {
                    if (!first) sb.append(',')
                    first = false
                    appendEscapedString(sb, k.toString())
                    sb.append(':')
                    appendJsonValue(sb, v)
                }
                sb.append('}')
            }
            is List<*> -> {
                sb.append('[')
                value.forEachIndexed { idx, item ->
                    if (idx > 0) sb.append(',')
                    appendJsonValue(sb, item)
                }
                sb.append(']')
            }
            else -> appendEscapedString(sb, value.toString())
        }
    }

    private fun appendEscapedString(sb: StringBuilder, text: String) {
        sb.append('"')
        for (ch in text) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append("\\u%04x".format(ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
    }

    private class JsonParser(private val src: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) return null
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                if (pos < src.length && src[pos] == ':') pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == '}') {
                    pos++
                    break
                } else {
                    break
                }
            }
            return map
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                list.add(parseValue())
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == ']') {
                    pos++
                    break
                } else {
                    break
                }
            }
            return list
        }

        private fun parseString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                if (c == '"') break
                if (c == '\\' && pos < src.length) {
                    when (val esc = src[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 <= src.length) {
                                val hex = src.substring(pos, pos + 4)
                                pos += 4
                                sb.append(hex.toInt(16).toChar())
                            }
                        }
                    }
                } else {
                    sb.append(c)
                }
            }
            return sb.toString()
        }

        private fun parseBoolean(): Boolean {
            return if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else {
                pos += 5
                false
            }
        }

        private fun parseNull(): Any? {
            pos += 4
            return null
        }

        private fun parseNumber(): Number {
            val start = pos
            while (pos < src.length && src[pos] in "-0123456789.eE+") {
                pos++
            }
            val token = src.substring(start, pos)
            return if (token.contains('.') || token.contains('e', true)) {
                token.toDouble()
            } else {
                token.toLong()
            }
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}

/**
 * Manages direct Bluetooth / Wi-Fi Direct peer-to-peer pairing and encrypted filtered JSON payload
 * streaming via Google Play Services Nearby Connections (`Strategy.P2P_POINT_TO_POINT`).
 */
class NearbySessionManager(
    context: Context
) {
    private val appContext = context.applicationContext
    private val connectionsClient: ConnectionsClient = Nearby.getConnectionsClient(appContext)

    private val _connectionState = MutableStateFlow(NearbyConnectionState.IDLE)
    val connectionState: StateFlow<NearbyConnectionState> = _connectionState.asStateFlow()

    private val _statusDetail = MutableStateFlow("")
    val statusDetail: StateFlow<String> = _statusDetail.asStateFlow()

    private val _incomingClientView = MutableStateFlow<ClientViewState?>(null)
    val incomingClientView: StateFlow<ClientViewState?> = _incomingClientView.asStateFlow()

    private val _incomingClientPointer = MutableStateFlow<ClientPointerState?>(null)
    val incomingClientPointer: StateFlow<ClientPointerState?> = _incomingClientPointer.asStateFlow()

    private val _incomingClientSpelling = MutableStateFlow<ClientSpellingSubmission?>(null)
    val incomingClientSpelling: StateFlow<ClientSpellingSubmission?> = _incomingClientSpelling.asStateFlow()

    private var activeSessionCode: String = ""
    private var connectedEndpointId: String? = null
    private var latestHostViewSnapshot: ClientViewState? = null
    private var isHostMode: Boolean = false

    val isConnected: Boolean
        get() = connectedEndpointId != null && _connectionState.value == NearbyConnectionState.CONNECTED

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type != Payload.Type.BYTES) return
            val bytes = payload.asBytes() ?: return
            when (val message = NearbyWireCodec.decodePacket(bytes)) {
                is NearbyWireMessage.ClientViewUpdate -> {
                    _incomingClientView.value = message.view
                }
                is NearbyWireMessage.PointerUpdate -> {
                    _incomingClientPointer.value = message.pointer
                }
                is NearbyWireMessage.ClientSpellingUpdate -> {
                    if (message.submission.text.isNotBlank()) {
                        _incomingClientSpelling.value = message.submission
                    }
                }
                is NearbyWireMessage.SessionEnded -> {
                    val current = _incomingClientView.value
                    if (current != null) {
                        _incomingClientView.value = current.copy(status = "ENDED")
                    }
                    _connectionState.value = NearbyConnectionState.IDLE
                    _statusDetail.value = "Host ended the session."
                }
                null -> Unit
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            // Byte payloads arrive atomically in onPayloadReceived
        }
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, connectionInfo: ConnectionInfo) {
            _connectionState.value = NearbyConnectionState.CONNECTING
            _statusDetail.value = "Securing peer connection…"
            connectionsClient.acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            when (result.status.statusCode) {
                ConnectionsStatusCodes.STATUS_OK -> {
                    connectedEndpointId = endpointId
                    _connectionState.value = NearbyConnectionState.CONNECTED
                    _statusDetail.value = if (isHostMode) {
                        "Client tablet connected over Nearby"
                    } else {
                        "Paired with Practitioner Host"
                    }
                    connectionsClient.stopAdvertising()
                    connectionsClient.stopDiscovery()

                    // Immediately push the latest filtered state as soon as the tablet connects
                    if (isHostMode) {
                        latestHostViewSnapshot?.let { snapshot ->
                            sendFilteredClientView(snapshot)
                        }
                    }
                }
                else -> {
                    _connectionState.value = NearbyConnectionState.ERROR
                    _statusDetail.value = "Pairing was interrupted (${result.status.statusMessage ?: "retry"})."
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            if (connectedEndpointId == endpointId) {
                connectedEndpointId = null
            }
            if (isHostMode && activeSessionCode.isNotBlank()) {
                _connectionState.value = NearbyConnectionState.ADVERTISING
                _statusDetail.value = "Client tablet disconnected • Ready to reconnect"
                restartHostAdvertisingInternal()
            } else {
                _connectionState.value = NearbyConnectionState.IDLE
                _statusDetail.value = "Disconnected from host"
            }
        }
    }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            val expectedEndpoint = endpointNameForSession(activeSessionCode)
            if (info.endpointName == expectedEndpoint) {
                _connectionState.value = NearbyConnectionState.CONNECTING
                _statusDetail.value = "Host found! Connecting…"
                connectionsClient.stopDiscovery()
                connectionsClient.requestConnection(
                    "TG-CLIENT:$activeSessionCode",
                    endpointId,
                    connectionLifecycleCallback
                ).addOnFailureListener { err ->
                    Log.w(TAG, "Nearby requestConnection failed", err)
                    _connectionState.value = NearbyConnectionState.ERROR
                    _statusDetail.value = "Could not connect to host: ${err.localizedMessage ?: "try again"}"
                }
            }
        }

        override fun onEndpointLost(endpointId: String) {
            // Host stopped advertising
        }
    }

    fun startHostAdvertising(
        sessionCode: String,
        initialView: ClientViewState
    ): Boolean {
        if (NearbyPermissionHelper.checkBluetoothStatus(appContext) != BluetoothCheckResult.ENABLED) {
            _connectionState.value = NearbyConnectionState.BLUETOOTH_OFF
            _statusDetail.value = "Turn on Bluetooth to pair directly with the client tablet."
            return false
        }

        stopAll()
        isHostMode = true
        activeSessionCode = sessionCode.uppercase()
        latestHostViewSnapshot = initialView
        restartHostAdvertisingInternal()
        return true
    }

    private fun restartHostAdvertisingInternal() {
        val options = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_POINT_TO_POINT)
            .build()

        _connectionState.value = NearbyConnectionState.ADVERTISING
        _statusDetail.value = "Advertising Nearby session $activeSessionCode…"

        connectionsClient.startAdvertising(
            endpointNameForSession(activeSessionCode),
            SERVICE_ID,
            connectionLifecycleCallback,
            options
        ).addOnFailureListener { err ->
            Log.w(TAG, "Nearby startAdvertising failed", err)
            _connectionState.value = NearbyConnectionState.ERROR
            _statusDetail.value = err.localizedMessage ?: "Nearby advertising unavailable on this device."
        }
    }

    fun startClientDiscoveryAndConnect(
        sessionCode: String,
        passcodeHash: String
    ): Boolean {
        if (NearbyPermissionHelper.checkBluetoothStatus(appContext) != BluetoothCheckResult.ENABLED) {
            _connectionState.value = NearbyConnectionState.BLUETOOTH_OFF
            _statusDetail.value = "Turn on Bluetooth to connect directly to the Chromebook Host."
            return false
        }

        stopAll()
        isHostMode = false
        activeSessionCode = sessionCode.uppercase()

        val options = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_POINT_TO_POINT)
            .build()

        _connectionState.value = NearbyConnectionState.DISCOVERING
        _statusDetail.value = "Searching nearby for session $activeSessionCode…"

        connectionsClient.startDiscovery(
            SERVICE_ID,
            endpointDiscoveryCallback,
            options
        ).addOnFailureListener { err ->
            Log.w(TAG, "Nearby startDiscovery failed", err)
            _connectionState.value = NearbyConnectionState.ERROR
            _statusDetail.value = err.localizedMessage ?: "Nearby discovery unavailable on this device."
        }
        return true
    }

    fun sendFilteredClientView(view: ClientViewState) {
        latestHostViewSnapshot = view
        val target = connectedEndpointId ?: return
        val bytes = NearbyWireCodec.encodeClientViewPacket(view)
        connectionsClient.sendPayload(target, Payload.fromBytes(bytes))
    }

    fun sendClientPointer(pointer: ClientPointerState) {
        val target = connectedEndpointId ?: return
        val bytes = NearbyWireCodec.encodePointerPacket(pointer)
        connectionsClient.sendPayload(target, Payload.fromBytes(bytes))
    }

    fun sendClientSpelling(submission: ClientSpellingSubmission) {
        val target = connectedEndpointId ?: return
        val bytes = NearbyWireCodec.encodeClientSpellingPacket(submission)
        connectionsClient.sendPayload(target, Payload.fromBytes(bytes))
    }

    fun endHostSession() {
        val target = connectedEndpointId
        if (target != null && activeSessionCode.isNotBlank()) {
            val bytes = NearbyWireCodec.encodeSessionEndedPacket(activeSessionCode)
            connectionsClient.sendPayload(target, Payload.fromBytes(bytes))
        }
        stopAll()
    }

    fun stopAll() {
        try {
            connectionsClient.stopAdvertising()
            connectionsClient.stopDiscovery()
            connectionsClient.stopAllEndpoints()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping Nearby Connections", e)
        }
        connectedEndpointId = null
        activeSessionCode = ""
        latestHostViewSnapshot = null
        isHostMode = false
        _incomingClientView.value = null
        _incomingClientPointer.value = null
        _incomingClientSpelling.value = null
        _connectionState.value = NearbyConnectionState.IDLE
        _statusDetail.value = ""
    }

    companion object {
        const val SERVICE_ID = "com.aistudio.therageno.nearby.v1"
        private const val TAG = "NearbySessionManager"

        fun endpointNameForSession(sessionCode: String): String = "TG:${sessionCode.uppercase()}"
    }
}

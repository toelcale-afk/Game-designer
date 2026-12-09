package com.example.ui.sync

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.layout.AutoLayoutEngine
import com.example.sync.ClientPointerState
import com.example.sync.ClientViewMode
import com.example.sync.ClientViewState
import com.example.sync.LiveUiState
import com.example.sync.NearbyConnectionState
import com.example.ui.canvas.EcoMapCanvas
import com.example.ui.canvas.GenogramCanvas

/**
 * Coordinates the Tablet Client View Mode flow:
 * - Before scan/join: launches [QrScannerScreen] (CameraX + ML Kit QR reader).
 * - Immediately upon QR scan/join: locks the tablet into [ClientViewerScreen].
 */
@Composable
fun ClientViewerFlowScreen(
    isLocked: Boolean,
    isJoinBusy: Boolean,
    joinError: String?,
    pendingDeepLinkCode: String?,
    nearbyState: NearbyConnectionState,
    clientViewUiState: LiveUiState<ClientViewState>,
    clientPointer: ClientPointerState?,
    onConsumeDeepLinkCode: () -> Unit,
    onQrScanned: (String) -> Unit,
    onJoinSession: (String) -> Unit,
    onAttemptUnlock: (String) -> Boolean,
    onExitEndedSession: () -> Unit,
    onSendPointer: (sessionCode: String, x: Float, y: Float, active: Boolean, viewMode: ClientViewMode, force: Boolean) -> Unit,
    onSendSpelling: (sessionCode: String, text: String) -> Unit = { _, _ -> },
    onSwitchToHost: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isLocked) {
        QrScannerScreen(
            isJoinBusy = isJoinBusy,
            joinError = joinError,
            pendingDeepLinkCode = pendingDeepLinkCode,
            onConsumeDeepLinkCode = onConsumeDeepLinkCode,
            onQrScanned = onQrScanned,
            onManualCodeSubmitted = onJoinSession,
            onBackToHost = onSwitchToHost,
            modifier = modifier
        )
    } else {
        ClientViewerScreen(
            clientViewUiState = clientViewUiState,
            nearbyState = nearbyState,
            clientPointer = clientPointer,
            onAttemptUnlock = onAttemptUnlock,
            onExitEndedSession = onExitEndedSession,
            onSendPointer = onSendPointer,
            onSendSpelling = onSendSpelling,
            modifier = modifier
        )
    }
}

/**
 * Passcode-Protected, Full-Screen, Read-Only Client Viewer Screen.
 * - Uses TheraGeno's calming warm stone & muted sage low-glare palette.
 * - Hides all editing tools, clinical impressions, interviewer cues, and navigation chrome.
 * - Intercepts system back gestures (`BackHandler`) until the practitioner's 4-digit PIN is entered.
 * - Supports live two-way touch pointing back to the Practitioner Host without modifying nodes/text.
 */
@Composable
fun ClientViewerScreen(
    clientViewUiState: LiveUiState<ClientViewState>,
    nearbyState: NearbyConnectionState,
    clientPointer: ClientPointerState?,
    onAttemptUnlock: (String) -> Boolean,
    onExitEndedSession: () -> Unit,
    onSendPointer: (sessionCode: String, x: Float, y: Float, active: Boolean, viewMode: ClientViewMode, force: Boolean) -> Unit,
    onSendSpelling: (sessionCode: String, text: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showUnlockDialog by remember { mutableStateOf(false) }
    var showScreenPinningTip by rememberSaveable { mutableStateOf(true) }

    // Intercept system back navigation so the user cannot leave without the 4-digit passcode
    BackHandler(enabled = true) {
        showUnlockDialog = true
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("locked_client_viewer_screen")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (clientViewUiState) {
                is LiveUiState.Idle, is LiveUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Syncing calm client view…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is LiveUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Connection Paused",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = clientViewUiState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                is LiveUiState.Active -> {
                    val view = clientViewUiState.data
                    ClientViewContentCanvas(
                        view = view,
                        pointer = clientPointer,
                        onExitEndedSession = onExitEndedSession,
                        onSendPointer = onSendPointer,
                        onSendSpelling = onSendSpelling,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Brief one-time Android Screen Pinning tip for practitioner
            if (showScreenPinningTip) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 12.dp, start = 16.dp, end = 104.dp)
                        .widthIn(max = 520.dp)
                        .testTag("screen_pinning_tip_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (nearbyState == NearbyConnectionState.CONNECTED) {
                                "Paired via Nearby. Tip: Enable Android Screen Pinning on this tablet for full OS-level lock."
                            } else {
                                "Practitioner tip: For full OS-level lock, you can also enable Android Screen Pinning on this tablet."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { showScreenPinningTip = false },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("dismiss_pinning_tip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss tip",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Subtle corner Unlock / Exit control
            Surface(
                onClick = { showUnlockDialog = true },
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 12.dp, end = 12.dp)
                    .testTag("client_unlock_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Unlock and Exit Client Viewer",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Unlock / Exit",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showUnlockDialog) {
        PasscodeUnlockDialog(
            onDismiss = { showUnlockDialog = false },
            onFlipOrientation = {
                val activity = context as? Activity
                if (activity != null) {
                    runCatching {
                        activity.requestedOrientation =
                            if (activity.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
                                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                            }
                    }
                }
            },
            onVerifyPin = { pin ->
                val unlocked = onAttemptUnlock(pin)
                if (unlocked) {
                    val activity = context as? Activity
                    runCatching {
                        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                    showUnlockDialog = false
                }
                unlocked
            }
        )
    }
}

/**
 * Shared read-only Client View renderer used by both the full-screen [ClientViewerScreen]
 * and the Practitioner Host's interactive "Simulate Client Screen" preview.
 */
@Composable
fun ClientViewContentCanvas(
    view: ClientViewState,
    pointer: ClientPointerState?,
    onExitEndedSession: () -> Unit,
    onSendPointer: (sessionCode: String, x: Float, y: Float, active: Boolean, viewMode: ClientViewMode, force: Boolean) -> Unit,
    onSendSpelling: (sessionCode: String, text: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        when {
            view.status == "ENDED" -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Session Complete",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Thank you for your time today. The practitioner has ended the shared view.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onExitEndedSession,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("ended_session_return_button")
                        ) {
                            Text("Return")
                        }
                    }
                }
            }

            view.paused -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp)
                        .testTag("client_paused_screen"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PauseCircleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = "Taking a Brief Pause",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Your screen is resting calmly. It will return automatically when your practitioner resumes.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 420.dp)
                        )
                    }
                }
            }

            else -> {
                when (view.activeViewMode) {
                    ClientViewMode.GUIDED_STEP -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp, vertical = 64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(28.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 640.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 32.dp, vertical = 36.dp),
                                    verticalArrangement = Arrangement.spacedBy(20.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = view.domainTitle.ifBlank { "Guided Conversation" },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                            )
                                        }
                                        Text(
                                            text = "Step ${view.stepNumber} of ${view.totalSteps}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Text(
                                        text = view.promptText.ifBlank { "We are walking through your story together at a comfortable pace." },
                                        style = MaterialTheme.typography.headlineMedium.copy(lineHeight = 36.sp),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("client_prompt_text")
                                    )

                                    if (view.secondaryPromptText.isNotBlank()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.background,
                                            shape = RoundedCornerShape(18.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = view.secondaryPromptText,
                                                style = MaterialTheme.typography.titleMedium.copy(lineHeight = 28.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(20.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.TouchApp,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (view.unlockedRegion.active) {
                                                "Tap or slide inside the highlighted area to point something out."
                                            } else {
                                                "Tap or slide anywhere on the screen to point something out."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ClientViewMode.GENOGRAM -> {
                        val readOnlyCase = remember(view.genogramNodes, view.genogramUnions, view.genogramRelationships, view.clientLabel) {
                            view.toReadOnlyGenogramCase()
                        }
                        val layoutResult = remember(readOnlyCase) {
                            AutoLayoutEngine.calculateLayout(readOnlyCase)
                        }
                        GenogramCanvas(
                            layoutResult = layoutResult,
                            emotionalRelationships = readOnlyCase.emotionalRelationships,
                            selectedPersonId = null,
                            selectedRelationshipId = null,
                            showEmotionalBonds = true,
                            showClinicalBadges = false,
                            onPersonSelected = {},
                            onRelationshipSelected = {},
                            onNodeDragged = { _, _, _ -> },
                            onNodeDragCommitted = { _, _, _ -> },
                            onResetLayout = {},
                            readOnly = true
                        )
                    }

                    ClientViewMode.ECO_MAP -> {
                        val readOnlyCase = remember(view.ecoMapNodes, view.clientLabel) {
                            view.toReadOnlyGenogramCase()
                        }
                        EcoMapCanvas(
                            clientLabel = view.clientLabel,
                            nodes = readOnlyCase.ecoMapNodes,
                            onNodeTapped = {},
                            onAddNodeClick = {},
                            readOnly = true
                        )
                    }
                }

                // Calm frosted veil over locked outer areas when the Host dragged an unlock box
                ClientRegionLockMaskOverlay(
                    unlockedRegion = view.unlockedRegion
                )

                // Touch-to-point capture layer + soft local ripple echo (restricted to unlocked box if active)
                InteractivePointerCaptureSurface(
                    enabled = true,
                    unlockedRegion = view.unlockedRegion,
                    onPointerEvent = { x, y, active, force ->
                        onSendPointer(view.sessionCode, x, y, active, view.activeViewMode, force)
                    }
                )
                ClientPointerOverlay(
                    pointer = pointer,
                    expectedViewMode = view.activeViewMode,
                    showLabel = false
                )

                // Practitioner-toggled "Help Spell a Name" single-purpose helper layered above pointer capture
                AnimatedVisibility(
                    visible = view.allowClientSpelling,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .widthIn(max = 560.dp)
                ) {
                    ClientSpellingHelperCard(
                        promptLabel = view.spellingPromptLabel.ifBlank { "Type how to spell a name" },
                        onSubmit = { typedText ->
                            onSendSpelling(view.sessionCode, typedText)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ClientSpellingHelperCard(
    promptLabel: String,
    onSubmit: (String) -> Unit
) {
    var draftText by rememberSaveable { mutableStateOf("") }
    var sentConfirmation by remember { mutableStateOf(false) }

    LaunchedEffect(sentConfirmation) {
        if (sentConfirmation) {
            delay(2600L)
            sentConfirmation = false
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("client_spelling_helper_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = promptLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (sentConfirmation) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Sent",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it.take(120) },
                    placeholder = { Text("Type spelling here…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("client_spelling_input")
                )
                Button(
                    onClick = {
                        val cleaned = draftText.trim()
                        if (cleaned.isNotEmpty()) {
                            onSubmit(cleaned)
                            draftText = ""
                            sentConfirmation = true
                        }
                    },
                    enabled = draftText.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("client_spelling_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send spelling",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send")
                }
            }
        }
    }
}

@Composable
private fun PasscodeUnlockDialog(
    onDismiss: () -> Unit,
    onFlipOrientation: () -> Unit,
    onVerifyPin: (String) -> Boolean
) {
    var enteredPin by remember { mutableStateOf("") }
    var wrongPinError by remember { mutableStateOf(false) }

    fun appendDigit(digit: String) {
        if (enteredPin.length >= 4) return
        wrongPinError = false
        val next = enteredPin + digit
        enteredPin = next
        if (next.length == 4) {
            val ok = onVerifyPin(next)
            if (!ok) {
                wrongPinError = true
                enteredPin = ""
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val digit = when (event.key) {
                Key.Zero, Key.NumPad0 -> "0"
                Key.One, Key.NumPad1 -> "1"
                Key.Two, Key.NumPad2 -> "2"
                Key.Three, Key.NumPad3 -> "3"
                Key.Four, Key.NumPad4 -> "4"
                Key.Five, Key.NumPad5 -> "5"
                Key.Six, Key.NumPad6 -> "6"
                Key.Seven, Key.NumPad7 -> "7"
                Key.Eight, Key.NumPad8 -> "8"
                Key.Nine, Key.NumPad9 -> "9"
                else -> null
            }
            when {
                digit != null -> {
                    appendDigit(digit)
                    true
                }
                event.key == Key.Backspace -> {
                    if (enteredPin.isNotEmpty()) {
                        enteredPin = enteredPin.dropLast(1)
                    }
                    true
                }
                event.key == Key.Escape -> {
                    onDismiss()
                    true
                }
                else -> false
            }
        },
        icon = {
            Icon(
                imageVector = Icons.Default.LockOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Practitioner Unlock",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Enter the 4-digit Client Lock Passcode to exit Client View Mode.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                // 4 PIN dots
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { idx ->
                        val filled = idx < enteredPin.length
                        Surface(
                            color = if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.size(16.dp)
                        ) {}
                    }
                }

                if (wrongPinError) {
                    Text(
                        text = "Incorrect passcode. Please try again.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowDigits ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            rowDigits.forEach { d ->
                                OutlinedButton(
                                    onClick = { appendDigit(d) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .size(width = 64.dp, height = 48.dp)
                                        .testTag("pin_key_$d")
                                ) {
                                    Text(d, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Spacer(modifier = Modifier.size(width = 64.dp, height = 48.dp))
                        OutlinedButton(
                            onClick = { appendDigit("0") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .size(width = 64.dp, height = 48.dp)
                                .testTag("pin_key_0")
                        ) {
                            Text("0", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                if (enteredPin.isNotEmpty()) {
                                    enteredPin = enteredPin.dropLast(1)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .size(width = 64.dp, height = 48.dp)
                                .testTag("pin_key_backspace")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                TextButton(
                    onClick = onFlipOrientation,
                    modifier = Modifier.testTag("flip_orientation_button")
                ) {
                    Icon(Icons.Default.ScreenRotation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Flip Tablet Orientation")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Stay Locked")
            }
        }
    )
}

/**
 * Floating docked preview of the locked Client Tablet right inside Practitioner Host mode
 * when "Simulate Client Screen" is enabled so the user can test touch pointing and filtered sync on one device.
 */
@Composable
fun SimulatedClientTabletPreview(
    view: ClientViewState,
    pointer: ClientPointerState?,
    onClose: () -> Unit,
    onSendPointer: (sessionCode: String, x: Float, y: Float, active: Boolean, viewMode: ClientViewMode, force: Boolean) -> Unit,
    onSendSpelling: (sessionCode: String, text: String) -> Unit = { _, _ -> },
    onStartDrawUnlockBox: () -> Unit = {},
    onClearUnlockedRegion: () -> Unit = {},
    isSidePane: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = if (isSidePane) RoundedCornerShape(0.dp) else RoundedCornerShape(20.dp),
        border = if (isSidePane) null else BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        tonalElevation = if (isSidePane) 2.dp else 6.dp,
        shadowElevation = if (isSidePane) 0.dp else 8.dp,
        modifier = if (isSidePane) {
            modifier.testTag("simulated_client_tablet_preview")
        } else {
            modifier
                .fillMaxWidth()
                .height(if (view.allowClientSpelling) 360.dp else 290.dp)
                .padding(12.dp)
                .testTag("simulated_client_tablet_preview")
        }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TabletMac,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (view.unlockedRegion.active) {
                                "Simulated Tablet (${view.sessionCode}) • Box Unlocked"
                            } else {
                                "Simulated Client Tablet (${view.sessionCode}) • Touch to point"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        TextButton(
                            onClick = {
                                if (view.unlockedRegion.active) {
                                    onClearUnlockedRegion()
                                } else {
                                    onStartDrawUnlockBox()
                                }
                            },
                            modifier = Modifier.testTag("simulated_tablet_drag_box_button")
                        ) {
                            Icon(
                                imageVector = if (view.unlockedRegion.active) Icons.Default.Lock else Icons.Default.CropFree,
                                contentDescription = if (view.unlockedRegion.active) "Lock full screen" else "Drag box to unlock region",
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (view.unlockedRegion.active) "Lock All" else "Drag Box",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close simulated tablet",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                ClientViewContentCanvas(
                    view = view,
                    pointer = pointer,
                    onExitEndedSession = onClose,
                    onSendPointer = onSendPointer,
                    onSendSpelling = onSendSpelling,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

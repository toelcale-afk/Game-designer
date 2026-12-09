package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutFromFirebase
import com.example.sync.AppDeviceRole
import com.example.sync.FirestoreLiveSessionRepository
import com.example.sync.LiveSessionViewModel
import com.example.sync.NearbySessionManager
import com.example.sync.OfflineNoOpLiveSessionTransport
import com.example.sync.PairingQrPayload
import com.example.ui.GenogramMainScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.sync.ClientViewerFlowScreen
import com.example.ui.sync.RoleSelectorScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.GenogramViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.io.File

class MainActivity : ComponentActivity() {

    private val genogramViewModel: GenogramViewModel by viewModels {
        viewModelFactory {
            initializer {
                GenogramViewModel(
                    storageFile = File(applicationContext.filesDir, "therageno_autosave_v1.json")
                )
            }
        }
    }
    private val deepLinkPairingUri = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TheraGenoAppRoot(
                        genogramViewModel = genogramViewModel,
                        incomingDeepLinkUri = deepLinkPairingUri.value,
                        onDeepLinkConsumed = { deepLinkPairingUri.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val dataString = intent?.data?.toString() ?: return
        val parsed = PairingQrPayload.parse(dataString)
        if (parsed != null) {
            deepLinkPairingUri.value = parsed.toQrUri()
        }
    }
}

@Composable
private fun TheraGenoAppRoot(
    genogramViewModel: GenogramViewModel,
    incomingDeepLinkUri: String?,
    onDeepLinkConsumed: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    var showSignInScreen by rememberSaveable { mutableStateOf(false) }

    if (showSignInScreen && currentUser == null) {
        AuthScreen(
            onAuthSuccess = {
                showSignInScreen = false
            },
            onContinueOffline = {
                showSignInScreen = false
            }
        )
    } else {
        val sessionOwnerKey = currentUser?.uid ?: "offline"
        val isSignedIn = currentUser != null

        key(sessionOwnerKey) {
            val liveViewModel: LiveSessionViewModel = viewModel(
                key = sessionOwnerKey,
                factory = viewModelFactory {
                    initializer {
                        LiveSessionViewModel(
                            repository = if (isSignedIn) {
                                FirestoreLiveSessionRepository(context.applicationContext)
                            } else {
                                OfflineNoOpLiveSessionTransport()
                            },
                            currentUserId = currentUser?.uid.orEmpty(),
                            nearbyManager = NearbySessionManager(context.applicationContext),
                            isCloudSyncAvailable = isSignedIn
                        )
                    }
                }
            )

            LaunchedEffect(incomingDeepLinkUri) {
                if (!incomingDeepLinkUri.isNullOrBlank()) {
                    liveViewModel.handleDeepLinkJoinCode(incomingDeepLinkUri)
                    onDeepLinkConsumed()
                }
            }

            val hasSelectedRole by liveViewModel.hasSelectedInitialRole.collectAsStateWithLifecycle()
            val deviceRole by liveViewModel.deviceRole.collectAsStateWithLifecycle()
            val isClientLocked by liveViewModel.isClientLocked.collectAsStateWithLifecycle()
            val clientJoinBusy by liveViewModel.clientJoinBusy.collectAsStateWithLifecycle()
            val clientJoinError by liveViewModel.clientJoinError.collectAsStateWithLifecycle()
            val pendingDeepLinkCode by liveViewModel.pendingDeepLinkCode.collectAsStateWithLifecycle()
            val nearbyState by liveViewModel.nearbyState.collectAsStateWithLifecycle()
            val clientViewUiState by liveViewModel.clientViewState.collectAsStateWithLifecycle()
            val clientPointer by liveViewModel.clientPointer.collectAsStateWithLifecycle()

            val triggerSignOut: () -> Unit = {
                liveViewModel.endHostSession()
                signOutFromFirebase(credentialManager, scope)
            }

            when {
                !hasSelectedRole -> {
                    RoleSelectorScreen(
                        userEmail = currentUser?.email,
                        isSignedIn = isSignedIn,
                        onSelectRole = { role -> liveViewModel.selectRole(role) },
                        onRequestSignIn = { showSignInScreen = true },
                        onSignOut = triggerSignOut
                    )
                }

                deviceRole == AppDeviceRole.CLIENT_VIEWER -> {
                    ClientViewerFlowScreen(
                        isLocked = isClientLocked,
                        isJoinBusy = clientJoinBusy,
                        joinError = clientJoinError,
                        pendingDeepLinkCode = pendingDeepLinkCode,
                        nearbyState = nearbyState,
                        clientViewUiState = clientViewUiState,
                        clientPointer = clientPointer,
                        onConsumeDeepLinkCode = { liveViewModel.consumeDeepLinkCode() },
                        onQrScanned = { rawQr -> liveViewModel.joinFromScannedQr(rawQr) },
                        onJoinSession = { code -> liveViewModel.joinAsClientViewer(code) },
                        onAttemptUnlock = { pin -> liveViewModel.attemptUnlockClientViewer(pin) },
                        onExitEndedSession = { liveViewModel.releaseClientViewerSession() },
                        onSendPointer = { code, x, y, active, mode, force ->
                            liveViewModel.sendClientPointer(code, x, y, active, mode, force)
                        },
                        onSendSpelling = { code, text ->
                            liveViewModel.sendClientSpelling(code, text)
                        },
                        onSwitchToHost = { liveViewModel.selectRole(AppDeviceRole.PRACTITIONER_HOST) }
                    )
                }

                else -> {
                    GenogramMainScreen(
                        viewModel = genogramViewModel,
                        liveViewModel = liveViewModel,
                        isSignedIn = isSignedIn,
                        onRequestSignIn = { showSignInScreen = true },
                        onSignOut = triggerSignOut
                    )
                }
            }
        }
    }
}

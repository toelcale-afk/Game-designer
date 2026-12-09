package com.example.ui.sync

import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.sync.BluetoothCheckResult
import com.example.sync.NearbyPermissionHelper
import com.example.sync.PairingQrPayload
import com.example.ui.adaptive.ChromeOsPlatform
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * In-app CameraX + ML Kit Barcode Scanner screen for Client View Mode.
 * Requests Camera + Nearby/Bluetooth permissions, verifies Bluetooth is enabled,
 * and immediately pairs & locks the tablet into [ClientViewerScreen] upon scanning
 * the Chromebook Host's QR code.
 */
@Composable
fun QrScannerScreen(
    isJoinBusy: Boolean,
    joinError: String?,
    pendingDeepLinkCode: String?,
    onConsumeDeepLinkCode: () -> Unit,
    onQrScanned: (String) -> Unit,
    onManualCodeSubmitted: (String) -> Unit,
    onBackToHost: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val requiredPermissions = remember { NearbyPermissionHelper.clientScannerAndNearbyPermissions() }

    var hasPermissions by remember {
        mutableStateOf(NearbyPermissionHelper.hasAllPermissions(context, requiredPermissions))
    }
    var hasCameraOnly by remember {
        mutableStateOf(NearbyPermissionHelper.hasCameraPermission(context))
    }
    var bluetoothStatus by remember {
        mutableStateOf(NearbyPermissionHelper.checkBluetoothStatus(context))
    }
    val deviceHasCamera = remember(context) { ChromeOsPlatform.hasAnyCamera(context) }
    var showManualEntry by rememberSaveable { mutableStateOf(!deviceHasCamera) }
    var manualCodeInput by rememberSaveable { mutableStateOf("") }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var preferFrontCamera by rememberSaveable { mutableStateOf(false) }
    var canFlipCamera by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermissions = NearbyPermissionHelper.hasAllPermissions(context, requiredPermissions)
        hasCameraOnly = NearbyPermissionHelper.hasCameraPermission(context)
        bluetoothStatus = NearbyPermissionHelper.checkBluetoothStatus(context)
    }

    // Auto-join if launched from a deep link QR URI
    LaunchedEffect(pendingDeepLinkCode) {
        if (!pendingDeepLinkCode.isNullOrBlank()) {
            val code = pendingDeepLinkCode
            onConsumeDeepLinkCode()
            onQrScanned(code)
        }
    }

    // Prompt cleanly for Camera + Nearby permissions on entry
    LaunchedEffect(Unit) {
        if (!hasPermissions) {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    BackHandler {
        onBackToHost()
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("qr_scanner_screen")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                showManualEntry -> {
                    ManualCodeEntryCard(
                        codeInput = manualCodeInput,
                        onCodeChange = { manualCodeInput = it },
                        isJoinBusy = isJoinBusy,
                        joinError = joinError,
                        onSubmit = { onManualCodeSubmitted(manualCodeInput) },
                        onSwitchToScanner = { showManualEntry = false },
                        onBackToHost = onBackToHost
                    )
                }

                bluetoothStatus == BluetoothCheckResult.DISABLED -> {
                    BluetoothOffCalmPrompt(
                        title = "Turn On Bluetooth for Nearby Pairing",
                        message = "Bluetooth is currently turned off on this tablet. Enable Bluetooth to pair directly with the Practitioner Host via QR scan, or enter a Wi-Fi session code instead.",
                        onOpenBluetoothSettings = {
                            NearbyPermissionHelper.openBluetoothSettings(context)
                        },
                        onRecheckBluetooth = {
                            bluetoothStatus = NearbyPermissionHelper.checkBluetoothStatus(context)
                        },
                        onUseManualCode = { showManualEntry = true },
                        onBack = onBackToHost
                    )
                }

                !hasCameraOnly -> {
                    CameraPermissionPromptCard(
                        onGrantPermissions = { permissionLauncher.launch(requiredPermissions) },
                        onUseManualCode = { showManualEntry = true },
                        onBack = onBackToHost
                    )
                }

                else -> {
                    // Live CameraX + ML Kit QR Reader (supports rear, front Chromebook webcam, and external USB cameras)
                    CameraXQrPreview(
                        preferFrontCamera = preferFrontCamera,
                        onCanFlipCameraChanged = { canFlipCamera = it },
                        onQrCodeDetected = { raw ->
                            onQrScanned(raw)
                        },
                        onCameraFailure = { msg ->
                            cameraError = msg
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Subtle darkened viewfinder mask & rounded sage scanning frame
                    QrViewfinderOverlay(modifier = Modifier.fillMaxSize())

                    // Top bar over camera
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .align(Alignment.TopCenter),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            onClick = onBackToHost,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("scanner_back_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Back", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (canFlipCamera) {
                                Surface(
                                    onClick = { preferFrontCamera = !preferFrontCamera },
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.testTag("scanner_flip_camera_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Cameraswitch,
                                            contentDescription = "Switch Camera",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Flip",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Bluetooth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Client View Scanner",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Bottom calm guidance + manual fallback card
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCodeScanner,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Scan Practitioner Host QR Code",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "As soon as the QR code is detected, this tablet will connect via Nearby and lock immediately into calm read-only Client View Mode.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            if (cameraError != null || joinError != null) {
                                Text(
                                    text = cameraError ?: joinError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                            }

                            TextButton(
                                onClick = { showManualEntry = true },
                                modifier = Modifier.testTag("switch_to_manual_code_button")
                            ) {
                                Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Enter 6-character code manually instead")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraXQrPreview(
    preferFrontCamera: Boolean,
    onCanFlipCameraChanged: (Boolean) -> Unit,
    onQrCodeDetected: (String) -> Unit,
    onCameraFailure: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val hasDetectedOnce = remember { AtomicBoolean(false) }

    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(options)
    }

    DisposableEffect(Unit) {
        onDispose {
            barcodeScanner.close()
            analysisExecutor.shutdown()
        }
    }

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    LaunchedEffect(previewViewRef, preferFrontCamera) {
        val previewView = previewViewRef ?: return@LaunchedEffect
        val ctx = previewView.context
        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
        cameraProviderFuture.addListener(
            {
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    onCanFlipCameraChanged(ChromeOsPlatform.hasBothFrontAndBackCameras(cameraProvider))

                    val selector = ChromeOsPlatform.selectBestCameraSelector(
                        cameraProvider = cameraProvider,
                        preferFront = preferFrontCamera
                    )
                    if (selector == null) {
                        onCameraFailure("No camera detected on this device. Enter the 6-character session code manually instead.")
                        return@addListener
                    }

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val analyzer = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { imageAnalysis ->
                            imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                processBarcodeFrame(
                                    imageProxy = imageProxy,
                                    scanner = barcodeScanner,
                                    hasDetectedOnce = hasDetectedOnce,
                                    onDetected = { rawQr ->
                                        ContextCompat.getMainExecutor(ctx).execute {
                                            onQrCodeDetected(rawQr)
                                        }
                                    }
                                )
                            }
                        }

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        analyzer
                    )
                } catch (e: Exception) {
                    Log.w("QrScannerScreen", "Unable to start CameraX preview", e)
                    onCameraFailure("Camera preview unavailable on this device. You can enter the 6-character session code manually.")
                }
            },
            ContextCompat.getMainExecutor(ctx)
        )
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PreviewView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                scaleType = PreviewView.ScaleType.FILL_CENTER
                previewViewRef = this
            }
        }
    )
}

@OptIn(ExperimentalGetImage::class)
private fun processBarcodeFrame(
    imageProxy: ImageProxy,
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    hasDetectedOnce: AtomicBoolean,
    onDetected: (String) -> Unit
) {
    val mediaImage = imageProxy.image
    if (mediaImage == null || hasDetectedOnce.get()) {
        imageProxy.close()
        return
    }
    val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
    scanner.process(inputImage)
        .addOnSuccessListener { barcodes ->
            val validQr = barcodes.firstNotNullOfOrNull { barcode ->
                val raw = barcode.rawValue?.trim()
                if (raw != null && PairingQrPayload.parse(raw) != null) raw else null
            }
            if (validQr != null && hasDetectedOnce.compareAndSet(false, true)) {
                onDetected(validQr)
            }
        }
        .addOnCompleteListener {
            imageProxy.close()
        }
}

@Composable
private fun QrViewfinderOverlay(modifier: Modifier = Modifier) {
    val frameColor = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier) {
        val frameSide = (size.minDimension * 0.62f).coerceIn(200f, 520f)
        val left = (size.width - frameSide) / 2f
        val top = (size.height - frameSide) / 2f - 40f

        drawRect(color = Color.Black.copy(alpha = 0.32f))
        drawRoundRect(
            color = Color.White.copy(alpha = 0.14f),
            topLeft = Offset(left, top),
            size = Size(frameSide, frameSide),
            cornerRadius = CornerRadius(28f, 28f)
        )
        drawRoundRect(
            color = frameColor,
            topLeft = Offset(left, top),
            size = Size(frameSide, frameSide),
            cornerRadius = CornerRadius(28f, 28f),
            style = Stroke(width = 6f)
        )
    }
}

@Composable
fun BluetoothOffCalmPrompt(
    title: String,
    message: String,
    onOpenBluetoothSettings: () -> Unit,
    onRecheckBluetooth: () -> Unit,
    onUseManualCode: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("bluetooth_off_prompt")
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.BluetoothDisabled,
                            contentDescription = "Bluetooth is turned off",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onOpenBluetoothSettings,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Bluetooth Settings")
                }
                OutlinedButton(
                    onClick = onRecheckBluetooth,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("I Turned Bluetooth On — Check Again")
                }
                if (onUseManualCode != null) {
                    TextButton(onClick = onUseManualCode) {
                        Text("Join with 6-character code over Wi-Fi instead")
                    }
                }
                TextButton(onClick = onBack) {
                    Text("Return")
                }
            }
        }
    }
}

@Composable
private fun CameraPermissionPromptCard(
    onGrantPermissions: () -> Unit,
    onUseManualCode: () -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Camera Permission",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Text(
                    text = "Allow Camera & Nearby Pairing",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "TheraGeno uses the tablet camera to scan your Practitioner Host's QR code and Bluetooth/Nearby to pair securely.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onGrantPermissions,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Grant Camera & Nearby Access")
                }
                OutlinedButton(
                    onClick = onUseManualCode,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Enter 6-Character Code Manually")
                }
                TextButton(onClick = onBack) {
                    Text("Back")
                }
            }
        }
    }
}

@Composable
private fun ManualCodeEntryCard(
    codeInput: String,
    onCodeChange: (String) -> Unit,
    isJoinBusy: Boolean,
    joinError: String?,
    onSubmit: () -> Unit,
    onSwitchToScanner: () -> Unit,
    onBackToHost: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("client_manual_join_card")
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Join Client View Mode",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Enter the 6-character code or paste the pairing link from your Practitioner Host.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = onCodeChange,
                    label = { Text("6-Character Code or Pairing Link") },
                    placeholder = { Text("e.g., K7M4P2") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_session_code_input")
                )
                if (joinError != null) {
                    Text(
                        text = joinError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
                val isValid = PairingQrPayload.parse(codeInput) != null
                Button(
                    onClick = onSubmit,
                    enabled = !isJoinBusy && isValid,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("join_and_lock_button")
                ) {
                    if (isJoinBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Connecting…")
                    } else {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Join & Lock Viewer")
                    }
                }
                OutlinedButton(
                    onClick = onSwitchToScanner,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Use QR Camera Scanner")
                }
                TextButton(onClick = onBackToHost) {
                    Text("Back to Practitioner Host")
                }
            }
        }
    }
}

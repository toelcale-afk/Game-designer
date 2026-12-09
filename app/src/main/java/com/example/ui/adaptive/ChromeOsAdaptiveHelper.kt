package com.example.ui.adaptive

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Adaptive Material 3 container width tiers computed from [androidx.compose.foundation.layout.BoxWithConstraints]
 * so layouts respond seamlessly to ChromeOS freeform window resizing, foldables, tablets, and phones.
 */
enum class WindowWidthTier {
    COMPACT,   // < 600.dp (phones, narrow ChromeOS split windows)
    MEDIUM,    // 600.dp..839.dp (tablets in portrait, medium ChromeOS windows)
    EXPANDED;  // >= 840.dp (Chromebook landscape/desktop windows, tablets in landscape)

    val useNavigationRail: Boolean
        get() = this != COMPACT

    val supportsSideBySidePane: Boolean
        get() = this == EXPANDED

    companion object {
        fun fromWidth(maxWidth: Dp): WindowWidthTier = when {
            maxWidth >= 840.dp -> EXPANDED
            maxWidth >= 600.dp -> MEDIUM
            else -> COMPACT
        }
    }
}

/**
 * Runtime helpers for ChromeOS (ARC++ / ARCVM) and Android multi-form-factor compatibility.
 */
object ChromeOsPlatform {

    fun isChromeOs(context: Context): Boolean {
        val pm = context.packageManager ?: return false
        return pm.hasSystemFeature("org.chromium.arc") ||
            pm.hasSystemFeature("org.chromium.arc.device_management") ||
            pm.hasSystemFeature("android.hardware.type.pc")
    }

    fun hasAnyCamera(context: Context): Boolean {
        val pm = context.packageManager ?: return false
        return pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) ||
            pm.hasSystemFeature(PackageManager.FEATURE_CAMERA) ||
            pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_EXTERNAL))
    }

    /**
     * Resolves an available [CameraSelector] gracefully across phones, tablets, and Chromebooks.
     * Many clamshell Chromebooks only expose a front-facing or external USB webcam and lack a rear camera.
     */
    fun selectBestCameraSelector(
        cameraProvider: ProcessCameraProvider,
        preferFront: Boolean = false
    ): CameraSelector? {
        val primary = if (preferFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        val fallback = if (preferFront) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA

        if (runCatching { cameraProvider.hasCamera(primary) }.getOrDefault(false)) {
            return primary
        }
        if (runCatching { cameraProvider.hasCamera(fallback) }.getOrDefault(false)) {
            return fallback
        }
        // Fallback for external USB webcams on ChromeOS desktops/boxes
        val available = runCatching { cameraProvider.availableCameraInfos }.getOrDefault(emptyList())
        if (available.isNotEmpty()) {
            return CameraSelector.Builder()
                .addCameraFilter { infos -> infos.take(1) }
                .build()
        }
        return null
    }

    fun hasBothFrontAndBackCameras(cameraProvider: ProcessCameraProvider): Boolean {
        val hasBack = runCatching { cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false)
        val hasFront = runCatching { cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false)
        return hasBack && hasFront
    }
}

package com.example.sync

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

enum class BluetoothCheckResult {
    ENABLED,
    DISABLED,
    UNAVAILABLE
}

object NearbyPermissionHelper {

    /**
     * Returns the OS-version-appropriate runtime permissions required to advertise or discover
     * Nearby Connections (Bluetooth + Nearby Wi-Fi / Location on Android <= 12).
     */
    fun nearbyTransportPermissions(): Array<String> {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.NEARBY_WIFI_DEVICES
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> arrayOf(
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
            else -> arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
    }

    /**
     * Returns Camera + Nearby runtime permissions needed for Client View Mode QR scanning & pairing.
     */
    fun clientScannerAndNearbyPermissions(): Array<String> {
        return (listOf(Manifest.permission.CAMERA) + nearbyTransportPermissions().toList())
            .distinct()
            .toTypedArray()
    }

    fun hasAllPermissions(context: Context, permissions: Array<String>): Boolean {
        return permissions.all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasCameraPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Checks Bluetooth adapter state safely before invoking Nearby Connections.
     */
    fun checkBluetoothStatus(context: Context): BluetoothCheckResult {
        return try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = manager?.adapter ?: return BluetoothCheckResult.UNAVAILABLE
            if (adapter.isEnabled) {
                BluetoothCheckResult.ENABLED
            } else {
                BluetoothCheckResult.DISABLED
            }
        } catch (_: SecurityException) {
            BluetoothCheckResult.DISABLED
        } catch (_: Exception) {
            BluetoothCheckResult.UNAVAILABLE
        }
    }

    fun openBluetoothSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            // Gracefully ignore on devices without a settings activity
        }
    }
}

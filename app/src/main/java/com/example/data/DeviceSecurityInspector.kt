package com.example.data

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.storage.StorageManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class DeviceCheckStatus {
    VERIFIED_SECURE,
    NEEDS_REVIEW,
    MANUAL_CHECK
}

data class SecurityScanFinding(
    val id: String,
    val label: String,
    val detail: String,
    val passed: Boolean,
    val settingsAction: String
)

data class DevicePostureSnapshot(
    val hasSecureScreenLock: Boolean,
    val biometricsEnrolled: Boolean,
    val adbDisabled: Boolean,
    val notificationsEnabled: Boolean,
    val vpnActive: Boolean,
    val securityPatchLevel: String,
    val patchRecent: Boolean,
    val appCacheBytes: Long,
    val findings: List<SecurityScanFinding>,
    val scanScore: Int,
    val maxScore: Int,
    val scannedAtLabel: String
)

object DeviceSecurityInspector {

    fun inspect(context: Context): DevicePostureSnapshot {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val hasLock = keyguard?.isDeviceSecure == true

        val biometrics = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = context.getSystemService(BiometricManager::class.java)
            bm?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            val bm = context.getSystemService(BiometricManager::class.java)
            @Suppress("DEPRECATION")
            bm?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
        } else {
            hasLock
        }

        val adbEnabled = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        } catch (_: Exception) {
            false
        }

        val notificationsEnabled = try {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        } catch (_: Exception) {
            true
        }

        val vpnActive = isVpnTransportActive(context)
        val patch = Build.VERSION.SECURITY_PATCH ?: "Unknown"
        val patchRecent = isPatchWithinMonths(patch, 6)
        val cacheBytes = computeAppCacheBytes(context)

        val findings = listOf(
            SecurityScanFinding(
                id = "scan_lock",
                label = "Screen Lock",
                detail = if (hasLock) "PIN, pattern, or password active" else "No secure lock screen detected",
                passed = hasLock,
                settingsAction = Settings.ACTION_SECURITY_SETTINGS
            ),
            SecurityScanFinding(
                id = "scan_bio",
                label = "Biometric Hardware",
                detail = if (biometrics) "Strong biometric lock enrolled" else "Enroll fingerprint or face unlock",
                passed = biometrics,
                settingsAction = Settings.ACTION_SECURITY_SETTINGS
            ),
            SecurityScanFinding(
                id = "scan_adb",
                label = "USB Debugging Guard",
                detail = if (!adbEnabled) "ADB debugging is off" else "ADB debugging is currently enabled",
                passed = !adbEnabled,
                settingsAction = Settings.ACTION_DEVICE_INFO_SETTINGS
            ),
            SecurityScanFinding(
                id = "scan_patch",
                label = "OS Security Patch",
                detail = if (patchRecent) "Up to date ($patch)" else "Patch level $patch — check updates",
                passed = patchRecent,
                settingsAction = Settings.ACTION_DEVICE_INFO_SETTINGS
            ),
            SecurityScanFinding(
                id = "scan_vpn",
                label = "Encrypted VPN Tunnel",
                detail = if (vpnActive) "Active VPN transport detected" else "No active VPN tunnel detected",
                passed = vpnActive,
                settingsAction = Settings.ACTION_VPN_SETTINGS
            ),
            SecurityScanFinding(
                id = "scan_notif",
                label = "Security Alerts",
                detail = if (notificationsEnabled) "App notifications enabled" else "Notifications muted in OS",
                passed = notificationsEnabled,
                settingsAction = Settings.ACTION_APP_NOTIFICATION_SETTINGS
            )
        )

        val passedCount = findings.count { it.passed }
        val timeLabel = SimpleDateFormat("HH:mm", Locale.US).format(Calendar.getInstance().time)

        return DevicePostureSnapshot(
            hasSecureScreenLock = hasLock,
            biometricsEnrolled = biometrics,
            adbDisabled = !adbEnabled,
            notificationsEnabled = notificationsEnabled,
            vpnActive = vpnActive,
            securityPatchLevel = patch,
            patchRecent = patchRecent,
            appCacheBytes = cacheBytes,
            findings = findings,
            scanScore = passedCount,
            maxScore = findings.size,
            scannedAtLabel = timeLabel
        )
    }

    private fun isVpnTransportActive(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        } catch (_: Exception) {
            false
        }
    }

    private fun isPatchWithinMonths(patchDate: String, months: Int): Boolean {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = fmt.parse(patchDate) ?: return false
            val cutoff = Calendar.getInstance().apply {
                add(Calendar.MONTH, -months)
            }.time
            parsed.after(cutoff)
        } catch (_: Exception) {
            false
        }
    }

    fun computeAppCacheBytes(context: Context): Long {
        val dirs = listOfNotNull(context.cacheDir, context.codeCacheDir, context.externalCacheDir)
        return dirs.sumOf { dirSize(it) }
    }

    fun clearAppCache(context: Context): Long {
        val before = computeAppCacheBytes(context)
        listOfNotNull(context.cacheDir, context.codeCacheDir, context.externalCacheDir).forEach { dir ->
            deleteChildren(dir)
        }
        val after = computeAppCacheBytes(context)
        return (before - after).coerceAtLeast(0L)
    }

    private fun dirSize(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }

    private fun deleteChildren(dir: File?) {
        if (dir == null || !dir.exists() || !dir.isDirectory) return
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                deleteChildren(child)
            }
            child.delete()
        }
    }

    fun formatByteSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f MB", mb)
    }

    fun launchSystemSettings(context: Context, action: String) {
        val targetIntent = Intent(action).apply {
            if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val resolved = targetIntent.resolveActivity(context.packageManager)
        if (resolved != null) {
            context.startActivity(targetIntent)
        } else {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    fun buildStorageIntent(context: Context): Intent {
        val candidates = listOf(
            Intent(StorageManager.ACTION_MANAGE_STORAGE),
            Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                return intent
            }
        }
        return Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchStorageManager(context: Context) {
        context.startActivity(buildStorageIntent(context))
    }
}

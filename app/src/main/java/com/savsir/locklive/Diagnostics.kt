package com.savsir.locklive

import android.content.Context
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.savsir.locklive.data.Prefs
import com.savsir.locklive.shizuku.ShizukuWallpaperBinder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

/** Plain-text report for bug reports: device, Shizuku, the wallpaper API found and the last error. */
object Diagnostics {

    suspend fun build(context: Context, prefs: Prefs, lastFailure: String?): String = withContext(Dispatchers.IO) {
        buildString {
            val self = runCatching {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }.getOrNull()
            appendLine("LockLive ${self?.versionName} (${self?.let(PackageInfoCompat::getLongVersionCode)})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Build: ${Build.DISPLAY}")
            appendLine("Fingerprint: ${Build.FINGERPRINT}")
            appendLine()

            val running = ShizukuWallpaperBinder.isShizukuRunning()
            appendLine("Shizuku installed: ${ShizukuWallpaperBinder.isShizukuInstalled(context)}")
            appendLine("Shizuku running: $running")
            if (running) {
                appendLine("Shizuku version: ${runCatching { Shizuku.getVersion() }.getOrNull()}")
                appendLine("Shizuku uid: ${runCatching { Shizuku.getUid() }.getOrNull()}")
                appendLine("Shizuku permission: ${ShizukuWallpaperBinder.isPermissionGranted()}")
            }
            appendLine()

            appendLine("IWallpaperManager:")
            ShizukuWallpaperBinder.describeSetComponentMethods().forEach { appendLine("  $it") }
            appendLine()

            val current = ShizukuWallpaperBinder.current(context)
            appendLine("Home: ${current.home?.flattenToShortString() ?: "static"}")
            appendLine(
                "Lock: " + when {
                    !current.lockKnown -> "unknown"
                    else -> current.lock?.flattenToShortString() ?: "static"
                }
            )
            val applied = prefs.applied()
            appendLine(
                "Saved: " + (applied?.let { "${it.component.flattenToShortString()} -> ${it.target}" } ?: "none")
            )

            if (lastFailure != null) {
                appendLine()
                appendLine("Last error:")
                appendLine(lastFailure)
            }
        }.trimEnd()
    }
}

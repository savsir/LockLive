package com.savsir.locklive.data

import android.app.WallpaperInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.service.wallpaper.WallpaperService
import android.util.Log
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator

/** One installed live wallpaper service. */
data class LiveWallpaper(
    val component: ComponentName,
    val label: String,
    val appLabel: String,
    val description: String?,
    val thumbnail: Bitmap?,
    val icon: Bitmap?,
    /** The wallpaper's own settings screen, when it declares one. */
    val settingsActivity: ComponentName?
) {
    val packageName: String get() = component.packageName
}

class LiveWallpaperRepository(private val context: Context) {

    /** Every live wallpaper service installed on the device, sorted by name. */
    suspend fun load(): List<LiveWallpaper> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val services = pm.queryIntentServices(
            Intent(WallpaperService.SERVICE_INTERFACE),
            PackageManager.GET_META_DATA
        )
        val collator = Collator.getInstance()
        services.mapNotNull { resolveInfo ->
            // A broken or missing wallpaper meta-data makes the constructor throw; skip that entry
            val info = runCatching { WallpaperInfo(context, resolveInfo) }
                .onFailure { Log.w(TAG, "skipping ${resolveInfo.serviceInfo?.name}", it) }
                .getOrNull() ?: return@mapNotNull null
            val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(info.serviceName)
            LiveWallpaper(
                component = info.component,
                label = label,
                appLabel = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(info.packageName, 0)).toString()
                }.getOrDefault(info.packageName),
                description = runCatching { info.loadDescription(pm)?.toString() }.getOrNull()
                    ?.takeIf { it.isNotBlank() },
                thumbnail = runCatching { info.loadThumbnail(pm)?.scaledBitmap(THUMB_MAX_PX) }.getOrNull(),
                icon = runCatching { info.loadIcon(pm)?.scaledBitmap(ICON_PX) }.getOrNull(),
                settingsActivity = info.settingsActivity?.let { ComponentName(info.packageName, it) }
            )
        }.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    /** Rasterizes the drawable with its longest side at most [maxPx], keeping the aspect ratio. */
    private fun Drawable.scaledBitmap(maxPx: Int): Bitmap {
        val w = intrinsicWidth.takeIf { it > 0 } ?: maxPx
        val h = intrinsicHeight.takeIf { it > 0 } ?: maxPx
        val scale = minOf(1f, maxPx.toFloat() / maxOf(w, h))
        return toBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
    }

    private companion object {
        const val TAG = "LockLiveRepo"
        const val THUMB_MAX_PX = 512
        const val ICON_PX = 144
    }
}

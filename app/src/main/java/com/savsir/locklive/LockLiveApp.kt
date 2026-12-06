package com.savsir.locklive

import android.app.Application
import android.content.Context
import android.util.Log
import com.savsir.locklive.data.LiveWallpaperRepository
import com.savsir.locklive.data.Prefs
import com.savsir.locklive.shizuku.ShizukuWallpaperBinder
import com.savsir.locklive.shizuku.Target

class LockLiveApp : Application() {
    val prefs by lazy { Prefs(this) }
    val repository by lazy { LiveWallpaperRepository(this) }
}

/**
 * Keeps the last binding across reboots without fighting the user:
 *  - after a reboot (boot count changed) it binds the wallpaper again once, in case the OEM reset it;
 *  - within the same boot, if a screen now shows something else, the user changed it on purpose,
 *    so the saved binding is forgotten instead of being forced back.
 *
 * Blocking IPC — call off the main thread.
 */
suspend fun reassertBinding(context: Context, prefs: Prefs) {
    val applied = prefs.applied() ?: return
    if (applied.bootCount != Prefs.bootCount(context)) {
        // Shizuku not started or not granted since boot: try again on the next app open
        if (!ShizukuWallpaperBinder.isPermissionGranted()) return
        val result = ShizukuWallpaperBinder.apply(context, applied.component, applied.target)
        Log.i("LockLive", "re-bind after reboot -> $result")
        if (result is ShizukuWallpaperBinder.Result.Success) prefs.markBoundThisBoot()
        return
    }
    val current = ShizukuWallpaperBinder.current(context)
    val lockChanged = applied.target != Target.HOME && current.lockKnown && current.lock != applied.component
    val homeChanged = applied.target != Target.LOCK && current.home != applied.component
    if (lockChanged || homeChanged) prefs.clearApplied()
}

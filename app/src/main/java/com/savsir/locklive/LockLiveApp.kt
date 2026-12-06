package com.savsir.locklive

import android.app.Application
import android.content.Context
import android.util.Log
import com.savsir.locklive.data.LiveWallpaperRepository
import com.savsir.locklive.data.Prefs
import com.savsir.locklive.data.RebindPolicy
import com.savsir.locklive.shizuku.ShizukuWallpaperBinder
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LockLiveApp : Application() {
    val prefs by lazy { Prefs(this) }
    val repository by lazy { LiveWallpaperRepository(this) }
}

enum class ReassertOutcome {
    /** Nothing saved, or every screen already shows the saved wallpaper. */
    NOTHING,
    REBOUND,
    /** The user picked something else (or the wallpaper was uninstalled), so the binding was dropped. */
    FORGOTTEN,
    /** A screen needs binding again but Shizuku is not running or not granted yet. */
    NEEDS_SHIZUKU,
    FAILED
}

// Resume, binder callbacks, package changes and the boot receiver can all ask at once
private val reassertLock = Mutex()

/**
 * Keeps the last binding without fighting the user; see [RebindPolicy] for the rules. When a screen
 * needs binding again and Shizuku is not ready, it is retried on the next call.
 *
 * Blocking IPC — call off the main thread.
 */
suspend fun reassertBinding(context: Context, prefs: Prefs): ReassertOutcome = reassertLock.withLock {
    val outcome = reassertLocked(context, prefs)
    if (outcome != ReassertOutcome.NEEDS_SHIZUKU && outcome != ReassertOutcome.FAILED) {
        RestoreNotification.cancel(context)
    }
    outcome
}

private suspend fun reassertLocked(context: Context, prefs: Prefs): ReassertOutcome {
    val applied = prefs.applied() ?: return ReassertOutcome.NOTHING
    val updated = Prefs.packageUpdateTime(context, applied.component.packageName)
    if (updated == null) {
        Log.i(TAG, "${applied.component.flattenToShortString()} is no longer installed; forgetting it")
        prefs.clearApplied()
        return ReassertOutcome.FORGOTTEN
    }
    val rebooted = applied.bootCount != Prefs.bootCount(context)
    // Bindings saved before the install time was recorded: start tracking from now
    val packageUpdated = applied.packageUpdated != null && applied.packageUpdated != updated
    val current = ShizukuWallpaperBinder.current(context)
    val decision = RebindPolicy.decide(
        applied = applied.component.flattenToString(),
        target = applied.target,
        home = current.home?.flattenToString(),
        lock = current.lock?.flattenToString(),
        lockKnown = current.lockKnown,
        rebooted = rebooted,
        packageUpdated = packageUpdated
    )
    if (decision != RebindPolicy.Decision.KEEP) {
        Log.i(TAG, "reassert: $decision (rebooted=$rebooted, updated=$packageUpdated, $current)")
    }
    return when (decision) {
        RebindPolicy.Decision.KEEP -> {
            if (rebooted || applied.packageUpdated != updated) prefs.markChecked(updated)
            ReassertOutcome.NOTHING
        }
        RebindPolicy.Decision.FORGET -> {
            prefs.clearApplied()
            ReassertOutcome.FORGOTTEN
        }
        RebindPolicy.Decision.REBIND -> {
            if (!ShizukuWallpaperBinder.isPermissionGranted()) return ReassertOutcome.NEEDS_SHIZUKU
            val result = ShizukuWallpaperBinder.apply(context, applied.component, applied.target)
            Log.i(TAG, "re-bind -> $result")
            if (result is ShizukuWallpaperBinder.Result.Success) {
                prefs.markChecked(updated)
                ReassertOutcome.REBOUND
            } else {
                ReassertOutcome.FAILED
            }
        }
    }
}

private const val TAG = "LockLive"

package com.savsir.locklive

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.savsir.locklive.shizuku.ShizukuWallpaperBinder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

/**
 * Binds the last wallpaper again after a reboot, in case the OEM reset it. Shizuku's binder reaches
 * a freshly started process asynchronously, so this waits for it for a while (rooted Shizuku starts
 * at boot). Without root Shizuku is usually not running yet; then a reminder notification is shown
 * and [MainActivity] retries the next time the app is opened.
 */
class BootReceiver : BroadcastReceiver() {

    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return

        val app = context.applicationContext as? LockLiveApp ?: return
        val pending = goAsync()
        GlobalScope.launch(Dispatchers.IO) {
            try {
                if (app.prefs.applied() == null) return@launch
                // Even without Shizuku the check runs: it may find nothing to do, or a user change
                ShizukuWallpaperBinder.awaitBinder(BINDER_WAIT_MS)
                when (reassertBinding(app, app.prefs)) {
                    ReassertOutcome.NEEDS_SHIZUKU, ReassertOutcome.FAILED -> RestoreNotification.show(app)
                    else -> Unit
                }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        // Well under the ~60 s limit for a background broadcast handled with goAsync()
        const val BINDER_WAIT_MS = 30_000L
    }
}

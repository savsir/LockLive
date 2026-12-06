package com.savsir.locklive

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.savsir.locklive.shizuku.ShizukuWallpaperBinder
import com.savsir.locklive.ui.MainScreen
import com.savsir.locklive.ui.MainViewModel
import com.savsir.locklive.ui.ShizukuState
import com.savsir.locklive.ui.theme.LockLiveTheme
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    // The result needs no handling: without the permission the reboot reminder is simply not shown
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    private val binderReceived = Shizuku.OnBinderReceivedListener { runOnUiThread { viewModel.refresh() } }
    private val binderDead = Shizuku.OnBinderDeadListener { runOnUiThread { viewModel.refresh() } }
    private val permissionResult = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode != ShizukuWallpaperBinder.PERMISSION_REQUEST_CODE) return@OnRequestPermissionResultListener
        runOnUiThread {
            if (grantResult != PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, R.string.msg_permission_denied, Toast.LENGTH_LONG).show()
            }
            viewModel.refresh()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        Shizuku.addBinderReceivedListenerSticky(binderReceived)
        Shizuku.addBinderDeadListener(binderDead)
        Shizuku.addRequestPermissionResultListener(permissionResult)

        setContent {
            LockLiveTheme {
                MainScreen(
                    viewModel = viewModel,
                    onShizukuAction = ::onShizukuAction,
                    onOpenSettings = ::openWallpaperSettings,
                    onApplied = ::requestNotificationPermission
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(binderReceived)
        Shizuku.removeBinderDeadListener(binderDead)
        Shizuku.removeRequestPermissionResultListener(permissionResult)
        super.onDestroy()
    }

    /** Guides the user through the next Shizuku step: install, start, or grant the permission. */
    private fun onShizukuAction(state: ShizukuState) {
        when (state) {
            ShizukuState.NotInstalled, ShizukuState.Outdated -> openUrl(ShizukuWallpaperBinder.SHIZUKU_DOWNLOAD_URL)
            ShizukuState.NotRunning -> {
                val launch = ShizukuWallpaperBinder.shizukuLaunchIntent(this)
                if (launch != null) startActivity(launch) else openUrl(ShizukuWallpaperBinder.SHIZUKU_DOWNLOAD_URL)
            }
            ShizukuState.NeedsPermission -> ShizukuWallpaperBinder.requestPermission()
            ShizukuState.Ready -> Unit
        }
    }

    /**
     * Asked after the first successful apply, when the reboot reminder becomes useful. Once the
     * user denies it twice the system stops showing the dialog, so asking again is harmless.
     */
    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun openWallpaperSettings(component: ComponentName) {
        try {
            startActivity(Intent().setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.msg_settings_unavailable, Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            Toast.makeText(this, R.string.msg_settings_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openUrl(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
}

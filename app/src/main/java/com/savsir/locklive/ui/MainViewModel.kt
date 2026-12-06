package com.savsir.locklive.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.savsir.locklive.Diagnostics
import com.savsir.locklive.LockLiveApp
import com.savsir.locklive.RestoreNotification
import com.savsir.locklive.data.LiveWallpaper
import com.savsir.locklive.reassertBinding
import com.savsir.locklive.shizuku.ShizukuWallpaperBinder
import com.savsir.locklive.shizuku.ShizukuWallpaperBinder.FailureKind
import com.savsir.locklive.shizuku.ShizukuWallpaperBinder.Result
import com.savsir.locklive.shizuku.Target
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ShizukuState { NotInstalled, NotRunning, Outdated, NeedsPermission, Ready }

data class UiState(
    val shizuku: ShizukuState = ShizukuState.NotRunning,
    val loading: Boolean = true,
    val wallpapers: List<LiveWallpaper> = emptyList(),
    val selected: ComponentName? = null,
    val target: Target = Target.BOTH,
    val applying: Boolean = false,
    val current: ShizukuWallpaperBinder.Current? = null
) {
    val selectedWallpaper: LiveWallpaper? get() = wallpapers.firstOrNull { it.component == selected }
    val canApply: Boolean get() = shizuku == ShizukuState.Ready && selected != null && !applying
}

sealed interface UiMessage {
    data object Applied : UiMessage
    data object PermissionDenied : UiMessage
    data object ShizukuUnavailable : UiMessage
    data class Failed(val reason: String, val kind: FailureKind) : UiMessage
    data object LockCleared : UiMessage
    data object LockClearFailed : UiMessage
    data object DiagnosticsCopied : UiMessage
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as LockLiveApp

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Last bind error with its stack trace, for the diagnostics report. */
    private var lastFailure: String? = null

    private var loadJob: Job? = null

    /** Reloads the list when a wallpaper app is installed, updated or removed while the app runs. */
    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // An update sends removed + added + replaced in a row: wait for them to settle
            loadWallpapers(delayMs = PACKAGE_SETTLE_MS, thenRefresh = true)
        }
    }

    init {
        loadWallpapers()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        // Package broadcasts come from the system, which reaches non-exported receivers too
        ContextCompat.registerReceiver(app, packageReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onCleared() {
        runCatching { app.unregisterReceiver(packageReceiver) }
    }

    fun loadWallpapers() = loadWallpapers(delayMs = 0, thenRefresh = false)

    private fun loadWallpapers(delayMs: Long, thenRefresh: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (delayMs > 0) delay(delayMs)
            _state.update { it.copy(loading = true) }
            val list = app.repository.load()
            _state.update { s ->
                // Drop a selection whose wallpaper was uninstalled
                val kept = s.selected?.takeIf { c -> list.any { it.component == c } }
                s.copy(
                    loading = false,
                    wallpapers = list,
                    // Start from what the home screen shows, if it is a live wallpaper
                    selected = kept ?: s.current?.home?.takeIf { c -> list.any { it.component == c } }
                )
            }
            // The update may have reset the wallpaper; let the saved binding react to it
            if (thenRefresh) refresh()
        }
    }

    /** Re-reads Shizuku and wallpaper state; call on resume and when Shizuku's binder changes. */
    fun refresh() {
        viewModelScope.launch {
            val shizuku = readShizukuState()
            val current = withContext(Dispatchers.IO) {
                // Runs without Shizuku too: it may only need to forget the binding
                reassertBinding(app, app.prefs)
                ShizukuWallpaperBinder.current(app)
            }
            _state.update { s ->
                s.copy(
                    shizuku = shizuku,
                    current = current,
                    selected = s.selected ?: current.home?.takeIf { c -> s.wallpapers.any { it.component == c } }
                )
            }
        }
    }

    fun select(component: ComponentName) = _state.update { it.copy(selected = component) }

    fun setTarget(target: Target) = _state.update { it.copy(target = target) }

    fun apply() {
        val s = _state.value
        val component = s.selected ?: return
        if (s.applying) return
        _state.update { it.copy(applying = true) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ShizukuWallpaperBinder.apply(app, component, s.target).also {
                    if (it is Result.Success) {
                        app.prefs.setApplied(component, s.target)
                        RestoreNotification.cancel(app)
                    }
                }
            }
            lastFailure = (result as? Result.Failed)?.let { "${it.reason}\n${it.detail}" }
            _messages.send(
                when (result) {
                    Result.Success -> UiMessage.Applied
                    Result.PermissionDenied -> UiMessage.PermissionDenied
                    Result.ShizukuUnavailable -> UiMessage.ShizukuUnavailable
                    is Result.Failed -> UiMessage.Failed(result.reason, result.kind)
                }
            )
            val current = withContext(Dispatchers.IO) { ShizukuWallpaperBinder.current(app) }
            _state.update { it.copy(applying = false, current = current, shizuku = readShizukuState()) }
        }
    }

    fun clearLock() {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                ShizukuWallpaperBinder.clearLock(app).also { cleared ->
                    if (!cleared) return@also
                    // The lock screen now follows home, so stop binding it again after a reboot
                    when (app.prefs.applied()?.target) {
                        Target.LOCK -> app.prefs.clearApplied()
                        Target.BOTH -> app.prefs.setTarget(Target.HOME)
                        else -> Unit
                    }
                }
            }
            _messages.send(if (ok) UiMessage.LockCleared else UiMessage.LockClearFailed)
            val current = withContext(Dispatchers.IO) { ShizukuWallpaperBinder.current(app) }
            _state.update { it.copy(current = current) }
        }
    }

    /** Copies the diagnostics report to the clipboard. */
    fun copyDiagnostics() {
        viewModelScope.launch {
            val text = Diagnostics.build(app, app.prefs, lastFailure)
            val clipboard = app.getSystemService(ClipboardManager::class.java) ?: return@launch
            clipboard.setPrimaryClip(ClipData.newPlainText("LockLive diagnostics", text))
            // Android 13+ confirms clipboard writes itself
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) _messages.send(UiMessage.DiagnosticsCopied)
        }
    }

    private fun readShizukuState(): ShizukuState = when {
        !ShizukuWallpaperBinder.isShizukuRunning() ->
            if (ShizukuWallpaperBinder.isShizukuInstalled(app)) ShizukuState.NotRunning else ShizukuState.NotInstalled
        ShizukuWallpaperBinder.isShizukuOutdated() -> ShizukuState.Outdated
        !ShizukuWallpaperBinder.isPermissionGranted() -> ShizukuState.NeedsPermission
        else -> ShizukuState.Ready
    }

    private companion object {
        const val PACKAGE_SETTLE_MS = 600L
    }
}

package com.savsir.locklive.data

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.savsir.locklive.shizuku.Target
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(name = "locklive")

/**
 * The last wallpaper LockLive bound, kept so it can be bound again after a reboot.
 * [bootCount] and [packageUpdated] record the boot and the wallpaper app's install time at the last
 * check, so a reboot or an update of that app since then can be told apart from a user change.
 * [packageUpdated] is null for bindings saved before it was recorded.
 */
data class Applied(
    val component: ComponentName,
    val target: Target,
    val bootCount: Int,
    val packageUpdated: Long?
)

class Prefs(private val context: Context) {

    suspend fun applied(): Applied? {
        val p = context.dataStore.data.first()
        val component = p[KEY_COMPONENT]?.let(ComponentName::unflattenFromString) ?: return null
        val target = p[KEY_TARGET]?.let { runCatching { Target.valueOf(it) }.getOrNull() } ?: return null
        return Applied(component, target, p[KEY_BOOT] ?: -1, p[KEY_PKG_UPDATED]?.takeIf { it >= 0 })
    }

    suspend fun setApplied(component: ComponentName, target: Target) {
        val updated = packageUpdateTime(context, component.packageName) ?: -1L
        context.dataStore.edit {
            it[KEY_COMPONENT] = component.flattenToString()
            it[KEY_TARGET] = target.name
            it[KEY_BOOT] = bootCount(context)
            it[KEY_PKG_UPDATED] = updated
        }
    }

    /** Records that the binding was checked (or bound again) in this boot, for this app install. */
    suspend fun markChecked(packageUpdated: Long) {
        context.dataStore.edit {
            it[KEY_BOOT] = bootCount(context)
            it[KEY_PKG_UPDATED] = packageUpdated
        }
    }

    suspend fun setTarget(target: Target) {
        context.dataStore.edit { it[KEY_TARGET] = target.name }
    }

    suspend fun clearApplied() {
        context.dataStore.edit {
            it.remove(KEY_COMPONENT)
            it.remove(KEY_TARGET)
            it.remove(KEY_BOOT)
            it.remove(KEY_PKG_UPDATED)
        }
    }

    companion object {
        private val KEY_COMPONENT = stringPreferencesKey("component")
        private val KEY_TARGET = stringPreferencesKey("target")
        private val KEY_BOOT = intPreferencesKey("boot_count")
        private val KEY_PKG_UPDATED = longPreferencesKey("package_updated")

        fun bootCount(context: Context): Int =
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)

        /** When [packageName] was last installed or updated, or null if it is not installed. */
        fun packageUpdateTime(context: Context, packageName: String): Long? = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(packageName, 0).lastUpdateTime
        }.getOrNull()
    }
}

package com.savsir.locklive.data

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.savsir.locklive.shizuku.Target
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(name = "locklive")

/** The last wallpaper LockLive bound, kept so it can be bound again after a reboot. */
data class Applied(val component: ComponentName, val target: Target, val bootCount: Int)

class Prefs(private val context: Context) {

    suspend fun applied(): Applied? {
        val p = context.dataStore.data.first()
        val component = p[KEY_COMPONENT]?.let(ComponentName::unflattenFromString) ?: return null
        val target = p[KEY_TARGET]?.let { runCatching { Target.valueOf(it) }.getOrNull() } ?: return null
        return Applied(component, target, p[KEY_BOOT] ?: -1)
    }

    suspend fun setApplied(component: ComponentName, target: Target) {
        context.dataStore.edit {
            it[KEY_COMPONENT] = component.flattenToString()
            it[KEY_TARGET] = target.name
            it[KEY_BOOT] = bootCount(context)
        }
    }

    suspend fun markBoundThisBoot() {
        context.dataStore.edit { it[KEY_BOOT] = bootCount(context) }
    }

    suspend fun clearApplied() {
        context.dataStore.edit {
            it.remove(KEY_COMPONENT)
            it.remove(KEY_TARGET)
            it.remove(KEY_BOOT)
        }
    }

    companion object {
        private val KEY_COMPONENT = stringPreferencesKey("component")
        private val KEY_TARGET = stringPreferencesKey("target")
        private val KEY_BOOT = intPreferencesKey("boot_count")

        fun bootCount(context: Context): Int =
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    }
}

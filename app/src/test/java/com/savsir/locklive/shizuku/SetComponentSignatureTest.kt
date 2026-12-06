package com.savsir.locklive.shizuku

import android.app.wallpaper.WallpaperDescription
import android.content.ComponentName
import com.savsir.locklive.shizuku.ShizukuWallpaperBinder.FirstArg
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stand-ins for IWallpaperManager on different builds; only their method signatures matter. */
@Suppress("unused")
private interface LegacyOnly {
    // Always sets the home screen: must never be picked
    fun setWallpaperComponent(component: ComponentName, callingPackage: String, userId: Int)
}

@Suppress("unused")
private interface Android14 {
    fun setWallpaperComponent(component: ComponentName, callingPackage: String, userId: Int)
    fun setWallpaperComponent(component: ComponentName, callingPackage: String, which: Int, userId: Int)
    fun setWallpaperComponentChecked(component: ComponentName, callingPackage: String, which: Int, userId: Int)
    fun clearWallpaper(callingPackage: String, which: Int, userId: Int)
}

@Suppress("unused")
private interface Android16 {
    fun setWallpaperComponentChecked(description: WallpaperDescription, callingPackage: String, which: Int, userId: Int)
    fun setWallpaperComponent(component: ComponentName, callingPackage: String, which: Int, userId: Int)
    // Wrong types: ignored
    fun setWallpaperComponentChecked(component: ComponentName, callingPackage: String, which: Long, userId: Int)
    fun setWallpaperComponentChecked(component: String, callingPackage: String, which: Int, userId: Int)
}

class SetComponentSignatureTest {

    private fun candidates(cls: Class<*>) =
        ShizukuWallpaperBinder.setComponentCandidates(cls).map { (m, kind) ->
            "${m.name}:${m.parameterTypes.first().simpleName}:$kind"
        }

    @Test
    fun `legacy home-only signature is never used`() {
        assertTrue(candidates(LegacyOnly::class.java).isEmpty())
    }

    @Test
    fun `checked variant comes first`() {
        assertEquals(
            listOf(
                "setWallpaperComponentChecked:ComponentName:COMPONENT",
                "setWallpaperComponent:ComponentName:COMPONENT"
            ),
            candidates(Android14::class.java)
        )
    }

    @Test
    fun `wallpaper description signature is recognised`() {
        assertEquals(
            listOf(
                "setWallpaperComponentChecked:WallpaperDescription:DESCRIPTION",
                "setWallpaperComponent:ComponentName:COMPONENT"
            ),
            candidates(Android16::class.java)
        )
    }

    @Test
    fun `first argument kinds`() {
        val int = Int::class.javaPrimitiveType!!
        val str = String::class.java
        assertEquals(
            FirstArg.COMPONENT,
            ShizukuWallpaperBinder.firstArgKind(arrayOf(ComponentName::class.java, str, int, int))
        )
        assertNull(ShizukuWallpaperBinder.firstArgKind(arrayOf(ComponentName::class.java, str, int)))
        assertNull(ShizukuWallpaperBinder.firstArgKind(arrayOf(ComponentName::class.java, str, str, int)))
    }
}

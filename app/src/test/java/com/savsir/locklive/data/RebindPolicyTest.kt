package com.savsir.locklive.data

import com.savsir.locklive.data.RebindPolicy.Decision
import com.savsir.locklive.shizuku.Target
import org.junit.Assert.assertEquals
import org.junit.Test

class RebindPolicyTest {

    private val saved = "com.example/.Wave"
    private val other = "com.other/.Fire"

    private fun decide(
        target: Target = Target.BOTH,
        home: String? = saved,
        lock: String? = saved,
        lockKnown: Boolean = true,
        rebooted: Boolean = false,
        packageUpdated: Boolean = false
    ) = RebindPolicy.decide(saved, target, home, lock, lockKnown, rebooted, packageUpdated)

    @Test
    fun `everything matches - keep`() {
        assertEquals(Decision.KEEP, decide())
        assertEquals(Decision.KEEP, decide(rebooted = true))
    }

    @Test
    fun `reset after reboot - rebind`() {
        assertEquals(Decision.REBIND, decide(lock = null, rebooted = true))
        assertEquals(Decision.REBIND, decide(target = Target.HOME, home = null, rebooted = true))
    }

    @Test
    fun `reset after the wallpaper app was updated - rebind`() {
        assertEquals(Decision.REBIND, decide(lock = null, packageUpdated = true))
    }

    @Test
    fun `static image in the same boot - user choice, forget`() {
        assertEquals(Decision.FORGET, decide(lock = null))
        assertEquals(Decision.FORGET, decide(home = null))
    }

    @Test
    fun `another live wallpaper - forget, even after a reboot`() {
        assertEquals(Decision.FORGET, decide(lock = other))
        assertEquals(Decision.FORGET, decide(home = other, rebooted = true))
        assertEquals(Decision.FORGET, decide(lock = other, home = null, rebooted = true))
    }

    @Test
    fun `screens outside the target are ignored`() {
        assertEquals(Decision.KEEP, decide(target = Target.LOCK, home = other))
        assertEquals(Decision.KEEP, decide(target = Target.HOME, lock = other))
        assertEquals(Decision.KEEP, decide(target = Target.HOME, lock = null, rebooted = true))
    }

    @Test
    fun `unknown lock screen - rebind only when a reset is likely`() {
        assertEquals(Decision.KEEP, decide(target = Target.LOCK, lock = null, lockKnown = false))
        assertEquals(Decision.REBIND, decide(target = Target.LOCK, lock = null, lockKnown = false, rebooted = true))
        assertEquals(Decision.REBIND, decide(lock = null, lockKnown = false, packageUpdated = true))
    }

    @Test
    fun `unknown lock but home changed - forget`() {
        assertEquals(Decision.FORGET, decide(home = other, lock = null, lockKnown = false, rebooted = true))
    }
}

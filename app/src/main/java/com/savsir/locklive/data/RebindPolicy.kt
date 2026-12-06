package com.savsir.locklive.data

import com.savsir.locklive.shizuku.Target

/**
 * Decides what to do with the saved binding, given what each screen shows now. Pure logic, so it
 * can be unit tested without a device; components are passed as flattened strings.
 *
 * Each screen the saved binding covers is in one of four states:
 *  - shows the saved wallpaper: nothing to do;
 *  - shows a static image ("reset"): after a reboot or an update of the wallpaper's app this is the
 *    OEM dropping the binding, so bind again; otherwise the user picked a static image on purpose;
 *  - shows another live wallpaper: the user picked it, whenever that happened, so forget the
 *    binding instead of forcing it back;
 *  - unknown (the lock screen below Android 14): it cannot be checked, so bind again after a
 *    reboot or an app update, when a reset is likely, and leave it alone otherwise.
 */
object RebindPolicy {

    enum class Decision { KEEP, REBIND, FORGET }

    private enum class Screen { MATCHES, RESET, OTHER_LIVE, UNKNOWN }

    fun decide(
        applied: String,
        target: Target,
        home: String?,
        lock: String?,
        lockKnown: Boolean,
        rebooted: Boolean,
        packageUpdated: Boolean
    ): Decision {
        val screens = buildList {
            if (target != Target.LOCK) add(screen(applied, home, known = true))
            if (target != Target.HOME) add(screen(applied, lock, lockKnown))
        }
        val resetLikely = rebooted || packageUpdated
        return when {
            Screen.OTHER_LIVE in screens -> Decision.FORGET
            Screen.RESET in screens -> if (resetLikely) Decision.REBIND else Decision.FORGET
            Screen.UNKNOWN in screens && resetLikely -> Decision.REBIND
            else -> Decision.KEEP
        }
    }

    private fun screen(applied: String, shown: String?, known: Boolean): Screen = when {
        !known -> Screen.UNKNOWN
        shown == applied -> Screen.MATCHES
        shown == null -> Screen.RESET
        else -> Screen.OTHER_LIVE
    }
}

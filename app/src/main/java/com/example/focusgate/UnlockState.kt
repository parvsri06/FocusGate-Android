package com.example.focusgate

import android.content.Context

/**
 * Record of which blocked packages are temporarily unlocked and until when.
 * Persisted to SharedPreferences so an unlock survives the process being killed —
 * otherwise Android reclaiming the app mid-session would re-gate you immediately.
 */
object UnlockState {
    private const val PREFS = "focusgate_unlocks"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isUnlocked(context: Context, packageName: String): Boolean =
        System.currentTimeMillis() < prefs(context).getLong(packageName, 0L)

    /** Epoch millis this unlock runs out, or 0 when the package was never unlocked. */
    fun expiryOf(context: Context, packageName: String): Long =
        prefs(context).getLong(packageName, 0L)

    /** Milliseconds left on the unlock, or 0 once it has run out. */
    fun remainingMillis(context: Context, packageName: String): Long =
        (expiryOf(context, packageName) - System.currentTimeMillis()).coerceAtLeast(0L)

    fun unlock(context: Context, packageName: String, minutes: Int) {
        val expiry = System.currentTimeMillis() + minutes * 60_000L
        prefs(context).edit().putLong(packageName, expiry).apply()
    }
}

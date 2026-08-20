package com.example.focusgate

import android.content.Context

/**
 * User-editable configuration, backed by SharedPreferences so the settings screen,
 * the app picker and the accessibility service always read the same values.
 */
object Prefs {
    private const val PREFS = "focusgate_settings"
    private const val KEY_BLOCKED = "blocked_packages"
    private const val KEY_UNLOCK_MINUTES = "unlock_minutes"
    private const val KEY_BANK_NAME = "bank_name"

    const val DEFAULT_UNLOCK_MINUTES = 10
    const val MIN_UNLOCK_MINUTES = 1
    const val MAX_UNLOCK_MINUTES = 60

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun blockedPackages(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_BLOCKED, emptySet()) ?: emptySet()

    fun setBlockedPackages(context: Context, packages: Set<String>) {
        // Store a copy — SharedPreferences must never be handed a set the caller keeps mutating.
        prefs(context).edit().putStringSet(KEY_BLOCKED, HashSet(packages)).apply()
    }

    fun unlockMinutes(context: Context): Int =
        prefs(context).getInt(KEY_UNLOCK_MINUTES, DEFAULT_UNLOCK_MINUTES)

    fun setUnlockMinutes(context: Context, minutes: Int) {
        val clamped = minutes.coerceIn(MIN_UNLOCK_MINUTES, MAX_UNLOCK_MINUTES)
        prefs(context).edit().putInt(KEY_UNLOCK_MINUTES, clamped).apply()
    }

    /** Display name of the loaded question file, or null when the bundled sample is in use. */
    fun bankName(context: Context): String? = prefs(context).getString(KEY_BANK_NAME, null)

    fun setBankName(context: Context, name: String?) {
        prefs(context).edit().putString(KEY_BANK_NAME, name).apply()
    }
}

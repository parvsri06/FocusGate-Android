package com.example.focusgate

import android.content.Context
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.TimeUnit

/**
 * User-editable configuration, backed by SharedPreferences so the settings screen,
 * the app picker and the accessibility service always read the same values.
 *
 * The two settings that decide how hard the gate is — which apps are gated and how long an
 * unlock lasts — are commitment settings, not preferences. Changing either opens a short
 * editing window; when that window closes they are frozen for three days. A decision made
 * with a clear head is meant to outlast the moment you want to undo it.
 */
object Prefs {
    private const val PREFS = "focusgate_settings"
    private const val KEY_BLOCKED = "blocked_packages"
    private const val KEY_UNLOCK_MINUTES = "unlock_minutes"
    private const val KEY_BANK_NAME = "bank_name"
    private const val KEY_EDIT_UNTIL = "settings_edit_until"
    private const val KEY_LOCKED_UNTIL = "settings_locked_until"

    const val DEFAULT_UNLOCK_MINUTES = 10
    const val MIN_UNLOCK_MINUTES = 1
    const val MAX_UNLOCK_MINUTES = 60

    /** How long the gated apps and unlock duration stay frozen once the editing window shuts. */
    const val LOCK_DAYS = 3
    private val LOCK_MILLIS = TimeUnit.DAYS.toMillis(LOCK_DAYS.toLong())

    /** Grace period after a change in which further edits are still allowed. */
    private val EDIT_WINDOW_MILLIS = TimeUnit.MINUTES.toMillis(10)

    /** Where the commitment settings stand right now. */
    enum class LockState {
        /** Never configured, or a past lock has expired — change anything freely. */
        OPEN,

        /** Inside the editing window that a recent change opened; it closes soon. */
        EDITING,

        /** Frozen. Nothing can change until [lockedUntil]. */
        LOCKED
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun blockedPackages(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_BLOCKED, emptySet()) ?: emptySet()

    /**
     * Saves the gated apps and opens/extends the editing window.
     * Returns false and writes nothing while the settings are locked.
     */
    fun setBlockedPackages(context: Context, packages: Set<String>): Boolean {
        if (lockState(context) == LockState.LOCKED) return false
        // Store a copy — SharedPreferences must never be handed a set the caller keeps mutating.
        prefs(context).edit().putStringSet(KEY_BLOCKED, HashSet(packages)).apply()
        noteChange(context)
        return true
    }

    fun unlockMinutes(context: Context): Int =
        prefs(context).getInt(KEY_UNLOCK_MINUTES, DEFAULT_UNLOCK_MINUTES)

    /**
     * Saves the unlock duration and opens/extends the editing window.
     * Returns false and writes nothing while the settings are locked.
     */
    fun setUnlockMinutes(context: Context, minutes: Int): Boolean {
        if (lockState(context) == LockState.LOCKED) return false
        val clamped = minutes.coerceIn(MIN_UNLOCK_MINUTES, MAX_UNLOCK_MINUTES)
        prefs(context).edit().putInt(KEY_UNLOCK_MINUTES, clamped).apply()
        noteChange(context)
        return true
    }

    fun lockState(context: Context): LockState {
        val now = System.currentTimeMillis()
        val p = prefs(context)
        return when {
            now < p.getLong(KEY_EDIT_UNTIL, 0L) -> LockState.EDITING
            now < p.getLong(KEY_LOCKED_UNTIL, 0L) -> LockState.LOCKED
            else -> LockState.OPEN
        }
    }

    fun settingsEditable(context: Context): Boolean = lockState(context) != LockState.LOCKED

    /** Epoch millis when the freeze lifts; 0 when nothing is committed yet. */
    fun lockedUntil(context: Context): Long = prefs(context).getLong(KEY_LOCKED_UNTIL, 0L)

    /** Milliseconds of editing window left, or 0 when not in one. */
    fun editWindowRemaining(context: Context): Long =
        (prefs(context).getLong(KEY_EDIT_UNTIL, 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    /**
     * Ends the editing window early and freezes the settings for the full three days.
     * The dashboard's "Lock in now" button — for a user who is done and wants the decision
     * to stick immediately.
     */
    fun lockNow(context: Context) {
        prefs(context).edit()
            .putLong(KEY_EDIT_UNTIL, 0L)
            .putLong(KEY_LOCKED_UNTIL, System.currentTimeMillis() + LOCK_MILLIS)
            .apply()
    }

    /** Every change restarts both clocks: keep editing for now, locked for three days after. */
    private fun noteChange(context: Context) {
        val now = System.currentTimeMillis()
        prefs(context).edit()
            .putLong(KEY_EDIT_UNTIL, now + EDIT_WINDOW_MILLIS)
            .putLong(KEY_LOCKED_UNTIL, now + LOCK_MILLIS)
            .apply()
    }

    /** e.g. "Tue, 2 Sep, 4:15 pm" — the moment the settings can be changed again. */
    fun formatUnlockMoment(context: Context): String {
        val until = lockedUntil(context)
        if (until == 0L) return ""
        val date = DateFormat.getDateInstance(DateFormat.MEDIUM)
        val time = DateFormat.getTimeInstance(DateFormat.SHORT)
        return "${date.format(Date(until))}, ${time.format(Date(until))}"
    }

    /** Whole days (rounded up) left on the freeze, for a short "locked for 2 more days" line. */
    fun daysLeftOnLock(context: Context): Int {
        val remaining = lockedUntil(context) - System.currentTimeMillis()
        if (remaining <= 0L) return 0
        return Math.ceil(remaining.toDouble() / TimeUnit.DAYS.toMillis(1)).toInt()
    }

    /** Display name of the loaded question file, or null when the bundled sample is in use. */
    fun bankName(context: Context): String? = prefs(context).getString(KEY_BANK_NAME, null)

    fun setBankName(context: Context, name: String?) {
        prefs(context).edit().putString(KEY_BANK_NAME, name).apply()
    }
}

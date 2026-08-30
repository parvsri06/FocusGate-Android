package com.example.focusgate

import android.content.Context

/**
 * Tracks how many wrong answers have been given at the gate for a package, and enforces the
 * cool-down that follows.
 *
 * Three wrong answers — three different questions — and the gate stops accepting anything
 * for a minute. The counter and the cool-down deadline live in SharedPreferences rather than
 * in the activity, so walking away and coming back cannot reset them: the gate you return to
 * is the gate you left. The prompts already asked are kept too, so a re-opened gate does not
 * repeat a question the user has just burned an attempt on.
 */
object GateAttempts {

    /** Wrong answers allowed before the gate locks out. */
    const val MAX_ATTEMPTS = 3

    /** How long the gate refuses answers after [MAX_ATTEMPTS] wrong ones. */
    const val COOLDOWN_MILLIS = 60_000L

    private const val PREFS = "focusgate_attempts"
    private const val KEY_WRONG = "wrong_"
    private const val KEY_COOLDOWN = "cooldown_"
    private const val KEY_ASKED = "asked_"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Wrong answers recorded so far for [packageName]. */
    fun wrongCount(context: Context, packageName: String): Int =
        prefs(context).getInt(KEY_WRONG + packageName, 0)

    /** Tries left before the cool-down starts. */
    fun triesLeft(context: Context, packageName: String): Int =
        (MAX_ATTEMPTS - wrongCount(context, packageName)).coerceAtLeast(0)

    /** Milliseconds until answers are accepted again, or 0 when the gate is open for answers. */
    fun cooldownRemaining(context: Context, packageName: String): Long {
        val until = prefs(context).getLong(KEY_COOLDOWN + packageName, 0L)
        return (until - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    /** Prompts already shown in this run of attempts, so the next one is a different question. */
    fun askedPrompts(context: Context, packageName: String): Set<String> =
        prefs(context).getStringSet(KEY_ASKED + packageName, emptySet()) ?: emptySet()

    fun rememberAsked(context: Context, packageName: String, prompt: String) {
        val updated = HashSet(askedPrompts(context, packageName))
        updated.add(prompt)
        prefs(context).edit().putStringSet(KEY_ASKED + packageName, updated).apply()
    }

    /**
     * Records a wrong answer. Returns true when that was the last try and the cool-down has
     * just started.
     */
    fun recordWrong(context: Context, packageName: String): Boolean {
        val wrong = wrongCount(context, packageName) + 1
        val editor = prefs(context).edit().putInt(KEY_WRONG + packageName, wrong)
        val lockedOut = wrong >= MAX_ATTEMPTS
        if (lockedOut) {
            editor.putLong(KEY_COOLDOWN + packageName, System.currentTimeMillis() + COOLDOWN_MILLIS)
        }
        editor.apply()
        return lockedOut
    }

    /**
     * Wipes the attempt counter and the asked-question history — after a correct answer, or
     * once a cool-down has run out and the user gets a fresh set of tries.
     */
    fun reset(context: Context, packageName: String) {
        prefs(context).edit()
            .remove(KEY_WRONG + packageName)
            .remove(KEY_COOLDOWN + packageName)
            .remove(KEY_ASKED + packageName)
            .apply()
    }
}

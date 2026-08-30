package com.example.focusgate

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent

class AppBlockerAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())

    /** The package whose window came up most recently — what the user is looking at. */
    private var foregroundPackage: String? = null

    /** A gated app that is currently unlocked and whose expiry we are counting down to. */
    private var watchedPackage: String? = null

    /** Guards against firing the gate repeatedly while the activity is still coming up. */
    private var lastGateLaunch = 0L

    /**
     * Re-checks an unlock that is running out.
     *
     * Window events alone are not enough: when the unlock expires while the user is sitting
     * inside the app, nothing changes on screen, so no event arrives and the app stays open
     * until they happen to switch windows. This tick closes that hole — the gate now appears
     * the moment the time is up, not the next time something is tapped.
     */
    private val expiryWatchdog = object : Runnable {
        override fun run() {
            val pkg = watchedPackage ?: return
            if (UnlockState.isUnlocked(this@AppBlockerAccessibilityService, pkg)) {
                handler.postDelayed(this, nextCheckDelay(pkg))
                return
            }

            watchedPackage = null
            // Only gate if that app is still what's on screen. If the user has moved on, the
            // window event fired when they come back will gate them then — putting the gate
            // over the launcher or another app would just be noise.
            if (foregroundPackage == pkg) {
                Log.d(TAG, "Unlock expired for $pkg while it was open — re-gating")
                showGate(pkg)
            }
        }
    }

    /**
     * The XML meta-data alone is not reliably applied — on some builds the service binds
     * with an empty event mask and never receives a single event. Setting the info here
     * guarantees we are actually subscribed to window changes.
     */
    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.DEFAULT
            notificationTimeout = 100
        }
        Log.d(TAG, "Connected; watching ${Prefs.blockedPackages(this).size} packages")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        foregroundPackage = pkg

        // Never gate ourselves — that would trap the settings screen behind a question.
        if (pkg == packageName) return
        // The blocklist is chosen by the user in MainActivity, not hardcoded here.
        if (pkg !in Prefs.blockedPackages(this)) return

        if (UnlockState.isUnlocked(this, pkg)) {
            startWatching(pkg)
            return
        }

        stopWatching()
        showGate(pkg)
    }

    /** Begins counting down this package's unlock so the gate returns the second it lapses. */
    private fun startWatching(pkg: String) {
        handler.removeCallbacks(expiryWatchdog)
        watchedPackage = pkg
        handler.postDelayed(expiryWatchdog, nextCheckDelay(pkg))
    }

    private fun stopWatching() {
        handler.removeCallbacks(expiryWatchdog)
        watchedPackage = null
    }

    private fun showGate(pkg: String) {
        val now = System.currentTimeMillis()
        if (now - lastGateLaunch < RELAUNCH_GUARD_MS) return
        lastGateLaunch = now

        Log.d(TAG, "Gating $pkg")
        val intent = Intent(this, MathOverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra("target_package", pkg)
        }
        startActivity(intent)
    }

    /**
     * Sleeps most of the way to the expiry rather than polling the whole time, then checks
     * every second over the last stretch so the gate lands on the minute, not after it.
     */
    private fun nextCheckDelay(pkg: String): Long =
        UnlockState.remainingMillis(this, pkg).coerceIn(MIN_CHECK_MS, MAX_CHECK_MS)

    override fun onInterrupt() {
        stopWatching()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        stopWatching()
        return super.onUnbind(intent)
    }

    private companion object {
        const val TAG = "FocusGate"
        const val MIN_CHECK_MS = 1_000L
        const val MAX_CHECK_MS = 30_000L
        const val RELAUNCH_GUARD_MS = 1_500L
    }
}

package com.example.focusgate

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent

class AppBlockerAccessibilityService : AccessibilityService() {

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
        // Never gate ourselves — that would trap the settings screen behind a question.
        if (pkg == packageName) return
        // The blocklist is chosen by the user in MainActivity, not hardcoded here.
        if (pkg !in Prefs.blockedPackages(this)) return
        if (UnlockState.isUnlocked(this, pkg)) return

        Log.d(TAG, "Gating $pkg")
        val intent = Intent(this, MathOverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra("target_package", pkg)
        }
        startActivity(intent)
    }

    override fun onInterrupt() {}

    private companion object {
        const val TAG = "FocusGate"
    }
}

package com.example.focusgate

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context

/**
 * Device-admin receiver. While this admin is active Android refuses to uninstall the app
 * from the launcher or Settings, which is exactly the "a little harder to uninstall"
 * guard the stealth feature relies on. It requests no invasive policies — being an active
 * admin is enough to block a casual uninstall; the user can always remove it from inside
 * the app (or Settings > Security > Device admin apps) when they genuinely need to.
 */
class AdminReceiver : DeviceAdminReceiver() {

    companion object {
        fun component(context: Context) = ComponentName(context, AdminReceiver::class.java)
    }
}

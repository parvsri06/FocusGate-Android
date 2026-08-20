package com.example.focusgate

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Quick Settings tile that reopens FocusGate.
 *
 * The tile lives in the notification-shade Quick Settings, which stays reachable even after
 * the launcher icon is hidden — so it is the way back into the app once "Hide from app
 * drawer" is on. Tapping it brings up the dashboard.
 *
 * Kept deliberately defensive: the tile is forced ACTIVE every time it binds (some OEM
 * shades won't deliver clicks to an INACTIVE tile, which is why a re-added tile could look
 * dead), the launch never depends on the possibly-stale [qsTile] handle, and a locked
 * device is unlocked first so the tap is never silently dropped.
 */
class ReopenTileService : TileService() {

    override fun onTileAdded() {
        super.onTileAdded()
        markActive()
    }

    override fun onStartListening() {
        super.onStartListening()
        markActive()
    }

    private fun markActive() {
        qsTile?.apply {
            label = getString(R.string.tile_label)
            state = Tile.STATE_ACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) {
            // Behind the lock screen a tile can't launch a UI; unlock, then open.
            unlockAndRun { openApp() }
        } else {
            openApp()
        }
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // API 34+ requires a PendingIntent; the Intent overload throws there.
            // A fresh one each tap avoids a stale target surviving a remove/re-add.
            val pending = PendingIntent.getActivity(
                this, 0, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}

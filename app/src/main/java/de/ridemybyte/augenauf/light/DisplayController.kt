// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.light

import android.app.Activity
import android.view.WindowManager
import android.os.Build

/**
 * Display-Licht als Alarm-Quelle (6.2): Fensterhelligkeit + warmweißes Display.
 * Keine WRITE_SETTINGS-Berechtigung nötig.
 */
class DisplayController(activity: Activity) {

    private val window = activity.window

    /** 0.0..1.0 (bei 1.0 volles Weiß). */
    fun setHelligkeit(helligkeit: Float) {
        val params = window.attributes
        params.screenBrightness = helligkeit.coerceIn(0.05f, 1f)
        window.attributes = params
    }

    /** Beim Freigeben: Systemlicht wiederherstellen. */
    fun reset() {
        val params = window.attributes
        params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window.attributes = params
    }

    fun setKeepScreenOn(aktiv: Boolean) {
        val params = window.attributes
        params.flags = if (aktiv) params.flags or android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        else params.flags and android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON.inv()
        window.attributes = params
    }

    fun setShowWhenLockedAndTurnOn(aktiv: Boolean) {
        val params = window.attributes
        if (aktiv) {
            params.flags = params.flags or android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                           android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        } else {
            params.flags = params.flags and android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED.inv() and
                           android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON.inv()
        }
        window.attributes = params
    }
}

// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.audio

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.Build
import de.ridemybyte.augenauf.core.Vibration

/** Vibrierungs-Muster: Schlummern kurz-kurz, Beenden lang. */
class VibrationHelper(private val context: Context) {

    private val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

    fun trigger(vibration: Vibration) {
        vibrator ?: return
        try {
            when (vibration) {
                Vibration.NONE -> vibrator.cancel()
                Vibration.SHORT -> vibrator.vibrate(100)
                Vibration.SHORT_SHORT -> shortShort()
                Vibration.LONG -> longVibrate()
            }
        } catch (e: Exception) { }
    }

    private fun shortShort() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 80, 120, 80), -1))
        } else {
            vibrator?.vibrate(120)
        }
    }

    private fun longVibrate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600), -1))
        } else {
            vibrator?.vibrate(600)
        }
    }
}

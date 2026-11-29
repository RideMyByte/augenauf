// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import de.ridemybyte.augenauf.AlarmActivity
import de.ridemybyte.augenauf.alarm.AlarmScheduler

/**
 * Löst den Alarm aus: startet den Full-Screen-Alarm-Screen und den Foreground-Service.
 * Signale auf den Alarm-Screen/Service.
 */
class AlarmReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "AlarmReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val patternId = intent.getStringExtra(AlarmScheduler.EXTRA_PATTERN_ID) ?: ""
        Log.i(TAG, "Alarm empfangen (Muster: $patternId)")

        // Full-Screen-Alarm-Intent öffnen
        val showIntent = Intent(context, AlarmActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(AlarmScheduler.EXTRA_PATTERN_ID, patternId)
        }
        try {
            context.startActivity(showIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Alarm-Screen konnte nicht geöffnet werden: ${e.message}")
        }

        // Foreground-Service mit korrektem Typ starten
        try {
            val serviceIntent = Intent(context, AlarmService::class.java).apply {
                putExtra(AlarmScheduler.EXTRA_PATTERN_ID, patternId)
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Service konnte nicht gestartet werden: ${e.message}")
        }
    }
}

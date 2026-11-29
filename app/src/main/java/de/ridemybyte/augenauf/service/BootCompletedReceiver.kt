// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import de.ridemybyte.augenauf.alarm.AlarmScheduler
import de.ridemybyte.augenauf.data.AppStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

class BootCompletedReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootCompletedReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        Log.i(TAG, "BootCompleted / PackageReplaced empfangen — Alarm neu planen")
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val store = AppStateStore(context)
                val state = store.get()
                val scheduler = AlarmScheduler(context)
                scheduler.planeNaechstenReiz(state, null, ZonedDateTime.now())
            } catch (e: Exception) {
                Log.e(TAG, "Alarm neu planen fehlgeschlagen: ${e.message}")
            }
        }
    }
}

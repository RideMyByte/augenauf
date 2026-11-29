// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Re-Plant den nächsten Alarm bei Zeit-/Zeitzonen-Änderung. */
class TimeChangedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // M3: nächster Alarm neu planen
    }
}

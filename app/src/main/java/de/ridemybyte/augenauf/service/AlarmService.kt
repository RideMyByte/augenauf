// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.service

import android.app.Service
import android.content.Intent
import android.os.IBinder

/** Foreground-Service während des Klingelns (systemExempted). */
class AlarmService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}

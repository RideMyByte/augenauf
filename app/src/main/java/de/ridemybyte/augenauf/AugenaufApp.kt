// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

/** Application-Klasse: Initialisierung inkl. Notification-Channels. */
class AugenaufApp : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        // Alarm-Channel (IMPORTANCE_HIGH – Full-Screen-Intent + leiser Vibration)
        val alarm = NotificationChannel(
            CHANNEL_ALARM,
            "Augenauf-Alarm",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Alarmtöne und Full-Screen-Intent für den Wecker"
            setBypassDnd(true)
            enableVibration(true)
            enableLights(true)
        }
        // Einschlaf-Erinnerung
        val einschlafen = NotificationChannel(
            CHANNEL_EINSCHLAFEN,
            "Einschlaf-Erinnerung",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Abends Einschlaf-Erinnerung mit Warnungen"
        }
        nm.createNotificationChannel(alarm)
        nm.createNotificationChannel(einschlafen)
    }

    companion object {
        const val CHANNEL_ALARM = "augenauf_alarm"
        const val CHANNEL_EINSCHLAFEN = "augenauf_einschlafen"
    }
}

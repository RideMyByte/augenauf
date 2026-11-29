// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import de.ridemybyte.augenauf.MainActivity
import de.ridemybyte.augenauf.AugenaufApp

/** Zeigt die Einschlaf-Erinnerung am Abend. */
class EinschlafReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "EinschlafReceiver"
        const val ACTION_SCHLUFF = "de.ridemybyte.augenauf.SCHLUFFN_ABENDE"
        const val ACTION_SPAETE = "de.ridemybyte.augenauf.SPAETE_ERINNERN"
    }

    override fun onReceive(context: Context, intent: Intent) {
        Log.i(TAG, "Einschlaf-Erinnerung empfangen")
        val action = intent.action

        if (action == ACTION_SCHLUFF) {
            // Morgen aussetzen — nächsten Alarm stornieren (TODO: AppState speichern)
            cancelAlarm(context)
            return
        }
        if (action == ACTION_SPAETE) {
            // Später erinnern (15 min)
            // Re-schedule via AlarmManager (TODO)
            return
        }

        showNotification(context)
    }

    private fun showNotification(context: Context) {
        val channelId = AugenaufApp.CHANNEL_EINSCHLAFEN
        val openIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pi = PendingIntent.getActivity(
            context, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val schlaffenIntent = Intent(context, EinschlafReceiver::class.java).apply {
            action = ACTION_SCHLUFF
        }
        val schlaffenPi = PendingIntent.getBroadcast(
            context, 1, schlaffenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val spaeteIntent = Intent(context, EinschlafReceiver::class.java).apply {
            action = ACTION_SPAETE
        }
        val spaetePi = PendingIntent.getBroadcast(
            context, 2, spaeteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = Notification.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Zeit fürs Bett")
            .setContentText("Nächste Aufstehzeit: siehe App")
            .setPriority(Notification.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .addAction(0, "Morgen aussetzen", schlaffenPi)
            .addAction(0, "Später erinnern", spaetePi)
            .build()

        try {
            context.getSystemService(NotificationManager::class.java).notify(42, notification)
        } catch (e: Exception) {
            Log.e(TAG, "Benachrichtigung fehlgeschlagen: ${e.message}")
        }
    }

    private fun cancelAlarm(context: Context) {
        try {
            val scheduler = de.ridemybyte.augenauf.alarm.AlarmScheduler(context)
            scheduler.cancelAlarm()
        } catch (e: Exception) {
            Log.e(TAG, "Alarm stornieren fehlgeschlagen: ${e.message}")
        }
    }
}

// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import de.ridemybyte.augenauf.service.EinschlafReceiver
import de.ridemybyte.augenauf.core.Muster
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Plant die Einschlaf-Erinnerung für den Abend.
 * Zeit = nächste Soll-Aufstehzeit - Schlafdauer - Puffer (Bezug: Soll-Zeit oder erster Reiz).
 */
class EinschlafScheduler(private val context: Context) {

    companion object {
        private const val TAG = "EinschlafScheduler"
        private const val REQUEST_CODE = 1337
        const val EXTRA_NOTIFICATION_ID = "notification_id"
    }

    /** Berechnet die Einschlaf-Zeit für einen Muster + den ganzen App-Store. */
    fun berechneBedtime(muster: Muster, schlafdauerMin: Int, pufferMin: Int, anSollBezug: Boolean = true): ZonedDateTime? {
        if (!muster.aktivAm(java.time.LocalDate.now())) return null
        // Nächste Soll-Zeit (falls heute vergangen, morgen)
        val zone = ZoneId.systemDefault()
        val jetzt = ZonedDateTime.now()
        var tag = jetzt.toLocalDate()
        repeat(8) {
            if (muster.aktivAm(tag)) {
                val soll = ZonedDateTime.of(tag, muster.sollLocalTime(), zone)
                val punkt = if (anSollBezug) soll else soll.minusMinutes(muster.vorlaufMin.toLong())
                if (punkt.isAfter(jetzt.plusHours(1))) {
                    // Ein Schlaf-Vorsprung passt nicht — Nur heute am Abend sinnvoll
                    return punkt.minusMinutes(schlafdauerMin.toLong() + pufferMin.toLong())
                }
            }
            tag = tag.plusDays(1)
        }
        return null
    }

    /** Plant die Erinnerung. */
    fun planeEinschlafen(muster: Muster, schlafdauerMin: Int, pufferMin: Int, anSollBezug: Boolean = true): Boolean {
        val bedtime = berechneBedtime(muster, schlafdauerMin, pufferMin, anSollBezug) ?: return false
        if (!bedtime.isAfter(ZonedDateTime.now())) return false

        val intent = Intent(context, EinschlafReceiver::class.java).putExtra(
            EXTRA_NOTIFICATION_ID, 42,
        )
        val pi = PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarm = context.getSystemService(AlarmManager::class.java)
        return try {
            alarm.setExact(AlarmManager.RTC_WAKEUP, bedtime.toInstant().toEpochMilli(), pi)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Keine exakten Alarme: ${e.message}")
            false
        } catch (e: Exception) {
            false
        }
    }

    fun cancel() {
        val intent = Intent(context, EinschlafReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        context.getSystemService(AlarmManager::class.java).cancel(pi)
    }
}

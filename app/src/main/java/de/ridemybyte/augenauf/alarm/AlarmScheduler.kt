// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import de.ridemybyte.augenauf.core.AppState
import de.ridemybyte.augenauf.service.AlarmReceiver
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Verwaltet den einzigen System-Alarm (nächster Weckreiz) für ein Muster.
 * Einzige, aktive Alarm-Quelle nach jedem Klingen.
 */
class AlarmScheduler(private val context: Context) {

    companion object {
        private const val TAG = "AlarmScheduler"
        private const val REQUEST_CODE = 4242
        const val EXTRA_PATTERN_ID = "pattern_id"
        const val EXTRA_SLOT = "slot"
        const val EXTRA_TIME_SECS = "time_secs"
        const val EXTRA_KURVE = "kurve"
    }

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    /** Prüft ob exakte Alarme gewährt werden. */
    fun kannExakteAlarmSetzen(): Boolean = alarmManager.canScheduleExactAlarms()

    /** Öffnet Settings zum Erteilen exakter Alarme. */
    fun requestExactAlarmPermission(context: Context) {
        if (! kannExakteAlarmSetzen()) {
            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                .setData(android.net.Uri.fromParts("package", context.packageName, null)))
        }
    }

    /** Plant den nächsten Reiz für ein Muster + Datum. */
    fun planeNaechstenReiz(state: AppState, patternId: String?, jetzt: ZonedDateTime = ZonedDateTime.now()): Boolean {
        if (state.patterns.isEmpty()) {
            // nichts zu planen
            cancelAlarm()
            return false
        }

        // Wähle Muster mit dem nächsten zutreffenden Reiz (id bevorzugt)
        val muster = state.patterns.firstOrNull { it.id == patternId }
            ?: state.patterns.firstOrNull()
            ?: return false

        var tag = jetzt.toLocalDate()
        while (tag.isBefore(jetzt.toLocalDate().plusDays(8))) {
            val plan = de.ridemybyte.augenauf.core.planeMuster(muster, tag, jetzt.zone) ?: run {
                tag = tag.plusDays(1)
                continue
            }
            val zukunft = plan.filter { it.zeit.isAfter(jetzt) }
            if (zukunft.isNotEmpty()) {
                val ziel = zukunft.first()
                return schedule(ziel, muster.id)
            }
            tag = tag.plusDays(1)
        }
        cancelAlarm()
        return false
    }

    /** Plant einen Probe-Alarm zu einer konkreten Zeit. */
    fun planeProbeAlarm(zeit: ZonedDateTime, patternId: String): Boolean {
        return schedule(de.ridemybyte.augenauf.core.GeplanterReiz(
            sollZeit = zeit,
            zeit = zeit,
            lautstaerke = 1f,
            istSoll = true,
        ), patternId)
    }

    /** Löscht den einzigen Alarm. */
    fun cancelAlarm() {
        val intent = Intent(context, AlarmReceiver::class.java)
        val pendingId = REQUEST_CODE
        val pi = PendingIntent.getBroadcast(
            context, pendingId, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    /** Liefert ein Datumsformat "HH:mm" für Zeit. */
    fun formatTime(zeit: ZonedDateTime): String = zeit.format(DateTimeFormatter.ofPattern("HH:mm"))

    private fun schedule(ziel: de.ridemybyte.augenauf.core.GeplanterReiz, patternId: String): Boolean {
        val triggerAtMillis = ziel.zeit.toInstant().toEpochMilli()
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_PATTERN_ID, patternId)
            putExtra(EXTRA_SLOT, 0)
            putExtra(EXTRA_TIME_SECS, ziel.zeit.second)
        }
        val showIntent = PendingIntent.getActivity(
            context, REQUEST_CODE,
            Intent(context, de.ridemybyte.augenauf.AlarmActivity::class.java)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_PATTERN_ID, patternId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val totalPendingIntent = PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return try {
            val info = android.app.AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
            alarmManager.setAlarmClock(info, totalPendingIntent)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Exaktes Scheduling nicht erlaubt: ${e.message}")
            // Fallback auf weniger exakte Alarme
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, totalPendingIntent)
                true
            } catch (_: SecurityException) {
                false
            }
        }
    }
}

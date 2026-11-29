// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.core

import kotlinx.serialization.Serializable

/** Ereignis einer Weckung (Zeitstempel in epoch millis, um über Serialisierung keine Zeit-Typen mitzunehmen). */
@Serializable
data class WachEreignis(
    val geplantUm: Long,
    val beendenUm: Long,
    val sollZeitAm: Long,
    val snoozeVorSoll: Int,
    val snoozeNachSoll: Int,
    val wachCheckBestanden: Boolean?,
    val pünktlich: Boolean,
)

/** Statistik-Aggregat für einen Zeitraum. */
@Serializable
data class StatistikZeitraum(
    val anzahl: Int,
    val durchschnittSnoozeVorSoll: Double,
    val durchschnittSnoozeNachSoll: Double,
    val durchschnittOffenheitMin: Double,
    val prozentPünktlich: Float,
    val wachCheckBestätigt: Int,
    val wachCheckAusstehend: Int,
    val wachCheckFehlgeschlagen: Int,
)

object Statistik {

    fun aggregiere(ereignisse: List<WachEreignis>): StatistikZeitraum {
        if (ereignisse.isEmpty()) return StatistikZeitraum(0, 0.0, 0.0, 0.0, 0f, 0, 0, 0)
        val durchschnittSnoozeV = ereignisse.map { it.snoozeVorSoll }.average()
        val durchschnittSnoozeN = ereignisse.map { it.snoozeNachSoll }.average()
        val offentlichMin = ereignisse.map {
            (it.beendenUm - it.sollZeitAm) / 60_000.0
        }.average()
        val pünktlich = ereignisse.count { it.pünktlich }
        val wachB = ereignisse.count { it.wachCheckBestanden == true }
        val wachF = ereignisse.count { it.wachCheckBestanden == false }
        val wachUnbestimmt = ereignisse.count { it.wachCheckBestanden == null }
        return StatistikZeitraum(
            anzahl = ereignisse.size,
            durchschnittSnoozeVorSoll = durchschnittSnoozeV,
            durchschnittSnoozeNachSoll = durchschnittSnoozeN,
            durchschnittOffenheitMin = offentlichMin,
            prozentPünktlich = pünktlich * 100f / ereignisse.size,
            wachCheckBestätigt = wachB,
            wachCheckAusstehend = wachUnbestimmt,
            wachCheckFehlgeschlagen = wachF,
        )
    }

    /** "Pünktlich" = innerhalb von 5 min nach der Soll-Zeit beendet (epoch millis). */
    fun istPünktlich(soll: Long, ende: Long, slackMin: Long = 5): Boolean {
        val diffMin = (ende - soll) / 60_000L
        return diffMin in 0..slackMin
    }
}

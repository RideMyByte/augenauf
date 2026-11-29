// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.core

import java.time.LocalDate
import java.time.ZonedDateTime

/** Ein geplanter Weckreiz (absoluter Datum + Zeit). */
data class GeplanterReiz(
    val sollZeit: ZonedDateTime,
    val zeit: ZonedDateTime,
    val lautstaerke: Float,
    val istSoll: Boolean,
)

/**
 * Baut den absoluten Zeitplan für ein Muster an einem Tag.
 * Wenn feiertageUeberspringen=true und der Tag ein NRW-Feiertag ist → null.
 * Wenn wochentage nicht matcht → null.
 */
fun planeMuster(
    muster: Muster,
    tag: LocalDate,
    zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
): List<GeplanterReiz>? {
    if (!muster.aktivAm(tag)) return null
    val sollZoned = ZonedDateTime.of(tag, muster.sollLocalTime(), zone)
    // Stoppe am aktuellen Moment (Vorlauf muss in der Zukunft liegen).
    return muster.reizListe().map { reiz ->
        val zeit = ZonedDateTime.of(tag, reiz.zeit, zone)
        GeplanterReiz(sollZoned, zeit, reiz.lautstärke, reiz.istSoll)
    }.distinctBy { it.zeit }.sortedBy { it.zeit }
}

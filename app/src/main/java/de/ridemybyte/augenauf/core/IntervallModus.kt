// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.core

import kotlinx.serialization.Serializable
import java.time.LocalTime

/** Taktmodus für die Berechnung der Weckreize vor der Soll-Zeit. */
@Serializable
sealed interface IntervallModus {

    /** Fester Abstand, z. B. alle 10 min. */
    @Serializable
    data class Linear(val abstandMin: Int) : IntervallModus

    /** Abstände werden zur Soll-Zeit hin kürzer. */
    @Serializable
    data class Verdichtend(
        val ersterAbstandMin: Int,
        val faktor: Float,
        val minAbstandMin: Int = 3,
    ) : IntervallModus

    /** Nutzer gibt die Zeitpunkte als Liste relativ zur Soll-Zeit ein. */
    @Serializable
    data class Frei(val offsetsMin: List<Int>) : IntervallModus
}

/** Lautstärkekurve für die Reize (0..1, 100 % bei Soll-Zeit). */
@Serializable
sealed interface LautstärkeKurve {
    @Serializable
    data object Linear : LautstärkeKurve
    @Serializable
    data object Exponentiell : LautstärkeKurve
    @Serializable
    data class Stufen(val anzahl: Int) : LautstärkeKurve
}

/** Ein einzelner Weckreiz. */
data class Reiz(
    val sollZeit: LocalTime,
    val sollZeitInMin: Int,
    val zeit: LocalTime,
    val zeitInMin: Int,
    val lautstärke: Float,
    /** 0 = erster Reiz, 1 = Soll-Zeit (100 %) */
    val progress: Float,
    val istSoll: Boolean,
)

/**
 * Berechnet die Liste der Weckreize für ein Muster.
 *
 * Regelwerk:
 * - Vorlauf: erster Reiz = Soll - Vorlauf.
 * - linear: fester Abstand.
 * - verdichtend: Abstände werden zur Soll-Zeit hin kürzer, auf ganze Minuten gerundet,
 *   Duplikate entfernt, letzter Reiz immer exakt zur Soll-Zeit.
 * - frei: Nutzer-offsets (relativer Minuten-Offset zur Soll-Zeit, negativ = vorgängig).
 * - Lautstärke: Kurve zwischen erstem Reiz und Soll, zuletzt 100 %.
 */
fun berechenReize(
    sollZeit: LocalTime,
    vorlaufMin: Int,
    modus: IntervallModus,
    kurve: LautstärkeKurve,
): List<Reiz> {
    require(vorlaufMin >= 0) { "Vorlauf muss >= 0 sein" }
    val sollInMin = sollZeit.hour * 60 + sollZeit.minute
    val firstInMin = sollInMin - vorlaufMin
    val times = when (modus) {
        is IntervallModus.Linear -> linearReize(firstInMin, sollInMin, modus.abstandMin.coerceAtLeast(1))
        is IntervallModus.Verdichtend -> verdichtendReize(firstInMin, sollInMin, modus.ersterAbstandMin, modus.faktor, modus.minAbstandMin)
        is IntervallModus.Frei -> freiReize(firstInMin, sollInMin, modus.offsetsMin)
    }.distinct().sorted()

    // Maximal: Soll ist garantiert der letzte Reiz
    val withSoll = times.toMutableList()
    if (withSoll.lastOrNull() != sollInMin) withSoll.add(sollInMin)

    return withSoll.map { minute ->
        val progress = if (sollInMin == firstInMin) 1f else (minute - firstInMin) / (sollInMin - firstInMin).toFloat()
        val progressClamped = progress.coerceIn(0f, 1f)
        val louder = if (minute == sollInMin) 1f else laufstaerke(progressClamped, kurve)
        Reiz(
            sollZeit = sollZeit,
            sollZeitInMin = sollInMin,
            zeit = LocalTime.of(minute / 60, minute % 60),
            zeitInMin = minute,
            lautstärke = louder,
            progress = progressClamped,
            istSoll = minute == sollInMin,
        )
    }
}

private fun linearReize(firstInMin: Int, sollInMin: Int, abstand: Int): List<Int> {
    val times = mutableListOf(firstInMin)
    var t = firstInMin
    while (t + abstand < sollInMin) {
        t += abstand
        if (t != sollInMin) times.add(t)
    }
    return times
}

private fun verdichtendReize(
    firstInMin: Int,
    sollInMin: Int,
    ersterAbstandMin: Int,
    faktor: Float,
    minAbstandMin: Int,
): List<Int> {
    val times = mutableListOf(firstInMin)
    var gap = ersterAbstandMin.coerceAtLeast(1)
    var t = firstInMin
    while (t + gap < sollInMin) {
        t += gap
        if (t != sollInMin) times.add(t)
        gap = maxOf(minAbstandMin, kotlin.math.round(gap * faktor).toInt())
    }
    // Reize zu nah am Soll verwerfen (damit letzter Abstand >= minAbstand)
    times.removeIf { sollInMin - it < minAbstandMin.coerceAtLeast(1) && sollInMin - it > 0 }
    return times
}

private fun freiReize(firstInMin: Int, sollInMin: Int, offsetsMin: List<Int>): List<Int> {
    return offsetsMin.map { sollInMin + it }.filter { it <= sollInMin && it >= firstInMin }.toMutableList().also {
        if (it.isEmpty()) it.add(firstInMin)
        if (!it.contains(sollInMin)) it.add(sollInMin)
    }.distinct().sorted()
}

/** Lautstärke 0..1 für den Fortschritt (0 = erster Reiz, 1 = Soll). */
fun laufstaerke(progress: Float, kurve: LautstärkeKurve): Float {
    val p = progress.coerceIn(0f, 1f)
    return when (kurve) {
        is LautstärkeKurve.Linear -> p
        is LautstärkeKurve.Exponentiell -> 1f - (1f - p) * (1f - p)
        is LautstärkeKurve.Stufen -> {
            val anzahl = kurve.anzahl.coerceAtLeast(1)
            (kotlin.math.ceil(p * anzahl) / anzahl).coerceIn(0f, 1f)
        }
    }
}

/** Lautstärke für den geplanten Snooze-Reiz (volle Lautstärke). */
fun snoozeLautstaerke(): Float = 1f

/** Hinweise auf den ersten Weckreiz (Soll - Vorlauf). */
fun ersterReizZeit(sollZeit: LocalTime, vorlaufMin: Int): LocalTime =
    LocalTime.of(((sollZeit.hour * 60 + sollZeit.minute - vorlaufMin) / 60), (sollZeit.hour * 60 + sollZeit.minute - vorlaufMin) % 60)

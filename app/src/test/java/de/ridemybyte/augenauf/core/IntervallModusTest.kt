// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class IntervallModusTest {

    @Test
    fun linearReize_abstand10min_vorlauf30min() {
        val reizListe = berechenReize(
            sollZeit = LocalTime.of(8, 0),
            vorlaufMin = 30,
            modus = IntervallModus.Linear(10),
            kurve = LautstärkeKurve.Linear,
        )
        val zeiten = reizListe.map { it.zeit }
        // 07:30, 07:40, 07:50, 08:00
        assertEquals(LocalTime.of(7, 30), zeiten.first())
        assertEquals(LocalTime.of(8, 0), zeiten.last())
        assertTrue("mindestens 4 Reize", zeiten.size >= 4)
        assertTrue("sorted", zeiten.isSortedTime())
        assertTrue("distinct", zeiten.toSet().size == zeiten.size)
    }

    @Test
    fun verdichtendReize_abstand10_faktor0_7_min3() {
        val reizListe = berechenReize(
            sollZeit = LocalTime.of(8, 0),
            vorlaufMin = 30,
            modus = IntervallModus.Verdichtend(10, 0.7f, 3),
            kurve = LautstärkeKurve.Exponentiell,
        )
        val zeiten = reizListe.map { it.zeit }
        assertEquals(LocalTime.of(7, 30), zeiten.first())
        assertEquals(LocalTime.of(8, 0), zeiten.last())
        // Abstände nicht steigend (zu Soll hin kürzer)
        val gaps = zeiten.zipWithNext().map { (a, b) -> java.time.Duration.between(a, b).toMinutes() }
        for (i in 1..gaps.size - 1) {
            assertTrue("gaps should not increase (iteration $i: ${gaps[i - 1]} -> ${gaps[i]})", gaps[i] <= gaps[i - 1] + 1)
        }
        assertTrue("mindestabstand 3 min", gaps.all { it >= 3 })
        assertTrue("last is soll", reizListe.last().istSoll)
        assertEquals(1f, reizListe.last().lautstärke, 0.001f)
    }

    @Test
    fun freiReize_offsets() {
        val reizListe = berechenReize(
            sollZeit = LocalTime.of(8, 0),
            vorlaufMin = 60,
            modus = IntervallModus.Frei(listOf(-30, -20, -15, -10, -7, -4, 0)),
            kurve = LautstärkeKurve.Linear,
        )
        val zeiten = reizListe.map { it.zeit }
        assertEquals(LocalTime.of(7, 30), zeiten.first())
        assertEquals(LocalTime.of(7, 40), zeiten[1]) // -20
        assertEquals(LocalTime.of(7, 45), zeiten[2]) // -15
        assertEquals(LocalTime.of(8, 0), zeiten.last())
    }

    @Test
    fun laufstaerke_kurven() {
        assertEquals(0f, laufstaerke(0f, LautstärkeKurve.Linear), 0.001f)
        assertEquals(1f, laufstaerke(1f, LautstärkeKurve.Linear), 0.001f)
        assertEquals(1f, laufstaerke(1f, LautstärkeKurve.Exponentiell), 0.001f)
        assertTrue("ex0.5 > 0.5", laufstaerke(0.5f, LautstärkeKurve.Exponentiell) > 0.5f)
        val sta = laufstaerke(0.5f, LautstärkeKurve.Stufen(3))
        assertTrue("stufenschema > 0.5", sta > 0.5f && sta <= 1f)
    }

    @Test
    fun null_vorlauf_liefert_reines_solt_reiz_paar() {
        val reizListe = berechenReize(
            sollZeit = LocalTime.of(8, 0),
            vorlaufMin = 0,
            modus = IntervallModus.Frei(listOf(0)),
            kurve = LautstärkeKurve.Linear,
        )
        assertEquals(1, reizListe.size)
        assertEquals(LocalTime.of(8, 0), reizListe.first().zeit)
        assertEquals(1f, reizListe.first().lautstärke, 0.001f)
    }

    @Test
    fun freiReize_filtered_untere_grenze() {
        // vorlaufMin=60 → firstInMin=07:00; Offset -90 → 06:30 < 07:00 → filtered
        val reizListe = berechenReize(
            sollZeit = LocalTime.of(8, 0),
            vorlaufMin = 60,
            modus = IntervallModus.Frei(listOf(-90, -30)),
            kurve = LautstärkeKurve.Linear,
        )
        assertEquals(LocalTime.of(7, 30), reizListe.first().zeit)
    }

    private fun List<LocalTime>.isSortedTime(): Boolean = zipWithNext().all { (a, b) -> a.isBefore(b) }
}

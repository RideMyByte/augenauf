// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MusterTest {

    private fun muster() = Muster(
        id = "test",
        sollZeit = "08:00",
        vorlaufMin = 30,
        wochentage = listOf(1, 2, 3, 4, 5),
        feiertageUeberspringen = true,
    )

    @Test
    fun aktivAm_wochentage() {
        val m = muster()
        // Montag 2026-11-30
        assertTrue("Montag aktiv", m.aktivAm(LocalDate.of(2026, 11, 30)))
        // Samstag 2026-11-28
        assertTrue("Samstag nicht aktiv", !m.aktivAm(LocalDate.of(2026, 11, 28)))
    }

    @Test
    fun aktivAm_feiertag_ueberspringt() {
        val m = muster()
        // 1. Mai 2026 = Feiertag → nicht aktiv
        assertTrue("1. Mai als Feiertag übersprungen", !m.aktivAm(LocalDate.of(2026, 5, 1)))
        // Dienstag 2. Dez. 2026 (vor Weihnachten, kein Feiertag)
        assertTrue(m.aktivAm(LocalDate.of(2026, 12, 2)))
    }

    @Test
    fun feiertage_ueberspringen_aus_ist_aktiv_trotz_feiertag() {
        val m = muster().copy(feiertageUeberspringen = false)
        assertTrue("Feiertag aktiv ohne Überspringen", m.aktivAm(LocalDate.of(2026, 5, 1)))
    }

    @Test
    fun naechsterSoll_liegt_heute_oder_morgen() {
        val m = muster()
        // Donnerstag 2026-11-29 12:00 – 08:00 heute ist bereits vergangen → morgen
        val zone = java.time.ZoneId.of("Europe/Berlin")
        val naechste = m.naechsterSoll(LocalDate.of(2026, 11, 29), zone)
        assertTrue("heute nicht", naechste == null || naechste.toLocalDate().isAfter(LocalDate.of(2026, 11, 29)))
    }

    @Test
    fun reizListe_ist_nicht_leer() {
        val m = muster()
        val reiz = m.reizListe()
        assertTrue("≥ 2 Reize", reiz.size >= 2)
        assertEquals("08:00", reiz.last().zeit.toString())
    }
}

// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatistikTest {

    private fun ereignis(snoozeVor: Int, snoozeNach: Int, pünktlich: Boolean, wach: Boolean?) = WachEreignis(
        geplantUm = 0L,
        beendenUm = 10L * 60_000L,
        sollZeitAm = 5L * 60_000L,
        snoozeVorSoll = snoozeVor,
        snoozeNachSoll = snoozeNach,
        wachCheckBestanden = wach,
        pünktlich = pünktlich,
    )

    @Test
    fun aggregiere_empty() {
        val r = Statistik.aggregiere(emptyList())
        assertEquals(0, r.anzahl)
    }

    @Test
    fun aggregiere_durchschnitte() {
        val ereignisse = listOf(
            ereignis(1, 1, true, true),
            ereignis(3, 2, true, false),
            ereignis(2, 2, false, null),
        )
        val r = Statistik.aggregiere(ereignisse)
        assertEquals(3, r.anzahl)
        assertEquals(2.0, r.durchschnittSnoozeVorSoll, 0.001)
        assertEquals(1.666, r.durchschnittSnoozeNachSoll, 0.001)
        assertEquals(66.7f, r.prozentPünktlich, 1f)
        assertEquals(1, r.wachCheckBestätigt)
        assertEquals(1, r.wachCheckFehlgeschlagen)
        assertEquals(1, r.wachCheckAusstehend)
    }

    @Test
    fun istPünktlich_innerhalb_5_minuten() {
        val soll = 0L
        assertTrue("innerhalb 5 min", Statistik.istPünktlich(soll, 3 * 60_000L))
        assertTrue("genau 5 min", Statistik.istPünktlich(soll, 5 * 60_000L))
        assertTrue(!Statistik.istPünktlich(soll, 6 * 60_000L))
        assertTrue(!Statistik.istPünktlich(soll, -1 * 60_000L)) // vorher
    }
}

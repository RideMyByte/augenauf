// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AlarmPlanTest {

    private val muster = Muster(
        id = "test",
        name = "Arbeitstag",
        sollZeit = "08:00",
        vorlaufMin = 30,
        wochentage = listOf(1, 2, 3, 4, 5),
        feiertageUeberspringen = false,
    )

    @Test
    fun planeMuster_liefert_zeilzahl() {
        val plan = planeMuster(muster, LocalDate.of(2026, 11, 30)) // Montag
        assertTrue(plan != null && plan.isNotEmpty())
        assertTrue(plan!!.last().istSoll)
    }

    @Test
    fun planeMuster_ignoriert_wochentag_fehler() {
        val plan = planeMuster(muster, LocalDate.of(2026, 11, 28)) // Samstag
        assertNull(plan)
    }

    @Test
    fun planeMuster_ignoriert_feiertag() {
        val plan = planeMuster(muster.copy(feiertageUeberspringen = true), LocalDate.of(2026, 5, 1)) // 1. Mai
        assertNull(plan)
    }

    @Test
    fun planeMuster_ist_sortiert() {
        val plan = planeMuster(muster, LocalDate.of(2026, 11, 30))!!
        val times = plan.map { it.zeit }
        assertTrue("sortiert", times.zipWithNext().all { (a, b) -> a < b })
        val soll = plan.last()
        assertEquals("08:00", soll.zeit.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")))
    }
}

// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FeiertageNRWTest {

    @Test
    fun ostern_2026_kommt_auf_den_5_april() {
        // Verifizierter Wert: Ostersonntag 2026 = 5. April
        assertEquals(LocalDate.of(2026, 4, 5), FeiertageNRW.ostersonntag(2026))
    }

    @Test
    fun feiertage_2026_stimmen() {
        val feiertage = FeiertageNRW.feiertage(2026)
        // Verifiziert anhand öffentlicher NRW-Feiertag-Liste 2026
        assertTrue("11 Feiertage", feiertage.size == 11)
        assertTrue(feiertage.contains(LocalDate.of(2026, 1, 1)))
        assertTrue(feiertage.contains(LocalDate.of(2026, 4, 3)))   // Karfreitag
        assertTrue(feiertage.contains(LocalDate.of(2026, 4, 6)))   // Ostermontag
        assertTrue(feiertage.contains(LocalDate.of(2026, 5, 1)))   // Tag der Arbeit
        assertTrue(feiertage.contains(LocalDate.of(2026, 5, 14)))  // Christi Himmelfahrt
        assertTrue(feiertage.contains(LocalDate.of(2026, 5, 25)))  // Pfingstmontag
        assertTrue(feiertage.contains(LocalDate.of(2026, 6, 4)))   // Fronleichnam
        assertTrue(feiertage.contains(LocalDate.of(2026, 10, 3)))  // Tag der Deutschen Einheit
        assertTrue(feiertage.contains(LocalDate.of(2026, 11, 1)))  // Allerheiligen
        assertTrue(feiertage.contains(LocalDate.of(2026, 12, 25))) // 1. Weihnachtstag
        assertTrue(feiertage.contains(LocalDate.of(2026, 12, 26))) // 2. Weihnachtstag
        // Nicht enthalten: Ostersonntag (kein NRW-Feiertag), 31. Oktober (kein Feiertag)
        assertTrue(!feiertage.contains(LocalDate.of(2026, 4, 5)))
        assertTrue(!feiertage.contains(LocalDate.of(2026, 10, 31)))
    }

    @Test
    fun ostermontag_2025_stimmt() {
        // Ostern 2025 = 20. April → Ostermontag 21. April
        assertEquals(LocalDate.of(2025, 4, 21), FeiertageNRW.ostermontag(2025))
    }

    @Test
    fun istFeiertag_funktion() {
        assertTrue(FeiertageNRW.istFeiertag(LocalDate.of(2026, 5, 1)))
        assertTrue(!FeiertageNRW.istFeiertag(LocalDate.of(2026, 5, 2)))
    }
}

// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Gesetzliche Feiertage Nordrhein-Westfalen (11, gemäß § 2 Feiertagsgesetz NRW).
 * Beweglich: Karfreitag, Ostermontag, Christi Himmelfahrt, Pfingstmontag, Fronleichnam.
 * Berechnungen offline (Gauß/Meeus-Ostern).
 */
object FeiertageNRW {

    /** Ostersonntag nach Gauß/Meeus (algorithmically). */
    fun ostersonntag(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(year, month, day)
    }

    /** Karfreitag = -2 Tage vor Ostersonntag. */
    fun karfreitag(year: Int): LocalDate = ostersonntag(year).minusDays(2)

    /** Ostermontag = +1 Tag nach Ostersonntag. */
    fun ostermontag(year: Int): LocalDate = ostersonntag(year).plusDays(1)

    /** Christi Himmelfahrt = +39 Tage. */
    fun christiHimmelfahrt(year: Int): LocalDate = ostersonntag(year).plusDays(39)

    /** Pfingstmontag = +50 Tage. */
    fun pfingstmontag(year: Int): LocalDate = ostersonntag(year).plusDays(50)

    /** Fronleichnam = +60 Tage. */
    fun fronleichnam(year: Int): LocalDate = ostersonntag(year).plusDays(60)

    /** Alle 11 NRW-Feiertage eines Jahres. */
    fun feiertage(year: Int): List<LocalDate> {
        val ostern = ostersonntag(year)
        return listOf(
            LocalDate.of(year, 1, 1),           // Neujahr
            ostern.minusDays(2),                  // Karfreitag
            ostern.plusDays(1),                   // Ostermontag
            LocalDate.of(year, 5, 1),             // Tag der Arbeit
            ostern.plusDays(39),                  // Christi Himmelfahrt
            ostern.plusDays(50),                  // Pfingstmontag
            ostern.plusDays(60),                  // Fronleichnam
            LocalDate.of(year, 10, 3),            // Tag der Deutschen Einheit
            LocalDate.of(year, 11, 1),            // Allerheiligen
            LocalDate.of(year, 12, 25),           // 1. Weihnachtstag
            LocalDate.of(year, 12, 26),           // 2. Weihnachtstag
        ).distinct().sorted()
    }

    fun istFeiertag(date: LocalDate): Boolean = date in feiertage(date.year)

    /** Nächste Feiertag-Liste für das Jahr des angegebenen Datums. */
    fun weitereFeiertageNach(date: LocalDate, count: Int = 5): List<LocalDate> =
        feiertage(date.year).filter { it.isAfter(date) }.take(count)

    fun istAm(date: LocalDate): Boolean = istFeiertag(date)

    fun basisEinstieg(sonntag: LocalDate): LocalDate = ostersonntag(sonntag.year)
}

// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.core

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.DayOfWeek

/** Ein Weck-Muster (Aufstehzeit + Muster). */
@Serializable
data class Muster(
    val id: String = "",
    val name: String = "Arbeitstag",
    /** Soll-Aufstehzeit ("HH:mm", z. B. "08:00"). */
    val sollZeit: String = "08:00",
    /** Vorlauf in Minuten (erster Weckreiz = Soll - Vorlauf). */
    val vorlaufMin: Int = 30,
    val modus: IntervallModus = IntervallModus.Verdichtend(10, 0.7f, 3),
    val lautstaerkeKurve: LautstärkeKurve = LautstärkeKurve.Exponentiell,
    /** ISO-Wochentage 1..7 (1 = Montag). */
    val wochentage: List<Int> = listOf(1, 2, 3, 4, 5),
    /** Feiertage NRW überspringen (offline berechnet). */
    val feiertageUeberspringen: Boolean = false,
    val snoozeNachSollMax: Int = 3,
    val snoozeIntervallMin: Int = 10,
    val wachCheckAktiv: Boolean = true,
    val wachCheckVerzoegerungMin: Int = 5,
    /** "Wichtiger Tag": Beenden nur per NFC. */
    val wichtigTag: Boolean = false,
    /** Display-Licht als Lichtquelle. */
    val displayLichtAktiv: Boolean = true,
    val displayLichtStartMin: Int = -20,
    val displayLichtExponentiell: Boolean = true,
    /** Taschenlampen-LED. */
    val torchAktiv: Boolean = true,
    val torchStartMin: Int = -20,
    /** HA-Lampe. */
    val haAktiv: Boolean = false,
    val haLampenAuswahl: List<String> = emptyList(),
    val haStartMin: Int = -20,
    val haZielBrightness: Int = 80,
    val haRampeSekunden: Int = 30,
    val haFarbtemperaturKelvin: Int? = 2700,
    /** HA-Media-Player als Tonquelle. */
    val mediaPlayerAktiv: Boolean = false,
    val mediaPlayerAuswahl: String? = null,
    /** Radio als Tonquelle. */
    val radioAktiv: Boolean = false,
    val radioFavoriten: List<String> = emptyList(),
    val wichtigTagNfcAktiv: Boolean = true,
) {
    fun sollLocalTime(): LocalTime = LocalTime.parse(sollZeit, DateTimeFormatter.ofPattern("HH:mm"))

    /** Ist das Muster an diesem Tag aktiv? */
    fun aktivAm(date: LocalDate): Boolean {
        if (wochentage.isEmpty()) return true
        val iso = date.dayOfWeek.value // 1..7, ISO
        if (iso !in wochentage) return false
        if (feiertageUeberspringen && FeiertageNRW.istFeiertag(date)) return false
        return true
    }

    /** Nächste gültige Soll-Datum+Zeit beim Muster (null = kein gültiges Datum gefunden). */
    fun naechsterSoll(jetzt: LocalDate, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): java.time.ZonedDateTime? {
        var tag = jetzt
        repeat(8) {
            if (aktivAm(tag)) {
                val sollZ = java.time.ZonedDateTime.of(tag, sollLocalTime(), zone)
                // Nur wenn die Soll-Zeit in der Zukunft liegt (bei heutigem Tag)
                if (tag.isAfter(jetzt) || sollZ.toLocalDateTime().isAfter(java.time.LocalDateTime.now(zone))) {
                    return sollZ
                }
            }
            tag = tag.plusDays(1)
        }
        return null
    }

    /** Berechnet die Liste aller Weckreize (Vorlauf + Soll). */
    fun reizListe(): List<Reiz> {
        val soll = sollLocalTime()
        return berechenReize(soll, vorlaufMin, modus, lautstaerkeKurve)
    }
}

/** App-weite Einstellungen. */
@Serializable
data class AppSettings(
    val spraakAusgabeAktiv: Boolean = true,
    val spraakLautstaerke: Float = 1.0f,
    /** Farbskala für die Dringlichkeitsanzeige. */
    val farbeSkala: Farbskala = Farbskala.GRUEN_GELB_ROT,
    val wichtigTagNfcAktiv: Boolean = true,
    val wachCheckAktiv: Boolean = true,
    val wachCheckVerzoegerungMin: Int = 5,
    /** Einschlaf-Erinnerung (abends). */
    val schlofErinnerungAktiv: Boolean = true,
    val schlofErinnerungSchlafdauerMin: Int = 480, // 8 h
    val schlofErinnerungPufferMin: Int = 20,
    val schlofErinnerungAnSollBezug: Boolean = true,
    /** Home-Assistant-Verbindung. */
    val haUrl: String = "",
    val haTokenGeheim: Boolean = false, // ob ein Token gespeichert ist
    /** HA-Gesundheitschecks-Schwelle (Sekunden Heartbeat). */
    val haTimeoutSekunden: Int = 5,
    /** Registrierte NFC-Tag-UIDs (für wichtige Tage). */
    val nfcTags: List<String> = emptyList(),
)

/** App-Daten vollständig (Export/Import-Baustein). */
@Serializable
data class AppState(
    val patterns: List<Muster> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val statistics: List<WachEreignis> = emptyList(),
    val version: Int = 1,
)

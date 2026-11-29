// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmMachineTest {

    @Test
    fun vollständiger_flow_vorlauf_bis_erledigt() {
        val machine = AlarmMachine()
        assertEquals(AlarmPhase.GEPLANT, machine.state.phase)
        // Vorlauf erster Reiz
        machine.advance(AlarmEvent.REIZ_VORLAUF)
        assertEquals(AlarmPhase.VORLAUF_KLINGELT, machine.state.phase)
        // Schlummer
        machine.advance(AlarmEvent.SCHLUMMERN)
        assertEquals(AlarmPhase.VORLAUF_SCHLUMMERT, machine.state.phase)
        // Vorlauf geht weiter – weiterer Reiz
        machine.advance(AlarmEvent.REIZ_VORLAUF)
        assertEquals(AlarmPhase.VORLAUF_KLINGELT, machine.state.phase)
        // Soll-Zeit kommt
        machine.advance(AlarmEvent.REIZ_SOLL)
        assertEquals(AlarmPhase.SOLL_KLINGELT, machine.state.phase)
        // Schlummern nach Soll
        machine.advance(AlarmEvent.SCHLUMMERN)
        assertEquals(AlarmPhase.SNOOZE_NACH_SOLL, machine.state.phase)
        assertEquals(1, machine.state.snoozeCountNachSoll)
        // Schlummer-Timer abgelaufen → erneut klingeln
        machine.advance(AlarmEvent.SNOOZE_ENDE_ABGElaufen)
        assertEquals(AlarmPhase.SOLL_KLINGELT, machine.state.phase)
        // Beenden
        machine.advance(AlarmEvent.BEENDEN_ALLES)
        assertEquals(AlarmPhase.BEENDET, machine.state.phase)
        // Wach-Check
        machine.advance(AlarmEvent.WACH_CHECK_STARTET)
        assertEquals(AlarmPhase.WACH_CHECK, machine.state.phase)
        machine.advance(AlarmEvent.WACH_BESTAETIGT)
        assertEquals(AlarmPhase.ERLEDIGT, machine.state.phase)
    }

    @Test
    fun vorlauf_beenden_soll_bleibt_aktiv() {
        val machine = AlarmMachine()
        machine.advance(AlarmEvent.REIZ_VORLAUF)
        assertEquals(AlarmPhase.VORLAUF_KLINGELT, machine.state.phase)
        machine.advance(AlarmEvent.BEENDEN_VORLAUF)
        assertEquals(AlarmPhase.VORLAUF_BEENDET_WARTET_SOLL, machine.state.phase)
        // Vorlauf-Reiz weiter ausgelassen → Soll-Zeit kommt
        machine.advance(AlarmEvent.REIZ_SOLL)
        assertEquals(AlarmPhase.SOLL_KLINGELT, machine.state.phase)
    }

    @Test
    fun vorlauf_alles_beenden_erreicht_beendet() {
        val machine = AlarmMachine()
        machine.advance(AlarmEvent.REIZ_VORLAUF)
        machine.advance(AlarmEvent.BEENDEN_ALLES)
        assertEquals(AlarmPhase.BEENDET, machine.state.phase)
    }

    @Test
    fun keine_snooze_nach_max_erlaubt() {
        val machine = AlarmMachine(AlarmMachineState(AlarmPhase.SOLL_KLINGELT, snoozeCountNachSoll = 3, maxSnoozeNachSoll = 3))
        val outcome = machine.advance(AlarmEvent.SCHLUMMERN)
        assertTrue("sollte Abbruch liefern", outcome is MachineOutcome.Err)
    }

    @Test
    fun wach_check_timeout_klaget_wieder_an() {
        val machine = AlarmMachine(AlarmMachineState(AlarmPhase.WACH_CHECK))
        machine.advance(AlarmEvent.WACH_TIMEOUT)
        assertEquals(AlarmPhase.SOLL_KLINGELT, machine.state.phase)
    }

    @Test
    fun snooze_ergebnis_ist_sound_off() {
        val machine = AlarmMachine(AlarmMachineState(AlarmPhase.SOLL_KLINGELT))
        val outcome = machine.advance(AlarmEvent.SCHLUMMERN)
        assertTrue(outcome is MachineOutcome.Ok)
        assertEquals(false, (outcome as MachineOutcome.Ok).soundOn)
        assertEquals(Vibration.SHORT_SHORT, outcome.vibrate)
    }
}

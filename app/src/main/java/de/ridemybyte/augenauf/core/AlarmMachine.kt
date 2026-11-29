// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.core

/**
 * Zustandsautomat einer Weckung – reine Kotlin-Klasse, ohne Android-Abhängigkeiten.
 *
 * GEPLANT → VORLAUF_KLINGELT → VORLAUF_SCHLUMMERT → … → SOLL_KLINGELT
 * → (SNOOZE_NACH_SOLL)* → BEENDET → WACH_CHECK → ERLEDIGT
 */
enum class AlarmPhase {
    GEPLANT,
    VORLAUF_KLINGELT,
    VORLAUF_SCHLUMMERT,
    VORLAUF_BEENDET_WARTET_SOLL,
    SOLL_KLINGELT,
    SNOOZE_NACH_SOLL,
    BEENDET,
    WACH_CHECK,
    ERLEDIGT,
}

/** Events, die die Maschine antreiben. */
enum class AlarmEvent {
    /** Vorlauf-Reiz erreicht (Vorlauf klingelt / schläft / wartet). */
    REIZ_VORLAUF,
    /** Soll-Zeit erreicht. */
    REIZ_SOLL,
    /** Schlummer-Geste. */
    SCHLUMMERN,
    /** Vorlauf-Ende bestätigt (Soll bleibt aktiv). */
    BEENDEN_VORLAUF,
    /** Vollständig beenden (Vorlauf und Soll). */
    BEENDEN_ALLES,
    /** Nach-Soll Schlummer-Timer abgelaufen. */
    SNOOZE_ENDE_ABGElaufen,
    /** Wach-Check-Phase erreicht (nach BEENDET). */
    WACH_CHECK_STARTET,
    /** Wach-Check bestätigt (langes Drücken). */
    WACH_BESTAETIGT,
    /** Wach-Check ohne Antwort binnen 60 s. */
    WACH_TIMEOUT,
}

data class AlarmMachineState(
    val phase: AlarmPhase,
    val snoozeCountNachSoll: Int = 0,
    val maxSnoozeNachSoll: Int = 3,
) {
    /** Schlummer-Möglichkeiten nach Soll-Zeit (rohe Zählung). */
    fun nochSnoozeMoeglich(): Boolean = snoozeCountNachSoll < maxSnoozeNachSoll
}

sealed interface MachineOutcome {
    data class Ok(
        val state: AlarmMachineState,
        val soundOn: Boolean,
        val vibrate: Vibration,
        val tts: String?,
    ) : MachineOutcome

    data class Nop(val state: AlarmMachineState, val tts: String? = null) : MachineOutcome

    data class Err(val state: AlarmMachineState, val reason: String, val tts: String? = null) : MachineOutcome
}

enum class Vibration { NONE, SHORT, LONG, SHORT_SHORT }

class AlarmMachine(initial: AlarmMachineState = AlarmMachineState(AlarmPhase.GEPLANT)) {
    var state: AlarmMachineState = initial
        private set

    fun advance(event: AlarmEvent): MachineOutcome {
        val outcome = transition(state, event)
        state = when (outcome) {
            is MachineOutcome.Ok -> outcome.state
            is MachineOutcome.Nop -> outcome.state
            is MachineOutcome.Err -> outcome.state
        }
        return outcome
    }

    fun transition(current: AlarmMachineState, event: AlarmEvent): MachineOutcome {
        return when (event) {
            AlarmEvent.REIZ_VORLAUF -> onReizVorlauf(current)
            AlarmEvent.REIZ_SOLL -> onReizSoll(current)
            AlarmEvent.SCHLUMMERN -> onSchlummern(current)
            AlarmEvent.BEENDEN_VORLAUF -> onBeendenVorlauf(current)
            AlarmEvent.BEENDEN_ALLES -> onBeendenAlles(current)
            AlarmEvent.SNOOZE_ENDE_ABGElaufen -> onSnoozeEndeAbgelaufen(current)
            AlarmEvent.WACH_CHECK_STARTET -> onWachCheckStartet(current)
            AlarmEvent.WACH_BESTAETIGT -> onWachBestaetigt(current)
            AlarmEvent.WACH_TIMEOUT -> onWachTimeout(current)
        }
    }

    private fun onReizVorlauf(s: AlarmMachineState): MachineOutcome {
        if (s.phase == AlarmPhase.ERLEDIGT || s.phase == AlarmPhase.BEENDET) {
            return MachineOutcome.Nop(s, "Weckung ist bereits beendet.")
        }
        // Ignorieren, wenn im Wach-Check/ERLEDIGT
        if (s.phase == AlarmPhase.WACH_CHECK) return MachineOutcome.Nop(s, "Wach-Check aktiv.")
        return when (s.phase) {
            AlarmPhase.GEPLANT, AlarmPhase.VORLAUF_SCHLUMMERT -> MachineOutcome.Ok(
                s.copy(phase = AlarmPhase.VORLAUF_KLINGELT),
                soundOn = true,
                vibrate = Vibration.SHORT,
                tts = "Wecker klingelt.",
            )
            AlarmPhase.VORLAUF_KLINGELT -> MachineOutcome.Nop(s)
            AlarmPhase.VORLAUF_BEENDET_WARTET_SOLL -> MachineOutcome.Nop(s)
            else -> MachineOutcome.Nop(s)
        }
    }

    private fun onReizSoll(s: AlarmMachineState): MachineOutcome {
        if (s.phase == AlarmPhase.ERLEDIGT || s.phase == AlarmPhase.BEENDET) {
            return MachineOutcome.Nop(s, "Weckung ist bereits beendet.")
        }
        if (s.phase == AlarmPhase.WACH_CHECK) return MachineOutcome.Nop(s, "Wach-Check aktiv.")
        return when (s.phase) {
            AlarmPhase.GEPLANT, AlarmPhase.VORLAUF_KLINGELT, AlarmPhase.VORLAUF_SCHLUMMERT,
            AlarmPhase.VORLAUF_BEENDET_WARTET_SOLL -> MachineOutcome.Ok(
                s.copy(phase = AlarmPhase.SOLL_KLINGELT),
                soundOn = true,
                vibrate = Vibration.LONG,
                tts = "JETZT AUFSTEHEN",
            )
            AlarmPhase.SOLL_KLINGELT -> MachineOutcome.Nop(s)
            AlarmPhase.SNOOZE_NACH_SOLL -> MachineOutcome.Nop(s)
            else -> MachineOutcome.Nop(s)
        }
    }

    private fun onSchlummern(s: AlarmMachineState): MachineOutcome {
        return when (s.phase) {
            AlarmPhase.VORLAUF_KLINGELT, AlarmPhase.VORLAUF_SCHLUMMERT -> MachineOutcome.Ok(
                s.copy(phase = AlarmPhase.VORLAUF_SCHLUMMERT),
                soundOn = false,
                vibrate = Vibration.SHORT_SHORT,
                tts = "Geschlummert.",
            )
            AlarmPhase.SOLL_KLINGELT -> {
                if (s.nochSnoozeMoeglich()) {
                    MachineOutcome.Ok(
                        s.copy(phase = AlarmPhase.SNOOZE_NACH_SOLL, snoozeCountNachSoll = s.snoozeCountNachSoll + 1),
                        soundOn = false,
                        vibrate = Vibration.SHORT_SHORT,
                        tts = "Geschlummert.",
                    )
                } else {
                    MachineOutcome.Err(s, "Keine Schlummer-Möglichkeiten mehr.", "Keine Schlummer-Möglichkeiten mehr.")
                }
            }
            AlarmPhase.SNOOZE_NACH_SOLL -> MachineOutcome.Nop(s, "Bereits im Schlummer-Intervall.")
            else -> MachineOutcome.Nop(s, "Jetzt nicht schlummern.")
        }
    }

    private fun onBeendenVorlauf(s: AlarmMachineState): MachineOutcome {
        return when (s.phase) {
            AlarmPhase.VORLAUF_KLINGELT, AlarmPhase.VORLAUF_SCHLUMMERT -> MachineOutcome.Ok(
                s.copy(phase = AlarmPhase.VORLAUF_BEENDET_WARTET_SOLL),
                soundOn = false,
                vibrate = Vibration.SHORT_SHORT,
                tts = "Vorlauf beendet. Soll-Zeit bleibt aktiv.",
            )
            AlarmPhase.VORLAUF_BEENDET_WARTET_SOLL -> MachineOutcome.Nop(s, "Vorlauf bereits beendet.")
            else -> MachineOutcome.Err(s, "Jetzt nicht beenden.", "Jetzt nicht beenden.")
        }
    }

    private fun onBeendenAlles(s: AlarmMachineState): MachineOutcome {
        return when (s.phase) {
            AlarmPhase.GEPLANT, AlarmPhase.VORLAUF_KLINGELT, AlarmPhase.VORLAUF_SCHLUMMERT,
            AlarmPhase.VORLAUF_BEENDET_WARTET_SOLL, AlarmPhase.SOLL_KLINGELT,
            AlarmPhase.SNOOZE_NACH_SOLL -> MachineOutcome.Ok(
                s.copy(phase = AlarmPhase.BEENDET),
                soundOn = false,
                vibrate = Vibration.LONG,
                tts = "Wecker vollständig beendet.",
            )
            else -> MachineOutcome.Err(s, "Jetzt nicht beenden.", "Jetzt nicht beenden.")
        }
    }

    private fun onSnoozeEndeAbgelaufen(s: AlarmMachineState): MachineOutcome {
        return when (s.phase) {
            AlarmPhase.SNOOZE_NACH_SOLL -> MachineOutcome.Ok(
                s.copy(phase = AlarmPhase.SOLL_KLINGELT),
                soundOn = true,
                vibrate = Vibration.LONG,
                tts = "Schlummer-Intervall abgelaufen. Wecker klingelt wieder.",
            )
            else -> MachineOutcome.Nop(s)
        }
    }

    private fun onWachCheckStartet(s: AlarmMachineState): MachineOutcome {
        return when (s.phase) {
            AlarmPhase.BEENDET -> MachineOutcome.Ok(
                s.copy(phase = AlarmPhase.WACH_CHECK),
                soundOn = false,
                vibrate = Vibration.NONE,
                tts = "Bist du wach?",
            )
            else -> MachineOutcome.Nop(s)
        }
    }

    private fun onWachBestaetigt(s: AlarmMachineState): MachineOutcome {
        return when (s.phase) {
            AlarmPhase.WACH_CHECK -> MachineOutcome.Ok(
                s.copy(phase = AlarmPhase.ERLEDIGT),
                soundOn = false,
                vibrate = Vibration.SHORT,
                tts = "Erledigt.",
            )
            else -> MachineOutcome.Nop(s, "Keine Wach-Check aktiv.")
        }
    }

    private fun onWachTimeout(s: AlarmMachineState): MachineOutcome {
        return when (s.phase) {
            AlarmPhase.WACH_CHECK -> MachineOutcome.Ok(
                s.copy(phase = AlarmPhase.SOLL_KLINGELT),
                soundOn = true,
                vibrate = Vibration.LONG,
                tts = "Wach-Check nicht bestätigt. Wecker klingelt wieder.",
            )
            else -> MachineOutcome.Nop(s)
        }
    }
}

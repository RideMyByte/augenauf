// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.alarm

import android.content.Context
import android.util.Log
import de.ridemybyte.augenauf.core.AlarmEvent
import de.ridemybyte.augenauf.core.AlarmMachine
import de.ridemybyte.augenauf.core.MachineOutcome
import de.ridemybyte.augenauf.core.Muster
import de.ridemybyte.augenauf.core.Vibration
import de.ridemybyte.augenauf.data.CryptoStore
import de.ridemybyte.augenauf.homeassistant.HaClient
import de.ridemybyte.augenauf.radio.RadioBrowserClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime

/**
 * Koordiniert den Alarm: Zustandsautomat, Tonquelle (mit Fallback), Vibration, TTS, Licht.
 * WICHTIG: Keine Ausnahmen hier dürfen den Alarm töten – jedes Modul passiert ein try/catch + Fallback.
 */
class AlarmController(
    internal val context: Context,
    private val pattern: Muster,
    private val soundEngine: de.ridemybyte.augenauf.audio.SoundEngine,
    private val ttsHelper: de.ridemybyte.augenauf.audio.TtsHelper,
    private val vibrationHelper: de.ridemybyte.augenauf.audio.VibrationHelper,
    val torchController: de.ridemybyte.augenauf.light.TorchController,
    private val settings: de.ridemybyte.augenauf.core.AppSettings,
) {

    companion object {
        private const val TAG = "AlarmController"
    }

    var snoozeVorSollCount = 0
        private set
    var snoozeNachSollCount = 0
        private set

    var onAlarmEnded: ((snoozeVorSoll: Int, snoozeNachSoll: Int, beendenUm: Long, sollZeitAm: Long) -> Unit)? = null

    val machine = AlarmMachine(
        de.ridemybyte.augenauf.core.AlarmMachineState(
            de.ridemybyte.augenauf.core.AlarmPhase.GEPLANT,
            maxSnoozeNachSoll = pattern.snoozeNachSollMax,
        )
    )

    val reize: List<de.ridemybyte.augenauf.core.GeplanterReiz> =
        de.ridemybyte.augenauf.core.planeMuster(pattern, ZonedDateTime.now().toLocalDate()) ?: emptyList()

    var currentReizIndex: Int = 0
        private set

    /** Nach vorlauf startet Ton schrittweise lauter (Volume-Kurve). */
    fun spieleSound() {
        val reiz = aktuelReiz() ?: return
        val volume = reiz.lautstaerke
        when {
            pattern.radioAktiv -> {
                // Lokale Melodie als Fallback/Starter
                try { soundEngine.playMelodie(volume) } catch (_: Exception) {}
                // Radio asynchron starten + Fallback nach 10 s
                CoroutineScope(Dispatchers.Main).launch {
                    try {
                        val favorites = pattern.radioFavoriten
                        val query = favorites.firstOrNull() ?: "WDR 5"
                        val station = withContext(Dispatchers.IO) {
                            RadioBrowserClient().searchStations(query, "DE", 5).firstOrNull()
                        }
                        if (station != null) {
                            soundEngine.playStreamWithFallback(
                                station.urlResolved,
                                volume,
                                { soundEngine.playMelodie(volume) },
                            )
                        }
                    } catch (_: Exception) {}
                }
            }
            pattern.mediaPlayerAktiv -> {
                spieleHaMediaPlayer(volume)
            }
            else -> {
                try {
                    soundEngine.playMelodie(volume)
                } catch (_: Exception) {
                    try { soundEngine.playMelodie(1f) } catch (_: Exception) {}
                }
            }
        }
    }

    /** HA-Media-Player als reine Tonquelle mit Fallback. */
    private fun spieleHaMediaPlayer(volume: Float) {
        // Sofortige lokale Melodie als Fallback/Starter
        try { soundEngine.playMelodie(volume) } catch (_: Exception) {}
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val token = CryptoStore(context).decryptToken()
                val haUrl = settings.haUrl.ifBlank { return@launch }
                val playerEntity = pattern.mediaPlayerAuswahl ?: return@launch
                val detail = withContext(Dispatchers.IO) {
                    RadioBrowserClient().searchStations(pattern.radioFavoriten.firstOrNull() ?: "WDR 5", "DE", 5).firstOrNull()
                }
                // HA-Player starten (nur wenn eine Audio-Quelle gefunden wurde)
                if (detail != null) {
                    val client = HaClient(haUrl, token ?: "", settings.haTimeoutSekunden)
                    val ok = client.spieleMediaPlayer(playerEntity, detail.urlResolved)
                    // Volumen setzen
                    if (ok) client.setzeVolume(playerEntity, volume)
                    // Sicherheitsnetz: falls HA nicht spielt (Timeout), lokale Melodie läuft weiter
                }
            } catch (_: Exception) {}
        }
    }

    fun stoppSound() {
        try { soundEngine.stop() } catch (_: Exception) { }
    }

    private fun aktuelReiz(): de.ridemybyte.augenauf.core.GeplanterReiz? {
        return reize.firstOrNull { it.zeit.isAfter(ZonedDateTime.now().withNano(0)) }
            ?: reize.lastOrNull()
    }

    /** Trigger: ein Reiz (Vorlauf oder Soll) wird ausgelöst. */
    fun handleReiz(istSoll: Boolean): AlarmPhaseChange {
        val machine = this.machine
        val outcome = when (val phase = machine.state.phase) {
            de.ridemybyte.augenauf.core.AlarmPhase.GEPLANT,
            de.ridemybyte.augenauf.core.AlarmPhase.VORLAUF_SCHLUMMERT ->
                if (istSoll) machine.advance(AlarmEvent.REIZ_SOLL)
                else machine.advance(AlarmEvent.REIZ_VORLAUF)
            else -> machine.advance(if (istSoll) AlarmEvent.REIZ_SOLL else AlarmEvent.REIZ_VORLAUF)
        }
        return when (outcome) {
            is MachineOutcome.Ok -> {
                if (outcome.soundOn) spieleSound()
                outcome.vibrate.let { runCatching { vibrationHelper.trigger(it) } }
                outcome.tts?.let { ttsHelper.speak(it) }
                AlarmPhaseChange(machine.state, outcome.soundOn, spieleSoundErgebnis())
            }
            is MachineOutcome.Nop -> AlarmPhaseChange(machine.state, soundOn = machine.state.phase == de.ridemybyte.augenauf.core.AlarmPhase.VORLAUF_KLINGELT ||
                machine.state.phase == de.ridemybyte.augenauf.core.AlarmPhase.SOLL_KLINGELT, soundPlayed = false)
            is MachineOutcome.Err -> AlarmPhaseChange(machine.state, soundOn = false, soundPlayed = false)
        }
    }

    private fun spieleSoundErgebnis(): Boolean = true

    /** Trigger: Vorlauf-Ende bestätigt – Soll bleibt aktiv. */
    fun vorlaufEndeBestaetigt(alles: Boolean = false) {
        val outcome = if (alles) machine.advance(AlarmEvent.BEENDEN_ALLES) else machine.advance(AlarmEvent.BEENDEN_VORLAUF)
        if (outcome is MachineOutcome.Ok) {
            stoppSound()
            try { vibrationHelper.trigger((outcome as? MachineOutcome.Ok)?.vibrate ?: Vibration.LONG) } catch (_: Exception) { }
            (outcome as? MachineOutcome.Ok)?.tts?.let { ttsHelper.speak(it) }
        }
    }

    /** Trigger: Schlummern (nach Soll oder vor Soll). */
    fun schlummern() {
        val outcome = machine.advance(AlarmEvent.SCHLUMMERN)
        if (outcome is MachineOutcome.Ok) {
            val phase = machine.state.phase
            if (phase == de.ridemybyte.augenauf.core.AlarmPhase.VORLAUF_SCHLUMMERT) snoozeVorSollCount++
            else if (phase == de.ridemybyte.augenauf.core.AlarmPhase.SNOOZE_NACH_SOLL) snoozeNachSollCount++
            stoppSound()
            try { vibrationHelper.trigger(outcome.vibrate) } catch (_: Exception) {}
            outcome.tts?.let { ttsHelper.speak(it) }
        } else if (outcome is MachineOutcome.Err) {
            try { vibrationHelper.trigger(Vibration.SHORT) } catch (_: Exception) {}
            outcome.tts?.let { ttsHelper.speak(it) }
        }
    }

    /** Trigger: Schlummer-Timer abgelaufen – klingen wieder. */
    fun snoozeTimerAbgelaufen() {
        val outcome = machine.advance(AlarmEvent.SNOOZE_ENDE_ABGElaufen)
        if (outcome is MachineOutcome.Ok) {
            spieleSound()
            try { vibrationHelper.trigger(outcome.vibrate) } catch (_: Exception) {}
            outcome.tts?.let { ttsHelper.speak(it) }
        }
    }

    /** Trigger: Vollständig beenden (mit Bestätigung). */
    fun beenden(alles: Boolean) {
        val outcome = machine.advance(AlarmEvent.BEENDEN_ALLES)
        stoppSound()
        try { vibrationHelper.trigger(Vibration.LONG) } catch (_: Exception) {}
        (outcome as? MachineOutcome.Ok)?.tts?.let { ttsHelper.speak(it) }
        try { torchController.turnOffTorch() } catch (_: Exception) {}
        // Statistiken melden
        try {
            val nowMs = System.currentTimeMillis()
            val soll = ZonedDateTime.now().with(java.time.LocalTime.of(
                pattern.sollLocalTime().hour,
                pattern.sollLocalTime().minute,
            )).toInstant().toEpochMilli()
            onAlarmEnded?.invoke(snoozeVorSollCount, snoozeNachSollCount, nowMs, soll)
        } catch (_: Exception) {}

        // HA: Lampen aus + Media Player pausieren (optional, nie den Alarm stoppen)
        CoroutineScope(Dispatchers.Main).launch {
            try {
                if (pattern.haAktiv && pattern.haLampenAuswahl.isNotEmpty()) {
                    val token = CryptoStore(context).decryptToken() ?: return@launch
                    val haUrl = settings.haUrl.ifBlank { return@launch }
                    val client = HaClient(haUrl, token, settings.haTimeoutSekunden)
                    for (entityId in pattern.haLampenAuswahl) {
                        try { client.schalteLichtOut(entityId, false) } catch (_: Exception) {}
                    }
                }
                if (pattern.mediaPlayerAktiv && !pattern.mediaPlayerAuswahl.isNullOrBlank()) {
                    val token = CryptoStore(context).decryptToken() ?: return@launch
                    val haUrl = settings.haUrl.ifBlank { return@launch }
                    val client = HaClient(haUrl, token, settings.haTimeoutSekunden)
                    try { client.pausiereMediaPlayer(pattern.mediaPlayerAuswahl ?: return@launch) } catch (_: Exception) {}
                }
            } catch (_: Exception) {}
        }
    }

    /** Trigger: Wach-Check startet. */
    fun wachCheckStartet() {
        val outcome = machine.advance(AlarmEvent.WACH_CHECK_STARTET)
        if (outcome is MachineOutcome.Ok) {
            outcome.tts?.let { ttsHelper.speak(it) }
        }
    }

    fun wachCheckBestaetigt() {
        val outcome = machine.advance(AlarmEvent.WACH_BESTAETIGT)
        if (outcome is MachineOutcome.Ok) {
            outcome.tts?.let { ttsHelper.speak(it) }
            try { vibrationHelper.trigger(outcome.vibrate) } catch (_: Exception) {}
        }
    }

    fun wachCheckTimeout() {
        val outcome = machine.advance(AlarmEvent.WACH_TIMEOUT)
        if (outcome is MachineOutcome.Ok) {
            spieleSound()
            try { vibrationHelper.trigger(outcome.vibrate) } catch (_: Exception) {}
            outcome.tts?.let { ttsHelper.speak(it) }
        }
    }

    /** Sprache direkt ausgeben (z. B. NFC-Notausstieg-Warnung). */
    fun sprech(text: String) {
        try { ttsHelper.speak(text) } catch (_: Exception) {}
    }

    data class AlarmPhaseChange(val machine: de.ridemybyte.augenauf.core.AlarmMachineState, val soundOn: Boolean, val soundPlayed: Boolean)
}

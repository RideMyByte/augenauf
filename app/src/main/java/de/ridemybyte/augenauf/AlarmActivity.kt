// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import de.ridemybyte.augenauf.alarm.AlarmController
import de.ridemybyte.augenauf.alarm.AlarmScheduler
import de.ridemybyte.augenauf.audio.SoundEngine
import de.ridemybyte.augenauf.audio.TtsHelper
import de.ridemybyte.augenauf.audio.VibrationHelper
import de.ridemybyte.augenauf.core.AppSettings
import de.ridemybyte.augenauf.core.Muster
import de.ridemybyte.augenauf.data.AppStateStore
import de.ridemybyte.augenauf.data.CryptoStore
import de.ridemybyte.augenauf.homeassistant.HaClient
import de.ridemybyte.augenauf.light.DisplayController
import de.ridemybyte.augenauf.light.TorchController
import de.ridemybyte.augenauf.nfc.NfcHelper
import de.ridemybyte.augenauf.ui.AlarmScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/** Full-Screen-Alarm-Screen (das wichtigste Feature). */
class AlarmActivity : ComponentActivity() {

    private lateinit var store: AppStateStore
    private lateinit var ctrl: AlarmController
    private lateinit var display: DisplayController
    private lateinit var torch: TorchController
    private lateinit var nfc: NfcHelper
    private lateinit var tts: TtsHelper

    private var muster: Muster? = null
    private var settings: AppSettings? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        store = AppStateStore(this)
        display = DisplayController(this)
        torch = TorchController(this)
        nfc = NfcHelper(this)

        CoroutineScope(Dispatchers.Main).launch {
            val appState = store.get()
            val patternId = intent?.getStringExtra(AlarmScheduler.EXTRA_PATTERN_ID)
            muster = appState.patterns.find { it.id == patternId }
            settings = appState.settings

            display.setKeepScreenOn(true)
            display.setShowWhenLockedAndTurnOn(true)

            val m = muster
            val s = settings
            if (m != null && s != null) {
                val engine = SoundEngine(this@AlarmActivity)
                val vibrateHelper = VibrationHelper(this@AlarmActivity)
                tts = TtsHelper(this@AlarmActivity, s)
                tts.onCreate()

                ctrl = AlarmController(
                    this@AlarmActivity, m, engine, tts, vibrateHelper, torch, s,
                )

                ctrl.onAlarmEnded = { snoozeV, snoozeN, beendenUm, sollZeitAm ->
                    CoroutineScope(Dispatchers.Main).launch {
                        try {
                            val state = store.get()
                            val event = de.ridemybyte.augenauf.core.WachEreignis(
                                geplantUm = sollZeitAm - 30L * 60_000L,
                                beendenUm = beendenUm,
                                sollZeitAm = sollZeitAm,
                                snoozeVorSoll = snoozeV,
                                snoozeNachSoll = snoozeN,
                                wachCheckBestanden = null,
                                pünktlich = de.ridemybyte.augenauf.core.Statistik.istPünktlich(sollZeitAm, beendenUm),
                            )
                            store.set(state.copy(statistics = state.statistics + event))
                        } catch (_: Exception) {}
                    }
                }

                if (m.displayLichtAktiv) display.setHelligkeit(0.4f)

                // Licht-Ticker (jede Sekunde): Display + Taschenlampe rampieren
                startLichterTicker(m, s)

                val nfcAktiv = m.wichtigTag && s.wichtigTagNfcAktiv && nfc.istUnterstuetzt()
                if (nfcAktiv) {
                    nfc.enableReaderMode(this@AlarmActivity) { tag ->
                        onTagDiscovered(tag)
                    }
                }

                setContent {
                    AlarmScreen(
                        controller = ctrl,
                        pattern = m,
                        settings = s,
                        nfcAktiv = nfcAktiv,
                        onFinish = { finish() },
                    )
                }

                ctrl.spieleSound()
            } else {
                setContent {
                    AlarmScreen(
                        controller = null,
                        pattern = null,
                        settings = null,
                        nfcAktiv = false,
                    )
                }
            }
        }
    }

    /** Licht-Ticker: Display-Rampe + Taschenlampe (langsame Stärkeeinstellung). */
    private var lastHaStepMs = 0L

    private fun startLichterTicker(m: Muster, s: AppSettings) {
        CoroutineScope(Dispatchers.Main).launch {
            while (true) {
                delay(1000)
                try {
                    updateLicht(m)
                } catch (_: Exception) {}
                try {
                    maybeHaStep(m, s)
                } catch (_: Exception) {}
            }
        }
    }

    /** HA-Lampen schrittweise rampen (alle 30 s, kurze Transition). */
    private suspend fun maybeHaStep(m: Muster, s: AppSettings) {
        if (!m.haAktiv || m.haLampenAuswahl.isEmpty()) return
        if (System.currentTimeMillis() - lastHaStepMs < 30_000L) return
        lastHaStepMs = System.currentTimeMillis()

        val now = java.time.ZonedDateTime.now()
        val soll = m.sollLocalTime()
        val startMin = (soll.hour * 60 + soll.minute - m.haStartMin).coerceAtLeast(0)
        val start = java.time.LocalTime.of(startMin / 60, startMin % 60)
        val startDt = java.time.LocalDateTime.of(now.toLocalDate(), start)
        val endeDt = java.time.LocalDateTime.of(now.toLocalDate(), soll)
        val gesamm = java.time.Duration.between(startDt, endeDt).toMinutes().toFloat().coerceAtLeast(1f)
        val vergangen = java.time.Duration.between(startDt, now.toLocalDateTime()).toMinutes().toFloat()
        val progress = (vergangen / gesamm).coerceIn(0f, 1f)

        val target = (m.haZielBrightness * progress).toInt().coerceAtLeast(1)

        try {
            val token = CryptoStore(this).decryptToken() ?: return
            val haUrl = s.haUrl.ifBlank { return }
            val client = HaClient(haUrl, token, s.haTimeoutSekunden)
            if (client.istErreichbar()) {
                for (entityId in m.haLampenAuswahl) {
                    client.setzeLichtStep(entityId, target, m.haRampeSekunden, m.haFarbtemperaturKelvin)
                }
            }
        } catch (e: Exception) {
            // HA Fehler dürfen den Wecker nie stoppen
        }
    }

    private fun updateLicht(m: Muster) {
        val now = java.time.ZonedDateTime.now()
        val soll = m.sollLocalTime()
        val startMin = (soll.hour * 60 + soll.minute - m.vorlaufMin).coerceAtLeast(0)
        val start = java.time.LocalTime.of(startMin / 60, startMin % 60)
        val startDt = java.time.LocalDateTime.of(now.toLocalDate(), start)
        val sollDt = java.time.LocalDateTime.of(now.toLocalDate(), soll)
        val gesamm = java.time.Duration.between(startDt, sollDt).toMinutes().toFloat().coerceAtLeast(1f)
        val jetzt = now.toLocalDateTime()
        val vergangen = java.time.Duration.between(startDt, jetzt).toMinutes().toFloat()
        val progress = (vergangen / gesamm).coerceIn(0f, 1f)

        if (m.displayLichtAktiv) {
            display.setHelligkeit(de.ridemybyte.augenauf.core.blendschutzHelligkeit(progress))
        }

        if (m.torchAktiv) {
            val level = (1 + (progress * 4).toInt()).coerceIn(1, 5)
            // Nur aktivieren wenn es machbar ist
            if (torch.istMehrstufigUnterstuetzt()) {
                torch.turnOnTorchWithStrength(level)
            } else {
                torch.turnOnTorchWithStrength(1)
            }
        }
    }

    private suspend fun onScreenBeendet(m: Muster, s: AppSettings) {
        // HA-Lampen beim Beenden ausschalten / auf Wert X setzen (optional)
        if (!m.haAktiv || m.haLampenAuswahl.isEmpty()) return
        try {
            val token = CryptoStore(this).decryptToken() ?: return
            val haUrl = s.haUrl.ifBlank { return }
            val client = HaClient(haUrl, token, s.haTimeoutSekunden)
            for (entityId in m.haLampenAuswahl) {
                client.schalteLichtOut(entityId, false)
            }
        } catch (_: Exception) {}
    }

    private fun onTagDiscovered(tag: String) {
        val m = muster ?: return
        if (m.wichtigTag) {
            // Wichtig-Tag: nur NFC beenden — nur wenn Tag registriert ist
            val registriert = settings?.nfcTags?.contains(tag) == true
            if (registriert) {
                ctrl.beenden(alles = true)
                finish()
                try { CoroutineScope(Dispatchers.Main).launch { onScreenBeendet(m, settings!!) } } catch (_: Exception) {}
            } else {
                // Nicht registriert — nichts tun (TTS falls möglich)
                try { ctrl.sprech("Tag nicht registriert") } catch (_: Exception) {}
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        nfc.disableReaderMode(this)
        tts.release()
        try { ctrl.stoppSound(); ctrl.torchController.turnOffTorch() } catch (_: Exception) {}
        display.reset()
        try { torch.turnOffTorch() } catch (_: Exception) {}
    }
}

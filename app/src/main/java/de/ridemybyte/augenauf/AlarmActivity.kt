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
import de.ridemybyte.augenauf.light.DisplayController
import de.ridemybyte.augenauf.light.TorchController
import de.ridemybyte.augenauf.nfc.NfcHelper
import de.ridemybyte.augenauf.ui.AlarmScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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

                if (m.displayLichtAktiv) display.setHelligkeit(0.4f)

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

    private fun onTagDiscovered(tag: String) {
        val m = muster ?: return
        if (m.wichtigTag) {
            // Wichtig-Tag: nur NFC beenden
            ctrl.beenden(alles = true)
            finish()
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
    }
}

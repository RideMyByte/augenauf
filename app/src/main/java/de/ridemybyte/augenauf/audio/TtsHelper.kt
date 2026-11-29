// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import de.ridemybyte.augenauf.core.AppSettings
import java.util.Locale

/** Sprachausgabe nach jeder Aktion (Schlummern, Beenden), abschaltbar. */
class TtsHelper(private val context: Context, private val settings: AppSettings) {

    private var tts: TextToSpeech? = null
    private var fertig = false

    fun onCreate() {
        if (!settings.spraakAusgabeAktiv) return
        try {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val result = tts?.setLanguage(Locale.GERMAN)
                    fertig = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
                }
            }
        } catch (e: Exception) { }
    }

    fun setVolume(lautstaerke: Float) {
        try { tts?.setSpeechRate(1.0f); /* tts volume uses system setting */ } catch (e: Exception) { }
    }

    fun speak(text: String) {
        if (!settings.spraakAusgabeAktiv) return
        if (! fertig) return
        try {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "augenauf_tts")
        } catch (e: Exception) { }
    }

    fun release() {
        try { tts?.stop(); tts?.shutdown() } catch (e: Exception) { }
        tts = null
        fertig = false
    }
}

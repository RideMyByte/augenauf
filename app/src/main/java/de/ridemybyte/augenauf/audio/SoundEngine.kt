// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.AudioAttributes as Media3AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import de.ridemybyte.augenauf.R

/**
 * Lokaler Ton: Radio als externe Quelle oder eingebaute Melodie/Piepton als Fallback.
 * Drückt immer den gleichen Audio-Stream-Kühlschrank: Alarm-Lautstärkekanal (USAGE_ALARM).
 */
class SoundEngine(private val context: Context) {

    companion object {
        private const val TAG = "SoundEngine"
    }

    private var exoPlayer: ExoPlayer? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Lokale Melodie abspielen (Fallback: garantiert immer laut). */
    fun playMelodie(lautstärke: Float) {
        try {
            // Eigene ExoPlayer-Instanz (falls Radio-Player gerade läuft, wird dieser hier gestoppt)
            exoPlayer?.release()
            exoPlayer = buildExoPlayer()
            val audioAttributes = Media3AudioAttributes.Builder()
                .setUsage(C.USAGE_ALARM)
                .setContentType(C.CONTENT_TYPE_SONIFICATION)
                .build()
            exoPlayer!!.setAudioAttributes(audioAttributes, true)
            exoPlayer!!.volume = lautstärke.coerceIn(0f, 1f)
            exoPlayer!!.playWhenReady = true
            val uri = android.net.Uri.parse("android.resource://${context.packageName}/${R.raw.melodie}")
            exoPlayer!!.setMediaItem(androidx.media3.common.MediaItem.fromUri(uri))
            exoPlayer!!.prepare()
            exoPlayer!!.playWhenReady = true
        } catch (e: Exception) {
            Log.e(TAG, "Melodie-Start fehlgeschlagen: ${e.message}")
        }
    }

    /** Piep-Signal abspielen (schnellerer Fallback). */
    fun playPiep(lautstärke: Float) {
        try {
            exoPlayer?.release()
            exoPlayer = buildExoPlayer()
            val audioAttributes = Media3AudioAttributes.Builder()
                .setUsage(C.USAGE_ALARM)
                .setContentType(C.CONTENT_TYPE_SONIFICATION)
                .build()
            exoPlayer!!.setAudioAttributes(audioAttributes, true)
            exoPlayer!!.volume = lautstärke.coerceIn(0f, 1f)
            val uri = android.net.Uri.parse("android.resource://${context.packageName}/${R.raw.beitdown}")
            exoPlayer!!.setMediaItem(androidx.media3.common.MediaItem.fromUri(uri))
            exoPlayer!!.prepare()
            exoPlayer!!.playWhenReady = true
        } catch (e: Exception) {
            Log.e(TAG, "Piep-Start fehlgeschlagen: ${e.message}")
        }
    }

    /** Externes Signal abspielen (z. B. Radio-Stream) – Fehler werden nach unten propagiert. */
    fun playStream(url: String, lautstärke: Float) {
        try {
            exoPlayer?.release()
            exoPlayer = buildExoPlayer()
            val audioAttributes = Media3AudioAttributes.Builder()
                .setUsage(C.USAGE_ALARM)
                .setContentType(C.CONTENT_TYPE_MUSIC)
                .build()
            exoPlayer!!.setAudioAttributes(audioAttributes, true)
            exoPlayer!!.volume = lautstärke.coerceIn(0f, 1f)
            exoPlayer!!.setMediaItem(androidx.media3.common.MediaItem.fromUri(url))
            exoPlayer!!.prepare()
            exoPlayer!!.playWhenReady = true
        } catch (e: Exception) {
            Log.e(TAG, "Stream-Start fehlgeschlagen: ${e.message}")
        }
    }

    /** Externes Signal mit Timeout-Fallback (Stream liefert nicht innerhalb 10 s Ton → lokale Melodie). */
    fun playStreamWithFallback(url: String, lautstärke: Float, fallback: () -> Unit, timeoutMs: Long = 10_000L) {
        playStream(url, lautstärke)
        mainHandler.postDelayed({
            val player = exoPlayer
            val aktiv = player != null && player.isPlaying && player.playbackState != androidx.media3.common.Player.STATE_IDLE
            if (!aktiv) {
                Log.w(TAG, "Radio-Stream liefert keinen Ton – lokaler Fallback")
                fallback()
            }
        }, timeoutMs)
    }

    /** Volumen in 0..1. */
    fun setVolume(lautstärke: Float) {
        try { exoPlayer?.volume = lautstärke.coerceIn(0f, 1f) } catch (e: Exception) { }
    }

    /** Ton leiser werden lassen (Fade). */
    fun fadeIn(target: Float, dauerMs: Int) {
        try {
            exoPlayer?.let { player ->
                player.volume = 0f
                var current = 0f
                val steps = 20
                val stepMs = (dauerMs / steps).toLong()
                val step = target / steps
                var i = 0
                fun fadeStep() {
                    if (i < steps) {
                        i++
                        current = step * i
                        player.volume = current.coerceIn(0f, 1f)
                        mainHandler.postDelayed({ fadeStep() }, stepMs)
                    }
                }
                fadeStep()
            }
        } catch (e: Exception) { }
    }

    /** Ton stoppen und freigeben. */
    fun stop() {
        try {
            exoPlayer?.let {
                it.stop()
                it.release()
            }
        } catch (e: Exception) { }
        exoPlayer = null
    }

    private fun buildExoPlayer(): ExoPlayer {
        return ExoPlayer.Builder(context).build()
    }

}

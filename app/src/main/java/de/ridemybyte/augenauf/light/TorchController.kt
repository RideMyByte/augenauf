// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.light

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.util.Log

/**
 * Taschenlampen-LED mit Laufzeit-Prüfung der mehrstufigen Helligkeit (6.3).
 * Ab Android 13 (API 33): mehrstufig via CameraManager.turnOnTorchWithStrengthLevel().
 */
class TorchController(private val context: Context) {

    companion object {
        private const val TAG = "TorchController"
    }

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private fun getBackCameraId(): String? {
        val manager = cameraManager ?: return null
        return try {
            manager.cameraIdList.firstOrNull() ?: cameraManager?.cameraIdList?.lastOrNull()
        } catch (e: Exception) {
            null
        }
    }

    /** Prüft Laufzeit-Unterstützung für mehrstufige LED-Stärke. */
    fun istMehrstufigUnterstuetzt(cameraId: String = getBackCameraId() ?: ""): Boolean {
        val manager = cameraManager ?: return false
        if (cameraId.isEmpty()) return false
        return try {
            val chars = manager.getCameraCharacteristics(cameraId)
            (chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1) > 1
        } catch (e: Exception) {
            false
        }
    }

    /** Aktuell gewählte Stärke-Level 1..MAXOM. */
    fun turnOnTorchWithStrength(level: Int): Boolean {
        val manager = cameraManager ?: return false
        val cameraId = getBackCameraId() ?: return false
        return try {
            if (istMehrstufigUnterstuetzt(cameraId)) {
                manager.turnOnTorchWithStrengthLevel(cameraId, level.coerceAtLeast(1))
                true
            } else {
                manager.setTorchMode(cameraId, true)
                true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Torch konnte nicht eingeschaltet werden: ${e.message}")
            false
        }
    }

    fun turnOffTorch() {
        val manager = cameraManager ?: return
        val cameraId = getBackCameraId() ?: return
        try {
            manager.setTorchMode(cameraId, false)
        } catch (e: Exception) { }
    }

    fun isTorchOn(): Boolean {
        val manager = cameraManager ?: return false
        val cameraId = getBackCameraId() ?: return false
        return try {
            val chars = manager.getCameraCharacteristics(cameraId)
            // Kein direkter "isOn"-Call: Fingernagel-Test
            manager.getTorchStrengthLevel(cameraId) != null
        } catch (e: Exception) {
            false
        }
    }
}

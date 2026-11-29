// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.nfc

import android.app.Activity
import android.content.Context
import android.nfc.NfcAdapter
import android.nfc.Tag

/** NFC-Reader für wichtige Tage: registrierte Tags erkennen. */
class NfcHelper(private val context: Context) {

    private val adapter = NfcAdapter.getDefaultAdapter(context)

    fun istUnterstuetzt(): Boolean = adapter != null && adapter?.isEnabled == true

    /** Aktiviert Reader-Mode auf der Vordergrund-Activity. */
    fun enableReaderMode(activity: Activity, onTagDiscovered: (String) -> Unit): Boolean {
        if (adapter == null || !adapter.isEnabled) return false
        try {
            adapter.enableReaderMode(
                activity,
                object : NfcAdapter.ReaderCallback {
                    override fun onTagDiscovered(tag: Tag?) {
                        val uid = tag?.id?.let { bytesToHex(it) } ?: ""
                        if (uid.isNotBlank()) onTagDiscovered(uid)
                    }
                },
                NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS,
                null,
            )
            return true
        } catch (e: Exception) {
            android.util.Log.e("NfcHelper", "Reader-Mode konnte nicht gestartet werden: ${e.message}")
            return false
        }
    }

    fun disableReaderMode(activity: Activity) {
        try { adapter?.disableReaderMode(activity) } catch (_: Exception) { }
    }

    private fun bytesToHex(bytes: ByteArray): String = bytes.joinToString("") { "%02X".format(it) }
}

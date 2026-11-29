// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import de.ridemybyte.augenauf.nfc.NfcHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Aktivität zum Registrieren eines NFC-Tags — scannt und liefert UID zurück. */
class NfcRegistrationActivity : ComponentActivity() {

    private var nfcHelper: NfcHelper? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nfcHelper = NfcHelper(this)
        if (!nfcHelper!!.istUnterstuetzt()) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        // Ergebnis sofort nach Tag-Discovery senden
        nfcHelper!!.enableReaderMode(this) { uid ->
            setResult(RESULT_OK, Intent().putExtra(EXTRA_UID, uid))
            finish()
        }
        // 30 s-Timeout
        CoroutineScope(Dispatchers.Main).launch {
            delay(30_000)
            nfcHelper?.disableReaderMode(this@NfcRegistrationActivity)
            setResult(RESULT_CANCELED)
            finish()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        nfcHelper?.disableReaderMode(this)
    }

    companion object {
        const val EXTRA_UID = "nfc_uid"
        const val REQUEST_CODE = 42
    }
}

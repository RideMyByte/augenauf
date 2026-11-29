// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import de.ridemybyte.augenauf.data.AppStateStore
import de.ridemybyte.augenauf.ui.HomeScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var store: AppStateStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = AppStateStore(this)
        setContent {
            HomeScreen(store = store)
        }

        // Einschlaf-Erinnerung planen
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appState = store.get()
                val s = appState.settings
                if (s.schlofErinnerungAktiv) {
                    val muster = appState.patterns.firstOrNull() ?: return@launch
                    val scheduler = de.ridemybyte.augenauf.alarm.EinschlafScheduler(this@MainActivity)
                    scheduler.planeEinschlafen(muster, s.schlofErinnerungSchlafdauerMin, s.schlofErinnerungPufferMin, s.schlofErinnerungAnSollBezug)
                }
            } catch (e: Exception) {
                android.util.Log.w("MainActivity", "Einschlaf-Erinnerung nicht planbar: ${e.message}")
            }
        }
    }
}

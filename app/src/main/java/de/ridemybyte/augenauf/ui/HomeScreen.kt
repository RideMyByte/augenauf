// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ridemybyte.augenauf.alarm.AlarmScheduler
import de.ridemybyte.augenauf.core.Muster
import de.ridemybyte.augenauf.data.AppStateStore
import de.ridemybyte.augenauf.ui.editor.MusterEditorScreen
import de.ridemybyte.augenauf.ui.setup.AmpelScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import android.content.Intent

private enum class View { Home, Setup, Editor, Statistik, HA, NFC, Einstellungen }

@Composable
fun HomeScreen(store: AppStateStore) {
    val scope = rememberCoroutineScope()
    val state by store.stateFlow.collectAsStateWithLifecycle(initialValue = de.ridemybyte.augenauf.core.AppState())
    var view by remember { mutableStateOf(View.Home) }
    var editiertMuster by remember { mutableStateOf<Muster?>(null) }

    fun onEditMuster(m: Muster) {
        editiertMuster = m
        view = View.Editor
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        when (view) {
            View.Home -> HomeContent(
                state = state,
                store = store,
                onLeiste = {
                    onEditMuster(Muster(id = "", name = "Neues Muster", sollZeit = "08:00", vorlaufMin = 30, wochentage = listOf(1, 2, 3, 4, 5), feiertageUeberspringen = false))
                },
                onSetup = { view = View.Setup },
                onEditMuster = ::onEditMuster,
                onSpeichern = { m ->
                    scope.launch {
                        if (m.id.isBlank()) store.addPattern(m)
                        else store.updatePattern(m.id) { m }
                    }
                    view = View.Home
                },
                onAbbrechenEdit = {
                    editiertMuster = null
                    view = View.Home
                },
                onStatistik = { view = View.Statistik },
                onHA = { view = View.HA },
                onNFC = { view = View.NFC },
                onEinstellungen = { view = View.Einstellungen },
                onÜber = { view = View.Home },
            )
            View.Setup -> AmpelScreen(onBack = { view = View.Home })
            View.Statistik -> de.ridemybyte.augenauf.ui.statistik.StatistikScreen(
                store = store,
                onBack = { view = View.Home },
            )
            View.HA -> de.ridemybyte.augenauf.ui.ha.HASettingsScreen(
                store = store,
                onBack = { view = View.Home },
            )
            View.NFC -> de.ridemybyte.augenauf.ui.nfc.NfcTagsScreen(
                store = store,
                onBack = { view = View.Home },
            )
            View.Einstellungen -> de.ridemybyte.augenauf.ui.settings.EinstellungenScreen(
                store = store,
                onBack = { view = View.Home },
            )
            View.Editor -> editiertMuster?.let { muster ->
                MusterEditorScreen(
                    muster = muster,
                    aufSpeichern = { m ->
                        scope.launch {
                            if (m.id.isBlank()) store.addPattern(m)
                            else store.updatePattern(muster.id) { m }
                        }
                        editiertMuster = null
                        view = View.Home
                    },
                    aufAbbrechen = {
                        editiertMuster = null
                        view = View.Home
                    },
                )
            }
        }
    }
}

@Composable
private fun HomeContent(
    state: de.ridemybyte.augenauf.core.AppState,
    store: AppStateStore,
    onLeiste: () -> Unit,
    onSetup: () -> Unit,
    onEditMuster: (Muster) -> Unit,
    onSpeichern: (Muster) -> Unit,
    onAbbrechenEdit: () -> Unit,
    onStatistik: () -> Unit,
    onHA: () -> Unit,
    onNFC: () -> Unit,
    onEinstellungen: () -> Unit,
    onÜber: () -> Unit,
) {
    var probeNachricht by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // SAF: JSON-Import-Dateiauswahl
    val openDocument = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
        { uri ->
            uri?.let {
                scope.launch {
                    try {
                        val json = context.contentResolver.openInputStream(uri)?.readBytes()?.decodeToString() ?: ""
                        val ok = store.importJson(json)
                        probeNachricht = if (ok) "Import erfolgreich" else "Import fehlgeschlagen"
                    } catch (e: Exception) {
                        probeNachricht = "Import nicht möglich: ${e.message}"
                    }
                }
            }
        },
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(androidx.compose.foundation.rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Augenauf",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )

        // Nächste Aufstehzeit
        val next = state.patterns
            .filter { it.aktivAm(java.time.LocalDate.now()) }
            .sortedBy { it.sollLocalTime() }
            .firstOrNull()
        NextWakeCard(next, state.patterns.isEmpty())

        // Muster-Liste
        state.patterns.forEach { m -> PatternCard(m) { onEditMuster(m) } }

        // Aktionen
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onLeiste,
                modifier = Modifier.weight(1f).height(64.dp),
            ) {
                Text("Muster anlegen", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val now = ZonedDateTime.now()
                        val ziel = now.plusMinutes(1)
                        val scheduler = AlarmScheduler(context)
                        val ok = scheduler.planeProbeAlarm(ziel, "probe")
                        probeNachricht = if (ok) {
                            "Probealarm geplant für ${ziel.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))}"
                        } else {
                            "Probealarm konnte nicht geplant werden (exakte Alarme prüfen)"
                        }
                    }
                },
                modifier = Modifier.weight(1f).height(64.dp),
            ) {
                Text("Probealarm", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onSetup,
                modifier = Modifier.weight(1f).height(64.dp),
            ) {
                Text("Einrichten", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }

        probeNachricht?.let { Text(text = it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onStatistik,
                modifier = Modifier.weight(1f).height(48.dp),
            ) { Text("Statistik", fontSize = 16.sp) }
            OutlinedButton(
                onClick = onHA,
                modifier = Modifier.weight(1f).height(48.dp),
            ) { Text("HA", fontSize = 16.sp) }
            OutlinedButton(
                onClick = onNFC,
                modifier = Modifier.weight(1f).height(48.dp),
            ) { Text("NFC", fontSize = 16.sp) }
            OutlinedButton(
                onClick = onEinstellungen,
                modifier = Modifier.weight(1f).height(48.dp),
            ) { Text("⚙", fontSize = 16.sp) }
        }

        // Export/Import
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        try {
                            val json = store.exportJson()
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_TEXT, json)
                                putExtra(Intent.EXTRA_SUBJECT, "Augenauf-Export")
                            }
                            context.startActivity(Intent.createChooser(share, "Export teilen"))
                        } catch (e: Exception) {}
                    }
                },
                modifier = Modifier.weight(1f).height(44.dp),
            ) { Text("Export", fontSize = 16.sp) }
            OutlinedButton(
                onClick = {
                    openDocument.launch(arrayOf("application/json", "text/plain"))
                },
                modifier = Modifier.weight(1f).height(44.dp),
            ) { Text("Import", fontSize = 16.sp) }
        }

        Text(
            text = "AGPL-3.0-or-later: Quelle unter https://github.com/RideMyByte/augenauf",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NextWakeCard(nachsteMuster: Muster?, leere: Boolean) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Nächste Aufstehzeit",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            if (nachsteMuster == null) {
                Text(
                    text = "– –:– –",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Noch kein Muster angelegt",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = nachsteMuster.sollZeit,
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = nachsteMuster.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun PatternCard(m: Muster, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = m.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = m.sollZeit,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

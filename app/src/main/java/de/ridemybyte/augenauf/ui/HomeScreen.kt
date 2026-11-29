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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.ridemybyte.augenauf.R
import de.ridemybyte.augenauf.alarm.AlarmScheduler
import de.ridemybyte.augenauf.core.Muster
import de.ridemybyte.augenauf.data.AppStateStore
import de.ridemybyte.augenauf.ui.setup.AmpelScreen
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

@androidx.compose.runtime.Composable
fun HomeScreen(store: AppStateStore) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val state by store.stateFlow.collectAsStateWithLifecycle(initialValue = de.ridemybyte.augenauf.core.AppState())
    var view by remember { mutableStateOf<View>(View.Home) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        when (view) {
            View.Home -> HomeContent(state, store, scope) { view = View.Setup }
            View.Setup -> AmpelScreen(onBack = { view = View.Home })
        }
    }
}

private enum class View { Home, Setup }

@androidx.compose.runtime.Composable
private fun HomeContent(
    state: de.ridemybyte.augenauf.core.AppState,
    store: AppStateStore,
    scope: CoroutineScope,
    onSetup: () -> Unit,
) {
    var probeNachricht by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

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
        state.patterns.forEach { m -> PatternCard(m) }

        // Aktionen
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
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

        Text(
            text = "AGPL-3.0-or-later: Quelle unter https://github.com/RideMyByte/augenauf",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@androidx.compose.runtime.Composable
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

@androidx.compose.runtime.Composable
private fun PatternCard(m: Muster) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clickable { /* Editor (M4) */ },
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

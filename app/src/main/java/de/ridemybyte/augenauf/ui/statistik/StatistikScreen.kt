// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.ui.statistik

import android.content.Intent
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ridemybyte.augenauf.core.Statistik
import de.ridemybyte.augenauf.core.WachEreignis
import de.ridemybyte.augenauf.data.AppStateStore
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun StatistikScreen(
    store: AppStateStore,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val state by store.stateFlow.collectAsStateWithLifecycle(initialValue = de.ridemybyte.augenauf.core.AppState())
    val zone = ZoneId.systemDefault()

    val jetzt = System.currentTimeMillis()
    val siebenTage = jetzt - 7L * 24L * 60L * 60L * 1000L
    val events = state.statistics.filter { it.beendenUm >= siebenTage }
    val aggregate = Statistik.aggregiere(events)

    val gesamtSnooze = events.sumOf { it.snoozeVorSoll + it.snoozeNachSoll }
    val tageNum = events.size.coerceAtLeast(1)
    val avgSnooze = if (events.isNotEmpty()) gesamtSnooze.toDouble() / tageNum else 0.0

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(androidx.compose.foundation.rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = "Statistik (7 Tage)",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )

            if (events.isEmpty()) {
                Text(
                    text = "Noch keine Ereignisse aufgezeichnet",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                // Schlummern pro Morgen (Bar)
                BarChart(
                    label = "Schlummern pro Morgen",
                    value = "%.1f".format(avgSnooze),
                    fraction = (avgSnooze / 10.0).coerceIn(0.0, 1.0).toFloat(),
                )
                // Pünktlich
                BarChart(
                    label = "Pünktlich aufgestanden",
                    value = "${aggregate.prozentPünktlich.toInt()}%",
                    fraction = (aggregate.prozentPünktlich / 100f).coerceIn(0f, 1f),
                )
                // Wach-Check
                BarChart(
                    label = "Wach-Check bestanden",
                    value = "${aggregate.wachCheckBestätigt}/${(aggregate.wachCheckBestätigt + aggregate.wachCheckFehlgeschlagen).coerceAtLeast(1)}",
                    fraction = if ((aggregate.wachCheckBestätigt + aggregate.wachCheckFehlgeschlagen) == 0) 0f
                    else aggregate.wachCheckBestätigt.toFloat() / (aggregate.wachCheckBestätigt + aggregate.wachCheckFehlgeschlagen).toFloat(),
                )
                // Ø vor/nach soll
                BarChart(
                    label = "Ø nach Soll-Zeit",
                    value = "%.1f min".format(aggregate.durchschnittOffenheitMin),
                    fraction = (aggregate.durchschnittOffenheitMin / 30.0).coerceIn(0.0, 1.0).toFloat(),
                )
                Text(
                    text = "Ereignisse: ${events.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedButton(
                onClick = {
                    scope.launch {
                        val csv = csvFormat(events)
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_TEXT, csv)
                            putExtra(Intent.EXTRA_SUBJECT, "Augenauf-Statistik CSV")
                        }
                        context.startActivity(Intent.createChooser(share, "CSV teilen"))
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("CSV exportieren", fontSize = 18.sp)
            }

            Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Zurück", fontSize = 20.sp)
            }
        }
    }
}

private fun csvFormat(events: List<WachEreignis>): String {
    val sb = StringBuilder()
    sb.appendLine("Datum,Ende,VorSoll,NachSoll,Pünktlich,WachCheck")
    val zone = ZoneId.systemDefault()
    for (e in events) {
        val ende = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(e.beendenUm), zone)
        sb.appendLine("${ende.toLocalDate()},${ende},${e.snoozeVorSoll},${e.snoozeNachSoll},${e.pünktlich},${e.wachCheckBestanden}")
    }
    return sb.toString()
}

@Composable
private fun BarChart(
    label: String,
    value: String,
    fraction: Float,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Bar
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .weight(1f)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                    .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0.05f, 1f))
                        .height(32.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.width(80.dp),
            )
        }
    }
}

// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ridemybyte.augenauf.core.Farbskala
import de.ridemybyte.augenauf.data.AppStateStore
import kotlinx.coroutines.launch

@Composable
fun EinstellungenScreen(
    store: AppStateStore,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val state by store.stateFlow.collectAsStateWithLifecycle(initialValue = de.ridemybyte.augenauf.core.AppState())
    val settings = state.settings

    var spracheAktiv by remember { mutableStateOf(settings.spraakAusgabeAktiv) }
    var einschlafenAktiv by remember { mutableStateOf(settings.schlofErinnerungAktiv) }
    var schlafdauerH by remember { mutableStateOf((settings.schlofErinnerungSchlafdauerMin / 60.0)) }
    var pufferMin by remember { mutableStateOf(settings.schlofErinnerungPufferMin) }
    var anSoll by remember { mutableStateOf(settings.schlofErinnerungAnSollBezug) }
    var farbeSkala by remember { mutableStateOf(settings.farbeSkala) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .verticalScroll(androidx.compose.foundation.rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = "Einstellungen",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )

            // Sprachausgabe
            SettingsCard("Sprachausgabe") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Checkbox(checked = spracheAktiv, onCheckedChange = { spracheAktiv = it })
                    Text("Aktiv", style = MaterialTheme.typography.titleMedium)
                }
            }

            // Farbskala
            SettingsCard("Farbskala (Dringlichkeit)") {
                listOf(Farbskala.GRUEN_GELB_ROT, Farbskala.BLAU_ORANGE).forEach { skala ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.clickable { farbeSkala = skala },
                    ) {
                        RadioButton(selected = farbeSkala == skala, onClick = { farbeSkala = skala })
                        Text(skala.titel, fontSize = 18.sp)
                    }
                }
            }

            // Einschlaf-Erinnerung
            SettingsCard("Einschlaf-Erinnerung abends") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Checkbox(checked = einschlafenAktiv, onCheckedChange = { einschlafenAktiv = it })
                    Text("Aktiv", style = MaterialTheme.typography.titleMedium)
                }
                if (einschlafenAktiv) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Schlafdauer: ${(schlafdauerH).toInt()} h ${((schlafdauerH - schlafdauerH.toInt()) * 60).toInt()} min",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = schlafdauerH.toFloat(),
                        onValueChange = { schlafdauerH = it.toDouble() },
                        valueRange = 4.0f..12.0f,
                        steps = 16,
                    )
                    Text(
                        text = "Puffer: $pufferMin min",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = pufferMin.toFloat(),
                        onValueChange = { pufferMin = it.toInt() },
                        valueRange = 0f..60f,
                        steps = 11,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = anSoll, onClick = { anSoll = true })
                        Text("Bezug: Soll-Zeit", style = MaterialTheme.typography.bodyLarge)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = !anSoll, onClick = { anSoll = false })
                        Text("Bezug: erster Weckreiz", style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            Button(
                onClick = {
                    scope.launch {
                        val newSettings = settings.copy(
                            spraakAusgabeAktiv = spracheAktiv,
                            schlofErinnerungAktiv = einschlafenAktiv,
                            schlofErinnerungSchlafdauerMin = (schlafdauerH * 60).toInt(),
                            schlofErinnerungPufferMin = pufferMin,
                            schlofErinnerungAnSollBezug = anSoll,
                            farbeSkala = farbeSkala,
                        )
                        store.set(state.copy(settings = newSettings))
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text("Speichern", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text("Zurück", fontSize = 20.sp)
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}

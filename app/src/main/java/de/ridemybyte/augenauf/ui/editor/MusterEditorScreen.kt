// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.ui.editor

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.Checkbox
import androidx.compose.material3.RadioButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.ridemybyte.augenauf.core.Muster
import de.ridemybyte.augenauf.core.IntervallModus
import de.ridemybyte.augenauf.core.dringlichkeitsFarbe
import de.ridemybyte.augenauf.core.Farbskala
import de.ridemybyte.augenauf.core.FeiertageNRW

private val ISO_DAY_LABELS = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

@androidx.compose.runtime.Composable
fun MusterEditorScreen(
    muster: Muster,
    aufSpeichern: (Muster) -> Unit,
    aufAbbrechen: () -> Unit,
) {
    var state by remember { mutableStateOf(muster) }
    var sollInput by remember { mutableStateOf(muster.sollZeit) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(androidx.compose.foundation.rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Vorlagen
        SectionCard("Vorlagen") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TemplateChip("Arbeitstag", { state = state.copy(name = "Arbeitstag", wochentage = listOf(1,2,3,4,5), feiertageUeberspringen = true) })
                TemplateChip("Frühschicht", {
                    state = state.copy(name = "Frühschicht", sollZeit = "05:30", vorlaufMin = 45, wochentage = listOf(1,2,3,4,5,6))
                    sollInput = "05:30"
                })
                TemplateChip("Wochenende", {
                    state = state.copy(name = "Wochenende", wochentage = listOf(6,7), feiertageUeberspringen = false)
                })
            }
        }

        // Name
        SectionCard("Name") {
            TextField(
                value = state.name,
                onValueChange = { state = state.copy(name = it) },
                label = { Text("Muster-Name") },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Soll-Zeit
        SectionCard("Soll-Aufstehzeit") {
            TextField(
                value = sollInput,
                onValueChange = { newInput ->
                    sollInput = newInput
                    if (Regex("^\\d{2}:\\d{2}$").matches(newInput)) {
                        val hh = newInput.substring(0, 2).toInt()
                        val mm = newInput.substring(3, 5).toInt()
                        if (hh in 0..23 && mm in 0..59) {
                            state = state.copy(sollZeit = newInput)
                        }
                    }
                },
                label = { Text("HH:mm (z. B. 08:00)") },
                modifier = Modifier.width(200.dp),
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                ),
            )
            if (!Regex("^\\d{2}:\\d{2}$").matches(sollInput)) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Bitte eingeben als HH:mm",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        // Vorlauf
        SectionCard("Vorlauf in Minuten") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberStepper("Vorlauf", state.vorlaufMin, 0, 120, 5) { state = state.copy(vorlaufMin = it) }
            }
        }

        // Intervall-Modus
        SectionCard("Intervall-Modus") {
            RadioRow(title = "Linear", aktiv = state.modus is IntervallModus.Linear, onClick = {
                state = state.copy(modus = IntervallModus.Linear(state.modus.let { if (it is IntervallModus.Linear) it.abstandMin else 10 }))
            })
            if (state.modus is IntervallModus.Linear) {
                NumberStepper("Abstand (min)", (state.modus as IntervallModus.Linear).abstandMin, 1, 60, 1) {
                    state = state.copy(modus = IntervallModus.Linear(it))
                }
            }
            RadioRow(title = "Verdichtend", aktiv = state.modus is IntervallModus.Verdichtend, onClick = {
                state = state.copy(modus = IntervallModus.Verdichtend(
                    state.modus.let { if (it is IntervallModus.Verdichtend) it.ersterAbstandMin else 10 },
                    state.modus.let { if (it is IntervallModus.Verdichtend) it.faktor else 0.7f },
                    state.modus.let { if (it is IntervallModus.Verdichtend) it.minAbstandMin else 3 },
                ))
            })
            if (state.modus is IntervallModus.Verdichtend) {
                val v = state.modus as IntervallModus.Verdichtend
                NumberStepper("Erster Abstand (min)", v.ersterAbstandMin, 1, 60, 1) { state = state.copy(modus = v.copy(ersterAbstandMin = it)) }
                NumberStepper("Faktor", (v.faktor * 100).toInt(), 10, 99, 1) { pct -> state = state.copy(modus = v.copy(faktor = pct / 100f)) }
                NumberStepper("Mindestabstand (min)", v.minAbstandMin, 1, 30, 1) { state = state.copy(modus = v.copy(minAbstandMin = it)) }
            }
            RadioRow(title = "Frei", aktiv = state.modus is IntervallModus.Frei, onClick = {
                state = state.copy(modus = IntervallModus.Frei(state.modus.let { if (it is IntervallModus.Frei) it.offsetsMin else listOf(-30, -20, -15, -10, -7, -4, 0) }))
            })
            if (state.modus is IntervallModus.Frei) {
                val f = state.modus as IntervallModus.Frei
                Text(
                    text = "Relativ-Zeitpunkte (Minuten vor Soll):",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                f.offsetsMin.joinToString(", ").let { Text(text = it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary) }
                Text(
                    text = "Beispiel: -30, -20, -15, -10, -7, -4, 0",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Wochentage
        SectionCard("Wochentage") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Row 1
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    listOf(1, 2, 3, 4, 5).forEach { day ->
                        val aktiv = day in state.wochentage
                        DayChip(ISO_DAY_LABELS[day - 1], aktiv) {
                            state = if (aktiv) {
                                state.copy(wochentage = state.wochentage - day)
                            } else {
                                state.copy(wochentage = (state.wochentage + day).distinct().sorted())
                            }
                        }
                    }
                }
                // Row 2
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    listOf(6, 7).forEach { day ->
                        val aktiv = day in state.wochentage
                        DayChip(ISO_DAY_LABELS[day - 1], aktiv) {
                            state = if (aktiv) {
                                state.copy(wochentage = state.wochentage - day)
                            } else {
                                state.copy(wochentage = (state.wochentage + day).distinct().sorted())
                            }
                        }
                    }
                }
            }
        }

        // Feiertage
        SectionCard("Feiertage NRW") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Checkbox(
                    checked = state.feiertageUeberspringen,
                    onCheckedChange = { state = state.copy(feiertageUeberspringen = it) },
                )
                Text("Feiertage NRW überspringen", style = MaterialTheme.typography.titleMedium)
            }
        }

        // Audio-Quelle
        SectionCard("Audio-Quelle") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Checkbox(
                    checked = state.radioAktiv,
                    onCheckedChange = {
                        state = state.copy(
                            radioAktiv = it,
                            radioFavoriten = if (it && state.radioFavoriten.isEmpty()) listOf("WDR 5") else state.radioFavoriten,
                        )
                    },
                )
                Text("Radio als Tonquelle", fontSize = 18.sp)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Checkbox(
                    checked = state.mediaPlayerAktiv,
                    onCheckedChange = { state = state.copy(mediaPlayerAktiv = it) },
                )
                Text("HA-Media-Player als Tonquelle", fontSize = 18.sp)
            }
            if (state.mediaPlayerAktiv) {
                Spacer(Modifier.height(8.dp))
                TextField(
                    value = state.mediaPlayerAuswahl ?: "",
                    onValueChange = { state = state.copy(mediaPlayerAuswahl = it.ifBlank { null }) },
                    label = { Text("media_player.* (z. B. media_player.lautsprecher)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
            Spacer(Modifier.height(12.dp))
            if (state.radioAktiv) {
                Text(
                    text = "Radio-Favoriten (Suchbegriff):",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.radioFavoriten.forEachIndexed { index, fav ->
                    TextField(
                        value = fav,
                        onValueChange = { newVal ->
                            val newFavs = state.radioFavoriten.toMutableList()
                            newFavs[index] = newVal
                            state = state.copy(radioFavoriten = newFavs)
                        },
                        label = { Text("Favorit ${index + 1}") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Button(
                    onClick = {
                        state = state.copy(radioFavoriten = state.radioFavoriten + "WDR 5")
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("+ Favorit (WDR 5)", fontSize = 16.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Lokale Melodie ist immer der Fallback — niemals still.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Snooze nach Soll
        SectionCard("Snooze nach Soll-Zeit") {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                NumberStepper("Max. Schlummern", state.snoozeNachSollMax, 0, 10, 1) { state = state.copy(snoozeNachSollMax = it) }
                NumberStepper("Intervall (min)", state.snoozeIntervallMin, 1, 30, 1) { state = state.copy(snoozeIntervallMin = it) }
            }
        }

        // Vorschau-Zeitleiste (kritisch: groß, inkl. Lautstärke und Farbe)
        SectionCard("Vorschau-Zeitleiste") {
            MusterVorschau(state)
        }

        // Aktionen
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = aufAbbrechen, modifier = Modifier.weight(1f).height(56.dp)) {
                Text("Abbrechen", fontSize = 20.sp)
            }
            Button(onClick = { aufSpeichern(state) }, modifier = Modifier.weight(1f).height(56.dp)) {
                Text("Speichern", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@androidx.compose.runtime.Composable
private fun SectionCard(title: String, content: @androidx.compose.runtime.Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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

@androidx.compose.runtime.Composable
private fun TemplateChip(label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clickable { onClick() }
            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(12.dp),
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@androidx.compose.runtime.Composable
private fun DayChip(label: String, aktiv: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .border(2.dp, if (aktiv) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
            .clickable { onClick() }
            .background(if (aktiv) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface),
        shape = CircleShape,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        }
    }
}

@androidx.compose.runtime.Composable
private fun RadioRow(title: String, aktiv: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(selected = aktiv, onClick = onClick)
        Text(title, fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@androidx.compose.runtime.Composable
private fun NumberStepper(label: String, wert: Int, min: Int, max: Int, step: Int, onChange: (Int) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onChange((wert - step).coerceAtLeast(min)) }, modifier = Modifier.size(48.dp)) {
                Text("−", fontSize = 24.sp, color = Color.Black)
            }
            Text("$wert", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Button(onClick = { onChange((wert + step).coerceAtMost(max)) }, modifier = Modifier.size(48.dp)) {
                Text("+", fontSize = 24.sp, color = Color.Black)
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun MusterVorschau(muster: Muster) {
    val reize = muster.reizListe()
    if (reize.isEmpty()) {
        Text("Keine Reize berechnet", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    // Vorschau: horizontale Zeitleiste mit Lautstärke/Farbe
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        reize.forEach { reiz ->
            val bg = dringlichkeitsFarbe(reiz.progress, Farbskala.GRUEN_GELB_ROT)
            Row(
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(110.dp)
                        .padding(12.dp)
                        .background(wertZuColor(bg)),
                ) {
                    Text(
                        text = reiz.zeit.toString(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
                Text(
                    text = "${(reiz.lautstärke * 100).toInt()}%",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (reiz.istSoll) "Soll" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun wertZuColor(farbe: de.ridemybyte.augenauf.core.Farbe): androidx.compose.ui.graphics.Color =
    androidx.compose.ui.graphics.Color(farbe.r, farbe.g, farbe.b)

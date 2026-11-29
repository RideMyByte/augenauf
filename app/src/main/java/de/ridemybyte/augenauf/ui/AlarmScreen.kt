// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.ridemybyte.augenauf.alarm.AlarmController
import de.ridemybyte.augenauf.core.AlarmPhase
import de.ridemybyte.augenauf.core.AppSettings
import de.ridemybyte.augenauf.core.Farbskala
import de.ridemybyte.augenauf.core.Muster
import de.ridemybyte.augenauf.core.dringlichkeitsFarbe
import de.ridemybyte.augenauf.core.warmWeisseFarbe
import de.ridemybyte.augenauf.core.textFarbe
import de.ridemybyte.augenauf.core.atemHelligkeit
import de.ridemybyte.augenauf.core.blendschutzHelligkeit
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Composable
fun AlarmScreen(
    controller: AlarmController?,
    pattern: Muster?,
    settings: AppSettings?,
    nfcAktiv: Boolean,
    nowOverride: ZonedDateTime? = null,
    progressOverride: Float? = null,
    onFinish: () -> Unit = {},
) {
    var now by remember { mutableStateOf(nowOverride ?: ZonedDateTime.now()) }
    if (nowOverride == null) {
        LaunchedEffect(key1 = true) {
            while (true) {
                delay(1000)
                now = ZonedDateTime.now()
            }
        }
    }

    val soll = pattern?.sollLocalTime() ?: LocalTime.of(8, 0)
    val vorlaufMin = pattern?.vorlaufMin ?: 30
    val startMin = (soll.hour * 60 + soll.minute - vorlaufMin).coerceAtLeast(0)
    val start = LocalTime.of(startMin / 60, startMin % 60)

    val vorlaufStart = java.time.LocalDateTime.of(now.toLocalDate(), start)
    val sollDateTime = java.time.LocalDateTime.of(now.toLocalDate(), soll)
    val jetzt = now.toLocalDateTime()
    val gesamm = java.time.Duration.between(vorlaufStart, sollDateTime).toMinutes().toFloat().coerceAtLeast(1f)
    val vergangen = java.time.Duration.between(vorlaufStart, jetzt).toMinutes().toFloat()
    val progress = progressOverride ?: (vergangen / gesamm).coerceIn(0f, 1f)

    val istSollErreicht = !jetzt.isBefore(sollDateTime)

    // Zustand des Controllers (zur Anzeige)
    val phase = controller?.machine?.state?.phase ?: AlarmPhase.GEPLANT

    // Wach-Check-Trigger: bei BEENDET nach Verzögerung den Wach-Check starten
    var wachAktiv by remember { mutableStateOf(false) }
    var wachTimerStarted by remember { mutableStateOf(false) }
    LaunchedEffect(phase) {
        if (phase == AlarmPhase.BEENDET && !wachTimerStarted) {
            wachTimerStarted = true
            if (pattern?.wachCheckAktiv == true) {
                val delayMin = (pattern.wachCheckVerzoegerungMin).coerceAtLeast(0)
                delay(delayMin * 60_000L)
                wachAktiv = true
                controller?.wachCheckStartet()
            } else {
                onFinish()
            }
        }
        if (phase == AlarmPhase.ERLEDIGT) {
            onFinish()
        }
    }
    val istVorlaufPhase = phase == AlarmPhase.VORLAUF_KLINGELT ||
        phase == AlarmPhase.VORLAUF_SCHLUMMERT ||
        phase == AlarmPhase.GEPLANT ||
        phase == AlarmPhase.VORLAUF_BEENDET_WARTET_SOLL

    // Farbe
    val skala = settings?.farbeSkala ?: Farbskala.GRUEN_GELB_ROT
    val bgColor = wertZuColor(
        when {
            istVorlaufPhase && !istSollErreicht -> dringlichkeitsFarbe(progress, skala)
            istSollErreicht -> dringlichkeitsFarbe(1f, skala)
            else -> warmWeisseFarbe(atemHelligkeit(progress, true))
        }
    )
    val textClr = textColorFor(bgColor)

    val restMin = (gesamm * (1f - progress)).toInt()
    val dringlichText = when {
        istSollErreicht -> "JETZT AUFSTEHEN"
        else -> "noch $restMin min"
    }

    var confirmVorlauf by remember { mutableStateOf(false) }

    if (phase == AlarmPhase.WACH_CHECK) {
        Surface(modifier = Modifier.fillMaxSize(), color = bgColor) {
            WachCheckView(
                controller = controller,
                textClr = textColorFor(bgColor),
                onConfirm = { controller?.wachCheckBestaetigt() },
                onTimeout = { controller?.wachCheckTimeout() },
            )
        }
        return
    }

    Surface(modifier = Modifier.fillMaxSize(), color = bgColor) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // 70% oben → Klick → Schlummern
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.5f)
                    .fillMaxHeight(0.75f)
                    .verticalScroll(rememberScrollState())
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { controller?.schlummern() })
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = now.format(DateTimeFormatter.ofPattern("HH:mm")),
                        style = MaterialTheme.typography.displayMedium,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        color = textClr,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = dringlichText,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = textClr,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }

            // 30% unten → Beenden
            BottomBeendenFläche(
                controller = controller,
                pattern = pattern,
                textClr = textClr,
                nfcAktiv = nfcAktiv,
                istSollErreicht = istSollErreicht,
                beforeSoll = !istSollErreicht && istVorlaufPhase,
                confirmVorlauf = confirmVorlauf,
                onFirstPhase = { confirmVorlauf = true },
                onSecondPhase = {
                    confirmVorlauf = false
                    if (istVorlaufPhase && !istSollErreicht) {
                        // Vorlauf beenden – Soll bleibt aktiv
                        controller?.vorlaufEndeBestaetigt(alles = false)
                    } else {
                        // Nach Soll oder alles beenden
                        controller?.beenden(alles = true)
                    }
                },
            )
        }
    }
}

private fun wertZuColor(farbe: de.ridemybyte.augenauf.core.Farbe): Color =
    Color(farbe.r, farbe.g, farbe.b)

private fun textColorFor(bg: Color): Color =
    if (bg.luminance() > 0.5f) Color.Black else Color.White

private fun Color.luminance(): Float {
    fun lin(c: Float): Float = if (c <= 0.03928f) c / 12.92f else Math.pow((c.toDouble() + 0.055) / 1.055, 2.4).toFloat()
    return 0.2126f * lin(this.red) + 0.7152f * lin(this.green) + 0.0722f * lin(this.blue)
}

@Composable
private fun NotausstiegFläche(
    controller: AlarmController?,
    textClr: Color,
    onEnd: () -> Unit,
) {
    val wichtigInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isPressed by wichtigInteraction.collectIsPressedAsState()
    var holdProgress by remember { mutableStateOf(0f) }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            val start = System.currentTimeMillis()
            var warnGegeben15 = false
            var warnGegeben30 = false
            while (System.currentTimeMillis() - start < 60_000) {
                delay(100)
                val elapsed = System.currentTimeMillis() - start
                holdProgress = (elapsed / 60_000f).coerceIn(0f, 1f)
                if (elapsed >= 15_000 && !warnGegeben15) {
                    warnGegeben15 = true
                    controller?.sprech("Achtung. NFC-Notausstieg. Noch 45 Sekunden zum Beenden.")
                }
                if (elapsed >= 45_000 && !warnGegeben30) {
                    warnGegeben30 = true
                    controller?.sprech("Fast fertig. Noch 15 Sekunden bleiben.")
                }
                if (elapsed >= 60_000) {
                    controller?.sprech("Notausstieg. Wecker endet ohne NFC-Tag.")
                    onEnd()
                    return@LaunchedEffect
                }
            }
        } else {
            holdProgress = 0f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(4.dp, textClr, RoundedCornerShape(20.dp))
            .background(textClr.copy(alpha = 0.12f + holdProgress * 0.5f))
            .combinedClickable(
                interactionSource = wichtigInteraction,
                indication = null,
                enabled = true,
                onClick = { },
                onLongClick = { },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (holdProgress >= 1f) "BEENDET" else "FAHREN",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = textClr,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Notausstieg 60 s halten",
                style = MaterialTheme.typography.bodyMedium,
                color = textClr.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun BottomBeendenFläche(
    controller: AlarmController?,
    pattern: Muster?,
    textClr: Color,
    nfcAktiv: Boolean,
    istSollErreicht: Boolean,
    beforeSoll: Boolean,
    confirmVorlauf: Boolean,
    onFirstPhase: () -> Unit,
    onSecondPhase: () -> Unit,
) {
    val wichtig = pattern?.wichtigTag == true && nfcAktiv
    var zeigBestaetigung by remember { mutableStateOf(false) }

    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var holdProgress by remember { mutableStateOf(0f) }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            val startTime = System.currentTimeMillis()
            while (System.currentTimeMillis() - startTime < 2000) {
                delay(50)
                holdProgress = ((System.currentTimeMillis() - startTime) / 2000f).coerceIn(0f, 1f)
            }
        } else {
            holdProgress = 0f
        }
    }

    // Klick-Bestätigung
    val onLongPress: () -> Unit = {
        if (wichtig) {
            // Wichtig-Tag: NFC entscheidet das Beenden
        } else if (beforeSoll && !confirmVorlauf && !zeigBestaetigung) {
            zeigBestaetigung = true
            onFirstPhase()
        } else {
            onSecondPhase()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = when {
                wichtig -> "Wichtiger Tag — nur per NFC-Tag"
                confirmVorlauf || zeigBestaetigung -> "Sicher? Vorlauf endet, die Soll-Zeit bleibt aktiv"
                beforeSoll -> "Vorlauf — nur mit Bestätigung beenden"
                istSollErreicht -> "JETZT AUFSTEHEN"
                else -> "Beenden"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = textClr,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )

        if (wichtig) {
            Text(
                text = "NFC-Tag scannen oder Notausstieg (60 s halten)",
                style = MaterialTheme.typography.bodySmall,
                color = textClr.copy(alpha = 0.8f),
            )
            NotausstiegFläche(
                controller = controller,
                textClr = textClr,
                onEnd = {
                    onSecondPhase()
                },
            )
        } else if (zeigBestaetigung || confirmVorlauf) {
            Button(
                onClick = {
                    zeigBestaetigung = false
                    onSecondPhase()
                },
                modifier = Modifier.fillMaxWidth().height(80.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = textClr,
                    contentColor = Color.Black,
                ),
            ) {
                Text("BESTÄTIGEN", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                text = "Abbrechen",
                style = MaterialTheme.typography.bodySmall,
                color = textClr.copy(alpha = 0.6f),
                modifier = Modifier.clickable { zeigBestaetigung = false; onFirstPhase() },
            )
        } else {
            // Long-press area with fill animation
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(4.dp, textClr, RoundedCornerShape(20.dp))
                    .background(textClr.copy(alpha = 0.12f + holdProgress * 0.5f))
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        enabled = !wichtig,
                        onClick = { },
                        onLongClick = onLongPress,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "BEENDEN",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = textClr,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "halten 2 Sekunden",
                        style = MaterialTheme.typography.bodyMedium,
                        color = textClr.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

@Composable
private fun WachCheckView(
    controller: AlarmController?,
    textClr: Color,
    onConfirm: () -> Unit,
    onTimeout: () -> Unit,
) {
    val selbsterLangsam = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isPressed by selbsterLangsam.collectIsPressedAsState()
    var holdProgress by remember { mutableStateOf(0f) }
    var zeigBestaetigung by remember { mutableStateOf(false) }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            val start = System.currentTimeMillis()
            while (System.currentTimeMillis() - start < 2000) {
                delay(50)
                holdProgress = ((System.currentTimeMillis() - start) / 2000f).coerceIn(0f, 1f)
            }
            if (System.currentTimeMillis() - start >= 2000) {
                zeigBestaetigung = true
            }
        } else {
            holdProgress = 0f
        }
    }

    // 60 s Timeout → Weckton erneut
    LaunchedEffect(Unit) {
        delay(60_000L)
        onTimeout()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0.2f, 0.1f, 0.05f))
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { controller?.sprech("Wach-Check. Halten zum Bestätigen.") },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                text = "BIST DU WACH?",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Halte unten 2 Sekunden",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.8f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Text(
                text = if (zeigBestaetigung) "✓ Bestätigen" else "halten 2 s",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(4.dp, Color.White, RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.12f + holdProgress * 0.5f))
                    .combinedClickable(
                        interactionSource = selbsterLangsam,
                        indication = null,
                        onClick = { },
                        onLongClick = {
                            if (zeigBestaetigung) {
                                onConfirm()
                            } else {
                                zeigBestaetigung = true
                            }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (zeigBestaetigung) "BESTÄTIGEN" else "WACH",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
    }
}

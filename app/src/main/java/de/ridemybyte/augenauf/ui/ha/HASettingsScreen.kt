// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.ui.ha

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import de.ridemybyte.augenauf.data.AppStateStore
import de.ridemybyte.augenauf.data.CryptoStore
import de.ridemybyte.augenauf.homeassistant.HaClient
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
fun HASettingsScreen(
    store: AppStateStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by store.stateFlow.collectAsStateWithLifecycle(initialValue = de.ridemybyte.augenauf.core.AppState())
    val settings = state.settings

    var haUrl by remember { mutableStateOf(settings.haUrl) }
    var haToken by remember { mutableStateOf("") }
    var tokenGesetzt by remember { mutableStateOf(settings.haTokenGeheim) }
    var lightListe by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var fehler by remember { mutableStateOf<String?>(null) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .verticalScroll(androidx.compose.foundation.rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Home Assistant",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )

            TextField(
                value = haUrl,
                onValueChange = { haUrl = it },
                label = { Text("HA-URL (lokal, z. B. http://192.168.1.10:8123)") },
                modifier = Modifier.fillMaxWidth(),
            )

            TextField(
                value = haToken,
                onValueChange = { haToken = it },
                label = { Text("Long-Lived Access Token") },
                placeholder = { Text(if (tokenGesetzt) "•••••••• (gespeichert)" else "Token eingeben") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Button(
                onClick = {
                    scope.launch {
                        fehler = null
                        haUrl = haUrl.trim().trimEnd('/')
                        if (haUrl.isBlank()) {
                            fehler = "HA-URL eingeben"
                            return@launch
                        }
                        if (haToken.isBlank() && !tokenGesetzt) {
                            fehler = "Token eingeben"
                            return@launch
                        }
                        val client = HaClient(haUrl, haToken.ifBlank { CryptoStore(context).decryptToken() ?: "" }, 5)
                        val erreichbar = client.istErreichbar()
                        if (erreichbar) {
                            val light = client.listeLightRen()
                            lightListe = light
                        }
                        fehler = if (erreichbar) "✓ HA erreichbar — ${lightListe.size} Lampen gefunden" else "✗ HA nicht erreichbar"
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text("Verbindung testen", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            if (fehler != null) {
                Text(
                    text = fehler ?: "",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (lightListe.isNotEmpty()) {
                Text("Dimmbare Lampen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                lightListe.forEach { (entityId, name) ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = entityId,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    scope.launch {
                        val token = haToken
                        if (token.isNotBlank()) {
                            val stored = CryptoStore(context).encryptToken(token)
                            tokenGesetzt = stored
                        }
                        val newSettings = settings.copy(
                            haUrl = haUrl.trim().trimEnd('/'),
                            haTokenGeheim = tokenGesetzt,
                        )
                        store.set(state.copy(settings = newSettings))
                        haToken = ""
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text("Speichern", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = {
                    CryptoStore(context).removeToken()
                    scope.launch {
                        store.set(state.copy(settings = settings.copy(haUrl = "", haTokenGeheim = false)))
                        haUrl = ""
                        tokenGesetzt = false
                        lightListe = emptyList()
                        fehler = "HA-Token entfernt"
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("Token entfernen", fontSize = 16.sp)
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

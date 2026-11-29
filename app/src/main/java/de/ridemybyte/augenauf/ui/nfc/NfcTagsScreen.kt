// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.ui.nfc

import android.content.Intent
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
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import de.ridemybyte.augenauf.NfcRegistrationActivity
import de.ridemybyte.augenauf.data.AppStateStore
import kotlinx.coroutines.launch

@Composable
fun NfcTagsScreen(
    store: AppStateStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by store.stateFlow.collectAsStateWithLifecycle(initialValue = de.ridemybyte.augenauf.core.AppState())
    val nfcTags = state.settings.nfcTags

    var scanMeldung by remember { mutableStateOf<String?>(null) }

    val scanLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
        { result ->
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                val uid = result.data?.getStringExtra(NfcRegistrationActivity.EXTRA_UID)
                if (!uid.isNullOrBlank() && !state.settings.nfcTags.contains(uid)) {
                    scope.launch {
                        val newTags = state.settings.nfcTags + uid
                        val newSettings = state.settings.copy(nfcTags = newTags)
                        store.set(state.copy(settings = newSettings))
                        scanMeldung = "Tag registriert (${uid.take(8)}…)"
                    }
                } else if (!uid.isNullOrBlank()) {
                    scanMeldung = "Tag bereits registriert"
                }
            } else {
                scanMeldung = "Scan abgebrochen"
            }
        },
    )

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
                text = "NFC-Tags",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Registrierte Tags zum Beenden wichtiger Tage (Tag tippen)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (nfcTags.isEmpty()) {
                Text(
                    text = "Noch keine Tags registriert",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                nfcTags.forEachIndexed { index, tag ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Tag ${index + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = tag.take(16) + if (tag.length > 16) "…" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.padding(start = 12.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val newTags = nfcTags.filterNot { it == tag }
                                    val newSettings = state.settings.copy(nfcTags = newTags)
                                    store.set(state.copy(settings = newSettings))
                                }
                            },
                        ) {
                            Text("Entfernen", fontSize = 14.sp)
                        }
                    }
                }
            }

            Button(
                onClick = {
                    scanLauncher.launch(Intent(context, NfcRegistrationActivity::class.java))
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text("Tag registrieren", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            if (scanMeldung != null) {
                Text(
                    text = scanMeldung ?: "",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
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

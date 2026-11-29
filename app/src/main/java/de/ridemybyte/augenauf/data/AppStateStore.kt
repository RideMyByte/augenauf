// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.ridemybyte.augenauf.core.AppState
import de.ridemybyte.augenauf.core.Muster
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.augenaufDataStore by preferencesDataStore("augenauf_state.preferences_pb")

/** Permanente Datenhaltung (JSON innerhalb von DataStore-Preferences). */
class AppStateStore(private val context: Context) {

    private val key = stringPreferencesKey("state_json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val stateFlow: Flow<AppState> = context.augenaufDataStore.data.map { prefs ->
        val raw = prefs[key]
        if (raw.isNullOrBlank()) AppState()
        else runCatching { json.decodeFromString<AppState>(raw) }.getOrDefault(AppState())
    }

    suspend fun get(): AppState = stateFlow.first()

    suspend fun set(state: AppState) {
        context.augenaufDataStore.edit { prefs ->
            prefs[key] = json.encodeToString(state)
        }
    }

    suspend fun addPattern(pattern: Muster): AppState {
        val s = get()
        val withId = pattern.copy(id = if (pattern.id.isNotBlank()) pattern.id else java.util.UUID.randomUUID().toString())
        val newState = s.copy(patterns = s.patterns + withId)
        set(newState)
        return newState
    }

    suspend fun updatePattern(id: String, transform: (Muster) -> Muster): AppState {
        val s = get()
        val updated = s.patterns.map { if (it.id == id) transform(it) else it }
        val newState = s.copy(patterns = updated)
        set(newState)
        return newState
    }

    suspend fun removePattern(id: String): AppState {
        val s = get()
        val newState = s.copy(patterns = s.patterns.filterNot { it.id == id })
        set(newState)
        return newState
    }

    suspend fun exportJson(): String = json.encodeToString(get())

    /** Importiert ein JSON (nur wenn es gültig geladen und sicher angewendet werden kann). */
    suspend fun importJson(text: String): Boolean {
        return try {
            val state = json.decodeFromString<AppState>(text)
            set(state)
            true
        } catch (e: Exception) {
            false
        }
    }
}

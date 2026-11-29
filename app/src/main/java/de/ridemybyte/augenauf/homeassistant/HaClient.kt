// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.homeassistant

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Home-Assistant-Client für Licht + Media Player (7.1/7.2).
 * Authentifizierung mit Long-Lived-Access-Token.
 */
class HaClient(
    private val baseUrl: String,
    private val token: String,
    private val timeoutSekunden: Int = 5,
) {

    companion object {
        private const val TAG = "HaClient"
    }

    /** Überprüft die Erreichbarkeit von HA (GET /api/). */
    suspend fun istErreichbar(): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val response = httpGet("$baseUrl/api/", timeoutSekunden)
            response != null && response.contains("API running", ignoreCase = true)
        } catch (e: Exception) {
            Log.w(TAG, "HA nicht erreichbar: ${e.message}")
            false
        }
    }

    /** Liefert die Liste dimmbarer Lampen (light.*) als (entity_id, friendly_name). */
    suspend fun listeLightRen(): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        return@withContext try {
            val raw = httpGet("$baseUrl/api/states", timeoutSekunden) ?: return@withContext emptyList()
            val array = JSONArray(raw)
            val result = mutableListOf<Pair<String, String>>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val entityId = obj.optString("entity_id", "")
                if (!entityId.startsWith("light.")) continue
                val attrs = obj.optJSONObject("attributes")
                val friendlyName = attrs?.optString("friendly_name", entityId) ?: entityId
                result.add(entityId to friendlyName)
            }
            result.sortedBy { it.second }
        } catch (e: Exception) {
            Log.w(TAG, "Light-Liste Fehler: ${e.message}")
            emptyList()
        }
    }

    /** Liefert die Liste der media_player als (entity_id, friendly_name). */
    suspend fun listeMediaPlayer(): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        return@withContext try {
            val raw = httpGet("$baseUrl/api/states", timeoutSekunden) ?: return@withContext emptyList()
            val array = JSONArray(raw)
            val result = mutableListOf<Pair<String, String>>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val entityId = obj.optString("entity_id", "")
                if (!entityId.startsWith("media_player.")) continue
                val attrs = obj.optJSONObject("attributes")
                val friendlyName = attrs?.optString("friendly_name", entityId) ?: entityId
                result.add(entityId to friendlyName)
            }
            result.sortedBy { it.second }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** Stufen-Rampe: Helligkeit schrittweise erhöhen (keine langen Transitions nötig). */
    suspend fun setzeLichtStep(
        entityId: String,
        brightnessPct: Int,
        transitionSekunden: Int,
        colorTempKelvin: Int? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val body = JSONObject().apply {
                put("entity_id", entityId)
                put("brightness_pct", brightnessPct)
                put("transition", transitionSekunden)
                colorTempKelvin?.let { put("color_temp_kelvin", it) }
            }
            val response = httpPost("$baseUrl/api/services/light/turn_on", body.toString(), timeoutSekunden)
            response != null && response.contains("entity_id")
        } catch (e: Exception) {
            Log.w(TAG, "Lampe $entityId nicht steuerbar: ${e.message}")
            false
        }
    }

    /** Ein-Aufruf mit langer Transition (optional). */
    suspend fun setzeLichtLang(
        entityId: String,
        brightnessPct: Int,
        transitionSekunden: Int,
        colorTempKelvin: Int? = null,
    ): Boolean = setzeLichtStep(entityId, brightnessPct, transitionSekunden, colorTempKelvin)

    /** Schaltet die Lampe aus oder auf einen Wert. */
    suspend fun schalteLichtOut(entityId: String, on: Boolean, brightnessPct: Int? = null): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val body = JSONObject().apply {
                put("entity_id", entityId)
                if (!on) put("brightness_pct", 0)
                else if (brightnessPct != null) put("brightness_pct", brightnessPct)
            }
            val response = httpPost("$baseUrl/api/services/light/turn_on", body.toString(), timeoutSekunden)
            response != null
        } catch (e: Exception) { false }
    }

    /** Media Player: stream abspielen. */
    suspend fun spieleMediaPlayer(entityId: String, url: String): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val body = JSONObject().apply {
                put("entity_id", entityId)
                put("media_content_id", url)
                put("media_content_type", "music")
                put("extra", JSONObject().apply { put("stream_type", "LIVE") })
            }
            val response = httpPost("$baseUrl/api/services/media_player/play_media", body.toString(), timeoutSekunden)
            response != null
        } catch (e: Exception) {
            Log.w(TAG, "Media Player Fehler: ${e.message}")
            false
        }
    }

    suspend fun setzeVolume(entityId: String, level: Float): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val body = JSONObject().apply {
                put("entity_id", entityId)
                put("volume_level", level.coerceIn(0f, 1f))
            }
            val response = httpPost("$baseUrl/api/services/media_player/volume_set", body.toString(), timeoutSekunden)
            response != null
        } catch (e: Exception) {
            false
        }
    }

    suspend fun pausiereMediaPlayer(entityId: String): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val body = JSONObject().apply { put("entity_id", entityId) }
            val response = httpPost("$baseUrl/api/services/media_player/pause", body.toString(), timeoutSekunden)
            response != null
        } catch (e: Exception) {
            false
        }
    }

    private fun httpGet(url: String, timeoutSekunden: Int): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = timeoutSekunden * 1000
            readTimeout = timeoutSekunden * 1000
            requestMethod = "GET"
            if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer $token")
        }
        return try {
            if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() }
            else null
        } finally {
            conn.disconnect()
        }
    }

    private fun httpPost(url: String, body: String, timeoutSekunden: Int): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = timeoutSekunden * 1000
            readTimeout = timeoutSekunden * 1000
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer $token")
        }
        return try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() }
            else null
        } finally {
            conn.disconnect()
        }
    }
}

// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.radio

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.net.URLEncoder

/**
 * Radio-Browser-Client (radio-browser.info).
 * Keine fest verdrahteten Stream-URLs; Server-Mirrors dynamisch per DNS-Lookup.
 */
class RadioBrowserClient {

    companion object {
        private const val TAG = "RadioBrowserClient"
        private const val ALL_API = "all.api.radio-browser.info"
        private const val FALLBACK_SERVERS_URL = "https://de1.api.radio-browser.info"
        private const val USER_AGENT = "Augenauf/1.0 (Android)"
    }

    data class Station(
        val uuid: String,
        val name: String,
        val urlResolved: String,
        val countryCode: String?,
        val language: String?,
        val votes: Int,
        val isHls: Boolean,
    )

    /** Sucht Stationen (Name, Land) über den API-Mirror. */
    suspend fun searchStations(query: String, countryCode: String = "DE", limit: Int = 20): List<Station> = withContext(Dispatchers.IO) {
        // Mirror dynamisch ermitteln
        val serverUrl = resolveBaseUrl()
        val params = mutableListOf<String>()
        if (query.isNotBlank()) params.add("name=${URLEncoder.encode(query, "UTF-8")}")
        params.add("countrycode=${URLEncoder.encode(countryCode, "UTF-8")}")
        params.add("language=german")
        params.add("hidebroken=true")
        params.add("order=votes")
        params.add("reverse=true")
        params.add("limit=$limit")
        val url = "$serverUrl/json/stations/search?${params.joinToString("&")}"
        return@withContext try {
            val body = httpGet(url) ?: return@withContext emptyList()
            parseStations(body)
        } catch (e: Exception) {
            Log.e(TAG, "Suche fehlgeschlagen: ${e.message}")
            emptyList()
        }
    }

    /** Löst einen Stream-Link auf (Klick-Endpunkt) – falls gewünscht. */
    suspend fun resolveStationUrl(uuid: String): String? = withContext(Dispatchers.IO) {
        val serverUrl = resolveBaseUrl()
        val url = "$serverUrl/json/url/$uuid"
        return@withContext try {
            val body = httpGet(url) ?: return@withContext null
            val obj = JSONObject(body)
            if (obj.optBoolean("ok", false)) obj.optString("url") else null
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun resolveBaseUrl(): String = resolveBaseUrlInternal()

    private suspend fun resolveBaseUrlInternal(): String = withContext(Dispatchers.IO) {
        // Verwende zuerst die öffentliche Serverliste-API als Fallback, bevorzugt DNS
        val mirrorListUrl = "$FALLBACK_SERVERS_URL/json/servers"
        return@withContext try {
            val body = httpGet(mirrorListUrl) ?: FALLBACK_SERVERS_URL
            val array = JSONArray(body)
            if (array.length() > 0) {
                val obj = array.getJSONObject(0)
                val name = obj.optString("name", "")
                if (name.isNotBlank()) "https://$name" else FALLBACK_SERVERS_URL
            } else FALLBACK_SERVERS_URL
        } catch (e: Exception) {
            FALLBACK_SERVERS_URL
        }
    }

    private fun parseStations(body: String): List<Station> {
        val arr = JSONArray(body)
        val stations = mutableListOf<Station>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val uuid = obj.optString("stationuuid")
            if (uuid.isBlank()) continue
            val name = obj.optString("name")
            val urlResolved = obj.optString("url_resolved").ifBlank { obj.optString("url") }
            if (urlResolved.isBlank()) continue
            val country = obj.optString("countrycode")
            val language = obj.optString("language")
            val votes = obj.optInt("votes", 0)
            val hls = obj.optInt("hls", 0) == 1
            stations.add(Station(uuid, name, urlResolved, country, language, votes, hls))
        }
        return stations
    }

    private fun httpGet(url: String): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() }
            else null
        } finally {
            conn.disconnect()
        }
    }
}

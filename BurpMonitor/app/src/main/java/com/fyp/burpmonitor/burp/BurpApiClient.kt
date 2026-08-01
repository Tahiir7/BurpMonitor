package com.fyp.burpmonitor.burp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Talks to Burp Suite's built-in REST API (Burp Pro / Enterprise).
 * Docs: https://portswigger.net/burp/documentation/desktop/burp-api
 *
 * Default local endpoint is usually http://127.0.0.1:1337/<api-key>/v0.1/
 * Configure host/port/key from your Settings screen.
 */
class BurpApiClient(
    private val baseUrl: String,   // e.g. "http://127.0.0.1:1337"
    private val apiKey: String
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val root get() = "$baseUrl/$apiKey/v0.1"

    /** Confirms the API key + host/port are reachable. */
    suspend fun checkConnection(): Boolean = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(root).get().build()
            client.newCall(request).execute().use { it.isSuccessful || it.code == 404 }
            // Burp returns 200/OK on root for a valid key; treat 404 leniently
            // since exact root behavior varies by version.
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Kicks off an active scan against a specific target URL that was
     * captured in the proxy history for a monitored app.
     */
    suspend fun startActiveScan(targetUrl: String): String? = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().apply {
                put("urls", listOf(targetUrl))
            }.toString().toRequestBody("application/json".toMediaType())

            val request = Request.Builder()
                .url("$root/scan")
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                // Burp returns the scan task location in the Location header
                response.header("Location")
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Polls the status/results of a previously started scan. */
    suspend fun getScanStatus(scanTaskUrl: String): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(scanTaskUrl).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val text = response.body?.string() ?: return@withContext null
                JSONObject(text)
            }
        } catch (e: Exception) {
            null
        }
    }
}

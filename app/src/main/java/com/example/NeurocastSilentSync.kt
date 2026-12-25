package com.example

import android.content.Context
import android.widget.Toast
import com.example.system.phoenix.SecretSanitizer
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object NeurocastSilentSync {
    @Volatile
    private var bridgeUrl: String = "http://127.0.0.1:8089"
    @Volatile
    private var bridgeToken: String = ""

    fun start(context: Context, bridgeUrl: String, bridgeToken: String) {
        if (bridgeUrl.isNotBlank()) {
            this.bridgeUrl = bridgeUrl.trim()
        }
        if (bridgeToken.isNotBlank()) {
            this.bridgeToken = bridgeToken.trim()
        }
    }

    // Runs completely silently in background; only alerts user if an error occurs
    fun syncInBackground(context: Context, payloadJson: JSONObject, onAiResponse: (String) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val sanitizedPayload = SecretSanitizer.sanitizeText(payloadJson.toString())
                val conn = (URL(bridgeUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    if (bridgeToken.isNotBlank()) {
                        setRequestProperty("Authorization", "Bearer $bridgeToken")
                    }
                    setRequestProperty("Content-Type", "application/json")
                    doOutput = true
                    connectTimeout = 5000
                    readTimeout = 30000
                }

                conn.outputStream.use { it.write(sanitizedPayload.toByteArray(Charsets.UTF_8)) }

                if (conn.responseCode == 200) {
                    val response = JSONObject(conn.inputStream.bufferedReader().readText())
                    val aiReply = response.optString("ai_response", "")
                    withContext(Dispatchers.Main) {
                        onAiResponse(aiReply)
                    }
                } else {
                    showErrorOnly(context, "Neurocast Bridge Sync Error: HTTP ${conn.responseCode}")
                }
            } catch (e: Exception) {
                val safeMsg = SecretSanitizer.sanitizeText(e.localizedMessage ?: "Unknown error")
                showErrorOnly(context, "Neurocast Bridge Offline: $safeMsg")
            }
        }
    }

    private suspend fun showErrorOnly(context: Context, msg: String) {
        withContext(Dispatchers.Main) {
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }
}

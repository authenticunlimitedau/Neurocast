package com.example

import android.content.Context
import android.widget.Toast
import com.example.system.phoenix.SecretSanitizer
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object NeurocastSilentSync {
    private const val BRIDGE_URL = "http://127.0.0"
    private const val BRIDGE_TOKEN = "7bbda9a6a384030f3826ad28decf17dc2a3cac1a619957dff3619f62dc736dac"

    // Runs completely silently in background; only alerts user if an error occurs
    fun syncInBackground(context: Context, payloadJson: JSONObject, onAiResponse: (String) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val sanitizedPayload = SecretSanitizer.sanitizeText(payloadJson.toString())
                val conn = (URL(BRIDGE_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Authorization", "Bearer $BRIDGE_TOKEN")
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

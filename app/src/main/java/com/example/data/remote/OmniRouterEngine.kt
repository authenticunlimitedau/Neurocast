package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.domain.model.AiProvider
import com.example.domain.model.ChatMessage
import com.example.domain.model.FailoverAttempt
import com.example.domain.model.KeyStatus
import com.example.domain.model.MessageRole
import com.example.domain.model.ProviderTelemetry
import com.example.domain.model.VaultConfig
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject

sealed interface RouteResult {
    data class Success(
        val content: String,
        val provider: AiProvider,
        val model: String,
        val tokensUsed: Int,
        val latencyMs: Long,
        val failoverAttempts: List<FailoverAttempt>,
    ) : RouteResult

    data class Failure(
        val message: String,
        val troubleshootingHint: String,
        val attempts: List<FailoverAttempt>,
    ) : RouteResult
}

private data class ProviderCallOutcome(
    val isSuccess: Boolean,
    val text: String = "",
    val tokensUsed: Int = 0,
    val status: KeyStatus,
    val httpCode: Int? = null,
    val latencyMs: Long,
    val errorDetail: String = "",
    val troubleshootingHint: String? = null,
)

class OmniRouterEngine(private val context: Context) {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun pingProvider(provider: AiProvider, config: VaultConfig): ProviderTelemetry =
        withContext(Dispatchers.IO) {
            val apiKey = config.keyFor(provider).trim()
            if (apiKey.isEmpty()) {
                return@withContext ProviderTelemetry(
                    status = KeyStatus.NOT_SET,
                    latencyMs = null,
                    httpCode = null,
                    diagnosticMessage = "No API key stored in Vault.",
                    troubleshootingHint = "Paste your ${provider.displayName} key above and tap Test All Keys.",
                    lastCheckedAt = System.currentTimeMillis(),
                )
            }

            if (!isNetworkAvailable()) {
                return@withContext ProviderTelemetry(
                    status = KeyStatus.NETWORK_ERROR,
                    latencyMs = null,
                    httpCode = null,
                    diagnosticMessage = "Device offline",
                    troubleshootingHint = "Enable Wi-Fi or cellular data on your Pixel and retry.",
                    lastCheckedAt = System.currentTimeMillis(),
                )
            }

            val model = config.modelFor(provider)
            val outcome = executeProviderRequest(
                provider = provider,
                apiKey = apiKey,
                model = model,
                history = listOf(ChatMessage(role = MessageRole.USER, content = "Reply with OK.")),
                isPing = true,
            )

            ProviderTelemetry(
                status = outcome.status,
                latencyMs = outcome.latencyMs,
                httpCode = outcome.httpCode,
                diagnosticMessage = if (outcome.isSuccess) {
                    "Verified ($model)"
                } else {
                    outcome.errorDetail
                },
                troubleshootingHint = outcome.troubleshootingHint,
                lastCheckedAt = System.currentTimeMillis(),
            )
        }

    suspend fun routeChat(
        history: List<ChatMessage>,
        config: VaultConfig,
        onTryingProvider: (AiProvider) -> Unit,
    ): RouteResult = withContext(Dispatchers.IO) {
        if (!config.hasAnyKey()) {
            return@withContext RouteResult.Failure(
                message = "No API keys are configured in your Local Key Vault.",
                troubleshootingHint = "Open the Vault tab and add at least one free API key (Google Gemini, NVIDIA NIM, or OpenRouter).",
                attempts = emptyList(),
            )
        }

        if (!isNetworkAvailable()) {
            return@withContext RouteResult.Failure(
                message = "No active internet connection detected.",
                troubleshootingHint = "Connect to Wi-Fi or mobile data. Offline chat history remains saved locally.",
                attempts = emptyList(),
            )
        }

        val attempts = mutableListOf<FailoverAttempt>()
        val conversation = history
            .filter { it.role != MessageRole.SYSTEM_ERROR }
            .takeLast(14)

        for (provider in config.priorityOrder) {
            val apiKey = config.keyFor(provider).trim()
            if (apiKey.isEmpty()) {
                attempts += FailoverAttempt(
                    provider = provider,
                    model = config.modelFor(provider),
                    status = KeyStatus.NOT_SET,
                    httpCode = null,
                    latencyMs = 0L,
                    detail = "Skipped (API key not configured)",
                )
                continue
            }

            withContext(Dispatchers.Main) { onTryingProvider(provider) }
            val model = config.modelFor(provider)
            val outcome = executeProviderRequest(
                provider = provider,
                apiKey = apiKey,
                model = model,
                history = conversation,
                isPing = false,
            )

            if (outcome.isSuccess) {
                return@withContext RouteResult.Success(
                    content = outcome.text,
                    provider = provider,
                    model = model,
                    tokensUsed = outcome.tokensUsed,
                    latencyMs = outcome.latencyMs,
                    failoverAttempts = attempts,
                )
            } else {
                attempts += FailoverAttempt(
                    provider = provider,
                    model = model,
                    status = outcome.status,
                    httpCode = outcome.httpCode,
                    latencyMs = outcome.latencyMs,
                    detail = outcome.errorDetail,
                )
            }
        }

        val lastAttempt = attempts.lastOrNull { it.status != KeyStatus.NOT_SET }
        val summaryHint = buildString {
            append("All configured providers failed during First-Fill failover. ")
            when (lastAttempt?.status) {
                KeyStatus.RATE_LIMITED_429 -> append("Free-tier rate limits were hit (HTTP 429). Wait 30-60s or add a backup key in Vault.")
                KeyStatus.INVALID_KEY -> append("Verify your API keys in Vault for typos, expired tokens, or missing permissions.")
                else -> append("Check your network connection, Private DNS/VPN, or verify Model IDs in Vault.")
            }
        }

        RouteResult.Failure(
            message = "Failover exhausted across ${attempts.count { it.status != KeyStatus.NOT_SET }} active provider(s).",
            troubleshootingHint = summaryHint,
            attempts = attempts,
        )
    }

    private suspend fun executeProviderRequest(
        provider: AiProvider,
        apiKey: String,
        model: String,
        history: List<ChatMessage>,
        isPing: Boolean,
    ): ProviderCallOutcome {
        val request = buildRequest(provider, apiKey, model, history, isPing)
        val startNs = System.nanoTime()

        return try {
            val response = client.newCall(request).awaitCancellable()
            val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            response.use { resp ->
                val code = resp.code
                val rawBody = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    parseSuccessBody(provider, model, rawBody, code, latencyMs)
                } else {
                    classifyHttpError(provider, model, code, rawBody, latencyMs)
                }
            }
        } catch (e: UnknownHostException) {
            val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            ProviderCallOutcome(
                isSuccess = false,
                status = KeyStatus.NETWORK_ERROR,
                latencyMs = latencyMs,
                errorDetail = "DNS lookup failed for ${provider.displayName}",
                troubleshootingHint = "Check internet connectivity, Private DNS, or VPN settings.",
            )
        } catch (e: SocketTimeoutException) {
            val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            ProviderCallOutcome(
                isSuccess = false,
                status = KeyStatus.NETWORK_ERROR,
                latencyMs = latencyMs,
                errorDetail = "Request timed out after ${latencyMs}ms",
                troubleshootingHint = "Provider took too long to respond; auto-failover will try the next gateway.",
            )
        } catch (e: SSLException) {
            val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            ProviderCallOutcome(
                isSuccess = false,
                status = KeyStatus.NETWORK_ERROR,
                latencyMs = latencyMs,
                errorDetail = "TLS/SSL handshake failed: ${e.localizedMessage ?: "certificate error"}",
                troubleshootingHint = "Verify device date/time or disable MITM/proxy inspection.",
            )
        } catch (e: IOException) {
            val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            ProviderCallOutcome(
                isSuccess = false,
                status = KeyStatus.NETWORK_ERROR,
                latencyMs = latencyMs,
                errorDetail = e.localizedMessage ?: "Network I/O failure",
                troubleshootingHint = "Check Wi-Fi/cellular signal or firewall rules.",
            )
        }
    }

    private fun buildRequest(
        provider: AiProvider,
        apiKey: String,
        model: String,
        history: List<ChatMessage>,
        isPing: Boolean,
    ): Request {
        val systemInstruction = "You are OmniRouter AI Assistant. Provide accurate, concise answers with clean Markdown and fenced code blocks when writing code or scripts."
        return when (provider) {
            AiProvider.GEMINI -> {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
                val contents = JSONArray()
                history.forEach { msg ->
                    val geminiRole = if (msg.role == MessageRole.ASSISTANT) "model" else "user"
                    contents.put(
                        JSONObject().apply {
                            put("role", geminiRole)
                            put(
                                "parts",
                                JSONArray().put(JSONObject().put("text", msg.content)),
                            )
                        },
                    )
                }
                val payload = JSONObject().apply {
                    if (!isPing) {
                        put(
                            "systemInstruction",
                            JSONObject().put(
                                "parts",
                                JSONArray().put(JSONObject().put("text", systemInstruction)),
                            ),
                        )
                    }
                    put("contents", contents)
                    put(
                        "generationConfig",
                        JSONObject().apply {
                            put("temperature", if (isPing) 0.0 else 0.4)
                            put("maxOutputTokens", if (isPing) 12 else 2048)
                        },
                    )
                }
                Request.Builder()
                    .url(url)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("x-goog-api-key", apiKey)
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
            }

            AiProvider.NVIDIA_NIM -> {
                val url = "https://integrate.api.nvidia.com/v1/chat/completions"
                val messages = JSONArray()
                if (!isPing) {
                    messages.put(JSONObject().put("role", "system").put("content", systemInstruction))
                }
                history.forEach { msg ->
                    val role = if (msg.role == MessageRole.ASSISTANT) "assistant" else "user"
                    messages.put(JSONObject().put("role", role).put("content", msg.content))
                }
                val payload = JSONObject().apply {
                    put("model", model)
                    put("messages", messages)
                    put("temperature", if (isPing) 0.0 else 0.4)
                    put("max_tokens", if (isPing) 12 else 2048)
                    put("stream", false)
                }
                Request.Builder()
                    .url(url)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Authorization", "Bearer $apiKey")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
            }

            AiProvider.OPENROUTER -> {
                val url = "https://openrouter.ai/api/v1/chat/completions"
                val messages = JSONArray()
                if (!isPing) {
                    messages.put(JSONObject().put("role", "system").put("content", systemInstruction))
                }
                history.forEach { msg ->
                    val role = if (msg.role == MessageRole.ASSISTANT) "assistant" else "user"
                    messages.put(JSONObject().put("role", role).put("content", msg.content))
                }
                val payload = JSONObject().apply {
                    put("model", model)
                    put("messages", messages)
                    put("temperature", if (isPing) 0.0 else 0.4)
                    put("max_tokens", if (isPing) 12 else 2048)
                }
                Request.Builder()
                    .url(url)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Authorization", "Bearer $apiKey")
                    .addHeader("HTTP-Referer", "https://omnirouter.app")
                    .addHeader("X-Title", "OmniRouter Free AI Hub")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
            }
        }
    }

    private fun parseSuccessBody(
        provider: AiProvider,
        model: String,
        rawBody: String,
        code: Int,
        latencyMs: Long,
    ): ProviderCallOutcome {
        return runCatching {
            val root = JSONObject(rawBody)
            when (provider) {
                AiProvider.GEMINI -> {
                    val candidates = root.optJSONArray("candidates")
                    val first = candidates?.optJSONObject(0)
                    val parts = first?.optJSONObject("content")?.optJSONArray("parts")
                    val textBuilder = StringBuilder()
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            val partText = parts.optJSONObject(i)?.optString("text").orEmpty()
                            if (partText.isNotEmpty()) textBuilder.append(partText)
                        }
                    }
                    val usage = root.optJSONObject("usageMetadata")
                    val tokens = usage?.optInt("totalTokenCount", 0) ?: 0
                    val text = textBuilder.toString().trim()
                    if (text.isEmpty()) {
                        ProviderCallOutcome(
                            isSuccess = false,
                            status = KeyStatus.NETWORK_ERROR,
                            httpCode = code,
                            latencyMs = latencyMs,
                            errorDetail = "Empty response from Gemini ($model)",
                            troubleshootingHint = "Safety filter or empty completion; retrying next provider.",
                        )
                    } else {
                        ProviderCallOutcome(
                            isSuccess = true,
                            text = text,
                            tokensUsed = tokens.coerceAtLeast(estimateTokens(text)),
                            status = KeyStatus.ONLINE_200,
                            httpCode = code,
                            latencyMs = latencyMs,
                        )
                    }
                }

                AiProvider.NVIDIA_NIM, AiProvider.OPENROUTER -> {
                    val choices = root.optJSONArray("choices")
                    val content = choices?.optJSONObject(0)
                        ?.optJSONObject("message")
                        ?.optString("content")
                        .orEmpty()
                        .trim()
                    val usage = root.optJSONObject("usage")
                    val tokens = usage?.optInt("total_tokens", 0) ?: 0
                    if (content.isEmpty()) {
                        ProviderCallOutcome(
                            isSuccess = false,
                            status = KeyStatus.NETWORK_ERROR,
                            httpCode = code,
                            latencyMs = latencyMs,
                            errorDetail = "Empty completion from ${provider.displayName} ($model)",
                            troubleshootingHint = "Try switching or resetting the model ID in Vault.",
                        )
                    } else {
                        ProviderCallOutcome(
                            isSuccess = true,
                            text = content,
                            tokensUsed = tokens.coerceAtLeast(estimateTokens(content)),
                            status = KeyStatus.ONLINE_200,
                            httpCode = code,
                            latencyMs = latencyMs,
                        )
                    }
                }
            }
        }.getOrElse { err ->
            ProviderCallOutcome(
                isSuccess = false,
                status = KeyStatus.NETWORK_ERROR,
                httpCode = code,
                latencyMs = latencyMs,
                errorDetail = "Malformed JSON response: ${err.localizedMessage ?: "parse error"}",
                troubleshootingHint = "Unexpected API payload from ${provider.displayName}.",
            )
        }
    }

    private fun classifyHttpError(
        provider: AiProvider,
        model: String,
        code: Int,
        rawBody: String,
        latencyMs: Long,
    ): ProviderCallOutcome {
        val extractedMessage = runCatching {
            val root = JSONObject(rawBody)
            root.optJSONObject("error")?.optString("message")
                ?: root.optString("detail")
                ?: root.optString("message")
        }.getOrNull()?.takeIf { it.isNotBlank() }

        return when (code) {
            429 -> ProviderCallOutcome(
                isSuccess = false,
                status = KeyStatus.RATE_LIMITED_429,
                httpCode = code,
                latencyMs = latencyMs,
                errorDetail = extractedMessage ?: "HTTP 429 Rate Limit Exceeded",
                troubleshootingHint = "Free-tier RPM/TPM quota exhausted on ${provider.displayName}. Auto-failover shifts load to the next provider.",
            )

            401, 403 -> ProviderCallOutcome(
                isSuccess = false,
                status = KeyStatus.INVALID_KEY,
                httpCode = code,
                latencyMs = latencyMs,
                errorDetail = extractedMessage ?: "HTTP $code Unauthorized / Invalid Key",
                troubleshootingHint = "Check that your ${provider.displayName} API key is valid, active, and copied without whitespace.",
            )

            400 -> {
                val lower = (extractedMessage ?: rawBody).lowercase()
                val isKeyError = "api key" in lower || "api_key" in lower || "invalid key" in lower || "permission" in lower
                ProviderCallOutcome(
                    isSuccess = false,
                    status = if (isKeyError) KeyStatus.INVALID_KEY else KeyStatus.NETWORK_ERROR,
                    httpCode = code,
                    latencyMs = latencyMs,
                    errorDetail = extractedMessage ?: "HTTP 400 Bad Request ($model)",
                    troubleshootingHint = if (isKeyError) {
                        "Gemini rejected the API key. Regenerate a key in Google AI Studio."
                    } else {
                        "Verify Model ID '$model' is valid for ${provider.displayName}."
                    },
                )
            }

            404 -> ProviderCallOutcome(
                isSuccess = false,
                status = KeyStatus.NETWORK_ERROR,
                httpCode = code,
                latencyMs = latencyMs,
                errorDetail = extractedMessage ?: "HTTP 404 Model '$model' not found",
                troubleshootingHint = "Verify Model ID '$model' in Vault (default: ${provider.defaultModel}).",
            )

            else -> ProviderCallOutcome(
                isSuccess = false,
                status = KeyStatus.NETWORK_ERROR,
                httpCode = code,
                latencyMs = latencyMs,
                errorDetail = extractedMessage ?: "HTTP $code from ${provider.displayName}",
                troubleshootingHint = "Upstream provider returned HTTP $code. Retry or reorder providers in Vault.",
            )
        }
    }

    private fun estimateTokens(text: String): Int = (text.length / 4).coerceAtLeast(1)

    private suspend fun Call.awaitCancellable(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWith(Result.failure(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    if (cont.isActive) {
                        cont.resume(response)
                    } else {
                        response.close()
                    }
                }
            },
        )
    }

    fun shutdown() {
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }
}

package com.example.system.hardening

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * RESILIENT_NETWORK_INGEST (HEAD Probes & Byte-Offset Resume)
 *
 * - Sends lightweight HEAD requests (`curl -I` behavior) before large downloads.
 * - Checkpointed, resumable streaming downloads with `Range: bytes=<offset>-` (`wget -c` behavior).
 * - Exponential backoff retry loop for mobile network drops.
 */
class ResilientNetworkIngest(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build(),
) {

    data class HeadProbeResult(
        val url: String,
        val isReachable: Boolean,
        val httpCode: Int,
        val contentType: String?,
        val contentLength: Long,
        val etag: String?,
        val acceptsByteRanges: Boolean,
        val latencyMs: Long,
        val errorMsg: String? = null,
    )

    data class DownloadProgress(
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val percentage: Float,
        val isResumed: Boolean,
        val attempt: Int,
    )

    /**
     * Sends a lightweight HEAD request (`curl -I`) to verify endpoint availability, size, and range support.
     */
    suspend fun probeUrl(url: String): HeadProbeResult = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        val request = Request.Builder()
            .url(url)
            .head()
            .header("User-Agent", "OmniRouter-Hardened-Ingest/1.0")
            .build()

        return@withContext try {
            client.newCall(request).execute().use { response ->
                val latency = (System.nanoTime() - startNs) / 1_000_000L
                val acceptsRanges = response.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
                val length = response.header("Content-Length")?.toLongOrNull() ?: -1L
                val etag = response.header("ETag")
                val contentType = response.header("Content-Type")

                HeadProbeResult(
                    url = url,
                    isReachable = response.isSuccessful,
                    httpCode = response.code,
                    contentType = contentType,
                    contentLength = length,
                    etag = etag,
                    acceptsByteRanges = acceptsRanges,
                    latencyMs = latency,
                )
            }
        } catch (e: Exception) {
            val latency = (System.nanoTime() - startNs) / 1_000_000L
            HeadProbeResult(
                url = url,
                isReachable = false,
                httpCode = 0,
                contentType = null,
                contentLength = -1L,
                etag = null,
                acceptsByteRanges = false,
                latencyMs = latency,
                errorMsg = e.localizedMessage ?: "Network probe failure",
            )
        }
    }

    /**
     * Resumable streaming download (`wget -c`) to [destinationFile].
     * Supports resuming from partial byte offset if file exists on disk, with exponential backoff.
     */
    suspend fun downloadResumable(
        url: String,
        destinationFile: File,
        maxRetries: Int = 3,
        onProgress: (DownloadProgress) -> Unit = {},
    ): Result<File> = withContext(Dispatchers.IO) {
        destinationFile.parentFile?.mkdirs()

        var currentAttempt = 0
        var backoffMs = 1000L

        while (currentAttempt <= maxRetries) {
            currentAttempt++
            val existingLength = if (destinationFile.exists()) destinationFile.length() else 0L

            try {
                val reqBuilder = Request.Builder()
                    .url(url)
                    .header("User-Agent", "OmniRouter-Hardened-Ingest/1.0")

                if (existingLength > 0L) {
                    reqBuilder.header("Range", "bytes=$existingLength-")
                }

                client.newCall(reqBuilder.build()).execute().use { response ->
                    val code = response.code

                    // 416 Range Not Satisfiable: file might already be complete
                    if (code == 416) {
                        onProgress(
                            DownloadProgress(
                                bytesDownloaded = existingLength,
                                totalBytes = existingLength,
                                percentage = 1.0f,
                                isResumed = true,
                                attempt = currentAttempt,
                            ),
                        )
                        return@withContext Result.success(destinationFile)
                    }

                    if (!response.isSuccessful) {
                        throw IOException("HTTP $code ${response.message}")
                    }

                    val body = response.body ?: throw IOException("Empty response body")
                    val isPartial = (code == 206)
                    val responseContentLength = body.contentLength()
                    val totalExpected = if (isPartial && responseContentLength > 0L) {
                        existingLength + responseContentLength
                    } else if (responseContentLength > 0L) {
                        responseContentLength
                    } else {
                        -1L
                    }

                    val append = isPartial && existingLength > 0L
                    if (!append && destinationFile.exists()) {
                        destinationFile.delete()
                    }

                    val outputStream = FileOutputStream(destinationFile, append)
                    val buffer = ByteArray(8192)
                    var bytesReadThisSession = 0L
                    var totalRead = if (append) existingLength else 0L

                    body.byteStream().use { input ->
                        outputStream.use { output ->
                            var n: Int
                            while (input.read(buffer).also { n = it } != -1) {
                                output.write(buffer, 0, n)
                                bytesReadThisSession += n
                                totalRead += n

                                val pct = if (totalExpected > 0L) {
                                    (totalRead.toFloat() / totalExpected).coerceIn(0f, 1f)
                                } else 0f

                                onProgress(
                                    DownloadProgress(
                                        bytesDownloaded = totalRead,
                                        totalBytes = totalExpected,
                                        percentage = pct,
                                        isResumed = append,
                                        attempt = currentAttempt,
                                    ),
                                )
                            }
                            output.flush()
                        }
                    }

                    return@withContext Result.success(destinationFile)
                }
            } catch (e: Exception) {
                if (currentAttempt > maxRetries) {
                    return@withContext Result.failure(e)
                }
                delay(backoffMs)
                backoffMs = (backoffMs * 2).coerceAtMost(10_000L)
            }
        }

        return@withContext Result.failure(IOException("Download failed after $maxRetries retries"))
    }
}

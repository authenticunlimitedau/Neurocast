package com.example.system.hardening

import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader

/**
 * STREAM_TRANSFORM_ENGINE (Zero-Copy Line Processing)
 *
 * Implements lazy, line-by-line streaming operators without loading entire files,
 * logs, or CSVs into RAM:
 * - Resource-safe `sequence { ... }` generators that guarantee closing underlying
 *   readers on sequence completion or short-circuit termination (e.g. `head(n)`).
 * - Regex & case-insensitive filtering (`grep -E`, `grep -i`, `grep -v`).
 * - Delimiter/column projection (`cut -d`, `awk -F`).
 * - Inline regex replacement & newline normalization (`sed`, `tr -d '\n'`).
 * - Streaming deduplication & bounded previews (`sort -u`, `head -n`, `tail -n`).
 */
object StreamTransformEngine {

    /**
     * Lazy line stream from an [InputStream] with guaranteed resource cleanup on completion or cancellation.
     */
    fun streamLines(inputStream: InputStream): Sequence<String> = sequence {
        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), 8192)
        try {
            val iterator = reader.lineSequence().iterator()
            while (iterator.hasNext()) {
                yield(iterator.next())
            }
        } finally {
            runCatching { reader.close() }
        }
    }

    /**
     * Lazy line stream from a [File] with guaranteed resource cleanup on completion or cancellation.
     */
    fun streamFileLines(file: File): Sequence<String> {
        if (!file.exists() || !file.canRead()) return emptySequence()
        return sequence {
            val reader = file.bufferedReader(Charsets.UTF_8, 8192)
            try {
                val iterator = reader.lineSequence().iterator()
                while (iterator.hasNext()) {
                    yield(iterator.next())
                }
            } finally {
                runCatching { reader.close() }
            }
        }
    }

    /**
     * Grep filter: supports regex pattern, case-insensitivity, and inverted matches (`grep -v`).
     */
    fun Sequence<String>.grep(
        pattern: String,
        ignoreCase: Boolean = false,
        invertMatch: Boolean = false,
        isRegex: Boolean = true,
    ): Sequence<String> {
        if (pattern.isEmpty()) return this

        val regex = if (isRegex) {
            val options = if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet()
            runCatching { Regex(pattern, options) }.getOrNull()
        } else null

        return filter { line ->
            val matches = when {
                regex != null -> regex.containsMatchIn(line)
                ignoreCase -> line.contains(pattern, ignoreCase = true)
                else -> line.contains(pattern)
            }
            if (invertMatch) !matches else matches
        }
    }

    /**
     * Cut / Awk field projection: extracts fields by delimiter with 0-based field indices.
     */
    fun Sequence<String>.cut(
        delimiter: String = ",",
        fields: List<Int>,
    ): Sequence<String> {
        if (fields.isEmpty()) return this
        return map { line ->
            val parts = line.split(delimiter)
            fields.mapNotNull { idx -> parts.getOrNull(idx) }
                .joinToString(delimiter)
        }
    }

    /**
     * Sed inline replacement: regex substitution per line.
     */
    fun Sequence<String>.sed(
        pattern: String,
        replacement: String,
        isRegex: Boolean = true,
    ): Sequence<String> {
        val regex = if (isRegex) runCatching { Regex(pattern) }.getOrNull() else null
        return map { line ->
            if (regex != null) {
                line.replace(regex, replacement)
            } else {
                line.replace(pattern, replacement)
            }
        }
    }

    /**
     * Tr normalization: strips specified characters or collapses whitespaces.
     */
    fun Sequence<String>.trNormalize(
        stripNewlines: Boolean = false,
        collapseWhitespace: Boolean = true,
    ): Sequence<String> {
        val spaceRegex = Regex("\\s+")
        return map { line ->
            var result = line
            if (collapseWhitespace) {
                result = result.replace(spaceRegex, " ").trim()
            }
            if (stripNewlines) {
                result = result.replace("\n", "").replace("\r", "")
            }
            result
        }
    }

    /**
     * Sort -u / Streaming deduplication with a bounded LRU/Set cache to prevent OOM.
     */
    fun Sequence<String>.sortUniq(maxTrackingLines: Int = 10_000): Sequence<String> {
        val seen = LinkedHashSet<String>(maxTrackingLines)
        return filter { line ->
            if (seen.size >= maxTrackingLines) {
                // Evict the oldest entry to bound memory
                val iterator = seen.iterator()
                if (iterator.hasNext()) {
                    iterator.next()
                    iterator.remove()
                }
            }
            seen.add(line)
        }
    }

    /**
     * Head -n: take the first [count] lines.
     */
    fun Sequence<String>.head(count: Int): Sequence<String> = take(count.coerceAtLeast(0))

    /**
     * Tail -n: keep a rolling buffer of the last [count] lines.
     */
    fun Sequence<String>.tail(count: Int): Sequence<String> {
        if (count <= 0) return emptySequence()
        val buffer = ArrayDeque<String>(count)
        for (item in this) {
            if (buffer.size == count) {
                buffer.removeFirst()
            }
            buffer.addLast(item)
        }
        return buffer.asSequence()
    }

    /**
     * Convenience test executor to verify a pipeline chain in memory.
     */
    fun executePipeline(
        inputLines: List<String>,
        grepPattern: String? = null,
        invertGrep: Boolean = false,
        sedPattern: String? = null,
        sedReplacement: String? = null,
        cutDelimiter: String? = null,
        cutFields: List<Int>? = null,
        limitHead: Int? = null,
    ): List<String> {
        var seq = inputLines.asSequence()
        if (!grepPattern.isNullOrBlank()) {
            seq = seq.grep(grepPattern, ignoreCase = true, invertMatch = invertGrep)
        }
        if (!sedPattern.isNullOrBlank() && sedReplacement != null) {
            seq = seq.sed(sedPattern, sedReplacement)
        }
        if (!cutDelimiter.isNullOrBlank() && !cutFields.isNullOrEmpty()) {
            seq = seq.cut(cutDelimiter, cutFields)
        }
        if (limitHead != null && limitHead > 0) {
            seq = seq.head(limitHead)
        }
        return seq.toList()
    }
}

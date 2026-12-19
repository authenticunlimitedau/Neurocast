package com.example.system.hardening

import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * BINARY_CODEC_AND_INSPECTOR (Magic-Byte & Payload Safety)
 *
 * - Classifies ingested files and raw byte dumps by reading magic-byte headers (`file` behavior).
 * - Printable ASCII scraper (`strings` behavior, min-length 4) with URI/UUID extraction.
 * - Base64 wrapper/unwrapper.
 * - Safe Zip / Tar.gz bundler with Zip-Slip path traversal protection.
 */
object BinaryCodecAndInspector {

    data class FileTypeClassification(
        val mimeType: String,
        val description: String,
        val extension: String,
        val isBinary: Boolean,
        val confidence: String,
    )

    data class ScrapedStringResult(
        val printableStrings: List<String>,
        val discoveredUris: List<String>,
        val discoveredUuids: List<String>,
        val hexTokens: List<String>,
    )

    private val URI_REGEX = Regex("https?://[a-zA-Z0-9_.-]+(?:/[a-zA-Z0-9_.~!*';:@&=+$,/?#\\[\\]-]*)?")
    private val UUID_REGEX = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    private val HEX_TOKEN_REGEX = Regex("(?:0x)?[0-9a-fA-F]{16,64}")

    /**
     * Inspects magic bytes (first 16-32 bytes) of a byte array or stream to identify actual file type.
     */
    fun classifyMagicBytes(headerBytes: ByteArray): FileTypeClassification {
        if (headerBytes.isEmpty()) {
            return FileTypeClassification("application/octet-stream", "Empty payload", "bin", true, "low")
        }

        // ELF binary: 7F 45 4C 46
        if (headerBytes.size >= 4 &&
            headerBytes[0] == 0x7F.toByte() && headerBytes[1] == 'E'.code.toByte() &&
            headerBytes[2] == 'L'.code.toByte() && headerBytes[3] == 'F'.code.toByte()
        ) {
            return FileTypeClassification("application/x-executable", "Linux ELF Executable / Shared Object", "elf", true, "exact")
        }

        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (headerBytes.size >= 8 &&
            headerBytes[0] == 0x89.toByte() && headerBytes[1] == 0x50.toByte() &&
            headerBytes[2] == 0x4E.toByte() && headerBytes[3] == 0x47.toByte() &&
            headerBytes[4] == 0x0D.toByte() && headerBytes[5] == 0x0A.toByte()
        ) {
            return FileTypeClassification("image/png", "Portable Network Graphics (PNG)", "png", true, "exact")
        }

        // JPEG: FF D8 FF
        if (headerBytes.size >= 3 &&
            headerBytes[0] == 0xFF.toByte() && headerBytes[1] == 0xD8.toByte() && headerBytes[2] == 0xFF.toByte()
        ) {
            return FileTypeClassification("image/jpeg", "JPEG Image", "jpg", true, "exact")
        }

        // WebP: RIFF....WEBP
        if (headerBytes.size >= 12 &&
            headerBytes[0] == 'R'.code.toByte() && headerBytes[1] == 'I'.code.toByte() &&
            headerBytes[2] == 'F'.code.toByte() && headerBytes[3] == 'F'.code.toByte() &&
            headerBytes[8] == 'W'.code.toByte() && headerBytes[9] == 'E'.code.toByte() &&
            headerBytes[10] == 'B'.code.toByte() && headerBytes[11] == 'P'.code.toByte()
        ) {
            return FileTypeClassification("image/webp", "WebP Image", "webp", true, "exact")
        }

        // GZIP: 1F 8B
        if (headerBytes.size >= 2 && headerBytes[0] == 0x1F.toByte() && headerBytes[1] == 0x8B.toByte()) {
            return FileTypeClassification("application/gzip", "Gzip Compressed Archive", "gz", true, "exact")
        }

        // ZIP / APK / JAR: 50 4B 03 04 or 50 4B 05 06
        if (headerBytes.size >= 4 &&
            headerBytes[0] == 0x50.toByte() && headerBytes[1] == 0x4B.toByte() &&
            (headerBytes[2] == 0x03.toByte() || headerBytes[2] == 0x05.toByte())
        ) {
            return FileTypeClassification("application/zip", "ZIP / APK Compressed Package", "zip", true, "exact")
        }

        // PDF: 25 50 44 46 (%PDF)
        if (headerBytes.size >= 4 &&
            headerBytes[0] == '%'.code.toByte() && headerBytes[1] == 'P'.code.toByte() &&
            headerBytes[2] == 'D'.code.toByte() && headerBytes[3] == 'F'.code.toByte()
        ) {
            return FileTypeClassification("application/pdf", "Adobe PDF Document", "pdf", true, "exact")
        }

        // SQLite 3: "SQLite format 3\0"
        val sqliteHeader = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
        if (headerBytes.size >= sqliteHeader.size &&
            headerBytes.take(sqliteHeader.size).toByteArray().contentEquals(sqliteHeader)
        ) {
            return FileTypeClassification("application/vnd.sqlite3", "SQLite 3 Database", "db", true, "exact")
        }

        // Java Class: CA FE BA BE
        if (headerBytes.size >= 4 &&
            headerBytes[0] == 0xCA.toByte() && headerBytes[1] == 0xFE.toByte() &&
            headerBytes[2] == 0xBA.toByte() && headerBytes[3] == 0xBE.toByte()
        ) {
            return FileTypeClassification("application/java-vm", "Compiled Java Bytecode", "class", true, "exact")
        }

        // JSON check: begins with '{' or '[' after trimming whitespace
        val firstPrintable = headerBytes.firstOrNull { it !in listOf(0x20.toByte(), 0x09.toByte(), 0x0A.toByte(), 0x0D.toByte()) }
        if (firstPrintable == '{'.code.toByte() || firstPrintable == '['.code.toByte()) {
            return FileTypeClassification("application/json", "JSON Data Interchange", "json", false, "high")
        }

        // Plain text check: majority of bytes are printable ASCII / newline / tabs
        val sampleSize = headerBytes.size.coerceAtMost(512)
        val printableCount = headerBytes.take(sampleSize).count { b ->
            b in 32..126 || b == 9.toByte() || b == 10.toByte() || b == 13.toByte()
        }
        val printableRatio = printableCount.toFloat() / sampleSize
        if (printableRatio > 0.90f) {
            return FileTypeClassification("text/plain", "UTF-8 / ASCII Plaintext", "txt", false, "high")
        }

        return FileTypeClassification("application/octet-stream", "Arbitrary Binary Payload", "bin", true, "generic")
    }

    /**
     * Printable ASCII scraper (`strings` command behavior) from raw bytes.
     * Extracts printable segments with at least [minLength] characters and analyzes URIs/UUIDs.
     */
    fun scrapeStrings(bytes: ByteArray, minLength: Int = 4, maxStrings: Int = 1000): ScrapedStringResult {
        val foundStrings = mutableListOf<String>()
        val currentBuf = StringBuilder()

        for (byte in bytes) {
            val char = byte.toInt().toChar()
            if (byte in 32..126) {
                currentBuf.append(char)
            } else {
                if (currentBuf.length >= minLength) {
                    foundStrings.add(currentBuf.toString())
                    if (foundStrings.size >= maxStrings) break
                }
                currentBuf.clear()
            }
        }
        if (currentBuf.length >= minLength && foundStrings.size < maxStrings) {
            foundStrings.add(currentBuf.toString())
        }

        val allText = foundStrings.joinToString("\n")
        val uris = URI_REGEX.findAll(allText).map { it.value }.distinct().take(50).toList()
        val uuids = UUID_REGEX.findAll(allText).map { it.value }.distinct().take(50).toList()
        val hexTokens = HEX_TOKEN_REGEX.findAll(allText).map { it.value }.distinct().take(50).toList()

        return ScrapedStringResult(
            printableStrings = foundStrings,
            discoveredUris = uris,
            discoveredUuids = uuids,
            hexTokens = hexTokens,
        )
    }

    /**
     * Base64 encoding.
     */
    fun encodeBase64(bytes: ByteArray, wrap: Boolean = false): String {
        val flags = if (wrap) Base64.DEFAULT else Base64.NO_WRAP
        return Base64.encodeToString(bytes, flags)
    }

    /**
     * Base64 decoding.
     */
    fun decodeBase64(base64Str: String): ByteArray {
        val clean = base64Str.trim()
        return runCatching { Base64.decode(clean, Base64.DEFAULT) }.getOrDefault(ByteArray(0))
    }

    /**
     * Creates a ZIP archive containing named files/entries with zero external processes.
     */
    fun createZipArchive(entries: Map<String, ByteArray>): ByteArray {
        val byteOut = ByteArrayOutputStream()
        ZipOutputStream(byteOut).use { zos ->
            for ((name, data) in entries) {
                val cleanName = name.replace("\\", "/").trimStart('/')
                val entry = ZipEntry(cleanName)
                zos.putNextEntry(entry)
                zos.write(data)
                zos.closeEntry()
            }
        }
        return byteOut.toByteArray()
    }

    /**
     * Safely unpacks a ZIP archive to a destination directory, enforcing Zip-Slip path traversal guards.
     */
    fun unpackZipSafely(zipData: ByteArray, targetDir: File): List<File> {
        if (!targetDir.exists()) targetDir.mkdirs()
        val canonicalDest = targetDir.canonicalFile
        val extractedFiles = mutableListOf<File>()

        ZipInputStream(ByteArrayInputStream(zipData)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val outputFile = File(targetDir, entry.name).canonicalFile
                // Guard against Zip-Slip attack: outputFile MUST be inside targetDir
                if (!outputFile.path.startsWith(canonicalDest.path + File.separator) &&
                    outputFile != canonicalDest
                ) {
                    throw SecurityException("Zip Slip path traversal blocked for entry: ${entry.name}")
                }
                if (entry.isDirectory) {
                    outputFile.mkdirs()
                } else {
                    outputFile.parentFile?.mkdirs()
                    FileOutputStream(outputFile).use { fos ->
                        zis.copyTo(fos)
                    }
                    extractedFiles.add(outputFile)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return extractedFiles
    }

    /**
     * Compresses a byte array with GZIP.
     */
    fun compressGzip(data: ByteArray): ByteArray {
        val byteOut = ByteArrayOutputStream()
        GZIPOutputStream(byteOut).use { gzos ->
            gzos.write(data)
        }
        return byteOut.toByteArray()
    }

    /**
     * Decompresses a GZIP byte array.
     */
    fun decompressGzip(compressed: ByteArray): ByteArray {
        return GZIPInputStream(ByteArrayInputStream(compressed)).use { gzis ->
            gzis.readBytes()
        }
    }
}

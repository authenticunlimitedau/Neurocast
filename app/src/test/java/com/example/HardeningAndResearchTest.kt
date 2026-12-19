package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.system.hardening.BinaryCodecAndInspector
import com.example.system.hardening.ModularDagAndReplayBuffer
import com.example.system.hardening.PreflightResourceGuards
import com.example.system.hardening.StreamTransformEngine
import com.example.system.hardening.StreamTransformEngine.cut
import com.example.system.hardening.StreamTransformEngine.grep
import com.example.system.hardening.StreamTransformEngine.head
import com.example.system.hardening.StreamTransformEngine.sed
import com.example.system.hardening.StreamTransformEngine.sortUniq
import com.example.system.hardening.StreamTransformEngine.tail
import com.example.system.research.BreakthroughCategory
import com.example.system.research.BreakthroughFinding
import com.example.system.research.SandboxValidationStatus
import com.example.system.research.SelfHealingSandbox
import com.example.domain.model.AiProvider
import com.example.domain.model.KeyStatus
import com.example.domain.model.ProviderTelemetry
import com.example.domain.model.VaultConfig
import com.example.system.hardening.MeshCastEngine
import com.example.system.research.AutonomousAssistanceEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HardeningAndResearchTest {

    @Test
    fun testStreamTransformEngineGrepAndCut() {
        val input = sequenceOf(
            "timestamp:2026-03-01|level:ERROR|msg:Gateway 429 rate limit hit",
            "timestamp:2026-03-01|level:INFO|msg:Gemini key verified 200",
            "timestamp:2026-03-01|level:ERROR|msg:Socket timeout connecting to NIM",
            "timestamp:2026-03-01|level:DEBUG|msg:Parsing payload stream"
        )

        // Filter ERROR lines
        val errorLines = input.grep(pattern = "ERROR").toList()
        assertEquals(2, errorLines.size)

        // Invert grep (non-ERROR)
        val nonErrorLines = input.grep(pattern = "ERROR", invertMatch = true).toList()
        assertEquals(2, nonErrorLines.size)

        // Delimiter cut: extract field 2 (msg) with delimiter "|"
        val cutFields = sequenceOf(errorLines[0]).cut(delimiter = "|", fields = listOf(2)).toList()
        assertEquals(listOf("msg:Gateway 429 rate limit hit"), cutFields)
    }

    @Test
    fun testStreamTransformEngineSedAndSortUniq() {
        val input = sequenceOf(
            "Alpha Provider",
            "Beta Provider",
            "Alpha Provider",
            "Gamma Provider",
            "Beta Provider"
        )

        // Inline regex replace
        val sedOutput = input.sed(pattern = "Provider", replacement = "Endpoint").toList()
        assertEquals("Alpha Endpoint", sedOutput[0])

        // Deduplication
        val uniq = input.sortUniq().toList()
        assertEquals(listOf("Alpha Provider", "Beta Provider", "Gamma Provider"), uniq)

        // Tail and Head
        val tailTwo = input.tail(2).toList()
        assertEquals(2, tailTwo.size)
        assertEquals("Gamma Provider", tailTwo[0])
        assertEquals("Beta Provider", tailTwo[1])

        val headTwo = input.head(2).toList()
        assertEquals(listOf("Alpha Provider", "Beta Provider"), headTwo)

        // Pipeline execution test
        val pipelineResult = StreamTransformEngine.executePipeline(
            inputLines = listOf("WARN: Alpha", "ERROR: Beta", "INFO: Gamma"),
            grepPattern = "ERROR",
            sedPattern = "ERROR: ",
            sedReplacement = ""
        )
        assertEquals(listOf("Beta"), pipelineResult)
    }

    @Test
    fun testBinaryCodecClassificationAndScraping() {
        // PNG header magic bytes
        val pngBytes = byteArrayOf(
            0x89.toByte(), 0x50.toByte(), 0x4E.toByte(), 0x47.toByte(),
            0x0D.toByte(), 0x0A.toByte(), 0x1A.toByte(), 0x0A.toByte()
        )
        val pngType = BinaryCodecAndInspector.classifyMagicBytes(pngBytes)
        assertEquals("image/png", pngType.mimeType)

        // ELF binary magic bytes
        val elfBytes = byteArrayOf(0x7F.toByte(), 0x45.toByte(), 0x4C.toByte(), 0x46.toByte(), 0x02.toByte())
        val elfType = BinaryCodecAndInspector.classifyMagicBytes(elfBytes)
        assertEquals("application/x-executable", elfType.mimeType)

        // Printable ASCII strings scraper with URI and UUID detection
        val rawDump = ("BINARY\u0000\u0001\u0002" +
                "https://generativelanguage.googleapis.com/v1beta " +
                "\u0000\u0003" +
                "123e4567-e89b-12d3-a456-426614174000" +
                "\u0000GARBAGE").toByteArray(Charsets.ISO_8859_1)

        val scraped = BinaryCodecAndInspector.scrapeStrings(rawDump, minLength = 4)
        assertTrue(scraped.printableStrings.isNotEmpty())
        assertTrue(scraped.discoveredUris.any { it.contains("googleapis.com") })
        assertTrue(scraped.discoveredUuids.contains("123e4567-e89b-12d3-a456-426614174000"))
    }

    @Test
    fun testBase64AndZipRoundtrip() {
        val originalText = "OmniRouter Native Systems Hardening"
        val encoded = BinaryCodecAndInspector.encodeBase64(originalText.toByteArray(Charsets.UTF_8))
        val decoded = String(BinaryCodecAndInspector.decodeBase64(encoded), Charsets.UTF_8)
        assertEquals(originalText, decoded)

        // Archive creation and safe unpacking
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testEntries = mapOf(
            "test_file.txt" to "Resilient Zero-Copy Archiving".toByteArray(Charsets.UTF_8)
        )

        val zipBytes = BinaryCodecAndInspector.createZipArchive(testEntries)
        assertTrue(zipBytes.isNotEmpty())

        val extractDir = File(context.cacheDir, "test_extract_dir")
        extractDir.mkdirs()
        val extractedFiles = BinaryCodecAndInspector.unpackZipSafely(zipBytes, extractDir)
        assertEquals(1, extractedFiles.size)
        assertEquals("Resilient Zero-Copy Archiving", extractedFiles[0].readText())

        // Cleanup
        extractDir.deleteRecursively()
    }

    @Test
    fun testPreflightResourceGuards() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val report = PreflightResourceGuards.checkDiskSpace(context.cacheDir)
        assertNotNull(report)
        assertTrue(report.isSafe)
        assertTrue(report.availableBytes > 0)

        // Large payload threshold check (10MB)
        assertFalse(PreflightResourceGuards.isLargePayload(5 * 1024 * 1024))
        assertTrue(PreflightResourceGuards.isLargePayload(15 * 1024 * 1024))

        // Port probe test
        val portResult = PreflightResourceGuards.verifyOrFindFreePort(desiredPort = 8080)
        assertTrue(portResult.assignedPort > 0)
    }

    @Test
    fun testModularDagAndReplayBuffer() {
        val buffer = ModularDagAndReplayBuffer.ReplayRingBuffer(capacity = 3)
        assertEquals(0, buffer.getHistory().size)

        buffer.push(actionType = "QUERY_GEMINI", label = "Gemini", payload = "Ping Gemini 2.5 Flash")
        buffer.push(actionType = "TEST_KEYS", label = "Vault", payload = "Ping all vault endpoints")
        buffer.push(actionType = "GENERATE_PROPOSAL", label = "Toolkit", payload = "Create Upwork Gig")

        assertEquals(3, buffer.getHistory().size)
        assertEquals("GENERATE_PROPOSAL", buffer.getLastAction()?.actionType)

        // Exceeding capacity should evict oldest (QUERY_GEMINI)
        buffer.push(actionType = "SCOUR_RESEARCH", label = "Settings", payload = "Autonomous update search")
        assertEquals(3, buffer.getHistory().size)
        val historyTypes = buffer.getHistory().map { it.actionType }
        // History is returned reversed (most recent first)
        assertEquals(listOf("SCOUR_RESEARCH", "GENERATE_PROPOSAL", "TEST_KEYS"), historyTypes)
        assertEquals("SCOUR_RESEARCH", buffer.getLastAction()?.actionType)
    }

    @Test
    fun testSelfHealingSandboxAndSnapshot() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sandbox = SelfHealingSandbox(context)

        val knownGoodConfig = "{\"geminiKey\":\"masked\",\"order\":[\"gemini\",\"nim\",\"openrouter\"]}"
        val snapshot = sandbox.snapshotState(
            serializedConfig = knownGoodConfig,
            ruleCount = 1
        )

        // Integrity verification: checksum should match 64 hex characters (SHA-256)
        assertEquals(64, snapshot.sha256Checksum.length)

        // Valid JSON config breakthrough
        val validFindingJson = """
            {
                "rule_id": "rule_opt_routing_01",
                "target_engine": "AI_ROUTING",
                "rule_type": "FAILOVER_OPTIMIZATION",
                "parameters": {
                    "max_tokens": 4096,
                    "timeout_ms": 3000
                },
                "requires_recompile": false
            }
        """.trimIndent()

        val evalReport = sandbox.evaluateCandidateRule(
            candidateJson = validFindingJson,
            currentKnownGoodConfig = knownGoodConfig
        )
        assertTrue(evalReport.isSuccess)
        assertEquals(SandboxValidationStatus.VERIFIED_AND_APPLIED, evalReport.status)
        assertFalse(evalReport.rollbackPerformed)

        // Corrupted JSON config breakthrough (should trigger dry-run schema failure & rollback)
        val invalidFindingJson = "NOT_A_VALID_JSON_OBJECT{{{"

        val corruptReport = sandbox.evaluateCandidateRule(
            candidateJson = invalidFindingJson,
            currentKnownGoodConfig = knownGoodConfig
        )
        assertFalse(corruptReport.isSuccess)
        assertEquals(SandboxValidationStatus.PURGED_AND_REVERTED, corruptReport.status)
        assertTrue(corruptReport.rollbackPerformed)

        // Patch prompt generation for AI Studio
        val sampleFinding = BreakthroughFinding(
            id = "upgrade_01",
            title = "Zero-Copy Line Ingest",
            sourceName = "GitHub",
            sourceUrl = "https://github.com/trending",
            category = BreakthroughCategory.STREAMING_IO,
            summary = "Stream transforms without RAM pressure",
            technicalDetails = "Uses Sequence lazy evaluation",
            declarativeRuleJson = validFindingJson,
            status = SandboxValidationStatus.VERIFIED_AND_APPLIED
        )
        val patchPrompt = sandbox.generateAiStudioPatchPrompt(listOf(sampleFinding))
        assertTrue(patchPrompt.contains("OMNIROUTER SYSTEM UPGRADE DIRECTIVE"))
        assertTrue(patchPrompt.contains("Zero-Copy Line Ingest"))
    }

    @Test
    fun testMeshCastEngineYouTubeParserAndIntents() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = MeshCastEngine(context)

        // Parse YouTube standard watch URL
        val id1 = engine.parseYouTubeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        assertEquals("dQw4w9WgXcQ", id1)

        // Parse youtu.be short URL
        val id2 = engine.parseYouTubeVideoId("https://youtu.be/dQw4w9WgXcQ?si=abcdef")
        assertEquals("dQw4w9WgXcQ", id2)

        // Parse raw video ID
        val id3 = engine.parseYouTubeVideoId("dQw4w9WgXcQ")
        assertEquals("dQw4w9WgXcQ", id3)

        // Non-YouTube URL should return null
        val id4 = engine.parseYouTubeVideoId("https://example.com/video.mp4")
        assertEquals(null, id4)

        // Intent creation check
        val mp4Intent = engine.createMediaStreamIntent("https://example.com/stream.mp4")
        assertEquals("video/mp4", mp4Intent.type)
        assertEquals("https://example.com/stream.mp4", mp4Intent.dataString)

        val hlsIntent = engine.createMediaStreamIntent("https://example.com/live.m3u8")
        assertEquals("application/x-mpegURL", hlsIntent.type)
    }

    @Test
    fun testAutonomousAssistanceEngineStruggleDetection() {
        val engine = AutonomousAssistanceEngine()

        // 1. Missing keys in vault detection
        val emptyConfig = VaultConfig()
        val emptyTelemetry = emptyMap<AiProvider, ProviderTelemetry>()
        val help1 = engine.detectUserStruggle(emptyConfig, emptyTelemetry)
        assertNotNull(help1)
        assertEquals(AutonomousAssistanceEngine.StruggleType.MISSING_KEYS, help1?.type)
        assertEquals("OPEN_VAULT", help1?.actionId)

        // 2. Consecutive failures with rate limit detection
        val configWithKey = VaultConfig(geminiKey = "valid_key")
        engine.recordFailure()
        engine.recordFailure()
        val rateLimitedTelemetry = mapOf(
            AiProvider.GEMINI to ProviderTelemetry(status = KeyStatus.RATE_LIMITED_429)
        )
        val help2 = engine.detectUserStruggle(configWithKey, rateLimitedTelemetry)
        assertNotNull(help2)
        assertEquals(AutonomousAssistanceEngine.StruggleType.CONSECUTIVE_ERRORS, help2?.type)
        assertEquals("AUTO_OPTIMIZE_REORDER", help2?.actionId)

        // Reset failures on success
        engine.recordSuccess()

        // 3. Predictive usage ceiling detection (10+ calls in 60s window)
        repeat(11) {
            engine.recordRequestAttempt(tokens = 150)
        }
        val help3 = engine.detectUserStruggle(configWithKey, emptyMap())
        assertNotNull(help3)
        assertEquals(AutonomousAssistanceEngine.StruggleType.RATE_LIMIT_PREDICTED, help3?.type)
        assertEquals("AUTO_OPTIMIZE_REORDER", help3?.actionId)
    }
}


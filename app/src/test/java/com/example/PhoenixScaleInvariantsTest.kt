package com.example

import com.example.system.phoenix.PhoenixAbEngine
import com.example.system.phoenix.QuotaGateStatus
import com.example.system.phoenix.SecretSanitizer
import com.example.system.phoenix.WorkspaceQuotaManager
import com.example.system.phoenix.WorkspaceQuotaState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoenixScaleInvariantsTest {

    @Test
    fun secretSanitizerStripsKeysTokensEinsAndPrivatePaths() {
        val fakeGemini = "AIza" + "SyNeurocastCanaryKey1234567890"
        val raw = """
            API=$fakeGemini
            Authorization: Bearer tok_secret_abc123
            PrivateKey = c2VjcmV0V2lyZUd1YXJkS2V5MTIzNDU2Nzg5MA==
            EIN: 12-3456789
            Path: /data/user/0/com.aistudio.omnirouter.cnsqst/files/vault.json
        """.trimIndent()

        val outcome = SecretSanitizer.sanitize(raw)
        assertTrue(outcome.redactionCount >= 5)
        assertFalse(outcome.sanitized.contains(fakeGemini))
        assertFalse(outcome.sanitized.contains("tok_secret_abc123"))
        assertFalse(outcome.sanitized.contains("12-3456789"))
        assertFalse(outcome.sanitized.contains("/data/user/0/"))
    }

    @Test
    fun quotaGateWarnsAt80BlocksAt100AndClearsScratch() {
        val cap = 100L * 1024L * 1024L
        val warnState = WorkspaceQuotaState(
            quotaCapBytes = cap,
            tempScratchBytes = 85L * 1024L * 1024L,
        )
        val warnEval = WorkspaceQuotaManager.evaluate(warnState)
        assertEquals(QuotaGateStatus.WARN_80, warnEval.status)
        assertTrue(warnEval.canWrite)

        val blockedState = warnState.copy(tempScratchBytes = 100L * 1024L * 1024L)
        val blockedEval = WorkspaceQuotaManager.evaluate(blockedState)
        assertEquals(QuotaGateStatus.BLOCKED_100, blockedEval.status)
        assertFalse(blockedEval.canWrite)

        val cleared = WorkspaceQuotaManager.clearTempScratch(blockedState)
        val okEval = WorkspaceQuotaManager.evaluate(cleared)
        assertEquals(QuotaGateStatus.OK, okEval.status)
        assertTrue(okEval.canWrite)
    }

    @Test
    fun phoenixAbSlotEnforcesHardStopAutoFallbackAndRollback() {
        val quota = WorkspaceQuotaState()
        val initial = PhoenixAbEngine.createInitial()

        // 1. Leaked secret in slot_b must fail diagnostics and auto-fallback to slot_a
        val leakedKey = "AIza" + "SyLeakedCandidate123456789012"
        val (stagedBad, _) = PhoenixAbEngine.stageIntoSlotB(
            state = initial,
            profileId = "neurocast-core",
            label = "Bad Candidate",
            settingsJson = """{"apiKey":"$leakedKey"}""",
            pluginIds = listOf("omni-router"),
            quotaState = quota,
        )
        val (diagBad, reportBad) = PhoenixAbEngine.runDiagnostics(stagedBad, quota)
        assertFalse(reportBad.allPassed)
        val (afterBadPromote, okBad, _) = PhoenixAbEngine.promoteWithApproval(diagBad, userApproved = true)
        assertFalse(okBad)
        assertNull(afterBadPromote.slotB)
        assertEquals(1, afterBadPromote.slotA.version)

        // 2. Clean candidate requires explicit userApproved = true (Hard-Stop)
        val (stagedGood, _) = PhoenixAbEngine.stageIntoSlotB(
            state = initial,
            profileId = "neurocast-core",
            label = "Clean Candidate",
            settingsJson = """{"preset":"neurocast-core","safeMode":true}""",
            pluginIds = listOf("omni-router", "spatial-presence"),
            quotaState = quota,
        )
        val (diagGood, reportGood) = PhoenixAbEngine.runDiagnostics(stagedGood, quota)
        assertTrue(reportGood.allPassed)

        val (_, blockedNoApproval, _) = PhoenixAbEngine.promoteWithApproval(diagGood, userApproved = false)
        assertFalse(blockedNoApproval)

        val (promoted, okGood, _) = PhoenixAbEngine.promoteWithApproval(diagGood, userApproved = true)
        assertTrue(okGood)
        assertEquals(2, promoted.slotA.version)
        assertNotNull(promoted.previousActive)

        // 3. Manual Roll Back restores v1
        val (rolledBack, okRollback, _) = PhoenixAbEngine.rollBackToPrevious(promoted)
        assertTrue(okRollback)
        assertEquals(1, rolledBack.slotA.version)
    }
}

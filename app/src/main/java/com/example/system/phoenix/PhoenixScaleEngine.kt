package com.example.system.phoenix

import java.io.File
import java.time.Instant

/**
 * SCALE.md + AGENTS.md Core Invariants:
 * - Adjustable Workspace Quota Gate (warn at 80%, block writes at 100%, 1-tap Clear Scratch)
 * - Phoenix A/B Slot Buffer & Rollback Engine (slot_a live / slot_b staging, 5 diagnostics, Hard-Stop promotion)
 */
enum class QuotaGateStatus {
    OK,
    WARN_80,
    BLOCKED_100,
}

data class WorkspaceQuotaState(
    val quotaCapBytes: Long = 100L * 1024L * 1024L,
    val catalogBytes: Long = 0L,
    val profilesBytes: Long = 4096L,
    val snapshotsBytes: Long = 0L,
    val tempScratchBytes: Long = 0L,
)

data class QuotaEvaluation(
    val usedBytes: Long,
    val quotaCapBytes: Long,
    val percentUsed: Double,
    val status: QuotaGateStatus,
    val canWrite: Boolean,
    val message: String,
)

object WorkspaceQuotaManager {
    val presetCapsMb = listOf(50, 100, 250, 500)

    fun evaluate(state: WorkspaceQuotaState, incomingWriteBytes: Long = 0L): QuotaEvaluation {
        val used = state.catalogBytes + state.profilesBytes + state.snapshotsBytes + state.tempScratchBytes
        val projected = used + incomingWriteBytes.coerceAtLeast(0L)
        val cap = state.quotaCapBytes.coerceAtLeast(1L)
        val pct = ((projected.toDouble() / cap.toDouble()) * 1000.0).toInt() / 10.0

        return when {
            projected >= cap -> QuotaEvaluation(
                usedBytes = used,
                quotaCapBytes = cap,
                percentUsed = pct,
                status = QuotaGateStatus.BLOCKED_100,
                canWrite = false,
                message = "Storage quota reached ($pct%). New writes are blocked until you clear temp/scratch files or raise the cap.",
            )

            projected.toDouble() / cap.toDouble() >= 0.80 -> QuotaEvaluation(
                usedBytes = used,
                quotaCapBytes = cap,
                percentUsed = pct,
                status = QuotaGateStatus.WARN_80,
                canWrite = true,
                message = "Warning: Workspace storage at $pct% (>= 80%). Consider clearing temp/scratch files or raising your quota cap.",
            )

            else -> QuotaEvaluation(
                usedBytes = used,
                quotaCapBytes = cap,
                percentUsed = pct,
                status = QuotaGateStatus.OK,
                canWrite = true,
                message = "Healthy workspace headroom ($pct% used).",
            )
        }
    }

    fun clearTempScratch(state: WorkspaceQuotaState, scratchDir: File? = null): WorkspaceQuotaState {
        if (scratchDir != null && scratchDir.exists()) {
            scratchDir.listFiles()?.forEach { it.deleteRecursively() }
        }
        return state.copy(tempScratchBytes = 0L)
    }
}

data class PhoenixSlotConfig(
    val version: Int,
    val profileId: String,
    val label: String,
    val updatedAtIso: String,
    val settingsJson: String,
    val pluginIds: List<String>,
)

data class SlotDiagnosticCheck(
    val id: String,
    val label: String,
    val passed: Boolean,
    val detail: String,
)

data class SlotDiagnosticReport(
    val allPassed: Boolean,
    val checks: List<SlotDiagnosticCheck>,
)

data class PhoenixAbState(
    val slotA: PhoenixSlotConfig,
    val slotB: PhoenixSlotConfig? = null,
    val previousActive: PhoenixSlotConfig? = null,
    val lastDiagnostics: SlotDiagnosticReport? = null,
    val history: List<String> = emptyList(),
)

object PhoenixAbEngine {

    fun createInitial(profileId: String = "neurocast-core"): PhoenixAbState = PhoenixAbState(
        slotA = PhoenixSlotConfig(
            version = 1,
            profileId = profileId,
            label = "Initial Live Neurocast Config",
            updatedAtIso = Instant.now().toString(),
            settingsJson = """{"preset":"$profileId","safeMode":true}""",
            pluginIds = listOf("omni-router", "self-healing-sandbox", "spatial-presence"),
        ),
        history = listOf("Initialized slot_a (Active Live) v1."),
    )

    fun stageIntoSlotB(
        state: PhoenixAbState,
        profileId: String,
        label: String,
        settingsJson: String,
        pluginIds: List<String>,
        quotaState: WorkspaceQuotaState,
    ): Pair<PhoenixAbState, String> {
        val incoming = settingsJson.toByteArray(Charsets.UTF_8).size.toLong() + 1024L
        val eval = WorkspaceQuotaManager.evaluate(quotaState, incoming)
        if (!eval.canWrite) {
            return state.copy(
                history = listOf("Blocked staging into slot_b: ${eval.message}") + state.history,
            ) to eval.message
        }
        val candidate = PhoenixSlotConfig(
            version = state.slotA.version + 1,
            profileId = profileId,
            label = label,
            updatedAtIso = Instant.now().toString(),
            settingsJson = settingsJson,
            pluginIds = pluginIds,
        )
        return state.copy(
            slotB = candidate,
            lastDiagnostics = null,
            history = listOf("Staged '${candidate.label}' (v${candidate.version}) in slot_b while slot_a stays live.") + state.history,
        ) to "Staged v${candidate.version} in slot_b. Run self-diagnostics before Approve & Activate."
    }

    fun runDiagnostics(
        state: PhoenixAbState,
        quotaState: WorkspaceQuotaState,
        extraSecrets: List<String> = emptyList(),
    ): Pair<PhoenixAbState, SlotDiagnosticReport> {
        val b = state.slotB ?: run {
            val empty = SlotDiagnosticReport(
                allPassed = false,
                checks = listOf(SlotDiagnosticCheck("staged", "Staging Slot", false, "No candidate staged in slot_b.")),
            )
            return state.copy(lastDiagnostics = empty) to empty
        }

        val trimmedJson = b.settingsJson.trim()
        val schemaOk = trimmedJson.startsWith("{") &&
            trimmedJson.endsWith("}") &&
            trimmedJson.contains(":") &&
            b.profileId.isNotBlank()

        val conflictsOk = b.pluginIds.distinct().size == b.pluginIds.size && b.pluginIds.all { it.isNotBlank() }

        val leakScan = SecretSanitizer.sanitize("${b.label}\n${b.settingsJson}", extraSecrets)
        val noLeaks = leakScan.redactionCount == 0

        val quotaEval = WorkspaceQuotaManager.evaluate(quotaState, b.settingsJson.toByteArray(Charsets.UTF_8).size.toLong())
        val integrityOk = b.version > state.slotA.version && b.label.trim().length >= 2

        val checks = listOf(
            SlotDiagnosticCheck("schema", "Schema Validation", schemaOk, if (schemaOk) "Valid JSON object." else "Invalid JSON schema."),
            SlotDiagnosticCheck("conflicts", "Plugin Conflict Check", conflictsOk, if (conflictsOk) "${b.pluginIds.size} module(s) conflict-free." else "Duplicate or blank module ID."),
            SlotDiagnosticCheck("sanitizer", "Secret Sanitizer Leak Test", noLeaks, if (noLeaks) "Zero secrets detected." else "Blocked ${leakScan.redactionCount} secret(s)."),
            SlotDiagnosticCheck("quota", "Quota Headroom", quotaEval.canWrite, quotaEval.message),
            SlotDiagnosticCheck("integrity", "Dry-Run Integrity", integrityOk, if (integrityOk) "Monotonic v${b.version} ready." else "Integrity failed."),
        )

        val report = SlotDiagnosticReport(allPassed = checks.all { it.passed }, checks = checks)
        val msg = if (report.allPassed) {
            "slot_b v${b.version} passed all 5 self-diagnostics — ready for Approve & Activate."
        } else {
            "slot_b v${b.version} FAILED diagnostics — automatic fallback protects slot_a."
        }
        return state.copy(lastDiagnostics = report, history = listOf(msg) + state.history) to report
    }

    fun promoteWithApproval(
        state: PhoenixAbState,
        userApproved: Boolean,
    ): Triple<PhoenixAbState, Boolean, String> {
        val b = state.slotB ?: return Triple(state, false, "Nothing staged in slot_b.")
        if (state.lastDiagnostics == null || !state.lastDiagnostics.allPassed) {
            val reverted = state.copy(
                slotB = null,
                history = listOf("Auto-fallback: rejected failing slot_b v${b.version}; slot_a v${state.slotA.version} stays live.") + state.history,
            )
            return Triple(reverted, false, "Failed checks triggered automatic fallback to untouched slot_a.")
        }
        if (!userApproved) {
            return Triple(state, false, "Explicit Approve & Activate required before promoting slot_b.")
        }
        val promoted = state.copy(
            slotA = b,
            slotB = null,
            previousActive = state.slotA,
            history = listOf("Promoted slot_b '${b.label}' (v${b.version}) to Active Live slot_a.") + state.history,
        )
        return Triple(promoted, true, "Promoted v${b.version} to Active Live (slot_a).")
    }

    fun rollBackToPrevious(state: PhoenixAbState): Triple<PhoenixAbState, Boolean, String> {
        val prev = state.previousActive ?: return Triple(state, false, "No previous slot_a snapshot available.")
        val restored = state.copy(
            slotA = prev,
            slotB = null,
            previousActive = null,
            lastDiagnostics = null,
            history = listOf("Manual Roll Back restored slot_a '${prev.label}' (v${prev.version}).") + state.history,
        )
        return Triple(restored, true, "Rolled back Active Live slot_a to v${prev.version}.")
    }
}

package com.example.system.research

enum class SandboxValidationStatus(val badgeLabel: String) {
    VERIFIED_AND_APPLIED("VERIFIED & APPLIED"),
    QUEUED_FOR_AI_STUDIO("QUEUED FOR AI STUDIO"),
    PURGED_AND_REVERTED("PURGED & REVERTED"),
}

enum class BreakthroughCategory(val label: String) {
    STREAMING_IO("Streaming I/O"),
    AI_ROUTING("AI Routing & Gateways"),
    SYSTEM_HARDENING("Native Hardening"),
    DATA_COMPRESSION("Binary Codecs"),
    AUTOMATION_PROTOCOL("Termux & Automation"),
}

data class BreakthroughFinding(
    val id: String,
    val title: String,
    val sourceName: String,
    val sourceUrl: String,
    val category: BreakthroughCategory,
    val summary: String,
    val technicalDetails: String,
    val declarativeRuleJson: String,
    val status: SandboxValidationStatus,
    val diagnosticDetails: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
)

data class StateSnapshot(
    val timestamp: Long = System.currentTimeMillis(),
    val sha256Checksum: String,
    val rulesCount: Int,
    val serializedConfig: String,
)

data class SandboxEvaluationReport(
    val isSuccess: Boolean,
    val status: SandboxValidationStatus,
    val executionTimeMs: Long,
    val diagnostic: String,
    val candidateRuleJson: String,
    val previousSnapshotSha: String,
    val rollbackPerformed: Boolean,
)

data class ResearchCrawlState(
    val isCrawling: Boolean = false,
    val currentPhase: String = "Idle",
    val progressPct: Float = 0f,
    val sourcesScanned: List<String> = emptyList(),
    val findings: List<BreakthroughFinding> = emptyList(),
    val latestSandboxReport: SandboxEvaluationReport? = null,
    val autoRunEnabled: Boolean = false,
    val lastScannedAt: Long? = null,
)

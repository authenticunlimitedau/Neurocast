package com.example.system.research

import com.example.domain.model.AiProvider
import com.example.domain.model.KeyStatus
import com.example.domain.model.ProviderTelemetry
import com.example.domain.model.VaultConfig

/**
 * AUTONOMOUS_ASSISTANCE_ENGINE
 *
 * Provides autonomous self-optimization:
 * - Predictive Usage Monitoring: Calculates request velocity, token velocity, and tracks free-tier rate limit limits.
 * - User Struggle Detection: Detects consecutive failures, missing keys, repeated cancellations, or network drops.
 * - Interactive Guided Help: Formulates actionable one-tap remedies surfaced in a floating visionOS-style HUD overlay.
 */
class AutonomousAssistanceEngine {

    enum class StruggleType(val title: String, val badge: String) {
        MISSING_KEYS("No API Keys Stored", "Setup Required"),
        RATE_LIMIT_PREDICTED("Rate Limit Approaching (RPM/TPM)", "Auto-Optimization"),
        CONSECUTIVE_ERRORS("Sequential Provider Failures", "Self-Healing"),
        CAST_DISCONNECTED("Wireless Display Unreachable", "Mesh Guidance"),
        IDLE_ASSISTANCE("Guided Prompt Assistant", "Proactive Hint"),
    }

    data class GuidedHelpRecommendation(
        val type: StruggleType,
        val message: String,
        val primaryActionLabel: String,
        val actionId: String,
        val secondaryActionLabel: String? = null,
        val secondaryActionId: String? = null,
    )

    private var consecutiveFailureCount = 0
    private var lastRequestTimestamps = mutableListOf<Long>()
    private var lastObservedTokens = mutableListOf<Int>()

    fun recordRequestAttempt(tokens: Int) {
        val now = System.currentTimeMillis()
        lastRequestTimestamps.add(now)
        lastObservedTokens.add(tokens)
        // Keep window of last 60 seconds
        val cutoff = now - 60_000L
        while (lastRequestTimestamps.isNotEmpty() && lastRequestTimestamps.first() < cutoff) {
            lastRequestTimestamps.removeAt(0)
            if (lastObservedTokens.isNotEmpty()) lastObservedTokens.removeAt(0)
        }
    }

    fun recordSuccess() {
        consecutiveFailureCount = 0
    }

    fun recordFailure() {
        consecutiveFailureCount++
    }

    /**
     * Predictive Usage Monitor: Evaluates whether free-tier RPM (e.g. 15 RPM for Gemini) is close to exhaustion.
     */
    fun evaluatePredictiveUsage(config: VaultConfig): GuidedHelpRecommendation? {
        val requestsLastMinute = lastRequestTimestamps.size
        val tokensLastMinute = lastObservedTokens.sum()

        // If user made 10+ requests in 60s on free tier, predict imminent 429
        if (requestsLastMinute >= 10 || tokensLastMinute > 30_000) {
            val topProvider = config.priorityOrder.firstOrNull() ?: AiProvider.GEMINI
            val backupProvider = config.priorityOrder.getOrNull(1) ?: AiProvider.NVIDIA_NIM
            return GuidedHelpRecommendation(
                type = StruggleType.RATE_LIMIT_PREDICTED,
                message = "Predictive Monitor: High velocity (${requestsLastMinute} req/min). Free-tier RPM near ceiling.",
                primaryActionLabel = "Switch Priority to ${backupProvider.shortLabel}",
                actionId = "AUTO_OPTIMIZE_REORDER",
                secondaryActionLabel = "Dismiss",
                secondaryActionId = "DISMISS",
            )
        }
        return null
    }

    /**
     * User Struggle Detector: Examines system telemetry, consecutive failures, and vault readiness.
     */
    fun detectUserStruggle(
        config: VaultConfig,
        telemetryMap: Map<AiProvider, ProviderTelemetry>,
    ): GuidedHelpRecommendation? {
        // Condition 1: Consecutive failures detected (2 or more failed queries)
        if (consecutiveFailureCount >= 2) {
            val hasRateLimit = telemetryMap.values.any { it.status == KeyStatus.RATE_LIMITED_429 }
            return if (hasRateLimit) {
                GuidedHelpRecommendation(
                    type = StruggleType.CONSECUTIVE_ERRORS,
                    message = "Upstream provider returned HTTP 429 (Rate Limited). Auto-fallback can cascade to secondary router.",
                    primaryActionLabel = "Optimize Provider Priority",
                    actionId = "AUTO_OPTIMIZE_REORDER",
                    secondaryActionLabel = "Test All Keys",
                    secondaryActionId = "TEST_ALL_KEYS",
                )
            } else {
                GuidedHelpRecommendation(
                    type = StruggleType.CONSECUTIVE_ERRORS,
                    message = "Multiple consecutive network failures. Reset default model IDs or check connectivity.",
                    primaryActionLabel = "Reset Default Models",
                    actionId = "RESET_DEFAULT_MODELS",
                    secondaryActionLabel = "Test All Keys",
                    secondaryActionId = "TEST_ALL_KEYS",
                )
            }
        }

        // Condition 2: No keys in vault at all
        if (!config.hasAnyKey()) {
            return GuidedHelpRecommendation(
                type = StruggleType.MISSING_KEYS,
                message = "No AI gateway keys detected. Open Key Vault to paste a free Gemini or OpenRouter key.",
                primaryActionLabel = "Open Key Vault",
                actionId = "OPEN_VAULT",
                secondaryActionLabel = "Dismiss",
                secondaryActionId = "DISMISS",
            )
        }

        // Predictive usage check
        return evaluatePredictiveUsage(config)
    }
}

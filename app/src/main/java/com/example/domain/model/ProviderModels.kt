package com.example.domain.model

enum class AiProvider(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val baseEndpoint: String,
    val defaultModel: String,
    val authSchemeHint: String,
) {
    GEMINI(
        id = "gemini",
        displayName = "Google Gemini",
        shortLabel = "Gemini",
        baseEndpoint = "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent",
        defaultModel = "gemini-2.5-flash-lite",
        authSchemeHint = "Header: x-goog-api-key",
    ),
    NVIDIA_NIM(
        id = "nvidia_nim",
        displayName = "NVIDIA NIM",
        shortLabel = "NVIDIA NIM",
        baseEndpoint = "https://integrate.api.nvidia.com/v1/chat/completions",
        defaultModel = "meta/llama-3.1-8b-instruct",
        authSchemeHint = "Header: Authorization Bearer",
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter",
        shortLabel = "OpenRouter",
        baseEndpoint = "https://openrouter.ai/api/v1/chat/completions",
        defaultModel = "openrouter/free",
        authSchemeHint = "Header: Authorization Bearer",
    );

    companion object {
        fun fromId(id: String?): AiProvider? = entries.firstOrNull { it.id == id }
    }
}

enum class KeyStatus(val badgeLabel: String) {
    NOT_SET("NOT SET"),
    UNTESTED("SAVED"),
    TESTING("PINGING"),
    ONLINE_200("ONLINE 200"),
    RATE_LIMITED_429("RATE LIMITED 429"),
    INVALID_KEY("INVALID KEY"),
    NETWORK_ERROR("NET ERROR"),
}

data class ProviderTelemetry(
    val status: KeyStatus = KeyStatus.NOT_SET,
    val latencyMs: Long? = null,
    val httpCode: Int? = null,
    val diagnosticMessage: String? = null,
    val troubleshootingHint: String? = null,
    val lastCheckedAt: Long? = null,
)

data class VaultConfig(
    val geminiKey: String = "",
    val nvidiaKey: String = "",
    val openRouterKey: String = "",
    val geminiModel: String = AiProvider.GEMINI.defaultModel,
    val nvidiaModel: String = AiProvider.NVIDIA_NIM.defaultModel,
    val openRouterModel: String = AiProvider.OPENROUTER.defaultModel,
    val priorityOrder: List<AiProvider> = listOf(
        AiProvider.GEMINI,
        AiProvider.NVIDIA_NIM,
        AiProvider.OPENROUTER,
    ),
) {
    fun keyFor(provider: AiProvider): String = when (provider) {
        AiProvider.GEMINI -> geminiKey
        AiProvider.NVIDIA_NIM -> nvidiaKey
        AiProvider.OPENROUTER -> openRouterKey
    }

    fun modelFor(provider: AiProvider): String = when (provider) {
        AiProvider.GEMINI -> geminiModel.ifBlank { provider.defaultModel }
        AiProvider.NVIDIA_NIM -> nvidiaModel.ifBlank { provider.defaultModel }
        AiProvider.OPENROUTER -> openRouterModel.ifBlank { provider.defaultModel }
    }

    fun hasAnyKey(): Boolean =
        geminiKey.isNotBlank() || nvidiaKey.isNotBlank() || openRouterKey.isNotBlank()
}

data class BusinessProfile(
    val businessName: String = DEFAULT_BUSINESS_NAME,
    val taxStatus: String = DEFAULT_TAX_STATUS,
    val serviceArea: String = DEFAULT_SERVICE_AREA,
    val paymentRails: String = DEFAULT_PAYMENT_RAILS,
    val coreSkills: String = DEFAULT_CORE_SKILLS,
) {
    companion object {
        const val DEFAULT_BUSINESS_NAME = "Brian Tucker (Tuckerstaken Tech & Digital Services)"
        const val DEFAULT_TAX_STATUS = "Registered Sole Proprietor (EIN: 85-2993379 — W-9 Ready)"
        const val DEFAULT_SERVICE_AREA = "Martinsville & Henry County, VA (Local) / Nationwide (Remote)"
        const val DEFAULT_PAYMENT_RAILS = "Tap-to-Pay (JIM), Cash App Business, Invoice / ACH"
        const val DEFAULT_CORE_SKILLS =
            "PC/Laptop Diagnostics, Windows & Linux OS Recovery, Custom Python & Termux Automation, AI Web App Prototyping"
    }
}

enum class MoneyMakerGeneratorType(val id: String, val label: String) {
    PROPOSAL("proposal", "Proposal & Gig"),
    LOCAL_AD("local_ad", "Local IT Ad"),
    PYTHON_SCRIPT("python_script", "Python Script"),
}

data class GeneratorOutputState(
    val isGenerating: Boolean = false,
    val content: String = "",
    val provider: AiProvider? = null,
    val modelUsed: String? = null,
    val latencyMs: Long? = null,
    val tokensUsed: Int = 0,
    val failoverTrace: String? = null,
    val errorMessage: String? = null,
    val troubleshootingHint: String? = null,
    val savedToVault: Boolean = false,
)

data class SavedMoneyMakerOutput(
    val id: Long = 0,
    val generatorType: MoneyMakerGeneratorType,
    val title: String,
    val content: String,
    val provider: AiProvider? = null,
    val modelUsed: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

data class FailoverAttempt(
    val provider: AiProvider,
    val model: String,
    val status: KeyStatus,
    val httpCode: Int?,
    val latencyMs: Long,
    val detail: String,
)

data class SessionTelemetry(
    val totalRequests: Int = 0,
    val totalTokens: Int = 0,
    val lastProvider: AiProvider? = null,
    val lastLatencyMs: Long? = null,
)

enum class MessageRole {
    USER,
    ASSISTANT,
    SYSTEM_ERROR,
}

data class ChatMessage(
    val id: Long = 0,
    val role: MessageRole,
    val content: String,
    val provider: AiProvider? = null,
    val modelUsed: String? = null,
    val tokensUsed: Int = 0,
    val latencyMs: Long? = null,
    val failoverAttempts: List<FailoverAttempt> = emptyList(),
    val troubleshootingHint: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

data class QuickActionChip(
    val id: String,
    val label: String,
    val category: String,
    val prompt: String,
)

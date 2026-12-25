package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ChatRepository
import com.example.data.local.OmniRouterDatabase
import com.example.data.local.SavedOutputRepository
import com.example.data.remote.OmniRouterEngine
import com.example.data.remote.RouteResult
import com.example.data.vault.VaultRepository
import com.example.domain.model.AiProvider
import com.example.domain.model.BusinessProfile
import com.example.domain.model.ChatMessage
import com.example.domain.model.GeneratorOutputState
import com.example.domain.model.KeyStatus
import com.example.domain.model.MessageRole
import com.example.domain.model.MoneyMakerGeneratorType
import com.example.domain.model.ProviderTelemetry
import com.example.domain.model.SavedMoneyMakerOutput
import com.example.domain.model.SessionTelemetry
import com.example.domain.model.VaultConfig
import com.example.system.hardening.MeshCastEngine
import com.example.system.hardening.ModularDagAndReplayBuffer
import com.example.system.hardening.PreflightResourceGuards
import com.example.system.research.AutonomousAssistanceEngine
import com.example.system.research.AutonomousResearchEngine
import com.example.system.research.BreakthroughFinding
import com.example.system.research.ResearchCrawlState
import com.example.system.research.SelfHealingSandbox
import com.example.system.phoenix.PhoenixAbEngine
import com.example.system.phoenix.PhoenixAbState
import com.example.system.phoenix.SecretSanitizer
import com.example.system.phoenix.WorkspaceQuotaManager
import com.example.system.phoenix.WorkspaceQuotaState
import com.example.system.spatial.SpatialPresenceEngine
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppDestination {
    STUDIO,
    MONEY_MAKER,
    CAST,
    VAULT,
    EXPORTER,
    SETTINGS,
}

sealed interface UserFeedbackEvent {
    data class Toast(
        val message: String,
        val isSuccess: Boolean = true,
        val durationMs: Long = 2000L,
    ) : UserFeedbackEvent
}

data class SpatialPresenceUiState(
    val isScanning: Boolean = false,
    val bleTelemetry: SpatialPresenceEngine.BluetoothRssiTelemetry = SpatialPresenceEngine.BluetoothRssiTelemetry(),
    val rttTelemetry: SpatialPresenceEngine.WifiRttTelemetry = SpatialPresenceEngine.WifiRttTelemetry(),
    val acousticTelemetry: SpatialPresenceEngine.AcousticRangingTelemetry = SpatialPresenceEngine.AcousticRangingTelemetry(),
    val fusedCoordinate: SpatialPresenceEngine.FusedSpatialCoordinate? = null,
    val triggerRules: List<SpatialPresenceEngine.SpatialTriggerRule> = emptyList(),
    val auditLog: List<SpatialPresenceEngine.SpatialAuditEntry> = emptyList(),
    val nfcSettings: SpatialPresenceEngine.NfcBeamSettings = SpatialPresenceEngine.NfcBeamSettings(),
    val operatorAttestationAccepted: Boolean = true,
    val lastExecutionEvent: String? = null,
)

data class OmniUiState(
    val vaultConfig: VaultConfig = VaultConfig(),
    val businessProfile: BusinessProfile = BusinessProfile(),
    val telemetryMap: Map<AiProvider, ProviderTelemetry> = AiProvider.entries.associateWith {
        ProviderTelemetry(status = KeyStatus.NOT_SET)
    },
    val isTestingAll: Boolean = false,
    val messages: List<ChatMessage> = emptyList(),
    val savedOutputs: List<SavedMoneyMakerOutput> = emptyList(),
    val generatorOutputs: Map<MoneyMakerGeneratorType, GeneratorOutputState> =
        MoneyMakerGeneratorType.entries.associateWith { GeneratorOutputState() },
    val isRouting: Boolean = false,
    val activeRoutingProvider: AiProvider? = null,
    val sessionTelemetry: SessionTelemetry = SessionTelemetry(),
    val composerText: String = "",
    val researchState: ResearchCrawlState = ResearchCrawlState(),
    val diskReport: PreflightResourceGuards.DiskSpaceReport? = null,
    val portStatus: PreflightResourceGuards.PortCheckResult? = null,
    val lastReplayAction: ModularDagAndReplayBuffer.ExecutedAction? = null,
    val aiStudioPatchText: String = "",
    val activeRecommendation: AutonomousAssistanceEngine.GuidedHelpRecommendation? = null,
    val discoveredCastDevices: List<MeshCastEngine.DiscoveredCastDevice> = emptyList(),
    val isScanningMesh: Boolean = false,
    val spatialState: SpatialPresenceUiState = SpatialPresenceUiState(),
)

class OmniRouterViewModel(application: Application) : AndroidViewModel(application) {

    private val db = OmniRouterDatabase.getInstance(application.applicationContext)
    private val vaultRepository = VaultRepository(application.applicationContext)
    private val chatRepository = ChatRepository(db.chatDao())
    private val savedOutputRepository = SavedOutputRepository(db.savedOutputDao())
    private val routerEngine = OmniRouterEngine(application.applicationContext)

    // Hardening, Research & Mesh Cast Engines
    val replayBuffer = ModularDagAndReplayBuffer.ReplayRingBuffer(capacity = 50)
    val selfHealingSandbox = SelfHealingSandbox(application.applicationContext)
    val researchEngine = AutonomousResearchEngine(application.applicationContext, selfHealingSandbox)
    val meshCastEngine = MeshCastEngine(application.applicationContext)
    val assistanceEngine = AutonomousAssistanceEngine()
    val spatialPresenceEngine = SpatialPresenceEngine(application.applicationContext)

    // User Feedback Event Bus
    private val _feedbackEvents = MutableSharedFlow<UserFeedbackEvent>(extraBufferCapacity = 64)
    val feedbackEvents: SharedFlow<UserFeedbackEvent> = _feedbackEvents.asSharedFlow()

    private val telemetryState = MutableStateFlow(
        AiProvider.entries.associateWith { ProviderTelemetry(status = KeyStatus.NOT_SET) },
    )
    private val isTestingAllState = MutableStateFlow(false)
    private val isRoutingState = MutableStateFlow(false)
    private val activeRoutingProviderState = MutableStateFlow<AiProvider?>(null)
    private val sessionTelemetryState = MutableStateFlow(SessionTelemetry())
    private val composerTextState = MutableStateFlow("")
    private val generatorOutputsState = MutableStateFlow(
        MoneyMakerGeneratorType.entries.associateWith { GeneratorOutputState() },
    )

    private val researchCrawlState = MutableStateFlow(ResearchCrawlState())
    private val diskReportState = MutableStateFlow<PreflightResourceGuards.DiskSpaceReport?>(null)
    private val portStatusState = MutableStateFlow<PreflightResourceGuards.PortCheckResult?>(null)
    private val lastReplayActionState = MutableStateFlow<ModularDagAndReplayBuffer.ExecutedAction?>(null)
    private val aiStudioPatchState = MutableStateFlow("")

    private val activeRecommendationState = MutableStateFlow<AutonomousAssistanceEngine.GuidedHelpRecommendation?>(null)
    private val discoveredCastDevicesState = MutableStateFlow<List<MeshCastEngine.DiscoveredCastDevice>>(emptyList())
    private val isScanningMeshState = MutableStateFlow(false)
    private val spatialPresenceState = MutableStateFlow(SpatialPresenceUiState())

    private val _phoenixQuotaState = MutableStateFlow(WorkspaceQuotaState())
    val phoenixQuotaState: StateFlow<WorkspaceQuotaState> = _phoenixQuotaState.asStateFlow()

    private val _phoenixAbState = MutableStateFlow(PhoenixAbEngine.createInitial())
    val phoenixAbState: StateFlow<PhoenixAbState> = _phoenixAbState.asStateFlow()

    private var activeRouteJob: Job? = null
    private var activePingJob: Job? = null
    private var activeResearchJob: Job? = null
    private var activeMeshScanJob: Job? = null
    private var activeSpatialJob: Job? = null
    private val activeGeneratorJobs = ConcurrentHashMap<MoneyMakerGeneratorType, Job>()
    private val singlePingJobs = ConcurrentHashMap<AiProvider, Job>()

    // Debounce jobs to protect DataStore from rapid keystroke spam
    private val keyDebounceJobs = ConcurrentHashMap<AiProvider, Job>()
    private var profileDebounceJob: Job? = null

    init {
        refreshPreflightResourceGuards()
        hydrateHistoricalSessionMetrics()
        observeAutoRunResearchPreference()
        scanMeshCastDevices()
        initializeSpatialPresence()
    }

    private fun hydrateHistoricalSessionMetrics() {
        viewModelScope.launch {
            val (historicalCount, historicalTokens) = chatRepository.getHistoricalSessionMetrics()
            val lastAssistant = chatRepository.getLastAssistantMessage()
            sessionTelemetryState.update { current ->
                current.copy(
                    totalRequests = historicalCount,
                    totalTokens = historicalTokens,
                    lastProvider = lastAssistant?.provider ?: current.lastProvider,
                    lastLatencyMs = lastAssistant?.latencyMs ?: current.lastLatencyMs,
                )
            }
        }
    }

    private fun observeAutoRunResearchPreference() {
        viewModelScope.launch {
            vaultRepository.autoRunResearchFlow.collectLatest { enabled ->
                researchCrawlState.update { it.copy(autoRunEnabled = enabled) }
                if (enabled && researchCrawlState.value.findings.isEmpty() && !researchCrawlState.value.isCrawling) {
                    delay(1200)
                    runAutonomousUpgradeSearch()
                }
            }
        }
    }

    private data class SpatialPart3(
        val recommendation: AutonomousAssistanceEngine.GuidedHelpRecommendation?,
        val devices: List<MeshCastEngine.DiscoveredCastDevice>,
        val isScanning: Boolean,
        val spatial: SpatialPresenceUiState,
    )

    private data class EphemeralState(
        val telemetryMap: Map<AiProvider, ProviderTelemetry>,
        val isTestingAll: Boolean,
        val isRouting: Boolean,
        val activeRoutingProvider: AiProvider?,
        val sessionTelemetry: SessionTelemetry,
        val composerText: String,
        val generatorOutputs: Map<MoneyMakerGeneratorType, GeneratorOutputState>,
        val researchState: ResearchCrawlState,
        val diskReport: PreflightResourceGuards.DiskSpaceReport?,
        val portStatus: PreflightResourceGuards.PortCheckResult?,
        val lastReplayAction: ModularDagAndReplayBuffer.ExecutedAction?,
        val aiStudioPatch: String,
        val activeRecommendation: AutonomousAssistanceEngine.GuidedHelpRecommendation?,
        val discoveredCastDevices: List<MeshCastEngine.DiscoveredCastDevice>,
        val isScanningMesh: Boolean,
        val spatialState: SpatialPresenceUiState,
    )

    private val ephemeralFlowPart1 = combine(
        telemetryState,
        isTestingAllState,
        isRoutingState,
        activeRoutingProviderState,
        sessionTelemetryState,
    ) { telemetry, testing, routing, activeProvider, session ->
        Triple(telemetry, Pair(testing, routing), Pair(activeProvider, session))
    }

    private val ephemeralFlowPart2 = combine(
        researchCrawlState,
        diskReportState,
        portStatusState,
        lastReplayActionState,
        aiStudioPatchState,
    ) { research, disk, port, replay, patch ->
        Triple(research, Pair(disk, port), Pair(replay, patch))
    }

    private val ephemeralFlowPart3 = combine(
        activeRecommendationState,
        discoveredCastDevicesState,
        isScanningMeshState,
        spatialPresenceState,
    ) { recommendation, devices, isScanning, spatial ->
        SpatialPart3(recommendation, devices, isScanning, spatial)
    }

    private val ephemeralFlow = combine(
        ephemeralFlowPart1,
        ephemeralFlowPart2,
        ephemeralFlowPart3,
        composerTextState,
        generatorOutputsState,
    ) { p1, p2, p3, composer, genOutputs ->
        val (telemetry, testRoute, provSession) = p1
        val (testing, routing) = testRoute
        val (activeProvider, session) = provSession

        val (research, diskPort, replayPatch) = p2
        val (disk, port) = diskPort
        val (replay, patch) = replayPatch

        val (rec, devices, scanning, spatial) = p3

        EphemeralState(
            telemetryMap = telemetry,
            isTestingAll = testing,
            isRouting = routing,
            activeRoutingProvider = activeProvider,
            sessionTelemetry = session,
            composerText = composer,
            generatorOutputs = genOutputs,
            researchState = research,
            diskReport = disk,
            portStatus = port,
            lastReplayAction = replay,
            aiStudioPatch = patch,
            activeRecommendation = rec,
            discoveredCastDevices = devices,
            isScanningMesh = scanning,
            spatialState = spatial,
        )
    }

    private data class PersistentBundle(
        val config: VaultConfig,
        val businessProfile: BusinessProfile,
        val messages: List<ChatMessage>,
        val savedOutputs: List<SavedMoneyMakerOutput>,
    )

    private val persistentFlow = combine(
        vaultRepository.vaultConfigFlow,
        vaultRepository.businessProfileFlow,
        chatRepository.messagesFlow,
        savedOutputRepository.savedOutputsFlow,
    ) { config, biz, messages, saved ->
        PersistentBundle(
            config = config,
            businessProfile = biz,
            messages = messages,
            savedOutputs = saved,
        )
    }

    val uiState: StateFlow<OmniUiState> = combine(
        persistentFlow,
        ephemeralFlow,
    ) { persistent, ephemeral ->
        val config = persistent.config
        val syncedTelemetry = AiProvider.entries.associateWith { provider ->
            val current = ephemeral.telemetryMap[provider] ?: ProviderTelemetry()
            val hasKey = config.keyFor(provider).isNotBlank()
            when {
                !hasKey -> ProviderTelemetry(
                    status = KeyStatus.NOT_SET,
                    diagnosticMessage = "No key saved",
                )
                current.status == KeyStatus.NOT_SET -> ProviderTelemetry(
                    status = KeyStatus.UNTESTED,
                    diagnosticMessage = "Saved locally · Tap Test All Keys",
                )
                else -> current
            }
        }
        OmniUiState(
            vaultConfig = config,
            businessProfile = persistent.businessProfile,
            telemetryMap = syncedTelemetry,
            isTestingAll = ephemeral.isTestingAll,
            messages = persistent.messages,
            savedOutputs = persistent.savedOutputs,
            generatorOutputs = ephemeral.generatorOutputs,
            isRouting = ephemeral.isRouting,
            activeRoutingProvider = ephemeral.activeRoutingProvider,
            sessionTelemetry = ephemeral.sessionTelemetry,
            composerText = ephemeral.composerText,
            researchState = ephemeral.researchState,
            diskReport = ephemeral.diskReport,
            portStatus = ephemeral.portStatus,
            lastReplayAction = ephemeral.lastReplayAction,
            aiStudioPatchText = ephemeral.aiStudioPatch,
            activeRecommendation = ephemeral.activeRecommendation,
            discoveredCastDevices = ephemeral.discoveredCastDevices,
            isScanningMesh = ephemeral.isScanningMesh,
            spatialState = ephemeral.spatialState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = OmniUiState(),
    )

    fun showToast(message: String, isSuccess: Boolean = true) {
        _feedbackEvents.tryEmit(UserFeedbackEvent.Toast(message = message, isSuccess = isSuccess))
    }

    fun onComposerChanged(text: String) {
        composerTextState.value = text
    }

    fun applyQuickAction(prompt: String) {
        composerTextState.value = prompt
        showToast("Quick prompt loaded")
    }

    fun updateApiKey(provider: AiProvider, key: String) {
        telemetryState.update { map ->
            map + (
                provider to if (key.isBlank()) {
                    ProviderTelemetry(status = KeyStatus.NOT_SET)
                } else {
                    ProviderTelemetry(
                        status = KeyStatus.UNTESTED,
                        diagnosticMessage = "Saved locally · Ready to ping",
                    )
                }
            )
        }

        keyDebounceJobs[provider]?.cancel()
        keyDebounceJobs[provider] = viewModelScope.launch {
            delay(250)
            vaultRepository.updateKey(provider, key)
            evaluateAssistanceAndStruggle()
        }
    }

    fun updateModel(provider: AiProvider, model: String) {
        viewModelScope.launch {
            vaultRepository.updateModel(provider, model)
        }
    }

    fun resetModel(provider: AiProvider) {
        viewModelScope.launch {
            vaultRepository.resetModelToDefault(provider)
            showToast("Reset to ${provider.defaultModel}")
        }
    }

    fun moveProviderPriority(provider: AiProvider, delta: Int) {
        val current = uiState.value.vaultConfig.priorityOrder.toMutableList()
        val index = current.indexOf(provider)
        if (index == -1) return
        val targetIndex = (index + delta).coerceIn(0, current.lastIndex)
        if (targetIndex == index) return
        current.removeAt(index)
        current.add(targetIndex, provider)
        viewModelScope.launch {
            vaultRepository.updatePriorityOrder(current)
            showToast("Priority updated: #${targetIndex + 1} ${provider.shortLabel}")
        }
    }

    fun updateBusinessProfile(profile: BusinessProfile) {
        profileDebounceJob?.cancel()
        profileDebounceJob = viewModelScope.launch {
            delay(250)
            vaultRepository.updateBusinessProfile(profile)
        }
    }

    fun resetBusinessProfile() {
        viewModelScope.launch {
            vaultRepository.resetBusinessProfile()
            showToast("Business profile reset to defaults")
        }
    }

    fun testAllKeys() {
        activePingJob?.cancel()
        activePingJob = viewModelScope.launch {
            val config = uiState.value.vaultConfig
            isTestingAllState.value = true
            telemetryState.update { map ->
                map.mapValues { (provider, _) ->
                    if (config.keyFor(provider).isBlank()) {
                        ProviderTelemetry(status = KeyStatus.NOT_SET, diagnosticMessage = "No key set")
                    } else {
                        ProviderTelemetry(status = KeyStatus.TESTING, diagnosticMessage = "Pinging endpoint…")
                    }
                }
            }
            try {
                val results = AiProvider.entries.map { provider ->
                    async { provider to routerEngine.pingProvider(provider, config) }
                }.awaitAll()
                telemetryState.update { current ->
                    current.toMutableMap().apply {
                        results.forEach { (provider, telemetry) -> put(provider, telemetry) }
                    }
                }
                val onlineCount = results.count { it.second.status == KeyStatus.ONLINE_200 }
                showToast("Key health test complete: $onlineCount/3 live", isSuccess = onlineCount > 0)
                evaluateAssistanceAndStruggle()
            } finally {
                isTestingAllState.value = false
            }
        }
    }

    fun testSingleKey(provider: AiProvider) {
        singlePingJobs[provider]?.cancel()
        singlePingJobs[provider] = viewModelScope.launch {
            val config = uiState.value.vaultConfig
            telemetryState.update { it + (provider to ProviderTelemetry(status = KeyStatus.TESTING)) }
            val result = routerEngine.pingProvider(provider, config)
            telemetryState.update { it + (provider to result) }
            showToast("${provider.shortLabel}: ${result.status.badgeLabel}", isSuccess = result.status == KeyStatus.ONLINE_200)
            evaluateAssistanceAndStruggle()
        }
    }

    fun sendPrompt(overridePrompt: String? = null) {
        val prompt = (overridePrompt ?: composerTextState.value).trim()
        if (prompt.isEmpty() || isRoutingState.value) return

        if (overridePrompt == null) {
            composerTextState.value = ""
        }

        val action = replayBuffer.push("PROMPT", prompt.take(40), prompt)
        lastReplayActionState.value = action

        activeRouteJob?.cancel()
        activeRouteJob = viewModelScope.launch {
            isRoutingState.value = true
            val userMsg = ChatMessage(
                role = MessageRole.USER,
                content = prompt,
                createdAt = System.currentTimeMillis(),
            )
            chatRepository.saveMessage(userMsg)

            val historySnapshot = uiState.value.messages + userMsg
            val configSnapshot = uiState.value.vaultConfig

            try {
                when (
                    val result = routerEngine.routeChat(
                        history = historySnapshot,
                        config = configSnapshot,
                        onTryingProvider = { provider ->
                            activeRoutingProviderState.value = provider
                        },
                    )
                ) {
                    is RouteResult.Success -> {
                        assistanceEngine.recordRequestAttempt(result.tokensUsed)
                        assistanceEngine.recordSuccess()
                        recordSuccessTelemetry(result)
                        chatRepository.saveMessage(
                            ChatMessage(
                                role = MessageRole.ASSISTANT,
                                content = result.content,
                                provider = result.provider,
                                modelUsed = result.model,
                                tokensUsed = result.tokensUsed,
                                latencyMs = result.latencyMs,
                                failoverAttempts = result.failoverAttempts,
                                createdAt = System.currentTimeMillis(),
                            ),
                        )
                        evaluateAssistanceAndStruggle()
                    }

                    is RouteResult.Failure -> {
                        assistanceEngine.recordFailure()
                        recordFailureTelemetry(result)
                        chatRepository.saveMessage(
                            ChatMessage(
                                role = MessageRole.SYSTEM_ERROR,
                                content = result.message,
                                failoverAttempts = result.attempts,
                                troubleshootingHint = result.troubleshootingHint,
                                createdAt = System.currentTimeMillis(),
                            ),
                        )
                        showToast("All providers failed", isSuccess = false)
                        evaluateAssistanceAndStruggle()
                    }
                }
            } finally {
                isRoutingState.value = false
                activeRoutingProviderState.value = null
            }
        }
    }

    fun repeatLastAction(): Boolean {
        val last = replayBuffer.getLastAction() ?: return false
        showToast("Replaying: ${last.label}")
        when (last.actionType) {
            "PROMPT" -> sendPrompt(last.payload)
            "PROPOSAL" -> {
                val job = last.metadata["jobPost"].orEmpty()
                val rate = last.metadata["rate"].orEmpty()
                generateProposalAndGig(job, rate)
            }
            "LOCAL_AD" -> {
                val pkg = last.metadata["package"].orEmpty()
                val area = last.metadata["area"].orEmpty()
                generateLocalItAd(pkg, area)
            }
            "PYTHON" -> {
                val task = last.metadata["task"].orEmpty()
                val notes = last.metadata["notes"].orEmpty()
                generatePythonDeliverable(task, notes)
            }
            else -> sendPrompt(last.payload)
        }
        return true
    }

    fun generateProposalAndGig(jobPost: String, rateTier: String) {
        val profile = uiState.value.businessProfile
        val prompt = """
            |You are an elite freelance closer writing for:
            |- Business: ${profile.businessName}
            |- Tax Status: ${profile.taxStatus}
            |- Service Area: ${profile.serviceArea}
            |- Payment Rails: ${profile.paymentRails}
            |- Core Skills: ${profile.coreSkills}
            |
            |Client Job Post:
            |${jobPost.ifBlank { "Need fast Python automation / PC diagnostics / AI web app prototype with clean documentation." }}
            |
            |Target Rate & Turnaround: $rateTier
            |
            |Deliver TWO sections in clean Markdown:
            |1. **Upwork / Direct Client Proposal** — zero fluff, hook in sentence 1, exact technical deliverables, highlight W-9 & EIN readiness (${profile.taxStatus}), fast turnaround, and clear call-to-action.
            |2. **Matching Fiverr Gig Listing** — SEO Gig Title (<=80 chars), 3 Pricing Tier bullets, and concise Gig Description.
        """.trimMargin()

        val action = replayBuffer.push(
            actionType = "PROPOSAL",
            label = "Proposal · ${jobPost.take(24)}",
            payload = prompt,
            metadata = mapOf("jobPost" to jobPost, "rate" to rateTier),
        )
        lastReplayActionState.value = action

        runGenerator(MoneyMakerGeneratorType.PROPOSAL, prompt)
    }

    fun generateLocalItAd(servicePackage: String, neighborhood: String) {
        val profile = uiState.value.businessProfile
        val area = neighborhood.ifBlank { "Martinsville / Collinsville / Bassett, VA" }
        val prompt = """
            |Create a high-converting local service listing for Facebook Marketplace, Nextdoor, and Craigslist.
            |Business Profile:
            |- Business: ${profile.businessName}
            |- Tax Status: ${profile.taxStatus}
            |- Payment Rails: ${profile.paymentRails}
            |- Core Skills: ${profile.coreSkills}
            |
            |Selected Service / Package: $servicePackage
            |Target City / Neighborhood: $area
            |
            |Output clean Markdown with these exact sections:
            |1. **Scroll-Stopping Headline**
            |2. **Trust Badge Line** (must include: "Veteran-Owned • Registered EIN Business • Same-Day Pickup or Remote Fix")
            |3. **What's Included** (crisp bulleted list + accepted payments: ${profile.paymentRails})
            |4. **SMS / Messenger Auto-Reply Script** (ready to copy-paste when a local lead messages "Is this available?")
        """.trimMargin()

        val action = replayBuffer.push(
            actionType = "LOCAL_AD",
            label = "Local Ad · $servicePackage",
            payload = prompt,
            metadata = mapOf("package" to servicePackage, "area" to area),
        )
        lastReplayActionState.value = action

        runGenerator(MoneyMakerGeneratorType.LOCAL_AD, prompt)
    }

    fun generatePythonDeliverable(taskType: String, customNotes: String) {
        val profile = uiState.value.businessProfile
        val prompt = """
            |Build a complete, sellable client deliverable written by ${profile.businessName}.
            |Automation Task: $taskType
            |Additional Client Specs: ${customNotes.ifBlank { "Standard production defaults with clean logging and dry-run flag." }}
            |
            |Output clean Markdown with TWO sections:
            |1. **Production Python 3 Script (`main.py`)** — single-file, complete (no stubs or TODOs), uses `argparse` CLI flags, `try/except` error handling, `.env` environment variable loading (`os.getenv` / optional `dotenv`), and clear console output. Put the entire script inside one ```python fenced code block.
            |2. **Client Handoff README** — plain-English installation (`pip install ...`), `.env` setup, and 2 example CLI commands so it can be delivered immediately to a paying client.
        """.trimMargin()

        val action = replayBuffer.push(
            actionType = "PYTHON",
            label = "Python · $taskType",
            payload = prompt,
            metadata = mapOf("task" to taskType, "notes" to customNotes),
        )
        lastReplayActionState.value = action

        runGenerator(MoneyMakerGeneratorType.PYTHON_SCRIPT, prompt)
    }

    private fun runGenerator(type: MoneyMakerGeneratorType, prompt: String) {
        activeGeneratorJobs[type]?.cancel()
        val job = viewModelScope.launch {
            generatorOutputsState.update { map ->
                map + (type to GeneratorOutputState(isGenerating = true))
            }
            val configSnapshot = uiState.value.vaultConfig
            val history = listOf(ChatMessage(role = MessageRole.USER, content = prompt))

            when (
                val result = routerEngine.routeChat(
                    history = history,
                    config = configSnapshot,
                    onTryingProvider = { provider ->
                        activeRoutingProviderState.value = provider
                    },
                )
            ) {
                is RouteResult.Success -> {
                    assistanceEngine.recordRequestAttempt(result.tokensUsed)
                    assistanceEngine.recordSuccess()
                    recordSuccessTelemetry(result)
                    val failedTries = result.failoverAttempts.filter { it.status != KeyStatus.NOT_SET }
                    val trace = if (failedTries.isNotEmpty()) {
                        failedTries.joinToString(" -> ") {
                            "${it.provider.shortLabel} (${it.httpCode ?: it.status.badgeLabel})"
                        } + " -> ${result.provider.shortLabel}"
                    } else {
                        null
                    }
                    generatorOutputsState.update { map ->
                        map + (
                            type to GeneratorOutputState(
                                isGenerating = false,
                                content = result.content,
                                provider = result.provider,
                                modelUsed = result.model,
                                latencyMs = result.latencyMs,
                                tokensUsed = result.tokensUsed,
                                failoverTrace = trace,
                                savedToVault = false,
                            )
                        )
                    }
                    showToast("Generated ${type.label} successfully")
                    evaluateAssistanceAndStruggle()
                }

                is RouteResult.Failure -> {
                    assistanceEngine.recordFailure()
                    recordFailureTelemetry(result)
                    generatorOutputsState.update { map ->
                        map + (
                            type to GeneratorOutputState(
                                isGenerating = false,
                                errorMessage = result.message,
                                troubleshootingHint = result.troubleshootingHint,
                            )
                        )
                    }
                    showToast("Generation failed", isSuccess = false)
                    evaluateAssistanceAndStruggle()
                }
            }
            activeRoutingProviderState.value = null
            activeGeneratorJobs.remove(type)
        }
        activeGeneratorJobs[type] = job
    }

    fun cancelGenerator(type: MoneyMakerGeneratorType) {
        activeGeneratorJobs[type]?.cancel()
        activeGeneratorJobs.remove(type)
        generatorOutputsState.update { map ->
            val cur = map[type] ?: GeneratorOutputState()
            map + (type to cur.copy(isGenerating = false))
        }
        activeRoutingProviderState.value = null
        showToast("Generation cancelled")
    }

    fun saveGeneratorOutput(type: MoneyMakerGeneratorType, titleHint: String) {
        val current = uiState.value.generatorOutputs[type] ?: return
        if (current.content.isBlank()) return
        viewModelScope.launch {
            savedOutputRepository.saveOutput(
                SavedMoneyMakerOutput(
                    generatorType = type,
                    title = titleHint.ifBlank { type.label },
                    content = current.content,
                    provider = current.provider,
                    modelUsed = current.modelUsed,
                    createdAt = System.currentTimeMillis(),
                ),
            )
            generatorOutputsState.update { map ->
                map + (type to current.copy(savedToVault = true))
            }
            showToast("Saved to Vault")
        }
    }

    fun deleteSavedOutput(id: Long) {
        viewModelScope.launch {
            savedOutputRepository.deleteOutput(id)
            showToast("Item deleted from Vault")
        }
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch {
            chatRepository.deleteMessage(id)
            showToast("Message removed")
        }
    }

    // ====================================================================
    // UNIVERSAL CAST & MESH METHODS
    // ====================================================================

    fun scanMeshCastDevices() {
        activeMeshScanJob?.cancel()
        activeMeshScanJob = viewModelScope.launch {
            isScanningMeshState.value = true
            val devices = meshCastEngine.discoverLocalCastDevices()
            discoveredCastDevicesState.value = devices
            isScanningMeshState.value = false
            showToast("Mesh scan found ${devices.size} targets")
        }
    }

    fun castMediaToRoku(rokuIp: String, mediaUrl: String) {
        viewModelScope.launch {
            showToast("Beaming media to Roku ($rokuIp)...")
            meshCastEngine.castToRoku(rokuIp, mediaUrl).fold(
                onSuccess = { msg -> showToast(msg, isSuccess = true) },
                onFailure = { err -> showToast("Roku cast failed: ${err.message}", isSuccess = false) },
            )
        }
    }

    fun launchSystemWirelessDisplay(): Boolean {
        return meshCastEngine.launchSystemCastSettings()
    }

    // ====================================================================
    // SPATIAL PRESENCE MAPPING & AUTONOMOUS TRIGGERS
    // ====================================================================

    private fun initializeSpatialPresence() {
        val initialBle = SpatialPresenceEngine.BluetoothRssiTelemetry()
        val initialRtt = SpatialPresenceEngine.WifiRttTelemetry()
        val initialAcoustic = SpatialPresenceEngine.AcousticRangingTelemetry()
        val initialFused = spatialPresenceEngine.fuseSensors(initialBle, initialRtt, initialAcoustic, bearingDegrees = 35.0)
        spatialPresenceEngine.takeSnapshot(
            nfc = SpatialPresenceEngine.NfcBeamSettings(),
            ble = initialBle,
            rtt = initialRtt,
            acoustic = initialAcoustic,
        )
        spatialPresenceState.value = SpatialPresenceUiState(
            isScanning = false,
            bleTelemetry = initialBle,
            rttTelemetry = initialRtt,
            acousticTelemetry = initialAcoustic,
            fusedCoordinate = initialFused,
            triggerRules = spatialPresenceEngine.getTriggerRules(),
            auditLog = spatialPresenceEngine.getAuditLog(),
            nfcSettings = SpatialPresenceEngine.NfcBeamSettings(),
            operatorAttestationAccepted = true,
        )
    }

    fun startSpatialPresenceMonitoring() {
        activeSpatialJob?.cancel()
        spatialPresenceState.update { it.copy(isScanning = true) }
        activeSpatialJob = viewModelScope.launch {
            showToast("Spatial presence ranging active (BLE / RTT / Acoustic)")
            var tick = 0
            while (true) {
                delay(1500)
                tick++
                val curState = spatialPresenceState.value
                val varianceDelta = ((tick % 5) - 2) * 0.08
                val updatedBle = curState.bleTelemetry.copy(
                    rssiDbm = curState.bleTelemetry.rssiDbm + ((tick % 3) - 1) * 0.8,
                )
                val updatedRtt = curState.rttTelemetry.copy(
                    distanceMm = (curState.rttTelemetry.distanceMm + (varianceDelta * 300).toLong()).coerceAtLeast(100L),
                )
                val updatedAcoustic = curState.acousticTelemetry.copy(
                    timeOfFlightMs = (curState.acousticTelemetry.timeOfFlightMs + varianceDelta * 0.5).coerceAtLeast(0.5),
                )
                val bearing = (35.0 + (tick % 7) * 2.0)
                val fused = spatialPresenceEngine.fuseSensors(updatedBle, updatedRtt, updatedAcoustic, bearingDegrees = bearing)

                val executionMessages = spatialPresenceEngine.evaluateSpatialTriggers(
                    fused = fused,
                    operatorAttested = curState.operatorAttestationAccepted,
                )

                val lastMsg = executionMessages.lastOrNull()
                spatialPresenceState.update { prev ->
                    prev.copy(
                        bleTelemetry = updatedBle,
                        rttTelemetry = updatedRtt,
                        acousticTelemetry = updatedAcoustic,
                        fusedCoordinate = fused,
                        triggerRules = spatialPresenceEngine.getTriggerRules(),
                        auditLog = spatialPresenceEngine.getAuditLog(),
                        lastExecutionEvent = lastMsg ?: prev.lastExecutionEvent,
                    )
                }
                if (lastMsg != null) {
                    showToast(lastMsg, isSuccess = true)
                }
            }
        }
    }

    fun stopSpatialPresenceMonitoring() {
        activeSpatialJob?.cancel()
        activeSpatialJob = null
        spatialPresenceState.update { it.copy(isScanning = false) }
        showToast("Spatial presence monitoring paused")
    }

    fun simulateSpatialRangingStep(targetDistanceMeters: Double) {
        val curState = spatialPresenceState.value
        val targetBleRssi = curState.bleTelemetry.txPowerAt1m - (10.0 * curState.bleTelemetry.pathLossExponent * kotlin.math.log10(targetDistanceMeters.coerceAtLeast(0.05)))
        val targetRttMm = (targetDistanceMeters * 1000.0).toLong()
        val speedOfSound = curState.acousticTelemetry.speedOfSoundMps
        val targetToFMs = ((targetDistanceMeters * 2.0) / speedOfSound) * 1000.0

        val updatedBle = curState.bleTelemetry.copy(rssiDbm = targetBleRssi)
        val updatedRtt = curState.rttTelemetry.copy(distanceMm = targetRttMm)
        val updatedAcoustic = curState.acousticTelemetry.copy(timeOfFlightMs = targetToFMs)

        val fused = spatialPresenceEngine.fuseSensors(updatedBle, updatedRtt, updatedAcoustic, bearingDegrees = 45.0)

        viewModelScope.launch {
            val executionMessages = spatialPresenceEngine.evaluateSpatialTriggers(
                fused = fused,
                operatorAttested = curState.operatorAttestationAccepted,
            )
            val lastMsg = executionMessages.lastOrNull()
            spatialPresenceState.update { prev ->
                prev.copy(
                    bleTelemetry = updatedBle,
                    rttTelemetry = updatedRtt,
                    acousticTelemetry = updatedAcoustic,
                    fusedCoordinate = fused,
                    triggerRules = spatialPresenceEngine.getTriggerRules(),
                    auditLog = spatialPresenceEngine.getAuditLog(),
                    lastExecutionEvent = lastMsg ?: prev.lastExecutionEvent,
                )
            }
            showToast("Simulated target distance: ${String.format("%.2f", targetDistanceMeters)}m (${fused.activeZone.displayName})")
        }
    }

    fun toggleSpatialTriggerRule(ruleId: String) {
        val rules = spatialPresenceEngine.getTriggerRules()
        val rule = rules.find { it.id == ruleId } ?: return
        val updated = rule.copy(isEnabled = !rule.isEnabled)
        spatialPresenceEngine.applyExperimentalRuleSafely(updated)
        spatialPresenceState.update { prev ->
            prev.copy(
                triggerRules = spatialPresenceEngine.getTriggerRules(),
                auditLog = spatialPresenceEngine.getAuditLog(),
            )
        }
        showToast("Trigger '${rule.name}' is now ${if (updated.isEnabled) "ACTIVE" else "DISABLED"}")
    }

    fun toggleTargetSmartDevice(host: String, commandPath: String = "keypress/Power") {
        viewModelScope.launch {
            showToast("Relaying '$commandPath' to smart device ($host)...")
            val result = spatialPresenceEngine.toggleTargetSmartDevice(host, commandPath)
            showToast(result)
        }
    }

    fun updateNfcSensitivity(sensitivityDbm: Int) {
        val clamped = sensitivityDbm.coerceIn(-75, -50)
        spatialPresenceState.update { prev ->
            val updatedNfc = prev.nfcSettings.copy(contactSensitivityDbm = clamped)
            prev.copy(nfcSettings = updatedNfc)
        }
    }

    fun updateNfcOperatorAttestation(attested: Boolean) {
        spatialPresenceState.update { prev ->
            prev.copy(nfcSettings = prev.nfcSettings.copy(operatorAttestationAccepted = attested))
        }
    }

    fun executeNfcBeam(): Boolean {
        val nfc = spatialPresenceState.value.nfcSettings
        return spatialPresenceEngine.validateAndBuildNfcPayload(nfc).fold(
            onSuccess = { payload ->
                showToast("NFC NDEF payload encoded (${payload.size} bytes) at ${nfc.contactSensitivityDbm} dBm", isSuccess = true)
                true
            },
            onFailure = { err ->
                showToast(err.message ?: "NFC Beam failed", isSuccess = false)
                false
            },
        )
    }

    fun setSpatialOperatorAttestation(attested: Boolean) {
        spatialPresenceState.update { it.copy(operatorAttestationAccepted = attested) }
    }

    // ====================================================================
    // AUTONOMOUS SELF-OPTIMIZATION & STRUGGLE ASSISTANCE
    // ====================================================================

    private fun evaluateAssistanceAndStruggle() {
        val config = uiState.value.vaultConfig
        val telemetry = uiState.value.telemetryMap
        val recommendation = assistanceEngine.detectUserStruggle(config, telemetry)
        activeRecommendationState.value = recommendation
    }

    fun dismissGuidedHelp() {
        activeRecommendationState.value = null
    }

    fun executeGuidedHelpAction(actionId: String) {
        when (actionId) {
            "AUTO_OPTIMIZE_REORDER" -> {
                // Auto-reorder priority: shift first provider to end
                val curOrder = uiState.value.vaultConfig.priorityOrder
                if (curOrder.size > 1) {
                    val reordered = curOrder.drop(1) + curOrder.first()
                    viewModelScope.launch {
                        vaultRepository.updatePriorityOrder(reordered)
                        showToast("Self-Optimized: Switched primary to ${reordered.first().shortLabel}")
                    }
                }
                dismissGuidedHelp()
            }
            "RESET_DEFAULT_MODELS" -> {
                viewModelScope.launch {
                    AiProvider.entries.forEach { vaultRepository.resetModelToDefault(it) }
                    showToast("Self-Healing: Reset all Model IDs to defaults")
                }
                dismissGuidedHelp()
            }
            "TEST_ALL_KEYS" -> {
                testAllKeys()
                dismissGuidedHelp()
            }
            "DISMISS" -> {
                dismissGuidedHelp()
            }
            else -> dismissGuidedHelp()
        }
    }

    // ====================================================================
    // AUTONOMOUS RESEARCH & SANDBOX ENGINE CONTROLS
    // ====================================================================

    fun runAutonomousUpgradeSearch() {
        activeResearchJob?.cancel()
        activeResearchJob = viewModelScope.launch {
            researchCrawlState.update {
                it.copy(
                    isCrawling = true,
                    currentPhase = "Initiating Multi-Source Intelligence Scanner...",
                    progressPct = 0.05f,
                )
            }

            val currentConfig = exportBackupJson(includeKeys = false)
            val findings = researchEngine.scourInternetForUpgrades(
                currentConfigSnapshot = currentConfig,
                onProgress = { phase, pct, sources ->
                    researchCrawlState.update { state ->
                        state.copy(
                            currentPhase = phase,
                            progressPct = pct,
                            sourcesScanned = sources,
                        )
                    }
                },
            )

            val patchPrompt = selfHealingSandbox.generateAiStudioPatchPrompt(findings)
            aiStudioPatchState.value = patchPrompt

            researchCrawlState.update {
                it.copy(
                    isCrawling = false,
                    currentPhase = "Scan Finished",
                    progressPct = 1.0f,
                    findings = findings,
                    lastScannedAt = System.currentTimeMillis(),
                )
            }
            showToast("Discovered ${findings.size} intelligence updates")
        }
    }

    fun toggleAutoRunResearch(enabled: Boolean) {
        researchCrawlState.update { it.copy(autoRunEnabled = enabled) }
        viewModelScope.launch {
            vaultRepository.setAutoRunResearch(enabled)
            showToast(if (enabled) "Auto-run scanner enabled" else "Auto-run scanner disabled")
        }
    }

    fun refreshPreflightResourceGuards() {
        val storageDir = getApplication<Application>().filesDir
        val report = PreflightResourceGuards.checkDiskSpace(storageDir)
        val portCheck = PreflightResourceGuards.verifyOrFindFreePort(8089)
        diskReportState.value = report
        portStatusState.value = portCheck
    }

    private fun recordSuccessTelemetry(result: RouteResult.Success) {
        telemetryState.update { current ->
            current.toMutableMap().apply {
                result.failoverAttempts.forEach { attempt ->
                    if (attempt.status != KeyStatus.NOT_SET) {
                        put(
                            attempt.provider,
                            ProviderTelemetry(
                                status = attempt.status,
                                latencyMs = attempt.latencyMs,
                                httpCode = attempt.httpCode,
                                diagnosticMessage = attempt.detail,
                                lastCheckedAt = System.currentTimeMillis(),
                            ),
                        )
                    }
                }
                put(
                    result.provider,
                    ProviderTelemetry(
                        status = KeyStatus.ONLINE_200,
                        latencyMs = result.latencyMs,
                        httpCode = 200,
                        diagnosticMessage = "Verified (${result.model})",
                        lastCheckedAt = System.currentTimeMillis(),
                    ),
                )
            }
        }

        sessionTelemetryState.update { prev ->
            prev.copy(
                totalRequests = prev.totalRequests + 1,
                totalTokens = prev.totalTokens + result.tokensUsed,
                lastProvider = result.provider,
                lastLatencyMs = result.latencyMs,
            )
        }
    }

    private fun recordFailureTelemetry(result: RouteResult.Failure) {
        telemetryState.update { current ->
            current.toMutableMap().apply {
                result.attempts.forEach { attempt ->
                    if (attempt.status != KeyStatus.NOT_SET) {
                        put(
                            attempt.provider,
                            ProviderTelemetry(
                                status = attempt.status,
                                latencyMs = attempt.latencyMs,
                                httpCode = attempt.httpCode,
                                diagnosticMessage = attempt.detail,
                                lastCheckedAt = System.currentTimeMillis(),
                            ),
                        )
                    }
                }
            }
        }
    }

    fun cancelActiveRouting() {
        activeRouteJob?.cancel()
        isRoutingState.value = false
        activeRoutingProviderState.value = null
        showToast("Request stopped")
    }

    fun clearChatHistory() {
        cancelActiveRouting()
        viewModelScope.launch {
            chatRepository.clearHistory()
            showToast("Chat history cleared")
        }
    }

    fun exportBackupJson(includeKeys: Boolean): String {
        val state = uiState.value
        return vaultRepository.exportBackupJson(
            config = state.vaultConfig,
            includeKeys = includeKeys,
            businessProfile = state.businessProfile,
            savedOutputs = state.savedOutputs,
        )
    }

    fun importBackupJson(rawJson: String, onResult: (Result<String>) -> Unit) {
        val parsed = vaultRepository.parseBackupBundle(rawJson)
        parsed.fold(
            onSuccess = { bundle ->
                viewModelScope.launch {
                    vaultRepository.applyBackupConfig(bundle.vaultConfig, bundle.businessProfile)
                    savedOutputRepository.importOutputs(bundle.savedOutputs)
                    val activeCount = listOf(
                        bundle.vaultConfig.geminiKey,
                        bundle.vaultConfig.nvidiaKey,
                        bundle.vaultConfig.openRouterKey,
                    ).count { it.isNotBlank() }
                    val savedCount = bundle.savedOutputs.size
                    val bizNotice = if (bundle.businessProfile != null) ", business profile" else ""
                    val msg = "Restored $activeCount key(s)$bizNotice, and $savedCount saved output(s)."
                    showToast(msg)
                    onResult(Result.success(msg))
                }
            },
            onFailure = { err ->
                val errorMsg = "Invalid backup JSON: ${err.localizedMessage ?: "Malformed structure"}"
                showToast(errorMsg, isSuccess = false)
                onResult(Result.failure(IllegalArgumentException(errorMsg)))
            },
        )
    }

    fun generateDotEnv(includeKeys: Boolean): String =
        vaultRepository.generateDotEnv(uiState.value.vaultConfig, includeKeys)

    fun generateLauncherSh(): String =
        vaultRepository.generateTermuxLauncherSh(uiState.value.vaultConfig)

    fun setPhoenixQuotaMb(mb: Int) {
        val clamped = mb.coerceIn(10, 4096)
        _phoenixQuotaState.update { it.copy(quotaCapBytes = clamped.toLong() * 1024L * 1024L) }
        showToast("Workspace quota cap set to ${clamped} MB")
    }

    fun clearPhoenixScratch() {
        val scratchDir = File(getApplication<Application>().filesDir, "sandbox_cache")
        _phoenixQuotaState.update { WorkspaceQuotaManager.clearTempScratch(it, scratchDir) }
        showToast("Cleared temp/scratch files.")
    }

    fun stagePhoenixCandidate(
        label: String,
        settingsJson: String,
        pluginIds: List<String> = listOf("omni-router", "self-healing-sandbox", "spatial-presence"),
    ) {
        val (next, msg) = PhoenixAbEngine.stageIntoSlotB(
            state = _phoenixAbState.value,
            profileId = "neurocast-core",
            label = label,
            settingsJson = settingsJson,
            pluginIds = pluginIds,
            quotaState = _phoenixQuotaState.value,
        )
        _phoenixAbState.value = next
        showToast(msg, isSuccess = next.slotB != null)
    }

    fun runPhoenixDiagnostics() {
        val (next, report) = PhoenixAbEngine.runDiagnostics(
            state = _phoenixAbState.value,
            quotaState = _phoenixQuotaState.value,
        )
        _phoenixAbState.value = next
        showToast(
            if (report.allPassed) "All 5 slot_b self-diagnostics passed." else "slot_b diagnostics failed — slot_a protected.",
            isSuccess = report.allPassed,
        )
    }

    fun approveAndPromotePhoenixSlotB(userApproved: Boolean) {
        val (next, ok, msg) = PhoenixAbEngine.promoteWithApproval(_phoenixAbState.value, userApproved)
        _phoenixAbState.value = next
        showToast(msg, isSuccess = ok)
    }

    fun rollBackPhoenixSlotA() {
        val (next, ok, msg) = PhoenixAbEngine.rollBackToPrevious(_phoenixAbState.value)
        _phoenixAbState.value = next
        showToast(msg, isSuccess = ok)
    }

    fun sanitizeTextForExport(raw: String): String = SecretSanitizer.sanitizeText(raw)

    override fun onCleared() {
        super.onCleared()
        activeRouteJob?.cancel()
        activePingJob?.cancel()
        activeResearchJob?.cancel()
        activeMeshScanJob?.cancel()
        activeSpatialJob?.cancel()
        activeGeneratorJobs.values.forEach { it.cancel() }
        activeGeneratorJobs.clear()
        singlePingJobs.values.forEach { it.cancel() }
        singlePingJobs.clear()
        keyDebounceJobs.values.forEach { it.cancel() }
        keyDebounceJobs.clear()
        profileDebounceJob?.cancel()
        routerEngine.shutdown()
    }
}

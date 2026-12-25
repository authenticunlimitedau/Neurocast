package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.hardening.BinaryCodecAndInspector
import com.example.system.hardening.PreflightResourceGuards
import com.example.system.hardening.StreamTransformEngine
import com.example.system.research.BreakthroughFinding
import com.example.system.research.ResearchCrawlState
import com.example.system.research.SandboxValidationStatus
import com.example.ui.OmniUiState
import com.example.ui.components.OmniGlassCard
import com.example.ui.components.OmniLivePulseDot
import com.example.ui.components.OmniSectionHeader
import com.example.ui.components.OmniShimmerSkeleton
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CodeBlockBg
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ElectricVioletContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonCyanContainer
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OmniIcons
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusOnlineBg
import com.example.ui.theme.StatusRateLimited
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceObsidian
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

import com.example.system.phoenix.PhoenixAbEngine
import com.example.system.phoenix.PhoenixAbState
import com.example.system.phoenix.WorkspaceQuotaState

@Composable
fun SettingsScreen(
    uiState: OmniUiState,
    onScourInternet: () -> Unit,
    onToggleAutoRun: (Boolean) -> Unit,
    onRefreshGuards: () -> Unit,
    onRepeatLastAction: () -> Boolean,
    onShowToast: (String, Boolean) -> Unit = { _, _ -> },
    phoenixQuotaState: WorkspaceQuotaState = WorkspaceQuotaState(),
    phoenixAbState: PhoenixAbState = PhoenixAbEngine.createInitial(),
    onSetPhoenixQuotaMb: (Int) -> Unit = {},
    onClearPhoenixScratch: () -> Unit = {},
    onStagePhoenixCandidate: (String, String) -> Unit = { _, _ -> },
    onRunPhoenixDiagnostics: () -> Unit = {},
    onApproveAndPromotePhoenixSlotB: (Boolean) -> Unit = {},
    onRollBackPhoenixSlotA: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var copiedPatch by remember { mutableStateOf(false) }

    LaunchedEffect(copiedPatch) {
        if (copiedPatch) {
            delay(1800)
            copiedPatch = false
        }
    }

    // Hardening Lab interactive state
    var streamTestInput by remember {
        mutableStateOf("ERROR 10:14:22 Auth token rejected\nINFO 10:14:25 Session started\nWARN 10:14:28 Rate limit approaching\nDEBUG 10:14:30 Ping 42ms")
    }
    var streamTestFilter by remember { mutableStateOf("ERROR|WARN") }
    var streamTestResult by remember { mutableStateOf<List<String>>(emptyList()) }

    var magicInspectionResult by remember { mutableStateOf<BinaryCodecAndInspector.FileTypeClassification?>(null) }
    var stringsScraperResult by remember { mutableStateOf<BinaryCodecAndInspector.ScrapedStringResult?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header & Autonomous Research Trigger Card
            item(key = "research_control_card") {
                AutonomousCrawlerHeaderCard(
                    researchState = uiState.researchState,
                    onScourInternet = {
                        onScourInternet()
                        onShowToast("Initiated multi-source intelligence crawl", true)
                    },
                    onToggleAutoRun = { enabled ->
                        onToggleAutoRun(enabled)
                        onShowToast(if (enabled) "Autonomous background crawl enabled" else "Background crawl disabled", true)
                    },
                )
            }

            // Preflight Resource Guards Status Card
            item(key = "preflight_guards_card") {
                PreflightGuardsCard(
                    diskReport = uiState.diskReport,
                    portStatus = uiState.portStatus,
                    onRefresh = {
                        onRefreshGuards()
                        onShowToast("Resource guards refreshed", true)
                    },
                )
            }

            // Phoenix Core & SCALE Invariants Card (slot_a/slot_b rollback, 80%/100% quota gate)
            item(key = "phoenix_scale_card") {
                PhoenixScaleSection(
                    quotaState = phoenixQuotaState,
                    abState = phoenixAbState,
                    onSetQuotaMb = onSetPhoenixQuotaMb,
                    onClearScratch = onClearPhoenixScratch,
                    onStageCandidate = onStagePhoenixCandidate,
                    onRunDiagnostics = onRunPhoenixDiagnostics,
                    onApproveAndPromote = onApproveAndPromotePhoenixSlotB,
                    onRollBack = onRollBackPhoenixSlotA,
                )
            }

            // Replay Buffer / Last Action Status
            uiState.lastReplayAction?.let { lastAction ->
                item(key = "replay_buffer_card") {
                    OmniGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = NeonCyan.copy(alpha = 0.5f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    OmniLivePulseDot(color = NeonCyan)
                                    Text(
                                        text = "Replay Buffer: Last Action Available",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NeonCyan,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = "[${lastAction.actionType}] ${lastAction.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val success = onRepeatLastAction()
                                    if (success) {
                                        onShowToast("Replayed: ${lastAction.label}", true)
                                    }
                                },
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("settings_repeat_last_action_button"),
                                border = BorderStroke(1.dp, NeonCyan),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                            ) {
                                Text("Repeat (!!)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Hardening Interactive Test Bench
            item(key = "hardening_test_bench") {
                OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OmniSectionHeader(
                            title = stringResource(R.string.settings_hardening_lab_title),
                            subtitle = "Zero-copy line streams, magic-byte inspection, and string scraping on device.",
                            badgeText = "POSIX Hardening",
                            badgeColor = NeonCyan,
                            icon = Icons.Outlined.Memory,
                        )

                        // Stream Filter Test
                        OutlinedTextField(
                            value = streamTestFilter,
                            onValueChange = { streamTestFilter = it },
                            label = { Text("Stream Regex Filter (grep -E)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hardening_filter_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = BorderHairline,
                            ),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val lines = streamTestInput.lines()
                                    streamTestResult = StreamTransformEngine.executePipeline(
                                        inputLines = lines,
                                        grepPattern = streamTestFilter,
                                    )
                                    onShowToast("Stream filter matched ${streamTestResult.size} lines", true)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("test_stream_filter_button"),
                                border = BorderStroke(1.dp, NeonCyan),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                            ) {
                                Text("Run Stream Grep")
                            }

                            OutlinedButton(
                                onClick = {
                                    // Test sample PNG magic bytes + URI payload
                                    val samplePng = byteArrayOf(
                                        0x89.toByte(), 0x50.toByte(), 0x4E.toByte(), 0x47.toByte(),
                                        0x0D.toByte(), 0x0A.toByte(), 0x1A.toByte(), 0x0A.toByte(),
                                    ) + "https://omnirouter.app/device-id-550e8400-e29b-41d4-a716-446655440000".toByteArray(Charsets.US_ASCII)
                                    magicInspectionResult = BinaryCodecAndInspector.classifyMagicBytes(samplePng)
                                    stringsScraperResult = BinaryCodecAndInspector.scrapeStrings(samplePng)
                                    onShowToast("Magic bytes classified: ${magicInspectionResult?.mimeType}", true)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("test_magic_inspector_button"),
                                border = BorderStroke(1.dp, ElectricViolet),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricViolet),
                            ) {
                                Text("Test Magic Bytes")
                            }
                        }

                        if (streamTestResult.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = CodeBlockBg,
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "Stream Filter Output (${streamTestResult.size} lines):",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan,
                                    )
                                    streamTestResult.forEach { line ->
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = TextPrimary,
                                        )
                                    }
                                }
                            }
                        }

                        magicInspectionResult?.let { info ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = CodeBlockBg,
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "Classification: ${info.description} [${info.mimeType}]",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ElectricViolet,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    stringsScraperResult?.discoveredUris?.firstOrNull()?.let { uri ->
                                        Text(
                                            text = "Extracted URI: $uri",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = TextSecondary,
                                        )
                                    }
                                    stringsScraperResult?.discoveredUuids?.firstOrNull()?.let { uuid ->
                                        Text(
                                            text = "Extracted UUID: $uuid",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = TextSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Chronological Update & Rollback Log
            item(key = "update_log_header") {
                Text(
                    text = stringResource(R.string.settings_update_log_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            if (uiState.researchState.findings.isEmpty()) {
                item(key = "empty_findings") {
                    OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.TravelExplore,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = "No Breakthroughs Crawled Yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Tap \"Scour Internet for Upgrades\" to crawl GitHub, Reddit, and arXiv for high-speed streaming and AI routing breakthroughs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            } else {
                items(
                    items = uiState.researchState.findings,
                    key = { it.id },
                ) { finding ->
                    BreakthroughCard(finding = finding)
                }
            }

            // AI Studio Next-Gen Patch Generator Box
            item(key = "ai_studio_patch_box") {
                val patchContent = if (uiState.aiStudioPatchText.isNotBlank()) {
                    uiState.aiStudioPatchText
                } else {
                    "Tap \"Scour Internet for Upgrades\" to generate a synthesized next-generation patch prompt block ready to paste into Google AI Studio."
                }

                OmniGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = ElectricViolet.copy(alpha = 0.55f),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_patch_box_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = ElectricViolet,
                                fontWeight = FontWeight.Bold,
                            )

                            Button(
                                onClick = {
                                    clipboard.setText(AnnotatedString(patchContent))
                                    copiedPatch = true
                                    onShowToast("AI Studio patch prompt copied", true)
                                },
                                enabled = uiState.aiStudioPatchText.isNotBlank(),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("copy_ai_studio_patch_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (copiedPatch) StatusOnlineBg else ElectricVioletContainer,
                                    contentColor = if (copiedPatch) StatusOnline else ElectricViolet,
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (copiedPatch) StatusOnline else ElectricViolet,
                                ),
                            ) {
                                Icon(
                                    imageVector = if (copiedPatch) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (copiedPatch) "Copied!" else stringResource(R.string.settings_copy_patch_button))
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = CodeBlockBg,
                            border = BorderStroke(1.dp, BorderHairline),
                        ) {
                            Text(
                                text = patchContent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }

            item(key = "settings_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun AutonomousCrawlerHeaderCard(
    researchState: ResearchCrawlState,
    onScourInternet: () -> Unit,
    onToggleAutoRun: (Boolean) -> Unit,
) {
    OmniGlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = NeonCyan.copy(alpha = 0.5f),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.TravelExplore,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(24.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.settings_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }

            // Scour button with live progress
            Button(
                onClick = onScourInternet,
                enabled = !researchState.isCrawling,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("scour_internet_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan,
                    contentColor = OledBlack,
                    disabledContainerColor = NeonCyan.copy(alpha = 0.45f),
                    disabledContentColor = OledBlack,
                ),
            ) {
                if (researchState.isCrawling) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = OledBlack,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_scouring_progress),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_scour_button),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (researchState.isCrawling) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { researchState.progressPct },
                        modifier = Modifier.fillMaxWidth(),
                        color = NeonCyan,
                        trackColor = SurfaceContainer,
                    )
                    Text(
                        text = researchState.currentPhase,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                    )
                }
            }

            // Auto-Run Switch
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = SurfaceSlate,
                border = BorderStroke(1.dp, BorderHairline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_auto_run_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(R.string.settings_auto_run_sub),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                    Switch(
                        checked = researchState.autoRunEnabled,
                        onCheckedChange = onToggleAutoRun,
                        modifier = Modifier.testTag("auto_run_research_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OledBlack,
                            checkedTrackColor = NeonCyan,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = SurfaceCard,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun PreflightGuardsCard(
    diskReport: PreflightResourceGuards.DiskSpaceReport?,
    portStatus: PreflightResourceGuards.PortCheckResult?,
    onRefresh: () -> Unit,
) {
    OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Security,
                        contentDescription = null,
                        tint = StatusOnline,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.settings_resource_guards_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = StatusOnline,
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(36.dp).testTag("refresh_preflight_guards_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh resource guards",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // StatFs Disk status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Storage,
                    contentDescription = null,
                    tint = if (diskReport?.isSafe == true) StatusOnline else StatusError,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Storage Headroom: ${diskReport?.humanReadableAvailable ?: "Probing..."} free of ${diskReport?.humanReadableTotal ?: "..."}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                )
            }

            // Port availability
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.NetworkCheck,
                    contentDescription = null,
                    tint = StatusOnline,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Socket Port Binding: :${portStatus?.assignedPort ?: 8089} (${if (portStatus?.isAvailable == true) "Desired port free" else "Allocated dynamic safe port"})",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                )
            }

            // Threshold policy
            Text(
                text = "Payload Safety Guard: Files > 10 MB automatically channeled to chunked background workers.",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
        }
    }
}

@Composable
private fun BreakthroughCard(finding: BreakthroughFinding) {
    val statusBg = when (finding.status) {
        SandboxValidationStatus.VERIFIED_AND_APPLIED -> StatusOnlineBg
        SandboxValidationStatus.QUEUED_FOR_AI_STUDIO -> ElectricVioletContainer
        SandboxValidationStatus.PURGED_AND_REVERTED -> StatusErrorBg
    }
    val statusFg = when (finding.status) {
        SandboxValidationStatus.VERIFIED_AND_APPLIED -> StatusOnline
        SandboxValidationStatus.QUEUED_FOR_AI_STUDIO -> ElectricViolet
        SandboxValidationStatus.PURGED_AND_REVERTED -> StatusError
    }

    OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusBg,
                    border = BorderStroke(1.dp, statusFg.copy(alpha = 0.6f)),
                ) {
                    Text(
                        text = finding.status.badgeLabel,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = statusFg,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Text(
                    text = finding.category.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                )
            }

            Text(
                text = finding.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
            )

            Text(
                text = "Source: ${finding.sourceName} (${finding.sourceUrl})",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )

            Text(
                text = finding.summary,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )

            if (!finding.diagnosticDetails.isNullOrBlank()) {
                Text(
                    text = "Sandbox Audit: ${finding.diagnosticDetails}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (finding.status == SandboxValidationStatus.PURGED_AND_REVERTED) StatusError else StatusOnline,
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = CodeBlockBg,
                border = BorderStroke(1.dp, BorderHairline),
            ) {
                Text(
                    text = finding.declarativeRuleJson,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(8.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = TextPrimary,
                )
            }
        }
    }
}

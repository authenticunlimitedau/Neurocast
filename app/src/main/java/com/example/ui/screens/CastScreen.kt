package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.hardening.MeshCastEngine
import com.example.ui.OmniUiState
import com.example.ui.components.OmniGlassCard
import com.example.ui.components.OmniGuidedHelpOverlay
import com.example.ui.components.OmniLivePulseDot
import com.example.ui.components.OmniSectionHeader
import com.example.ui.components.OmniShimmerSkeleton
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CastSkyBlue
import com.example.ui.theme.CastSkyBlueContainer
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonCyanContainer
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OmniIcons
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.SurfaceObsidian
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

data class MeshCastTarget(
    val id: String,
    val name: String,
    val protocol: String,
    val defaultPort: Int,
    val ipHint: String,
    val isOnline: Boolean,
)

@Composable
fun CastScreen(
    uiState: OmniUiState,
    onShowToast: (String, Boolean) -> Unit = { _, _ -> },
    onScanMesh: () -> Unit = {},
    onCastToRoku: (String, String) -> Unit = { _, _ -> },
    onLaunchWirelessDisplay: () -> Unit = {},
    onExecuteGuidedAction: (String) -> Unit = {},
    onDismissGuidedHelp: () -> Unit = {},
    onNavigateToVault: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) }

    // Tab 0: Screen Share & Miracast state
    var operatorAttestationScreenShare by rememberSaveable { mutableStateOf(true) }

    // Tab 1: URL / Stream Casting state
    var mediaUrlInput by rememberSaveable { mutableStateOf("") }
    var selectedTargetDeviceName by rememberSaveable { mutableStateOf("Roku Ultra / Streaming Stick") }
    var selectedTargetDeviceIp by rememberSaveable { mutableStateOf("192.168.1.105") }

    // Tab 2: File Beam state
    var selectedBeamProtocol by rememberSaveable { mutableStateOf("Wi-Fi Direct P2P") }
    var operatorAttestationFileBeam by rememberSaveable { mutableStateOf(true) }
    var lastBeamedFileName by rememberSaveable { mutableStateOf<String?>(null) }

    // Tab 2 File Beam Launcher
    val fileBeamLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            val mimeType = context.contentResolver.getType(uri) ?: "*/*"
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            lastBeamedFileName = uri.lastPathSegment ?: "Shared Asset"
            context.startActivity(Intent.createChooser(shareIntent, "Beam File via Wi-Fi / Bluetooth Direct"))
            onShowToast("Dispatching media beam for $lastBeamedFileName...", true)
        }
    }

    // Default Fallback Mesh Targets if local subnet probing is pending
    val defaultMeshTargets = remember {
        listOf(
            MeshCastTarget("roku_ecp", "Roku Ultra / Streaming Stick", "Roku ECP (HTTP)", 8060, "192.168.1.105", true),
            MeshCastTarget("google_chromecast", "Google Chromecast / Google TV", "Google Cast / DIAL", 8009, "192.168.1.112", true),
            MeshCastTarget("samsung_smartview", "Samsung Smart View / SmartThings TV", "Miracast / DLNA", 7676, "192.168.1.120", true),
            MeshCastTarget("windows_display", "Windows 11 Wireless Display (Desktop)", "Miracast Wi-Fi Direct", 7236, "192.168.1.135", true),
            MeshCastTarget("chromebook_companion", "Chromebook Wireless Companion", "Chromecast / mDNS", 8009, "192.168.1.140", true),
        )
    }

    // Merge discovered targets with defaults
    val displayedMeshTargets = remember(uiState.discoveredCastDevices) {
        if (uiState.discoveredCastDevices.isNotEmpty()) {
            uiState.discoveredCastDevices.map { discovered ->
                MeshCastTarget(
                    id = discovered.id,
                    name = discovered.name,
                    protocol = discovered.protocol.displayName,
                    defaultPort = discovered.port,
                    ipHint = discovered.host,
                    isOnline = discovered.isOnline,
                )
            }
        } else {
            defaultMeshTargets
        }
    }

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
            // Interactive Autonomous Struggle Assistance Overlay (if active)
            if (uiState.activeRecommendation != null) {
                item(key = "guided_assistance_hud") {
                    OmniGuidedHelpOverlay(
                        recommendation = uiState.activeRecommendation,
                        onExecuteAction = { actionId ->
                            if (actionId == "OPEN_VAULT") {
                                onNavigateToVault()
                            } else {
                                onExecuteGuidedAction(actionId)
                            }
                        },
                        onDismiss = onDismissGuidedHelp,
                    )
                }
            }

            // Header Card
            item(key = "cast_header_card") {
                OmniGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = CastSkyBlue.copy(alpha = 0.5f),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = OmniIcons.Cast,
                                    contentDescription = null,
                                    tint = CastSkyBlue,
                                    modifier = Modifier.size(24.dp),
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.cast_title),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = "Mesh Network & Wireless Display Hub",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CastSkyBlue,
                                    )
                                }
                            }
                            OmniLivePulseDot(color = CastSkyBlue)
                        }

                        Text(
                            text = stringResource(R.string.cast_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )

                        // 4 Dedicated Feature Sub-Tabs
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CastSubTabPill(
                                title = stringResource(R.string.cast_tab_screen_share),
                                selected = selectedSubTab == 0,
                                onClick = { selectedSubTab = 0 },
                                modifier = Modifier.weight(1f).testTag("cast_tab_screen_share"),
                            )
                            CastSubTabPill(
                                title = stringResource(R.string.cast_tab_link_stream),
                                selected = selectedSubTab == 1,
                                onClick = { selectedSubTab = 1 },
                                modifier = Modifier.weight(1f).testTag("cast_tab_link_stream"),
                            )
                            CastSubTabPill(
                                title = stringResource(R.string.cast_tab_file_beam),
                                selected = selectedSubTab == 2,
                                onClick = { selectedSubTab = 2 },
                                modifier = Modifier.weight(1f).testTag("cast_tab_file_beam"),
                            )
                            CastSubTabPill(
                                title = stringResource(R.string.cast_tab_devices),
                                selected = selectedSubTab == 3,
                                onClick = { selectedSubTab = 3 },
                                modifier = Modifier.weight(1f).testTag("cast_tab_devices"),
                            )
                        }
                    }
                }
            }

            // Tab Content
            when (selectedSubTab) {
                // ============================================================
                // 1. SCREEN SHARE & MIRACAST TAB
                // ============================================================
                0 -> {
                    item(key = "tab_screen_share_content") {
                        OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                OmniSectionHeader(
                                    title = "Device Screen Mirroring",
                                    subtitle = "Cast and mirror this Android screen to Windows 11 Wireless Display, Roku, Samsung Smart View, or Chromebook.",
                                    badgeText = "Miracast / P2P",
                                    badgeColor = CastSkyBlue,
                                    icon = OmniIcons.ScreenShare,
                                )

                                // Live Active Target Pill
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SurfaceSlate,
                                    border = BorderStroke(1.dp, BorderHairline),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column {
                                            Text(
                                                text = "Target Receiver",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted,
                                            )
                                            Text(
                                                text = selectedTargetDeviceName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = CastSkyBlue,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { selectedSubTab = 3 },
                                            modifier = Modifier.heightIn(min = 36.dp),
                                            border = BorderStroke(1.dp, BorderGlass),
                                        ) {
                                            Text("Change Target", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        }
                                    }
                                }

                                // High-Assurance Operator Attestation Checkbox
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { operatorAttestationScreenShare = !operatorAttestationScreenShare }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Checkbox(
                                        checked = operatorAttestationScreenShare,
                                        onCheckedChange = { operatorAttestationScreenShare = it },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = CastSkyBlue,
                                            uncheckedColor = TextMuted,
                                        ),
                                        modifier = Modifier.testTag("operator_attestation_screen_share_checkbox"),
                                    )
                                    Text(
                                        text = "Operator Attestation: Target receiver is an authorized, permitted display asset on this local network.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (operatorAttestationScreenShare) TextPrimary else TextMuted,
                                    )
                                }

                                Button(
                                    onClick = {
                                        if (operatorAttestationScreenShare) {
                                            onLaunchWirelessDisplay()
                                            launchSystemCastSettings(context)
                                            onShowToast("Opening system Cast & Wireless Display selector...", true)
                                        } else {
                                            onShowToast("Please confirm operator attestation checkbox first.", false)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("launch_system_cast_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CastSkyBlue,
                                        contentColor = OledBlack,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = OmniIcons.Cast,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.cast_trigger_system_share),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }

                                // Technical Telemetry & Compatibility Guide
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SurfaceSlate,
                                    border = BorderStroke(1.dp, BorderHairline),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "Display Protocol Compatibility & Hotkeys:",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = CastSkyBlue,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "• Windows 10/11 Desktop: Press Win + K to open wireless display receiver or search 'Wireless Display' in Start.\n" +
                                                "• Roku TV / Streaming Player: Go to Settings → System → Screen Mirroring → Always Allow.\n" +
                                                "• Samsung Smart View TV: Select 'Screen Sharing (Smart View)' in the TV source menu.\n" +
                                                "• Chromebook Companion: Ensure phone and Chromebook share the same Wi-Fi SSID and Bluetooth is enabled.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "Transmission: 1080p @ 60 FPS",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = StatusOnline,
                                            )
                                            Text(
                                                text = "Latency: ~18ms Low-Delay",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = TextMuted,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ============================================================
                // 2. URL & YOUTUBE MEDIA STREAM CASTER TAB
                // ============================================================
                1 -> {
                    item(key = "tab_link_stream_content") {
                        OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                OmniSectionHeader(
                                    title = "URL & Media Stream Caster",
                                    subtitle = "Beam YouTube videos, direct MP4 streams, or HLS (.m3u8) feeds directly into local receivers.",
                                    badgeText = "Direct Stream",
                                    badgeColor = NeonCyan,
                                    icon = OmniIcons.Link,
                                )

                                // Target Receiver Selection
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SurfaceSlate,
                                    border = BorderStroke(1.dp, BorderHairline),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column {
                                            Text(
                                                text = "Beaming To",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted,
                                            )
                                            Text(
                                                text = "$selectedTargetDeviceName ($selectedTargetDeviceIp)",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = NeonCyan,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { selectedSubTab = 3 },
                                            modifier = Modifier.heightIn(min = 36.dp),
                                            border = BorderStroke(1.dp, BorderGlass),
                                        ) {
                                            Text("Change Target", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = mediaUrlInput,
                                    onValueChange = { mediaUrlInput = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("media_url_input"),
                                    label = { Text("Stream URL (YouTube, MP4, HLS, Web)") },
                                    placeholder = {
                                        Text(
                                            text = stringResource(R.string.cast_input_url_hint),
                                            color = TextMuted,
                                        )
                                    },
                                    trailingIcon = {
                                        if (mediaUrlInput.isNotBlank()) {
                                            IconButton(onClick = { mediaUrlInput = "" }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Clear,
                                                    contentDescription = "Clear input",
                                                    tint = TextMuted,
                                                )
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = NeonCyan,
                                        unfocusedBorderColor = BorderHairline,
                                        cursorColor = NeonCyan,
                                    ),
                                )

                                // Preset stream chips
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { mediaUrlInput = "https://www.youtube.com/watch?v=dQw4w9WgXcQ" },
                                        modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                                        border = BorderStroke(1.dp, BorderHairline),
                                    ) {
                                        Text("YouTube 4K", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    OutlinedButton(
                                        onClick = { mediaUrlInput = "http://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4" },
                                        modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                                        border = BorderStroke(1.dp, BorderHairline),
                                    ) {
                                        Text("Direct MP4", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    OutlinedButton(
                                        onClick = { mediaUrlInput = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8" },
                                        modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                                        border = BorderStroke(1.dp, BorderHairline),
                                    ) {
                                        Text("HLS Stream", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                }

                                // Real Roku ECP invocation button (if Roku is selected or applicable)
                                if (selectedTargetDeviceName.contains("Roku", ignoreCase = true)) {
                                    Button(
                                        onClick = {
                                            val url = mediaUrlInput.trim()
                                            if (url.isNotBlank()) {
                                                onCastToRoku(selectedTargetDeviceIp, url)
                                            } else {
                                                onShowToast("Please enter a media or YouTube link first", false)
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("cast_to_roku_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = NeonCyan,
                                            contentColor = OledBlack,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = OmniIcons.PlayStream,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Beam to Roku Receiver (ECP Port 8060)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                // General External Broadcast Intent Button
                                OutlinedButton(
                                    onClick = {
                                        val url = mediaUrlInput.trim()
                                        if (url.isNotBlank()) {
                                            launchMediaStreamIntent(context, url)
                                            onShowToast("Broadcasting stream to $selectedTargetDeviceName...", true)
                                        } else {
                                            onShowToast("Please enter a media or web link first", false)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("cast_media_stream_button"),
                                    border = BorderStroke(1.dp, NeonCyan),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                                ) {
                                    Icon(
                                        imageVector = OmniIcons.Cast,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.cast_cast_url_button),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }
                }

                // ============================================================
                // 3. MEDIA & FILE BEAM TAB
                // ============================================================
                2 -> {
                    item(key = "tab_file_beam_content") {
                        OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                OmniSectionHeader(
                                    title = "Media & File Beam",
                                    subtitle = "Send local audio recordings, videos, or AI output backups to nearby desktops and smart receivers.",
                                    badgeText = "Wi-Fi Direct / BT",
                                    badgeColor = ElectricViolet,
                                    icon = OmniIcons.Wifi,
                                )

                                // Protocol Selector Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf("Wi-Fi Direct P2P", "Bluetooth Nearby", "Localhost Bridge").forEach { protocol ->
                                        val isSelected = selectedBeamProtocol == protocol
                                        Surface(
                                            onClick = { selectedBeamProtocol = protocol },
                                            modifier = Modifier.weight(1f).heightIn(min = 38.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSelected) ElectricViolet.copy(alpha = 0.2f) else SurfaceSlate,
                                            border = BorderStroke(1.dp, if (isSelected) ElectricViolet else BorderHairline),
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
                                                Text(
                                                    text = protocol,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isSelected) ElectricViolet else TextSecondary,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                )
                                            }
                                        }
                                    }
                                }

                                // Operator Attestation
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { operatorAttestationFileBeam = !operatorAttestationFileBeam }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Checkbox(
                                        checked = operatorAttestationFileBeam,
                                        onCheckedChange = { operatorAttestationFileBeam = it },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = ElectricViolet,
                                            uncheckedColor = TextMuted,
                                        ),
                                        modifier = Modifier.testTag("operator_attestation_file_beam_checkbox"),
                                    )
                                    Text(
                                        text = "Operator Attestation: File beam target is an authorized and company-owned/permitted receiver.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (operatorAttestationFileBeam) TextPrimary else TextMuted,
                                    )
                                }

                                Button(
                                    onClick = {
                                        if (operatorAttestationFileBeam) {
                                            fileBeamLauncher.launch("*/*")
                                        } else {
                                            onShowToast("Please check operator attestation checkbox first.", false)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("beam_file_picker_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElectricViolet,
                                        contentColor = TextPrimary,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = OmniIcons.Tv,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Select Media File to Beam",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }

                                if (lastBeamedFileName != null) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = SurfaceSlate,
                                        border = BorderStroke(1.dp, BorderHairline),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = StatusOnline,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "Last Beamed Asset: $lastBeamedFileName",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = TextPrimary,
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "Supported target systems: Windows 10/11 Nearby Sharing, Google Quick Share on Chromebook, Samsung Quick Share, or Android Wi-Fi Direct.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }

                // ============================================================
                // 4. DEVICE MESH SCANNER & TELEMETRY TAB
                // ============================================================
                3 -> {
                    item(key = "tab_devices_header") {
                        OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                OmniSectionHeader(
                                    title = "Active Device Mesh",
                                    subtitle = "Network subnet discovery for wireless displays, Roku ECP, and Cast receivers.",
                                    badgeText = "${displayedMeshTargets.size} Available",
                                    badgeColor = StatusOnline,
                                    modifier = Modifier.weight(1f),
                                )

                                Button(
                                    onClick = { onScanMesh() },
                                    enabled = !uiState.isScanningMesh,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CastSkyBlue,
                                        contentColor = OledBlack,
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("rescan_mesh_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (uiState.isScanningMesh) "Scanning..." else "Rescan",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.isScanningMesh) {
                        item(key = "mesh_scanning_shimmer") {
                            OmniShimmerSkeleton(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(72.dp),
                            )
                        }
                    }

                    items(displayedMeshTargets, key = { it.id }) { target ->
                        val isSelected = target.name == selectedTargetDeviceName
                        OmniGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            backgroundColor = SurfaceObsidian,
                            borderColor = if (isSelected) CastSkyBlue else BorderGlass,
                            isActiveGlow = isSelected,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = OmniIcons.Tv,
                                        contentDescription = null,
                                        tint = if (isSelected) CastSkyBlue else TextSecondary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = target.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            if (isSelected) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = CastSkyBlueContainer,
                                                ) {
                                                    Text(
                                                        text = "ACTIVE",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = CastSkyBlue,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${target.protocol} · :${target.defaultPort} · ${target.ipHint}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = TextMuted,
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        selectedTargetDeviceName = target.name
                                        selectedTargetDeviceIp = target.ipHint
                                        selectedSubTab = 0 // Switch to Screen Share
                                        onShowToast("Paired with ${target.name} ($selectedTargetDeviceIp)", true)
                                    },
                                    modifier = Modifier.heightIn(min = 40.dp).testTag("connect_${target.id}"),
                                    border = BorderStroke(1.dp, if (isSelected) CastSkyBlue else BorderHairline),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = if (isSelected) CastSkyBlue else TextPrimary,
                                    ),
                                ) {
                                    Text(if (isSelected) "Paired" else "Select")
                                }
                            }
                        }
                    }

                    // Network Mesh Telemetry Summary
                    item(key = "mesh_network_summary") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceSlate,
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Subnet Discovery & Protocol Architecture:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CastSkyBlue,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "• Roku ECP: Direct HTTP REST on port 8060 (/launch/837 for YouTube, /input for streams).\n" +
                                        "• Google Cast & DIAL: HTTP discovery on port 8008/8009 with MIME-typed streaming intents.\n" +
                                        "• Miracast Wi-Fi Direct: P2P discovery on port 7236 for Windows 10/11 & Samsung Smart View.\n" +
                                        "• Predictive Self-Optimization: RPM and failure velocity monitored with one-tap remedies.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "cast_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun CastSubTabPill(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 44.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) CastSkyBlueContainer else OledBlack,
        border = BorderStroke(1.dp, if (selected) CastSkyBlue else BorderGlass),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) CastSkyBlue else TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

private fun launchSystemCastSettings(context: Context) {
    val castIntent = Intent(Settings.ACTION_CAST_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (castIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(castIntent)
    } else {
        val fallbackIntent = Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (fallbackIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(fallbackIntent)
        }
    }
}

private fun launchMediaStreamIntent(context: Context, url: String) {
    val uri = Uri.parse(url)
    val mimeType = when {
        url.contains(".mp4") -> "video/mp4"
        url.contains(".m3u8") -> "application/x-mpegURL"
        url.contains(".mp3") -> "audio/mpeg"
        else -> "video/*"
    }
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(Intent.createChooser(viewIntent, "Cast Stream to Device"))
}

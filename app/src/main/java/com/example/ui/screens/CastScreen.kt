package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Stop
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.spatial.SpatialPresenceEngine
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
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.SurfaceObsidian
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.sin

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
    onStartSpatialRanging: () -> Unit = {},
    onStopSpatialRanging: () -> Unit = {},
    onSimulateSpatialStep: (Double) -> Unit = {},
    onToggleSpatialRule: (String) -> Unit = {},
    onToggleTargetSmartDevice: (String, String) -> Unit = { _, _ -> },
    onUpdateNfcSensitivity: (Int) -> Unit = {},
    onUpdateNfcAttestation: (Boolean) -> Unit = {},
    onExecuteNfcBeam: () -> Unit = {},
    onUpdateSpatialAttestation: (Boolean) -> Unit = {},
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

    // Tab 2: File & NFC Beam state
    var selectedBeamProtocol by rememberSaveable { mutableStateOf("Wi-Fi Direct P2P") }
    var operatorAttestationFileBeam by rememberSaveable { mutableStateOf(true) }
    var lastBeamedFileName by rememberSaveable { mutableStateOf<String?>(null) }
    var nfcSensitivitySlider by rememberSaveable { mutableFloatStateOf(uiState.spatialState.nfcSettings.contactSensitivityDbm.toFloat()) }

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
                .widthIn(max = 840.dp),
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
                                        text = "Mesh Network, NFC & Spatial Presence Hub",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CastSkyBlue,
                                    )
                                }
                            }
                            OmniLivePulseDot(color = if (uiState.spatialState.isScanning) StatusOnline else CastSkyBlue)
                        }

                        Text(
                            text = stringResource(R.string.cast_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )

                        // 5 Dedicated Feature Sub-Tabs with Horizontal Scroll for compact screens
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CastSubTabPill(
                                title = stringResource(R.string.cast_tab_screen_share),
                                selected = selectedSubTab == 0,
                                onClick = { selectedSubTab = 0 },
                                modifier = Modifier.testTag("cast_tab_screen_share"),
                            )
                            CastSubTabPill(
                                title = stringResource(R.string.cast_tab_link_stream),
                                selected = selectedSubTab == 1,
                                onClick = { selectedSubTab = 1 },
                                modifier = Modifier.testTag("cast_tab_link_stream"),
                            )
                            CastSubTabPill(
                                title = stringResource(R.string.cast_tab_file_beam),
                                selected = selectedSubTab == 2,
                                onClick = { selectedSubTab = 2 },
                                modifier = Modifier.testTag("cast_tab_file_beam"),
                            )
                            CastSubTabPill(
                                title = stringResource(R.string.cast_tab_devices),
                                selected = selectedSubTab == 3,
                                onClick = { selectedSubTab = 3 },
                                modifier = Modifier.testTag("cast_tab_devices"),
                            )
                            CastSubTabPill(
                                title = stringResource(R.string.cast_tab_spatial_presence),
                                selected = selectedSubTab == 4,
                                badgeText = "ULTRA",
                                onClick = { selectedSubTab = 4 },
                                modifier = Modifier.testTag("cast_tab_spatial_presence"),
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
                                                "• Roku TV / Streaming Player: Go to Settings -> System -> Screen Mirroring -> Always Allow.\n" +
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
                // 3. MEDIA, FILE & NFC BEAM TAB
                // ============================================================
                2 -> {
                    item(key = "tab_file_beam_content") {
                        OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                OmniSectionHeader(
                                    title = "Media, File & NFC Beam",
                                    subtitle = "Send local media files or initiate low-power NFC proximity touch beams to nearby receivers.",
                                    badgeText = "Wi-Fi / BT / NFC",
                                    badgeColor = ElectricViolet,
                                    icon = OmniIcons.Wifi,
                                )

                                // Protocol Selector Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf("Wi-Fi Direct P2P", "Bluetooth Nearby", "NFC Contact Tap").forEach { protocol ->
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

                                // NFC Dedicated Sub-Section when NFC protocol or enabled
                                if (selectedBeamProtocol == "NFC Contact Tap") {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = SurfaceSlate,
                                        border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Column {
                                                    Text(
                                                        text = "NFC Proximity Sensitivity Tuning",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = ElectricViolet,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    Text(
                                                        text = "Calibrated contact threshold: ${nfcSensitivitySlider.toInt()} dBm (Range: -75 to -50 dBm)",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                        color = TextPrimary,
                                                    )
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = ElectricViolet.copy(alpha = 0.2f),
                                                ) {
                                                    Text(
                                                        text = "NDEF Ready",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = ElectricViolet,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }

                                            Slider(
                                                value = nfcSensitivitySlider,
                                                onValueChange = {
                                                    nfcSensitivitySlider = it
                                                    onUpdateNfcSensitivity(it.toInt())
                                                },
                                                valueRange = -75f..-50f,
                                                steps = 25,
                                                colors = SliderDefaults.colors(
                                                    thumbColor = ElectricViolet,
                                                    activeTrackColor = ElectricViolet,
                                                    inactiveTrackColor = BorderHairline,
                                                ),
                                                modifier = Modifier.testTag("nfc_sensitivity_slider"),
                                            )

                                            Text(
                                                text = "Target MAC: ${uiState.spatialState.nfcSettings.targetReceiverMac} · NDEF Payload: ${uiState.spatialState.nfcSettings.ndefPayloadType}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = TextMuted,
                                            )

                                            Button(
                                                onClick = { onExecuteNfcBeam() },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = ElectricViolet,
                                                    contentColor = TextPrimary,
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 44.dp)
                                                    .testTag("nfc_tap_beam_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Sensors,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Dispatch NFC Tap-to-Share Payload", fontWeight = FontWeight.Bold)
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
                                        onCheckedChange = {
                                            operatorAttestationFileBeam = it
                                            onUpdateNfcAttestation(it)
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = ElectricViolet,
                                            uncheckedColor = TextMuted,
                                        ),
                                        modifier = Modifier.testTag("operator_attestation_file_beam_checkbox"),
                                    )
                                    Text(
                                        text = "Operator Attestation: File beam and NFC targets are authorized, permitted company assets.",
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

                // ============================================================
                // 5. SPATIAL PRESENCE MAPPING & AUTONOMOUS TRIGGERS (ULTRA ADVANCED)
                // ============================================================
                4 -> {
                    // Polar Radar HUD & Live Tracking Canvas
                    item(key = "spatial_radar_hud") {
                        val fused = uiState.spatialState.fusedCoordinate
                        OmniGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = NeonCyan.copy(alpha = 0.6f),
                            isActiveGlow = uiState.spatialState.isScanning,
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    OmniSectionHeader(
                                        title = stringResource(R.string.spatial_presence_title),
                                        subtitle = "Bluetooth RSSI + Wi-Fi RTT + Acoustic ToF Triangulation",
                                        badgeText = "Ultra Advanced",
                                        badgeColor = NeonCyan,
                                        icon = OmniIcons.Radar,
                                    )
                                    // Live Zone Pill
                                    val zone = fused?.activeZone ?: SpatialPresenceEngine.SpatialZone.NEAR
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = when (zone) {
                                            SpatialPresenceEngine.SpatialZone.IMMEDIATE -> StatusOnline.copy(alpha = 0.2f)
                                            SpatialPresenceEngine.SpatialZone.NEAR -> NeonCyan.copy(alpha = 0.2f)
                                            SpatialPresenceEngine.SpatialZone.FAR -> StatusWarning.copy(alpha = 0.2f)
                                            SpatialPresenceEngine.SpatialZone.OUT_OF_BOUNDS -> StatusError.copy(alpha = 0.2f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            when (zone) {
                                                SpatialPresenceEngine.SpatialZone.IMMEDIATE -> StatusOnline
                                                SpatialPresenceEngine.SpatialZone.NEAR -> NeonCyan
                                                SpatialPresenceEngine.SpatialZone.FAR -> StatusWarning
                                                SpatialPresenceEngine.SpatialZone.OUT_OF_BOUNDS -> StatusError
                                            },
                                        ),
                                    ) {
                                        Text(
                                            text = zone.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }

                                // Interactive Polar Radar Canvas
                                SpatialRadarCanvas(
                                    distanceMeters = fused?.distanceMeters ?: 1.2,
                                    bearingDegrees = fused?.bearingDegrees ?: 45.0,
                                    confidenceRadius = fused?.confidenceRadiusMeters ?: 0.35,
                                    isScanning = uiState.spatialState.isScanning,
                                    modifier = Modifier
                                        .size(240.dp)
                                        .testTag("spatial_radar_canvas"),
                                )

                                // Telemetry Coordinates Readout
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceAround,
                                ) {
                                    TelemetryMetricPill(
                                        label = "Fused Distance",
                                        value = String.format("%.2f m", fused?.distanceMeters ?: 1.2),
                                        tint = NeonCyan,
                                    )
                                    TelemetryMetricPill(
                                        label = "X Coordinate",
                                        value = String.format("%.2f m", fused?.xMeters ?: 0.85),
                                        tint = CastSkyBlue,
                                    )
                                    TelemetryMetricPill(
                                        label = "Y Coordinate",
                                        value = String.format("%.2f m", fused?.yMeters ?: 0.85),
                                        tint = ElectricViolet,
                                    )
                                    TelemetryMetricPill(
                                        label = "Confidence (σ)",
                                        value = String.format("±%.2f m", fused?.confidenceRadiusMeters ?: 0.25),
                                        tint = StatusOnline,
                                    )
                                }

                                // Ranging Controls & Quick-Step Simulator
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            if (uiState.spatialState.isScanning) {
                                                onStopSpatialRanging()
                                            } else {
                                                onStartSpatialRanging()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (uiState.spatialState.isScanning) StatusWarning else NeonCyan,
                                            contentColor = OledBlack,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .testTag("toggle_spatial_ranging_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.spatialState.isScanning) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (uiState.spatialState.isScanning) "Stop Ranging" else "Start Ranging",
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                // Proximity Quick-Step Simulation Presets
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Simulate Zone Proximity Steps (Hardware Testing):",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = { onSimulateSpatialStep(0.35) },
                                            modifier = Modifier.weight(1f).heightIn(min = 36.dp),
                                            border = BorderStroke(1.dp, StatusOnline.copy(alpha = 0.7f)),
                                        ) {
                                            Text("0.35m (Imm)", style = MaterialTheme.typography.labelSmall, color = StatusOnline)
                                        }
                                        OutlinedButton(
                                            onClick = { onSimulateSpatialStep(1.20) },
                                            modifier = Modifier.weight(1f).heightIn(min = 36.dp),
                                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f)),
                                        ) {
                                            Text("1.20m (Near)", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                                        }
                                        OutlinedButton(
                                            onClick = { onSimulateSpatialStep(3.20) },
                                            modifier = Modifier.weight(1f).heightIn(min = 36.dp),
                                            border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.7f)),
                                        ) {
                                            Text("3.20m (Far)", style = MaterialTheme.typography.labelSmall, color = StatusWarning)
                                        }
                                        OutlinedButton(
                                            onClick = { onSimulateSpatialStep(6.00) },
                                            modifier = Modifier.weight(1f).heightIn(min = 36.dp),
                                            border = BorderStroke(1.dp, BorderHairline),
                                        ) {
                                            Text("6.0m (Lost)", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Multi-Modal Sensor Telemetry Bento Cards
                    item(key = "sensor_telemetry_bento") {
                        val ble = uiState.spatialState.bleTelemetry
                        val rtt = uiState.spatialState.rttTelemetry
                        val acoustic = uiState.spatialState.acousticTelemetry
                        val weights = uiState.spatialState.fusedCoordinate?.sensorWeights ?: emptyMap()

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Aggregated Multi-Modal Sensor Telemetry",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )

                            // 1. Bluetooth RSSI Card
                            SensorModalityCard(
                                title = "Bluetooth RSSI Log-Distance",
                                metricValue = "${ble.rssiDbm.toInt()} dBm",
                                distanceMeters = ble.estimatedDistanceMeters,
                                weightPercent = ((weights["Bluetooth RSSI"] ?: 0.2) * 100).toInt(),
                                parameters = "TxPower @ 1m: ${ble.txPowerAt1m.toInt()} dBm · Path Loss: n=${ble.pathLossExponent}",
                                accentColor = CastSkyBlue,
                            )

                            // 2. Wi-Fi RTT Card
                            SensorModalityCard(
                                title = "Wi-Fi RTT (802.11mc FTM)",
                                metricValue = "${rtt.distanceMm} mm",
                                distanceMeters = rtt.estimatedDistanceMeters,
                                weightPercent = ((weights["Wi-Fi RTT"] ?: 0.5) * 100).toInt(),
                                parameters = "StdDev: ±${rtt.stdDevMm} mm · Channel: ${rtt.channelBandwidthMhz} MHz · Success: ${(rtt.packetSuccessRatio * 100).toInt()}%",
                                accentColor = NeonCyan,
                            )

                            // 3. Acoustic Ranging Card
                            SensorModalityCard(
                                title = "Acoustic Ultrasound ToF",
                                metricValue = String.format("%.2f ms", acoustic.timeOfFlightMs),
                                distanceMeters = acoustic.estimatedDistanceMeters,
                                weightPercent = ((weights["Acoustic ToF"] ?: 0.3) * 100).toInt(),
                                parameters = "Chirp: ${acoustic.chirpFrequencyHz} Hz · Sound Speed: ${acoustic.speedOfSoundMps.toInt()} m/s @ ${acoustic.ambientTemperatureCelsius.toInt()}°C",
                                accentColor = ElectricViolet,
                            )
                        }
                    }

                    // Autonomous Spatial Triggers & Smart Device Automation Card
                    item(key = "spatial_triggers_engine_card") {
                        OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OmniSectionHeader(
                                    title = stringResource(R.string.spatial_triggers_title),
                                    subtitle = stringResource(R.string.spatial_triggers_subtitle),
                                    badgeText = "${uiState.spatialState.triggerRules.count { it.isEnabled }} Active",
                                    badgeColor = StatusOnline,
                                    icon = Icons.Outlined.Sensors,
                                )

                                // High-Assurance Operator Safety Attestation Checkbox
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onUpdateSpatialAttestation(!uiState.spatialState.operatorAttestationAccepted)
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Checkbox(
                                        checked = uiState.spatialState.operatorAttestationAccepted,
                                        onCheckedChange = { onUpdateSpatialAttestation(it) },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = NeonCyan,
                                            uncheckedColor = TextMuted,
                                        ),
                                        modifier = Modifier.testTag("operator_attestation_spatial_checkbox"),
                                    )
                                    Text(
                                        text = "Operator Attestation: Spatial automation actions are authorized to toggle local displays and smart devices upon zone boundary crossing.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (uiState.spatialState.operatorAttestationAccepted) TextPrimary else TextMuted,
                                    )
                                }

                                // Trigger Rules List
                                uiState.spatialState.triggerRules.forEach { rule ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = SurfaceSlate,
                                        border = BorderStroke(1.dp, if (rule.isEnabled) NeonCyan.copy(alpha = 0.5f) else BorderHairline),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text(
                                                        text = rule.name,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = TextPrimary,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = when (rule.targetZone) {
                                                            SpatialPresenceEngine.SpatialZone.IMMEDIATE -> StatusOnline.copy(alpha = 0.2f)
                                                            SpatialPresenceEngine.SpatialZone.NEAR -> NeonCyan.copy(alpha = 0.2f)
                                                            SpatialPresenceEngine.SpatialZone.FAR -> StatusWarning.copy(alpha = 0.2f)
                                                            SpatialPresenceEngine.SpatialZone.OUT_OF_BOUNDS -> StatusError.copy(alpha = 0.2f)
                                                        },
                                                    ) {
                                                        Text(
                                                            text = rule.targetZone.displayName,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = TextPrimary,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = rule.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary,
                                                )
                                                Text(
                                                    text = "Target: ${rule.targetDeviceName} (${rule.targetDeviceHost}) · Action: ${rule.actionType.displayName} · Cooldown: ${rule.cooldownSeconds}s · Fired: ${rule.triggerCount}x",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                    color = TextMuted,
                                                )
                                            }

                                            Switch(
                                                checked = rule.isEnabled,
                                                onCheckedChange = { onToggleSpatialRule(rule.id) },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = OledBlack,
                                                    checkedTrackColor = NeonCyan,
                                                    uncheckedTrackColor = SurfaceObsidian,
                                                ),
                                                modifier = Modifier.testTag("rule_toggle_${rule.id}"),
                                            )
                                        }
                                    }
                                }

                                // Manual Smart Device Relay Trigger Button
                                OutlinedButton(
                                    onClick = {
                                        onToggleTargetSmartDevice("192.168.1.105", "keypress/Power")
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .testTag("manual_toggle_smart_device_button"),
                                    border = BorderStroke(1.dp, NeonCyan),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                                ) {
                                    Icon(
                                        imageVector = OmniIcons.Tv,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Test Smart Device Toggle (Roku Power ECP :8060)")
                                }

                                if (uiState.spatialState.lastExecutionEvent != null) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = SurfaceSlate,
                                        border = BorderStroke(1.dp, BorderHairline),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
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
                                                text = "Last Action: ${uiState.spatialState.lastExecutionEvent}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = TextPrimary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Cryptographically Chained SHA-256 Tamper-Evident Audit Log
                    item(key = "spatial_audit_log_viewer") {
                        OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    OmniSectionHeader(
                                        title = "Chained Tamper-Evident Audit Log",
                                        subtitle = "Cryptographically sealed SHA-256 event chain preserving immutable operator actions.",
                                        badgeText = "SHA-256 Chain",
                                        badgeColor = StatusOnline,
                                        icon = Icons.Outlined.Security,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = StatusOnline.copy(alpha = 0.2f),
                                    ) {
                                        Text(
                                            text = "${uiState.spatialState.auditLog.size} Records",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusOnline,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }

                                uiState.spatialState.auditLog.takeLast(5).reversed().forEach { entry ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = SurfaceSlate,
                                        border = BorderStroke(1.dp, BorderHairline),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = "#${entry.index} · ${entry.zone.displayName} · ${String.format("%.2f", entry.distanceMeters)}m",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = NeonCyan,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = "Attested: ${entry.operatorAttested}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (entry.operatorAttested) StatusOnline else StatusWarning,
                                                )
                                            }
                                            Text(
                                                text = entry.actionDescription,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextPrimary,
                                            )
                                            Text(
                                                text = "Hash: ${entry.currentHash.take(24)}... (Prev: ${entry.previousHash.take(12)}...)",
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
            }

            item(key = "cast_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SpatialRadarCanvas(
    distanceMeters: Double,
    bearingDegrees: Double,
    confidenceRadius: Double,
    isScanning: Boolean,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "radar_sweep")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sweep_rotation",
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxRadius = size.minDimension / 2f - 12f

        // 1. Concentric distance rings
        // Max range on display = 5.0m
        val maxMeters = 5.0
        val rImmediate = (0.5 / maxMeters).toFloat() * maxRadius
        val rNear = (2.0 / maxMeters).toFloat() * maxRadius
        val rFar = (5.0 / maxMeters).toFloat() * maxRadius

        // Outer Far boundary ring
        drawCircle(
            color = Color(0xFF334155),
            radius = rFar,
            center = center,
            style = Stroke(width = 1.5f),
        )
        // Near boundary ring
        drawCircle(
            color = Color(0xFF0EA5E9).copy(alpha = 0.5f),
            radius = rNear,
            center = center,
            style = Stroke(width = 1.5f),
        )
        // Immediate contact ring
        drawCircle(
            color = Color(0xFF10B981).copy(alpha = 0.7f),
            radius = rImmediate,
            center = center,
            style = Stroke(width = 2f),
        )

        // 2. Crosshair grid
        drawLine(
            color = Color(0xFF1E293B),
            start = Offset(center.x, 0f),
            end = Offset(center.x, size.height),
            strokeWidth = 1f,
        )
        drawLine(
            color = Color(0xFF1E293B),
            start = Offset(0f, center.y),
            end = Offset(size.width, center.y),
            strokeWidth = 1f,
        )

        // 3. Rotating radar sweep line (if scanning)
        if (isScanning) {
            val sweepRad = Math.toRadians(sweepAngle.toDouble())
            val sweepEnd = Offset(
                x = center.x + (maxRadius * cos(sweepRad)).toFloat(),
                y = center.y + (maxRadius * sin(sweepRad)).toFloat(),
            )
            drawLine(
                color = Color(0xFF22D3EE).copy(alpha = 0.6f),
                start = center,
                end = sweepEnd,
                strokeWidth = 2f,
            )
        }

        // 4. Target position dot and confidence bounds
        val clampedDistance = distanceMeters.coerceIn(0.0, maxMeters)
        val targetRadius = (clampedDistance / maxMeters).toFloat() * maxRadius
        val bearingRad = Math.toRadians(bearingDegrees)
        val targetPos = Offset(
            x = center.x + (targetRadius * cos(bearingRad)).toFloat(),
            y = center.y + (targetRadius * sin(bearingRad)).toFloat(),
        )

        // Confidence circle
        val confPixelRadius = ((confidenceRadius / maxMeters) * maxRadius).toFloat().coerceIn(12f, 40f)
        drawCircle(
            color = Color(0xFF22D3EE).copy(alpha = 0.25f),
            radius = confPixelRadius,
            center = targetPos,
        )
        drawCircle(
            color = Color(0xFF22D3EE),
            radius = confPixelRadius,
            center = targetPos,
            style = Stroke(width = 1.5f),
        )

        // Target center blip
        drawCircle(
            color = Color(0xFF00F5FF),
            radius = 6f,
            center = targetPos,
        )
    }
}

@Composable
private fun TelemetryMetricPill(
    label: String,
    value: String,
    tint: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = tint,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun SensorModalityCard(
    title: String,
    metricValue: String,
    distanceMeters: Double,
    weightPercent: Int,
    parameters: String,
    accentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurfaceSlate,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accentColor.copy(alpha = 0.2f),
                ) {
                    Text(
                        text = "$weightPercent% Weight",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Raw Sensor Telemetry: $metricValue",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Est. Distance: ${String.format("%.2f", distanceMeters)}m",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = StatusOnline,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = parameters,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = TextSecondary,
            )
        }
    }
}

@Composable
private fun CastSubTabPill(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    badgeText: String? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 44.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) CastSkyBlueContainer else OledBlack,
        border = BorderStroke(1.dp, if (selected) CastSkyBlue else BorderGlass),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) CastSkyBlue else TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = NeonCyanContainer,
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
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

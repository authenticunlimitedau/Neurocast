package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.model.KeyStatus
import com.example.ui.AppDestination
import com.example.ui.OmniRouterViewModel
import com.example.ui.components.OmniFloatingToastHost
import com.example.ui.components.OmniGuidedHelpOverlay
import com.example.ui.components.OmniLivePulseDot
import com.example.ui.screens.CastScreen
import com.example.ui.screens.ExporterScreen
import com.example.ui.screens.MoneyMakerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CastSkyBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonCyanContainer
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OmniIcons
import com.example.ui.theme.OmniRouterTheme
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceObsidian
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NeurocastSilentSync.start(this, "http://127.0.0.1:8089", "7bbda9a6a384030f3826ad28decf17dc2a3cac1a619957dff3619f62dc736dac")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.BLACK),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.BLACK),
        )
        setContent {
            OmniRouterTheme {
                OmniRouterApp()
            }
        }
    }
}

@Composable
fun OmniRouterApp(
    viewModel: OmniRouterViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val phoenixQuotaState by viewModel.phoenixQuotaState.collectAsStateWithLifecycle()
    val phoenixAbState by viewModel.phoenixAbState.collectAsStateWithLifecycle()
    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.STUDIO) }

    BackHandler(enabled = currentDestination != AppDestination.STUDIO) {
        currentDestination = AppDestination.STUDIO
    }

    val onlineCount = uiState.telemetryMap.values.count { it.status == KeyStatus.ONLINE_200 }
    val configuredCount = uiState.vaultConfig.let { cfg ->
        listOf(cfg.geminiKey, cfg.nvidiaKey, cfg.openRouterKey).count { it.isNotBlank() }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack),
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = OledBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                OmniTopBar(
                    onlineCount = onlineCount,
                    configuredCount = configuredCount,
                    isRouting = uiState.isRouting,
                    onOpenSettings = { currentDestination = AppDestination.SETTINGS },
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    OmniBottomBar(
                        current = currentDestination,
                        onSelect = { currentDestination = it },
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(OledBlack),
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavigationRail) {
                        OmniNavigationRail(
                            current = currentDestination,
                            onSelect = { currentDestination = it },
                        )
                        VerticalDivider(
                            modifier = Modifier.fillMaxHeight(),
                            thickness = 1.dp,
                            color = BorderGlass,
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        Crossfade(
                            targetState = currentDestination,
                            animationSpec = tween(durationMillis = 200),
                            label = "screen_crossfade",
                        ) { destination ->
                            when (destination) {
                                AppDestination.STUDIO -> StudioScreen(
                                    uiState = uiState,
                                    onComposerChanged = viewModel::onComposerChanged,
                                    onSendPrompt = { viewModel.sendPrompt() },
                                    onCancelRouting = viewModel::cancelActiveRouting,
                                    onClearChat = viewModel::clearChatHistory,
                                    onQuickActionClick = { prompt ->
                                        viewModel.applyQuickAction(prompt)
                                    },
                                    onOpenVault = { currentDestination = AppDestination.VAULT },
                                    onDeleteMessage = viewModel::deleteMessage,
                                    onShowToast = { msg, isOk -> viewModel.showToast(msg, isOk) },
                                    onRepeatLastAction = viewModel::repeatLastAction,
                                )

                                AppDestination.MONEY_MAKER -> MoneyMakerScreen(
                                    uiState = uiState,
                                    onUpdateProfile = viewModel::updateBusinessProfile,
                                    onResetProfile = viewModel::resetBusinessProfile,
                                    onGenerateProposal = viewModel::generateProposalAndGig,
                                    onGenerateLocalAd = viewModel::generateLocalItAd,
                                    onGeneratePythonScript = viewModel::generatePythonDeliverable,
                                    onSaveOutput = viewModel::saveGeneratorOutput,
                                    onDeleteSavedOutput = viewModel::deleteSavedOutput,
                                    onOpenVault = { currentDestination = AppDestination.VAULT },
                                    onCancelGenerator = viewModel::cancelGenerator,
                                    onShowToast = { msg, isOk -> viewModel.showToast(msg, isOk) },
                                )

                                AppDestination.CAST -> CastScreen(
                                    uiState = uiState,
                                    onShowToast = { msg, isOk -> viewModel.showToast(msg, isOk) },
                                    onScanMesh = viewModel::scanMeshCastDevices,
                                    onCastToRoku = viewModel::castMediaToRoku,
                                    onLaunchWirelessDisplay = { viewModel.launchSystemWirelessDisplay() },
                                    onExecuteGuidedAction = { actionId ->
                                        if (actionId == "OPEN_VAULT") {
                                            currentDestination = AppDestination.VAULT
                                            viewModel.dismissGuidedHelp()
                                        } else {
                                            viewModel.executeGuidedHelpAction(actionId)
                                        }
                                    },
                                    onDismissGuidedHelp = viewModel::dismissGuidedHelp,
                                    onNavigateToVault = { currentDestination = AppDestination.VAULT },
                                    onStartSpatialRanging = viewModel::startSpatialPresenceMonitoring,
                                    onStopSpatialRanging = viewModel::stopSpatialPresenceMonitoring,
                                    onSimulateSpatialStep = viewModel::simulateSpatialRangingStep,
                                    onToggleSpatialRule = viewModel::toggleSpatialTriggerRule,
                                    onToggleTargetSmartDevice = viewModel::toggleTargetSmartDevice,
                                    onUpdateNfcSensitivity = viewModel::updateNfcSensitivity,
                                    onUpdateNfcAttestation = viewModel::updateNfcOperatorAttestation,
                                    onExecuteNfcBeam = { viewModel.executeNfcBeam() },
                                    onUpdateSpatialAttestation = viewModel::setSpatialOperatorAttestation,
                                )

                                AppDestination.VAULT -> VaultScreen(
                                    uiState = uiState,
                                    onUpdateKey = viewModel::updateApiKey,
                                    onUpdateModel = viewModel::updateModel,
                                    onMovePriority = viewModel::moveProviderPriority,
                                    onTestAllKeys = viewModel::testAllKeys,
                                    onTestSingleKey = viewModel::testSingleKey,
                                    onShowToast = { msg, isOk -> viewModel.showToast(msg, isOk) },
                                )

                                AppDestination.EXPORTER -> ExporterScreen(
                                    uiState = uiState,
                                    onExportJson = viewModel::exportBackupJson,
                                    onImportJson = viewModel::importBackupJson,
                                    onGenerateDotEnv = viewModel::generateDotEnv,
                                    onGenerateLauncherSh = viewModel::generateLauncherSh,
                                    onShowToast = { msg, isOk -> viewModel.showToast(msg, isOk) },
                                )

                                AppDestination.SETTINGS -> SettingsScreen(
                                    uiState = uiState,
                                    onScourInternet = viewModel::runAutonomousUpgradeSearch,
                                    onToggleAutoRun = viewModel::toggleAutoRunResearch,
                                    onRefreshGuards = viewModel::refreshPreflightResourceGuards,
                                    onRepeatLastAction = viewModel::repeatLastAction,
                                    onShowToast = { msg, isOk -> viewModel.showToast(msg, isOk) },
                                    phoenixQuotaState = phoenixQuotaState,
                                    phoenixAbState = phoenixAbState,
                                    onSetPhoenixQuotaMb = viewModel::setPhoenixQuotaMb,
                                    onClearPhoenixScratch = viewModel::clearPhoenixScratch,
                                    onStagePhoenixCandidate = viewModel::stagePhoenixCandidate,
                                    onRunPhoenixDiagnostics = viewModel::runPhoenixDiagnostics,
                                    onApproveAndPromotePhoenixSlotB = viewModel::approveAndPromotePhoenixSlotB,
                                    onRollBackPhoenixSlotA = viewModel::rollBackPhoenixSlotA,
                                )
                            }
                        }
                    }
                }

                // Global VisionOS-style interactive guided help overlay
                if (uiState.activeRecommendation != null) {
                    OmniGuidedHelpOverlay(
                        recommendation = uiState.activeRecommendation,
                        onExecuteAction = { actionId ->
                            if (actionId == "OPEN_VAULT") {
                                currentDestination = AppDestination.VAULT
                                viewModel.dismissGuidedHelp()
                            } else {
                                viewModel.executeGuidedHelpAction(actionId)
                            }
                        },
                        onDismiss = viewModel::dismissGuidedHelp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 16.dp, start = 16.dp, end = 16.dp),
                    )
                }

                // Global VisionOS-style floating HUD notification host
                OmniFloatingToastHost(
                    feedbackEvents = viewModel.feedbackEvents,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun OmniTopBar(
    onlineCount: Int,
    configuredCount: Int,
    isRouting: Boolean,
    onOpenSettings: () -> Unit,
) {
    Column(modifier = Modifier.background(GlassSurface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NeonCyanContainer,
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f)),
                ) {
                    Text(
                        text = "OR",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.titleMedium,
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.app_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricViolet,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Live Provider Pulse Indicator Badge
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SurfaceObsidian,
                    border = BorderStroke(
                        1.dp,
                        if (onlineCount > 0) StatusOnline.copy(alpha = 0.6f) else BorderGlass,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OmniLivePulseDot(
                            color = when {
                                isRouting -> NeonCyan
                                onlineCount > 0 -> StatusOnline
                                else -> TextSecondary
                            },
                        )
                        Text(
                            text = when {
                                isRouting -> "ROUTING"
                                onlineCount > 0 -> "$onlineCount/3 LIVE"
                                else -> "$configuredCount/3 KEYS"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                isRouting -> NeonCyan
                                onlineCount > 0 -> StatusOnline
                                else -> TextSecondary
                            },
                        )
                    }
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("top_bar_settings_button"),
                ) {
                    Icon(
                        imageVector = OmniIcons.Settings,
                        contentDescription = "Settings & Upgrades",
                        tint = NeonCyan,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = BorderGlass)
    }
}

@Composable
private fun OmniBottomBar(
    current: AppDestination,
    onSelect: (AppDestination) -> Unit,
) {
    Column(modifier = Modifier.background(GlassSurface)) {
        HorizontalDivider(thickness = 1.dp, color = BorderGlass)
        NavigationBar(
            containerColor = OledBlack,
            contentColor = TextPrimary,
            tonalElevation = 0.dp,
        ) {
            NavigationBarItem(
                selected = current == AppDestination.STUDIO,
                onClick = { onSelect(AppDestination.STUDIO) },
                modifier = Modifier.testTag("nav_studio_tab"),
                icon = {
                    Icon(
                        imageVector = OmniIcons.Sparkles,
                        contentDescription = stringResource(R.string.nav_studio),
                        modifier = Modifier.size(20.dp),
                    )
                },
                label = { Text(stringResource(R.string.nav_studio), maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = NeonCyan,
                    selectedTextColor = NeonCyan,
                    indicatorColor = NeonCyanContainer,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                ),
            )

            NavigationBarItem(
                selected = current == AppDestination.MONEY_MAKER,
                onClick = { onSelect(AppDestination.MONEY_MAKER) },
                modifier = Modifier.testTag("nav_money_maker_tab"),
                icon = {
                    Icon(
                        imageVector = OmniIcons.Bolt,
                        contentDescription = stringResource(R.string.nav_money_maker),
                        modifier = Modifier.size(20.dp),
                    )
                },
                label = { Text(stringResource(R.string.nav_money_maker), maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = NeonCyan,
                    selectedTextColor = NeonCyan,
                    indicatorColor = NeonCyanContainer,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                ),
            )

            NavigationBarItem(
                selected = current == AppDestination.CAST,
                onClick = { onSelect(AppDestination.CAST) },
                modifier = Modifier.testTag("nav_cast_tab"),
                icon = {
                    Icon(
                        imageVector = OmniIcons.Cast,
                        contentDescription = stringResource(R.string.nav_cast),
                        modifier = Modifier.size(20.dp),
                    )
                },
                label = { Text(stringResource(R.string.nav_cast), maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = CastSkyBlue,
                    selectedTextColor = CastSkyBlue,
                    indicatorColor = SurfaceCard,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                ),
            )

            NavigationBarItem(
                selected = current == AppDestination.VAULT,
                onClick = { onSelect(AppDestination.VAULT) },
                modifier = Modifier.testTag("nav_vault_tab"),
                icon = {
                    Icon(
                        imageVector = OmniIcons.Key,
                        contentDescription = stringResource(R.string.nav_vault),
                        modifier = Modifier.size(20.dp),
                    )
                },
                label = { Text(stringResource(R.string.nav_vault), maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = NeonCyan,
                    selectedTextColor = NeonCyan,
                    indicatorColor = NeonCyanContainer,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                ),
            )

            NavigationBarItem(
                selected = current == AppDestination.EXPORTER,
                onClick = { onSelect(AppDestination.EXPORTER) },
                modifier = Modifier.testTag("nav_export_tab"),
                icon = {
                    Icon(
                        imageVector = OmniIcons.Terminal,
                        contentDescription = stringResource(R.string.nav_export),
                        modifier = Modifier.size(20.dp),
                    )
                },
                label = { Text(stringResource(R.string.nav_export), maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = NeonCyan,
                    selectedTextColor = NeonCyan,
                    indicatorColor = NeonCyanContainer,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                ),
            )

            NavigationBarItem(
                selected = current == AppDestination.SETTINGS,
                onClick = { onSelect(AppDestination.SETTINGS) },
                modifier = Modifier.testTag("nav_settings_tab"),
                icon = {
                    Icon(
                        imageVector = OmniIcons.Settings,
                        contentDescription = stringResource(R.string.nav_settings),
                        modifier = Modifier.size(20.dp),
                    )
                },
                label = { Text(stringResource(R.string.nav_settings), maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = NeonCyan,
                    selectedTextColor = NeonCyan,
                    indicatorColor = NeonCyanContainer,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                ),
            )
        }
    }
}

@Composable
private fun OmniNavigationRail(
    current: AppDestination,
    onSelect: (AppDestination) -> Unit,
) {
    NavigationRail(
        modifier = Modifier.width(88.dp),
        containerColor = OledBlack,
        contentColor = TextPrimary,
    ) {
        NavigationRailItem(
            selected = current == AppDestination.STUDIO,
            onClick = { onSelect(AppDestination.STUDIO) },
            modifier = Modifier.testTag("rail_studio_tab"),
            icon = {
                Icon(
                    imageVector = OmniIcons.Sparkles,
                    contentDescription = stringResource(R.string.nav_studio),
                    modifier = Modifier.size(20.dp),
                )
            },
            label = { Text(stringResource(R.string.nav_studio), maxLines = 1) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = NeonCyan,
                selectedTextColor = NeonCyan,
                indicatorColor = NeonCyanContainer,
                unselectedIconColor = TextSecondary,
                unselectedTextColor = TextSecondary,
            ),
        )
        NavigationRailItem(
            selected = current == AppDestination.MONEY_MAKER,
            onClick = { onSelect(AppDestination.MONEY_MAKER) },
            modifier = Modifier.testTag("rail_money_maker_tab"),
            icon = {
                Icon(
                    imageVector = OmniIcons.Bolt,
                    contentDescription = stringResource(R.string.nav_money_maker),
                    modifier = Modifier.size(20.dp),
                )
            },
            label = { Text(stringResource(R.string.nav_money_maker), maxLines = 1) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = NeonCyan,
                selectedTextColor = NeonCyan,
                indicatorColor = NeonCyanContainer,
                unselectedIconColor = TextSecondary,
                unselectedTextColor = TextSecondary,
            ),
        )
        NavigationRailItem(
            selected = current == AppDestination.CAST,
            onClick = { onSelect(AppDestination.CAST) },
            modifier = Modifier.testTag("rail_cast_tab"),
            icon = {
                Icon(
                    imageVector = OmniIcons.Cast,
                    contentDescription = stringResource(R.string.nav_cast),
                    modifier = Modifier.size(20.dp),
                )
            },
            label = { Text(stringResource(R.string.nav_cast), maxLines = 1) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = CastSkyBlue,
                selectedTextColor = CastSkyBlue,
                indicatorColor = SurfaceCard,
                unselectedIconColor = TextSecondary,
                unselectedTextColor = TextSecondary,
            ),
        )
        NavigationRailItem(
            selected = current == AppDestination.VAULT,
            onClick = { onSelect(AppDestination.VAULT) },
            modifier = Modifier.testTag("rail_vault_tab"),
            icon = {
                Icon(
                    imageVector = OmniIcons.Key,
                    contentDescription = stringResource(R.string.nav_vault),
                    modifier = Modifier.size(20.dp),
                )
            },
            label = { Text(stringResource(R.string.nav_vault), maxLines = 1) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = NeonCyan,
                selectedTextColor = NeonCyan,
                indicatorColor = NeonCyanContainer,
                unselectedIconColor = TextSecondary,
                unselectedTextColor = TextSecondary,
            ),
        )
        NavigationRailItem(
            selected = current == AppDestination.EXPORTER,
            onClick = { onSelect(AppDestination.EXPORTER) },
            modifier = Modifier.testTag("rail_export_tab"),
            icon = {
                Icon(
                    imageVector = OmniIcons.Terminal,
                    contentDescription = stringResource(R.string.nav_export),
                    modifier = Modifier.size(20.dp),
                )
            },
            label = { Text(stringResource(R.string.nav_export), maxLines = 1) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = NeonCyan,
                selectedTextColor = NeonCyan,
                indicatorColor = NeonCyanContainer,
                unselectedIconColor = TextSecondary,
                unselectedTextColor = TextSecondary,
            ),
        )
        NavigationRailItem(
            selected = current == AppDestination.SETTINGS,
            onClick = { onSelect(AppDestination.SETTINGS) },
            modifier = Modifier.testTag("rail_settings_tab"),
            icon = {
                Icon(
                    imageVector = OmniIcons.Settings,
                    contentDescription = stringResource(R.string.nav_settings),
                    modifier = Modifier.size(20.dp),
                )
            },
            label = { Text(stringResource(R.string.nav_settings), maxLines = 1) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = NeonCyan,
                selectedTextColor = NeonCyan,
                indicatorColor = NeonCyanContainer,
                unselectedIconColor = TextSecondary,
                unselectedTextColor = TextSecondary,
            ),
        )
    }
}

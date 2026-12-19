package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AiProvider
import com.example.domain.model.KeyStatus
import com.example.domain.model.ProviderTelemetry
import com.example.ui.OmniUiState
import com.example.ui.components.OmniGlassCard
import com.example.ui.components.OmniLivePulseDot
import com.example.ui.components.OmniSectionHeader
import com.example.ui.components.OmniShimmerSkeleton
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.providerAccentColor
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BorderSubtle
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
import com.example.ui.theme.StatusRateLimited
import com.example.ui.theme.StatusRateLimitedBg
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceObsidian
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun VaultScreen(
    uiState: OmniUiState,
    onUpdateKey: (AiProvider, String) -> Unit,
    onUpdateModel: (AiProvider, String) -> Unit,
    onMovePriority: (AiProvider, Int) -> Unit,
    onTestAllKeys: () -> Unit,
    onTestSingleKey: (AiProvider) -> Unit,
    onShowToast: (String, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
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
            item(key = "vault_header") {
                VaultHeaderCard(
                    uiState = uiState,
                    isTestingAll = uiState.isTestingAll,
                    onTestAllKeys = onTestAllKeys,
                )
            }

            item(key = "priority_card") {
                PriorityRoutingCard(
                    order = uiState.vaultConfig.priorityOrder,
                    telemetryMap = uiState.telemetryMap,
                    onMovePriority = { provider, delta ->
                        onMovePriority(provider, delta)
                        val dir = if (delta < 0) "promoted" else "demoted"
                        onShowToast("${provider.shortLabel} $dir in failover pipeline", true)
                    },
                )
            }

            items(
                items = uiState.vaultConfig.priorityOrder,
                key = { it.id },
            ) { provider ->
                ProviderVaultCard(
                    provider = provider,
                    rank = uiState.vaultConfig.priorityOrder.indexOf(provider) + 1,
                    storedKey = uiState.vaultConfig.keyFor(provider),
                    storedModel = uiState.vaultConfig.modelFor(provider),
                    telemetry = uiState.telemetryMap[provider] ?: ProviderTelemetry(),
                    onKeyChanged = { onUpdateKey(provider, it) },
                    onModelChanged = {
                        onUpdateModel(provider, it)
                        onShowToast("Model ID updated for ${provider.shortLabel}", true)
                    },
                    onTestProvider = { onTestSingleKey(provider) },
                )
            }

            item(key = "vault_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun VaultHeaderCard(
    uiState: OmniUiState,
    isTestingAll: Boolean,
    onTestAllKeys: () -> Unit,
) {
    val configuredCount = uiState.vaultConfig.priorityOrder.count {
        uiState.vaultConfig.keyFor(it).isNotBlank()
    }
    val onlineCount = uiState.telemetryMap.values.count { it.status == KeyStatus.ONLINE_200 }

    OmniGlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = NeonCyan.copy(alpha = 0.45f),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                        imageVector = OmniIcons.Key,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(24.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.vault_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Zero-Trust Encrypted Credential Vault",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                        )
                    }
                }
                OmniLivePulseDot(color = if (onlineCount > 0) StatusOnline else StatusRateLimited)
            }

            Text(
                text = stringResource(R.string.vault_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )

            // Health & Cryptography Bento Ribbon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SurfaceSlate,
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Configured Keys",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                        )
                        Text(
                            text = "$configuredCount / 3 Active",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = if (configuredCount > 0) StatusOnline else StatusError,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SurfaceSlate,
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.weight(1.3f),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "Cipher Architecture",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                        }
                        Text(
                            text = "Hardware AES-256-GCM",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Button(
                onClick = onTestAllKeys,
                enabled = !isTestingAll,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("test_all_keys_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan,
                    contentColor = OledBlack,
                    disabledContainerColor = NeonCyan.copy(alpha = 0.45f),
                    disabledContentColor = OledBlack,
                ),
            ) {
                if (isTestingAll) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = OledBlack,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.vault_testing),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.NetworkCheck,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.vault_test_all),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun PriorityRoutingCard(
    order: List<AiProvider>,
    telemetryMap: Map<AiProvider, ProviderTelemetry>,
    onMovePriority: (AiProvider, Int) -> Unit,
) {
    OmniGlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = ElectricViolet.copy(alpha = 0.45f),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OmniSectionHeader(
                title = stringResource(R.string.vault_priority_title),
                subtitle = stringResource(R.string.vault_priority_hint),
                badgeText = "Failover Cascade",
                badgeColor = ElectricViolet,
                icon = OmniIcons.Bolt,
            )

            order.forEachIndexed { index, provider ->
                val telemetry = telemetryMap[provider] ?: ProviderTelemetry()
                val roleTag = when (index) {
                    0 -> "PRIMARY"
                    1 -> "FAILOVER 1"
                    else -> "FAILOVER 2"
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceSlate,
                    border = BorderStroke(1.dp, BorderHairline),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (index == 0) ElectricVioletContainer else SurfaceObsidian,
                                border = BorderStroke(1.dp, if (index == 0) ElectricViolet else BorderGlass),
                            ) {
                                Text(
                                    text = roleTag,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (index == 0) ElectricViolet else TextMuted,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column {
                                Text(
                                    text = provider.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = telemetry.status.badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (telemetry.status == KeyStatus.ONLINE_200) StatusOnline else TextSecondary,
                                )
                            }
                        }

                        Row {
                            IconButton(
                                onClick = { onMovePriority(provider, -1) },
                                enabled = index > 0,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("move_up_${provider.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ArrowUpward,
                                    contentDescription = stringResource(R.string.vault_move_up),
                                    tint = if (index > 0) NeonCyan else TextMuted.copy(alpha = 0.35f),
                                )
                            }
                            IconButton(
                                onClick = { onMovePriority(provider, +1) },
                                enabled = index < order.lastIndex,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("move_down_${provider.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ArrowDownward,
                                    contentDescription = stringResource(R.string.vault_move_down),
                                    tint = if (index < order.lastIndex) NeonCyan else TextMuted.copy(alpha = 0.35f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderVaultCard(
    provider: AiProvider,
    rank: Int,
    storedKey: String,
    storedModel: String,
    telemetry: ProviderTelemetry,
    onKeyChanged: (String) -> Unit,
    onModelChanged: (String) -> Unit,
    onTestProvider: () -> Unit,
) {
    var showKey by remember { mutableStateOf(false) }
    val accent = providerAccentColor(provider)

    OmniGlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (storedKey.isNotBlank()) accent.copy(alpha = 0.45f) else BorderGlass,
        isActiveGlow = storedKey.isNotBlank() && telemetry.status == KeyStatus.ONLINE_200,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$rank. ${provider.displayName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = provider.authSchemeHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
                StatusPillBadge(telemetry = telemetry)
            }

            Text(
                text = provider.baseEndpoint,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = TextMuted,
            )

            // API Key Input
            OutlinedTextField(
                value = storedKey,
                onValueChange = onKeyChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("key_input_${provider.id}"),
                label = { Text(stringResource(R.string.vault_key_label)) },
                placeholder = {
                    Text(
                        text = "Paste ${provider.displayName} API key…",
                        color = TextMuted,
                    )
                },
                singleLine = true,
                visualTransformation = if (showKey) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                ),
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = TextPrimary,
                ),
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (storedKey.isNotEmpty()) {
                            IconButton(
                                onClick = { onKeyChanged("") },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("clear_key_${provider.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Clear,
                                    contentDescription = stringResource(R.string.vault_clear_key),
                                    tint = TextSecondary,
                                )
                            }
                        }
                        IconButton(
                            onClick = { showKey = !showKey },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_visibility_${provider.id}"),
                        ) {
                            Icon(
                                imageVector = if (showKey) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = if (showKey) {
                                    stringResource(R.string.vault_hide_key)
                                } else {
                                    stringResource(R.string.vault_show_key)
                                },
                                tint = NeonCyan,
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = BorderHairline,
                    focusedLabelColor = accent,
                    unfocusedLabelColor = TextSecondary,
                    cursorColor = accent,
                ),
            )

            // Model ID + Ping Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = storedModel,
                    onValueChange = onModelChanged,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("model_input_${provider.id}"),
                    label = { Text(stringResource(R.string.vault_model_label)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = TextPrimary,
                    ),
                    trailingIcon = {
                        if (storedModel != provider.defaultModel) {
                            IconButton(
                                onClick = { onModelChanged(provider.defaultModel) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Reset default model",
                                    tint = TextSecondary,
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = BorderHairline,
                        focusedLabelColor = accent,
                        unfocusedLabelColor = TextSecondary,
                        cursorColor = accent,
                    ),
                )

                OutlinedButton(
                    onClick = onTestProvider,
                    enabled = telemetry.status != KeyStatus.TESTING,
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("ping_${provider.id}_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                ) {
                    if (telemetry.status == KeyStatus.TESTING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = accent,
                        )
                    } else {
                        Text(
                            text = "Ping",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Diagnostic / Troubleshooting Hint
            if (!telemetry.diagnosticMessage.isNullOrBlank() || !telemetry.troubleshootingHint.isNullOrBlank()) {
                val isRateLimit = telemetry.status == KeyStatus.RATE_LIMITED_429
                val isError = telemetry.status == KeyStatus.INVALID_KEY || telemetry.status == KeyStatus.NETWORK_ERROR
                if (isRateLimit || isError) {
                    val hintBg = if (isRateLimit) StatusRateLimitedBg else StatusErrorBg
                    val hintFg = if (isRateLimit) StatusRateLimited else StatusError
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = hintBg,
                        border = BorderStroke(1.dp, hintFg.copy(alpha = 0.5f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (!telemetry.diagnosticMessage.isNullOrBlank()) {
                                Text(
                                    text = telemetry.diagnosticMessage,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = hintFg,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            if (!telemetry.troubleshootingHint.isNullOrBlank()) {
                                Text(
                                    text = telemetry.troubleshootingHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

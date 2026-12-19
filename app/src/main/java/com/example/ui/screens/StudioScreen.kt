package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ChatMessage
import com.example.domain.model.KeyStatus
import com.example.domain.model.MessageRole
import com.example.ui.OmniQuickActions
import com.example.ui.OmniUiState
import com.example.ui.components.MarkdownMessageContent
import com.example.ui.components.OmniGlassCard
import com.example.ui.components.OmniLivePulseDot
import com.example.ui.components.OmniShimmerSkeleton
import com.example.ui.components.ProviderPipelineNode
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
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceObsidian
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun StudioScreen(
    uiState: OmniUiState,
    onComposerChanged: (String) -> Unit,
    onSendPrompt: () -> Unit,
    onCancelRouting: () -> Unit,
    onClearChat: () -> Unit,
    onQuickActionClick: (String) -> Unit,
    onOpenVault: () -> Unit,
    onDeleteMessage: (Long) -> Unit = {},
    onShowToast: (String, Boolean) -> Unit = { _, _ -> },
    onRepeatLastAction: () -> Boolean = { false },
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var selectedCategoryFilter by rememberSaveable { mutableStateOf("All") }

    LaunchedEffect(uiState.messages.size, uiState.isRouting) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    val availableCategories = remember {
        listOf("All", "Termux", "Android", "Debug", "Gig Copy")
    }

    val filteredQuickActions = remember(selectedCategoryFilter) {
        if (selectedCategoryFilter == "All") {
            OmniQuickActions.defaultChips
        } else {
            OmniQuickActions.defaultChips.filter {
                it.category.equals(selectedCategoryFilter, ignoreCase = true)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .imePadding(),
        ) {
            // Routing Pipeline & Session Strip
            RoutingHeaderBar(
                uiState = uiState,
                onClearChat = onClearChat,
                onOpenVault = onOpenVault,
                onRepeatLastAction = onRepeatLastAction,
            )

            // Missing Keys Callout
            AnimatedVisibility(visible = !uiState.vaultConfig.hasAnyKey()) {
                NoKeysBanner(
                    onOpenVault = onOpenVault,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

            // Messages List or Empty State
            if (uiState.messages.isEmpty()) {
                StudioEmptyState(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    onOpenVault = onOpenVault,
                    hasKeys = uiState.vaultConfig.hasAnyKey(),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(
                        items = uiState.messages,
                        key = { "${it.id}_${it.createdAt}" },
                    ) { message ->
                        ChatMessageCard(
                            message = message,
                            onDelete = { onDeleteMessage(message.id) },
                            onShowToast = onShowToast,
                        )
                    }

                    if (uiState.isRouting) {
                        item(key = "active_routing_shimmer_indicator") {
                            RoutingShimmerCard(
                                providerName = uiState.activeRoutingProvider?.displayName
                                    ?: "First-Fill Router",
                                onCancel = onCancelRouting,
                            )
                        }
                    }
                }
            }

            // Quick-Action Category Tabs & Chips
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Category Pills
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(availableCategories) { cat ->
                        val isSelected = selectedCategoryFilter == cat
                        Surface(
                            onClick = { selectedCategoryFilter = cat },
                            shape = RoundedCornerShape(999.dp),
                            color = if (isSelected) NeonCyanContainer else SurfaceObsidian,
                            border = BorderStroke(1.dp, if (isSelected) NeonCyan else BorderGlass),
                            modifier = Modifier.heightIn(min = 32.dp).testTag("filter_cat_$cat"),
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) NeonCyan else TextSecondary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                // Quick Prompt Chips
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filteredQuickActions, key = { it.id }) { chip ->
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clickable { onQuickActionClick(chip.prompt) }
                                .testTag("quick_chip_${chip.id}"),
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceSlate,
                            border = BorderStroke(1.dp, BorderHairline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = chip.category.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricViolet,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = chip.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }

            // Composer Bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(16.dp),
                color = SurfaceSlate,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (uiState.isRouting) NeonCyan else BorderGlass,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = uiState.composerText,
                            onValueChange = onComposerChanged,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_prompt_input"),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.studio_input_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted,
                                )
                            },
                            maxLines = 6,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                cursorColor = NeonCyan,
                            ),
                        )

                        if (uiState.composerText.isNotBlank()) {
                            IconButton(
                                onClick = { onComposerChanged("") },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("clear_composer_text_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Clear,
                                    contentDescription = "Clear input",
                                    tint = TextMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        if (uiState.isRouting) {
                            IconButton(
                                onClick = onCancelRouting,
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(StatusErrorBg, RoundedCornerShape(12.dp))
                                    .testTag("stop_routing_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Stop,
                                    contentDescription = "Stop request",
                                    tint = StatusError,
                                )
                            }
                        } else {
                            val canSend = uiState.composerText.isNotBlank()
                            IconButton(
                                onClick = onSendPrompt,
                                enabled = canSend,
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(
                                        color = if (canSend) NeonCyan else SurfaceObsidian,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .testTag("send_prompt_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.studio_send),
                                    tint = if (canSend) OledBlack else TextMuted,
                                )
                            }
                        }
                    }

                    // Token count preview footer
                    if (uiState.composerText.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            Text(
                                text = "${uiState.composerText.length} chars · ~${(uiState.composerText.length / 4).coerceAtLeast(1)} tokens",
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

@Composable
private fun RoutingHeaderBar(
    uiState: OmniUiState,
    onClearChat: () -> Unit,
    onOpenVault: () -> Unit,
    onRepeatLastAction: () -> Boolean,
) {
    OmniGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ElectricVioletContainer,
                    border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = stringResource(
                            R.string.studio_session_stats,
                            uiState.sessionTelemetry.totalRequests,
                            uiState.sessionTelemetry.totalTokens,
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = ElectricViolet,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (uiState.lastReplayAction != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = NeonCyanContainer,
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .clickable { onRepeatLastAction() }
                                .testTag("repeat_last_action_header_button"),
                        ) {
                            Text(
                                text = "!! Repeat",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    if (uiState.messages.isNotEmpty()) {
                        IconButton(
                            onClick = onClearChat,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_chat_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.studio_clear_chat),
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Priority routing pipeline node strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .clickable { onOpenVault() }
                    .testTag("routing_order_strip"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                uiState.vaultConfig.priorityOrder.forEachIndexed { index, provider ->
                    val status = uiState.telemetryMap[provider]?.status ?: KeyStatus.NOT_SET
                    ProviderPipelineNode(
                        rank = index + 1,
                        provider = provider,
                        status = status,
                        isActiveRouting = uiState.activeRoutingProvider == provider,
                    )
                    if (index < uiState.vaultConfig.priorityOrder.lastIndex) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoKeysBanner(
    onOpenVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = NeonCyanContainer,
        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Key,
                contentDescription = null,
                tint = NeonCyan,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = stringResource(R.string.studio_no_keys_warning),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
            )
            OutlinedButton(
                onClick = onOpenVault,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .testTag("banner_open_vault_button"),
                border = BorderStroke(1.dp, NeonCyan),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Text(
                    text = "Vault",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun StudioEmptyState(
    hasKeys: Boolean,
    onOpenVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(NeonCyan.copy(alpha = 0.25f), Color.Transparent),
                    ),
                    shape = RoundedCornerShape(20.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceObsidian,
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
            ) {
                Icon(
                    imageVector = OmniIcons.Bolt,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier
                        .padding(14.dp)
                        .size(28.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.studio_empty_title),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.studio_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        if (!hasKeys) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onOpenVault,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("empty_open_vault_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan,
                    contentColor = OledBlack,
                ),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Key,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.studio_open_vault),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ChatMessageCard(
    message: ChatMessage,
    onDelete: () -> Unit,
    onShowToast: (String, Boolean) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var copiedAll by remember { mutableStateOf(false) }

    LaunchedEffect(copiedAll) {
        if (copiedAll) {
            delay(1600)
            copiedAll = false
        }
    }

    when (message.role) {
        MessageRole.USER -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Surface(
                    modifier = Modifier.widthIn(max = 560.dp),
                    shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                    color = SurfaceSlate,
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = message.content,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary,
                    )
                }
            }
        }

        MessageRole.ASSISTANT -> {
            val provider = message.provider
            val accent = if (provider != null) providerAccentColor(provider) else NeonCyan
            OmniGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = accent.copy(alpha = 0.35f),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                        ) {
                            val badgeText = buildString {
                                append(provider?.displayName ?: "OmniRouter")
                                if (!message.modelUsed.isNullOrBlank()) append(" · ${message.modelUsed}")
                                if (message.latencyMs != null) append(" · ${message.latencyMs}ms")
                                if (message.tokensUsed > 0) append(" · ${message.tokensUsed} tok")
                            }
                            Text(
                                text = badgeText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = accent,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            TextButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(message.content))
                                    copiedAll = true
                                    onShowToast("Response copied to clipboard", true)
                                },
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("copy_response_button"),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Icon(
                                    imageVector = if (copiedAll) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                    contentDescription = stringResource(R.string.studio_copy),
                                    tint = if (copiedAll) StatusOnline else TextSecondary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (copiedAll) "Copied" else "Copy",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (copiedAll) StatusOnline else TextSecondary,
                                )
                            }

                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("delete_message_${message.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete message",
                                    tint = TextMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    // Show failover trace pill if an earlier provider failed over
                    val failedTries = message.failoverAttempts.filter { it.status != KeyStatus.NOT_SET }
                    if (failedTries.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF1A1405),
                            border = BorderStroke(1.dp, StatusRateLimited.copy(alpha = 0.45f)),
                        ) {
                            val trace = failedTries.joinToString(" -> ") { attempt ->
                                "${attempt.provider.shortLabel} (${attempt.httpCode ?: attempt.status.badgeLabel})"
                            }
                            Text(
                                text = "Failover cascade: $trace -> Answered by ${provider?.shortLabel ?: "backup"}",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = StatusRateLimited,
                            )
                        }
                    }

                    MarkdownMessageContent(markdown = message.content)
                }
            }
        }

        MessageRole.SYSTEM_ERROR -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = StatusErrorBg,
                border = BorderStroke(1.dp, StatusError.copy(alpha = 0.6f)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = StatusError,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = message.content,
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusError,
                            )
                        }

                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete error",
                                tint = TextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    if (!message.troubleshootingHint.isNullOrBlank()) {
                        Text(
                            text = "Troubleshooting: ${message.troubleshootingHint}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                        )
                    }

                    val activeAttempts = message.failoverAttempts.filter { it.status != KeyStatus.NOT_SET }
                    if (activeAttempts.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            activeAttempts.forEach { attempt ->
                                Text(
                                    text = "• ${attempt.provider.displayName}: ${attempt.detail} (${attempt.latencyMs}ms)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = TextSecondary,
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
private fun RoutingShimmerCard(
    providerName: String,
    onCancel: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceSlate,
        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OmniLivePulseDot(color = NeonCyan)
                    Text(
                        text = "Routing request via $providerName…",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold,
                    )
                }

                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.heightIn(min = 36.dp).testTag("cancel_routing_shimmer_button"),
                    border = BorderStroke(1.dp, StatusError.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                ) {
                    Text("Stop", style = MaterialTheme.typography.labelSmall)
                }
            }

            OmniShimmerSkeleton(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
            )
        }
    }
}

package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WarningAmber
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.BusinessProfile
import com.example.domain.model.GeneratorOutputState
import com.example.domain.model.MoneyMakerGeneratorType
import com.example.domain.model.SavedMoneyMakerOutput
import com.example.ui.components.MarkdownMessageContent
import com.example.ui.components.OmniGlassCard
import com.example.ui.components.OmniLivePulseDot
import com.example.ui.components.OmniShimmerSkeleton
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
import com.example.ui.theme.StatusOnlineBg
import com.example.ui.theme.StatusRateLimited
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceObsidian
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun BusinessProfileCard(
    profile: BusinessProfile,
    onUpdateProfile: (BusinessProfile) -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    OmniGlassCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = ElectricViolet.copy(alpha = 0.45f),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .testTag("business_profile_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Badge,
                        contentDescription = null,
                        tint = ElectricViolet,
                        modifier = Modifier.size(22.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.money_profile_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = ElectricViolet,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${profile.businessName} · ${profile.taxStatus}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = if (expanded) 2 else 1,
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Collapse profile" else "Expand profile",
                    tint = NeonCyan,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProfileField(
                        label = "Business / Legal Name",
                        value = profile.businessName,
                        onValueChange = { onUpdateProfile(profile.copy(businessName = it)) },
                        testTag = "biz_name_input",
                    )
                    ProfileField(
                        label = "Tax Status & EIN",
                        value = profile.taxStatus,
                        onValueChange = { onUpdateProfile(profile.copy(taxStatus = it)) },
                        testTag = "biz_tax_input",
                    )
                    ProfileField(
                        label = "Service Area",
                        value = profile.serviceArea,
                        onValueChange = { onUpdateProfile(profile.copy(serviceArea = it)) },
                        testTag = "biz_area_input",
                    )
                    ProfileField(
                        label = "Payment Rails",
                        value = profile.paymentRails,
                        onValueChange = { onUpdateProfile(profile.copy(paymentRails = it)) },
                        testTag = "biz_payments_input",
                    )
                    ProfileField(
                        label = "Core Skills",
                        value = profile.coreSkills,
                        onValueChange = { onUpdateProfile(profile.copy(coreSkills = it)) },
                        singleLine = false,
                        testTag = "biz_skills_input",
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = onResetDefaults,
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("biz_reset_defaults_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset Defaults", color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    singleLine: Boolean = true,
    testTag: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        label = { Text(label) },
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 3,
        textStyle = MaterialTheme.typography.bodySmall.copy(color = TextPrimary),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ElectricViolet,
            unfocusedBorderColor = BorderHairline,
            focusedLabelColor = ElectricViolet,
            unfocusedLabelColor = TextSecondary,
            cursorColor = ElectricViolet,
        ),
    )
}

@Composable
fun SelectorChipRow(
    options: List<String>,
    selected: String,
    accentColor: Color,
    onSelect: (String) -> Unit,
    tagPrefix: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { idx, option ->
            val isSelected = option == selected
            Surface(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clickable { onSelect(option) }
                    .testTag("${tagPrefix}_$idx"),
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) accentColor.copy(alpha = 0.16f) else SurfaceSlate,
                border = BorderStroke(
                    1.dp,
                    if (isSelected) accentColor else BorderHairline,
                ),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) accentColor else TextSecondary,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
fun GeneratorResultPanel(
    state: GeneratorOutputState,
    onSaveToVault: () -> Unit,
    onCancel: () -> Unit = {},
    tagPrefix: String,
    onShowToast: (String, Boolean) -> Unit = { _, _ -> },
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    if (state.isGenerating) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = SurfaceSlate,
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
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
                            text = "Synthesizing deliverable via AI pipeline…",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.heightIn(min = 36.dp),
                        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Stop", style = MaterialTheme.typography.labelSmall)
                    }
                }

                OmniShimmerSkeleton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                )
            }
        }
        return
    }

    if (!state.errorMessage.isNullOrBlank()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = StatusErrorBg,
            border = BorderStroke(1.dp, StatusError.copy(alpha = 0.6f)),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = StatusError,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusError,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (!state.troubleshootingHint.isNullOrBlank()) {
                    Text(
                        text = state.troubleshootingHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                    )
                }
            }
        }
        return
    }

    if (state.content.isNotBlank()) {
        val accent = state.provider?.let { providerAccentColor(it) } ?: NeonCyan
        OmniGlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = accent.copy(alpha = 0.4f),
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
                        val badge = buildString {
                            append(state.provider?.shortLabel ?: "AI")
                            if (!state.modelUsed.isNullOrBlank()) append(" · ${state.modelUsed}")
                            if (state.latencyMs != null) append(" · ${state.latencyMs}ms")
                        }
                        Text(
                            text = badge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = accent,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                if (!state.failoverTrace.isNullOrBlank()) {
                    Text(
                        text = "Failover cascade: ${state.failoverTrace}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = StatusRateLimited,
                    )
                }

                MarkdownMessageContent(markdown = state.content)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(state.content))
                            copied = true
                            onShowToast("Deliverable copied to clipboard", true)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("${tagPrefix}_copy_button"),
                        border = BorderStroke(1.dp, if (copied) StatusOnline else BorderGlass),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (copied) StatusOnline else TextPrimary,
                        ),
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (copied) "Copied" else "Copy Output")
                    }

                    Button(
                        onClick = {
                            onSaveToVault()
                            onShowToast("Output saved to vault", true)
                        },
                        enabled = !state.savedToVault,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("${tagPrefix}_save_vault_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.savedToVault) StatusOnlineBg else ElectricVioletContainer,
                            contentColor = if (state.savedToVault) StatusOnline else ElectricViolet,
                            disabledContainerColor = StatusOnlineBg,
                            disabledContentColor = StatusOnline,
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (state.savedToVault) StatusOnline else ElectricViolet,
                        ),
                    ) {
                        Icon(
                            imageVector = if (state.savedToVault) {
                                Icons.Outlined.BookmarkAdded
                            } else {
                                Icons.Outlined.BookmarkBorder
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.savedToVault) {
                                stringResource(R.string.money_saved_badge)
                            } else {
                                stringResource(R.string.money_save_output)
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SavedOutputVaultCard(
    item: SavedMoneyMakerOutput,
    onDelete: () -> Unit,
    onShowToast: (String, Boolean) -> Unit = { _, _ -> },
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    OmniGlassCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = NeonCyanContainer,
                        ) {
                            Text(
                                text = item.generatorType.label.uppercase(),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (item.provider != null) {
                            Text(
                                text = item.provider.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = TextMuted,
                            )
                        }
                        Text(
                            text = "· ${item.content.length} chars",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = TextMuted,
                        )
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(item.content))
                            copied = true
                            onShowToast("Saved output copied", true)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("saved_copy_${item.id}"),
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                            contentDescription = "Copy saved output",
                            tint = if (copied) StatusOnline else NeonCyan,
                        )
                    }
                    IconButton(
                        onClick = {
                            onDelete()
                            onShowToast("Output removed from vault", true)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("saved_delete_${item.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete saved output",
                            tint = TextSecondary,
                        )
                    }
                }
            }

            if (expanded) {
                MarkdownMessageContent(markdown = item.content)
            } else {
                Text(
                    text = item.content.take(140).replace("\n", " ") + if (item.content.length > 140) "…" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                TextButton(
                    onClick = { expanded = true },
                    modifier = Modifier.heightIn(min = 40.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) {
                    Text("Expand full deliverable", color = NeonCyan)
                }
            }
        }
    }
}

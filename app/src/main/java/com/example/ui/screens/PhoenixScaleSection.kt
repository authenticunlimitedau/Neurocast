package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.system.phoenix.PhoenixAbState
import com.example.system.phoenix.QuotaGateStatus
import com.example.system.phoenix.WorkspaceQuotaManager
import com.example.system.phoenix.WorkspaceQuotaState
import com.example.ui.components.OmniGlassCard
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.OledBlack
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusRateLimited
import com.example.ui.theme.SurfaceObsidian
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PhoenixScaleSection(
    quotaState: WorkspaceQuotaState,
    abState: PhoenixAbState,
    onSetQuotaMb: (Int) -> Unit,
    onClearScratch: () -> Unit,
    onStageCandidate: (String, String) -> Unit,
    onRunDiagnostics: () -> Unit,
    onApproveAndPromote: (Boolean) -> Unit,
    onRollBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val quotaEval = remember(quotaState) { WorkspaceQuotaManager.evaluate(quotaState) }
    var showPromoteHardStopDialog by remember { mutableStateOf(false) }

    if (showPromoteHardStopDialog && abState.slotB != null) {
        AlertDialog(
            onDismissRequest = { showPromoteHardStopDialog = false },
            containerColor = SurfaceObsidian,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Hard-Stop: Approve & Activate slot_b → slot_a") },
            text = {
                Text(
                    "Confirm promotion of '${abState.slotB.label}' (v${abState.slotB.version}) to Active Live slot_a.\n\n" +
                        "slot_a v${abState.slotA.version} will be preserved for 1-tap Roll Back.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPromoteHardStopDialog = false
                        onApproveAndPromote(true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = OledBlack),
                ) {
                    Text("Approve & Activate", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPromoteHardStopDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }

    OmniGlassCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PHOENIX CORE & SCALE INVARIANTS",
                    style = MaterialTheme.typography.titleSmall,
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold,
                )
                val badgeColor = when (quotaEval.status) {
                    QuotaGateStatus.OK -> StatusOnline
                    QuotaGateStatus.WARN_80 -> StatusRateLimited
                    QuotaGateStatus.BLOCKED_100 -> StatusError
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.6f)),
                ) {
                    Text(
                        text = "${quotaEval.percentUsed}% QUOTA",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Quota Meter (80% warn / 100% block)
            LinearProgressIndicator(
                progress = { (quotaEval.percentUsed / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = when (quotaEval.status) {
                    QuotaGateStatus.OK -> NeonCyan
                    QuotaGateStatus.WARN_80 -> StatusRateLimited
                    QuotaGateStatus.BLOCKED_100 -> StatusError
                },
                trackColor = BorderHairline,
            )
            Text(
                text = quotaEval.message,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WorkspaceQuotaManager.presetCapsMb.forEach { mb ->
                    OutlinedButton(onClick = { onSetQuotaMb(mb) }) {
                        Text("${mb} MB", style = MaterialTheme.typography.labelSmall)
                    }
                }
                OutlinedButton(onClick = onClearScratch) {
                    Text("Clear Scratch", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                }
            }

            // Phoenix A/B Slots (slot_a live / slot_b staging + rollback)
            Text(
                text = "slot_a (Live): ${abState.slotA.label} (v${abState.slotA.version})",
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = abState.slotB?.let { "slot_b (Staged): ${it.label} (v${it.version})" }
                    ?: "slot_b (Staging): Empty — ready for candidate",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )

            abState.lastDiagnostics?.let { diag ->
                Text(
                    text = diag.checks.joinToString(" | ") { "${if (it.passed) "✓" else "✗"} ${it.label}" },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (diag.allPassed) StatusOnline else StatusError,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onStageCandidate(
                            "Hardened Preset v${abState.slotA.version + 1}",
                            """{"preset":"neurocast-core","safeMode":true,"quotaGate":true}""",
                        )
                    },
                ) {
                    Text("Stage slot_b", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onRunDiagnostics,
                    enabled = abState.slotB != null,
                ) {
                    Text("Run 5 Checks", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = { showPromoteHardStopDialog = true },
                    enabled = abState.slotB != null && abState.lastDiagnostics?.allPassed == true,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = OledBlack),
                ) {
                    Text("Approve & Activate", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onRollBack,
                    enabled = abState.previousActive != null,
                ) {
                    Text("Roll Back", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

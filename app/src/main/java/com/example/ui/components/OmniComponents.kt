package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AiProvider
import com.example.domain.model.KeyStatus
import com.example.domain.model.ProviderTelemetry
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ElectricVioletContainer
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonCyanContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusIdle
import com.example.ui.theme.StatusIdleBg
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusOnlineBg
import com.example.ui.theme.StatusRateLimited
import com.example.ui.theme.StatusRateLimitedBg
import com.example.ui.theme.TextSecondary

fun providerAccentColor(provider: AiProvider): Color = when (provider) {
    AiProvider.GEMINI -> NeonCyan
    AiProvider.NVIDIA_NIM -> StatusOnline
    AiProvider.OPENROUTER -> ElectricViolet
}

fun statusColors(status: KeyStatus): Pair<Color, Color> = when (status) {
    KeyStatus.ONLINE_200 -> StatusOnline to StatusOnlineBg
    KeyStatus.RATE_LIMITED_429 -> StatusRateLimited to StatusRateLimitedBg
    KeyStatus.INVALID_KEY, KeyStatus.NETWORK_ERROR -> StatusError to StatusErrorBg
    KeyStatus.TESTING -> NeonCyan to NeonCyanContainer
    KeyStatus.UNTESTED -> ElectricViolet to ElectricVioletContainer
    KeyStatus.NOT_SET -> StatusIdle to StatusIdleBg
}

@Composable
fun StatusPillBadge(
    telemetry: ProviderTelemetry,
    modifier: Modifier = Modifier,
) {
    val (fg, bg) = statusColors(telemetry.status)
    val label = buildString {
        append(telemetry.status.badgeLabel)
        if (telemetry.latencyMs != null && telemetry.status != KeyStatus.NOT_SET) {
            append(" · ${telemetry.latencyMs}ms")
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(fg),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun ProviderPipelineNode(
    rank: Int,
    provider: AiProvider,
    status: KeyStatus,
    isActiveRouting: Boolean,
    modifier: Modifier = Modifier,
) {
    val (statusFg, _) = statusColors(status)
    val borderColor = when {
        isActiveRouting -> NeonCyan
        status == KeyStatus.ONLINE_200 -> StatusOnline.copy(alpha = 0.45f)
        else -> BorderHairline
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = if (isActiveRouting) NeonCyanContainer else Color(0xFF07090F),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = "$rank.",
                style = MaterialTheme.typography.labelSmall,
                color = if (isActiveRouting) NeonCyan else TextSecondary,
                fontWeight = FontWeight.Bold,
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(statusFg),
            )
            Text(
                text = provider.shortLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActiveRouting) NeonCyan else Color(0xFFE2E8F0),
                maxLines = 1,
            )
        }
    }
}

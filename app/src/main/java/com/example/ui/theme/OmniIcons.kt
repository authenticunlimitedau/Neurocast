package com.example.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * OmniIcons: Consistent, modern thin-stroke (1.5dp stroke, Linear / Raycast / VisionOS aesthetic)
 * vector iconography for AI studio, automation, and universal device mesh casting.
 */
object OmniIcons {

    // --- Mesh & Casting Icons ---

    val Cast: ImageVector by lazy {
        ImageVector.Builder(
            name = "OmniCast",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // TV frame with cast opening at bottom-left
                moveTo(2f, 8f)
                verticalLineTo(5f)
                curveTo(2f, 4.45f, 2.45f, 4f, 3f, 4f)
                horizontalLineTo(21f)
                curveTo(21.55f, 4f, 22f, 4.45f, 22f, 5f)
                verticalLineTo(19f)
                curveTo(22f, 19.55f, 21.55f, 20f, 21f, 20f)
                horizontalLineTo(14f)
                // Outer cast arc
                moveTo(2f, 12f)
                curveTo(6.42f, 12f, 10f, 15.58f, 10f, 20f)
                // Inner cast arc
                moveTo(2f, 16f)
                curveTo(4.21f, 16f, 6f, 17.79f, 6f, 20f)
                // Cast base dot
                moveTo(2f, 20f)
                horizontalLineTo(2.01f)
            }
        }.build()
    }

    val ScreenShare: ImageVector by lazy {
        ImageVector.Builder(
            name = "OmniScreenShare",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Monitor screen
                moveTo(4f, 5f)
                horizontalLineTo(20f)
                curveTo(20.55f, 5f, 21f, 5.45f, 21f, 6f)
                verticalLineTo(16f)
                curveTo(21f, 16.55f, 20.55f, 17f, 20f, 17f)
                horizontalLineTo(4f)
                curveTo(3.45f, 17f, 3f, 16.55f, 3f, 16f)
                verticalLineTo(6f)
                curveTo(3f, 5.45f, 3.45f, 5f, 4f, 5f)
                close()
                // Stand
                moveTo(8f, 21f)
                horizontalLineTo(16f)
                moveTo(12f, 17f)
                verticalLineTo(21f)
                // Arrow up share
                moveTo(9f, 12f)
                lineTo(12f, 9f)
                lineTo(15f, 12f)
                moveTo(12f, 9f)
                verticalLineTo(14f)
            }
        }.build()
    }

    val Tv: ImageVector by lazy {
        ImageVector.Builder(
            name = "OmniTv",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 6f)
                horizontalLineTo(21f)
                curveTo(21.55f, 6f, 22f, 6.45f, 22f, 7f)
                verticalLineTo(17f)
                curveTo(22f, 17.55f, 21.55f, 18f, 21f, 18f)
                horizontalLineTo(3f)
                curveTo(2.45f, 18f, 2f, 17.55f, 2f, 17f)
                verticalLineTo(7f)
                curveTo(2f, 6.45f, 2.45f, 6f, 3f, 6f)
                close()
                // Legs
                moveTo(7f, 21f)
                lineTo(9f, 18f)
                moveTo(17f, 21f)
                lineTo(15f, 18f)
            }
        }.build()
    }

    val Wifi: ImageVector by lazy {
        ImageVector.Builder(
            name = "OmniWifi",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(2f, 8.5f)
                curveTo(7.5f, 3.5f, 16.5f, 3.5f, 22f, 8.5f)
                moveTo(5f, 12.5f)
                curveTo(9f, 8.5f, 15f, 8.5f, 19f, 12.5f)
                moveTo(8.5f, 16.5f)
                curveTo(10.5f, 14.5f, 13.5f, 14.5f, 15.5f, 16.5f)
                moveTo(12f, 20f)
                horizontalLineTo(12.01f)
            }
        }.build()
    }

    val Link: ImageVector by lazy {
        ImageVector.Builder(
            name = "OmniLink",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10f, 13f)
                curveTo(10.45f, 13.78f, 11.14f, 14.41f, 11.97f, 14.81f)
                curveTo(12.8f, 15.2f, 13.73f, 15.34f, 14.65f, 15.2f)
                curveTo(15.56f, 15.06f, 16.42f, 14.65f, 17.08f, 14.02f)
                curveTo(17.75f, 13.39f, 18.2f, 12.56f, 18.37f, 11.66f)
                curveTo(18.54f, 10.75f, 18.42f, 9.81f, 18.03f, 8.97f)
                curveTo(17.63f, 8.14f, 16.99f, 7.44f, 16.19f, 7f)
                lineTo(14f, 5.5f)
                moveTo(14f, 11f)
                curveTo(13.55f, 10.22f, 12.86f, 9.59f, 12.03f, 9.19f)
                curveTo(11.2f, 8.8f, 10.27f, 8.66f, 9.35f, 8.8f)
                curveTo(8.44f, 8.94f, 7.58f, 9.35f, 6.92f, 9.98f)
                curveTo(6.25f, 10.61f, 5.8f, 11.44f, 5.63f, 12.34f)
                curveTo(5.46f, 13.25f, 5.58f, 14.19f, 5.97f, 15.03f)
                curveTo(6.37f, 15.86f, 7.01f, 16.56f, 7.81f, 17f)
                lineTo(10f, 18.5f)
            }
        }.build()
    }

    val PlayStream: ImageVector by lazy {
        ImageVector.Builder(
            name = "OmniPlayStream",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 4f)
                lineTo(19f, 12f)
                lineTo(6f, 20f)
                close()
            }
        }.build()
    }

    val Radar: ImageVector by lazy {
        ImageVector.Builder(
            name = "OmniRadar",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 2f)
                curveTo(17.52f, 2f, 22f, 6.48f, 22f, 12f)
                curveTo(22f, 17.52f, 17.52f, 22f, 12f, 22f)
                curveTo(6.48f, 22f, 2f, 17.52f, 2f, 12f)
                curveTo(2f, 6.48f, 6.48f, 2f, 12f, 2f)
                moveTo(12f, 6f)
                curveTo(15.31f, 6f, 18f, 8.69f, 18f, 12f)
                curveTo(18f, 15.31f, 15.31f, 18f, 12f, 18f)
                curveTo(8.69f, 18f, 6f, 15.31f, 6f, 12f)
                curveTo(6f, 8.69f, 8.69f, 6f, 12f, 6f)
                moveTo(12f, 12f)
                lineTo(19f, 7f)
                moveTo(12f, 12f)
                horizontalLineTo(12.01f)
            }
        }.build()
    }

    // --- Core Navigation & Tool Icons ---

    val Sparkles = Icons.Outlined.AutoAwesome
    val Bolt = Icons.Outlined.Bolt
    val Key = Icons.Outlined.Key
    val Terminal = Icons.Outlined.Terminal
    val Settings = Icons.Outlined.Settings
    val NetworkCheck = Icons.Outlined.NetworkCheck
    val Security = Icons.Outlined.Security
    val Storage = Icons.Outlined.Storage
    val Search = Icons.Outlined.Search
    val Refresh = Icons.Outlined.Refresh
    val Check = Icons.Outlined.Check
    val Copy = Icons.Outlined.ContentCopy
    val Delete = Icons.Outlined.DeleteOutline
    val Stop = Icons.Outlined.Stop
}

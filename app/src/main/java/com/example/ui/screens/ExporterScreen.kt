package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.hardening.PreflightResourceGuards
import com.example.ui.OmniUiState
import com.example.ui.components.OmniGlassCard
import com.example.ui.components.OmniLivePulseDot
import com.example.ui.components.OmniSectionHeader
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
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceObsidian
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ExporterScreen(
    uiState: OmniUiState,
    onExportJson: (Boolean) -> String,
    onImportJson: (String, (Result<String>) -> Unit) -> Unit,
    onGenerateDotEnv: (Boolean) -> String,
    onGenerateLauncherSh: () -> String,
    onShowToast: (String, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var includeKeys by remember { mutableStateOf(true) }
    var feedbackBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showPasteImportDialog by remember { mutableStateOf(false) }
    var pasteBuffer by remember { mutableStateOf("") }
    var pendingFilePayload by remember { mutableStateOf("") }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        // Preflight disk guard check
                        val report = PreflightResourceGuards.checkDiskSpace(context.cacheDir)
                        if (!report.isSafe) {
                            throw IllegalStateException("Low disk space: ${report.humanReadableAvailable} available")
                        }
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(pendingFilePayload.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open output stream")
                    }
                }
                result.fold(
                    onSuccess = {
                        feedbackBanner = true to "Saved file to device storage."
                        onShowToast("File saved successfully", true)
                    },
                    onFailure = { err ->
                        val msg = "Save failed: ${err.localizedMessage ?: "I/O error"}"
                        feedbackBanner = false to msg
                        onShowToast(msg, false)
                    },
                )
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val readResult = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            input.bufferedReader().readText()
                        } ?: error("Unable to read selected file")
                    }
                }
                readResult.fold(
                    onSuccess = { jsonText ->
                        onImportJson(jsonText) { result ->
                            feedbackBanner = result.fold(
                                onSuccess = { msg ->
                                    onShowToast(msg, true)
                                    true to msg
                                },
                                onFailure = { err ->
                                    val errStr = err.message ?: "Import failed"
                                    onShowToast(errStr, false)
                                    false to errStr
                                },
                            )
                        }
                    },
                    onFailure = { err ->
                        val msg = "File read error: ${err.localizedMessage}"
                        feedbackBanner = false to msg
                        onShowToast(msg, false)
                    },
                )
            }
        }
    }

    val previewJson = remember(
        uiState.vaultConfig,
        uiState.businessProfile,
        uiState.savedOutputs,
        includeKeys,
    ) {
        onExportJson(includeKeys)
    }
    val previewEnv = remember(uiState.vaultConfig, includeKeys) {
        onGenerateDotEnv(includeKeys)
    }
    val previewSh = remember(uiState.vaultConfig) {
        onGenerateLauncherSh()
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
            item(key = "exporter_header") {
                OmniGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = NeonCyan.copy(alpha = 0.45f),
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
                                    imageVector = OmniIcons.Terminal,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(24.dp),
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.export_title),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = "Deterministic JSON Backup & CLI Exporter",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan,
                                    )
                                }
                            }
                            OmniLivePulseDot(color = NeonCyan)
                        }

                        Text(
                            text = stringResource(R.string.export_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )

                        // Sub-tab switcher
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ExporterTabPill(
                                title = stringResource(R.string.export_backup_tab),
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tab_json_backup"),
                            )
                            ExporterTabPill(
                                title = stringResource(R.string.export_desktop_tab),
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tab_desktop_env"),
                            )
                        }

                        // Preflight Disk Status Ribbon
                        if (uiState.diskReport != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SurfaceSlate,
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Storage,
                                            contentDescription = null,
                                            tint = StatusOnline,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Preflight Disk Space:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                        )
                                    }
                                    Text(
                                        text = "${uiState.diskReport.humanReadableAvailable} free (Safe)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = StatusOnline,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        // Include Keys toggle
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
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
                                        text = stringResource(R.string.export_include_keys),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = if (includeKeys) "Keys included (Keep file secure)" else "Keys redacted (Safe to publish)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (includeKeys) StatusOnline else TextMuted,
                                    )
                                }
                                Switch(
                                    checked = includeKeys,
                                    onCheckedChange = { includeKeys = it },
                                    modifier = Modifier.testTag("include_keys_switch"),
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

            feedbackBanner?.let { (isOk, msg) ->
                item(key = "feedback_banner") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isOk) StatusOnlineBg else StatusErrorBg,
                        border = BorderStroke(1.dp, if (isOk) StatusOnline else StatusError),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = if (isOk) StatusOnline else StatusError,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                item(key = "json_backup_actions") {
                    OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = {
                                        pendingFilePayload = previewJson
                                        createDocumentLauncher.launch("omnirouter-backup.json")
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("export_json_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NeonCyan,
                                        contentColor = OledBlack,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Export JSON", fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = {
                                        openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("import_json_button"),
                                    border = BorderStroke(1.dp, ElectricViolet),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricViolet),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FileOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Import File", fontWeight = FontWeight.Bold)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(previewJson))
                                        feedbackBanner = true to "Backup JSON copied to clipboard."
                                        onShowToast("Backup JSON copied", true)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("copy_json_button"),
                                    border = BorderStroke(1.dp, BorderSubtle),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy JSON")
                                }

                                OutlinedButton(
                                    onClick = { showPasteImportDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("paste_json_button"),
                                    border = BorderStroke(1.dp, BorderSubtle),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.UploadFile,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Paste JSON")
                                }
                            }

                            CodeArtifactPreview(
                                title = "omnirouter-backup.json",
                                content = previewJson,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(previewJson))
                                    onShowToast("Copied backup JSON", true)
                                },
                            )
                        }
                    }
                }
            } else {
                item(key = "desktop_env_card") {
                    OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Terminal,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "1. Termux / Linux .env",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NeonCyan,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = {
                                        pendingFilePayload = previewEnv
                                        createDocumentLauncher.launch(".env")
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("save_env_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NeonCyan,
                                        contentColor = OledBlack,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.export_download_env), fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(previewEnv))
                                        feedbackBanner = true to ".env copied to clipboard."
                                        onShowToast(".env copied to clipboard", true)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("copy_env_button"),
                                    border = BorderStroke(1.dp, BorderSubtle),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.export_copy_env))
                                }
                            }

                            CodeArtifactPreview(
                                title = ".env",
                                content = previewEnv,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(previewEnv))
                                    onShowToast("Copied .env", true)
                                },
                            )
                        }
                    }
                }

                item(key = "desktop_sh_card") {
                    OmniGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = ElectricViolet.copy(alpha = 0.5f),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "2. Auto-Fallback Bash Launcher (run_router.sh)",
                                style = MaterialTheme.typography.titleMedium,
                                color = ElectricViolet,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Run in Termux or Chromebook Linux: pkg install curl jq && chmod +x run_router.sh && ./run_router.sh \"Hello\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = {
                                        pendingFilePayload = previewSh
                                        createDocumentLauncher.launch("run_router.sh")
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("save_sh_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElectricViolet,
                                        contentColor = TextPrimary,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.export_download_sh), fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(previewSh))
                                        feedbackBanner = true to "run_router.sh copied to clipboard."
                                        onShowToast("run_router.sh copied to clipboard", true)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("copy_sh_button"),
                                    border = BorderStroke(1.dp, BorderSubtle),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.export_copy_sh))
                                }
                            }

                            CodeArtifactPreview(
                                title = "run_router.sh",
                                content = previewSh,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(previewSh))
                                    onShowToast("Copied run_router.sh", true)
                                },
                            )
                        }
                    }
                }
            }

            item(key = "exporter_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showPasteImportDialog) {
        AlertDialog(
            onDismissRequest = { showPasteImportDialog = false },
            containerColor = SurfaceObsidian,
            title = {
                Text(
                    text = "Paste Backup JSON",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                OutlinedTextField(
                    value = pasteBuffer,
                    onValueChange = { pasteBuffer = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 260.dp)
                        .testTag("paste_json_input"),
                    placeholder = {
                        Text("Paste exported omnirouter-backup.json here…", color = TextMuted)
                    },
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = TextPrimary,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = BorderHairline,
                        cursorColor = NeonCyan,
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportJson(pasteBuffer) { result ->
                            feedbackBanner = result.fold(
                                onSuccess = { msg ->
                                    onShowToast(msg, true)
                                    true to msg
                                },
                                onFailure = { err ->
                                    val errStr = err.message ?: "Import failed"
                                    onShowToast(errStr, false)
                                    false to errStr
                                },
                            )
                        }
                        pasteBuffer = ""
                        showPasteImportDialog = false
                    },
                    modifier = Modifier.heightIn(min = 44.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonCyan,
                        contentColor = OledBlack,
                    ),
                ) {
                    Text("Restore", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPasteImportDialog = false },
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun ExporterTabPill(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 44.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) NeonCyanContainer else OledBlack,
        border = BorderStroke(1.dp, if (selected) NeonCyan else BorderGlass),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) NeonCyan else TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CodeArtifactPreview(
    title: String,
    content: String,
    onCopy: () -> Unit = {},
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = CodeBlockBg,
        border = BorderStroke(1.dp, BorderHairline),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceSlate)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Terminal,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${content.lines().size} lines",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = TextMuted,
                    )
                    TextButton(
                        onClick = onCopy,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 32.dp),
                    ) {
                        Text("Copy", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                    }
                }
            }
            Text(
                text = content,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = TextPrimary,
                ),
            )
        }
    }
}

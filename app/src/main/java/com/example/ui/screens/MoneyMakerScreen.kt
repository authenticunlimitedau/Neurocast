package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WorkOutline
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.BusinessProfile
import com.example.domain.model.GeneratorOutputState
import com.example.domain.model.MoneyMakerGeneratorType
import com.example.ui.OmniUiState
import com.example.ui.components.OmniGlassCard
import com.example.ui.components.OmniLivePulseDot
import com.example.ui.components.OmniSectionHeader
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonCyanContainer
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OmniIcons
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceObsidian
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MoneyMakerScreen(
    uiState: OmniUiState,
    onUpdateProfile: (BusinessProfile) -> Unit,
    onResetProfile: () -> Unit,
    onGenerateProposal: (jobPost: String, rateTier: String) -> Unit,
    onGenerateLocalAd: (servicePackage: String, neighborhood: String) -> Unit,
    onGeneratePythonScript: (taskType: String, customNotes: String) -> Unit,
    onSaveOutput: (MoneyMakerGeneratorType, String) -> Unit,
    onDeleteSavedOutput: (Long) -> Unit,
    onOpenVault: () -> Unit,
    onCancelGenerator: (MoneyMakerGeneratorType) -> Unit = {},
    onShowToast: (String, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) }

    // Generator 1 state
    var jobPostText by rememberSaveable { mutableStateOf("") }
    val rateOptions = remember {
        listOf("$50–$100 Fixed", "$100–$250 Fixed", "$25–$35 / hr", "$35–$45 / hr")
    }
    var selectedRate by rememberSaveable { mutableStateOf(rateOptions[1]) }

    // Generator 2 state
    val itServices = remember {
        listOf(
            "Virus & Slow-PC Tune-Up ($55)",
            "Windows/Linux OS Reinstall & Data Rescue ($75)",
            "Custom Gaming/Workstation Setup",
            "Refurbished Laptop Listing",
        )
    }
    var selectedItService by rememberSaveable { mutableStateOf(itServices[0]) }
    var neighborhoodText by rememberSaveable { mutableStateOf("Martinsville / Collinsville / Bassett, VA") }

    // Generator 3 state
    val pythonTasks = remember {
        listOf(
            "CSV/Excel Invoice & Expense Cleaner",
            "PDF Batch Data Extractor",
            "Website Price/Lead Monitor",
            "Automated Email/SMS Alert Bot",
            "Custom Task",
        )
    }
    var selectedPythonTask by rememberSaveable { mutableStateOf(pythonTasks[0]) }
    var customPythonNotes by rememberSaveable { mutableStateOf("") }

    // Saved Vault Filter & Search state
    var savedSearchQuery by rememberSaveable { mutableStateOf("") }
    var selectedSavedFilterType by rememberSaveable { mutableStateOf<MoneyMakerGeneratorType?>(null) }

    val filteredSavedOutputs = remember(uiState.savedOutputs, savedSearchQuery, selectedSavedFilterType) {
        uiState.savedOutputs.filter { output ->
            val matchesType = selectedSavedFilterType == null || output.generatorType == selectedSavedFilterType
            val matchesSearch = savedSearchQuery.isBlank() ||
                output.title.contains(savedSearchQuery, ignoreCase = true) ||
                output.content.contains(savedSearchQuery, ignoreCase = true)
            matchesType && matchesSearch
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
            item(key = "money_header") {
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
                                        text = stringResource(R.string.money_title),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = "Client Deliverable & Income Automation Hub",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan,
                                    )
                                }
                            }
                            OmniLivePulseDot(color = NeonCyan)
                        }

                        Text(
                            text = stringResource(R.string.money_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )

                        if (!uiState.vaultConfig.hasAnyKey()) {
                            OutlinedButton(
                                onClick = onOpenVault,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("money_open_vault_button"),
                                border = BorderStroke(1.dp, NeonCyan),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                            ) {
                                Text("Add an API Key in Vault to Run Generators", fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MoneyTabPill(
                                title = "Generators (3)",
                                selected = selectedSubTab == 0,
                                onClick = { selectedSubTab = 0 },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tab_money_generators"),
                            )
                            MoneyTabPill(
                                title = "Saved Vault (${uiState.savedOutputs.size})",
                                selected = selectedSubTab == 1,
                                onClick = { selectedSubTab = 1 },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tab_money_saved"),
                            )
                        }
                    }
                }
            }

            if (selectedSubTab == 0) {
                item(key = "business_profile") {
                    BusinessProfileCard(
                        profile = uiState.businessProfile,
                        onUpdateProfile = {
                            onUpdateProfile(it)
                            onShowToast("Business profile updated", true)
                        },
                        onResetDefaults = {
                            onResetProfile()
                            onShowToast("Reset business profile to defaults", true)
                        },
                    )
                }

                // 1. Upwork / Fiverr Proposal & Gig Builder
                item(key = "gen_proposal") {
                    GeneratorShellCard(
                        icon = Icons.Outlined.WorkOutline,
                        title = "1. Upwork / Fiverr Proposal & Gig Builder",
                        subtitle = "Highlights W-9/EIN readiness, fast turnaround, and matching Fiverr gig copy.",
                        accentColor = NeonCyan,
                    ) {
                        OutlinedTextField(
                            value = jobPostText,
                            onValueChange = { jobPostText = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 100.dp)
                                .testTag("proposal_job_input"),
                            label = { Text("Paste Job Post or Project Brief") },
                            placeholder = {
                                Text(
                                    "e.g. Need a Python script to clean CSV invoices and generate weekly PDF summaries…",
                                    color = TextMuted,
                                )
                            },
                            maxLines = 5,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = BorderHairline,
                                focusedLabelColor = NeonCyan,
                                unfocusedLabelColor = TextSecondary,
                                cursorColor = NeonCyan,
                            ),
                        )

                        Text(
                            text = "Rate & Turnaround Tier",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        SelectorChipRow(
                            options = rateOptions,
                            selected = selectedRate,
                            accentColor = NeonCyan,
                            onSelect = { selectedRate = it },
                            tagPrefix = "rate_chip",
                        )

                        val outputState = uiState.generatorOutputs[MoneyMakerGeneratorType.PROPOSAL]
                            ?: GeneratorOutputState()

                        Button(
                            onClick = { onGenerateProposal(jobPostText, selectedRate) },
                            enabled = !outputState.isGenerating,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("generate_proposal_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonCyan,
                                contentColor = OledBlack,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate Proposal & Fiverr Gig", fontWeight = FontWeight.Bold)
                        }

                        GeneratorResultPanel(
                            state = outputState,
                            onSaveToVault = {
                                val snippet = jobPostText.trim().take(36).ifBlank { selectedRate }
                                onSaveOutput(MoneyMakerGeneratorType.PROPOSAL, "Proposal · $snippet")
                            },
                            onCancel = { onCancelGenerator(MoneyMakerGeneratorType.PROPOSAL) },
                            tagPrefix = "proposal",
                            onShowToast = onShowToast,
                        )
                    }
                }

                // 2. Local IT Repair & Refurb Ad Generator
                item(key = "gen_local_ad") {
                    GeneratorShellCard(
                        icon = Icons.Outlined.Build,
                        title = "2. Local IT Repair & Refurb Ad Generator",
                        subtitle = "FB Marketplace, Nextdoor & Craigslist copy + SMS/Messenger auto-reply.",
                        accentColor = StatusOnline,
                    ) {
                        Text(
                            text = "Service / Listing Type",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        SelectorChipRow(
                            options = itServices,
                            selected = selectedItService,
                            accentColor = StatusOnline,
                            onSelect = { selectedItService = it },
                            tagPrefix = "service_chip",
                        )

                        OutlinedTextField(
                            value = neighborhoodText,
                            onValueChange = { neighborhoodText = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("local_ad_city_input"),
                            label = { Text("City / Neighborhood") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = StatusOnline,
                                unfocusedBorderColor = BorderHairline,
                                focusedLabelColor = StatusOnline,
                                unfocusedLabelColor = TextSecondary,
                                cursorColor = StatusOnline,
                            ),
                        )

                        val outputState = uiState.generatorOutputs[MoneyMakerGeneratorType.LOCAL_AD]
                            ?: GeneratorOutputState()

                        Button(
                            onClick = { onGenerateLocalAd(selectedItService, neighborhoodText) },
                            enabled = !outputState.isGenerating,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("generate_local_ad_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusOnline,
                                contentColor = OledBlack,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate Local Ad & Auto-Reply", fontWeight = FontWeight.Bold)
                        }

                        GeneratorResultPanel(
                            state = outputState,
                            onSaveToVault = {
                                onSaveOutput(
                                    MoneyMakerGeneratorType.LOCAL_AD,
                                    "$selectedItService · $neighborhoodText",
                                )
                            },
                            onCancel = { onCancelGenerator(MoneyMakerGeneratorType.LOCAL_AD) },
                            tagPrefix = "local_ad",
                            onShowToast = onShowToast,
                        )
                    }
                }

                // 3. Standalone Python Automation Script Generator
                item(key = "gen_python") {
                    GeneratorShellCard(
                        icon = Icons.Outlined.Code,
                        title = "3. Standalone Python Script Deliverable",
                        subtitle = "Single-file Python 3 script with argparse, try/except, .env, & Client README.",
                        accentColor = ElectricViolet,
                    ) {
                        Text(
                            text = "Automation Deliverable Type",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        SelectorChipRow(
                            options = pythonTasks,
                            selected = selectedPythonTask,
                            accentColor = ElectricViolet,
                            onSelect = { selectedPythonTask = it },
                            tagPrefix = "python_chip",
                        )

                        OutlinedTextField(
                            value = customPythonNotes,
                            onValueChange = { customPythonNotes = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("python_custom_notes_input"),
                            label = {
                                Text(
                                    if (selectedPythonTask == "Custom Task") {
                                        "Describe Custom Python Automation"
                                    } else {
                                        "Optional Client Requirements / Columns / Thresholds"
                                    },
                                )
                            },
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricViolet,
                                unfocusedBorderColor = BorderHairline,
                                focusedLabelColor = ElectricViolet,
                                unfocusedLabelColor = TextSecondary,
                                cursorColor = ElectricViolet,
                            ),
                        )

                        val outputState = uiState.generatorOutputs[MoneyMakerGeneratorType.PYTHON_SCRIPT]
                            ?: GeneratorOutputState()

                        Button(
                            onClick = { onGeneratePythonScript(selectedPythonTask, customPythonNotes) },
                            enabled = !outputState.isGenerating,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("generate_python_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricViolet,
                                contentColor = TextPrimary,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate Sellable Python Deliverable", fontWeight = FontWeight.Bold)
                        }

                        GeneratorResultPanel(
                            state = outputState,
                            onSaveToVault = {
                                val title = if (selectedPythonTask == "Custom Task" && customPythonNotes.isNotBlank()) {
                                    "Python · ${customPythonNotes.trim().take(36)}"
                                } else {
                                    "Python · $selectedPythonTask"
                                }
                                onSaveOutput(MoneyMakerGeneratorType.PYTHON_SCRIPT, title)
                            },
                            onCancel = { onCancelGenerator(MoneyMakerGeneratorType.PYTHON_SCRIPT) },
                            tagPrefix = "python",
                            onShowToast = onShowToast,
                        )
                    }
                }
            } else {
                // SAVED VAULT TAB
                item(key = "saved_vault_filters") {
                    OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = savedSearchQuery,
                                onValueChange = { savedSearchQuery = it },
                                modifier = Modifier.fillMaxWidth().testTag("saved_search_input"),
                                placeholder = { Text("Search saved deliverables…", color = TextMuted) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = null,
                                        tint = TextMuted,
                                    )
                                },
                                trailingIcon = {
                                    if (savedSearchQuery.isNotBlank()) {
                                        IconButton(onClick = { savedSearchQuery = "" }) {
                                            Icon(
                                                imageVector = Icons.Outlined.Clear,
                                                contentDescription = "Clear search",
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

                            // Type Filter Pills
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val filters = listOf(
                                    "All" to null,
                                    "Proposals" to MoneyMakerGeneratorType.PROPOSAL,
                                    "Local Ads" to MoneyMakerGeneratorType.LOCAL_AD,
                                    "Python" to MoneyMakerGeneratorType.PYTHON_SCRIPT,
                                )
                                filters.forEach { (label, type) ->
                                    val isSelected = selectedSavedFilterType == type
                                    Surface(
                                        onClick = { selectedSavedFilterType = type },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isSelected) NeonCyanContainer else SurfaceSlate,
                                        border = BorderStroke(1.dp, if (isSelected) NeonCyan else BorderHairline),
                                        modifier = Modifier.heightIn(min = 32.dp),
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) NeonCyan else TextSecondary,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (filteredSavedOutputs.isEmpty()) {
                    item(key = "saved_empty") {
                        OmniGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Bookmarks,
                                    contentDescription = null,
                                    tint = ElectricViolet,
                                    modifier = Modifier.size(32.dp),
                                )
                                Text(
                                    text = if (savedSearchQuery.isNotBlank()) "No Matching Deliverables Found" else "No Saved Deliverables Yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (savedSearchQuery.isNotBlank()) "Try refining your search keyword or clearing the filter." else "Generate a proposal, local IT ad, or Python script and tap \"Save Output to Vault\" to keep it ready.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = filteredSavedOutputs,
                        key = { it.id },
                    ) { saved ->
                        SavedOutputVaultCard(
                            item = saved,
                            onDelete = { onDeleteSavedOutput(saved.id) },
                            onShowToast = onShowToast,
                        )
                    }
                }
            }

            item(key = "money_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun GeneratorShellCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    content: @Composable () -> Unit,
) {
    OmniGlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = accentColor.copy(alpha = 0.45f),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun MoneyTabPill(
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

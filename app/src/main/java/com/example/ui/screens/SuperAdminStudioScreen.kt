package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.SyncMutationEntity
import com.example.data.model.AdminInvite
import com.example.data.model.AppModules
import com.example.data.model.ConfigVersionSnapshot
import com.example.data.model.TempleAppConfig
import com.example.data.preferences.AppLanguage
import com.example.ui.theme.NilavilakkuGold
import com.example.ui.theme.StatusOverdueRed
import com.example.ui.theme.StatusPaidGreen
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperAdminStudioScreen(
    language: AppLanguage,
    liveConfig: TempleAppConfig,
    draftConfig: TempleAppConfig?,
    isPreviewingDraft: Boolean,
    versions: List<ConfigVersionSnapshot>,
    invites: List<AdminInvite>,
    generatedInviteCode: String?,
    integrityIssues: List<String>?,
    offlineMutations: List<SyncMutationEntity>,
    isOnline: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onStartDraft: () -> Unit,
    onUpdateDraft: (TempleAppConfig) -> Unit,
    onDiscardDraft: () -> Unit,
    onTogglePreview: (Boolean) -> Unit,
    onPublishDraft: (String) -> Unit,
    onRollback: (ConfigVersionSnapshot) -> Unit,
    onCreateInvite: (String, String, String, List<String>) -> Unit,
    onDismissInviteCode: () -> Unit,
    onRunIntegrityAudit: () -> Unit,
    onSyncOfflineQueue: () -> Unit,
    onExportJsonBackup: () -> Unit
) {
    BackHandler { onBack() }
    LaunchedEffect(Unit) { onStartDraft() }

    val workingConfig = draftConfig ?: liveConfig
    var selectedTab by remember { mutableIntStateOf(0) }
    var showPublishDialog by remember { mutableStateOf(false) }
    var showVersionsDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (language == AppLanguage.ML) "സൂപ്പർ അഡ്മിൻ സ്റ്റുഡിയോ" else "Super Admin Studio", fontWeight = FontWeight.Bold)
                        Text("Live v${liveConfig.version} • ${if (draftConfig != null) "Draft Ready" else "Synced"}", style = MaterialTheme.typography.labelSmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showVersionsDialog = true }, modifier = Modifier.testTag("studio_history_btn")) {
                        Icon(Icons.Rounded.History, contentDescription = "Version History & Rollback")
                    }
                    IconButton(onClick = { onTogglePreview(!isPreviewingDraft) }, modifier = Modifier.testTag("studio_preview_btn")) {
                        Icon(
                            Icons.Rounded.Visibility,
                            contentDescription = "Preview Draft",
                            tint = if (isPreviewingDraft) NilavilakkuGold else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { showPublishDialog = true },
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f).testTag("studio_publish_btn")
                ) {
                    Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Publish Draft")
                }
                OutlinedButton(
                    onClick = onDiscardDraft,
                    enabled = !isBusy && draftConfig != null,
                    modifier = Modifier.testTag("studio_discard_btn")
                ) { Text("Discard") }
            }
            Spacer(modifier = Modifier.height(10.dp))

            val tabs = listOf("Roles & Invites", "Dynamic Forms", "Templates & Labels", "Modules & Layout", "Themes & System")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabs.indices.toList()) { idx ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(tabs[idx]) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            when (selectedTab) {
                0 -> StudioRolesAndInvitesTab(
                    config = workingConfig,
                    invites = invites,
                    generatedInviteCode = generatedInviteCode,
                    onUpdateConfig = onUpdateDraft,
                    onCreateInvite = onCreateInvite,
                    onDismissInviteCode = onDismissInviteCode
                )
                1 -> StudioDynamicFormsTab(config = workingConfig, onUpdateConfig = onUpdateDraft)
                2 -> StudioTemplatesAndLabelsTab(config = workingConfig, onUpdateConfig = onUpdateDraft)
                3 -> StudioModulesAndLayoutTab(config = workingConfig, onUpdateConfig = onUpdateDraft)
                else -> StudioThemesRulesAndMonitorTab(
                    config = workingConfig,
                    integrityIssues = integrityIssues,
                    offlineMutations = offlineMutations,
                    isOnline = isOnline,
                    onUpdateConfig = onUpdateDraft,
                    onRunIntegrityAudit = onRunIntegrityAudit,
                    onSyncOfflineQueue = onSyncOfflineQueue,
                    onExportJsonBackup = onExportJsonBackup
                )
            }
        }
    }

    if (showPublishDialog) {
        var note by remember { mutableStateOf("Updated temple rules & layout") }
        AlertDialog(
            onDismissRequest = { showPublishDialog = false },
            title = { Text("Publish Config v${liveConfig.version + 1}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("All committee & member apps update live while historical receipt snapshots remain preserved.")
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Version Change Note *") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onPublishDraft(note.ifBlank { "Studio update" })
                    showPublishDialog = false
                }) { Text("Publish Now") }
            },
            dismissButton = { TextButton(onClick = { showPublishDialog = false }) { Text("Cancel") } }
        )
    }

    if (showVersionsDialog) {
        AlertDialog(
            onDismissRequest = { showVersionsDialog = false },
            title = { Text("Configuration Versions (${versions.size})") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (versions.isEmpty()) {
                        Text("No prior published snapshots yet. Publish your first draft to record version history.")
                    } else {
                        versions.forEach { snap ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("v${snap.version} • ${snap.publishedByName}", fontWeight = FontWeight.Bold)
                                        Text(snap.changeNote, style = MaterialTheme.typography.bodySmall)
                                        Text(Formatters.dateTime(snap.publishedAt), style = MaterialTheme.typography.labelSmall)
                                    }
                                    FilledTonalButton(onClick = {
                                        onRollback(snap)
                                        showVersionsDialog = false
                                    }) {
                                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Rollback")
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showVersionsDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun StudioModulesAndLayoutTab(
    config: TempleAppConfig,
    onUpdateConfig: (TempleAppConfig) -> Unit
) {
    fun moveItem(list: List<String>, index: Int, delta: Int): List<String> {
        val target = index + delta
        if (target !in list.indices) return list
        val m = list.toMutableList()
        val item = m.removeAt(index)
        m.add(target, item)
        return m
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Protected Core Modules (Cannot Disable)", fontWeight = FontWeight.Bold)
                    AppModules.lockedCoreModules.forEach { core ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = NilavilakkuGold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(core, style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(checked = true, onCheckedChange = {}, enabled = false)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Configurable Feature Flags", fontWeight = FontWeight.Bold)
                    AppModules.defaultEnabled.forEach { mod ->
                        val enabled = mod in config.enabledModules
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(mod.replace("_", " "), style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = enabled,
                                onCheckedChange = { on ->
                                    val updated = if (on) (config.enabledModules + mod).distinct() else config.enabledModules - mod
                                    onUpdateConfig(config.copy(enabledModules = updated))
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Admin Navigation Tab Ordering", fontWeight = FontWeight.Bold)
                    config.adminTabOrder.forEachIndexed { idx, key ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${idx + 1}. $key")
                            Row {
                                IconButton(onClick = { onUpdateConfig(config.copy(adminTabOrder = moveItem(config.adminTabOrder, idx, -1))) }) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up")
                                }
                                IconButton(onClick = { onUpdateConfig(config.copy(adminTabOrder = moveItem(config.adminTabOrder, idx, 1))) }) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Down")
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                    Text("Dashboard Widget Ordering", fontWeight = FontWeight.Bold)
                    config.dashboardWidgetOrder.forEachIndexed { idx, key ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${idx + 1}. $key")
                            Row {
                                IconButton(onClick = { onUpdateConfig(config.copy(dashboardWidgetOrder = moveItem(config.dashboardWidgetOrder, idx, -1))) }) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Widget Up")
                                }
                                IconButton(onClick = { onUpdateConfig(config.copy(dashboardWidgetOrder = moveItem(config.dashboardWidgetOrder, idx, 1))) }) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Widget Down")
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

@Composable
private fun StudioThemesRulesAndMonitorTab(
    config: TempleAppConfig,
    integrityIssues: List<String>?,
    offlineMutations: List<SyncMutationEntity>,
    isOnline: Boolean,
    onUpdateConfig: (TempleAppConfig) -> Unit,
    onRunIntegrityAudit: () -> Unit,
    onSyncOfflineQueue: () -> Unit,
    onExportJsonBackup: () -> Unit
) {
    var graceInput by remember(config.defaultGraceDays) { mutableStateOf(config.defaultGraceDays.toString()) }
    var feeInput by remember(config.defaultLateFeeAmount) { mutableStateOf(config.defaultLateFeeAmount.toString()) }
    var thresholdInput by remember(config.makerCheckerThreshold) { mutableStateOf(config.makerCheckerThreshold.toString()) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Temple Theme Presets", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("KERALA_ROYAL" to "Royal Blue", "DEEP_SANDAL" to "Sandalwood", "TEMPLE_EMERALD" to "Emerald").forEach { (preset, label) ->
                            FilterChip(
                                selected = config.themePreset == preset,
                                onClick = { onUpdateConfig(config.copy(themePreset = preset)) },
                                label = { Text(label) }
                            )
                        }
                    }
                    HorizontalDivider()
                    Text("Financial Rules & Maker-Checker Dual Control", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = graceInput,
                            onValueChange = {
                                graceInput = it
                                it.toLongOrNull()?.let { v -> onUpdateConfig(config.copy(defaultGraceDays = v)) }
                            },
                            label = { Text("Default Grace Days") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = feeInput,
                            onValueChange = {
                                feeInput = it
                                it.toLongOrNull()?.let { v -> onUpdateConfig(config.copy(defaultLateFeeAmount = v)) }
                            },
                            label = { Text("Late Fee ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = thresholdInput,
                        onValueChange = {
                            thresholdInput = it
                            it.toLongOrNull()?.let { v -> onUpdateConfig(config.copy(makerCheckerThreshold = v)) }
                        },
                        label = { Text("Maker-Checker Threshold ₹ (0 = off)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Always Maker-Checker for Prize Payouts")
                        Switch(checked = config.requireMakerCheckerForPayout, onCheckedChange = { onUpdateConfig(config.copy(requireMakerCheckerForPayout = it)) })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Always Maker-Checker for Reconcile")
                        Switch(checked = config.requireMakerCheckerForReconcile, onCheckedChange = { onUpdateConfig(config.copy(requireMakerCheckerForReconcile = it)) })
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("System Health, Integrity & Maintenance", fontWeight = FontWeight.Bold)
                    Text(
                        text = "Connectivity: ${if (isOnline) "Online" else "Offline"} • Room Offline Queue: ${offlineMutations.size} item(s)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRunIntegrityAudit, modifier = Modifier.weight(1f).testTag("run_integrity_audit_btn")) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ledger Audit")
                        }
                        FilledTonalButton(onClick = onSyncOfflineQueue, enabled = isOnline, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync Queue")
                        }
                    }
                    OutlinedButton(onClick = onExportJsonBackup, modifier = Modifier.fillMaxWidth()) {
                        Text("Export JSON Ledger Backup")
                    }
                    integrityIssues?.let { issues ->
                        if (issues.isEmpty()) {
                            Text("100% Integrity Verified: All enrollment passbooks match verified receipt sums.", color = StatusPaidGreen, fontWeight = FontWeight.Bold)
                        } else {
                            issues.forEach { msg ->
                                Text("• $msg", color = StatusOverdueRed, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

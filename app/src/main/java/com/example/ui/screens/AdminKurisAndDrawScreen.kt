package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.InstallmentSchedule
import com.example.data.model.KuriDraw
import com.example.data.model.KuriEnrollment
import com.example.data.model.KuriGroup
import com.example.data.model.Member
import com.example.data.preferences.AppLanguage
import com.example.localization.AppStrings
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.NilavilakkuGold
import com.example.util.Formatters

@Composable
fun AdminKurisAndDrawScreen(
    language: AppLanguage,
    groups: List<KuriGroup>,
    members: List<Member>,
    enrollments: List<KuriEnrollment>,
    installments: List<InstallmentSchedule>,
    draws: List<KuriDraw>,
    defaultGraceDays: Long = 5L,
    defaultLateFeeAmount: Long = 50L,
    canConductDraw: Boolean = true,
    canDisbursePayout: Boolean = true,
    initialShowDrawTab: Boolean = false,
    onSaveKuriGroup: (
        existing: KuriGroup?,
        name: String,
        nameMl: String,
        kuriAmount: Long,
        installmentAmount: Long,
        durationMonths: Long,
        collectionDay: Long,
        graceDays: Long,
        lateFeeAmount: Long,
        maxAdvanceMonths: Long,
        rulesText: String,
        rulesTextMl: String,
        status: String
    ) -> Unit,
    onEnrollMember: (KuriGroup, Member, tokenNumber: Long) -> Unit,
    onRecordDrawWinner: (KuriGroup, month: Long, winner: KuriEnrollment, prizeAmount: Long, scheduledDate: String) -> Unit,
    onDisbursePayout: (KuriDraw, payoutMode: String, payoutRef: String) -> Unit
) {
    var activeSegment by remember(initialShowDrawTab) { mutableStateOf(if (initialShowDrawTab) 1 else 0) }
    var showCreateGroup by remember { mutableStateOf(false) }
    var editGroup by remember { mutableStateOf<KuriGroup?>(null) }
    var enrollTargetGroup by remember { mutableStateOf<KuriGroup?>(null) }
    var payoutTargetDraw by remember { mutableStateOf<KuriDraw?>(null) }

    Scaffold(
        floatingActionButton = {
            if (activeSegment == 0) {
                FloatingActionButton(
                    onClick = { showCreateGroup = true },
                    modifier = Modifier.testTag("create_kuri_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = AppStrings.createKuri.get(language))
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = activeSegment == 0,
                    onClick = { activeSegment = 0 },
                    label = { Text(if (language == AppLanguage.ML) "കുറി ഗ്രൂപ്പുകൾ" else "Kuri Groups") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = activeSegment == 1,
                    onClick = { activeSegment = 1 },
                    label = { Text(if (language == AppLanguage.ML) "നറുക്കെടുപ്പ് & വിതരണം" else "Narukkeduppu & Payouts") },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (activeSegment == 0) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (groups.isEmpty()) {
                        item {
                            EmptyLedgerState(
                                title = if (language == AppLanguage.ML) "കുറി ഗ്രൂപ്പുകൾ ഇല്ല" else "No Kuri Groups Created",
                                subtitle = if (language == AppLanguage.ML) "+ ബട്ടൺ അമർത്തി പുതിയ കുറി ഗ്രൂപ്പ് തുടങ്ങുക." else "Tap + to configure a temple Kuri group."
                            )
                        }
                    } else {
                        items(groups, key = { it.id }) { group ->
                            val groupEnrollments = enrollments.filter { it.groupId == group.id }
                            val progress = (group.currentMonth.toFloat() / group.durationMonths.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (language == AppLanguage.ML) group.nameMl.ifBlank { group.name } else group.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Sala: ${Formatters.rupee(group.kuriAmount)} • ${Formatters.rupee(group.installmentAmount)} × ${group.durationMonths} mo",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            StatusBadge(status = group.status, language = language)
                                            IconButton(onClick = { editGroup = group }) {
                                                Icon(Icons.Rounded.Edit, contentDescription = "Edit Kuri")
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier.fillMaxWidth().height(8.dp),
                                        color = NilavilakkuGold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Month ${group.currentMonth}/${group.durationMonths} • Tokens: ${groupEnrollments.size} • Due Day ${group.collectionDay} • Grace ${group.graceDays}d / Fee ${Formatters.rupee(group.lateFeeAmount)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (group.rulesText.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = if (language == AppLanguage.ML && group.rulesTextMl.isNotBlank()) group.rulesTextMl else group.rulesText,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { enrollTargetGroup = group },
                                            enabled = group.status == "active",
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (language == AppLanguage.ML) "അംഗത്തെ ചേർക്കുക" else "Assign Token")
                                        }
                                        if (group.status == "active") {
                                            OutlinedButton(
                                                onClick = {
                                                    onSaveKuriGroup(
                                                        group, group.name, group.nameMl, group.kuriAmount,
                                                        group.installmentAmount, group.durationMonths, group.collectionDay,
                                                        group.graceDays, group.lateFeeAmount, group.maxAdvanceMonths,
                                                        group.rulesText, group.rulesTextMl, "completed"
                                                    )
                                                }
                                            ) {
                                                Text(if (language == AppLanguage.ML) "പൂർത്തിയാക്കുക" else "Complete")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(80.dp)) }
                }
            } else {
                NarukkeduppuSection(
                    language = language,
                    groups = groups.filter { it.status == "active" },
                    members = members,
                    enrollments = enrollments,
                    installments = installments,
                    draws = draws,
                    canConductDraw = canConductDraw,
                    canDisbursePayout = canDisbursePayout,
                    onRecordDrawWinner = onRecordDrawWinner,
                    onOpenPayout = { payoutTargetDraw = it }
                )
            }
        }
    }

    if (showCreateGroup || editGroup != null) {
        KuriGroupEditorDialog(
            language = language,
            existing = editGroup,
            defaultGraceDays = defaultGraceDays,
            defaultLateFeeAmount = defaultLateFeeAmount,
            onDismiss = {
                showCreateGroup = false
                editGroup = null
            },
            onSave = { name, nameMl, kuriAmt, instAmt, months, day, grace, fee, maxAdv, rules, rulesMl, status ->
                onSaveKuriGroup(editGroup, name, nameMl, kuriAmt, instAmt, months, day, grace, fee, maxAdv, rules, rulesMl, status)
                showCreateGroup = false
                editGroup = null
            }
        )
    }

    enrollTargetGroup?.let { group ->
        AssignMemberDialog(
            language = language,
            group = group,
            members = members.filter { it.approvalStatus == "approved" && it.activeStatus == "active" },
            existingEnrollments = enrollments.filter { it.groupId == group.id },
            onDismiss = { enrollTargetGroup = null },
            onEnroll = { member, token ->
                onEnrollMember(group, member, token)
                enrollTargetGroup = null
            }
        )
    }

    payoutTargetDraw?.let { draw ->
        PayoutDisburseDialog(
            draw = draw,
            onDismiss = { payoutTargetDraw = null },
            onConfirm = { mode, ref ->
                onDisbursePayout(draw, mode, ref)
                payoutTargetDraw = null
            }
        )
    }
}

@Composable
private fun KuriGroupEditorDialog(
    language: AppLanguage,
    existing: KuriGroup?,
    defaultGraceDays: Long,
    defaultLateFeeAmount: Long,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, Long, Long, Long, Long, Long, Long, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var nameMl by remember { mutableStateOf(existing?.nameMl ?: "") }
    var kuriAmt by remember { mutableStateOf((existing?.kuriAmount ?: 100000L).toString()) }
    var instAmt by remember { mutableStateOf((existing?.installmentAmount ?: 5000L).toString()) }
    var months by remember { mutableStateOf((existing?.durationMonths ?: 20L).toString()) }
    var day by remember { mutableStateOf((existing?.collectionDay ?: 10L).toString()) }
    var graceDays by remember { mutableStateOf((existing?.graceDays ?: defaultGraceDays).toString()) }
    var lateFee by remember { mutableStateOf((existing?.lateFeeAmount ?: defaultLateFeeAmount).toString()) }
    var maxAdv by remember { mutableStateOf((existing?.maxAdvanceMonths ?: 6L).toString()) }
    var rules by remember { mutableStateOf(existing?.rulesText ?: "") }
    var rulesMl by remember { mutableStateOf(existing?.rulesTextMl ?: "") }
    var status by remember { mutableStateOf(existing?.status ?: "active") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) AppStrings.createKuri.get(language) else "Edit Kuri Group") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Kuri Name *") }, singleLine = true)
                OutlinedTextField(value = nameMl, onValueChange = { nameMl = it }, label = { Text("Name (Malayalam)") }, singleLine = true)
                OutlinedTextField(
                    value = kuriAmt,
                    onValueChange = { kuriAmt = it },
                    label = { Text("Total Kuri Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = instAmt,
                    onValueChange = { instAmt = it },
                    label = { Text("Monthly Installment (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = months,
                        onValueChange = { months = it },
                        label = { Text("Months *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = day,
                        onValueChange = { day = it },
                        label = { Text("Draw Day *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = graceDays,
                        onValueChange = { graceDays = it },
                        label = { Text("Grace Days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lateFee,
                        onValueChange = { lateFee = it },
                        label = { Text("Late Fee ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxAdv,
                        onValueChange = { maxAdv = it },
                        label = { Text("Max Adv Mo") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = rules, onValueChange = { rules = it }, label = { Text("Rules (English)") })
                OutlinedTextField(value = rulesMl, onValueChange = { rulesMl = it }, label = { Text("Rules (Malayalam)") })
                if (existing != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("active", "completed", "archived").forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name, nameMl,
                        kuriAmt.toLongOrNull() ?: 0L,
                        instAmt.toLongOrNull() ?: 0L,
                        months.toLongOrNull() ?: 12L,
                        day.toLongOrNull() ?: 5L,
                        graceDays.toLongOrNull() ?: defaultGraceDays,
                        lateFee.toLongOrNull() ?: defaultLateFeeAmount,
                        maxAdv.toLongOrNull() ?: 6L,
                        rules, rulesMl, status
                    )
                },
                enabled = name.trim().length >= 2 && (kuriAmt.toLongOrNull() ?: 0L) > 0L && (instAmt.toLongOrNull() ?: 0L) > 0L
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssignMemberDialog(
    language: AppLanguage,
    group: KuriGroup,
    members: List<Member>,
    existingEnrollments: List<KuriEnrollment>,
    onDismiss: () -> Unit,
    onEnroll: (Member, Long) -> Unit
) {
    val nextToken = ((existingEnrollments.maxOfOrNull { it.tokenNumber } ?: 0L) + 1L)
    var selectedMember by remember { mutableStateOf(members.firstOrNull()) }
    var memberMenuOpen by remember { mutableStateOf(false) }
    var tokenText by remember { mutableStateOf(nextToken.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign Token — ${group.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (members.isEmpty()) {
                    Text("No approved active members available. Approve members in the Members tab first.")
                } else {
                    ExposedDropdownMenuBox(expanded = memberMenuOpen, onExpandedChange = { memberMenuOpen = it }) {
                        OutlinedTextField(
                            value = selectedMember?.let { "${it.fullName} (${it.membershipId})" } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Select Member") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(memberMenuOpen) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = memberMenuOpen, onDismissRequest = { memberMenuOpen = false }) {
                            members.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text("${m.fullName} (${m.membershipId})") },
                                    onClick = {
                                        selectedMember = m
                                        memberMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = tokenText,
                        onValueChange = { tokenText = it },
                        label = { Text("Token Number (1..500)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { selectedMember?.let { onEnroll(it, tokenText.toLongOrNull() ?: nextToken) } },
                enabled = selectedMember != null && (tokenText.toLongOrNull() ?: 0L) in 1L..500L
            ) {
                Text(if (language == AppLanguage.ML) "ചേർക്കുക" else "Assign")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PayoutDisburseDialog(
    draw: KuriDraw,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var mode by remember { mutableStateOf("BANK") }
    var ref by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Disburse Prize — ${Formatters.rupee(draw.prizeAmount)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Winner: Token #${draw.winnerToken ?: 0} (${draw.winnerName})")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("CASH", "UPI", "BANK").forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                    }
                }
                OutlinedTextField(
                    value = ref,
                    onValueChange = { ref = it },
                    label = { Text("Transaction / Cheque Ref") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(mode, ref) }) { Text("Confirm Payout") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

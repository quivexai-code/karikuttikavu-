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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.AppModules
import com.example.data.model.AppPermissions
import com.example.data.model.ApprovalRequest
import com.example.data.model.AuditLog
import com.example.data.model.CashbookEntry
import com.example.data.model.InstallmentSchedule
import com.example.data.model.KuriDraw
import com.example.data.model.KuriEnrollment
import com.example.data.model.KuriGroup
import com.example.data.model.Member
import com.example.data.model.PaymentTransaction
import com.example.data.model.TempleAppConfig
import com.example.data.preferences.AppLanguage
import com.example.domain.KuriFinancialEngine
import com.example.localization.AppStrings
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.NilavilakkuGold
import com.example.ui.theme.StatusOverdueRed
import com.example.ui.theme.StatusPendingAmber
import com.example.util.Formatters
import com.example.util.ReceiptAndReportExporter

@Composable
fun AdminFinanceAndReportsScreen(
    language: AppLanguage,
    config: TempleAppConfig,
    isOnline: Boolean,
    isBootstrappedAdmin: Boolean,
    isSuperAdmin: Boolean,
    permissions: List<String>,
    groups: List<KuriGroup>,
    members: List<Member>,
    enrollments: List<KuriEnrollment>,
    installments: List<InstallmentSchedule>,
    payments: List<PaymentTransaction>,
    draws: List<KuriDraw>,
    cashbook: List<CashbookEntry>,
    auditLogs: List<AuditLog>,
    approvalRequests: List<ApprovalRequest>,
    offlineMutations: List<SyncMutationEntity>,
    initialSubTab: Int = 0,
    onRecordPayment: (KuriGroup, KuriEnrollment, Long, Long, String, String, String, Long, Map<String, String>) -> Unit,
    onVerifyProof: (PaymentTransaction, Boolean, KuriGroup?, KuriEnrollment?) -> Unit,
    onReconcilePayment: (PaymentTransaction, Long, String) -> Unit,
    onAddCashbookEntry: (String, String, String, Long, String, String) -> Unit,
    onImportCashbookCsv: (String) -> Unit,
    onResolveApproval: (ApprovalRequest, Boolean, String) -> Unit,
    onSyncOfflineQueue: () -> Unit,
    onConflictKeepServer: (SyncMutationEntity) -> Unit,
    onConflictForceLocal: (SyncMutationEntity) -> Unit,
    onOpenReceipt: (PaymentTransaction) -> Unit
) {
    val context = LocalContext.current
    var subTab by remember(initialSubTab) { mutableStateOf(initialSubTab) }
    var reconcileTarget by remember { mutableStateOf<PaymentTransaction?>(null) }
    var showCashbookDialog by remember { mutableStateOf(false) }

    val canRecordPayment = KuriFinancialEngine.hasPermission(isBootstrappedAdmin, isSuperAdmin, permissions, AppPermissions.RECORD_PAYMENTS)
    val canVerifyProofs = KuriFinancialEngine.hasPermission(isBootstrappedAdmin, isSuperAdmin, permissions, AppPermissions.VERIFY_PROOFS)
    val canReconcile = KuriFinancialEngine.hasPermission(isBootstrappedAdmin, isSuperAdmin, permissions, AppPermissions.RECONCILE)
    val canExport = KuriFinancialEngine.hasPermission(isBootstrappedAdmin, isSuperAdmin, permissions, AppPermissions.EXPORT_REPORTS) &&
        AppModules.REPORTS_EXPORT in config.enabledModules
    val canImportCsv = AppModules.CSV_IMPORT in config.enabledModules
    val pendingApprovalsCount = approvalRequests.count { it.status == "pending_checker" }
    val pendingOfflineCount = offlineMutations.count { it.status == "PENDING" || it.status == "CONFLICT" || it.status == "FAILED" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val tabs = listOf(
                0 to (if (language == AppLanguage.ML) "പിരിവ് & തെളിവ്" else "Collect & Proofs"),
                1 to (if (language == AppLanguage.ML) "ക്യാഷ്‌ബുക്ക്" else "Cashbook & Dues"),
                2 to AppStrings.navReceipts.get(language),
                3 to (if (language == AppLanguage.ML) "റിപ്പോർട്ടുകൾ & ഓഡിറ്റ്" else "Reports & Audit"),
                4 to "Approvals ($pendingApprovalsCount) & Sync ($pendingOfflineCount)"
            )
            items(tabs) { (idx, label) ->
                FilterChip(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    label = { Text(label) }
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        when (subTab) {
            0 -> CollectAndProofsSection(
                language = language,
                groups = groups.filter { it.status == "active" },
                enrollments = enrollments,
                installments = installments,
                payments = payments,
                dynamicFields = config.dynamicFields.filter { it.formTarget == "payment_entry" },
                canRecordPayment = canRecordPayment,
                canVerifyProofs = canVerifyProofs,
                onRecordPayment = onRecordPayment,
                onVerifyProof = { tx, ok ->
                    val grp = groups.find { it.id == tx.groupId }
                    val enr = enrollments.find { it.id == tx.enrollmentId }
                    onVerifyProof(tx, ok, grp, enr)
                }
            )
            1 -> CashbookAndOutstandingSection(
                language = language,
                cashbook = cashbook,
                enrollments = enrollments,
                installments = installments,
                canImportCsv = canImportCsv,
                onAddCashbook = { showCashbookDialog = true },
                onImportCashbookCsv = onImportCashbookCsv,
                onSendReminder = { enr, pendingAmt, month ->
                    ReceiptAndReportExporter.sharePaymentReminder(
                        context = context,
                        memberName = enr.memberName,
                        groupName = enr.groupName,
                        tokenNumber = enr.tokenNumber,
                        amount = pendingAmt,
                        monthNumber = month
                    )
                }
            )
            2 -> ReceiptsListSection(
                language = language,
                payments = payments,
                canReconcile = canReconcile,
                showQrVerify = AppModules.QR_VERIFICATION in config.enabledModules,
                onOpenReceipt = onOpenReceipt,
                onReconcile = { reconcileTarget = it }
            )
            3 -> ReportsAndAuditSection(
                language = language,
                members = members,
                groups = groups,
                enrollments = enrollments,
                payments = payments,
                draws = draws,
                cashbook = cashbook,
                auditLogs = auditLogs,
                canExport = canExport
            )
            else -> MakerCheckerAndOfflineSyncSection(
                language = language,
                isOnline = isOnline,
                approvalRequests = approvalRequests,
                offlineMutations = offlineMutations,
                onResolveApproval = onResolveApproval,
                onSyncOfflineQueue = onSyncOfflineQueue,
                onConflictKeepServer = onConflictKeepServer,
                onConflictForceLocal = onConflictForceLocal
            )
        }
    }

    reconcileTarget?.let { tx ->
        ReconcilePaymentDialog(
            payment = tx,
            onDismiss = { reconcileTarget = null },
            onConfirm = { newAmt, reason ->
                onReconcilePayment(tx, newAmt, reason)
                reconcileTarget = null
            }
        )
    }

    if (showCashbookDialog) {
        AddCashbookEntryDialog(
            onDismiss = { showCashbookDialog = false },
            onConfirm = { type, cat, catMl, amt, mode, desc ->
                onAddCashbookEntry(type, cat, catMl, amt, mode, desc)
                showCashbookDialog = false
            }
        )
    }
}

@Composable
private fun MakerCheckerAndOfflineSyncSection(
    language: AppLanguage,
    isOnline: Boolean,
    approvalRequests: List<ApprovalRequest>,
    offlineMutations: List<SyncMutationEntity>,
    onResolveApproval: (ApprovalRequest, Boolean, String) -> Unit,
    onSyncOfflineQueue: () -> Unit,
    onConflictKeepServer: (SyncMutationEntity) -> Unit,
    onConflictForceLocal: (SyncMutationEntity) -> Unit
) {
    val pendingReqs = approvalRequests.filter { it.status == "pending_checker" }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NilavilakkuGold.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Offline Room Sync Queue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (isOnline) "Network: Online • ${offlineMutations.size} total queue item(s)"
                                else "Network: Offline • New collections cached locally in Room",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onSyncOfflineQueue,
                            enabled = isOnline && offlineMutations.any { it.status == "PENDING" || it.status == "FAILED" },
                            modifier = Modifier.testTag("sync_offline_now_btn")
                        ) {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync")
                        }
                    }
                }
            }
        }

        if (offlineMutations.isNotEmpty()) {
            items(offlineMutations.take(20), key = { it.id }) { mut ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (mut.status == "CONFLICT") StatusOverdueRed else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(mut.summary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            StatusBadge(status = mut.status, language = language)
                        }
                        if (mut.serverConflictSummary.isNotBlank()) {
                            Text(mut.serverConflictSummary, color = StatusOverdueRed, style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onConflictKeepServer(mut) }, modifier = Modifier.weight(1f)) {
                                    Text("Keep Server")
                                }
                                Button(onClick = { onConflictForceLocal(mut) }, modifier = Modifier.weight(1f)) {
                                    Text("Force Local")
                                }
                            }
                        } else if (mut.errorMessage.isNotBlank()) {
                            Text(mut.errorMessage, color = StatusPendingAmber, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Maker-Checker Dual Control Queue (${pendingReqs.size} pending)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        if (pendingReqs.isEmpty()) {
            item {
                EmptyLedgerState(
                    title = "No Pending Checker Requests",
                    subtitle = "High-value payments, payouts, and reconciliations requiring second-officer verification appear here.",
                    icon = Icons.Rounded.VerifiedUser
                )
            }
        } else {
            items(pendingReqs, key = { it.id }) { req ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NilavilakkuGold)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${req.requestType} • ${Formatters.rupee(req.amount)}", fontWeight = FontWeight.Bold)
                            StatusBadge(status = req.status, language = language)
                        }
                        Text(req.summary, style = MaterialTheme.typography.bodySmall)
                        Text("Maker: ${req.makerName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onResolveApproval(req, true, "Verified by Checker") }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Check, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Approve")
                            }
                            OutlinedButton(onClick = { onResolveApproval(req, false, "Declined by Checker") }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Close, contentDescription = null, tint = StatusOverdueRed)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reject", color = StatusOverdueRed)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun ReconcilePaymentDialog(
    payment: PaymentTransaction,
    onDismiss: () -> Unit,
    onConfirm: (Long, String) -> Unit
) {
    var amount by remember { mutableStateOf(payment.amount.toString()) }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reconcile ${payment.receiptNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Original Amount: ${Formatters.rupee(payment.amount)}")
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Corrected Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Audit Reason *") })
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amount.toLongOrNull() ?: payment.amount, reason) },
                enabled = (amount.toLongOrNull() ?: 0L) > 0L && reason.isNotBlank()
            ) { Text("Reconcile") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddCashbookEntryDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, Long, String, String) -> Unit
) {
    var entryType by remember { mutableStateOf("TEMPLE_INCOME") }
    var category by remember { mutableStateOf("Vazhipadu / Donation") }
    var categoryMl by remember { mutableStateOf("വഴിപാട് / സംഭാവന") }
    var amount by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("CASH") }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Cashbook Entry") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = entryType == "TEMPLE_INCOME", onClick = { entryType = "TEMPLE_INCOME" }, label = { Text("Income") })
                    FilterChip(selected = entryType == "TEMPLE_EXPENSE", onClick = { entryType = "TEMPLE_EXPENSE" }, label = { Text("Expense") })
                }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category *") }, singleLine = true)
                OutlinedTextField(value = categoryMl, onValueChange = { categoryMl = it }, label = { Text("Category (Malayalam)") }, singleLine = true)
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("CASH", "UPI", "BANK").forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                    }
                }
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description *") })
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(entryType, category, categoryMl, amount.toLongOrNull() ?: 0L, mode, desc) },
                enabled = category.isNotBlank() && (amount.toLongOrNull() ?: 0L) > 0L && desc.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

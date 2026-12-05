package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLog
import com.example.data.model.CashbookEntry
import com.example.data.model.DynamicFormField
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
import com.example.ui.components.DynamicFormFieldsSection
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.StatusOverdueRed
import com.example.ui.theme.StatusPaidGreen
import com.example.util.Formatters
import com.example.util.ReceiptAndReportExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectAndProofsSection(
    language: AppLanguage,
    groups: List<KuriGroup>,
    enrollments: List<KuriEnrollment>,
    installments: List<InstallmentSchedule>,
    payments: List<PaymentTransaction>,
    dynamicFields: List<DynamicFormField>,
    canRecordPayment: Boolean,
    canVerifyProofs: Boolean,
    onRecordPayment: (KuriGroup, KuriEnrollment, Long, Long, String, String, String, Long, Map<String, String>) -> Unit,
    onVerifyProof: (PaymentTransaction, Boolean) -> Unit
) {
    var selectedGroupId by remember { mutableStateOf(groups.firstOrNull()?.id) }
    val selectedGroup = remember(groups, selectedGroupId) {
        groups.find { it.id == selectedGroupId } ?: groups.firstOrNull()
    }
    var groupMenuOpen by remember { mutableStateOf(false) }
    val groupEnrollments = remember(selectedGroup?.id, enrollments) {
        enrollments.filter { it.groupId == selectedGroup?.id }
    }
    var selectedEnrollmentId by remember { mutableStateOf(groupEnrollments.firstOrNull()?.id) }
    val selectedEnrollment = remember(groupEnrollments, selectedEnrollmentId) {
        groupEnrollments.find { it.id == selectedEnrollmentId } ?: groupEnrollments.firstOrNull()
    }
    var enrMenuOpen by remember { mutableStateOf(false) }

    val nextPendingMonth = remember(selectedEnrollment?.id, installments) {
        val enrId = selectedEnrollment?.id ?: return@remember 1L
        installments.filter { it.enrollmentId == enrId && it.status != "paid" && it.status != "advance" }
            .minOfOrNull { it.monthNumber } ?: (selectedGroup?.currentMonth ?: 1L)
    }
    val targetInst = remember(selectedEnrollment?.id, nextPendingMonth, installments) {
        installments.find { it.enrollmentId == selectedEnrollment?.id && it.monthNumber == nextPendingMonth }
    }
    val suggestedPenalty = remember(selectedGroup?.id, targetInst?.status) {
        if (selectedGroup != null && targetInst != null && targetInst.status == "overdue") {
            KuriFinancialEngine.calculatePenalty(
                expectedAmount = targetInst.expectedAmount,
                paidAmount = targetInst.paidAmount,
                isOverdue = true,
                daysPastGrace = 1L,
                lateFeeAmount = selectedGroup.lateFeeAmount
            )
        } else 0L
    }

    var monthInput by remember(selectedEnrollment?.id, nextPendingMonth) { mutableStateOf(nextPendingMonth.toString()) }
    var amountInput by remember(selectedGroup?.id) { mutableStateOf((selectedGroup?.installmentAmount ?: 0L).toString()) }
    var penaltyInput by remember(suggestedPenalty) { mutableStateOf(suggestedPenalty.toString()) }
    var paymentMode by remember { mutableStateOf("CASH") }
    var paymentRef by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val customValues = remember { mutableStateMapOf<String, String>() }
    var validationError by remember { mutableStateOf<String?>(null) }

    val pendingProofs = payments.filter { it.verificationStatus == "pending_verification" }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (canRecordPayment) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = AppStrings.recordPayment.get(language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (groups.isEmpty() || enrollments.isEmpty()) {
                            Text(
                                text = "Create a Kuri group and assign at least one member token to record collections.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            ExposedDropdownMenuBox(expanded = groupMenuOpen, onExpandedChange = { groupMenuOpen = it }) {
                                OutlinedTextField(
                                    value = selectedGroup?.name ?: "",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Kuri Group") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(groupMenuOpen) },
                                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
                                )
                                ExposedDropdownMenu(expanded = groupMenuOpen, onDismissRequest = { groupMenuOpen = false }) {
                                    groups.forEach { g ->
                                        DropdownMenuItem(
                                            text = { Text(g.name) },
                                            onClick = {
                                                selectedGroupId = g.id
                                                selectedEnrollmentId = null
                                                groupMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            ExposedDropdownMenuBox(expanded = enrMenuOpen, onExpandedChange = { enrMenuOpen = it }) {
                                OutlinedTextField(
                                    value = selectedEnrollment?.let { "Token #${it.tokenNumber} • ${it.memberName}" } ?: "No members enrolled",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Member / Token") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(enrMenuOpen) },
                                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
                                )
                                ExposedDropdownMenu(expanded = enrMenuOpen, onDismissRequest = { enrMenuOpen = false }) {
                                    groupEnrollments.forEach { e ->
                                        DropdownMenuItem(
                                            text = { Text("Token #${e.tokenNumber} • ${e.memberName} (Bal ${Formatters.rupee(e.outstandingBalance)})") },
                                            onClick = {
                                                selectedEnrollmentId = e.id
                                                enrMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = monthInput,
                                    onValueChange = { monthInput = it },
                                    label = { Text("Month #") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(0.9f)
                                )
                                OutlinedTextField(
                                    value = amountInput,
                                    onValueChange = { amountInput = it },
                                    label = { Text("Amount ₹ *") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1.3f).testTag("collect_amount_input")
                                )
                                OutlinedTextField(
                                    value = penaltyInput,
                                    onValueChange = { penaltyInput = it },
                                    label = { Text("Late Fee ₹") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(
                                text = "Supports Partial, Advance & Overdue Late Fee allocation automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("CASH", "UPI", "BANK").forEach { mode ->
                                    FilterChip(selected = paymentMode == mode, onClick = { paymentMode = mode }, label = { Text(mode) })
                                }
                            }
                            if (paymentMode != "CASH") {
                                OutlinedTextField(
                                    value = paymentRef,
                                    onValueChange = { paymentRef = it },
                                    label = { Text("UPI / Bank Ref No.") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (dynamicFields.isNotEmpty()) {
                                DynamicFormFieldsSection(
                                    fields = dynamicFields,
                                    values = customValues,
                                    contextValues = mapOf("paymentMode" to paymentMode),
                                    language = language,
                                    onValueChange = { k, v -> customValues[k] = v }
                                )
                            }
                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("Notes (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            validationError?.let {
                                Text(it, color = StatusOverdueRed, style = MaterialTheme.typography.bodySmall)
                            }
                            Button(
                                onClick = {
                                    val g = selectedGroup
                                    val e = selectedEnrollment
                                    val amt = amountInput.toLongOrNull() ?: 0L
                                    val pen = penaltyInput.toLongOrNull() ?: 0L
                                    val m = monthInput.toLongOrNull() ?: 1L
                                    val dynErr = KuriFinancialEngine.validateDynamicFields(
                                        dynamicFields, customValues, mapOf("paymentMode" to paymentMode)
                                    )
                                    if (dynErr != null) {
                                        validationError = dynErr
                                    } else if (g != null && e != null && amt > 0L) {
                                        validationError = null
                                        onRecordPayment(g, e, m, amt, paymentMode, paymentRef, notes, pen, customValues.toMap())
                                        paymentRef = ""
                                        notes = ""
                                    }
                                },
                                enabled = selectedGroup != null && selectedEnrollment != null && (amountInput.toLongOrNull() ?: 0L) > 0L,
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("submit_payment_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(AppStrings.recordPayment.get(language))
                            }
                        }
                    }
                }
            }
        }

        if (canVerifyProofs) {
            item {
                Text(
                    text = if (language == AppLanguage.ML) "പരിശോധിക്കാനുള്ള പേയ്‌മെന്റ് തെളിവുകൾ (${pendingProofs.size})"
                    else "Pending Member Proof Verifications (${pendingProofs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (pendingProofs.isEmpty()) {
                item {
                    EmptyLedgerState(
                        title = "No Pending Proofs",
                        subtitle = "UPI and Bank payment proofs uploaded by members will appear here for approval."
                    )
                }
            } else {
                items(pendingProofs, key = { it.id }) { tx ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("${tx.memberName} (Token #${tx.tokenNumber})", fontWeight = FontWeight.Bold)
                                    Text("${tx.groupName} • Month ${tx.monthNumber} • ${tx.paymentMode}", style = MaterialTheme.typography.bodySmall)
                                    if (tx.paymentRef.isNotBlank()) Text("Ref: ${tx.paymentRef}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text(Formatters.rupee(tx.amount), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            if (tx.proofImageBase64.isNotBlank()) {
                                val bmp = remember(tx.proofImageBase64) { ReceiptAndReportExporter.decodeBase64Bitmap(tx.proofImageBase64) }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Payment proof",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxWidth().height(160.dp)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onVerifyProof(tx, true) }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Check, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(AppStrings.verify.get(language))
                                }
                                OutlinedButton(onClick = { onVerifyProof(tx, false) }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, tint = StatusOverdueRed)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(AppStrings.reject.get(language), color = StatusOverdueRed)
                                }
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
fun CashbookAndOutstandingSection(
    language: AppLanguage,
    cashbook: List<CashbookEntry>,
    enrollments: List<KuriEnrollment>,
    installments: List<InstallmentSchedule>,
    canImportCsv: Boolean,
    onAddCashbook: () -> Unit,
    onImportCashbookCsv: (String) -> Unit,
    onSendReminder: (KuriEnrollment, Long, Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
                }
                if (!text.isNullOrBlank()) onImportCashbookCsv(text)
            }
        }
    }

    val totalInflow = cashbook.filter { it.entryType == "KURI_COLLECTION" || it.entryType == "TEMPLE_INCOME" }.sumOf { it.amount }
    val totalOutflow = cashbook.filter { it.entryType == "KURI_PAYOUT" || it.entryType == "TEMPLE_EXPENSE" }.sumOf { it.amount }
    val netBalance = totalInflow - totalOutflow + cashbook.filter { it.entryType == "RECONCILIATION" }.sumOf { it.amount }

    val overdueOrDue = enrollments.mapNotNull { enr ->
        val pending = installments.filter { it.enrollmentId == enr.id && (it.status == "overdue" || it.status == "partial" || it.status == "pending") }
        val overdueOnly = pending.filter { it.status == "overdue" || it.status == "partial" }
        val target = overdueOnly.firstOrNull() ?: pending.firstOrNull()
        if (target != null) Triple(enr, (target.expectedAmount - target.paidAmount).coerceAtLeast(0L), target.monthNumber) else null
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Temple Cashbook Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column { Text("Inflow", style = MaterialTheme.typography.labelSmall); Text(Formatters.rupee(totalInflow), color = StatusPaidGreen, fontWeight = FontWeight.Bold) }
                        Column { Text("Outflow", style = MaterialTheme.typography.labelSmall); Text(Formatters.rupee(totalOutflow), color = StatusOverdueRed, fontWeight = FontWeight.Bold) }
                        Column(horizontalAlignment = Alignment.End) { Text("Net Balance", style = MaterialTheme.typography.labelSmall); Text(Formatters.rupee(netBalance), fontWeight = FontWeight.Bold) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = onAddCashbook, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Income / Expense")
                        }
                        if (canImportCsv) {
                            OutlinedButton(
                                onClick = { csvLauncher.launch(arrayOf("text/*", "text/csv", "application/*")) },
                                modifier = Modifier.testTag("import_cashbook_csv_btn")
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("CSV")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (language == AppLanguage.ML) "കുടിശ്ശിക & ഓർമ്മപ്പെടുത്തലുകൾ (${overdueOrDue.size})" else "Outstanding Dues & Reminders (${overdueOrDue.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        items(overdueOrDue.take(15), key = { it.first.id }) { (enr, amt, month) ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${enr.memberName} (Token #${enr.tokenNumber})", fontWeight = FontWeight.Bold)
                        Text("${enr.groupName} • Month $month • Due ${Formatters.rupee(amt)}", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = { onSendReminder(enr, amt, month) }) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Remind")
                    }
                }
            }
        }

        item { Text("Cashbook & Daily Register (${cashbook.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        if (cashbook.isEmpty()) {
            item { EmptyLedgerState("No Cashbook Entries", "Collections, prize payouts, and temple income/expenses appear here.") }
        } else {
            items(cashbook.take(25), key = { it.id }) { entry ->
                val isCredit = entry.entryType == "KURI_COLLECTION" || entry.entryType == "TEMPLE_INCOME"
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${entry.category} (${entry.paymentMode})", fontWeight = FontWeight.SemiBold)
                            Text(entry.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.dateTime(entry.entryDate), style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            text = "${if (isCredit) "+" else "-"}${Formatters.rupee(kotlin.math.abs(entry.amount))}",
                            color = if (isCredit) StatusPaidGreen else StatusOverdueRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
fun ReceiptsListSection(
    language: AppLanguage,
    payments: List<PaymentTransaction>,
    canReconcile: Boolean,
    showQrVerify: Boolean,
    onOpenReceipt: (PaymentTransaction) -> Unit,
    onReconcile: (PaymentTransaction) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showQrVerifier by remember { mutableStateOf(false) }

    val filtered = payments.filter {
        query.isBlank() || it.receiptNumber.contains(query, true) || it.memberName.contains(query, true) || it.groupName.contains(query, true)
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search receipt, member, Kuri") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                if (showQrVerify) {
                    FilledTonalButton(
                        onClick = { showQrVerifier = true },
                        modifier = Modifier.testTag("open_qr_verifier_btn")
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Verify QR")
                    }
                }
            }
        }
        if (filtered.isEmpty()) {
            item { EmptyLedgerState("No Receipts Found", "Verified payments automatically generate receipts.") }
        } else {
            items(filtered, key = { it.id }) { tx ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenReceipt(tx) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${tx.receiptNumber} • ${tx.memberName}", fontWeight = FontWeight.Bold)
                            Text("${tx.groupName} • Month ${tx.monthNumber} • ${tx.paymentMode}", style = MaterialTheme.typography.bodySmall)
                            Spacer(modifier = Modifier.height(4.dp))
                            StatusBadge(status = tx.verificationStatus, language = language)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Formatters.rupee(tx.amount), fontWeight = FontWeight.Bold, color = StatusPaidGreen)
                            if (canReconcile) {
                                TextButton(onClick = { onReconcile(tx) }) {
                                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(AppStrings.reconcile.get(language))
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showQrVerifier) {
        QrReceiptVerifierDialog(
            language = language,
            payments = payments,
            onDismiss = { showQrVerifier = false },
            onOpenMatchedReceipt = { tx ->
                showQrVerifier = false
                onOpenReceipt(tx)
            }
        )
    }
}

@Composable
private fun QrReceiptVerifierDialog(
    language: AppLanguage,
    payments: List<PaymentTransaction>,
    onDismiss: () -> Unit,
    onOpenMatchedReceipt: (PaymentTransaction) -> Unit
) {
    var payloadInput by remember { mutableStateOf("") }
    val parsed = remember(payloadInput) { KuriFinancialEngine.parseReceiptQrPayload(payloadInput) }
    val matchedTx = remember(parsed, payments) {
        if (parsed == null) null else payments.find { it.receiptNumber.equals(parsed.receiptNumber, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(AppStrings.verifyQrLabel.get(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Paste or scan a Temple Kuri QR payload (KKT|KKT-...|...) to validate checksum & ledger match.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = payloadInput,
                    onValueChange = { payloadInput = it },
                    label = { Text("QR Payload String") },
                    modifier = Modifier.fillMaxWidth().testTag("qr_payload_input")
                )
                if (payloadInput.isNotBlank()) {
                    if (parsed == null) {
                        Text("Invalid or tampered QR checksum!", color = StatusOverdueRed, fontWeight = FontWeight.Bold)
                    } else {
                        Text(
                            text = "Checksum Authentic: ${parsed.receiptNumber} • Token #${parsed.tokenNumber} • ${Formatters.rupee(parsed.amount)}",
                            color = StatusPaidGreen,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (matchedTx != null) {
                            OutlinedButton(onClick = { onOpenMatchedReceipt(matchedTx) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Open Matched Receipt (${matchedTx.memberName})")
                            }
                        } else {
                            Text("Not found in local ledger slice.", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun ReportsAndAuditSection(
    language: AppLanguage,
    members: List<Member>,
    groups: List<KuriGroup>,
    enrollments: List<KuriEnrollment>,
    payments: List<PaymentTransaction>,
    draws: List<KuriDraw>,
    cashbook: List<CashbookEntry>,
    auditLogs: List<AuditLog>,
    canExport: Boolean
) {
    val context = LocalContext.current
    val reportTypes = listOf(
        "Daily Collection",
        "Monthly Summary",
        "Annual Summary",
        "Member-wise Ledger",
        "Kuri-wise Summary",
        "Outstanding Dues",
        "Income & Expense"
    )
    var selectedReport by remember { mutableStateOf(reportTypes.first()) }

    fun buildReportLinesAndCsv(): Pair<List<String>, Pair<List<String>, List<List<String>>>> {
        return when (selectedReport) {
            "Member-wise Ledger" -> {
                val lines = enrollments.map { "${it.membershipId} | ${it.memberName} | ${it.groupName} #${it.tokenNumber} | Paid ${Formatters.rupee(it.totalPaid)} | Bal ${Formatters.rupee(it.outstandingBalance)}" }
                val rows = enrollments.map { listOf(it.membershipId, it.memberName, it.groupName, it.tokenNumber.toString(), it.totalPaid.toString(), it.outstandingBalance.toString()) }
                lines to (listOf("MemberID", "Name", "Kuri", "Token", "TotalPaid", "Outstanding") to rows)
            }
            "Kuri-wise Summary" -> {
                val lines = groups.map { "${it.name} (${it.status}) | Sala ${Formatters.rupee(it.kuriAmount)} | ${Formatters.rupee(it.installmentAmount)}/mo | Month ${it.currentMonth}/${it.durationMonths}" }
                val rows = groups.map { listOf(it.name, it.status, it.kuriAmount.toString(), it.installmentAmount.toString(), it.currentMonth.toString(), it.durationMonths.toString()) }
                lines to (listOf("Group", "Status", "Sala", "Installment", "CurrentMonth", "Duration") to rows)
            }
            "Outstanding Dues" -> {
                val due = enrollments.filter { it.outstandingBalance > 0L }
                val lines = due.map { "${it.memberName} (${it.membershipId}) | ${it.groupName} #${it.tokenNumber} | Outstanding ${Formatters.rupee(it.outstandingBalance)}" }
                val rows = due.map { listOf(it.membershipId, it.memberName, it.groupName, it.tokenNumber.toString(), it.outstandingBalance.toString()) }
                lines to (listOf("MemberID", "Name", "Kuri", "Token", "Outstanding") to rows)
            }
            "Income & Expense" -> {
                val lines = cashbook.map { "${it.entryType} | ${it.category} | ${Formatters.rupee(it.amount)} | ${it.paymentMode} | ${it.description}" }
                val rows = cashbook.map { listOf(it.entryType, it.category, it.amount.toString(), it.paymentMode, it.description) }
                lines to (listOf("Type", "Category", "Amount", "Mode", "Description") to rows)
            }
            else -> {
                val lines = payments.map { "${it.receiptNumber} | ${it.memberName} | ${it.groupName} M${it.monthNumber} | ${Formatters.rupee(it.amount)} | ${it.paymentMode}" }
                val rows = payments.map { listOf(it.receiptNumber, it.memberName, it.groupName, it.monthNumber.toString(), it.amount.toString(), it.paymentMode, it.verificationStatus) }
                lines to (listOf("ReceiptNo", "Member", "Kuri", "Month", "Amount", "Mode", "Status") to rows)
            }
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (canExport) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (language == AppLanguage.ML) "റിപ്പോർട്ടുകൾ & എക്സ്പോർട്ട്" else "Reports & Analytics Export",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(reportTypes) { r ->
                                FilterChip(selected = selectedReport == r, onClick = { selectedReport = r }, label = { Text(r) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    val (lines, _) = buildReportLinesAndCsv()
                                    val pdf = ReceiptAndReportExporter.generateReportPdf(context, selectedReport, lines.ifEmpty { listOf("No records available for this report.") })
                                    ReceiptAndReportExporter.shareFile(context, pdf, "application/pdf", "Export $selectedReport PDF")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PDF")
                            }
                            FilledTonalButton(
                                onClick = {
                                    val (_, csv) = buildReportLinesAndCsv()
                                    val file = ReceiptAndReportExporter.generateCsvReport(context, selectedReport.replace(" ", "_"), csv.first, csv.second)
                                    ReceiptAndReportExporter.shareFile(context, file, "text/csv", "Export $selectedReport Excel CSV")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Excel (CSV)")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val backup = ReceiptAndReportExporter.generateFullBackupJson(context, members, groups, enrollments, payments, draws, cashbook)
                                ReceiptAndReportExporter.shareFile(context, backup, "application/json", "Export Temple Kuri JSON Backup")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(AppStrings.backupExportTitle.get(language))
                        }
                    }
                }
            }
        }

        item { Text(AppStrings.auditLogsTitle.get(language) + " (${auditLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        if (auditLogs.isEmpty()) {
            item { EmptyLedgerState("No Audit Logs", "All administrative and financial mutations are logged immutably.", icon = Icons.Rounded.History) }
        } else {
            items(auditLogs.take(30), key = { it.id }) { log ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${log.actionType} • ${log.actorName}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        Text(log.summary, style = MaterialTheme.typography.bodySmall)
                        Text(Formatters.dateTime(log.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

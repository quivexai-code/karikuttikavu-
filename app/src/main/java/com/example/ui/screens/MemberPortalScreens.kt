package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.InstallmentSchedule
import com.example.data.model.KuriDraw
import com.example.data.model.KuriEnrollment
import com.example.data.model.KuriGroup
import com.example.data.model.NotificationItem
import com.example.data.model.PaymentTransaction
import com.example.data.preferences.AppLanguage
import com.example.localization.AppStrings
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.MetricCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.TempleHeaderBanner
import com.example.ui.theme.NilavilakkuGold
import com.example.ui.theme.StatusPaidGreen
import com.example.ui.theme.StatusPendingAmber
import com.example.util.Formatters
import com.example.util.ReceiptAndReportExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MemberDashboardTab(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    memberName: String,
    membershipId: String,
    groups: List<KuriGroup>,
    enrollments: List<KuriEnrollment>,
    installments: List<InstallmentSchedule>,
    onSubmitProof: (KuriEnrollment, Long, Long, String, String, String?, String) -> Unit
) {
    var proofTarget by remember { mutableStateOf<KuriEnrollment?>(null) }

    val totalPaid = enrollments.sumOf { it.totalPaid }
    val remaining = enrollments.sumOf { it.outstandingBalance }
    val nextPending = installments
        .filter { it.status == "pending" || it.status == "overdue" || it.status == "partial" }
        .minByOrNull { it.monthNumber }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            TempleHeaderBanner(
                language = language,
                onToggleLanguage = onToggleLanguage,
                subtitle = "$memberName • $membershipId"
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricCard(
                    title = if (language == AppLanguage.ML) "ആകെ അടച്ചത്" else "Total Paid",
                    value = Formatters.rupee(totalPaid),
                    icon = Icons.Rounded.AccountBalanceWallet,
                    accentColor = StatusPaidGreen,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = if (language == AppLanguage.ML) "ബാക്കി തുക" else "Remaining Balance",
                    value = Formatters.rupee(remaining),
                    icon = Icons.Rounded.Savings,
                    accentColor = StatusPendingAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = NilavilakkuGold)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (language == AppLanguage.ML) "അടുത്ത തവണ തീയതി" else "Next Payment Due",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = nextPending?.let { "${it.dueDateLabel} • ${Formatters.rupee((it.expectedAmount - it.paidAmount).coerceAtLeast(0L))}" }
                                ?: (if (language == AppLanguage.ML) "എല്ലാ തവണകളും അടച്ചു" else "All current installments settled"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = if (language == AppLanguage.ML) "എന്റെ കുറി പാസ്സ്ബുക്കുകൾ" else "My Kuri Passbooks (${enrollments.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (enrollments.isEmpty()) {
            item {
                EmptyLedgerState(
                    title = if (language == AppLanguage.ML) "കുറിയിൽ ചേർന്നിട്ടില്ല" else "No Enrolled Kuris Yet",
                    subtitle = if (language == AppLanguage.ML)
                        "ക്ഷേത്ര കമ്മിറ്റി നിങ്ങൾക്ക് ടോക്കൺ അനുവദിക്കുമ്പോൾ ഇവിടെ കാണാം."
                    else
                        "Your passbook cards will appear once the Temple Committee assigns your Kuri token."
                )
            }
        } else {
            items(enrollments, key = { it.id }) { enr ->
                val grp = groups.find { it.id == enr.groupId }
                val totalMonths = grp?.durationMonths?.coerceAtLeast(1L) ?: 12L
                val progress = (enr.paidMonthsCount.toFloat() / totalMonths.toFloat()).coerceIn(0f, 1f)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (language == AppLanguage.ML) enr.groupNameMl.ifBlank { enr.groupName } else enr.groupName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("Token #${enr.tokenNumber} • Paid ${enr.paidMonthsCount}/$totalMonths months", style = MaterialTheme.typography.bodySmall)
                            }
                            StatusBadge(status = enr.status, language = language)
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = NilavilakkuGold
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Paid: ${Formatters.rupee(enr.totalPaid)}", color = StatusPaidGreen, fontWeight = FontWeight.Bold)
                            Text("Balance: ${Formatters.rupee(enr.outstandingBalance)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            onClick = { proofTarget = enr },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_proof_button")
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(AppStrings.submitProof.get(language))
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    proofTarget?.let { enr ->
        val defaultAmt = groups.find { it.id == enr.groupId }?.installmentAmount ?: 1000L
        val nextM = installments.filter { it.enrollmentId == enr.id && it.status != "paid" }.minOfOrNull { it.monthNumber } ?: 1L
        SubmitProofDialog(
            language = language,
            enrollment = enr,
            defaultMonth = nextM,
            defaultAmount = defaultAmt,
            onDismiss = { proofTarget = null },
            onSubmit = { m, amt, mode, ref, b64, notes ->
                onSubmitProof(enr, m, amt, mode, ref, b64, notes)
                proofTarget = null
            }
        )
    }
}

@Composable
fun MemberInstallmentsAndReceiptsTab(
    language: AppLanguage,
    installments: List<InstallmentSchedule>,
    payments: List<PaymentTransaction>,
    onOpenReceipt: (PaymentTransaction) -> Unit
) {
    var mode by remember { mutableStateOf(0) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilterChip(
                selected = mode == 0,
                onClick = { mode = 0 },
                label = { Text(AppStrings.navReceipts.get(language) + " (${payments.size})") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = mode == 1,
                onClick = { mode = 1 },
                label = { Text(if (language == AppLanguage.ML) "തവണ പട്ടിക (${installments.size})" else "Installments (${installments.size})") },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (mode == 0) {
                if (payments.isEmpty()) {
                    item {
                        EmptyLedgerState(
                            title = if (language == AppLanguage.ML) "രസീതുകൾ ഇല്ല" else "No Receipts Yet",
                            subtitle = "Verified installment receipts can be viewed, printed, and downloaded as PDF here.",
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong
                        )
                    }
                } else {
                    items(payments, key = { it.id }) { tx ->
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
                                    Text(tx.receiptNumber, fontWeight = FontWeight.Bold)
                                    Text("${tx.groupName} • Month ${tx.monthNumber} • ${tx.paymentMode}", style = MaterialTheme.typography.bodySmall)
                                    Text(Formatters.dateTime(tx.paidAt), style = MaterialTheme.typography.labelSmall)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(Formatters.rupee(tx.amount), fontWeight = FontWeight.Bold, color = StatusPaidGreen)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    StatusBadge(status = tx.verificationStatus, language = language)
                                }
                            }
                        }
                    }
                }
            } else {
                if (installments.isEmpty()) {
                    item { EmptyLedgerState("No Installments Scheduled", "Installment schedules appear once enrolled in a Kuri.") }
                } else {
                    items(installments, key = { it.id }) { inst ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Token #${inst.tokenNumber} • ${inst.dueDateLabel}", fontWeight = FontWeight.Bold)
                                    Text("Paid ${Formatters.rupee(inst.paidAmount)} of ${Formatters.rupee(inst.expectedAmount)}", style = MaterialTheme.typography.bodySmall)
                                }
                                StatusBadge(status = inst.status, language = language)
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
fun MemberDrawsAndAlertsTab(
    language: AppLanguage,
    draws: List<KuriDraw>,
    notifications: List<NotificationItem>
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (language == AppLanguage.ML) "നറുക്കെടുപ്പ് ഫലങ്ങൾ" else "Kuri Draw Results",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        if (draws.isEmpty()) {
            item {
                EmptyLedgerState(
                    title = "No Draw Results Yet",
                    subtitle = "Monthly Narukkeduppu winners for your Kuri groups appear here.",
                    icon = Icons.Rounded.EmojiEvents
                )
            }
        } else {
            items(draws, key = { it.id }) { draw ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NilavilakkuGold.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${draw.groupName} • Month ${draw.monthNumber}", fontWeight = FontWeight.Bold)
                            Text("Winner: Token #${draw.winnerToken ?: 0} — ${draw.winnerName}", style = MaterialTheme.typography.bodyMedium)
                            Text("Prize: ${Formatters.rupee(draw.prizeAmount)}", color = StatusPaidGreen, fontWeight = FontWeight.Bold)
                        }
                        StatusBadge(status = draw.payoutStatus, language = language)
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (language == AppLanguage.ML) "അറിയിപ്പുകൾ & ക്ഷേത്ര വാർത്തകൾ" else "Alerts & Temple Announcements",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        if (notifications.isEmpty()) {
            item {
                EmptyLedgerState(
                    title = "No Notifications",
                    subtitle = "Due reminders, draw announcements, and temple updates appear here.",
                    icon = Icons.Rounded.Notifications
                )
            }
        } else {
            items(notifications, key = { it.id }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = if (language == AppLanguage.ML && item.titleMl.isNotBlank()) item.titleMl else item.title,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (language == AppLanguage.ML && item.messageMl.isNotBlank()) item.messageMl else item.message,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(Formatters.dateTime(item.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun SubmitProofDialog(
    language: AppLanguage,
    enrollment: KuriEnrollment,
    defaultMonth: Long,
    defaultAmount: Long,
    onDismiss: () -> Unit,
    onSubmit: (Long, Long, String, String, String?, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var monthInput by remember { mutableStateOf(defaultMonth.toString()) }
    var amountInput by remember { mutableStateOf(defaultAmount.toString()) }
    var mode by remember { mutableStateOf("UPI") }
    var ref by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var proofBase64 by remember { mutableStateOf<String?>(null) }
    var hasProofAttached by remember { mutableStateOf(false) }
    var isCompressingProof by remember { mutableStateOf(false) }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isCompressingProof = true
                val encoded = withContext(Dispatchers.IO) {
                    ReceiptAndReportExporter.compressProofUriToBase64(context, uri)
                }
                proofBase64 = encoded
                hasProofAttached = encoded != null
                isCompressingProof = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(AppStrings.submitProof.get(language)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${enrollment.groupName} • Token #${enrollment.tokenNumber}", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = monthInput,
                        onValueChange = { monthInput = it },
                        label = { Text("Month #") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Amount (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1.3f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = mode == "UPI", onClick = { mode = "UPI" }, label = { Text("UPI") })
                    FilterChip(selected = mode == "BANK", onClick = { mode = "BANK" }, label = { Text("Bank Transfer") })
                }
                OutlinedTextField(
                    value = ref,
                    onValueChange = { ref = it },
                    label = { Text("UPI Transaction ID / UTR *") },
                    singleLine = true
                )
                OutlinedButton(
                    onClick = {
                        pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = !isCompressingProof,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        when {
                            isCompressingProof -> "Attaching screenshot..."
                            hasProofAttached -> "Screenshot Attached ✓"
                            else -> "Attach Payment Screenshot (Photo Picker)"
                        }
                    )
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        monthInput.toLongOrNull() ?: defaultMonth,
                        amountInput.toLongOrNull() ?: defaultAmount,
                        mode, ref, proofBase64, notes
                    )
                },
                enabled = !isCompressingProof && (amountInput.toLongOrNull() ?: 0L) > 0L && ref.isNotBlank()
            ) {
                Text("Submit")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

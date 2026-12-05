package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.example.data.model.DynamicFormField
import com.example.data.model.KuriEnrollment
import com.example.data.model.Member
import com.example.data.model.PaymentTransaction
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

@Composable
fun AdminMembersScreen(
    language: AppLanguage,
    members: List<Member>,
    enrollments: List<KuriEnrollment>,
    payments: List<PaymentTransaction>,
    dynamicFields: List<DynamicFormField> = emptyList(),
    canImportCsv: Boolean = true,
    onSaveMember: (
        existingId: String?,
        fullName: String,
        fullNameMl: String,
        phone: String,
        houseName: String,
        email: String,
        notes: String,
        approvalStatus: String,
        activeStatus: String,
        nomineeName: String,
        nomineeRelation: String,
        nomineePhone: String,
        idProofType: String,
        idProofNumberMasked: String,
        documentBase64: String,
        customFields: Map<String, String>
    ) -> Unit,
    onImportMembersCsv: (String) -> Unit,
    onUpdateApproval: (Member, approvalStatus: String, activeStatus: String) -> Unit,
    onOpenReceipt: (PaymentTransaction) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("all") }
    var editingMember by remember { mutableStateOf<Member?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var inspectMember by remember { mutableStateOf<Member?>(null) }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (!text.isNullOrBlank()) {
                    onImportMembersCsv(text)
                }
            }
        }
    }

    val filtered = members.filter { m ->
        val matchesQuery = searchQuery.isBlank() ||
            m.fullName.contains(searchQuery, ignoreCase = true) ||
            m.membershipId.contains(searchQuery, ignoreCase = true) ||
            m.phone.contains(searchQuery, ignoreCase = true) ||
            m.houseName.contains(searchQuery, ignoreCase = true)
        val matchesFilter = when (filterMode) {
            "pending" -> m.approvalStatus == "pending"
            "active" -> m.approvalStatus == "approved" && m.activeStatus == "active"
            "inactive" -> m.activeStatus == "inactive"
            else -> true
        }
        matchesQuery && matchesFilter
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_member_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = AppStrings.addMember.get(language))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AppStrings.navMembers.get(language),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (canImportCsv) {
                        OutlinedButton(
                            onClick = { csvLauncher.launch(arrayOf("text/*", "text/csv", "application/*")) },
                            modifier = Modifier.testTag("import_members_csv_btn")
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (language == AppLanguage.ML) "CSV ഇറക്കുമതി" else "Import CSV")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    label = {
                        Text(
                            if (language == AppLanguage.ML) "പേര്, ID അല്ലെങ്കിൽ ഫോൺ തിരയുക"
                            else "Search by name, ID (KKT-...), phone"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_search_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val chips = listOf(
                        "all" to (if (language == AppLanguage.ML) "എല്ലാവരും (${members.size})" else "All (${members.size})"),
                        "pending" to (if (language == AppLanguage.ML) "അംഗീകാരം (${members.count { it.approvalStatus == "pending" }})" else "Pending (${members.count { it.approvalStatus == "pending" }})"),
                        "active" to (if (language == AppLanguage.ML) "സജീവം" else "Active"),
                        "inactive" to (if (language == AppLanguage.ML) "നിഷ്ക്രിയം" else "Inactive")
                    )
                    items(chips) { (key, label) ->
                        FilterChip(
                            selected = filterMode == key,
                            onClick = { filterMode = key },
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyLedgerState(
                        title = if (language == AppLanguage.ML) "അംഗങ്ങളെ കണ്ടെത്തിയില്ല" else "No Members Found",
                        subtitle = if (language == AppLanguage.ML) "പുതിയ അംഗത്തെ ചേർക്കാൻ + ബട്ടൺ അമർത്തുക." else "Tap + to add a Karinkuttikkavu Temple Kuri member.",
                        icon = Icons.Rounded.Group
                    )
                }
            } else {
                items(filtered, key = { it.id }) { member ->
                    val memberEnrollments = enrollments.filter { it.memberId == member.id }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { inspectMember = member },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (language == AppLanguage.ML && member.fullNameMl.isNotBlank())
                                            "${member.fullNameMl} (${member.fullName})"
                                        else member.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${member.membershipId} • ${member.phone} • ${member.houseName.ifBlank { "-" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (member.nomineeName.isNotBlank()) {
                                        Text(
                                            text = "Nominee: ${member.nomineeName} (${member.nomineeRelation})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { editingMember = member }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit Member")
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusBadge(status = member.approvalStatus, language = language)
                                    StatusBadge(status = member.activeStatus, language = language)
                                    if (member.idProofNumberMasked.isNotBlank()) {
                                        StatusBadge(status = "KYC ✓", language = language)
                                    }
                                }
                                Text(
                                    text = "${memberEnrollments.size} Kuri(s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (member.approvalStatus == "pending") {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onUpdateApproval(member, "approved", "active") },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(AppStrings.approve.get(language))
                                    }
                                    OutlinedButton(
                                        onClick = { onUpdateApproval(member, "rejected", "inactive") },
                                        modifier = Modifier.weight(1f)
                                    ) {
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
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }

    if (showAddDialog || editingMember != null) {
        MemberEditorDialog(
            language = language,
            existing = editingMember,
            dynamicFields = dynamicFields,
            onDismiss = {
                showAddDialog = false
                editingMember = null
            },
            onSave = { name, nameMl, phone, house, email, notes, approval, active, nomName, nomRel, nomPhone, idType, idMasked, docB64, custom ->
                onSaveMember(
                    editingMember?.id, name, nameMl, phone, house, email, notes, approval, active,
                    nomName, nomRel, nomPhone, idType, idMasked, docB64, custom
                )
                showAddDialog = false
                editingMember = null
            }
        )
    }

    inspectMember?.let { member ->
        val memberEnrollments = enrollments.filter { it.memberId == member.id }
        val memberPayments = payments.filter { it.memberId == member.id }
        AlertDialog(
            onDismissRequest = { inspectMember = null },
            title = { Text("${member.fullName} (${member.membershipId})") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Phone: ${member.phone}")
                    if (member.email.isNotBlank()) Text("Email: ${member.email}")
                    if (member.houseName.isNotBlank()) Text("House: ${member.houseName}")
                    if (member.nomineeName.isNotBlank()) {
                        Text("Nominee: ${member.nomineeName} (${member.nomineeRelation}) • ${member.nomineePhone}")
                    }
                    if (member.idProofType.isNotBlank() || member.idProofNumberMasked.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("KYC: ${member.idProofType} ${member.idProofNumberMasked}")
                        }
                    }
                    if (member.documentBase64.isNotBlank()) {
                        val bmp = remember(member.documentBase64) { ReceiptAndReportExporter.decodeBase64Bitmap(member.documentBase64) }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Member KYC Document",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().height(120.dp)
                            )
                        }
                    }
                    if (member.customFields.isNotEmpty()) {
                        member.customFields.forEach { (k, v) ->
                            if (v.isNotBlank()) Text("$k: $v", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Enrolled Kuris: ${memberEnrollments.size}", fontWeight = FontWeight.Bold)
                    memberEnrollments.forEach { e ->
                        Text("• ${e.groupName} (#${e.tokenNumber}): Paid ${Formatters.rupee(e.totalPaid)}, Bal ${Formatters.rupee(e.outstandingBalance)}")
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Payment History (${memberPayments.size})", fontWeight = FontWeight.Bold)
                    if (memberPayments.isEmpty()) {
                        Text("No payments recorded yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        memberPayments.take(10).forEach { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        inspectMember = null
                                        onOpenReceipt(p)
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${p.receiptNumber} (M${p.monthNumber})", style = MaterialTheme.typography.bodySmall)
                                Text(Formatters.rupee(p.amount), style = MaterialTheme.typography.bodySmall, color = StatusPaidGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    val nextActive = if (member.activeStatus == "active") "inactive" else "active"
                    OutlinedButton(onClick = {
                        onUpdateApproval(member, member.approvalStatus, nextActive)
                        inspectMember = null
                    }) {
                        Text(if (member.activeStatus == "active") "Mark Inactive" else "Activate")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { inspectMember = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun MemberEditorDialog(
    language: AppLanguage,
    existing: Member?,
    dynamicFields: List<DynamicFormField>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, String, String, String, String, String, String, Map<String, String>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fullName by remember { mutableStateOf(existing?.fullName ?: "") }
    var fullNameMl by remember { mutableStateOf(existing?.fullNameMl ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var house by remember { mutableStateOf(existing?.houseName ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var approval by remember { mutableStateOf(existing?.approvalStatus ?: "approved") }
    var active by remember { mutableStateOf(existing?.activeStatus ?: "active") }
    var nomineeName by remember { mutableStateOf(existing?.nomineeName ?: "") }
    var nomineeRelation by remember { mutableStateOf(existing?.nomineeRelation ?: "") }
    var nomineePhone by remember { mutableStateOf(existing?.nomineePhone ?: "") }
    var idProofType by remember { mutableStateOf(existing?.idProofType?.ifBlank { "Aadhaar" } ?: "Aadhaar") }
    var idProofMasked by remember { mutableStateOf(existing?.idProofNumberMasked ?: "") }
    var documentBase64 by remember { mutableStateOf(existing?.documentBase64 ?: "") }
    var isCompressing by remember { mutableStateOf(false) }
    var validationErr by remember { mutableStateOf<String?>(null) }

    val customValues = remember(existing?.id) {
        mutableStateMapOf<String, String>().apply {
            existing?.customFields?.let { putAll(it) }
        }
    }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isCompressing = true
                val b64 = withContext(Dispatchers.IO) {
                    ReceiptAndReportExporter.compressProofUriToBase64(context, uri)
                }
                if (b64 != null) documentBase64 = b64
                isCompressing = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) AppStrings.addMember.get(language)
                else (if (language == AppLanguage.ML) "അംഗം തിരുത്തുക" else "Edit Member")
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name *") }, singleLine = true)
                OutlinedTextField(value = fullNameMl, onValueChange = { fullNameMl = it }, label = { Text("Name (Malayalam)") }, singleLine = true)
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                OutlinedTextField(value = house, onValueChange = { house = it }, label = { Text("House Name / Address") }, singleLine = true)
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Google Email (member link)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true
                )

                HorizontalDivider()
                Text("Nominee & KYC Document", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = nomineeName, onValueChange = { nomineeName = it }, label = { Text("Nominee Name") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = nomineeRelation, onValueChange = { nomineeRelation = it }, label = { Text("Relation") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = nomineePhone, onValueChange = { nomineePhone = it }, label = { Text("Nominee Ph") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Aadhaar", "Voter ID", "PAN", "DL").forEach { t ->
                        FilterChip(selected = idProofType == t, onClick = { idProofType = t }, label = { Text(t) })
                    }
                }
                OutlinedTextField(
                    value = idProofMasked,
                    onValueChange = { idProofMasked = it },
                    label = { Text("Masked ID No. (e.g. XXXX-XXXX-1234)") },
                    singleLine = true
                )
                OutlinedButton(
                    onClick = { pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !isCompressing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        when {
                            isCompressing -> "Compressing ID..."
                            documentBase64.isNotBlank() -> "KYC Photo Attached ✓ (Replace)"
                            else -> "Attach KYC Photo (Photo Picker)"
                        }
                    )
                }

                if (dynamicFields.isNotEmpty()) {
                    DynamicFormFieldsSection(
                        fields = dynamicFields,
                        values = customValues,
                        contextValues = mapOf("approval" to approval, "active" to active),
                        language = language,
                        onValueChange = { k, v -> customValues[k] = v }
                    )
                }

                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = approval == "approved", onClick = { approval = "approved" }, label = { Text("Approved") })
                    FilterChip(selected = approval == "pending", onClick = { approval = "pending" }, label = { Text("Pending") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = active == "active", onClick = { active = "active" }, label = { Text("Active") })
                    FilterChip(selected = active == "inactive", onClick = { active = "inactive" }, label = { Text("Inactive") })
                }
                validationErr?.let { Text(it, color = StatusOverdueRed, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dynErr = KuriFinancialEngine.validateDynamicFields(dynamicFields, customValues, mapOf("approval" to approval))
                    if (dynErr != null) {
                        validationErr = dynErr
                    } else {
                        onSave(
                            fullName, fullNameMl, phone, house, email, notes, approval, active,
                            nomineeName, nomineeRelation, nomineePhone, idProofType, idProofMasked, documentBase64, customValues.toMap()
                        )
                    }
                },
                enabled = !isCompressing && fullName.isNotBlank() && phone.trim().length >= 5
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

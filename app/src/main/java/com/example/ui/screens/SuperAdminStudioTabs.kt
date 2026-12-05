package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminInvite
import com.example.data.model.AppPermissions
import com.example.data.model.CustomRoleDefinition
import com.example.data.model.DynamicFormField
import com.example.data.model.TempleAppConfig
import com.example.ui.theme.NilavilakkuGold
import com.example.ui.theme.StatusOverdueRed
import com.example.ui.theme.StatusPaidGreen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioRolesAndInvitesTab(
    config: TempleAppConfig,
    invites: List<AdminInvite>,
    generatedInviteCode: String?,
    onUpdateConfig: (TempleAppConfig) -> Unit,
    onCreateInvite: (email: String, roleId: String, roleName: String, permissions: List<String>) -> Unit,
    onDismissInviteCode: () -> Unit
) {
    var showAddRole by remember { mutableStateOf(false) }
    var showCreateInvite by remember { mutableStateOf(false) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!generatedInviteCode.isNullOrBlank()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    border = BorderStroke(1.5.dp, NilavilakkuGold)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("One-Time Committee Invite Generated", fontWeight = FontWeight.Bold)
                        Text(
                            text = generatedInviteCode,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text("Share this code securely with the invited committee officer. Only a SHA-256 hash is stored on the server.", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = onDismissInviteCode) { Text("Dismiss Code") }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { showCreateInvite = true },
                    modifier = Modifier.weight(1f).testTag("studio_new_invite_btn")
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Issue Invite Code")
                }
                OutlinedButton(
                    onClick = { showAddRole = true },
                    modifier = Modifier.weight(1f).testTag("studio_add_role_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Role")
                }
            }
        }

        item {
            Text("Custom Committee Roles (${config.customRoles.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        items(config.customRoles, key = { it.roleId }) { role ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${role.roleName} (${role.roleId})", fontWeight = FontWeight.Bold)
                            if (role.roleNameMl.isNotBlank()) {
                                Text(role.roleNameMl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (role.roleId != "super_admin") {
                            IconButton(onClick = {
                                onUpdateConfig(config.copy(customRoles = config.customRoles.filterNot { it.roleId == role.roleId }))
                            }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete Role", tint = StatusOverdueRed)
                            }
                        } else {
                            Icon(Icons.Rounded.Security, contentDescription = "Protected Super Admin Role", tint = NilavilakkuGold)
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AppPermissions.all.forEach { perm ->
                            val enabled = perm in role.permissions
                            FilterChip(
                                selected = enabled,
                                onClick = {
                                    if (role.roleId == "super_admin") return@FilterChip
                                    val updatedPerms = if (enabled) role.permissions - perm else role.permissions + perm
                                    val updatedRoles = config.customRoles.map {
                                        if (it.roleId == role.roleId) it.copy(permissions = updatedPerms) else it
                                    }
                                    onUpdateConfig(config.copy(customRoles = updatedRoles))
                                },
                                label = { Text(perm.replace("_", " "), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Text("Recent Invite Codes (${invites.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(invites.take(10), key = { it.id }) { inv ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${inv.roleName} • ${inv.invitedEmail.ifBlank { "Any verified Google user" }}", fontWeight = FontWeight.SemiBold)
                        Text("${inv.permissions.size} permissions", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        text = if (inv.used) "CLAIMED" else "ACTIVE",
                        color = if (inv.used) MaterialTheme.colorScheme.onSurfaceVariant else StatusPaidGreen,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }

    if (showAddRole) {
        var roleId by remember { mutableStateOf("") }
        var roleName by remember { mutableStateOf("") }
        var roleNameMl by remember { mutableStateOf("") }
        val selectedPerms = remember { mutableStateListOf(AppPermissions.RECORD_PAYMENTS) }

        AlertDialog(
            onDismissRequest = { showAddRole = false },
            title = { Text("Create Custom Role") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = roleName, onValueChange = { roleName = it }, label = { Text("Role Name *") }, singleLine = true)
                    OutlinedTextField(value = roleNameMl, onValueChange = { roleNameMl = it }, label = { Text("Role Name (Malayalam)") }, singleLine = true)
                    OutlinedTextField(value = roleId, onValueChange = { roleId = it.lowercase().replace(" ", "_") }, label = { Text("Role Key (e.g. auditor) *") }, singleLine = true)
                    HorizontalDivider()
                    AppPermissions.all.forEach { perm ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = perm in selectedPerms,
                                onCheckedChange = { checked -> if (checked) selectedPerms.add(perm) else selectedPerms.remove(perm) }
                            )
                            Text(perm, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val def = CustomRoleDefinition(
                            roleId = roleId.trim(),
                            roleName = roleName.trim(),
                            roleNameMl = roleNameMl.trim(),
                            permissions = selectedPerms.toList()
                        )
                        onUpdateConfig(config.copy(customRoles = config.customRoles + def))
                        showAddRole = false
                    },
                    enabled = roleId.trim().length >= 2 && roleName.trim().length >= 2
                ) { Text("Add to Draft") }
            },
            dismissButton = { TextButton(onClick = { showAddRole = false }) { Text("Cancel") } }
        )
    }

    if (showCreateInvite) {
        var email by remember { mutableStateOf("") }
        var selectedRole by remember { mutableStateOf(config.customRoles.firstOrNull { it.roleId != "super_admin" } ?: config.customRoles.first()) }

        AlertDialog(
            onDismissRequest = { showCreateInvite = false },
            title = { Text("Issue Committee Setup Invite") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Restrict to Google Email (Optional)") },
                        singleLine = true
                    )
                    Text("Select Role:", style = MaterialTheme.typography.labelLarge)
                    config.customRoles.forEach { r ->
                        FilterChip(
                            selected = selectedRole.roleId == r.roleId,
                            onClick = { selectedRole = r },
                            label = { Text("${r.roleName} (${r.permissions.size} perms)") }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateInvite(email, selectedRole.roleId, selectedRole.roleName, selectedRole.permissions)
                        showCreateInvite = false
                    }
                ) { Text("Generate Code") }
            },
            dismissButton = { TextButton(onClick = { showCreateInvite = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun StudioDynamicFormsTab(
    config: TempleAppConfig,
    onUpdateConfig: (TempleAppConfig) -> Unit
) {
    var showAddField by remember { mutableStateOf(false) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Button(
                onClick = { showAddField = true },
                modifier = Modifier.fillMaxWidth().testTag("studio_add_field_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Dynamic Form Field")
            }
        }
        items(config.dynamicFields, key = { "${it.formTarget}_${it.fieldId}" }) { field ->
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${field.labelEn} (${field.fieldId})", fontWeight = FontWeight.Bold)
                        Text("Target: ${field.formTarget} • Type: ${field.fieldType} • Required: ${field.required}", style = MaterialTheme.typography.bodySmall)
                        if (field.conditionKey.isNotBlank()) {
                            Text("Condition: ${field.conditionKey} = ${field.conditionValue}", style = MaterialTheme.typography.labelSmall, color = NilavilakkuGold)
                        }
                    }
                    IconButton(onClick = {
                        onUpdateConfig(config.copy(dynamicFields = config.dynamicFields.filterNot { it.fieldId == field.fieldId && it.formTarget == field.formTarget }))
                    }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove Field", tint = StatusOverdueRed)
                    }
                }
            }
        }
    }

    if (showAddField) {
        var target by remember { mutableStateOf("member_registration") }
        var fieldId by remember { mutableStateOf("") }
        var labelEn by remember { mutableStateOf("") }
        var labelMl by remember { mutableStateOf("") }
        var fieldType by remember { mutableStateOf("text") }
        var optionsCsv by remember { mutableStateOf("") }
        var required by remember { mutableStateOf(false) }
        var minLen by remember { mutableStateOf("0") }
        var condKey by remember { mutableStateOf("") }
        var condVal by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddField = false },
            title = { Text("Add Dynamic Field") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = target == "member_registration", onClick = { target = "member_registration" }, label = { Text("Member Form") })
                        FilterChip(selected = target == "payment_entry", onClick = { target = "payment_entry" }, label = { Text("Payment Form") })
                    }
                    OutlinedTextField(value = fieldId, onValueChange = { fieldId = it.lowercase().replace(" ", "_") }, label = { Text("Field Key *") }, singleLine = true)
                    OutlinedTextField(value = labelEn, onValueChange = { labelEn = it }, label = { Text("Label (English) *") }, singleLine = true)
                    OutlinedTextField(value = labelMl, onValueChange = { labelMl = it }, label = { Text("Label (Malayalam)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("text", "number", "dropdown").forEach { t ->
                            FilterChip(selected = fieldType == t, onClick = { fieldType = t }, label = { Text(t) })
                        }
                    }
                    if (fieldType == "dropdown") {
                        OutlinedTextField(value = optionsCsv, onValueChange = { optionsCsv = it }, label = { Text("Options (comma separated)") })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Required Field")
                        Switch(checked = required, onCheckedChange = { required = it })
                    }
                    OutlinedTextField(
                        value = minLen,
                        onValueChange = { minLen = it },
                        label = { Text("Min Length") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(value = condKey, onValueChange = { condKey = it }, label = { Text("Condition Key (e.g. paymentMode)") }, singleLine = true)
                    OutlinedTextField(value = condVal, onValueChange = { condVal = it }, label = { Text("Condition Value (e.g. UPI)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val f = DynamicFormField(
                            fieldId = fieldId.trim(),
                            formTarget = target,
                            labelEn = labelEn.trim(),
                            labelMl = labelMl.trim(),
                            fieldType = fieldType,
                            optionsCsv = optionsCsv.trim(),
                            required = required,
                            minLength = minLen.toLongOrNull() ?: 0L,
                            conditionKey = condKey.trim(),
                            conditionValue = condVal.trim()
                        )
                        onUpdateConfig(config.copy(dynamicFields = config.dynamicFields + f))
                        showAddField = false
                    },
                    enabled = fieldId.trim().length >= 2 && labelEn.trim().length >= 2
                ) { Text("Add Field") }
            },
            dismissButton = { TextButton(onClick = { showAddField = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun StudioTemplatesAndLabelsTab(
    config: TempleAppConfig,
    onUpdateConfig: (TempleAppConfig) -> Unit
) {
    var overrideKey by remember { mutableStateOf("record_payment") }
    var overrideEn by remember { mutableStateOf(config.labelOverridesEn["record_payment"] ?: "") }
    var overrideMl by remember { mutableStateOf(config.labelOverridesMl["record_payment"] ?: "") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Receipt & Branding Templates", fontWeight = FontWeight.Bold)
                    Text(
                        text = "Historical receipts retain their issued footer snapshot for legal/audit integrity; edits apply to newly issued receipts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = config.templeNameEn,
                        onValueChange = { onUpdateConfig(config.copy(templeNameEn = it)) },
                        label = { Text("Temple Title (English)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = config.templeNameMl,
                        onValueChange = { onUpdateConfig(config.copy(templeNameMl = it)) },
                        label = { Text("Temple Title (Malayalam)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = config.receiptHeaderEn,
                        onValueChange = { onUpdateConfig(config.copy(receiptHeaderEn = it)) },
                        label = { Text("Receipt Header (English)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = config.receiptFooterEn,
                        onValueChange = { onUpdateConfig(config.copy(receiptFooterEn = it)) },
                        label = { Text("Receipt Footer (English)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = config.receiptFooterMl,
                        onValueChange = { onUpdateConfig(config.copy(receiptFooterMl = it)) },
                        label = { Text("Receipt Footer (Malayalam)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Embed QR Verification on Receipts")
                        Switch(checked = config.showQrOnReceipt, onCheckedChange = { onUpdateConfig(config.copy(showQrOnReceipt = it)) })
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
                    Text("Notification Templates & Bilingual Label Overrides", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = config.reminderTemplateEn,
                        onValueChange = { onUpdateConfig(config.copy(reminderTemplateEn = it)) },
                        label = { Text("Payment Reminder Template (EN)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = config.drawTemplateEn,
                        onValueChange = { onUpdateConfig(config.copy(drawTemplateEn = it)) },
                        label = { Text("Draw Winner Template (EN)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider()
                    OutlinedTextField(value = overrideKey, onValueChange = { overrideKey = it }, label = { Text("Label Key (e.g. record_payment)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = overrideEn, onValueChange = { overrideEn = it }, label = { Text("Override English Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = overrideMl, onValueChange = { overrideMl = it }, label = { Text("Override Malayalam Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            val newEn = config.labelOverridesEn.toMutableMap().apply { put(overrideKey.trim(), overrideEn.trim()) }
                            val newMl = config.labelOverridesMl.toMutableMap().apply { put(overrideKey.trim(), overrideMl.trim()) }
                            onUpdateConfig(config.copy(labelOverridesEn = newEn, labelOverridesMl = newMl))
                        },
                        enabled = overrideKey.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Apply Label Override to Draft") }
                }
            }
        }
    }
}

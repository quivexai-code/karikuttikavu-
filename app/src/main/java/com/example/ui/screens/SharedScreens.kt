package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.DesignServices
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdminUser
import com.example.data.model.NotificationItem
import com.example.data.model.PaymentTransaction
import com.example.data.model.TempleAppConfig
import com.example.data.model.UserProfile
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ThemePreference
import com.example.data.preferences.UserPrefsState
import com.example.domain.KuriFinancialEngine
import com.example.localization.AppStrings
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.NilavilakkuGold
import com.example.ui.theme.StatusOverdueRed
import com.example.ui.theme.StatusPaidGreen
import com.example.util.Formatters
import com.example.util.QrCodeHelper
import com.example.util.ReceiptAndReportExporter

@Composable
fun ReceiptModalDialog(
    payment: PaymentTransaction,
    language: AppLanguage,
    config: TempleAppConfig = TempleAppConfig(),
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val qrPayload = remember(payment) {
        payment.qrPayload.ifBlank {
            KuriFinancialEngine.buildReceiptQrPayload(
                payment.receiptNumber,
                payment.groupId,
                payment.tokenNumber,
                payment.amount,
                payment.membershipId,
                payment.verificationStatus
            )
        }
    }
    val qrVerified = remember(qrPayload) { KuriFinancialEngine.parseReceiptQrPayload(qrPayload) != null }
    val qrBitmap = remember(qrPayload, config.showQrOnReceipt) {
        if (config.showQrOnReceipt) QrCodeHelper.generateQrBitmap(qrPayload, 240) else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.temple_emblem),
                    contentDescription = "Karinkuttikkavu Temple",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(40.dp).clip(CircleShape).border(1.dp, NilavilakkuGold, CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (language == AppLanguage.ML) config.receiptHeaderMl else config.receiptHeaderEn,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Receipt / രസീത്: ${payment.receiptNumber}", style = MaterialTheme.typography.labelMedium, color = NilavilakkuGold)
                }
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HorizontalDivider()
                ReceiptLine("Member / അംഗം", "${payment.memberName} (${payment.membershipId})")
                ReceiptLine("Kuri / കുറി", "${payment.groupName} • Token #${payment.tokenNumber}")
                ReceiptLine("Installment / മാസം", "Month ${payment.monthNumber}")
                ReceiptLine("Mode / രീതി", "${payment.paymentMode} ${if (payment.paymentRef.isNotBlank()) "(${payment.paymentRef})" else ""}")
                if (payment.penaltyAmount > 0L) {
                    ReceiptLine("Late Fee / പിഴ", Formatters.rupee(payment.penaltyAmount))
                }
                ReceiptLine("Date / തീയതി", Formatters.dateTime(payment.paidAt))
                ReceiptLine("Collected By", payment.recordedByName)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Status", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    StatusBadge(status = payment.verificationStatus, language = language)
                }
                HorizontalDivider()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Amount / തുക", fontWeight = FontWeight.Bold)
                    Text(Formatters.rupee(payment.amount), style = MaterialTheme.typography.titleLarge, color = StatusPaidGreen, fontWeight = FontWeight.Bold)
                }

                if (qrBitmap != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Receipt Verification QR Code",
                            modifier = Modifier.size(136.dp)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = if (qrVerified) StatusPaidGreen else StatusOverdueRed,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (qrVerified) "QR Checksum Authentic • $qrPayload" else "QR Unverified",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (qrVerified) StatusPaidGreen else StatusOverdueRed
                            )
                        }
                    }
                }

                val footerSnapshot = payment.receiptFooterSnapshot.ifBlank {
                    if (language == AppLanguage.ML) config.receiptFooterMl else config.receiptFooterEn
                }
                if (footerSnapshot.isNotBlank()) {
                    Text(
                        text = footerSnapshot,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = {
                            val pdf = ReceiptAndReportExporter.generateReceiptPdf(context, payment, language, config)
                            ReceiptAndReportExporter.shareFile(context, pdf, "application/pdf", "Save or Share Receipt PDF")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PDF")
                    }
                    FilledTonalButton(
                        onClick = { ReceiptAndReportExporter.printReceiptPdf(context, payment, language, config) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(AppStrings.printReceipt.get(language))
                    }
                }
                Button(
                    onClick = { ReceiptAndReportExporter.shareReceiptText(context, payment) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(AppStrings.shareWhatsApp.get(language))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun ReceiptLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(8.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    language: AppLanguage,
    isAdmin: Boolean,
    notifications: List<NotificationItem>,
    onBack: () -> Unit,
    onPostAnnouncement: (String, String, String, String, String) -> Unit
) {
    val context = LocalContext.current
    BackHandler { onBack() }
    var showCompose by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (language == AppLanguage.ML) "അറിയിപ്പുകൾ" else "Temple & Kuri Announcements") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isAdmin) {
                item {
                    Button(
                        onClick = { showCompose = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (language == AppLanguage.ML) "പുതിയ അറിയിപ്പ് അയയ്ക്കുക" else "Broadcast Temple / Draw Announcement")
                    }
                }
            }
            if (notifications.isEmpty()) {
                item { EmptyLedgerState("No Announcements", "Temple notices, draw dates, and reminders will appear here.") }
            } else {
                items(notifications, key = { it.id }) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(if (language == AppLanguage.ML && item.titleMl.isNotBlank()) item.titleMl else item.title, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(if (language == AppLanguage.ML && item.messageMl.isNotBlank()) item.messageMl else item.message, style = MaterialTheme.typography.bodySmall)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("${item.category} • ${Formatters.dateTime(item.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    if (showCompose) {
        var title by remember { mutableStateOf("") }
        var titleMl by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        var messageMl by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("TEMPLE_ANNOUNCEMENT") }

        AlertDialog(
            onDismissRequest = { showCompose = false },
            title = { Text("New Announcement") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("TEMPLE_ANNOUNCEMENT", "DUE_ALERT", "DRAW_RESULT").forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.take(10)) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title (English) *") }, singleLine = true)
                    OutlinedTextField(value = titleMl, onValueChange = { titleMl = it }, label = { Text("Title (Malayalam)") }, singleLine = true)
                    OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Message (English) *") })
                    OutlinedTextField(value = messageMl, onValueChange = { messageMl = it }, label = { Text("Message (Malayalam)") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPostAnnouncement(title, titleMl, message, messageMl, category)
                        ReceiptAndReportExporter.showLocalAlertNotification(context, title, message)
                        showCompose = false
                    },
                    enabled = title.isNotBlank() && message.isNotBlank()
                ) { Text("Send") }
            },
            dismissButton = { TextButton(onClick = { showCompose = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ProfileAndSettingsScreen(
    language: AppLanguage,
    prefs: UserPrefsState,
    profile: UserProfile?,
    isAdmin: Boolean,
    previewMemberMode: Boolean,
    canOpenStudio: Boolean = false,
    admins: List<AdminUser>,
    onTogglePreviewMemberMode: () -> Unit,
    onOpenStudio: () -> Unit = {},
    onSetLanguage: (AppLanguage) -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onSetLargeText: (Boolean) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetBiometric: (Boolean) -> Unit = {},
    onUpdateProfile: (String, String, String, String) -> Unit,
    onGrantAdmin: (String, String, String) -> Unit,
    onSignOut: () -> Unit
) {
    var fullName by remember(profile) { mutableStateOf(profile?.fullName ?: "") }
    var fullNameMl by remember(profile) { mutableStateOf(profile?.fullNameMl ?: "") }
    var phone by remember(profile) { mutableStateOf(profile?.phone ?: "") }
    var house by remember(profile) { mutableStateOf(profile?.houseName ?: "") }
    var showAddAdmin by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetNotifications(granted)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(AppStrings.navSettings.get(language), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        if (isAdmin) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    border = BorderStroke(1.dp, NilavilakkuGold)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Committee Admin Controls",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text("UID: ${profile?.uid ?: "-"}", style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onTogglePreviewMemberMode,
                                modifier = Modifier.weight(1f).testTag("toggle_member_preview_btn")
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (previewMemberMode) AppStrings.returnAdminView.get(language)
                                    else AppStrings.previewMemberView.get(language),
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(onClick = { showAddAdmin = true }) {
                                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Admins (${admins.size})")
                            }
                        }
                        if (canOpenStudio && !previewMemberMode) {
                            FilledTonalButton(
                                onClick = onOpenStudio,
                                modifier = Modifier.fillMaxWidth().testTag("open_super_studio_btn")
                            ) {
                                Icon(Icons.Rounded.DesignServices, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (language == AppLanguage.ML) "സൂപ്പർ അഡ്മിൻ നോ-കോഡ് സ്റ്റുഡിയോ തുറക്കുക" else "Open No-Code Super Admin Studio")
                            }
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (language == AppLanguage.ML) "പ്രൊഫൈൽ വിവരങ്ങൾ" else "Profile Details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text("${profile?.email ?: ""} • Role: ${profile?.role?.uppercase() ?: "MEMBER"}", style = MaterialTheme.typography.bodySmall)
                    if (profile != null && profile.uid.isNotBlank()) {
                        Text(
                            text = "UID: ${profile.uid}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = fullNameMl, onValueChange = { fullNameMl = it }, label = { Text("Name (Malayalam)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = house, onValueChange = { house = it }, label = { Text("House Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { onUpdateProfile(fullName, fullNameMl, phone, house) },
                        enabled = fullName.isNotBlank() && (phone.isBlank() || phone.trim().length >= 5),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Profile")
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(AppStrings.languageLabel.get(language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = prefs.language == AppLanguage.EN, onClick = { onSetLanguage(AppLanguage.EN) }, label = { Text("English") })
                        FilterChip(selected = prefs.language == AppLanguage.ML, onClick = { onSetLanguage(AppLanguage.ML) }, label = { Text("മലയാളം") })
                    }

                    Text(AppStrings.themeLabel.get(language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = prefs.theme == ThemePreference.SYSTEM, onClick = { onSetTheme(ThemePreference.SYSTEM) }, label = { Text("System") })
                        FilterChip(selected = prefs.theme == ThemePreference.LIGHT, onClick = { onSetTheme(ThemePreference.LIGHT) }, label = { Text("Light") })
                        FilterChip(selected = prefs.theme == ThemePreference.DARK, onClick = { onSetTheme(ThemePreference.DARK) }, label = { Text("Dark") })
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(AppStrings.largeTextLabel.get(language), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = prefs.largeText, onCheckedChange = onSetLargeText)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(AppStrings.biometricUnlockLabel.get(language), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = prefs.biometricEnabled, onCheckedChange = onSetBiometric, modifier = Modifier.testTag("biometric_switch"))
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(AppStrings.notificationsLabel.get(language), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = prefs.notificationsEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onSetNotifications(enable)
                                }
                            }
                        )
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = NilavilakkuGold)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(AppStrings.templeInfoTitle.get(language), fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = if (language == AppLanguage.ML)
                            "തട്ടാൻപടി ശ്രീ കരിക്കുട്ടിക്കാവ് ക്ഷേത്രം, എടപ്പാൾ ചിട്ടിക്കുറി കമ്മിറ്റി. എല്ലാ മാസവും നിശ്ചിത തീയതിയിൽ ക്ഷേത്ര സന്നിധിയിൽ സുതാര്യമായ നറുക്കെടുപ്പ് നടക്കുന്നതാണ്."
                        else
                            "Thattanpadi Sree Karinkuttikkavu Temple, Edappal Kuri Committee. Monthly transparent Narukkeduppu draws and devotee passbooks managed under temple committee oversight.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(AppStrings.helpSupportTitle.get(language), fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "For token assignments, payment corrections, or committee support, contact the Thattanpadi Sree Karinkuttikkavu Temple Office Counter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settings_signout_button"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusOverdueRed)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(AppStrings.signOut.get(language))
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showAddAdmin) {
        var uidInput by remember { mutableStateOf("") }
        var emailInput by remember { mutableStateOf("") }
        var nameInput by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddAdmin = false },
            title = { Text("Committee Admins (${admins.size})") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    admins.forEach { a ->
                        Text("• ${a.displayName} [${a.roleName}] (${a.email})", style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                    Text("Direct Grant by UID (or use Super Admin Studio for single-use Invite Codes)", style = MaterialTheme.typography.labelSmall)
                    OutlinedTextField(value = uidInput, onValueChange = { uidInput = it }, label = { Text("User UID *") }, singleLine = true)
                    OutlinedTextField(value = emailInput, onValueChange = { emailInput = it }, label = { Text("Email *") }, singleLine = true)
                    OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text("Display Name") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onGrantAdmin(uidInput, emailInput, nameInput)
                        showAddAdmin = false
                    },
                    enabled = uidInput.isNotBlank() && emailInput.isNotBlank()
                ) { Text("Grant Admin") }
            },
            dismissButton = { TextButton(onClick = { showAddAdmin = false }) { Text("Close") } }
        )
    }
}

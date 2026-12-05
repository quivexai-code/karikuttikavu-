package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.firebase.UiState
import com.example.data.local.OfflineSyncManager
import com.example.data.model.AppModules
import com.example.data.model.AppPermissions
import com.example.data.model.Member
import com.example.data.model.PaymentTransaction
import com.example.data.model.TempleAppConfig
import com.example.data.model.UserProfile
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ThemePreference
import com.example.data.preferences.UserPrefsState
import com.example.data.repository.KuriFinanceRepository
import com.example.data.repository.KuriRepository
import com.example.domain.KuriFinancialEngine
import com.example.localization.AppStrings
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.LoadingLedgerCard
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AdminFinanceAndReportsScreen
import com.example.ui.screens.AdminKurisAndDrawScreen
import com.example.ui.screens.AdminMembersScreen
import com.example.ui.screens.CalendarAndEventsScreen
import com.example.ui.screens.MemberDashboardTab
import com.example.ui.screens.MemberDrawsAndAlertsTab
import com.example.ui.screens.MemberInstallmentsAndReceiptsTab
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileAndSettingsScreen
import com.example.ui.screens.ReceiptModalDialog
import com.example.ui.screens.SuperAdminStudioScreen
import com.example.ui.theme.NilavilakkuGold
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.MemberViewModel
import com.example.util.ReceiptAndReportExporter
import com.google.firebase.firestore.FirebaseFirestore

private data class NavTabItem(val key: String, val label: String, val icon: ImageVector)

@Composable
fun MainAppShell(
    currentUserId: String,
    isAdminUser: Boolean,
    isBootstrappedAdmin: Boolean,
    profile: UserProfile?,
    linkedMember: Member?,
    prefs: UserPrefsState,
    onThemePresetChanged: (String) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onSetLargeText: (Boolean) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onUpdateProfile: (String, String, String, String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val language = prefs.language
    var previewMemberMode by remember { mutableStateOf(false) }
    val showAdminPortal = isAdminUser && !previewMemberMode
    var selectedTab by remember(showAdminPortal) { mutableIntStateOf(0) }
    var financeInitialSubTab by remember { mutableIntStateOf(0) }
    var kuriInitialDrawTab by remember { mutableStateOf(false) }
    var showAnnouncementsScreen by remember { mutableStateOf(false) }
    var showCalendarScreen by remember { mutableStateOf(false) }
    var showStudioScreen by remember { mutableStateOf(false) }
    var inspectedReceipt by remember { mutableStateOf<PaymentTransaction?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    if (selectedTab != 0 && !showAnnouncementsScreen && !showCalendarScreen && !showStudioScreen) {
        BackHandler { selectedTab = 0 }
    }

    val adminVm: AdminViewModel? = if (isAdminUser) {
        viewModel(
            key = "admin_$currentUserId",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    val finRepo = KuriFinanceRepository(db)
                    AdminViewModel(KuriRepository(db), finRepo, OfflineSyncManager(app, finRepo), currentUserId)
                }
            }
        )
    } else null

    val memberVm: MemberViewModel = viewModel(
        key = "member_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                MemberViewModel(KuriRepository(db), KuriFinanceRepository(db), currentUserId)
            }
        }
    )

    val liveMemberConfig by memberVm.liveConfigState.collectAsStateWithLifecycle()
    val adminLiveConfig by adminVm?.liveConfigState?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(TempleAppConfig()) }
    val draftConfig by adminVm?.draftConfig?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf<TempleAppConfig?>(null) }
    val isPreviewingDraft by adminVm?.isPreviewingDraft?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) }

    val activeConfig = when {
        showAdminPortal && isPreviewingDraft && draftConfig != null -> draftConfig!!
        showAdminPortal -> adminLiveConfig
        else -> liveMemberConfig
    }

    LaunchedEffect(activeConfig.themePreset) {
        onThemePresetChanged(activeConfig.themePreset)
    }

    val adminFeedback by adminVm?.feedbackMessage?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf<String?>(null) }
    val adminLatestReceipt by adminVm?.latestReceipt?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf<PaymentTransaction?>(null) }
    val memberFeedback by memberVm.feedbackMessage.collectAsStateWithLifecycle()

    LaunchedEffect(adminFeedback) {
        adminFeedback?.let {
            snackbarHostState.showSnackbar(it)
            adminVm?.clearFeedback()
        }
    }
    LaunchedEffect(memberFeedback) {
        memberFeedback?.let {
            snackbarHostState.showSnackbar(it)
            memberVm.clearFeedback()
        }
    }
    LaunchedEffect(adminLatestReceipt) {
        adminLatestReceipt?.let {
            inspectedReceipt = it
            adminVm?.dismissReceipt()
        }
    }

    val currentAdmin by adminVm?.currentAdminState?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) }
    val isSuperAdmin = isBootstrappedAdmin || currentAdmin?.superAdmin == true
    val permissions = currentAdmin?.permissions ?: emptyList()

    val canOpenStudio = KuriFinancialEngine.hasPermission(isBootstrappedAdmin, isSuperAdmin, permissions, AppPermissions.MANAGE_NO_CODE_STUDIO)

    val adminTabMap = mapOf(
        "dashboard" to NavTabItem("dashboard", AppStrings.navDashboard.get(language), Icons.Rounded.Dashboard),
        "members" to NavTabItem("members", AppStrings.navMembers.get(language), Icons.Rounded.Group),
        "kuris" to NavTabItem("kuris", AppStrings.navKuris.get(language), Icons.Rounded.Casino),
        "finance" to NavTabItem("finance", AppStrings.navFinance.get(language), Icons.Rounded.AccountBalanceWallet),
        "settings" to NavTabItem("settings", AppStrings.navSettings.get(language), Icons.Rounded.Settings)
    )
    val memberTabMap = mapOf(
        "passbook" to NavTabItem("passbook", AppStrings.navMyKuri.get(language), Icons.Rounded.Savings),
        "receipts" to NavTabItem("receipts", AppStrings.navReceipts.get(language), Icons.AutoMirrored.Rounded.ReceiptLong),
        "draws" to NavTabItem("draws", AppStrings.navDraws.get(language), Icons.Rounded.EmojiEvents),
        "settings" to NavTabItem("settings", AppStrings.navSettings.get(language), Icons.Rounded.Settings)
    )

    val tabs = if (showAdminPortal) {
        activeConfig.adminTabOrder.mapNotNull { key ->
            val item = adminTabMap[key] ?: return@mapNotNull null
            if (key == "kuris" && AppModules.KURI_GROUPS !in activeConfig.enabledModules) null else item
        }.ifEmpty { adminTabMap.values.toList() }
    } else {
        activeConfig.memberTabOrder.mapNotNull { memberTabMap[it] }.ifEmpty { memberTabMap.values.toList() }
    }

    if (selectedTab >= tabs.size) selectedTab = 0

    if (showAnnouncementsScreen && adminVm != null) {
        val notifState by adminVm.notificationsState.collectAsStateWithLifecycle()
        val notifs = (notifState as? UiState.Success)?.data ?: emptyList()
        NotificationsScreen(
            language = language,
            isAdmin = true,
            notifications = notifs,
            onBack = { showAnnouncementsScreen = false },
            onPostAnnouncement = { t, tMl, msg, msgMl, cat ->
                adminVm.postAnnouncement("ALL", t, tMl, msg, msgMl, cat)
            }
        )
        return
    }

    if (showCalendarScreen && adminVm != null) {
        val groupsState by adminVm.groupsState.collectAsStateWithLifecycle()
        val drawsState by adminVm.drawsState.collectAsStateWithLifecycle()
        val notifState by adminVm.notificationsState.collectAsStateWithLifecycle()
        CalendarAndEventsScreen(
            language = language,
            groups = (groupsState as? UiState.Success)?.data ?: emptyList(),
            draws = (drawsState as? UiState.Success)?.data ?: emptyList(),
            notifications = (notifState as? UiState.Success)?.data ?: emptyList(),
            onBack = { showCalendarScreen = false }
        )
        return
    }

    if (showStudioScreen && adminVm != null) {
        val versions by adminVm.configVersionsState.collectAsStateWithLifecycle()
        val invites by adminVm.adminInvitesState.collectAsStateWithLifecycle()
        val generatedCode by adminVm.generatedInviteCode.collectAsStateWithLifecycle()
        val integrityIssues by adminVm.integrityIssues.collectAsStateWithLifecycle()
        val offlineMutations by adminVm.offlineMutationsState.collectAsStateWithLifecycle()
        val isOnline by adminVm.isOnlineState.collectAsStateWithLifecycle()
        val isBusy by adminVm.isBusy.collectAsStateWithLifecycle()
        val membersState by adminVm.membersState.collectAsStateWithLifecycle()
        val groupsState by adminVm.groupsState.collectAsStateWithLifecycle()
        val enrollmentsState by adminVm.enrollmentsState.collectAsStateWithLifecycle()
        val paymentsState by adminVm.paymentsState.collectAsStateWithLifecycle()
        val drawsState by adminVm.drawsState.collectAsStateWithLifecycle()
        val cashbookState by adminVm.cashbookState.collectAsStateWithLifecycle()

        SuperAdminStudioScreen(
            language = language,
            liveConfig = adminLiveConfig,
            draftConfig = draftConfig,
            isPreviewingDraft = isPreviewingDraft,
            versions = versions,
            invites = invites,
            generatedInviteCode = generatedCode,
            integrityIssues = integrityIssues,
            offlineMutations = offlineMutations,
            isOnline = isOnline,
            isBusy = isBusy,
            onBack = { showStudioScreen = false },
            onStartDraft = adminVm::startDraftFromLive,
            onUpdateDraft = adminVm::updateDraftConfig,
            onDiscardDraft = adminVm::discardDraft,
            onTogglePreview = adminVm::toggleDraftPreview,
            onPublishDraft = adminVm::publishDraft,
            onRollback = adminVm::rollbackConfig,
            onCreateInvite = adminVm::createAdminInvite,
            onDismissInviteCode = adminVm::dismissInviteCode,
            onRunIntegrityAudit = adminVm::runLedgerIntegrityAudit,
            onSyncOfflineQueue = adminVm::syncOfflineQueue,
            onExportJsonBackup = {
                val file = ReceiptAndReportExporter.generateFullBackupJson(
                    context = context,
                    members = (membersState as? UiState.Success)?.data ?: emptyList(),
                    groups = (groupsState as? UiState.Success)?.data ?: emptyList(),
                    enrollments = (enrollmentsState as? UiState.Success)?.data ?: emptyList(),
                    payments = (paymentsState as? UiState.Success)?.data ?: emptyList(),
                    draws = (drawsState as? UiState.Success)?.data ?: emptyList(),
                    cashbook = (cashbookState as? UiState.Success)?.data ?: emptyList()
                )
                ReceiptAndReportExporter.shareFile(context, file, "application/json", "Export Temple JSON Backup")
            }
        )
        return
    }

    val isOnline by adminVm?.isOnlineState?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(true) }
    val offlineMutations by adminVm?.offlineMutationsState?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(emptyList()) }
    val pendingOfflineCount = offlineMutations.count { it.status == "PENDING" || it.status == "CONFLICT" || it.status == "FAILED" }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!isWide) {
                    NavigationBar {
                        tabs.forEachIndexed { index, item ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = {
                                    if (item.key != "kuris") kuriInitialDrawTab = false
                                    if (item.key != "finance") financeInitialSubTab = 0
                                    selectedTab = index
                                },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showAdminPortal && isPreviewingDraft) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NilavilakkuGold.copy(alpha = 0.25f))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Previewing Unpublished Studio Draft", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        TextButton(onClick = { adminVm?.toggleDraftPreview(false) }) { Text("Exit Preview") }
                    }
                }
                if (showAdminPortal && (!isOnline || pendingOfflineCount > 0)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CloudOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (!isOnline) "Offline Mode • $pendingOfflineCount queued"
                                else "$pendingOfflineCount Room offline item(s) pending sync",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        if (isOnline && pendingOfflineCount > 0) {
                            TextButton(onClick = { adminVm?.syncOfflineQueue() }) { Text("Sync Now") }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxSize()) {
                    if (isWide) {
                        NavigationRail {
                            tabs.forEachIndexed { index, item ->
                                NavigationRailItem(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        if (showAdminPortal && adminVm != null) {
                            val membersState by adminVm.membersState.collectAsStateWithLifecycle()
                            val groupsState by adminVm.groupsState.collectAsStateWithLifecycle()
                            val enrollmentsState by adminVm.enrollmentsState.collectAsStateWithLifecycle()
                            val installmentsState by adminVm.installmentsState.collectAsStateWithLifecycle()
                            val paymentsState by adminVm.paymentsState.collectAsStateWithLifecycle()
                            val drawsState by adminVm.drawsState.collectAsStateWithLifecycle()
                            val cashbookState by adminVm.cashbookState.collectAsStateWithLifecycle()
                            val auditState by adminVm.auditLogsState.collectAsStateWithLifecycle()
                            val adminsState by adminVm.adminsState.collectAsStateWithLifecycle()
                            val approvalRequestsState by adminVm.approvalRequestsState.collectAsStateWithLifecycle()

                            val firstError = listOf(membersState, groupsState, paymentsState)
                                .filterIsInstance<UiState.Error>()
                                .firstOrNull()?.message

                            val members = (membersState as? UiState.Success)?.data ?: emptyList()
                            val groups = (groupsState as? UiState.Success)?.data ?: emptyList()
                            val enrollments = (enrollmentsState as? UiState.Success)?.data ?: emptyList()
                            val installments = (installmentsState as? UiState.Success)?.data ?: emptyList()
                            val payments = (paymentsState as? UiState.Success)?.data ?: emptyList()
                            val draws = (drawsState as? UiState.Success)?.data ?: emptyList()
                            val cashbook = (cashbookState as? UiState.Success)?.data ?: emptyList()
                            val auditLogs = (auditState as? UiState.Success)?.data ?: emptyList()
                            val admins = (adminsState as? UiState.Success)?.data ?: emptyList()
                            val approvalRequests = (approvalRequestsState as? UiState.Success)?.data ?: emptyList()

                            val currentTabKey = tabs.getOrNull(selectedTab)?.key ?: "dashboard"

                            when {
                                firstError != null -> Box(Modifier.padding(16.dp)) { ErrorBannerCard(firstError) }
                                membersState is UiState.Loading && groupsState is UiState.Loading -> Box(Modifier.padding(16.dp)) { LoadingLedgerCard() }
                                else -> when (currentTabKey) {
                                    "dashboard" -> AdminDashboardScreen(
                                        language = language,
                                        config = activeConfig,
                                        onToggleLanguage = {
                                            onSetLanguage(if (language == AppLanguage.EN) AppLanguage.ML else AppLanguage.EN)
                                        },
                                        members = members,
                                        groups = groups,
                                        installments = installments,
                                        payments = payments,
                                        onQuickCollect = {
                                            financeInitialSubTab = 0
                                            selectedTab = tabs.indexOfFirst { it.key == "finance" }.coerceAtLeast(0)
                                        },
                                        onQuickAddMember = {
                                            selectedTab = tabs.indexOfFirst { it.key == "members" }.coerceAtLeast(0)
                                        },
                                        onQuickDraw = {
                                            kuriInitialDrawTab = true
                                            selectedTab = tabs.indexOfFirst { it.key == "kuris" }.coerceAtLeast(0)
                                        },
                                        onOpenAnnouncements = { showAnnouncementsScreen = true },
                                        onOpenCalendar = { showCalendarScreen = true },
                                        onSelectReceipt = { inspectedReceipt = it }
                                    )
                                    "members" -> AdminMembersScreen(
                                        language = language,
                                        members = members,
                                        enrollments = enrollments,
                                        payments = payments,
                                        dynamicFields = activeConfig.dynamicFields.filter { it.formTarget == "member_registration" },
                                        canImportCsv = AppModules.CSV_IMPORT in activeConfig.enabledModules,
                                        onSaveMember = adminVm::saveMember,
                                        onImportMembersCsv = adminVm::importMembersCsv,
                                        onUpdateApproval = adminVm::setMemberApproval,
                                        onOpenReceipt = { inspectedReceipt = it }
                                    )
                                    "kuris" -> AdminKurisAndDrawScreen(
                                        language = language,
                                        groups = groups,
                                        members = members,
                                        enrollments = enrollments,
                                        installments = installments,
                                        draws = draws,
                                        defaultGraceDays = activeConfig.defaultGraceDays,
                                        defaultLateFeeAmount = activeConfig.defaultLateFeeAmount,
                                        canConductDraw = KuriFinancialEngine.hasPermission(isBootstrappedAdmin, isSuperAdmin, permissions, AppPermissions.CONDUCT_DRAW),
                                        canDisbursePayout = KuriFinancialEngine.hasPermission(isBootstrappedAdmin, isSuperAdmin, permissions, AppPermissions.DISBURSE_PAYOUT),
                                        initialShowDrawTab = kuriInitialDrawTab,
                                        onSaveKuriGroup = adminVm::saveKuriGroup,
                                        onEnrollMember = adminVm::enrollMember,
                                        onRecordDrawWinner = adminVm::recordDrawWinner,
                                        onDisbursePayout = adminVm::disburseDrawPayout
                                    )
                                    "finance" -> AdminFinanceAndReportsScreen(
                                        language = language,
                                        config = activeConfig,
                                        isOnline = isOnline,
                                        isBootstrappedAdmin = isBootstrappedAdmin,
                                        isSuperAdmin = isSuperAdmin,
                                        permissions = permissions,
                                        groups = groups,
                                        members = members,
                                        enrollments = enrollments,
                                        installments = installments,
                                        payments = payments,
                                        draws = draws,
                                        cashbook = cashbook,
                                        auditLogs = auditLogs,
                                        approvalRequests = approvalRequests,
                                        offlineMutations = offlineMutations,
                                        initialSubTab = financeInitialSubTab,
                                        onRecordPayment = { grp, enr, m, amt, mode, ref, notes, pen, custom ->
                                            adminVm.recordPayment(grp, enr, installments, m, amt, mode, ref, notes, pen, custom)
                                        },
                                        onVerifyProof = { tx, ok, grp, enr ->
                                            adminVm.verifyProof(tx, ok, grp, enr, installments)
                                        },
                                        onReconcilePayment = adminVm::reconcilePayment,
                                        onAddCashbookEntry = adminVm::addCashbookEntry,
                                        onImportCashbookCsv = adminVm::importCashbookCsv,
                                        onResolveApproval = adminVm::resolveApproval,
                                        onSyncOfflineQueue = adminVm::syncOfflineQueue,
                                        onConflictKeepServer = adminVm::resolveConflictKeepServer,
                                        onConflictForceLocal = adminVm::resolveConflictForceLocal,
                                        onOpenReceipt = { inspectedReceipt = it }
                                    )
                                    else -> ProfileAndSettingsScreen(
                                        language = language,
                                        prefs = prefs,
                                        profile = profile,
                                        isAdmin = true,
                                        previewMemberMode = previewMemberMode,
                                        canOpenStudio = canOpenStudio,
                                        admins = admins,
                                        onTogglePreviewMemberMode = { previewMemberMode = !previewMemberMode },
                                        onOpenStudio = { showStudioScreen = true },
                                        onSetLanguage = onSetLanguage,
                                        onSetTheme = onSetTheme,
                                        onSetLargeText = onSetLargeText,
                                        onSetNotifications = onSetNotifications,
                                        onSetBiometric = onSetBiometric,
                                        onUpdateProfile = onUpdateProfile,
                                        onGrantAdmin = adminVm::grantAdminAccess,
                                        onSignOut = onSignOut
                                    )
                                }
                            }
                        } else {
                            val groupsState by memberVm.myGroupsState.collectAsStateWithLifecycle()
                            val enrollmentsState by memberVm.myEnrollmentsState.collectAsStateWithLifecycle()
                            val installmentsState by memberVm.myInstallmentsState.collectAsStateWithLifecycle()
                            val paymentsState by memberVm.myPaymentsState.collectAsStateWithLifecycle()
                            val drawsState by memberVm.myDrawsState.collectAsStateWithLifecycle()
                            val notifsState by memberVm.myNotificationsState.collectAsStateWithLifecycle()

                            val groups = (groupsState as? UiState.Success)?.data ?: emptyList()
                            val enrollments = (enrollmentsState as? UiState.Success)?.data ?: emptyList()
                            val installments = (installmentsState as? UiState.Success)?.data ?: emptyList()
                            val payments = (paymentsState as? UiState.Success)?.data ?: emptyList()
                            val draws = (drawsState as? UiState.Success)?.data ?: emptyList()
                            val notifications = (notifsState as? UiState.Success)?.data ?: emptyList()

                            val currentTabKey = tabs.getOrNull(selectedTab)?.key ?: "passbook"
                            when (currentTabKey) {
                                "passbook" -> MemberDashboardTab(
                                    language = language,
                                    onToggleLanguage = {
                                        onSetLanguage(if (language == AppLanguage.EN) AppLanguage.ML else AppLanguage.EN)
                                    },
                                    memberName = linkedMember?.fullName ?: profile?.fullName ?: "Member",
                                    membershipId = linkedMember?.membershipId ?: profile?.membershipId ?: "KKT",
                                    groups = groups,
                                    enrollments = enrollments,
                                    installments = installments,
                                    onSubmitProof = memberVm::submitPaymentProof
                                )
                                "receipts" -> MemberInstallmentsAndReceiptsTab(
                                    language = language,
                                    installments = installments,
                                    payments = payments,
                                    onOpenReceipt = { inspectedReceipt = it }
                                )
                                "draws" -> MemberDrawsAndAlertsTab(
                                    language = language,
                                    draws = draws,
                                    notifications = notifications
                                )
                                else -> ProfileAndSettingsScreen(
                                    language = language,
                                    prefs = prefs,
                                    profile = profile,
                                    isAdmin = isAdminUser,
                                    previewMemberMode = previewMemberMode,
                                    canOpenStudio = false,
                                    admins = emptyList(),
                                    onTogglePreviewMemberMode = { previewMemberMode = !previewMemberMode },
                                    onSetLanguage = onSetLanguage,
                                    onSetTheme = onSetTheme,
                                    onSetLargeText = onSetLargeText,
                                    onSetNotifications = onSetNotifications,
                                    onSetBiometric = onSetBiometric,
                                    onUpdateProfile = onUpdateProfile,
                                    onGrantAdmin = { _, _, _ -> },
                                    onSignOut = onSignOut
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedReceipt?.let { tx ->
        ReceiptModalDialog(
            payment = tx,
            language = language,
            config = activeConfig,
            onDismiss = { inspectedReceipt = null }
        )
    }
}

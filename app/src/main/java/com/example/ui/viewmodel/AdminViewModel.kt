package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.UiState
import com.example.data.firebase.asUiState
import com.example.data.local.OfflineSyncManager
import com.example.data.local.SyncMutationEntity
import com.example.data.model.AdminInvite
import com.example.data.model.AdminUser
import com.example.data.model.ApprovalRequest
import com.example.data.model.AuditLog
import com.example.data.model.CashbookEntry
import com.example.data.model.ConfigVersionSnapshot
import com.example.data.model.InstallmentSchedule
import com.example.data.model.KuriDraw
import com.example.data.model.KuriEnrollment
import com.example.data.model.KuriGroup
import com.example.data.model.Member
import com.example.data.model.NotificationItem
import com.example.data.model.PaymentTransaction
import com.example.data.model.TempleAppConfig
import com.example.data.repository.KuriFinanceRepository
import com.example.data.repository.KuriRepository
import com.example.domain.KuriFinancialEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

class AdminViewModel(
    private val kuriRepo: KuriRepository,
    private val financeRepo: KuriFinanceRepository,
    private val offlineSyncManager: OfflineSyncManager,
    private val currentUserId: String
) : ViewModel() {

    val currentAdminState: StateFlow<AdminUser?> =
        kuriRepo.observeCurrentAdmin(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val liveConfigState: StateFlow<TempleAppConfig> =
        kuriRepo.observeLiveAppConfig()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), TempleAppConfig())

    val configVersionsState: StateFlow<List<ConfigVersionSnapshot>> =
        kuriRepo.observeConfigVersions()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminInvitesState: StateFlow<List<AdminInvite>> =
        kuriRepo.observeAdminInvites()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val approvalRequestsState: StateFlow<UiState<List<ApprovalRequest>>> =
        financeRepo.observeApprovalRequests()
            .asUiState("AdminVM", "Failed to load approval queue")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val offlineMutationsState: StateFlow<List<SyncMutationEntity>> =
        offlineSyncManager.mutationsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val isOnlineState: StateFlow<Boolean> =
        offlineSyncManager.onlineStateFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val membersState: StateFlow<UiState<List<Member>>> =
        kuriRepo.observeAllMembers()
            .asUiState("AdminVM", "Failed to load members")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val groupsState: StateFlow<UiState<List<KuriGroup>>> =
        kuriRepo.observeAllKuriGroups()
            .asUiState("AdminVM", "Failed to load Kuri groups")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val enrollmentsState: StateFlow<UiState<List<KuriEnrollment>>> =
        kuriRepo.observeAllEnrollments()
            .asUiState("AdminVM", "Failed to load enrollments")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val installmentsState: StateFlow<UiState<List<InstallmentSchedule>>> =
        kuriRepo.observeAllInstallments()
            .asUiState("AdminVM", "Failed to load installments")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val paymentsState: StateFlow<UiState<List<PaymentTransaction>>> =
        financeRepo.observeAllPayments()
            .asUiState("AdminVM", "Failed to load payments")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val drawsState: StateFlow<UiState<List<KuriDraw>>> =
        financeRepo.observeAllDraws()
            .asUiState("AdminVM", "Failed to load Kuri draws")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val cashbookState: StateFlow<UiState<List<CashbookEntry>>> =
        financeRepo.observeCashbook()
            .asUiState("AdminVM", "Failed to load cashbook")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<NotificationItem>>> =
        financeRepo.observeAllNotifications()
            .asUiState("AdminVM", "Failed to load notifications")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> =
        financeRepo.observeAuditLogs()
            .asUiState("AdminVM", "Failed to load audit logs")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val adminsState: StateFlow<UiState<List<AdminUser>>> =
        kuriRepo.observeAdmins()
            .asUiState("AdminVM", "Failed to load committee admins")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _draftConfig = MutableStateFlow<TempleAppConfig?>(null)
    val draftConfig: StateFlow<TempleAppConfig?> = _draftConfig.asStateFlow()

    private val _isPreviewingDraft = MutableStateFlow(false)
    val isPreviewingDraft: StateFlow<Boolean> = _isPreviewingDraft.asStateFlow()

    private val _generatedInviteCode = MutableStateFlow<String?>(null)
    val generatedInviteCode: StateFlow<String?> = _generatedInviteCode.asStateFlow()

    private val _integrityIssues = MutableStateFlow<List<String>?>(null)
    val integrityIssues: StateFlow<List<String>?> = _integrityIssues.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _latestReceipt = MutableStateFlow<PaymentTransaction?>(null)
    val latestReceipt: StateFlow<PaymentTransaction?> = _latestReceipt.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun clearFeedback() { _feedbackMessage.value = null }
    fun dismissReceipt() { _latestReceipt.value = null }
    fun showReceipt(payment: PaymentTransaction) { _latestReceipt.value = payment }
    fun dismissInviteCode() { _generatedInviteCode.value = null }

    fun updateDraftConfig(updated: TempleAppConfig) {
        _draftConfig.value = updated
    }

    fun startDraftFromLive() {
        if (_draftConfig.value == null) {
            _draftConfig.value = liveConfigState.value
        }
    }

    fun discardDraft() {
        _draftConfig.value = null
        _isPreviewingDraft.value = false
        _feedbackMessage.value = "Draft changes discarded"
    }

    fun toggleDraftPreview(enable: Boolean) {
        if (enable && _draftConfig.value == null) {
            _draftConfig.value = liveConfigState.value
        }
        _isPreviewingDraft.value = enable
    }

    fun publishDraft(changeNote: String) {
        val draft = _draftConfig.value ?: liveConfigState.value
        viewModelScope.launch {
            _isBusy.value = true
            kuriRepo.publishAppConfig(draft, changeNote)
                .onSuccess { ver ->
                    _draftConfig.value = null
                    _isPreviewingDraft.value = false
                    _feedbackMessage.value = "Published Temple Configuration v$ver"
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Publish failed" }
            _isBusy.value = false
        }
    }

    fun rollbackConfig(snapshot: ConfigVersionSnapshot) {
        viewModelScope.launch {
            _isBusy.value = true
            kuriRepo.rollbackToVersion(snapshot)
                .onSuccess { ver ->
                    _draftConfig.value = null
                    _isPreviewingDraft.value = false
                    _feedbackMessage.value = "Rolled back to v${snapshot.version} (Published as v$ver)"
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Rollback failed" }
            _isBusy.value = false
        }
    }

    fun createAdminInvite(invitedEmail: String, roleId: String, roleName: String, permissions: List<String>) {
        viewModelScope.launch {
            _isBusy.value = true
            kuriRepo.createAdminInvite(invitedEmail, roleId, roleName, permissions)
                .onSuccess { code ->
                    _generatedInviteCode.value = code
                    _feedbackMessage.value = "Single-use invite generated"
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Invite creation failed" }
            _isBusy.value = false
        }
    }

    fun saveMember(
        existingId: String?,
        fullName: String,
        fullNameMl: String,
        phone: String,
        houseName: String,
        email: String,
        notes: String,
        approvalStatus: String,
        activeStatus: String,
        nomineeName: String = "",
        nomineeRelation: String = "",
        nomineePhone: String = "",
        idProofType: String = "",
        idProofNumberMasked: String = "",
        documentBase64: String = "",
        customFields: Map<String, String> = emptyMap()
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            kuriRepo.saveMemberByAdmin(
                existingId, fullName, fullNameMl, phone, houseName, email, notes, approvalStatus, activeStatus,
                nomineeName, nomineeRelation, nomineePhone, idProofType, idProofNumberMasked, documentBase64, customFields
            )
                .onSuccess { _feedbackMessage.value = "Member saved successfully" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to save member" }
            _isBusy.value = false
        }
    }

    fun importMembersCsv(csvText: String) {
        val drafts = KuriFinancialEngine.parseMembersCsv(csvText)
        viewModelScope.launch {
            _isBusy.value = true
            kuriRepo.importMembersFromCsv(drafts)
                .onSuccess { count -> _feedbackMessage.value = "Imported $count members from CSV" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Member CSV import failed" }
            _isBusy.value = false
        }
    }

    fun importCashbookCsv(csvText: String) {
        val drafts = KuriFinancialEngine.parseCashbookCsv(csvText)
        viewModelScope.launch {
            _isBusy.value = true
            financeRepo.importCashbookFromCsv(drafts)
                .onSuccess { count -> _feedbackMessage.value = "Imported $count cashbook entries from CSV" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Cashbook CSV import failed" }
            _isBusy.value = false
        }
    }

    fun setMemberApproval(member: Member, approvalStatus: String, activeStatus: String) {
        viewModelScope.launch {
            kuriRepo.updateMemberApprovalAndStatus(member, approvalStatus, activeStatus)
                .onSuccess { _feedbackMessage.value = "${member.fullName} updated ($approvalStatus)" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to update member" }
        }
    }

    fun saveKuriGroup(
        existing: KuriGroup?,
        name: String,
        nameMl: String,
        kuriAmount: Long,
        installmentAmount: Long,
        durationMonths: Long,
        collectionDay: Long,
        graceDays: Long = 5L,
        lateFeeAmount: Long = 50L,
        maxAdvanceMonths: Long = 6L,
        rulesText: String,
        rulesTextMl: String,
        status: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            kuriRepo.createOrUpdateKuriGroup(
                existing, name, nameMl, kuriAmount, installmentAmount, durationMonths,
                collectionDay, graceDays, lateFeeAmount, maxAdvanceMonths, rulesText, rulesTextMl, status
            )
                .onSuccess { _feedbackMessage.value = "Kuri group saved" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to save Kuri group" }
            _isBusy.value = false
        }
    }

    fun enrollMember(group: KuriGroup, member: Member, tokenNumber: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            kuriRepo.enrollMemberInKuri(group, member, tokenNumber)
                .onSuccess { _feedbackMessage.value = "Assigned Token #$tokenNumber to ${member.fullName}" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Enrollment failed" }
            _isBusy.value = false
        }
    }

    fun recordPayment(
        group: KuriGroup,
        enrollment: KuriEnrollment,
        installments: List<InstallmentSchedule>,
        startMonth: Long,
        amount: Long,
        paymentMode: String,
        paymentRef: String,
        notes: String,
        penaltyAmount: Long = 0L,
        customFields: Map<String, String> = emptyMap()
    ) {
        val cfg = liveConfigState.value
        viewModelScope.launch {
            _isBusy.value = true
            if (!offlineSyncManager.isOnline()) {
                offlineSyncManager.enqueueOfflinePayment(
                    group, enrollment, startMonth, amount, penaltyAmount, paymentMode, paymentRef, notes
                )
                _feedbackMessage.value = "Saved offline to Room queue — will sync when online"
                _isBusy.value = false
                return@launch
            }
            if (KuriFinancialEngine.requiresMakerChecker(amount, cfg.makerCheckerThreshold, false)) {
                val payload = JSONObject().apply {
                    put("groupId", group.id)
                    put("enrollmentId", enrollment.id)
                    put("startMonth", startMonth)
                    put("amount", amount)
                    put("penaltyAmount", penaltyAmount)
                    put("paymentMode", paymentMode)
                    put("paymentRef", paymentRef)
                    put("notes", notes)
                }.toString()
                financeRepo.createApprovalRequest(
                    requestType = "HIGH_VALUE_PAYMENT",
                    targetId = enrollment.id,
                    summary = "High-value collection ₹$amount from ${enrollment.memberName} (#${enrollment.tokenNumber})",
                    amount = amount,
                    payloadJson = payload
                )
                    .onSuccess { _feedbackMessage.value = "Queued for Maker-Checker verification (>= ₹${cfg.makerCheckerThreshold})" }
                    .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Queue failed" }
                _isBusy.value = false
                return@launch
            }

            financeRepo.recordAdminPayment(
                group = group,
                enrollment = enrollment,
                installments = installments,
                startMonth = startMonth,
                amount = amount,
                paymentMode = paymentMode,
                paymentRef = paymentRef,
                notes = notes,
                penaltyAmount = penaltyAmount,
                idempotencyKey = UUID.randomUUID().toString(),
                customFields = customFields,
                config = cfg
            )
                .onSuccess { tx ->
                    _latestReceipt.value = tx
                    _feedbackMessage.value = "Receipt ${tx.receiptNumber} generated"
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Payment failed" }
            _isBusy.value = false
        }
    }

    fun verifyProof(
        payment: PaymentTransaction,
        approve: Boolean,
        group: KuriGroup?,
        enrollment: KuriEnrollment?,
        installments: List<InstallmentSchedule>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            financeRepo.verifyOrRejectPaymentProof(payment, approve, group, enrollment, installments)
                .onSuccess { _feedbackMessage.value = if (approve) "Payment verified & receipt issued" else "Payment proof rejected" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Verification failed" }
            _isBusy.value = false
        }
    }

    fun reconcilePayment(payment: PaymentTransaction, correctedAmount: Long, reason: String) {
        val cfg = liveConfigState.value
        viewModelScope.launch {
            _isBusy.value = true
            if (KuriFinancialEngine.requiresMakerChecker(correctedAmount, cfg.makerCheckerThreshold, cfg.requireMakerCheckerForReconcile)) {
                val payload = JSONObject().put("correctedAmount", correctedAmount).put("reason", reason).toString()
                financeRepo.createApprovalRequest(
                    requestType = "RECONCILE",
                    targetId = payment.id,
                    summary = "Reconcile ${payment.receiptNumber}: ₹${payment.amount} -> ₹$correctedAmount ($reason)",
                    amount = correctedAmount,
                    payloadJson = payload
                )
                    .onSuccess { _feedbackMessage.value = "Reconciliation submitted for Checker approval" }
                    .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Request failed" }
            } else {
                financeRepo.reconcilePayment(payment, correctedAmount, reason)
                    .onSuccess { _feedbackMessage.value = "Payment reconciled & logged in audit trail" }
                    .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Reconciliation failed" }
            }
            _isBusy.value = false
        }
    }

    fun recordDrawWinner(
        group: KuriGroup,
        monthNumber: Long,
        winner: KuriEnrollment,
        prizeAmount: Long,
        scheduledDate: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            financeRepo.recordKuriDrawWinner(group, monthNumber, winner, prizeAmount, scheduledDate)
                .onSuccess { _feedbackMessage.value = "Draw recorded: Token #${winner.tokenNumber} (${winner.memberName})" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Draw commit failed" }
            _isBusy.value = false
        }
    }

    fun disburseDrawPayout(draw: KuriDraw, payoutMode: String, payoutRef: String) {
        val cfg = liveConfigState.value
        viewModelScope.launch {
            _isBusy.value = true
            if (KuriFinancialEngine.requiresMakerChecker(draw.prizeAmount, cfg.makerCheckerThreshold, cfg.requireMakerCheckerForPayout)) {
                val payload = JSONObject().put("payoutMode", payoutMode).put("payoutRef", payoutRef).toString()
                financeRepo.createApprovalRequest(
                    requestType = "PAYOUT",
                    targetId = draw.id,
                    summary = "Disburse ₹${draw.prizeAmount} (${draw.groupName} M${draw.monthNumber}) to ${draw.winnerName}",
                    amount = draw.prizeAmount,
                    payloadJson = payload
                )
                    .onSuccess { _feedbackMessage.value = "Prize payout submitted for Checker verification" }
                    .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Request failed" }
            } else {
                financeRepo.markDrawPayoutDisbursed(draw, payoutMode, payoutRef)
                    .onSuccess { _feedbackMessage.value = "Prize payout marked disbursed" }
                    .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Payout update failed" }
            }
            _isBusy.value = false
        }
    }

    fun resolveApproval(req: ApprovalRequest, approve: Boolean, notes: String) {
        val draws = (drawsState.value as? UiState.Success)?.data ?: emptyList()
        val payments = (paymentsState.value as? UiState.Success)?.data ?: emptyList()
        val groups = (groupsState.value as? UiState.Success)?.data ?: emptyList()
        val enrollments = (enrollmentsState.value as? UiState.Success)?.data ?: emptyList()
        val installments = (installmentsState.value as? UiState.Success)?.data ?: emptyList()
        val admins = (adminsState.value as? UiState.Success)?.data ?: emptyList()

        if (admins.size > 1 && req.makerUid == currentUserId && approve) {
            _feedbackMessage.value = "Dual control active: a different committee officer must approve this maker request."
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            financeRepo.resolveApprovalRequest(
                req, approve, notes, draws, payments, groups, enrollments, installments, liveConfigState.value
            )
                .onSuccess { _feedbackMessage.value = if (approve) "Approved & executed" else "Request rejected" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Resolution failed" }
            _isBusy.value = false
        }
    }

    fun addCashbookEntry(
        entryType: String,
        category: String,
        categoryMl: String,
        amount: Long,
        paymentMode: String,
        description: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            if (!offlineSyncManager.isOnline()) {
                offlineSyncManager.enqueueOfflineCashbook(entryType, category, categoryMl, amount, paymentMode, description)
                _feedbackMessage.value = "Cashbook entry queued offline in Room"
                _isBusy.value = false
                return@launch
            }
            financeRepo.addCashbookEntry(entryType, category, categoryMl, amount, paymentMode, description)
                .onSuccess { _feedbackMessage.value = "Cashbook entry recorded" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Cashbook update failed" }
            _isBusy.value = false
        }
    }

    fun syncOfflineQueue() {
        val groups = (groupsState.value as? UiState.Success)?.data ?: emptyList()
        val enrollments = (enrollmentsState.value as? UiState.Success)?.data ?: emptyList()
        val installments = (installmentsState.value as? UiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            val (ok, err) = offlineSyncManager.syncPendingMutations(groups, enrollments, installments, liveConfigState.value)
            _feedbackMessage.value = "Offline sync complete: $ok synced, $err conflict/failed"
            _isBusy.value = false
        }
    }

    fun resolveConflictKeepServer(mut: SyncMutationEntity) {
        viewModelScope.launch {
            offlineSyncManager.resolveConflictKeepServer(mut)
            _feedbackMessage.value = "Kept server state and discarded conflicting local draft"
        }
    }

    fun resolveConflictForceLocal(mut: SyncMutationEntity) {
        val groups = (groupsState.value as? UiState.Success)?.data ?: emptyList()
        val enrollments = (enrollmentsState.value as? UiState.Success)?.data ?: emptyList()
        val installments = (installmentsState.value as? UiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            val ok = offlineSyncManager.resolveConflictForceLocal(mut, groups, enrollments, installments, liveConfigState.value)
            _feedbackMessage.value = if (ok) "Applied local mutation onto server ledger" else "Could not force-apply mutation"
            _isBusy.value = false
        }
    }

    fun runLedgerIntegrityAudit() {
        val enrollments = (enrollmentsState.value as? UiState.Success)?.data ?: emptyList()
        val payments = (paymentsState.value as? UiState.Success)?.data ?: emptyList()
        val issues = KuriFinancialEngine.verifyLedgerIntegrity(enrollments, payments)
        _integrityIssues.value = issues
        _feedbackMessage.value = if (issues.isEmpty()) "Integrity Audit Passed: 100% passbook/receipt match"
        else "Found ${issues.size} ledger mismatch(es)"
    }

    fun postAnnouncement(
        targetUid: String,
        title: String,
        titleMl: String,
        message: String,
        messageMl: String,
        category: String,
        groupId: String? = null
    ) {
        viewModelScope.launch {
            financeRepo.postNotification(targetUid, title, titleMl, message, messageMl, category, groupId)
                .onSuccess { _feedbackMessage.value = "Announcement sent" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to send announcement" }
        }
    }

    fun grantAdminAccess(targetUid: String, email: String, displayName: String) {
        viewModelScope.launch {
            kuriRepo.addAdminByUid(targetUid, email, displayName)
                .onSuccess { _feedbackMessage.value = "Committee Admin added" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to add admin" }
        }
    }
}

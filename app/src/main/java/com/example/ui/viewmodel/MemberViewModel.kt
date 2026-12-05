package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.UiState
import com.example.data.firebase.asUiState
import com.example.data.model.InstallmentSchedule
import com.example.data.model.KuriDraw
import com.example.data.model.KuriEnrollment
import com.example.data.model.KuriGroup
import com.example.data.model.NotificationItem
import com.example.data.model.PaymentTransaction
import com.example.data.model.TempleAppConfig
import com.example.data.repository.KuriFinanceRepository
import com.example.data.repository.KuriRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MemberViewModel(
    private val kuriRepo: KuriRepository,
    private val financeRepo: KuriFinanceRepository,
    private val currentUserId: String
) : ViewModel() {

    val liveConfigState: StateFlow<TempleAppConfig> =
        kuriRepo.observeLiveAppConfig()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), TempleAppConfig())

    val myGroupsState: StateFlow<UiState<List<KuriGroup>>> =
        kuriRepo.observeMemberKuriGroups(currentUserId)
            .asUiState("MemberVM", "Failed to load Kuri groups")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myEnrollmentsState: StateFlow<UiState<List<KuriEnrollment>>> =
        kuriRepo.observeMemberEnrollments(currentUserId)
            .asUiState("MemberVM", "Failed to load passbooks")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myInstallmentsState: StateFlow<UiState<List<InstallmentSchedule>>> =
        kuriRepo.observeMemberInstallments(currentUserId)
            .asUiState("MemberVM", "Failed to load installments")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myPaymentsState: StateFlow<UiState<List<PaymentTransaction>>> =
        financeRepo.observeMemberPayments(currentUserId)
            .asUiState("MemberVM", "Failed to load payment receipts")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myDrawsState: StateFlow<UiState<List<KuriDraw>>> =
        financeRepo.observeMemberDraws(currentUserId)
            .asUiState("MemberVM", "Failed to load draw results")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myNotificationsState: StateFlow<UiState<List<NotificationItem>>> =
        financeRepo.observeMemberNotifications(currentUserId)
            .asUiState("MemberVM", "Failed to load notifications")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    fun clearFeedback() { _feedbackMessage.value = null }

    fun submitPaymentProof(
        enrollment: KuriEnrollment,
        monthNumber: Long,
        amount: Long,
        paymentMode: String,
        paymentRef: String,
        proofBase64: String?,
        notes: String
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            financeRepo.submitMemberPaymentProof(enrollment, monthNumber, amount, paymentMode, paymentRef, proofBase64, notes)
                .onSuccess { _feedbackMessage.value = "Payment proof submitted for Admin verification" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Submission failed" }
            _isSubmitting.value = false
        }
    }
}

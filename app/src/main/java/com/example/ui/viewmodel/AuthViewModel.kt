package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.UiState
import com.example.data.firebase.asUiState
import com.example.data.model.Member
import com.example.data.model.TempleAppConfig
import com.example.data.model.UserProfile
import com.example.data.repository.KuriRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AuthSessionViewModel(
    private val repository: KuriRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _bootstrapError = MutableStateFlow<String?>(null)
    val bootstrapError: StateFlow<String?> = _bootstrapError.asStateFlow()

    private val _isBootstrapping = MutableStateFlow(true)
    val isBootstrapping: StateFlow<Boolean> = _isBootstrapping.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .asUiState("AuthSessionVM", "Failed to observe user profile")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val linkedMemberState: StateFlow<UiState<Member?>> =
        repository.observeMemberRecordForUser(currentUserId)
            .asUiState("AuthSessionVM", "Failed to observe member record")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val liveConfigState: StateFlow<TempleAppConfig> =
        repository.observeLiveAppConfig()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), TempleAppConfig())

    init {
        initializeSession()
    }

    fun initializeSession() {
        val user = Firebase.auth.currentUser ?: return
        viewModelScope.launch {
            _isBootstrapping.value = true
            _bootstrapError.value = null
            val res = repository.ensureAdminAndFetchProfile(
                uid = user.uid,
                email = user.email ?: "",
                displayName = user.displayName ?: "",
                isEmailVerified = user.isEmailVerified
            )
            res.onFailure { _bootstrapError.value = it.localizedMessage ?: "Failed to initialize session" }
            _isBootstrapping.value = false
        }
    }

    fun claimInviteCode(inviteCode: String, displayName: String) {
        viewModelScope.launch {
            _isBootstrapping.value = true
            _actionMessage.value = null
            repository.claimAdminInvite(inviteCode, displayName)
                .onSuccess {
                    _actionMessage.value = "Committee role activated! Loading dashboard..."
                    initializeSession()
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Invite claim failed"
                    _isBootstrapping.value = false
                }
        }
    }

    fun registerMember(
        fullName: String,
        fullNameMl: String,
        phone: String,
        houseName: String,
        preferredLanguage: String,
        nomineeName: String = "",
        nomineeRelation: String = "",
        nomineePhone: String = "",
        customFields: Map<String, String> = emptyMap()
    ) {
        viewModelScope.launch {
            _isBootstrapping.value = true
            val res = repository.registerMemberProfile(
                fullName = fullName,
                fullNameMl = fullNameMl,
                phone = phone,
                houseName = houseName,
                preferredLanguage = preferredLanguage,
                nomineeName = nomineeName,
                nomineeRelation = nomineeRelation,
                nomineePhone = nomineePhone,
                customFields = customFields
            )
            res.onFailure { _actionMessage.value = it.localizedMessage ?: "Registration failed" }
            res.onSuccess { _actionMessage.value = "Registration submitted for Committee approval" }
            _isBootstrapping.value = false
        }
    }

    fun updateProfile(
        fullName: String,
        fullNameMl: String,
        phone: String,
        houseName: String,
        preferredLanguage: String,
        linkedMemberId: String?
    ) {
        viewModelScope.launch {
            val res = repository.updateOwnProfile(fullName, fullNameMl, phone, houseName, preferredLanguage, linkedMemberId)
            res.onSuccess { _actionMessage.value = "Profile updated" }
            res.onFailure { _actionMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }
}

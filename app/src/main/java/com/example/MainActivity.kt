package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.UiState
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.signOutUser
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ThemePreference
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.UserPrefsState
import com.example.data.repository.KuriRepository
import com.example.security.BiometricAuthHelper
import com.example.ui.MainAppShell
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.LoadingLedgerCard
import com.example.ui.screens.MemberRegistrationScreen
import com.example.ui.screens.PendingApprovalScreen
import com.example.ui.screens.SignInScreen
import com.example.ui.screens.TempleSplashScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.NilavilakkuGold
import com.example.ui.theme.TempleKuriTheme
import com.example.ui.viewmodel.AuthSessionViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val prefsRepo = remember(context) { UserPreferencesRepository(context.applicationContext) }
            val prefs by prefsRepo.prefsFlow.collectAsStateWithLifecycle(initialValue = UserPrefsState())
            var activeThemePreset by remember { mutableStateOf("KERALA_ROYAL") }

            val darkTheme = when (prefs.theme) {
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
            }

            TempleKuriTheme(
                darkTheme = darkTheme,
                largeText = prefs.largeText,
                themePreset = activeThemePreset
            ) {
                var showSplash by remember { mutableStateOf(true) }
                if (showSplash) {
                    TempleSplashScreen(onSplashComplete = { showSplash = false })
                } else {
                    AppRootContent(
                        activity = this@MainActivity,
                        prefs = prefs,
                        onThemePresetChanged = { activeThemePreset = it },
                        onSetLanguage = { lang -> scope.launch { prefsRepo.setLanguage(lang) } },
                        onSetTheme = { theme -> scope.launch { prefsRepo.setTheme(theme) } },
                        onSetLargeText = { large -> scope.launch { prefsRepo.setLargeText(large) } },
                        onSetNotifications = { enabled -> scope.launch { prefsRepo.setNotificationsEnabled(enabled) } },
                        onSetBiometric = { enabled -> scope.launch { prefsRepo.setBiometricEnabled(enabled) } },
                        onMarkWelcomeSeen = { scope.launch { prefsRepo.setSeenWelcome(true) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppRootContent(
    activity: FragmentActivity,
    prefs: UserPrefsState,
    onThemePresetChanged: (String) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onSetLargeText: (Boolean) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onMarkWelcomeSeen: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = Firebase.auth
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var autoSignInAttempted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!autoSignInAttempted && auth.currentUser == null) {
            autoSignInAttempted = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        if (!prefs.seenWelcome) {
            WelcomeScreen(
                language = prefs.language,
                onSelectLanguage = onSetLanguage,
                onContinue = onMarkWelcomeSeen
            )
        } else {
            SignInScreen(
                language = prefs.language,
                onToggleLanguage = {
                    onSetLanguage(if (prefs.language == AppLanguage.EN) AppLanguage.ML else AppLanguage.EN)
                },
                onAuthSuccess = {}
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedSessionRouter(
                activity = activity,
                user = user,
                prefs = prefs,
                onThemePresetChanged = onThemePresetChanged,
                onSetLanguage = onSetLanguage,
                onSetTheme = onSetTheme,
                onSetLargeText = onSetLargeText,
                onSetNotifications = onSetNotifications,
                onSetBiometric = onSetBiometric,
                onSignOut = {
                    signOutUser(credentialManager = credentialManager, scope = scope)
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedSessionRouter(
    activity: FragmentActivity,
    user: FirebaseUser,
    prefs: UserPrefsState,
    onThemePresetChanged: (String) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onSetLargeText: (Boolean) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val sessionVm: AuthSessionViewModel = viewModel(
        key = "auth_${user.uid}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AuthSessionViewModel(KuriRepository(db), user.uid)
            }
        }
    )

    val isBootstrapping by sessionVm.isBootstrapping.collectAsStateWithLifecycle()
    val bootstrapError by sessionVm.bootstrapError.collectAsStateWithLifecycle()
    val actionMessage by sessionVm.actionMessage.collectAsStateWithLifecycle()
    val profileState by sessionVm.userProfileState.collectAsStateWithLifecycle()
    val memberState by sessionVm.linkedMemberState.collectAsStateWithLifecycle()
    val liveConfig by sessionVm.liveConfigState.collectAsStateWithLifecycle()

    LaunchedEffect(liveConfig.themePreset) {
        onThemePresetChanged(liveConfig.themePreset)
    }

    var biometricUnlocked by remember(user.uid) { mutableStateOf(!prefs.biometricEnabled) }
    var biometricError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(prefs.biometricEnabled) {
        if (!prefs.biometricEnabled) {
            biometricUnlocked = true
        }
    }

    if (prefs.biometricEnabled && !biometricUnlocked) {
        BiometricLockScreen(
            language = prefs.language,
            errorMessage = biometricError,
            onUnlock = {
                BiometricAuthHelper.authenticate(
                    activity = activity,
                    title = if (prefs.language == AppLanguage.ML) "ക്ഷേത്ര കുറി അൺലോക്ക്" else "Unlock Temple Kuri Ledger",
                    subtitle = user.email ?: "Verify fingerprint or device lock",
                    onSuccess = {
                        biometricError = null
                        biometricUnlocked = true
                    },
                    onFailure = { msg -> biometricError = msg }
                )
            },
            onDisableAndSignOut = {
                onSetBiometric(false)
                onSignOut()
            }
        )
        return
    }

    if (isBootstrapping || profileState is UiState.Loading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            LoadingLedgerCard(
                message = if (prefs.language == AppLanguage.ML) "ക്ഷേത്ര കുറി വിവരങ്ങൾ ലഭ്യമാക്കുന്നു..." else "Loading Karinkuttikkavu Temple Ledger..."
            )
        }
        return
    }

    if (bootstrapError != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            ErrorBannerCard(message = bootstrapError!!)
        }
        return
    }

    val profile = (profileState as? UiState.Success)?.data
    val linkedMember = (memberState as? UiState.Success)?.data
    val isBootstrappedAdmin = user.isEmailVerified && user.email.equals(KuriRepository.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    val isAdmin = isBootstrappedAdmin || profile?.role == "admin"

    if (profile == null && !isAdmin) {
        MemberRegistrationScreen(
            language = prefs.language,
            defaultName = user.displayName ?: "",
            defaultEmail = user.email ?: "",
            dynamicFields = liveConfig.dynamicFields.filter { it.formTarget == "member_registration" },
            isBusy = isBootstrapping,
            errorMessage = actionMessage,
            onRegister = { name, nameMl, phone, house, lang, nomName, nomRel, nomPhone, customMap ->
                onSetLanguage(if (lang == "ml") AppLanguage.ML else AppLanguage.EN)
                sessionVm.registerMember(name, nameMl, phone, house, lang, nomName, nomRel, nomPhone, customMap)
            },
            onClaimInvite = { code ->
                sessionVm.claimInviteCode(code, user.displayName ?: "Committee Officer")
            },
            onSignOut = onSignOut
        )
        return
    }

    val effectiveApproval = when {
        isAdmin -> "approved"
        linkedMember?.approvalStatus == "approved" -> "approved"
        else -> profile?.approvalStatus ?: "pending"
    }

    if (!isAdmin && effectiveApproval != "approved") {
        PendingApprovalScreen(
            language = prefs.language,
            fullName = profile?.fullName ?: user.displayName ?: "Devotee",
            membershipId = linkedMember?.membershipId ?: profile?.membershipId ?: "Pending",
            approvalStatus = effectiveApproval,
            actionMessage = actionMessage,
            onRefresh = { sessionVm.initializeSession() },
            onClaimInvite = { code ->
                sessionVm.claimInviteCode(code, profile?.fullName ?: user.displayName ?: "Committee Officer")
            },
            onSignOut = onSignOut
        )
        return
    }

    MainAppShell(
        currentUserId = user.uid,
        isAdminUser = isAdmin,
        isBootstrappedAdmin = isBootstrappedAdmin,
        profile = profile,
        linkedMember = linkedMember,
        prefs = prefs,
        onThemePresetChanged = onThemePresetChanged,
        onSetLanguage = onSetLanguage,
        onSetTheme = onSetTheme,
        onSetLargeText = onSetLargeText,
        onSetNotifications = onSetNotifications,
        onSetBiometric = onSetBiometric,
        onUpdateProfile = { name, nameMl, phone, house ->
            sessionVm.updateProfile(name, nameMl, phone, house, prefs.language.code, linkedMember?.id)
        },
        onSignOut = onSignOut
    )
}

@Composable
private fun BiometricLockScreen(
    language: AppLanguage,
    errorMessage: String?,
    onUnlock: () -> Unit,
    onDisableAndSignOut: () -> Unit
) {
    LaunchedEffect(Unit) {
        onUnlock()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.widthIn(max = 420.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, NilavilakkuGold)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = NilavilakkuGold, modifier = Modifier.size(64.dp))
                Text(
                    text = if (language == AppLanguage.ML) "ബയോമെട്രിക് ലോക്ക്" else "Biometric Security Lock",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (language == AppLanguage.ML)
                        "കുറി ലെഡ്ജർ തുറക്കുന്നതിന് നിങ്ങളുടെ ഫിംഗർപ്രിന്റ് / പിൻ ഉപയോഗിക്കുക."
                    else
                        "Authenticate with fingerprint or device PIN to access Thattanpadi Sree Karinkuttikkavu Temple ledger.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (!errorMessage.isNullOrBlank()) {
                    ErrorBannerCard(message = errorMessage)
                }
                Button(
                    onClick = onUnlock,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("biometric_unlock_button")
                ) {
                    Text(if (language == AppLanguage.ML) "അൺലോക്ക് ചെയ്യുക" else "Unlock App")
                }
                OutlinedButton(onClick = onDisableAndSignOut, modifier = Modifier.fillMaxWidth()) {
                    Text(if (language == AppLanguage.ML) "സൈൻ ഔട്ട്" else "Sign Out")
                }
            }
        }
    }
}

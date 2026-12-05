package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.GoogleSignInButton
import com.example.data.model.DynamicFormField
import com.example.data.preferences.AppLanguage
import com.example.domain.KuriFinancialEngine
import com.example.localization.AppStrings
import com.example.ui.components.DynamicFormFieldsSection
import com.example.ui.components.ErrorBannerCard
import com.example.ui.theme.NilavilakkuGold
import com.example.ui.theme.NilavilakkuGoldBright
import com.example.ui.theme.TempleBlue
import com.example.ui.theme.TempleBlueDark
import kotlinx.coroutines.delay

@Composable
fun TempleSplashScreen(onSplashComplete: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.85f,
        animationSpec = tween(durationMillis = 550),
        label = "splash_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 550),
        label = "splash_alpha"
    )

    LaunchedEffect(Unit) {
        visible = true
        delay(950)
        onSplashComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(TempleBlueDark, TempleBlue, Color(0xFF0A1224))))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .scale(scale)
                .alpha(alpha)
                .padding(24.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.temple_emblem),
                contentDescription = "Thattanpadi Sree Karinkuttikkavu Temple Emblem",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(164.dp)
                    .clip(CircleShape)
                    .border(3.dp, NilavilakkuGoldBright, CircleShape)
            )
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "തട്ടാൻപടി ശ്രീ കരിക്കുട്ടിക്കാവ് ക്ഷേത്രം",
                style = MaterialTheme.typography.headlineSmall,
                color = NilavilakkuGoldBright,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "THATTANPADI SREE KARINKUTTIKKAVU • EDAPPAL",
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun WelcomeScreen(
    language: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onContinue: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                FilterChip(
                    selected = language == AppLanguage.EN,
                    onClick = { onSelectLanguage(AppLanguage.EN) },
                    label = { Text("English") },
                    modifier = Modifier.testTag("welcome_lang_en")
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilterChip(
                    selected = language == AppLanguage.ML,
                    onClick = { onSelectLanguage(AppLanguage.ML) },
                    label = { Text("മലയാളം") },
                    modifier = Modifier.testTag("welcome_lang_ml")
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(R.drawable.temple_emblem),
                    contentDescription = AppStrings.templeName.get(language),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(144.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, NilavilakkuGold, CircleShape)
                )
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = AppStrings.templeName.get(language),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = AppStrings.templeLocation.get(language),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = AppStrings.welcomeHeading.get(language),
                    style = MaterialTheme.typography.titleMedium,
                    color = NilavilakkuGold,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = AppStrings.welcomeBody.get(language),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        WelcomeFeatureRow(
                            Icons.AutoMirrored.Rounded.ReceiptLong,
                            if (language == AppLanguage.ML) "QR പരിശോധനയുള്ള മലയാളം & ഇംഗ്ലീഷ് PDF രസീതുകൾ" else "QR-Verified Malayalam & English PDF Receipts"
                        )
                        WelcomeFeatureRow(
                            Icons.Rounded.AccountBalance,
                            if (language == AppLanguage.ML) "നറുക്കെടുപ്പ്, ഓഫ്‌ലൈൻ സിങ്ക് & ക്യാഷ്‌ബുക്ക്" else "Transparent Narukkeduppu, Offline Sync & Cashbook"
                        )
                        WelcomeFeatureRow(
                            Icons.Rounded.VerifiedUser,
                            if (language == AppLanguage.ML) "ബയോമെട്രിക് സുരക്ഷാ ലോക്ക് & സൂപ്പർ അഡ്മിൻ സ്റ്റുഡിയോ" else "Biometric Lock, Maker-Checker & Super Admin Studio"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("welcome_continue_button")
            ) {
                Text(text = AppStrings.continueBtn.get(language), style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
            }
        }
    }
}

@Composable
private fun WelcomeFeatureRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = NilavilakkuGold, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SignInScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    var authError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(onClick = onToggleLanguage, modifier = Modifier.testTag("signin_lang_toggle")) {
                    Text(if (language == AppLanguage.EN) "മലയാളം" else "English")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Image(
                painter = painterResource(R.drawable.temple_emblem),
                contentDescription = AppStrings.templeName.get(language),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(136.dp)
                    .clip(CircleShape)
                    .border(2.5.dp, NilavilakkuGold, CircleShape)
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = AppStrings.appTitle.get(language),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = AppStrings.appSubtitle.get(language),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (language == AppLanguage.ML)
                            "കമ്മിറ്റി അംഗങ്ങൾക്കും കുറി അംഗങ്ങൾക്കും സുരക്ഷിത പ്രവേശനം"
                        else
                            "Secure Google Sign-In for Committee Admins & Temple Members",
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    GoogleSignInButton(
                        label = AppStrings.signInGoogle.get(language),
                        onAuthSuccess = {
                            authError = null
                            onAuthSuccess()
                        },
                        onAuthError = { err -> authError = err }
                    )
                    if (authError != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        ErrorBannerCard(message = authError!!)
                    }
                }
            }
        }
    }
}

@Composable
fun MemberRegistrationScreen(
    language: AppLanguage,
    defaultName: String,
    defaultEmail: String,
    dynamicFields: List<DynamicFormField> = emptyList(),
    isBusy: Boolean,
    errorMessage: String?,
    onRegister: (
        fullName: String,
        fullNameMl: String,
        phone: String,
        houseName: String,
        prefLang: String,
        nomineeName: String,
        nomineeRelation: String,
        nomineePhone: String,
        customFields: Map<String, String>
    ) -> Unit,
    onClaimInvite: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var fullName by remember { mutableStateOf(defaultName) }
    var fullNameMl by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var houseName by remember { mutableStateOf("") }
    var nomineeName by remember { mutableStateOf("") }
    var nomineeRelation by remember { mutableStateOf("") }
    var nomineePhone by remember { mutableStateOf("") }
    var selectedLang by remember { mutableStateOf(language.code) }
    val customFieldValues = remember { mutableStateMapOf<String, String>() }
    var localValidationError by remember { mutableStateOf<String?>(null) }
    var showInviteDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (language == AppLanguage.ML) "അംഗത്വ രജിസ്ട്രേഷൻ" else "Member Registration",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (language == AppLanguage.ML)
                    "കുറി പാസ്സ്ബുക്ക് ലഭിക്കുന്നതിന് നിങ്ങളുടെ വിവരങ്ങൾ സമർപ്പിക്കുക ($defaultEmail)."
                else
                    "Complete your devotee profile for $defaultEmail to request committee approval.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
                onClick = { showInviteDialog = true },
                modifier = Modifier.fillMaxWidth().testTag("open_invite_claim_reg")
            ) {
                Icon(Icons.Rounded.Key, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (language == AppLanguage.ML) "കമ്മിറ്റി ക്ഷണ കോഡ് ഉപയോഗിക്കുക" else "Have an Invited Committee Setup Code?")
            }
            Spacer(modifier = Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text(if (language == AppLanguage.ML) "പേര് (English) *" else "Full Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reg_name_input")
                    )
                    OutlinedTextField(
                        value = fullNameMl,
                        onValueChange = { fullNameMl = it },
                        label = { Text(if (language == AppLanguage.ML) "പേര് (മലയാളം)" else "Name in Malayalam (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(if (language == AppLanguage.ML) "ഫോൺ നമ്പർ *" else "Phone Number *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reg_phone_input")
                    )
                    OutlinedTextField(
                        value = houseName,
                        onValueChange = { houseName = it },
                        label = { Text(if (language == AppLanguage.ML) "വീട്ടുപേര് / മേൽവിലാസം" else "House Name / Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text(
                        text = if (language == AppLanguage.ML) "നോമിനി വിവരങ്ങൾ (ഐച്ഛികം)" else "Nominee Details (Optional)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = nomineeName,
                        onValueChange = { nomineeName = it },
                        label = { Text(if (language == AppLanguage.ML) "നോമിനിയുടെ പേര്" else "Nominee Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = nomineeRelation,
                            onValueChange = { nomineeRelation = it },
                            label = { Text(if (language == AppLanguage.ML) "ബന്ധം" else "Relation") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = nomineePhone,
                            onValueChange = { nomineePhone = it },
                            label = { Text(if (language == AppLanguage.ML) "നോമിനി ഫോൺ" else "Nominee Phone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (dynamicFields.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        DynamicFormFieldsSection(
                            fields = dynamicFields,
                            values = customFieldValues,
                            contextValues = mapOf("language" to selectedLang),
                            language = language,
                            onValueChange = { k, v -> customFieldValues[k] = v }
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(AppStrings.languageLabel.get(language), style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.width(10.dp))
                        FilterChip(
                            selected = selectedLang == "en",
                            onClick = { selectedLang = "en" },
                            label = { Text("English") }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FilterChip(
                            selected = selectedLang == "ml",
                            onClick = { selectedLang = "ml" },
                            label = { Text("മലയാളം") }
                        )
                    }
                    val shownError = localValidationError ?: errorMessage
                    if (!shownError.isNullOrBlank()) {
                        ErrorBannerCard(message = shownError)
                    }
                    Button(
                        onClick = {
                            val dynErr = KuriFinancialEngine.validateDynamicFields(
                                dynamicFields,
                                customFieldValues,
                                mapOf("language" to selectedLang)
                            )
                            if (dynErr != null) {
                                localValidationError = dynErr
                            } else {
                                localValidationError = null
                                onRegister(
                                    fullName, fullNameMl, phone, houseName, selectedLang,
                                    nomineeName, nomineeRelation, nomineePhone, customFieldValues.toMap()
                                )
                            }
                        },
                        enabled = !isBusy && fullName.isNotBlank() && phone.trim().length >= 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("reg_submit_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (language == AppLanguage.ML) "രജിസ്റ്റർ ചെയ്യുക" else "Submit Registration")
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedButton(onClick = onSignOut, modifier = Modifier.testTag("reg_signout_button")) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(AppStrings.signOut.get(language))
            }
        }
    }

    if (showInviteDialog) {
        ClaimInviteCodeDialog(
            language = language,
            onDismiss = { showInviteDialog = false },
            onClaim = { code ->
                showInviteDialog = false
                onClaimInvite(code)
            }
        )
    }
}

@Composable
fun PendingApprovalScreen(
    language: AppLanguage,
    fullName: String,
    membershipId: String,
    approvalStatus: String,
    actionMessage: String? = null,
    onRefresh: () -> Unit,
    onClaimInvite: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var showInviteDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .padding(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.HourglassTop,
                    contentDescription = null,
                    tint = NilavilakkuGold,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = if (approvalStatus == "rejected")
                        (if (language == AppLanguage.ML) "അപേക്ഷ നിരസിക്കപ്പെട്ടു" else "Membership Request Declined")
                    else
                        AppStrings.statusPendingApproval.get(language),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (language == AppLanguage.ML)
                        "നമസ്കാരം $fullName ($membershipId). ക്ഷേത്ര കമ്മിറ്റി നിങ്ങളുടെ അംഗത്വം പരിശോധിച്ച ശേഷം പോർട്ടൽ തുറന്നുകിട്ടും."
                    else
                        "Namaskaram $fullName ($membershipId). Your registration is awaiting Thattanpadi Sree Karinkuttikkavu Temple Committee verification.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (!actionMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    ErrorBannerCard(message = actionMessage)
                }
                Spacer(modifier = Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onRefresh,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (language == AppLanguage.ML) "പുതുക്കുക" else "Refresh")
                    }
                    OutlinedButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(AppStrings.signOut.get(language))
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(
                    onClick = { showInviteDialog = true },
                    modifier = Modifier.testTag("pending_claim_invite_btn")
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (language == AppLanguage.ML) "ക്ഷണ കോഡ് ഉപയോഗിച്ച് കമ്മിറ്റി പ്രവേശനം" else "Claim Committee Invite Code")
                }
            }
        }
    }

    if (showInviteDialog) {
        ClaimInviteCodeDialog(
            language = language,
            onDismiss = { showInviteDialog = false },
            onClaim = { code ->
                showInviteDialog = false
                onClaimInvite(code)
            }
        )
    }
}

@Composable
private fun ClaimInviteCodeDialog(
    language: AppLanguage,
    onDismiss: () -> Unit,
    onClaim: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (language == AppLanguage.ML) "കമ്മിറ്റി ക്ഷണ കോഡ്" else "Claim Committee Invite Code") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (language == AppLanguage.ML)
                        "സൂപ്പർ അഡ്മിൻ നൽകിയ ഒറ്റത്തവണ ക്ഷണ കോഡ് നൽകുക."
                    else
                        "Enter the single-use setup code issued by the Super Admin to activate your committee role.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase() },
                    label = { Text("Invite Code (e.g. KKT-XXXX)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("invite_code_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onClaim(code.trim()) },
                enabled = code.trim().length >= 6,
                modifier = Modifier.testTag("invite_claim_confirm_btn")
            ) {
                Text(if (language == AppLanguage.ML) "സജീവമാക്കുക" else "Activate")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

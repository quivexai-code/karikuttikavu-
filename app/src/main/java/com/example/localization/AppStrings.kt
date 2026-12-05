package com.example.localization

import com.example.data.model.TempleAppConfig
import com.example.data.preferences.AppLanguage

data class LocalizedText(val en: String, val ml: String) {
    fun get(lang: AppLanguage): String = if (lang == AppLanguage.ML) ml else en
    fun dual(): String = "$en • $ml"
}

object AppStrings {
    val templeName = LocalizedText(
        "Thattanpadi Sree Karinkuttikkavu Temple",
        "തട്ടാൻപടി ശ്രീ കരിക്കുട്ടിക്കാവ് ക്ഷേത്രം"
    )
    val templeLocation = LocalizedText(
        "Edappal, Malappuram, Kerala",
        "എടപ്പാൾ, മലപ്പുറം, കേരളം"
    )
    val appTitle = LocalizedText(
        "Karinkuttikkavu Kuri",
        "കരിക്കുട്ടിക്കാവ് ചിട്ടിക്കുറി"
    )
    val appSubtitle = LocalizedText(
        "Thattanpadi Temple Chitty & Fund Ledger",
        "തട്ടാൻപടി ക്ഷേത്ര ചിട്ടിക്കുറി & ധനകാര്യ സംവിധാനം"
    )
    val welcomeHeading = LocalizedText(
        "Sacred Transparency in Every Installment",
        "ഓരോ തവണയും വിശ്വാസ്യതയും കൃത്യതയും"
    )
    val welcomeBody = LocalizedText(
        "Manage temple Kuri groups, monthly collections, digital receipts, Narukkeduppu draws, and member passbooks with real-time cloud sync.",
        "ക്ഷേത്ര കുറി ഗ്രൂപ്പുകൾ, മാസവരി പിരിവ്, ഡിജിറ്റൽ രസീതുകൾ, നറുക്കെടുപ്പ്, അംഗങ്ങളുടെ പാസ്സ്ബുക്ക് എന്നിവ എളുപ്പത്തിൽ കൈകാര്യം ചെയ്യാം."
    )
    val continueBtn = LocalizedText("Continue to Sign In", "ലോഗിൻ ചെയ്യുക")
    val signInGoogle = LocalizedText("Sign in with Google", "ഗൂഗിൾ വഴി ലോഗിൻ ചെയ്യുക")
    val signOut = LocalizedText("Sign Out", "ലോഗ് ഔട്ട്")

    // Navigation Tabs
    val navDashboard = LocalizedText("Dashboard", "ഡാഷ്‌ബോർഡ്")
    val navMembers = LocalizedText("Members", "അംഗങ്ങൾ")
    val navKuris = LocalizedText("Kuris & Draw", "കുറി & നറുക്ക്")
    val navFinance = LocalizedText("Finance", "ധനകാര്യം")
    val navSettings = LocalizedText("Settings", "ക്രമീകരണങ്ങൾ")
    val navMyKuri = LocalizedText("My Kuri", "എന്റെ കുറി")
    val navReceipts = LocalizedText("Receipts", "രസീതുകൾ")
    val navDraws = LocalizedText("Draws", "നറുക്കെടുപ്പ്")
    val navAlerts = LocalizedText("Alerts", "അറിയിപ്പുകൾ")

    // Dashboard & Stats
    val totalMembers = LocalizedText("Total Members", "ആകെ അംഗങ്ങൾ")
    val activeKuris = LocalizedText("Active Kuris", "സജീവ കുറികൾ")
    val totalCollected = LocalizedText("Total Collected", "ആകെ പിരിവ്")
    val pendingAmount = LocalizedText("Pending Dues", "ബാക്കി തുക")
    val overdueCount = LocalizedText("Overdue", "കുടിശ്ശിക")
    val upcomingCollections = LocalizedText("Upcoming Collections", "വരാനിരിക്കുന്ന പിരിവ്")
    val recentTransactions = LocalizedText("Recent Transactions", "സമീപകാല ഇടപാടുകൾ")
    val financialOverview = LocalizedText("Financial Overview", "സാമ്പത്തിക അവലോകനം")

    // Actions & Forms
    val addMember = LocalizedText("Add Member", "പുതിയ അംഗം")
    val createKuri = LocalizedText("New Kuri Group", "പുതിയ കുറി ഗ്രൂപ്പ്")
    val recordPayment = LocalizedText("Record Payment", "പണം രേഖപ്പെടുത്തുക")
    val submitProof = LocalizedText("Submit Payment Proof", "പേയ്മെന്റ് തെളിവ് സമർപ്പിക്കുക")
    val conductDraw = LocalizedText("Conduct Kuri Draw", "നറുക്കെടുപ്പ് നടത്തുക")
    val exportPdf = LocalizedText("Download PDF", "PDF ഡൗൺലോഡ്")
    val printReceipt = LocalizedText("Print", "പ്രിന്റ്")
    val shareWhatsApp = LocalizedText("Share / WhatsApp", "വാട്സ്ആപ്പ് വഴി പങ്കിടുക")
    val exportExcelCsv = LocalizedText("Export Excel (CSV)", "എക്സൽ (CSV) എക്സ്പോർട്ട്")
    val approve = LocalizedText("Approve", "അംഗീകരിക്കുക")
    val reject = LocalizedText("Reject", "നിരസിക്കുക")
    val verify = LocalizedText("Verify", "സ്ഥിരീകരിക്കുക")
    val reconcile = LocalizedText("Adjust / Reconcile", "തിരുത്തുക")

    // Status Badges
    val statusPaid = LocalizedText("Paid", "അടച്ചു")
    val statusPartial = LocalizedText("Partial", "ഭാഗികം")
    val statusPending = LocalizedText("Pending", "ബാക്കി")
    val statusOverdue = LocalizedText("Overdue", "കുടിശ്ശിക")
    val statusAdvance = LocalizedText("Advance", "മുൻകൂർ")
    val statusApproved = LocalizedText("Approved", "അംഗീകൃതം")
    val statusPendingApproval = LocalizedText("Pending Approval", "അംഗീകാരത്തിനായി കാത്തിരിക്കുന്നു")

    // Settings & Accessibility
    val languageLabel = LocalizedText("App Language", "ഭാഷ തിരഞ്ഞെടുക്കുക")
    val themeLabel = LocalizedText("Appearance", "തീം തിരഞ്ഞെടുക്കുക")
    val largeTextLabel = LocalizedText("Elderly Friendly Large Text", "വലിയ അക്ഷരങ്ങൾ (മുതിർന്നവർക്കായി)")
    val notificationsLabel = LocalizedText("Payment & Draw Alerts", "അറിയിപ്പുകൾ")
    val previewMemberView = LocalizedText("Preview Member Portal", "അംഗങ്ങളുടെ പോർട്ടൽ കാണുക")
    val returnAdminView = LocalizedText("Return to Admin Console", "അഡ്മിൻ കൺസോളിലേക്ക് മടങ്ങുക")
    val templeInfoTitle = LocalizedText("Temple & Committee Info", "ക്ഷേത്ര വിവരങ്ങൾ")
    val helpSupportTitle = LocalizedText("Help & Support", "സഹായവും പിന്തുണയും")
    val auditLogsTitle = LocalizedText("Security Audit Logs", "ഓഡിറ്റ് ലോഗുകൾ")
    val backupExportTitle = LocalizedText("Backup Ledger Data", "ഡാറ്റ ബാക്കപ്പ്")

    val navCalendar = LocalizedText("Calendar", "കലണ്ടർ")
    val navStudio = LocalizedText("Super Studio", "സൂപ്പർ സ്റ്റുഡിയോ")
    val verifyQrLabel = LocalizedText("Verify QR / Receipt", "QR / രസീത് പരിശോധിക്കുക")
    val biometricUnlockLabel = LocalizedText("Biometric App Lock", "ബയോമെട്രിക് സുരക്ഷാ ലോക്ക്")

    fun resolveLabel(
        key: String,
        fallback: LocalizedText,
        config: TempleAppConfig,
        lang: AppLanguage
    ): String {
        val override = if (lang == AppLanguage.ML) config.labelOverridesMl[key] else config.labelOverridesEn[key]
        return override?.takeIf { it.isNotBlank() } ?: fallback.get(lang)
    }

    fun statusLabel(status: String, lang: AppLanguage): String = when (status.lowercase()) {
        "paid" -> statusPaid.get(lang)
        "partial" -> statusPartial.get(lang)
        "advance" -> statusAdvance.get(lang)
        "overdue" -> statusOverdue.get(lang)
        "approved" -> statusApproved.get(lang)
        "pending_verification", "pending" -> statusPending.get(lang)
        "pending_checker" -> if (lang == AppLanguage.ML) "രണ്ടാം അനുമതി കാത്തിരിക്കുന്നു" else "Awaiting Checker"
        "disbursed" -> if (lang == AppLanguage.ML) "വിതരണം ചെയ്തു" else "Disbursed"
        else -> status.replaceFirstChar { it.uppercase() }
    }
}

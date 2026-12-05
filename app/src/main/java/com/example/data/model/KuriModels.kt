package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object AppPermissions {
    const val MANAGE_MEMBERS = "MANAGE_MEMBERS"
    const val RECORD_PAYMENTS = "RECORD_PAYMENTS"
    const val VERIFY_PROOFS = "VERIFY_PROOFS"
    const val RECONCILE = "RECONCILE"
    const val CONDUCT_DRAW = "CONDUCT_DRAW"
    const val DISBURSE_PAYOUT = "DISBURSE_PAYOUT"
    const val MANAGE_CASHBOOK = "MANAGE_CASHBOOK"
    const val EXPORT_REPORTS = "EXPORT_REPORTS"
    const val MANAGE_ANNOUNCEMENTS = "MANAGE_ANNOUNCEMENTS"
    const val MANAGE_NO_CODE_STUDIO = "MANAGE_NO_CODE_STUDIO"
    const val MANAGE_ROLES = "MANAGE_ROLES"

    val all: List<String> = listOf(
        MANAGE_MEMBERS,
        RECORD_PAYMENTS,
        VERIFY_PROOFS,
        RECONCILE,
        CONDUCT_DRAW,
        DISBURSE_PAYOUT,
        MANAGE_CASHBOOK,
        EXPORT_REPORTS,
        MANAGE_ANNOUNCEMENTS,
        MANAGE_NO_CODE_STUDIO,
        MANAGE_ROLES
    )
}

object AppModules {
    // Essential security & ledger integrity flags (protected from disablement)
    val lockedCoreModules = setOf("CORE_AUTH", "CORE_LEDGER", "CORE_AUDIT")

    const val KURI_GROUPS = "KURI_GROUPS"
    const val NARUKKEDUPPU_DRAWS = "NARUKKEDUPPU_DRAWS"
    const val MEMBER_PROOF_UPLOAD = "MEMBER_PROOF_UPLOAD"
    const val TEMPLE_CASHBOOK = "TEMPLE_CASHBOOK"
    const val QR_VERIFICATION = "QR_VERIFICATION"
    const val CALENDAR_EVENTS = "CALENDAR_EVENTS"
    const val REPORTS_EXPORT = "REPORTS_EXPORT"
    const val CSV_IMPORT = "CSV_IMPORT"
    const val OFFLINE_SYNC = "OFFLINE_SYNC"

    val defaultEnabled: List<String> = listOf(
        KURI_GROUPS,
        NARUKKEDUPPU_DRAWS,
        MEMBER_PROOF_UPLOAD,
        TEMPLE_CASHBOOK,
        QR_VERIFICATION,
        CALENDAR_EVENTS,
        REPORTS_EXPORT,
        CSV_IMPORT,
        OFFLINE_SYNC
    )
}

@Keep
@IgnoreExtraProperties
data class AdminUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val roleId: String = "super_admin",
    val roleName: String = "Super Admin",
    val permissions: List<String> = AppPermissions.all,
    val superAdmin: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminInvite(
    @DocumentId val id: String = "",
    val codeHash: String = "",
    val invitedEmail: String = "",
    val roleId: String = "committee_treasurer",
    val roleName: String = "Committee Treasurer",
    val permissions: List<String> = listOf(
        AppPermissions.MANAGE_MEMBERS,
        AppPermissions.RECORD_PAYMENTS,
        AppPermissions.VERIFY_PROOFS,
        AppPermissions.MANAGE_CASHBOOK,
        AppPermissions.EXPORT_REPORTS
    ),
    val used: Boolean = false,
    val claimedByUid: String = "",
    val expiresAtMillis: Long = 0L,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val fullName: String = "",
    val fullNameMl: String = "",
    val phone: String = "",
    val houseName: String = "",
    val membershipId: String = "",
    val role: String = "member",
    val approvalStatus: String = "pending",
    val activeStatus: String = "active",
    val preferredLanguage: String = "en",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Member(
    @DocumentId val id: String = "",
    val membershipId: String = "",
    val fullName: String = "",
    val fullNameMl: String = "",
    val phone: String = "",
    val houseName: String = "",
    val email: String = "",
    val linkedUid: String = "",
    val approvalStatus: String = "pending",
    val activeStatus: String = "active",
    val nomineeName: String = "",
    val nomineeRelation: String = "",
    val nomineePhone: String = "",
    val idProofType: String = "",
    val idProofNumberMasked: String = "",
    val documentBase64: String = "",
    val customFields: Map<String, String> = emptyMap(),
    val notes: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class KuriGroup(
    @DocumentId val id: String = "",
    val name: String = "",
    val nameMl: String = "",
    val kuriAmount: Long = 0L,
    val installmentAmount: Long = 0L,
    val durationMonths: Long = 12L,
    val currentMonth: Long = 1L,
    val collectionDay: Long = 5L,
    val graceDays: Long = 5L,
    val lateFeeAmount: Long = 0L,
    val maxAdvanceMonths: Long = 6L,
    val rulesText: String = "",
    val rulesTextMl: String = "",
    val status: String = "active",
    val participantUids: List<String> = emptyList(),
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class KuriEnrollment(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val groupNameMl: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val memberNameMl: String = "",
    val membershipId: String = "",
    val linkedUid: String = "",
    val tokenNumber: Long = 1L,
    val totalPaid: Long = 0L,
    val advanceBalance: Long = 0L,
    val outstandingBalance: Long = 0L,
    val paidMonthsCount: Long = 0L,
    val prizedMonth: Long? = null,
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InstallmentSchedule(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val enrollmentId: String = "",
    val memberId: String = "",
    val linkedUid: String = "",
    val tokenNumber: Long = 1L,
    val monthNumber: Long = 1L,
    val dueDateLabel: String = "",
    val expectedAmount: Long = 0L,
    val paidAmount: Long = 0L,
    val advanceApplied: Long = 0L,
    val penaltyAmount: Long = 0L,
    val status: String = "pending",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentTransaction(
    @DocumentId val id: String = "",
    val receiptNumber: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val groupNameMl: String = "",
    val enrollmentId: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val memberNameMl: String = "",
    val membershipId: String = "",
    val linkedUid: String = "",
    val tokenNumber: Long = 1L,
    val monthNumber: Long = 1L,
    val amount: Long = 0L,
    val penaltyAmount: Long = 0L,
    val paymentMode: String = "CASH",
    val paymentRef: String = "",
    val proofImageBase64: String = "",
    val qrPayload: String = "",
    val receiptFooterSnapshot: String = "",
    val idempotencyKey: String = "",
    val customFields: Map<String, String> = emptyMap(),
    val verificationStatus: String = "verified",
    val recordedByUid: String = "",
    val recordedByName: String = "",
    val verifiedByUid: String = "",
    val notes: String = "",
    @ServerTimestamp val paidAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class KuriDraw(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val groupNameMl: String = "",
    val monthNumber: Long = 1L,
    val scheduledDate: String = "",
    val winnerEnrollmentId: String = "",
    val winnerMemberId: String = "",
    val winnerToken: Long? = null,
    val winnerName: String = "",
    val winnerNameMl: String = "",
    val prizeAmount: Long = 0L,
    val payoutStatus: String = "scheduled",
    val payoutMode: String = "",
    val payoutReference: String = "",
    val participantUids: List<String> = emptyList(),
    val conductedByUid: String = "",
    @ServerTimestamp val drawDate: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CashbookEntry(
    @DocumentId val id: String = "",
    val entryType: String = "KURI_COLLECTION",
    val category: String = "",
    val categoryMl: String = "",
    val amount: Long = 0L,
    val paymentMode: String = "CASH",
    val referenceId: String = "",
    val groupId: String = "",
    val description: String = "",
    val recordedByUid: String = "",
    val recordedByName: String = "",
    @ServerTimestamp val entryDate: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val targetUid: String = "ALL",
    val title: String = "",
    val titleMl: String = "",
    val message: String = "",
    val messageMl: String = "",
    val category: String = "TEMPLE_ANNOUNCEMENT",
    val groupId: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actionType: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ApprovalRequest(
    @DocumentId val id: String = "",
    val requestType: String = "PAYOUT",
    val targetId: String = "",
    val summary: String = "",
    val amount: Long = 0L,
    val payloadJson: String = "",
    val makerUid: String = "",
    val makerName: String = "",
    val checkerUid: String = "",
    val checkerName: String = "",
    val status: String = "pending_checker",
    val decisionNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
data class CustomRoleDefinition(
    val roleId: String = "",
    val roleName: String = "",
    val roleNameMl: String = "",
    val permissions: List<String> = emptyList()
)

@Keep
data class DynamicFormField(
    val fieldId: String = "",
    val formTarget: String = "member_registration", // or "payment_entry"
    val labelEn: String = "",
    val labelMl: String = "",
    val fieldType: String = "text", // text, number, dropdown
    val optionsCsv: String = "",
    val required: Boolean = false,
    val minLength: Long = 0L,
    val conditionKey: String = "",
    val conditionValue: String = ""
)

@Keep
@IgnoreExtraProperties
data class TempleAppConfig(
    @DocumentId val id: String = "live",
    val version: Long = 1L,
    val templeNameEn: String = "Thattanpadi Sree Karinkuttikkavu Temple",
    val templeNameMl: String = "തട്ടാൻപടി ശ്രീ കരിക്കുട്ടിക്കാവ് ക്ഷേത്രം",
    val templeAddress: String = "Edappal, Malappuram, Kerala",
    val themePreset: String = "KERALA_ROYAL",
    val defaultDarkMode: Boolean = false,
    val enabledModules: List<String> = AppModules.defaultEnabled,
    val adminTabOrder: List<String> = listOf("dashboard", "members", "kuris", "finance", "settings"),
    val memberTabOrder: List<String> = listOf("passbook", "receipts", "draws", "settings"),
    val dashboardWidgetOrder: List<String> = listOf("quick_actions", "kpi_grid", "chart", "upcoming", "recent_tx"),
    val customRoles: List<CustomRoleDefinition> = listOf(
        CustomRoleDefinition(
            roleId = "super_admin",
            roleName = "Super Admin",
            roleNameMl = "സൂപ്പർ അഡ്മിൻ",
            permissions = AppPermissions.all
        ),
        CustomRoleDefinition(
            roleId = "treasurer",
            roleName = "Committee Treasurer",
            roleNameMl = "ട്രഷറർ",
            permissions = listOf(
                AppPermissions.MANAGE_MEMBERS,
                AppPermissions.RECORD_PAYMENTS,
                AppPermissions.VERIFY_PROOFS,
                AppPermissions.RECONCILE,
                AppPermissions.DISBURSE_PAYOUT,
                AppPermissions.MANAGE_CASHBOOK,
                AppPermissions.EXPORT_REPORTS
            )
        ),
        CustomRoleDefinition(
            roleId = "clerk",
            roleName = "Collection Clerk",
            roleNameMl = "കലക്ഷൻ ക്ലർക്ക്",
            permissions = listOf(
                AppPermissions.RECORD_PAYMENTS,
                AppPermissions.MANAGE_ANNOUNCEMENTS
            )
        )
    ),
    val dynamicFields: List<DynamicFormField> = listOf(
        DynamicFormField(
            fieldId = "nakshatra",
            formTarget = "member_registration",
            labelEn = "Birth Star (Nakshatra)",
            labelMl = "ജന്മനക്ഷത്രം",
            fieldType = "text",
            required = false,
            minLength = 0L
        ),
        DynamicFormField(
            fieldId = "bank_branch_note",
            formTarget = "payment_entry",
            labelEn = "UPI / Bank App Name",
            labelMl = "യുപിഐ / ബാങ്ക് ആപ്പ്",
            fieldType = "dropdown",
            optionsCsv = "GPay,PhonePe,Paytm,SBI YONO,Federal Bank,Counter Cash",
            required = false,
            conditionKey = "paymentMode",
            conditionValue = "UPI"
        )
    ),
    val receiptHeaderEn: String = "Thattanpadi Sree Karinkuttikkavu Temple, Edappal",
    val receiptHeaderMl: String = "തട്ടാൻപടി ശ്രീ കരിക്കുട്ടിക്കാവ് ക്ഷേത്രം, എടപ്പാൾ",
    val receiptFooterEn: String = "Verified Temple Kuri Ledger • Preserve for Narukkeduppu audit.",
    val receiptFooterMl: String = "ക്ഷേത്ര കുറി കമ്മിറ്റി സാക്ഷ്യപ്പെടുത്തിയത് • നറുക്കെടുപ്പ് ആവശ്യങ്ങൾക്കായി സൂക്ഷിക്കുക.",
    val showQrOnReceipt: Boolean = true,
    val reminderTemplateEn: String = "Namaskaram {member}, your Month {month} installment of {amount} for {group} is due.",
    val reminderTemplateMl: String = "നമസ്കാരം {member}, {group} മാസം {month} തവണ {amount} അടയ്ക്കേണ്ടതാണ്.",
    val drawTemplateEn: String = "{group} Month {month} Winner: Token #{token} ({member}) - {amount}.",
    val drawTemplateMl: String = "{group} മാസം {month} വിജയി: ടോക്കൺ #{token} ({member}) - {amount}.",
    val defaultGraceDays: Long = 5L,
    val defaultLateFeeAmount: Long = 50L,
    val makerCheckerThreshold: Long = 25000L,
    val requireMakerCheckerForPayout: Boolean = false,
    val requireMakerCheckerForReconcile: Boolean = false,
    val labelOverridesEn: Map<String, String> = emptyMap(),
    val labelOverridesMl: Map<String, String> = emptyMap(),
    val updatedByUid: String = "",
    val updatedByName: String = "",
    val changeNote: String = "Initial temple configuration",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConfigVersionSnapshot(
    @DocumentId val id: String = "",
    val version: Long = 1L,
    val configJson: String = "",
    val publishedByUid: String = "",
    val publishedByName: String = "",
    val changeNote: String = "",
    @ServerTimestamp val publishedAt: Timestamp? = null
)

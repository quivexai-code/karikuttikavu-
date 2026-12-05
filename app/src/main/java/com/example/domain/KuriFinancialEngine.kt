package com.example.domain

import com.example.data.model.AppPermissions
import com.example.data.model.DynamicFormField
import com.example.data.model.InstallmentSchedule
import com.example.data.model.KuriEnrollment
import com.example.data.model.KuriGroup
import com.example.data.model.Member
import com.example.data.model.PaymentTransaction
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.min

data class InstallmentAllocationItem(
    val installmentId: String,
    val monthNumber: Long,
    val newPaidAmount: Long,
    val newAdvanceApplied: Long,
    val newStatus: String,
    val completedNow: Boolean
)

data class PaymentAllocationResult(
    val updatedInstallments: List<InstallmentAllocationItem>,
    val totalAppliedToInstallments: Long,
    val unallocatedAdvance: Long,
    val newTotalPaid: Long,
    val newOutstandingBalance: Long,
    val newAdvanceBalance: Long,
    val newPaidMonthsCount: Long
)

data class DrawEligibilityResult(
    val enrollment: KuriEnrollment,
    val eligible: Boolean,
    val reason: String
)

data class ParsedQrReceipt(
    val receiptNumber: String,
    val groupId: String,
    val tokenNumber: Long,
    val amount: Long,
    val membershipId: String,
    val status: String
)

data class CsvMemberDraft(
    val fullName: String,
    val fullNameMl: String,
    val phone: String,
    val houseName: String,
    val email: String,
    val nomineeName: String
)

data class CsvCashbookDraft(
    val entryType: String,
    val category: String,
    val amount: Long,
    val paymentMode: String,
    val description: String
)

object KuriFinancialEngine {

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.trim().toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun calculatePenalty(
        expectedAmount: Long,
        paidAmount: Long,
        isOverdue: Boolean,
        daysPastGrace: Long,
        lateFeeAmount: Long
    ): Long {
        if (!isOverdue || daysPastGrace <= 0L || paidAmount >= expectedAmount || lateFeeAmount <= 0L) {
            return 0L
        }
        return lateFeeAmount
    }

    fun allocatePayment(
        group: KuriGroup,
        enrollment: KuriEnrollment,
        installments: List<InstallmentSchedule>,
        startMonth: Long,
        paymentAmount: Long
    ): PaymentAllocationResult {
        require(paymentAmount > 0L) { "Payment amount must be positive" }

        val sorted = installments
            .filter { it.enrollmentId == enrollment.id && it.monthNumber >= startMonth }
            .sortedBy { it.monthNumber }

        var remaining = paymentAmount
        var appliedTotal = 0L
        var newlyCompleted = 0L
        val items = mutableListOf<InstallmentAllocationItem>()

        for (inst in sorted) {
            if (remaining <= 0L) break
            val needed = max(0L, inst.expectedAmount - inst.paidAmount)
            if (needed <= 0L) continue
            val applied = min(remaining, needed)
            val newPaid = inst.paidAmount + applied
            val isAdvanceMonth = inst.monthNumber > group.currentMonth
            val newStatus = when {
                newPaid >= inst.expectedAmount && isAdvanceMonth -> "advance"
                newPaid >= inst.expectedAmount -> "paid"
                else -> "partial"
            }
            val completedNow = inst.paidAmount < inst.expectedAmount && newPaid >= inst.expectedAmount
            if (completedNow) newlyCompleted++

            items += InstallmentAllocationItem(
                installmentId = inst.id,
                monthNumber = inst.monthNumber,
                newPaidAmount = newPaid,
                newAdvanceApplied = if (isAdvanceMonth) inst.advanceApplied + applied else inst.advanceApplied,
                newStatus = newStatus,
                completedNow = completedNow
            )
            remaining -= applied
            appliedTotal += applied
        }

        val newTotalPaid = enrollment.totalPaid + paymentAmount
        val newOutstanding = max(0L, enrollment.outstandingBalance - paymentAmount)
        val newAdvance = enrollment.advanceBalance + remaining
        val newPaidMonths = min(group.durationMonths, enrollment.paidMonthsCount + newlyCompleted)

        return PaymentAllocationResult(
            updatedInstallments = items,
            totalAppliedToInstallments = appliedTotal,
            unallocatedAdvance = remaining,
            newTotalPaid = newTotalPaid,
            newOutstandingBalance = newOutstanding,
            newAdvanceBalance = newAdvance,
            newPaidMonthsCount = newPaidMonths
        )
    }

    fun evaluateDrawEligibility(
        group: KuriGroup,
        enrollments: List<KuriEnrollment>,
        installments: List<InstallmentSchedule>,
        membersById: Map<String, Member>,
        targetMonth: Long
    ): List<DrawEligibilityResult> {
        return enrollments
            .filter { it.groupId == group.id }
            .sortedBy { it.tokenNumber }
            .map { enr ->
                val member = membersById[enr.memberId]
                val currentInst = installments.find { it.enrollmentId == enr.id && it.monthNumber == targetMonth }
                val hasOverduePrior = installments.any {
                    it.enrollmentId == enr.id && it.monthNumber < targetMonth && it.status == "overdue"
                }
                when {
                    enr.prizedMonth != null || enr.status == "prized" ->
                        DrawEligibilityResult(enr, false, "Already prized (Month ${enr.prizedMonth ?: "-"})")
                    enr.status != "active" ->
                        DrawEligibilityResult(enr, false, "Enrollment status: ${enr.status}")
                    member != null && member.activeStatus != "active" ->
                        DrawEligibilityResult(enr, false, "Member inactive")
                    member != null && member.approvalStatus != "approved" ->
                        DrawEligibilityResult(enr, false, "Member approval pending")
                    hasOverduePrior ->
                        DrawEligibilityResult(enr, false, "Has prior overdue installments")
                    currentInst != null && currentInst.status == "overdue" ->
                        DrawEligibilityResult(enr, false, "Month $targetMonth overdue")
                    else -> DrawEligibilityResult(enr, true, "Eligible for Narukkeduppu")
                }
            }
    }

    fun hasPermission(
        isBootstrappedAdmin: Boolean,
        isSuperAdmin: Boolean,
        permissions: List<String>,
        requiredPermission: String
    ): Boolean {
        if (isBootstrappedAdmin || isSuperAdmin) return true
        return requiredPermission in permissions
    }

    fun requiresMakerChecker(
        amount: Long,
        threshold: Long,
        alwaysRequiredForAction: Boolean
    ): Boolean = alwaysRequiredForAction || (threshold > 0L && amount >= threshold)

    fun isFieldVisible(field: DynamicFormField, contextValues: Map<String, String>): Boolean {
        if (field.conditionKey.isBlank()) return true
        val actual = contextValues[field.conditionKey] ?: return false
        return actual.equals(field.conditionValue, ignoreCase = true)
    }

    fun validateDynamicFields(
        fields: List<DynamicFormField>,
        values: Map<String, String>,
        contextValues: Map<String, String>
    ): String? {
        for (field in fields) {
            if (!isFieldVisible(field, contextValues)) continue
            val value = values[field.fieldId]?.trim().orEmpty()
            if (field.required && value.isEmpty()) {
                return "${field.labelEn} is required"
            }
            if (value.isNotEmpty() && field.minLength > 0L && value.length < field.minLength) {
                return "${field.labelEn} must be at least ${field.minLength} characters"
            }
            if (field.fieldType == "number" && value.isNotEmpty() && value.toLongOrNull() == null) {
                return "${field.labelEn} must be a valid number"
            }
        }
        return null
    }

    fun detectSyncConflict(
        clientBaseVersionMillis: Long,
        serverUpdatedAtMillis: Long
    ): Boolean {
        if (clientBaseVersionMillis <= 0L || serverUpdatedAtMillis <= 0L) return false
        return serverUpdatedAtMillis > clientBaseVersionMillis
    }

    fun buildReceiptQrPayload(
        receiptNumber: String,
        groupId: String,
        tokenNumber: Long,
        amount: Long,
        membershipId: String,
        status: String
    ): String {
        val core = "KKT|$receiptNumber|$groupId|$tokenNumber|$amount|$membershipId|$status"
        val check = sha256Hex(core).take(8).uppercase()
        return "$core|$check"
    }

    fun parseReceiptQrPayload(raw: String): ParsedQrReceipt? {
        val parts = raw.trim().split("|")
        if (parts.size !in 7..8 || parts[0] != "KKT") return null
        val token = parts[3].toLongOrNull() ?: return null
        val amt = parts[4].toLongOrNull() ?: return null
        if (parts.size == 8) {
            val core = parts.subList(0, 7).joinToString("|")
            val expectedCheck = sha256Hex(core).take(8).uppercase()
            if (!expectedCheck.equals(parts[7], ignoreCase = true)) return null
        }
        return ParsedQrReceipt(
            receiptNumber = parts[1],
            groupId = parts[2],
            tokenNumber = token,
            amount = amt,
            membershipId = parts[5],
            status = parts[6]
        )
    }

    fun formatTemplate(
        template: String,
        member: String = "",
        amount: String = "",
        group: String = "",
        month: String = "",
        token: String = ""
    ): String = template
        .replace("{member}", member)
        .replace("{amount}", amount)
        .replace("{group}", group)
        .replace("{month}", month)
        .replace("{token}", token)

    fun parseMembersCsv(csvText: String): List<CsvMemberDraft> {
        val lines = csvText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val startIndex = if (lines.first().lowercase().contains("name") || lines.first().lowercase().contains("phone")) 1 else 0
        return lines.drop(startIndex).mapNotNull { line ->
            val cols = splitCsvRow(line)
            val name = cols.getOrNull(0)?.trim().orEmpty()
            val phone = cols.getOrNull(1)?.trim().orEmpty()
            if (name.isBlank() || phone.length < 5) null
            else CsvMemberDraft(
                fullName = name,
                fullNameMl = cols.getOrNull(2)?.trim().orEmpty(),
                phone = phone,
                houseName = cols.getOrNull(3)?.trim().orEmpty(),
                email = cols.getOrNull(4)?.trim().orEmpty(),
                nomineeName = cols.getOrNull(5)?.trim().orEmpty()
            )
        }
    }

    fun parseCashbookCsv(csvText: String): List<CsvCashbookDraft> {
        val lines = csvText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val startIndex = if (lines.first().lowercase().contains("type") || lines.first().lowercase().contains("category")) 1 else 0
        return lines.drop(startIndex).mapNotNull { line ->
            val cols = splitCsvRow(line)
            val rawType = cols.getOrNull(0)?.trim()?.uppercase().orEmpty()
            val type = if (rawType in listOf("KURI_COLLECTION", "KURI_PAYOUT", "TEMPLE_INCOME", "TEMPLE_EXPENSE")) rawType else "TEMPLE_INCOME"
            val category = cols.getOrNull(1)?.trim().orEmpty()
            val amount = cols.getOrNull(2)?.trim()?.toLongOrNull() ?: 0L
            val mode = cols.getOrNull(3)?.trim()?.uppercase()?.takeIf { it in listOf("CASH", "UPI", "BANK") } ?: "CASH"
            val desc = cols.getOrNull(4)?.trim().orEmpty().ifBlank { category }
            if (category.isBlank() || amount <= 0L) null
            else CsvCashbookDraft(type, category, amount, mode, desc)
        }
    }

    private fun splitCsvRow(row: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in row) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out += sb.toString()
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        out += sb.toString()
        return out
    }

    fun verifyLedgerIntegrity(
        enrollments: List<KuriEnrollment>,
        payments: List<PaymentTransaction>
    ): List<String> {
        val issues = mutableListOf<String>()
        for (enr in enrollments) {
            val verifiedSum = payments
                .filter { it.enrollmentId == enr.id && (it.verificationStatus == "verified" || it.verificationStatus == "reconciled") }
                .sumOf { it.amount }
            if (verifiedSum != enr.totalPaid) {
                issues += "${enr.memberName} (#${enr.tokenNumber}): passbook=${enr.totalPaid}, receipts=$verifiedSum"
            }
        }
        return issues
    }

    fun defaultPermissionsForRole(roleId: String): List<String> = when (roleId) {
        "super_admin" -> AppPermissions.all
        "treasurer" -> listOf(
            AppPermissions.MANAGE_MEMBERS,
            AppPermissions.RECORD_PAYMENTS,
            AppPermissions.VERIFY_PROOFS,
            AppPermissions.RECONCILE,
            AppPermissions.DISBURSE_PAYOUT,
            AppPermissions.MANAGE_CASHBOOK,
            AppPermissions.EXPORT_REPORTS
        )
        else -> listOf(AppPermissions.RECORD_PAYMENTS, AppPermissions.MANAGE_ANNOUNCEMENTS)
    }
}

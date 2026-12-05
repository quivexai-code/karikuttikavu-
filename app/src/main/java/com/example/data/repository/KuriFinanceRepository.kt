package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.ApprovalRequest
import com.example.data.model.AuditLog
import com.example.data.model.CashbookEntry
import com.example.data.model.InstallmentSchedule
import com.example.data.model.KuriDraw
import com.example.data.model.KuriEnrollment
import com.example.data.model.KuriGroup
import com.example.data.model.NotificationItem
import com.example.data.model.PaymentTransaction
import com.example.data.model.TempleAppConfig
import com.example.domain.CsvCashbookDraft
import com.example.domain.KuriFinancialEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

class KuriFinanceRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

    private fun currentUserName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email
            ?: "Committee User"

    private fun cleanMap(map: Map<String, Any?>): Map<String, Any> =
        map.filterValues { it != null }.mapValues { it.value!! }

    private fun generateReceiptNumber(): String {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val suffix = ((System.currentTimeMillis() % 90000L) + 10000L)
        return "KKT-$year-$suffix"
    }

    // --- STREAMS ---
    fun observeAllPayments(): Flow<List<PaymentTransaction>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("payments")
            .snapshots()
            .map { snap ->
                snap.toObjects(PaymentTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.paidAt?.seconds ?: 0L }
            }
    }

    fun observeMemberPayments(uid: String): Flow<List<PaymentTransaction>> {
        if (uid.isBlank()) return flowOf(emptyList())
        return db.collection("payments")
            .whereEqualTo("linkedUid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(PaymentTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.paidAt?.seconds ?: 0L }
            }
    }

    fun observeAllDraws(): Flow<List<KuriDraw>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("kuriDraws")
            .snapshots()
            .map { snap ->
                snap.toObjects(KuriDraw::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.drawDate?.seconds ?: 0L }
            }
    }

    fun observeMemberDraws(uid: String): Flow<List<KuriDraw>> {
        if (uid.isBlank()) return flowOf(emptyList())
        return db.collection("kuriDraws")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(KuriDraw::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.drawDate?.seconds ?: 0L }
            }
    }

    fun observeCashbook(): Flow<List<CashbookEntry>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("cashbook")
            .snapshots()
            .map { snap ->
                snap.toObjects(CashbookEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.entryDate?.seconds ?: 0L }
            }
    }

    fun observeAllNotifications(): Flow<List<NotificationItem>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("notifications")
            .snapshots()
            .map { snap ->
                snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeMemberNotifications(uid: String): Flow<List<NotificationItem>> {
        if (uid.isBlank()) return flowOf(emptyList())
        return db.collection("notifications")
            .whereIn("targetUid", listOf(uid, "ALL"))
            .snapshots()
            .map { snap ->
                snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("auditLogs")
            .snapshots()
            .map { snap ->
                snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeApprovalRequests(): Flow<List<ApprovalRequest>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("approvalRequests")
            .snapshots()
            .map { snap ->
                snap.toObjects(ApprovalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    // --- ADMIN RECORD PAYMENT (Supports Full, Partial, Advance Allocation, Penalty, Idempotency & QR) ---
    suspend fun recordAdminPayment(
        group: KuriGroup,
        enrollment: KuriEnrollment,
        installments: List<InstallmentSchedule>,
        startMonth: Long,
        amount: Long,
        paymentMode: String,
        paymentRef: String,
        notes: String,
        penaltyAmount: Long = 0L,
        idempotencyKey: String = UUID.randomUUID().toString(),
        customFields: Map<String, String> = emptyMap(),
        config: TempleAppConfig = TempleAppConfig()
    ): Result<PaymentTransaction> {
        val payRef = db.collection("payments").document()
        val path = payRef.path
        return try {
            val uid = requireUserId()
            require(amount > 0L) { "Amount must be greater than 0" }
            require(penaltyAmount in 0L..1_000_000L) { "Invalid penalty amount" }
            require(paymentMode in listOf("CASH", "UPI", "BANK")) { "Invalid payment mode" }

            // Idempotency guard against duplicate retries / offline re-syncs
            if (idempotencyKey.isNotBlank()) {
                val existingDup = db.collection("payments")
                    .whereEqualTo("idempotencyKey", idempotencyKey)
                    .limit(1)
                    .get()
                    .await()
                    .documents
                    .firstOrNull()
                if (existingDup != null) {
                    val tx = existingDup.toObject(PaymentTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (tx != null) return Result.success(tx)
                }
            }

            val receiptNo = generateReceiptNumber()
            val qrPayload = KuriFinancialEngine.buildReceiptQrPayload(
                receiptNumber = receiptNo,
                groupId = group.id,
                tokenNumber = enrollment.tokenNumber,
                amount = amount,
                membershipId = enrollment.membershipId,
                status = "verified"
            )
            val footerSnapshot = config.receiptFooterEn.ifBlank { "Verified Temple Kuri Ledger" }
            val allocation = KuriFinancialEngine.allocatePayment(
                group = group,
                enrollment = enrollment,
                installments = installments,
                startMonth = startMonth,
                paymentAmount = amount
            )

            val batch = db.batch()
            for (item in allocation.updatedInstallments) {
                batch.update(
                    db.collection("installments").document(item.installmentId),
                    cleanMap(
                        mapOf(
                            "paidAmount" to item.newPaidAmount,
                            "advanceApplied" to item.newAdvanceApplied,
                            "penaltyAmount" to if (item.monthNumber == startMonth && penaltyAmount > 0L) penaltyAmount else null,
                            "status" to item.newStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }

            val totalPaidNew = allocation.newTotalPaid
            val newOutstanding = allocation.newOutstandingBalance
            val newAdvance = allocation.newAdvanceBalance
            val newPaidMonths = allocation.newPaidMonthsCount

            batch.update(
                db.collection("kuriEnrollments").document(enrollment.id),
                mapOf(
                    "totalPaid" to totalPaidNew,
                    "outstandingBalance" to newOutstanding,
                    "advanceBalance" to newAdvance,
                    "paidMonthsCount" to newPaidMonths,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val payPayload = cleanMap(
                mapOf(
                    "receiptNumber" to receiptNo,
                    "groupId" to group.id,
                    "groupName" to group.name,
                    "groupNameMl" to group.nameMl.takeIf { it.isNotBlank() },
                    "enrollmentId" to enrollment.id,
                    "memberId" to enrollment.memberId,
                    "memberName" to enrollment.memberName,
                    "memberNameMl" to enrollment.memberNameMl.takeIf { it.isNotBlank() },
                    "membershipId" to enrollment.membershipId,
                    "linkedUid" to enrollment.linkedUid.takeIf { it.isNotBlank() },
                    "tokenNumber" to enrollment.tokenNumber,
                    "monthNumber" to startMonth,
                    "amount" to amount,
                    "penaltyAmount" to penaltyAmount.takeIf { it > 0L },
                    "paymentMode" to paymentMode,
                    "paymentRef" to paymentRef.trim().takeIf { it.isNotBlank() },
                    "qrPayload" to qrPayload,
                    "receiptFooterSnapshot" to footerSnapshot,
                    "idempotencyKey" to idempotencyKey.takeIf { it.isNotBlank() },
                    "customFields" to customFields.takeIf { it.isNotEmpty() },
                    "verificationStatus" to "verified",
                    "recordedByUid" to uid,
                    "recordedByName" to currentUserName(),
                    "verifiedByUid" to uid,
                    "notes" to notes.trim().takeIf { it.isNotBlank() },
                    "paidAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(payRef, payPayload)

            batch.set(
                db.collection("cashbook").document(),
                cleanMap(
                    mapOf(
                        "entryType" to "KURI_COLLECTION",
                        "category" to "Kuri Installment",
                        "categoryMl" to "കുറി മാസവരി",
                        "amount" to (amount + penaltyAmount),
                        "paymentMode" to paymentMode,
                        "referenceId" to payRef.id,
                        "groupId" to group.id,
                        "description" to "$receiptNo • ${enrollment.memberName} (Token #${enrollment.tokenNumber}, Month $startMonth${if (penaltyAmount > 0) " + ₹$penaltyAmount late fee" else ""})",
                        "recordedByUid" to uid,
                        "recordedByName" to currentUserName(),
                        "entryDate" to FieldValue.serverTimestamp()
                    )
                )
            )

            if (enrollment.linkedUid.isNotBlank()) {
                batch.set(
                    db.collection("notifications").document(),
                    cleanMap(
                        mapOf(
                            "targetUid" to enrollment.linkedUid,
                            "title" to "Payment Receipt $receiptNo",
                            "titleMl" to "രസീത് $receiptNo",
                            "message" to "Received ₹$amount for ${group.name} (Token #${enrollment.tokenNumber}, Month $startMonth).",
                            "messageMl" to "${group.nameMl.ifBlank { group.name }} (ടോക്കൺ #${enrollment.tokenNumber}, മാസം $startMonth) ₹$amount സ്വീകരിച്ചു.",
                            "category" to "PAYMENT_CONFIRM",
                            "groupId" to group.id,
                            "createdByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }

            batch.set(
                db.collection("auditLogs").document(),
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to "RECORD_PAYMENT",
                        "targetCollection" to "payments",
                        "targetId" to payRef.id,
                        "summary" to "Recorded ₹$amount ($paymentMode) receipt $receiptNo for ${enrollment.memberName}",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            batch.commit().await()
            val savedSnap = payRef.get().await()
            val saved = savedSnap.toObject(PaymentTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: PaymentTransaction(
                    id = payRef.id,
                    receiptNumber = receiptNo,
                    groupId = group.id,
                    groupName = group.name,
                    groupNameMl = group.nameMl,
                    enrollmentId = enrollment.id,
                    memberId = enrollment.memberId,
                    memberName = enrollment.memberName,
                    memberNameMl = enrollment.memberNameMl,
                    membershipId = enrollment.membershipId,
                    linkedUid = enrollment.linkedUid,
                    tokenNumber = enrollment.tokenNumber,
                    monthNumber = startMonth,
                    amount = amount,
                    penaltyAmount = penaltyAmount,
                    paymentMode = paymentMode,
                    paymentRef = paymentRef,
                    qrPayload = qrPayload,
                    receiptFooterSnapshot = footerSnapshot,
                    idempotencyKey = idempotencyKey,
                    customFields = customFields,
                    verificationStatus = "verified",
                    recordedByUid = uid,
                    recordedByName = currentUserName(),
                    verifiedByUid = uid,
                    notes = notes
                )
            return Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            return Result.failure(e)
        }
    }

    // Legacy allocation block replaced cleanly above

    // --- MEMBER PAYMENT PROOF SUBMISSION ---
    suspend fun submitMemberPaymentProof(
        enrollment: KuriEnrollment,
        monthNumber: Long,
        amount: Long,
        paymentMode: String,
        paymentRef: String,
        proofBase64: String?,
        notes: String
    ): Result<Unit> {
        val docRef = db.collection("payments").document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            require(paymentMode in listOf("UPI", "BANK")) { "Online proof must be UPI or BANK" }
            require(amount > 0L) { "Amount must be positive" }
            val receiptNo = "PEND-${(System.currentTimeMillis() % 90000L) + 10000L}"

            docRef.set(
                cleanMap(
                    mapOf(
                        "receiptNumber" to receiptNo,
                        "groupId" to enrollment.groupId,
                        "groupName" to enrollment.groupName,
                        "groupNameMl" to enrollment.groupNameMl.takeIf { it.isNotBlank() },
                        "enrollmentId" to enrollment.id,
                        "memberId" to enrollment.memberId,
                        "memberName" to enrollment.memberName,
                        "memberNameMl" to enrollment.memberNameMl.takeIf { it.isNotBlank() },
                        "membershipId" to enrollment.membershipId,
                        "linkedUid" to uid,
                        "tokenNumber" to enrollment.tokenNumber,
                        "monthNumber" to monthNumber,
                        "amount" to amount,
                        "paymentMode" to paymentMode,
                        "paymentRef" to paymentRef.trim().takeIf { it.isNotBlank() },
                        "proofImageBase64" to proofBase64?.takeIf { it.isNotBlank() && it.length <= 180_000 },
                        "verificationStatus" to "pending_verification",
                        "recordedByUid" to uid,
                        "recordedByName" to enrollment.memberName.ifBlank { currentUserName() },
                        "notes" to notes.trim().takeIf { it.isNotBlank() },
                        "paidAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN VERIFY / REJECT PAYMENT PROOF ---
    suspend fun verifyOrRejectPaymentProof(
        payment: PaymentTransaction,
        approve: Boolean,
        group: KuriGroup?,
        enrollment: KuriEnrollment?,
        installments: List<InstallmentSchedule>
    ): Result<Unit> {
        val path = "payments/${payment.id}"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            if (!approve) {
                batch.update(
                    db.collection("payments").document(payment.id),
                    mapOf(
                        "verificationStatus" to "rejected",
                        "verifiedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val finalReceipt = generateReceiptNumber()
                batch.update(
                    db.collection("payments").document(payment.id),
                    mapOf(
                        "receiptNumber" to finalReceipt,
                        "verificationStatus" to "verified",
                        "verifiedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (enrollment != null && group != null) {
                    var remaining = payment.amount
                    var newlyCompleted = 0L
                    val sortedInst = installments
                        .filter { it.enrollmentId == enrollment.id && it.monthNumber >= payment.monthNumber }
                        .sortedBy { it.monthNumber }
                    for (inst in sortedInst) {
                        if (remaining <= 0L) break
                        val needed = max(0L, inst.expectedAmount - inst.paidAmount)
                        if (needed <= 0L) continue
                        val applied = min(remaining, needed)
                        val newPaid = inst.paidAmount + applied
                        val newStatus = if (newPaid >= inst.expectedAmount) "paid" else "partial"
                        if (inst.paidAmount < inst.expectedAmount && newPaid >= inst.expectedAmount) newlyCompleted++
                        batch.update(
                            db.collection("installments").document(inst.id),
                            mapOf(
                                "paidAmount" to newPaid,
                                "status" to newStatus,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        remaining -= applied
                    }
                    batch.update(
                        db.collection("kuriEnrollments").document(enrollment.id),
                        mapOf(
                            "totalPaid" to (enrollment.totalPaid + payment.amount),
                            "outstandingBalance" to max(0L, enrollment.outstandingBalance - payment.amount),
                            "advanceBalance" to (enrollment.advanceBalance + remaining),
                            "paidMonthsCount" to min(group.durationMonths, enrollment.paidMonthsCount + newlyCompleted),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.set(
                    db.collection("cashbook").document(),
                    cleanMap(
                        mapOf(
                            "entryType" to "KURI_COLLECTION",
                            "category" to "Verified Online Payment",
                            "categoryMl" to "ഓൺലൈൻ മാസവരി",
                            "amount" to payment.amount,
                            "paymentMode" to payment.paymentMode,
                            "referenceId" to payment.id,
                            "groupId" to payment.groupId,
                            "description" to "$finalReceipt • Verified ${payment.paymentMode} from ${payment.memberName}",
                            "recordedByUid" to uid,
                            "recordedByName" to currentUserName(),
                            "entryDate" to FieldValue.serverTimestamp()
                        )
                    )
                )
                if (payment.linkedUid.isNotBlank()) {
                    batch.set(
                        db.collection("notifications").document(),
                        cleanMap(
                            mapOf(
                                "targetUid" to payment.linkedUid,
                                "title" to "Payment Verified ($finalReceipt)",
                                "titleMl" to "പേയ്മെന്റ് സ്ഥിരീകരിച്ചു ($finalReceipt)",
                                "message" to "Your ₹${payment.amount} ${payment.paymentMode} payment for ${payment.groupName} is verified.",
                                "messageMl" to "${payment.groupNameMl.ifBlank { payment.groupName }} ₹${payment.amount} പേയ്മെന്റ് സ്ഥിരീകരിച്ചു.",
                                "category" to "PAYMENT_CONFIRM",
                                "groupId" to payment.groupId,
                                "createdByUid" to uid,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }
            batch.set(
                db.collection("auditLogs").document(),
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to if (approve) "VERIFY_PAYMENT" else "REJECT_PAYMENT",
                        "targetCollection" to "payments",
                        "targetId" to payment.id,
                        "summary" to "${if (approve) "Verified" else "Rejected"} ₹${payment.amount} proof from ${payment.memberName}",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- PAYMENT RECONCILIATION / CORRECTION ---
    suspend fun reconcilePayment(
        payment: PaymentTransaction,
        correctedAmount: Long,
        reason: String
    ): Result<Unit> {
        val path = "payments/${payment.id}"
        return try {
            val uid = requireUserId()
            require(correctedAmount > 0L) { "Corrected amount must be positive" }
            val delta = correctedAmount - payment.amount
            val batch = db.batch()
            batch.update(
                db.collection("payments").document(payment.id),
                mapOf(
                    "amount" to correctedAmount,
                    "verificationStatus" to "reconciled",
                    "notes" to reason.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("cashbook").document(),
                cleanMap(
                    mapOf(
                        "entryType" to "RECONCILIATION",
                        "category" to "Payment Correction",
                        "categoryMl" to "തിരുത്തൽ രേഖ",
                        "amount" to delta,
                        "paymentMode" to payment.paymentMode,
                        "referenceId" to payment.id,
                        "groupId" to payment.groupId,
                        "description" to "Adjusted ${payment.receiptNumber} by ₹$delta ($reason)",
                        "recordedByUid" to uid,
                        "recordedByName" to currentUserName(),
                        "entryDate" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.set(
                db.collection("auditLogs").document(),
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to "RECONCILE_PAYMENT",
                        "targetCollection" to "payments",
                        "targetId" to payment.id,
                        "summary" to "Reconciled ${payment.receiptNumber} from ₹${payment.amount} to ₹$correctedAmount: $reason",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- KURI DRAW (NARUKKEDUPPU) & PAYOUT ---
    suspend fun recordKuriDrawWinner(
        group: KuriGroup,
        monthNumber: Long,
        winner: KuriEnrollment,
        prizeAmount: Long,
        scheduledDate: String
    ): Result<Unit> {
        val drawRef = db.collection("kuriDraws").document("${group.id}_m$monthNumber")
        val path = drawRef.path
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.set(
                drawRef,
                cleanMap(
                    mapOf(
                        "groupId" to group.id,
                        "groupName" to group.name,
                        "groupNameMl" to group.nameMl.takeIf { it.isNotBlank() },
                        "monthNumber" to monthNumber,
                        "scheduledDate" to scheduledDate,
                        "winnerEnrollmentId" to winner.id,
                        "winnerMemberId" to winner.memberId,
                        "winnerToken" to winner.tokenNumber,
                        "winnerName" to winner.memberName,
                        "winnerNameMl" to winner.memberNameMl.takeIf { it.isNotBlank() },
                        "prizeAmount" to prizeAmount,
                        "payoutStatus" to "prized_pending_payout",
                        "participantUids" to group.participantUids,
                        "conductedByUid" to uid,
                        "drawDate" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.update(
                db.collection("kuriEnrollments").document(winner.id),
                mapOf(
                    "prizedMonth" to monthNumber,
                    "status" to "prized",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val nextMonth = if (monthNumber >= group.currentMonth && group.currentMonth < group.durationMonths) {
                group.currentMonth + 1L
            } else group.currentMonth
            batch.update(
                db.collection("kuriGroups").document(group.id),
                mapOf(
                    "currentMonth" to nextMonth,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("notifications").document(),
                cleanMap(
                    mapOf(
                        "targetUid" to "ALL",
                        "title" to "${group.name} Draw Winner — Month $monthNumber",
                        "titleMl" to "${group.nameMl.ifBlank { group.name }} നറുക്കെടുപ്പ് ഫലം — മാസം $monthNumber",
                        "message" to "Token #${winner.tokenNumber} (${winner.memberName}) won ₹$prizeAmount.",
                        "messageMl" to "ടോക്കൺ #${winner.tokenNumber} (${winner.memberNameMl.ifBlank { winner.memberName }}) ₹$prizeAmount സമ്മാനാർഹനായി.",
                        "category" to "DRAW_RESULT",
                        "groupId" to group.id,
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.set(
                db.collection("auditLogs").document(),
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to "CONDUCT_DRAW",
                        "targetCollection" to "kuriDraws",
                        "targetId" to drawRef.id,
                        "summary" to "Narukkeduppu Month $monthNumber of ${group.name}: Token #${winner.tokenNumber} (${winner.memberName})",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markDrawPayoutDisbursed(
        draw: KuriDraw,
        payoutMode: String,
        payoutRef: String
    ): Result<Unit> {
        val path = "kuriDraws/${draw.id}"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("kuriDraws").document(draw.id),
                cleanMap(
                    mapOf(
                        "payoutStatus" to "disbursed",
                        "payoutMode" to payoutMode,
                        "payoutReference" to payoutRef.trim().takeIf { it.isNotBlank() },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.set(
                db.collection("cashbook").document(),
                cleanMap(
                    mapOf(
                        "entryType" to "KURI_PAYOUT",
                        "category" to "Kuri Prize Payout",
                        "categoryMl" to "കുറി സമ്മാനത്തുക വിതരണം",
                        "amount" to draw.prizeAmount,
                        "paymentMode" to payoutMode,
                        "referenceId" to draw.id,
                        "groupId" to draw.groupId,
                        "description" to "Payout to Token #${draw.winnerToken ?: 0} (${draw.winnerName}) • ${draw.groupName}",
                        "recordedByUid" to uid,
                        "recordedByName" to currentUserName(),
                        "entryDate" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.set(
                db.collection("auditLogs").document(),
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to "DISBURSE_PAYOUT",
                        "targetCollection" to "kuriDraws",
                        "targetId" to draw.id,
                        "summary" to "Disbursed ₹${draw.prizeAmount} ($payoutMode) to ${draw.winnerName}",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- TEMPLE INCOME & EXPENSE ---
    suspend fun addCashbookEntry(
        entryType: String,
        category: String,
        categoryMl: String,
        amount: Long,
        paymentMode: String,
        description: String
    ): Result<Unit> {
        val docRef = db.collection("cashbook").document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            require(amount > 0L) { "Amount must be positive" }
            val batch = db.batch()
            batch.set(
                docRef,
                cleanMap(
                    mapOf(
                        "entryType" to entryType,
                        "category" to category.trim(),
                        "categoryMl" to categoryMl.trim().takeIf { it.isNotBlank() },
                        "amount" to amount,
                        "paymentMode" to paymentMode,
                        "description" to description.trim(),
                        "recordedByUid" to uid,
                        "recordedByName" to currentUserName(),
                        "entryDate" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.set(
                db.collection("auditLogs").document(),
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to entryType,
                        "targetCollection" to "cashbook",
                        "targetId" to docRef.id,
                        "summary" to "$entryType ₹$amount ($category): $description",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- MAKER-CHECKER DUAL APPROVALS ---
    suspend fun createApprovalRequest(
        requestType: String,
        targetId: String,
        summary: String,
        amount: Long,
        payloadJson: String
    ): Result<String> {
        val docRef = db.collection("approvalRequests").document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.set(
                docRef,
                cleanMap(
                    mapOf(
                        "requestType" to requestType,
                        "targetId" to targetId,
                        "summary" to summary.take(380),
                        "amount" to amount.coerceAtLeast(0L),
                        "payloadJson" to payloadJson.take(3900),
                        "makerUid" to uid,
                        "makerName" to currentUserName(),
                        "status" to "pending_checker",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.set(
                db.collection("auditLogs").document(),
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to "MAKER_SUBMIT_$requestType",
                        "targetCollection" to "approvalRequests",
                        "targetId" to docRef.id,
                        "summary" to "Submitted maker-checker request: $summary",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveApprovalRequest(
        req: ApprovalRequest,
        approve: Boolean,
        decisionNotes: String,
        draws: List<KuriDraw>,
        payments: List<PaymentTransaction>,
        groups: List<KuriGroup>,
        enrollments: List<KuriEnrollment>,
        installments: List<InstallmentSchedule>,
        config: TempleAppConfig
    ): Result<Unit> {
        val path = "approvalRequests/${req.id}"
        return try {
            val uid = requireUserId()
            val newStatus = if (approve) "approved" else "rejected"
            db.collection("approvalRequests").document(req.id)
                .update(
                    cleanMap(
                        mapOf(
                            "status" to newStatus,
                            "checkerUid" to uid,
                            "checkerName" to currentUserName(),
                            "decisionNotes" to decisionNotes.trim().take(380),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
                .await()

            if (approve) {
                val obj = runCatching { JSONObject(req.payloadJson) }.getOrNull()
                when (req.requestType) {
                    "PAYOUT" -> {
                        val draw = draws.find { it.id == req.targetId }
                        if (draw != null && obj != null) {
                            markDrawPayoutDisbursed(draw, obj.optString("payoutMode", "BANK"), obj.optString("payoutRef", ""))
                        }
                    }
                    "RECONCILE" -> {
                        val tx = payments.find { it.id == req.targetId }
                        if (tx != null && obj != null) {
                            reconcilePayment(tx, obj.optLong("correctedAmount", tx.amount), obj.optString("reason", "Checker approved reconciliation"))
                        }
                    }
                    "HIGH_VALUE_PAYMENT" -> {
                        if (obj != null) {
                            val grp = groups.find { it.id == obj.optString("groupId") }
                            val enr = enrollments.find { it.id == obj.optString("enrollmentId") }
                            if (grp != null && enr != null) {
                                recordAdminPayment(
                                    group = grp,
                                    enrollment = enr,
                                    installments = installments,
                                    startMonth = obj.optLong("startMonth", grp.currentMonth),
                                    amount = obj.optLong("amount", req.amount),
                                    paymentMode = obj.optString("paymentMode", "CASH"),
                                    paymentRef = obj.optString("paymentRef", ""),
                                    notes = obj.optString("notes", ""),
                                    penaltyAmount = obj.optLong("penaltyAmount", 0L),
                                    config = config
                                )
                            }
                        }
                    }
                }
            }

            db.collection("auditLogs").document().set(
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to "CHECKER_${newStatus.uppercase()}",
                        "targetCollection" to "approvalRequests",
                        "targetId" to req.id,
                        "summary" to "${if (approve) "Approved" else "Rejected"} maker request ${req.requestType}: ${req.summary}",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun importCashbookFromCsv(drafts: List<CsvCashbookDraft>): Result<Int> {
        val path = "cashbook"
        return try {
            val uid = requireUserId()
            require(drafts.isNotEmpty()) { "No valid cashbook entries in CSV" }
            val limited = drafts.take(150)
            val batch = db.batch()
            limited.forEach { d ->
                batch.set(
                    db.collection("cashbook").document(),
                    cleanMap(
                        mapOf(
                            "entryType" to d.entryType,
                            "category" to d.category,
                            "amount" to d.amount,
                            "paymentMode" to d.paymentMode,
                            "description" to d.description,
                            "recordedByUid" to uid,
                            "recordedByName" to currentUserName(),
                            "entryDate" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            batch.set(
                db.collection("auditLogs").document(),
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to "CSV_IMPORT_CASHBOOK",
                        "targetCollection" to "cashbook",
                        "targetId" to "batch_${limited.size}",
                        "summary" to "Imported ${limited.size} cashbook entries from CSV",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(limited.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- ANNOUNCEMENTS & REMINDERS ---
    suspend fun postNotification(
        targetUid: String,
        title: String,
        titleMl: String,
        message: String,
        messageMl: String,
        category: String,
        groupId: String? = null
    ): Result<Unit> {
        val docRef = db.collection("notifications").document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            docRef.set(
                cleanMap(
                    mapOf(
                        "targetUid" to targetUid,
                        "title" to title.trim(),
                        "titleMl" to titleMl.trim().takeIf { it.isNotBlank() },
                        "message" to message.trim(),
                        "messageMl" to messageMl.trim().takeIf { it.isNotBlank() },
                        "category" to category,
                        "groupId" to groupId?.takeIf { it.isNotBlank() },
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}

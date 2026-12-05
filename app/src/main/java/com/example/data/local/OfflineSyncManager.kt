package com.example.data.local

import android.content.Context
import com.example.data.model.InstallmentSchedule
import com.example.data.model.KuriEnrollment
import com.example.data.model.KuriGroup
import com.example.data.model.TempleAppConfig
import com.example.data.repository.KuriFinanceRepository
import com.example.domain.KuriFinancialEngine
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.util.UUID

class OfflineSyncManager(
    context: Context,
    private val financeRepo: KuriFinanceRepository
) {
    private val appContext = context.applicationContext
    private val dao = OfflineSyncDatabase.getInstance(appContext).offlineSyncDao()

    val mutationsFlow: Flow<List<SyncMutationEntity>> = dao.observeAllMutations()
    val onlineStateFlow: Flow<Boolean> = NetworkConnectivityObserver.observeOnlineState(appContext)

    fun isOnline(): Boolean = NetworkConnectivityObserver.isCurrentlyOnline(appContext)

    suspend fun enqueueOfflinePayment(
        group: KuriGroup,
        enrollment: KuriEnrollment,
        startMonth: Long,
        amount: Long,
        penaltyAmount: Long,
        paymentMode: String,
        paymentRef: String,
        notes: String
    ) {
        val idempotency = "OFF-${UUID.randomUUID().toString().take(12)}"
        val payload = JSONObject().apply {
            put("groupId", group.id)
            put("enrollmentId", enrollment.id)
            put("startMonth", startMonth)
            put("amount", amount)
            put("penaltyAmount", penaltyAmount)
            put("paymentMode", paymentMode)
            put("paymentRef", paymentRef)
            put("notes", notes)
            put("idempotencyKey", idempotency)
        }.toString()

        dao.upsertMutation(
            SyncMutationEntity(
                id = UUID.randomUUID().toString(),
                idempotencyKey = idempotency,
                entityType = "PAYMENT",
                targetDocId = enrollment.id,
                payloadJson = payload,
                summary = "Offline Payment ₹$amount • ${enrollment.memberName} (#${enrollment.tokenNumber})",
                clientBaseVersionMillis = enrollment.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                status = "PENDING"
            )
        )
    }

    suspend fun enqueueOfflineCashbook(
        entryType: String,
        category: String,
        categoryMl: String,
        amount: Long,
        paymentMode: String,
        description: String
    ) {
        val idempotency = "OFF-CB-${UUID.randomUUID().toString().take(10)}"
        val payload = JSONObject().apply {
            put("entryType", entryType)
            put("category", category)
            put("categoryMl", categoryMl)
            put("amount", amount)
            put("paymentMode", paymentMode)
            put("description", description)
        }.toString()

        dao.upsertMutation(
            SyncMutationEntity(
                id = UUID.randomUUID().toString(),
                idempotencyKey = idempotency,
                entityType = "CASHBOOK",
                targetDocId = "new",
                payloadJson = payload,
                summary = "Offline Cashbook ₹$amount • $category",
                clientBaseVersionMillis = 0L,
                status = "PENDING"
            )
        )
    }

    suspend fun syncPendingMutations(
        groups: List<KuriGroup>,
        enrollments: List<KuriEnrollment>,
        installments: List<InstallmentSchedule>,
        config: TempleAppConfig
    ): Pair<Int, Int> {
        val pending = dao.getPendingMutations()
        var syncedCount = 0
        var conflictOrErrorCount = 0

        for (mut in pending) {
            when (mut.entityType) {
                "PAYMENT" -> {
                    val obj = runCatching { JSONObject(mut.payloadJson) }.getOrNull()
                    if (obj == null) {
                        dao.upsertMutation(mut.copy(status = "FAILED", errorMessage = "Invalid payload"))
                        conflictOrErrorCount++
                        continue
                    }
                    val grp = groups.find { it.id == obj.optString("groupId") }
                    val enr = enrollments.find { it.id == obj.optString("enrollmentId") }
                    if (grp == null || enr == null) {
                        dao.upsertMutation(mut.copy(status = "FAILED", errorMessage = "Group or enrollment missing on server"))
                        conflictOrErrorCount++
                        continue
                    }
                    val serverMillis = enr.updatedAt?.toDate()?.time ?: 0L
                    if (KuriFinancialEngine.detectSyncConflict(mut.clientBaseVersionMillis, serverMillis)) {
                        dao.upsertMutation(
                            mut.copy(
                                status = "CONFLICT",
                                serverConflictSummary = "Server passbook updated after offline capture (Server Total Paid: ₹${enr.totalPaid}). Choose Keep Server or Force Apply."
                            )
                        )
                        conflictOrErrorCount++
                        continue
                    }
                    val res = applyPaymentMutation(mut, obj, grp, enr, installments, config)
                    if (res.isSuccess) syncedCount++ else conflictOrErrorCount++
                }

                "CASHBOOK" -> {
                    val obj = runCatching { JSONObject(mut.payloadJson) }.getOrNull()
                    if (obj == null) {
                        dao.upsertMutation(mut.copy(status = "FAILED", errorMessage = "Invalid cashbook payload"))
                        conflictOrErrorCount++
                        continue
                    }
                    val res = financeRepo.addCashbookEntry(
                        entryType = obj.optString("entryType", "TEMPLE_INCOME"),
                        category = obj.optString("category"),
                        categoryMl = obj.optString("categoryMl"),
                        amount = obj.optLong("amount"),
                        paymentMode = obj.optString("paymentMode", "CASH"),
                        description = obj.optString("description")
                    )
                    if (res.isSuccess) {
                        dao.upsertMutation(mut.copy(status = "SYNCED", errorMessage = ""))
                        syncedCount++
                    } else {
                        dao.upsertMutation(mut.copy(status = "FAILED", errorMessage = res.exceptionOrNull()?.message ?: "Sync failed"))
                        conflictOrErrorCount++
                    }
                }
            }
        }
        return syncedCount to conflictOrErrorCount
    }

    suspend fun resolveConflictKeepServer(mutation: SyncMutationEntity) {
        dao.deleteMutation(mutation.id)
    }

    suspend fun resolveConflictForceLocal(
        mutation: SyncMutationEntity,
        groups: List<KuriGroup>,
        enrollments: List<KuriEnrollment>,
        installments: List<InstallmentSchedule>,
        config: TempleAppConfig
    ): Boolean {
        val obj = runCatching { JSONObject(mutation.payloadJson) }.getOrNull() ?: return false
        val grp = groups.find { it.id == obj.optString("groupId") } ?: return false
        val enr = enrollments.find { it.id == obj.optString("enrollmentId") } ?: return false
        return applyPaymentMutation(mutation, obj, grp, enr, installments, config).isSuccess
    }

    suspend fun clearSynced() {
        dao.clearSyncedMutations()
    }

    private suspend fun applyPaymentMutation(
        mut: SyncMutationEntity,
        obj: JSONObject,
        grp: KuriGroup,
        enr: KuriEnrollment,
        installments: List<InstallmentSchedule>,
        config: TempleAppConfig
    ): Result<Unit> {
        val res = financeRepo.recordAdminPayment(
            group = grp,
            enrollment = enr,
            installments = installments,
            startMonth = obj.optLong("startMonth", grp.currentMonth),
            amount = obj.optLong("amount"),
            paymentMode = obj.optString("paymentMode", "CASH"),
            paymentRef = obj.optString("paymentRef"),
            notes = obj.optString("notes"),
            penaltyAmount = obj.optLong("penaltyAmount", 0L),
            idempotencyKey = obj.optString("idempotencyKey", mut.idempotencyKey),
            config = config
        )
        return if (res.isSuccess) {
            dao.upsertMutation(mut.copy(status = "SYNCED", serverConflictSummary = "", errorMessage = ""))
            Result.success(Unit)
        } else {
            val err = res.exceptionOrNull()
            dao.upsertMutation(mut.copy(status = "FAILED", errorMessage = err?.message ?: "Failed"))
            Result.failure(err ?: IllegalStateException("Sync failed"))
        }
    }
}

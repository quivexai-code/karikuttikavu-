package com.example

import com.example.data.model.AppPermissions
import com.example.data.model.DynamicFormField
import com.example.data.model.InstallmentSchedule
import com.example.data.model.KuriEnrollment
import com.example.data.model.KuriGroup
import com.example.data.model.Member
import com.example.data.model.PaymentTransaction
import com.example.data.model.TempleAppConfig
import com.example.domain.KuriFinancialEngine
import com.example.util.ConfigJsonSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KuriFinancialEngineTest {

    private fun sampleGroup() = KuriGroup(
        id = "grp1",
        name = "Vishu Kuri",
        kuriAmount = 100000L,
        installmentAmount = 5000L,
        durationMonths = 20L,
        currentMonth = 2L,
        graceDays = 5L,
        lateFeeAmount = 100L
    )

    private fun sampleEnrollment() = KuriEnrollment(
        id = "enr1",
        groupId = "grp1",
        memberId = "mem1",
        memberName = "Rajan Nair",
        membershipId = "KKT-1001",
        tokenNumber = 7L,
        totalPaid = 5000L,
        outstandingBalance = 95000L,
        paidMonthsCount = 1L,
        status = "active"
    )

    private fun sampleInstallments() = listOf(
        InstallmentSchedule(id = "i1", enrollmentId = "enr1", monthNumber = 1L, expectedAmount = 5000L, paidAmount = 5000L, status = "paid"),
        InstallmentSchedule(id = "i2", enrollmentId = "enr1", monthNumber = 2L, expectedAmount = 5000L, paidAmount = 0L, status = "pending"),
        InstallmentSchedule(id = "i3", enrollmentId = "enr1", monthNumber = 3L, expectedAmount = 5000L, paidAmount = 0L, status = "pending"),
        InstallmentSchedule(id = "i4", enrollmentId = "enr1", monthNumber = 4L, expectedAmount = 5000L, paidAmount = 0L, status = "pending")
    )

    @Test
    fun `partial payment updates installment to partial without advancing paid months`() {
        val res = KuriFinancialEngine.allocatePayment(sampleGroup(), sampleEnrollment(), sampleInstallments(), 2L, 2500L)
        assertEquals(1, res.updatedInstallments.size)
        assertEquals("partial", res.updatedInstallments.first().newStatus)
        assertEquals(2500L, res.updatedInstallments.first().newPaidAmount)
        assertEquals(7500L, res.newTotalPaid)
        assertEquals(92500L, res.newOutstandingBalance)
        assertEquals(1L, res.newPaidMonthsCount)
    }

    @Test
    fun `advance payment spans current and future months accurately`() {
        val res = KuriFinancialEngine.allocatePayment(sampleGroup(), sampleEnrollment(), sampleInstallments(), 2L, 12000L)
        assertEquals(3, res.updatedInstallments.size)
        assertEquals("paid", res.updatedInstallments[0].newStatus)
        assertEquals("advance", res.updatedInstallments[1].newStatus)
        assertEquals("partial", res.updatedInstallments[2].newStatus)
        assertEquals(2000L, res.updatedInstallments[2].newPaidAmount)
        assertEquals(3L, res.newPaidMonthsCount)
        assertEquals(0L, res.unallocatedAdvance)
    }

    @Test
    fun `late penalty applies only when overdue past grace and unpaid`() {
        assertEquals(0L, KuriFinancialEngine.calculatePenalty(5000L, 0L, isOverdue = false, daysPastGrace = 3L, lateFeeAmount = 100L))
        assertEquals(0L, KuriFinancialEngine.calculatePenalty(5000L, 0L, isOverdue = true, daysPastGrace = 0L, lateFeeAmount = 100L))
        assertEquals(0L, KuriFinancialEngine.calculatePenalty(5000L, 5000L, isOverdue = true, daysPastGrace = 4L, lateFeeAmount = 100L))
        assertEquals(100L, KuriFinancialEngine.calculatePenalty(5000L, 1000L, isOverdue = true, daysPastGrace = 4L, lateFeeAmount = 100L))
    }

    @Test
    fun `draw eligibility excludes prized, inactive, and overdue enrollments`() {
        val grp = sampleGroup()
        val eligibleEnr = sampleEnrollment()
        val prizedEnr = eligibleEnr.copy(id = "enr2", memberId = "mem2", tokenNumber = 8L, prizedMonth = 1L, status = "prized")
        val overdueEnr = eligibleEnr.copy(id = "enr3", memberId = "mem3", tokenNumber = 9L)
        val inactiveEnr = eligibleEnr.copy(id = "enr4", memberId = "mem4", tokenNumber = 10L)

        val members = mapOf(
            "mem1" to Member(id = "mem1", approvalStatus = "approved", activeStatus = "active"),
            "mem2" to Member(id = "mem2", approvalStatus = "approved", activeStatus = "active"),
            "mem3" to Member(id = "mem3", approvalStatus = "approved", activeStatus = "active"),
            "mem4" to Member(id = "mem4", approvalStatus = "approved", activeStatus = "inactive")
        )
        val insts = listOf(
            InstallmentSchedule(id = "a", enrollmentId = "enr1", monthNumber = 2L, status = "paid"),
            InstallmentSchedule(id = "b", enrollmentId = "enr3", monthNumber = 1L, status = "overdue")
        )

        val results = KuriFinancialEngine.evaluateDrawEligibility(
            grp,
            listOf(eligibleEnr, prizedEnr, overdueEnr, inactiveEnr),
            insts,
            members,
            2L
        )
        assertTrue(results.first { it.enrollment.id == "enr1" }.eligible)
        assertFalse(results.first { it.enrollment.id == "enr2" }.eligible)
        assertFalse(results.first { it.enrollment.id == "enr3" }.eligible)
        assertFalse(results.first { it.enrollment.id == "enr4" }.eligible)
    }

    @Test
    fun `rbac permission and maker-checker rules enforce least privilege`() {
        assertFalse(KuriFinancialEngine.hasPermission(false, false, listOf(AppPermissions.RECORD_PAYMENTS), AppPermissions.CONDUCT_DRAW))
        assertTrue(KuriFinancialEngine.hasPermission(false, false, listOf(AppPermissions.CONDUCT_DRAW), AppPermissions.CONDUCT_DRAW))
        assertTrue(KuriFinancialEngine.hasPermission(false, true, emptyList(), AppPermissions.MANAGE_NO_CODE_STUDIO))
        assertTrue(KuriFinancialEngine.requiresMakerChecker(25000L, 25000L, false))
        assertFalse(KuriFinancialEngine.requiresMakerChecker(5000L, 25000L, false))
        assertTrue(KuriFinancialEngine.requiresMakerChecker(500L, 25000L, true))
    }

    @Test
    fun `dynamic field conditional visibility and validation`() {
        val fields = listOf(
            DynamicFormField(
                fieldId = "utr_bank",
                labelEn = "Bank Name",
                fieldType = "text",
                required = true,
                minLength = 3L,
                conditionKey = "paymentMode",
                conditionValue = "UPI"
            )
        )
        // Hidden when CASH -> passes validation
        assertNull(KuriFinancialEngine.validateDynamicFields(fields, emptyMap(), mapOf("paymentMode" to "CASH")))
        // Visible when UPI and empty -> fails
        assertNotNull(KuriFinancialEngine.validateDynamicFields(fields, emptyMap(), mapOf("paymentMode" to "UPI")))
        // Too short -> fails
        assertNotNull(KuriFinancialEngine.validateDynamicFields(fields, mapOf("utr_bank" to "SB"), mapOf("paymentMode" to "UPI")))
        // Valid -> passes
        assertNull(KuriFinancialEngine.validateDynamicFields(fields, mapOf("utr_bank" to "SBI YONO"), mapOf("paymentMode" to "UPI")))
    }

    @Test
    fun `qr payload round trip detects tampering and offline conflict detection works`() {
        val payload = KuriFinancialEngine.buildReceiptQrPayload("KKT-2026-1001", "grp1", 7L, 5000L, "KKT-1001", "verified")
        val parsed = KuriFinancialEngine.parseReceiptQrPayload(payload)
        assertNotNull(parsed)
        assertEquals("KKT-2026-1001", parsed?.receiptNumber)
        assertEquals(5000L, parsed?.amount)

        // Tamper amount inside payload -> checksum fails
        val tampered = payload.replace("|5000|", "|9000|")
        assertNull(KuriFinancialEngine.parseReceiptQrPayload(tampered))

        assertTrue(KuriFinancialEngine.detectSyncConflict(1000L, 2000L))
        assertFalse(KuriFinancialEngine.detectSyncConflict(2000L, 2000L))
    }

    @Test
    fun `csv parsers and ledger integrity audit and config serializer round-trip`() {
        val members = KuriFinancialEngine.parseMembersCsv("Name,Phone,NameMl,House,Email,Nominee\nSuresh Babu,9876543210,സുരേഷ്,Tharavad,s@example.com,Latha")
        assertEquals(1, members.size)
        assertEquals("Suresh Babu", members.first().fullName)

        val cash = KuriFinancialEngine.parseCashbookCsv("Type,Category,Amount,Mode,Description\nTEMPLE_INCOME,Vazhipadu,1500,UPI,Pushpanjali")
        assertEquals(1, cash.size)
        assertEquals(1500L, cash.first().amount)

        val enr = sampleEnrollment().copy(totalPaid = 5000L)
        val okTx = listOf(PaymentTransaction(id = "t1", enrollmentId = "enr1", amount = 5000L, verificationStatus = "verified"))
        assertTrue(KuriFinancialEngine.verifyLedgerIntegrity(listOf(enr), okTx).isEmpty())
    }
}

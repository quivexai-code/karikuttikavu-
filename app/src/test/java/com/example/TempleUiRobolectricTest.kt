package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.model.InstallmentSchedule
import com.example.data.model.KuriDraw
import com.example.data.model.KuriGroup
import com.example.data.model.Member
import com.example.data.model.PaymentTransaction
import com.example.data.model.TempleAppConfig
import com.example.data.preferences.AppLanguage
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.CalendarAndEventsScreen
import com.example.ui.screens.SuperAdminStudioScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.TempleKuriTheme
import com.example.util.ConfigJsonSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TempleUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `welcome screen toggles English and Malayalam and invokes continue`() {
        var selectedLang = AppLanguage.EN
        var continued = false

        composeRule.setContent {
            TempleKuriTheme(largeText = true) {
                WelcomeScreen(
                    language = selectedLang,
                    onSelectLanguage = { selectedLang = it },
                    onContinue = { continued = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("welcome_lang_ml").performScrollTo().performClick()
        composeRule.onNodeWithTag("welcome_continue_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(selectedLang == AppLanguage.ML)
        assertTrue(continued)
    }

    @Test
    fun `config json serializer round-trip preserves theme and rules`() {
        val cfg = TempleAppConfig(version = 4L, themePreset = "TEMPLE_EMERALD", makerCheckerThreshold = 30000L)
        val json = ConfigJsonSerializer.toJson(cfg)
        val restored = ConfigJsonSerializer.fromJson(json)
        assertNotNull(restored)
        assertEquals("TEMPLE_EMERALD", restored?.themePreset)
        assertEquals(30000L, restored?.makerCheckerThreshold)
    }

    @Test
    fun `admin dashboard displays bilingual metrics and quick actions`() {
        composeRule.setContent {
            TempleKuriTheme(themePreset = "KERALA_ROYAL") {
                AdminDashboardScreen(
                    language = AppLanguage.EN,
                    config = TempleAppConfig(),
                    onToggleLanguage = {},
                    members = listOf(Member(id = "m1", fullName = "Meera", approvalStatus = "approved")),
                    groups = listOf(KuriGroup(id = "g1", name = "Navaratri Kuri", status = "active", installmentAmount = 2000L)),
                    installments = listOf(InstallmentSchedule(id = "i1", expectedAmount = 2000L, paidAmount = 0L, status = "overdue")),
                    payments = listOf(PaymentTransaction(id = "p1", receiptNumber = "KKT-101", memberName = "Meera", amount = 2000L, verificationStatus = "verified")),
                    onQuickCollect = {},
                    onQuickAddMember = {},
                    onQuickDraw = {},
                    onOpenAnnouncements = {},
                    onSelectReceipt = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dash_collect_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("dash_draw_btn").assertIsDisplayed()
    }

    @Test
    fun `super admin studio shows draft publish, preview, and invite controls`() {
        composeRule.setContent {
            TempleKuriTheme {
                SuperAdminStudioScreen(
                    language = AppLanguage.EN,
                    liveConfig = TempleAppConfig(),
                    draftConfig = TempleAppConfig(),
                    isPreviewingDraft = false,
                    versions = emptyList(),
                    invites = emptyList(),
                    generatedInviteCode = "KKT-TEST99",
                    integrityIssues = emptyList(),
                    offlineMutations = emptyList(),
                    isOnline = true,
                    isBusy = false,
                    onBack = {},
                    onStartDraft = {},
                    onUpdateDraft = {},
                    onDiscardDraft = {},
                    onTogglePreview = {},
                    onPublishDraft = {},
                    onRollback = {},
                    onCreateInvite = { _, _, _, _ -> },
                    onDismissInviteCode = {},
                    onRunIntegrityAudit = {},
                    onSyncOfflineQueue = {},
                    onExportJsonBackup = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_publish_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_preview_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_new_invite_btn").assertIsDisplayed()
        composeRule.onNodeWithText("KKT-TEST99").assertIsDisplayed()
    }

    @Test
    fun `calendar screen displays active kuri collection days and draws`() {
        composeRule.setContent {
            TempleKuriTheme {
                CalendarAndEventsScreen(
                    language = AppLanguage.EN,
                    groups = listOf(KuriGroup(id = "g1", name = "Thrikkarthika Chitty", status = "active", collectionDay = 10L, installmentAmount = 5000L)),
                    draws = listOf(KuriDraw(id = "d1", groupName = "Thrikkarthika Chitty", monthNumber = 1L, scheduledDate = "10th", winnerToken = 3L, payoutStatus = "disbursed")),
                    notifications = emptyList(),
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Thrikkarthika Chitty").assertIsDisplayed()
    }
}

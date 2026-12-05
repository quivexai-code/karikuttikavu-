package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppModules
import com.example.data.model.InstallmentSchedule
import com.example.data.model.KuriGroup
import com.example.data.model.Member
import com.example.data.model.PaymentTransaction
import com.example.data.model.TempleAppConfig
import com.example.data.preferences.AppLanguage
import com.example.localization.AppStrings
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.MetricCard
import com.example.ui.components.MonthlyCollectionChart
import com.example.ui.components.StatusBadge
import com.example.ui.components.TempleHeaderBanner
import com.example.ui.theme.NilavilakkuGold
import com.example.ui.theme.StatusOverdueRed
import com.example.ui.theme.StatusPaidGreen
import com.example.ui.theme.StatusPendingAmber
import com.example.util.Formatters

@Composable
fun AdminDashboardScreen(
    language: AppLanguage,
    config: TempleAppConfig = TempleAppConfig(),
    onToggleLanguage: () -> Unit,
    members: List<Member>,
    groups: List<KuriGroup>,
    installments: List<InstallmentSchedule>,
    payments: List<PaymentTransaction>,
    onQuickCollect: () -> Unit,
    onQuickAddMember: () -> Unit,
    onQuickDraw: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onOpenCalendar: () -> Unit = {},
    onSelectReceipt: (PaymentTransaction) -> Unit
) {
    val activeKuris = groups.filter { it.status == "active" }
    val verifiedPayments = payments.filter { it.verificationStatus == "verified" || it.verificationStatus == "reconciled" }
    val totalCollected = verifiedPayments.sumOf { it.amount }
    val pendingProofsCount = payments.count { it.verificationStatus == "pending_verification" }
    val pendingInstallments = installments.filter { it.status == "pending" || it.status == "partial" }
    val overdueInstallments = installments.filter { it.status == "overdue" }
    val pendingDuesSum = (pendingInstallments + overdueInstallments).sumOf { (it.expectedAmount - it.paidAmount).coerceAtLeast(0L) }
    val pendingApprovals = members.count { it.approvalStatus == "pending" }

    val chartBars = (1L..6L).map { month ->
        val sum = verifiedPayments.filter { it.monthNumber == month }.sumOf { it.amount }
        "M$month" to sum
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            TempleHeaderBanner(
                language = language,
                onToggleLanguage = onToggleLanguage,
                subtitle = if (language == AppLanguage.ML)
                    "${config.templeNameMl} • കമ്മിറ്റി അഡ്മിൻ"
                else
                    "${config.templeNameEn} • Committee Admin"
            )
        }

        config.dashboardWidgetOrder.forEach { widgetId ->
            when (widgetId) {
                "quick_actions" -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onQuickCollect,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("dash_collect_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(AppStrings.resolveLabel("record_payment", AppStrings.recordPayment, config, language), maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = onQuickDraw,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("dash_draw_btn")
                            ) {
                                Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (language == AppLanguage.ML) "നറുക്കെടുപ്പ്" else "Kuri Draw", maxLines = 1)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = onQuickAddMember, modifier = Modifier.weight(1f).height(48.dp)) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(AppStrings.addMember.get(language), maxLines = 1)
                            }
                            FilledTonalButton(onClick = onOpenAnnouncements, modifier = Modifier.weight(1f).height(48.dp)) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (language == AppLanguage.ML) "അറിയിപ്പ്" else "Announce", maxLines = 1)
                            }
                            if (AppModules.CALENDAR_EVENTS in config.enabledModules) {
                                FilledTonalButton(onClick = onOpenCalendar, modifier = Modifier.weight(1f).height(48.dp)) {
                                    Icon(Icons.Rounded.Event, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(AppStrings.navCalendar.get(language), maxLines = 1)
                                }
                            }
                        }
                    }
                }

                "kpi_grid" -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricCard(
                                title = AppStrings.totalMembers.get(language),
                                value = "${members.size} ($pendingApprovals pend.)",
                                icon = Icons.Rounded.Group,
                                modifier = Modifier.weight(1f)
                            )
                            MetricCard(
                                title = AppStrings.activeKuris.get(language),
                                value = "${activeKuris.size}",
                                icon = Icons.Rounded.Savings,
                                accentColor = NilavilakkuGold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricCard(
                                title = AppStrings.totalCollected.get(language),
                                value = Formatters.rupee(totalCollected),
                                icon = Icons.Rounded.AccountBalanceWallet,
                                accentColor = StatusPaidGreen,
                                modifier = Modifier.weight(1f)
                            )
                            MetricCard(
                                title = AppStrings.pendingAmount.get(language),
                                value = Formatters.rupee(pendingDuesSum),
                                icon = Icons.Rounded.PendingActions,
                                accentColor = StatusPendingAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricCard(
                                title = AppStrings.overdueCount.get(language),
                                value = "${overdueInstallments.size}",
                                icon = Icons.Rounded.WarningAmber,
                                accentColor = StatusOverdueRed,
                                modifier = Modifier.weight(1f)
                            )
                            MetricCard(
                                title = if (language == AppLanguage.ML) "സ്ഥിരീകരിക്കാനുള്ളവ" else "Proofs to Verify",
                                value = "$pendingProofsCount",
                                icon = Icons.Rounded.CalendarMonth,
                                accentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                "chart" -> item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = AppStrings.financialOverview.get(language),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (language == AppLanguage.ML) "മാസവരി പിരിവ് (Month 1–6)" else "Installment Collections by Cycle (M1–M6)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            MonthlyCollectionChart(bars = chartBars)
                        }
                    }
                }

                "upcoming" -> {
                    item {
                        Text(
                            text = AppStrings.upcomingCollections.get(language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (activeKuris.isEmpty()) {
                        item {
                            EmptyLedgerState(
                                title = if (language == AppLanguage.ML) "സജീവ കുറി ഗ്രൂപ്പുകൾ ഇല്ല" else "No Active Kuri Groups",
                                subtitle = if (language == AppLanguage.ML) "കുറി & നറുക്ക് ടാബിൽ പുതിയ കുറി ആരംഭിക്കുക." else "Create a Kuri group in Kuris & Draw to begin collections."
                            )
                        }
                    } else {
                        items(activeKuris.take(4), key = { "up_${it.id}" }) { group ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (language == AppLanguage.ML) group.nameMl.ifBlank { group.name } else group.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Month ${group.currentMonth}/${group.durationMonths} • Due Day ${group.collectionDay}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "${Formatters.rupee(group.installmentAmount)}/mo",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                "recent_tx" -> {
                    item {
                        Text(
                            text = AppStrings.recentTransactions.get(language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (payments.isEmpty()) {
                        item {
                            EmptyLedgerState(
                                title = if (language == AppLanguage.ML) "ഇടപാടുകൾ ഒന്നും ഇല്ല" else "No Transactions Yet",
                                subtitle = if (language == AppLanguage.ML) "ആദ്യത്തെ കുറി പിരിവ് രേഖപ്പെടുത്തുക." else "Recorded Cash, UPI, and Bank payments appear here."
                            )
                        }
                    } else {
                        items(payments.take(6), key = { "tx_${it.id}" }) { tx ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { onSelectReceipt(tx) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.memberName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${tx.receiptNumber} • ${tx.groupName} • ${tx.paymentMode}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            Formatters.rupee(tx.amount),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusPaidGreen
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        StatusBadge(status = tx.verificationStatus, language = language)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

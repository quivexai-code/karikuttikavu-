package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.KuriDraw
import com.example.data.model.KuriGroup
import com.example.data.model.NotificationItem
import com.example.data.preferences.AppLanguage
import com.example.localization.AppStrings
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.NilavilakkuGold
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarAndEventsScreen(
    language: AppLanguage,
    groups: List<KuriGroup>,
    draws: List<KuriDraw>,
    notifications: List<NotificationItem>,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val activeGroups = groups.filter { it.status == "active" }.sortedBy { it.collectionDay }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(AppStrings.navCalendar.get(language) + " & Draws") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (language == AppLanguage.ML) "മാസവരി പിരിവ് തീയതികൾ" else "Monthly Collection & Grace Schedule",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (activeGroups.isEmpty()) {
                item {
                    EmptyLedgerState(
                        title = "No Scheduled Collections",
                        subtitle = "Active Kuri group due dates appear on the temple calendar.",
                        icon = Icons.Rounded.CalendarMonth
                    )
                }
            } else {
                items(activeGroups, key = { "cal_g_${it.id}" }) { group ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Event, contentDescription = null, tint = NilavilakkuGold)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (language == AppLanguage.ML) group.nameMl.ifBlank { group.name } else group.name,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Day ${group.collectionDay} every month • Grace ${group.graceDays} days • Cycle M${group.currentMonth}/${group.durationMonths}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = Formatters.rupee(group.installmentAmount),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (language == AppLanguage.ML) "നറുക്കെടുപ്പ് & ക്ഷേത്ര അറിയിപ്പുകൾ" else "Narukkeduppu Draws & Temple Events",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (draws.isEmpty() && notifications.isEmpty()) {
                item {
                    EmptyLedgerState(
                        title = "No Upcoming Draw Events",
                        subtitle = "Scheduled draws and temple festival notices will display here.",
                        icon = Icons.Rounded.Casino
                    )
                }
            } else {
                items(draws.take(10), key = { "cal_d_${it.id}" }) { draw ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, NilavilakkuGold.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${draw.groupName} • Month ${draw.monthNumber}", fontWeight = FontWeight.Bold)
                                Text("Date: ${draw.scheduledDate} • Winner #${draw.winnerToken ?: "-"}", style = MaterialTheme.typography.bodySmall)
                            }
                            StatusBadge(status = draw.payoutStatus, language = language)
                        }
                    }
                }
                items(notifications.take(10), key = { "cal_n_${it.id}" }) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(if (language == AppLanguage.ML && item.titleMl.isNotBlank()) item.titleMl else item.title, fontWeight = FontWeight.Bold)
                            Text(if (language == AppLanguage.ML && item.messageMl.isNotBlank()) item.messageMl else item.message, style = MaterialTheme.typography.bodySmall)
                            Text(Formatters.dateTime(item.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

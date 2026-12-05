package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.InstallmentSchedule
import com.example.data.model.KuriDraw
import com.example.data.model.KuriEnrollment
import com.example.data.model.KuriGroup
import com.example.data.model.Member
import com.example.data.preferences.AppLanguage
import com.example.domain.KuriFinancialEngine
import com.example.localization.AppStrings
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.NilavilakkuGold
import com.example.ui.theme.StatusOverdueRed
import com.example.ui.theme.StatusPaidGreen
import com.example.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NarukkeduppuSection(
    language: AppLanguage,
    groups: List<KuriGroup>,
    members: List<Member>,
    enrollments: List<KuriEnrollment>,
    installments: List<InstallmentSchedule>,
    draws: List<KuriDraw>,
    canConductDraw: Boolean,
    canDisbursePayout: Boolean,
    onRecordDrawWinner: (KuriGroup, Long, KuriEnrollment, Long, String) -> Unit,
    onOpenPayout: (KuriDraw) -> Unit
) {
    var selectedGroupId by remember { mutableStateOf(groups.firstOrNull()?.id) }
    val selectedGroup = remember(groups, selectedGroupId) {
        groups.find { it.id == selectedGroupId } ?: groups.firstOrNull()
    }
    var groupMenuOpen by remember { mutableStateOf(false) }
    var monthInput by remember(selectedGroup?.id) { mutableStateOf((selectedGroup?.currentMonth ?: 1L).toString()) }
    var prizeInput by remember(selectedGroup?.id) { mutableStateOf((selectedGroup?.kuriAmount ?: 0L).toString()) }
    var scheduledDate by remember { mutableStateOf("10th of Month") }
    var showRoster by remember { mutableStateOf(false) }

    var isSpinning by remember { mutableStateOf(false) }
    var previewCandidate by remember { mutableStateOf<KuriEnrollment?>(null) }
    var confirmedCandidate by remember { mutableStateOf<KuriEnrollment?>(null) }
    val scope = rememberCoroutineScope()

    val membersById = remember(members) { members.associateBy { it.id } }
    val targetMonth = monthInput.toLongOrNull() ?: selectedGroup?.currentMonth ?: 1L
    val eligibilityList = remember(selectedGroup?.id, enrollments, installments, membersById, targetMonth) {
        val grp = selectedGroup ?: return@remember emptyList()
        KuriFinancialEngine.evaluateDrawEligibility(grp, enrollments, installments, membersById, targetMonth)
    }
    val eligible = remember(eligibilityList) { eligibilityList.filter { it.eligible }.map { it.enrollment } }
    val highlightScale by animateFloatAsState(
        targetValue = if (confirmedCandidate != null) 1.04f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "winner_scale"
    )

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NilavilakkuGold.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = AppStrings.conductDraw.get(language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (groups.isEmpty()) {
                        Text("Create an active Kuri group and enroll members first.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        ExposedDropdownMenuBox(expanded = groupMenuOpen, onExpandedChange = { groupMenuOpen = it }) {
                            OutlinedTextField(
                                value = selectedGroup?.name ?: "",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Select Kuri Group") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(groupMenuOpen) },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = groupMenuOpen, onDismissRequest = { groupMenuOpen = false }) {
                                groups.forEach { g ->
                                    DropdownMenuItem(
                                        text = { Text("${g.name} (Month ${g.currentMonth})") },
                                        onClick = {
                                            selectedGroupId = g.id
                                            confirmedCandidate = null
                                            previewCandidate = null
                                            groupMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = monthInput,
                                onValueChange = { monthInput = it },
                                label = { Text("Month #") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = prizeInput,
                                onValueChange = { prizeInput = it },
                                label = { Text("Prize ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = scheduledDate,
                            onValueChange = { scheduledDate = it },
                            label = { Text("Scheduled Date") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Eligible Tokens: ${eligible.size} / ${eligibilityList.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(onClick = { showRoster = !showRoster }) {
                                Text(if (showRoster) "Hide Roster" else "Check Eligibility")
                            }
                        }

                        AnimatedVisibility(visible = showRoster) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                eligibilityList.forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "#${item.enrollment.tokenNumber} ${item.enrollment.memberName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = item.reason,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (item.eligible) StatusPaidGreen else StatusOverdueRed
                                        )
                                    }
                                }
                            }
                        }

                        if (canConductDraw) {
                            Button(
                                onClick = {
                                    if (eligible.isNotEmpty() && !isSpinning) {
                                        scope.launch {
                                            isSpinning = true
                                            confirmedCandidate = null
                                            repeat(14) {
                                                previewCandidate = eligible.random()
                                                delay(90)
                                            }
                                            val finalPick = eligible.random()
                                            previewCandidate = finalPick
                                            confirmedCandidate = finalPick
                                            isSpinning = false
                                        }
                                    }
                                },
                                enabled = eligible.isNotEmpty() && !isSpinning,
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("spin_draw_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.Rounded.Casino, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isSpinning) "Drawing Lot..." else AppStrings.conductDraw.get(language))
                            }
                        }

                        AnimatedVisibility(visible = previewCandidate != null) {
                            val candidate = previewCandidate
                            if (candidate != null) {
                                Card(
                                    modifier = Modifier.fillMaxWidth().scale(highlightScale),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                                    border = BorderStroke(1.5.dp, NilavilakkuGold)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = NilavilakkuGold)
                                        Text(
                                            text = "Token #${candidate.tokenNumber} — ${candidate.memberName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (confirmedCandidate != null && selectedGroup != null) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Button(
                                                onClick = {
                                                    val m = monthInput.toLongOrNull() ?: selectedGroup.currentMonth
                                                    val p = prizeInput.toLongOrNull() ?: selectedGroup.kuriAmount
                                                    onRecordDrawWinner(selectedGroup, m, confirmedCandidate!!, p, scheduledDate)
                                                    confirmedCandidate = null
                                                },
                                                modifier = Modifier.fillMaxWidth().testTag("confirm_draw_button")
                                            ) {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(if (language == AppLanguage.ML) "വിജയിയെ സ്ഥിരീകരിക്കുക" else "Confirm & Record Winner")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (language == AppLanguage.ML) "നറുക്കെടുപ്പ് ചരിത്രം" else "Winner History & Payouts",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        if (draws.isEmpty()) {
            item {
                EmptyLedgerState(
                    title = if (language == AppLanguage.ML) "നറുക്കെടുപ്പുകൾ ഒന്നും ഇല്ല" else "No Draws Recorded Yet",
                    subtitle = "Conduct a monthly draw above to record winners and track prize payouts.",
                    icon = Icons.Rounded.EmojiEvents
                )
            }
        } else {
            items(draws, key = { it.id }) { draw ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${draw.groupName} • Month ${draw.monthNumber}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Winner: Token #${draw.winnerToken ?: 0} (${draw.winnerName})", style = MaterialTheme.typography.bodyMedium)
                                Text("Prize: ${Formatters.rupee(draw.prizeAmount)}", color = StatusPaidGreen, fontWeight = FontWeight.Bold)
                            }
                            StatusBadge(status = draw.payoutStatus, language = language)
                        }
                        if (draw.payoutStatus != "disbursed" && canDisbursePayout) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(onClick = { onOpenPayout(draw) }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (language == AppLanguage.ML) "സമ്മാനത്തുക വിതരണം രേഖപ്പെടുത്തുക" else "Mark Prize Payout Disbursed")
                            }
                        } else if (draw.payoutReference.isNotBlank()) {
                            Text("Paid via ${draw.payoutMode} (${draw.payoutReference})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

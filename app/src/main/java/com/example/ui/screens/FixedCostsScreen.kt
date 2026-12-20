package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.BudgetCalculator
import com.example.domain.model.FixedCost
import com.example.domain.util.CurrencyFormatter
import com.example.ui.KasStabilUiState
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.LedgerCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SidebarMenuButton
import com.example.ui.theme.KasStabilThemeTokens
import com.example.ui.theme.MoneyBodyStyle
import com.example.ui.theme.MoneyHeroStyle
import com.example.ui.theme.MoneySmallStyle
import kotlin.math.roundToInt

@Composable
fun FixedCostsScreen(
    uiState: KasStabilUiState,
    onOpenMenu: () -> Unit,
    onSaveFixedCost: (existingId: String?, name: String, monthlyAmount: Long) -> Unit,
    onDeleteFixedCost: (String) -> Unit,
    onUpdateBufferTargetDays: (Int) -> Unit,
    onUpdateBufferPercent: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = uiState.snapshot
    val ledger = KasStabilThemeTokens.ledger

    var showDialog by remember { mutableStateOf(false) }
    var editingCost by remember { mutableStateOf<FixedCost?>(null) }

    val animatedProgress by animateFloatAsState(
        targetValue = snapshot.bufferProgressFraction,
        animationSpec = spring(stiffness = 260f, dampingRatio = 0.85f),
        label = "fixed_buffer_progress"
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SidebarMenuButton(
                        dueDebtBadgeCount = uiState.dueDebtBadgeCount,
                        onClick = onOpenMenu
                    )
                    Text(
                        text = stringResource(R.string.fixed_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Daily Share Summary Card
            item {
                LedgerCard(
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.fixed_daily_share_label, snapshot.daysInCurrentMonth),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = CurrencyFormatter.formatRupiah(snapshot.dailyFixedCost),
                            style = MoneyHeroStyle,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("fixed_daily_total")
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.fixed_monthly_total_label,
                                CurrencyFormatter.formatRupiah(snapshot.totalMonthlyFixedCost)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Buffer Target Card
            item {
                LedgerCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.buffer_section_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Text(
                            text = stringResource(R.string.buffer_target_days_label, snapshot.bufferTargetDays),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(7, 14, 30, 60).forEach { days ->
                                val selected = snapshot.bufferTargetDays == days
                                FilterChip(
                                    selected = selected,
                                    onClick = { onUpdateBufferTargetDays(days) },
                                    label = { Text("$days hr") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.testTag("buffer_days_chip_$days")
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )

                        if (snapshot.bufferTargetAmount > 0L) {
                            Text(
                                text = stringResource(
                                    R.string.buffer_current_vs_target,
                                    CurrencyFormatter.formatRupiah(snapshot.currentBalance.coerceAtLeast(0L)),
                                    CurrencyFormatter.formatRupiah(snapshot.bufferTargetAmount)
                                ),
                                style = MoneySmallStyle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Text(
                            text = when {
                                snapshot.bufferTargetAmount <= 0L -> stringResource(R.string.buffer_status_no_burn)
                                snapshot.bufferShortfall == 0L -> stringResource(R.string.buffer_status_reached)
                                else -> stringResource(
                                    R.string.buffer_status_need_more,
                                    CurrencyFormatter.formatRupiah(snapshot.bufferShortfall)
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (snapshot.bufferTargetAmount > 0L && snapshot.bufferShortfall == 0L) {
                                ledger.income
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )

                        HorizontalDivider(color = ledger.hairline, thickness = 1.dp)

                        Text(
                            text = stringResource(R.string.buffer_percent_label, uiState.settings.bufferPercent),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Slider(
                            value = uiState.settings.bufferPercent.toFloat(),
                            onValueChange = { onUpdateBufferPercent(it.roundToInt()) },
                            valueRange = 0f..50f,
                            steps = 49,
                            modifier = Modifier.testTag("buffer_percent_slider")
                        )
                    }
                }
            }

            // Fixed Costs List Header
            item {
                SectionHeaderRow(
                    title = stringResource(R.string.fixed_list_title),
                    trailing = {
                        Button(
                            onClick = {
                                editingCost = null
                                showDialog = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_fixed_cost_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.fixed_add_button))
                        }
                    }
                )
            }

            if (uiState.fixedCosts.isEmpty()) {
                item {
                    LedgerCard {
                        EmptyLedgerState(
                            icon = Icons.Rounded.HomeWork,
                            title = stringResource(R.string.fixed_empty_title),
                            subtitle = stringResource(R.string.fixed_empty_subtitle)
                        )
                    }
                }
            } else {
                items(uiState.fixedCosts, key = { it.id }) { item ->
                    val perDay = BudgetCalculator.calculateDailyFixedCost(
                        item.monthlyAmount,
                        snapshot.daysInCurrentMonth
                    )
                    LedgerCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(
                                        R.string.fixed_per_day_format,
                                        CurrencyFormatter.formatRupiah(perDay)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = CurrencyFormatter.formatRupiah(item.monthlyAmount),
                                style = MoneyBodyStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            IconButton(
                                onClick = {
                                    editingCost = item
                                    showDialog = true
                                },
                                modifier = Modifier.testTag("edit_fixed_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = stringResource(R.string.action_edit),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteFixedCost(item.id) },
                                modifier = Modifier.testTag("delete_fixed_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = ledger.expense,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        FixedCostDialog(
            editing = editingCost,
            onDismiss = { showDialog = false },
            onSave = { name, amount ->
                onSaveFixedCost(editingCost?.id, name, amount)
                showDialog = false
            }
        )
    }
}

@Composable
private fun FixedCostDialog(
    editing: FixedCost?,
    onDismiss: () -> Unit,
    onSave: (name: String, monthlyAmount: Long) -> Unit
) {
    var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
    var amountRaw by remember(editing) { mutableStateOf(editing?.monthlyAmount?.toString() ?: "") }
    var nameError by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf(false) }

    val parsedAmount = CurrencyFormatter.parseDigitsToAmount(amountRaw)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (editing == null) R.string.fixed_dialog_add_title else R.string.fixed_dialog_edit_title
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(60)
                        nameError = false
                    },
                    label = { Text(stringResource(R.string.fixed_field_name)) },
                    placeholder = { Text(stringResource(R.string.fixed_field_name_hint)) },
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text(stringResource(R.string.fixed_error_name)) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fixed_name_input")
                )
                OutlinedTextField(
                    value = amountRaw,
                    onValueChange = { input ->
                        amountRaw = input.filter { it.isDigit() }.take(11)
                        amountError = false
                    },
                    label = { Text(stringResource(R.string.fixed_field_monthly)) },
                    prefix = { Text("Rp ") },
                    supportingText = {
                        if (amountError) {
                            Text(stringResource(R.string.fixed_error_amount))
                        } else if (parsedAmount > 0L) {
                            Text(CurrencyFormatter.formatRupiah(parsedAmount))
                        }
                    },
                    isError = amountError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fixed_amount_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val invalidName = name.trim().isEmpty()
                    val invalidAmount = parsedAmount <= 0L
                    nameError = invalidName
                    amountError = invalidAmount
                    if (!invalidName && !invalidAmount) {
                        onSave(name.trim(), parsedAmount)
                    }
                },
                modifier = Modifier.testTag("fixed_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

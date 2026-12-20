package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.BudgetCalculator
import com.example.domain.model.Category
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.domain.util.CurrencyFormatter
import com.example.domain.util.DateUtils
import com.example.ui.theme.IbmPlexMonoFamily
import com.example.ui.theme.KasStabilThemeTokens
import com.example.ui.theme.MoneyMediumStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionBottomSheet(
    editingTransaction: Transaction?,
    allTransactions: List<Transaction>,
    categories: List<Category>,
    todayIso: String,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        existingCreatedAt: String?,
        type: TransactionType,
        amount: Long,
        categoryId: String?,
        note: String,
        dateIso: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current

    var selectedType by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.type ?: TransactionType.EXPENSE)
    }
    var rawDigits by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.amount?.toString() ?: "")
    }
    var selectedCategoryId by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.categoryId)
    }
    var note by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.note ?: "")
    }
    var selectedDate by remember(editingTransaction, todayIso) {
        mutableStateOf(editingTransaction?.date ?: todayIso)
    }
    var showAmountError by remember { mutableStateOf(false) }

    val amountValue = remember(rawDigits) { CurrencyFormatter.parseDigitsToAmount(rawDigits) }
    val ledger = KasStabilThemeTokens.ledger
    val accentColor by animateColorAsState(
        targetValue = if (selectedType == TransactionType.INCOME) ledger.income else ledger.expense,
        animationSpec = tween(180),
        label = "tx_accent"
    )
    val accentContainer by animateColorAsState(
        targetValue = if (selectedType == TransactionType.INCOME) ledger.incomeContainer else ledger.expenseContainer,
        animationSpec = tween(180),
        label = "tx_accent_bg"
    )

    val filteredCategories = remember(categories, selectedType) {
        categories.filter { it.type == selectedType }
    }

    val quickAmounts = remember(allTransactions, selectedType) {
        BudgetCalculator.computeQuickAmounts(allTransactions, selectedType, limit = 4)
    }

    val todayLabel = stringResource(R.string.date_today)
    val yesterdayLabel = stringResource(R.string.date_yesterday)
    val dateDisplay = remember(selectedDate, todayIso, todayLabel, yesterdayLabel) {
        when (selectedDate) {
            todayIso -> "$todayLabel · ${DateUtils.formatShortDate(selectedDate)}"
            DateUtils.addDays(todayIso, -1) -> "$yesterdayLabel · ${DateUtils.formatShortDate(selectedDate)}"
            else -> DateUtils.formatShortDate(selectedDate)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(
                        if (editingTransaction == null) R.string.sheet_title_add else R.string.sheet_title_edit
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Type Toggle
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TypeTogglePill(
                        label = stringResource(R.string.type_expense),
                        selected = selectedType == TransactionType.EXPENSE,
                        activeColor = ledger.expense,
                        activeContainer = MaterialTheme.colorScheme.surface,
                        icon = Icons.Rounded.ArrowUpward,
                        onClick = {
                            selectedType = TransactionType.EXPENSE
                            if (categories.none { it.type == TransactionType.EXPENSE && it.id == selectedCategoryId }) {
                                selectedCategoryId = null
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("type_expense_toggle")
                    )
                    TypeTogglePill(
                        label = stringResource(R.string.type_income),
                        selected = selectedType == TransactionType.INCOME,
                        activeColor = ledger.income,
                        activeContainer = MaterialTheme.colorScheme.surface,
                        icon = Icons.Rounded.ArrowDownward,
                        onClick = {
                            selectedType = TransactionType.INCOME
                            if (categories.none { it.type == TransactionType.INCOME && it.id == selectedCategoryId }) {
                                selectedCategoryId = null
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("type_income_toggle")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Formatted Amount Display
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentContainer,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (showAmountError) ledger.expense else accentColor.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = stringResource(R.string.field_amount),
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor.copy(alpha = 0.85f),
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = CurrencyFormatter.formatRupiah(amountValue),
                        style = MoneyMediumStyle.copy(
                            fontSize = 30.sp,
                            lineHeight = 36.sp,
                            fontFamily = IbmPlexMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("amount_display_text")
                    )
                    if (showAmountError) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.error_amount_zero),
                            style = MaterialTheme.typography.bodySmall,
                            color = ledger.expense,
                            modifier = Modifier.align(Alignment.Start)
                        )
                    }
                }
            }

            // Quick Amounts from user history
            if (quickAmounts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    quickAmounts.forEach { preset ->
                        Surface(
                            onClick = {
                                rawDigits = preset.toString()
                                showAmountError = false
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, ledger.hairline),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("quick_amount_$preset")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = CurrencyFormatter.formatRupiah(preset),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = IbmPlexMonoFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quick Category Chips
            Text(
                text = stringResource(R.string.field_category),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filteredCategories.forEach { category ->
                    val isSelected = selectedCategoryId == category.id
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedCategoryId = if (isSelected) null else category.id
                        },
                        label = {
                            Text(
                                text = category.name,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("category_chip_${category.id}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Date & Note row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(120) },
                    label = { Text(stringResource(R.string.field_note)) },
                    placeholder = { Text(stringResource(R.string.field_note_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("note_input")
                )
                Surface(
                    onClick = {
                        val ymd = DateUtils.parseIso(selectedDate)
                            ?: DateUtils.parseIso(todayIso)
                            ?: DateUtils.parseIso(DateUtils.todayIso())
                            ?: DateUtils.Ymd(2026, 1, 1)
                        DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                selectedDate = DateUtils.formatIso(year, month + 1, dayOfMonth)
                            },
                            ymd.year,
                            ymd.month - 1,
                            ymd.day
                        ).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .height(56.dp)
                        .padding(top = 4.dp)
                        .testTag("date_picker_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = stringResource(R.string.field_date),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (selectedDate == todayIso) {
                                stringResource(R.string.date_today)
                            } else {
                                DateUtils.formatTinyDay(selectedDate)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (selectedDate != todayIso) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = dateDisplay,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Built-in Numeric Keypad (fast one-handed input, no system IME clutter)
            NumericKeypad(
                onDigit = { digit ->
                    showAmountError = false
                    if (rawDigits.length < 11) {
                        rawDigits = if (rawDigits == "0") digit else rawDigits + digit
                    }
                },
                onTripleZero = {
                    showAmountError = false
                    if (rawDigits.isNotEmpty() && rawDigits != "0" && rawDigits.length <= 8) {
                        rawDigits += "000"
                    }
                },
                onBackspace = {
                    if (rawDigits.isNotEmpty()) {
                        rawDigits = rawDigits.dropLast(1)
                    }
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Save button
            Button(
                onClick = {
                    if (amountValue <= 0L) {
                        showAmountError = true
                    } else {
                        val validCatId = selectedCategoryId?.takeIf { id ->
                            filteredCategories.any { it.id == id }
                        }
                        onSave(
                            editingTransaction?.id,
                            editingTransaction?.createdAt,
                            selectedType,
                            amountValue,
                            validCatId,
                            note,
                            selectedDate
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_transaction_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_save),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun TypeTogglePill(
    label: String,
    selected: Boolean,
    activeColor: Color,
    activeContainer: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) activeContainer else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, activeColor.copy(alpha = 0.35f)) else null,
        modifier = modifier.height(48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun NumericKeypad(
    onDigit: (String) -> Unit,
    onTripleZero: () -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9")
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { digit ->
                    KeypadButton(
                        label = digit,
                        onClick = { onDigit(digit) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("keypad_$digit")
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            KeypadButton(
                label = stringResource(R.string.keypad_triple_zero),
                onClick = onTripleZero,
                modifier = Modifier
                    .weight(1f)
                    .testTag("keypad_000")
            )
            KeypadButton(
                label = "0",
                onClick = { onDigit("0") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("keypad_0")
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable(onClick = onBackspace)
                    .testTag("keypad_backspace")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = stringResource(R.string.keypad_backspace),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun KeypadButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, KasStabilThemeTokens.ledger.hairline),
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = IbmPlexMonoFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

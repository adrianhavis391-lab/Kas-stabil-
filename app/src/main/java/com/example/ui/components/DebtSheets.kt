package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.DebtTransactionSync
import com.example.domain.PaymentValidationError
import com.example.domain.PaymentValidationResult
import com.example.domain.model.DebtKind
import com.example.domain.model.DebtPayment
import com.example.domain.model.DebtRecord
import com.example.domain.util.CurrencyFormatter
import com.example.domain.util.DateUtils
import com.example.ui.theme.KasStabilThemeTokens
import com.example.ui.theme.MoneyMediumStyle

private const val MILLIS_PER_DAY = 86_400_000L

private fun isoToPickerMillis(isoDate: String, fallbackIso: String): Long {
    val epoch = DateUtils.toEpochDay(isoDate)
        ?: DateUtils.toEpochDay(fallbackIso)
        ?: DateUtils.toEpochDay(2026, 1, 1)
    return epoch * MILLIS_PER_DAY
}

private fun pickerMillisToIso(millis: Long, fallbackIso: String): String {
    return DateUtils.isoFromEpochDay(millis / MILLIS_PER_DAY).ifBlank { fallbackIso }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtFormBottomSheet(
    editingDebt: DebtRecord?,
    initialKind: DebtKind,
    todayIso: String,
    onDismiss: () -> Unit,
    onSave: (
        existing: DebtRecord?,
        kind: DebtKind,
        person: String,
        totalAmount: Long,
        createdAtIso: String,
        dueDateIso: String?,
        note: String,
        recordAsTransaction: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ledger = KasStabilThemeTokens.ledger
    val isEdit = editingDebt != null

    var kind by remember(editingDebt, initialKind) { mutableStateOf(editingDebt?.kind ?: initialKind) }
    var person by remember(editingDebt) { mutableStateOf(editingDebt?.person ?: "") }
    var rawAmount by remember(editingDebt) {
        mutableStateOf(if (editingDebt != null && editingDebt.totalAmount > 0L) editingDebt.totalAmount.toString() else "")
    }
    var createdAtIso by remember(editingDebt, todayIso) { mutableStateOf(editingDebt?.createdAt ?: todayIso) }
    var dueDateIso by remember(editingDebt) { mutableStateOf(editingDebt?.dueDate) }
    var note by remember(editingDebt) { mutableStateOf(editingDebt?.note ?: "") }
    var recordAsTx by remember(editingDebt) { mutableStateOf(true) }

    var personError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var showCreatedPicker by remember { mutableStateOf(false) }
    var showDuePicker by remember { mutableStateOf(false) }

    val parsedAmount = CurrencyFormatter.parseDigitsToAmount(rawAmount)
    val errPersonText = stringResource(R.string.debt_error_person)
    val errTotalZero = stringResource(R.string.debt_error_total)
    val errTotalBelowPaid = editingDebt?.let {
        stringResource(R.string.debt_error_total_below_paid, CurrencyFormatter.formatRupiah(it.paidAmount))
    } ?: errTotalZero

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        if (isEdit) R.string.debt_form_edit_title else R.string.debt_form_add_title
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Kind segmented toggle (locked when editing existing record to keep ledger history clean)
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
                    listOf(
                        DebtKind.DEBT to stringResource(R.string.debt_tab_debt),
                        DebtKind.RECEIVABLE to stringResource(R.string.debt_tab_receivable)
                    ).forEach { (option, label) ->
                        val selected = kind == option
                        val accent = if (option == DebtKind.DEBT) ledger.expense else ledger.income
                        Surface(
                            onClick = { if (!isEdit) kind = option },
                            enabled = !isEdit || selected,
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                            border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.45f)) else null,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("debt_kind_${option.wireValue}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = person,
                onValueChange = {
                    person = it.take(50)
                    personError = null
                },
                label = { Text(stringResource(R.string.debt_field_person)) },
                placeholder = { Text(stringResource(R.string.debt_field_person_hint)) },
                isError = personError != null,
                supportingText = personError?.let { { Text(it) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("debt_person_input")
            )

            OutlinedTextField(
                value = rawAmount,
                onValueChange = {
                    rawAmount = it.filter { ch -> ch.isDigit() }.take(12)
                    amountError = null
                },
                label = { Text(stringResource(R.string.debt_field_total)) },
                prefix = { Text("Rp ") },
                isError = amountError != null,
                supportingText = {
                    Text(
                        text = amountError ?: CurrencyFormatter.formatRupiah(parsedAmount),
                        style = if (amountError == null) MoneyMediumStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize) else MaterialTheme.typography.bodySmall
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("debt_amount_input")
            )

            // Created Date & Optional Due Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showCreatedPicker = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("debt_created_date_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = DateUtils.formatShortDate(createdAtIso),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                OutlinedButton(
                    onClick = { showDuePicker = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("debt_due_date_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = dueDateIso?.let { DateUtils.formatShortDate(it) }
                            ?: stringResource(R.string.debt_field_due_pick),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (dueDateIso != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { dueDateIso = null }) {
                        Text(stringResource(R.string.debt_field_due_clear))
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(120) },
                label = { Text(stringResource(R.string.field_note)) },
                singleLine = false,
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("debt_note_input")
            )

            // Record also as transaction toggle (only when creating a new record)
            if (!isEdit) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.debt_field_record_tx),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    if (kind == DebtKind.DEBT) R.string.debt_field_record_tx_debt_desc
                                    else R.string.debt_field_record_tx_receivable_desc
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = recordAsTx,
                            onCheckedChange = { recordAsTx = it },
                            modifier = Modifier.testTag("debt_record_tx_switch")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val cleanPerson = person.trim()
                    var valid = true
                    if (cleanPerson.isEmpty()) {
                        personError = errPersonText
                        valid = false
                    }
                    if (parsedAmount <= 0L) {
                        amountError = errTotalZero
                        valid = false
                    } else if (editingDebt != null && parsedAmount < editingDebt.paidAmount) {
                        amountError = errTotalBelowPaid
                        valid = false
                    }
                    if (valid) {
                        onSave(
                            editingDebt,
                            kind,
                            cleanPerson,
                            parsedAmount,
                            createdAtIso,
                            dueDateIso,
                            note.trim(),
                            recordAsTx
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("debt_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    }

    if (showCreatedPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = isoToPickerMillis(createdAtIso, todayIso)
        )
        DatePickerDialog(
            onDismissRequest = { showCreatedPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            createdAtIso = pickerMillisToIso(it, todayIso)
                        }
                        showCreatedPicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatedPicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showDuePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = isoToPickerMillis(dueDateIso ?: todayIso, todayIso)
        )
        DatePickerDialog(
            onDismissRequest = { showDuePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            dueDateIso = pickerMillisToIso(it, todayIso)
                        }
                        showDuePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDuePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtPaymentDialog(
    debt: DebtRecord,
    editingPayment: DebtPayment?,
    todayIso: String,
    onDismiss: () -> Unit,
    onSave: (amount: Long, dateIso: String, note: String) -> Unit
) {
    val isEdit = editingPayment != null
    val otherPaid = remember(debt, editingPayment) {
        debt.payments.filter { it.id != editingPayment?.id }.sumOf { it.amount }
    }
    val maxAllowed = (debt.totalAmount - otherPaid).coerceAtLeast(0L)

    var rawAmount by remember(editingPayment, maxAllowed) {
        mutableStateOf(
            if (editingPayment != null) editingPayment.amount.toString() else ""
        )
    }
    var dateIso by remember(editingPayment, todayIso) {
        mutableStateOf(editingPayment?.date ?: todayIso)
    }
    var note by remember(editingPayment) {
        mutableStateOf(editingPayment?.note ?: "")
    }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val parsedAmount = CurrencyFormatter.parseDigitsToAmount(rawAmount)
    val errZero = stringResource(R.string.error_amount_zero)
    val errExceeds = stringResource(
        R.string.debt_payment_error_exceeds,
        CurrencyFormatter.formatRupiah(maxAllowed)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (isEdit) R.string.debt_payment_dialog_edit_title
                    else R.string.debt_payment_dialog_add_title
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(
                            if (debt.kind == DebtKind.DEBT) R.string.debt_payment_tx_debt_note
                            else R.string.debt_payment_tx_receivable_note
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = rawAmount,
                    onValueChange = {
                        rawAmount = it.filter { ch -> ch.isDigit() }.take(12)
                        errorText = null
                    },
                    label = { Text(stringResource(R.string.field_amount)) },
                    prefix = { Text("Rp ") },
                    isError = errorText != null,
                    supportingText = {
                        Text(
                            errorText ?: stringResource(
                                R.string.debt_payment_max_hint,
                                CurrencyFormatter.formatRupiah(maxAllowed)
                            )
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_payment_amount_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            rawAmount = maxAllowed.toString()
                            errorText = null
                        },
                        enabled = maxAllowed > 0L,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.debt_status_paid) + " (${CurrencyFormatter.formatRupiah(maxAllowed)})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(DateUtils.formatShortDate(dateIso))
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(100) },
                    label = { Text(stringResource(R.string.field_note)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_payment_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when (val result = DebtTransactionSync.validatePaymentAmount(parsedAmount, debt, editingPayment?.id)) {
                        PaymentValidationResult.Valid -> onSave(parsedAmount, dateIso, note.trim())
                        is PaymentValidationResult.Invalid -> {
                            errorText = if (result.reason == PaymentValidationError.NON_POSITIVE_AMOUNT) {
                                errZero
                            } else {
                                errExceeds
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("debt_payment_save_button")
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

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = isoToPickerMillis(dateIso, todayIso)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            dateIso = pickerMillisToIso(it, todayIso)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
fun DeleteDebtDialog(
    debt: DebtRecord,
    onDismiss: () -> Unit,
    onConfirm: (deleteLinkedTransactions: Boolean) -> Unit
) {
    var deleteLinked by remember { mutableStateOf(true) }
    val ledger = KasStabilThemeTokens.ledger

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = ledger.expense
            )
        },
        title = { Text(stringResource(R.string.debt_delete_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.debt_delete_dialog_desc, debt.person),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    onClick = { deleteLinked = !deleteLinked },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = deleteLinked,
                            onCheckedChange = { deleteLinked = it },
                            modifier = Modifier.testTag("debt_delete_linked_checkbox")
                        )
                        Text(
                            text = stringResource(R.string.debt_delete_with_tx_label),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(deleteLinked) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ledger.expense,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("debt_delete_confirm_button")
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

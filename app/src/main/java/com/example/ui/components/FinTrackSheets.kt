package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Account
import com.example.data.AutoRule
import com.example.data.EntryType
import com.example.data.FinTrackConstants
import com.example.data.FormattedDateTimeParts
import com.example.data.SavingsGoal
import com.example.data.Transaction
import com.example.data.entryType
import com.example.data.resolvedTaxTag
import com.example.domain.IndiaSmsParser
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.ui.theme.plumbPressScale
import com.example.ui.theme.rememberPressInteractionSource
import com.example.viewmodel.CategoryBudgetRow
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditTransactionSheet(
    existingTransaction: Transaction?,
    defaultMonthKey: String,
    currencySymbol: String = "₹",
    allExpenseCategories: List<String> = FinTrackConstants.EXPENSE_CATEGORIES,
    accounts: List<Account> = emptyList(),
    recentTemplates: List<Transaction> = emptyList(),
    autoRules: List<AutoRule> = emptyList(),
    showTaxTag: Boolean = true,
    showReimbursable: Boolean = true,
    showRecurring: Boolean = true,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (Transaction) -> Unit,
    onDelete: ((Transaction) -> Unit)? = null,
    onOpenPdfImport: (() -> Unit)? = null,
    onOpenSmsImport: (() -> Unit)? = null,
    onOpenBulkImport: (() -> Unit)? = null
) {
    val c = PlumbTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = existingTransaction != null && existingTransaction.id.isNotBlank()

    val initialType = remember(existingTransaction) {
        existingTransaction?.entryType() ?: EntryType.EXPENSE
    }
    val initialOccurredMillis = remember(existingTransaction, defaultMonthKey) {
        if (existingTransaction != null) {
            existingTransaction.occurredAtMillis
        } else {
            val now = System.currentTimeMillis()
            val curMonth = FinTrackConstants.currentMonthKey()
            if (defaultMonthKey == curMonth) {
                now
            } else {
                val parts = defaultMonthKey.split("-")
                val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
                val month = parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)
                val cal = Calendar.getInstance()
                val safeDay = cal.get(Calendar.DAY_OF_MONTH).coerceAtMost(FinTrackConstants.daysInMonth(defaultMonthKey))
                cal.set(year, month - 1, safeDay)
                cal.timeInMillis
            }
        }
    }
    val initialParts = remember(existingTransaction, initialOccurredMillis) {
        if (existingTransaction != null) {
            FormattedDateTimeParts(
                monthKey = existingTransaction.monthKey,
                dateLabel = existingTransaction.dateLabel,
                timeLabel = existingTransaction.timeLabel
            )
        } else {
            FinTrackConstants.formatDateTimeParts(initialOccurredMillis)
        }
    }

    var entryType by remember(existingTransaction) { mutableStateOf(initialType) }
    var merchant by remember(existingTransaction) { mutableStateOf(existingTransaction?.merchant ?: "") }
    var amountText by remember(existingTransaction) {
        mutableStateOf(
            if (existingTransaction != null) String.format(Locale.US, "%.2f", existingTransaction.amount) else ""
        )
    }
    var category by remember(existingTransaction) {
        mutableStateOf(
            existingTransaction?.category ?: when (initialType) {
                EntryType.INCOME -> FinTrackConstants.INCOME_CATEGORIES.first()
                EntryType.TRANSFER -> "Transfer"
                EntryType.EXPENSE -> allExpenseCategories.getOrElse(1) { FinTrackConstants.EXPENSE_CATEGORIES[1] }
            }
        )
    }
    var categoryManuallyPicked by remember(existingTransaction) { mutableStateOf(existingTransaction != null) }
    var paymentMethod by remember(existingTransaction) {
        mutableStateOf(existingTransaction?.paymentMethod ?: FinTrackConstants.PAYMENT_METHODS.first())
    }
    var occurredAtMillis by remember(existingTransaction, initialOccurredMillis) {
        mutableStateOf(initialOccurredMillis)
    }
    var monthKey by remember(existingTransaction, initialParts) { mutableStateOf(initialParts.monthKey) }
    var dateLabel by remember(existingTransaction, initialParts) { mutableStateOf(initialParts.dateLabel) }
    var timeLabel by remember(existingTransaction, initialParts) { mutableStateOf(initialParts.timeLabel) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var selectedTaxTag by remember(existingTransaction) {
        mutableStateOf(existingTransaction?.resolvedTaxTag().orEmpty())
    }
    var reimbStatus by remember(existingTransaction) {
        mutableStateOf(existingTransaction?.reimbStatus.orEmpty())
    }
    var fromAccountId by remember(existingTransaction) { mutableStateOf(existingTransaction?.fromAccountId) }
    var toAccountId by remember(existingTransaction) { mutableStateOf(existingTransaction?.toAccountId) }
    var recurring by remember(existingTransaction) {
        mutableStateOf(existingTransaction?.recurring ?: false)
    }
    var note by remember(existingTransaction) { mutableStateOf(existingTransaction?.note ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val availableCategories = when (entryType) {
        EntryType.EXPENSE -> allExpenseCategories
        EntryType.INCOME -> FinTrackConstants.INCOME_CATEGORIES
        EntryType.TRANSFER -> listOf("Transfer")
    }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = if (isEditing) "Edit entry" else "Add entry",
                    onClose = onDismiss
                )
            },
            footer = {
                if (validationError != null) {
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = c.bad
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isEditing && onDelete != null) {
                        val existing = existingTransaction
                        OutlinedButton(
                            onClick = { onDelete(existing) },
                            enabled = !isSaving,
                            shape = PlumbRadius.ControlShape,
                            border = BorderStroke(PlumbDimens.Border, c.bad),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = c.bad),
                            modifier = Modifier
                                .height(PlumbDimens.ButtonHeight)
                                .testTag("delete_txn_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete entry",
                                modifier = Modifier.size(PlumbIcon.Md)
                            )
                        }
                    }

                    val saveText = when {
                        isEditing -> "Save changes"
                        entryType == EntryType.INCOME -> "Save income"
                        entryType == EntryType.TRANSFER -> "Save transfer"
                        else -> "Save expense"
                    }
                    Button(
                        onClick = {
                            val trimmedMerchant = merchant.trim()
                            val parsedAmount = amountText.toDoubleOrNull()
                            when {
                                parsedAmount == null || parsedAmount <= 0.0 || parsedAmount > 10_000_000.0 -> {
                                    validationError = "Enter an amount greater than ${currencySymbol}0."
                                }
                                trimmedMerchant.isEmpty() -> {
                                    validationError = "Enter a merchant or description."
                                }
                                else -> {
                                    val hasTax = selectedTaxTag.isNotBlank()
                                    val resolvedStatus = when (entryType) {
                                        EntryType.INCOME -> "Income"
                                        EntryType.TRANSFER -> "Transfer"
                                        EntryType.EXPENSE -> when {
                                            hasTax -> "$selectedTaxTag / Tax"
                                            recurring -> "Recurring"
                                            else -> "Cleared"
                                        }
                                    }
                                    onSave(
                                        Transaction(
                                            id = existingTransaction?.id ?: "",
                                            userId = existingTransaction?.userId ?: "",
                                            merchant = trimmedMerchant,
                                            amount = parsedAmount,
                                            category = if (entryType == EntryType.TRANSFER) "Transfer" else category,
                                            paymentMethod = paymentMethod,
                                            statusTag = resolvedStatus,
                                            monthKey = monthKey,
                                            dateLabel = dateLabel,
                                            timeLabel = timeLabel,
                                            occurredAtMillis = occurredAtMillis,
                                            taxDeductible = hasTax,
                                            recurring = recurring,
                                            note = note.trim().takeIf { it.isNotEmpty() },
                                            taxTag = selectedTaxTag.takeIf { it.isNotBlank() },
                                            reimbStatus = reimbStatus.takeIf { it.isNotBlank() },
                                            fromAccountId = if (entryType == EntryType.TRANSFER) fromAccountId else existingTransaction?.fromAccountId,
                                            toAccountId = if (entryType == EntryType.TRANSFER) toAccountId else existingTransaction?.toAccountId,
                                            refNumber = existingTransaction?.refNumber,
                                            importSource = existingTransaction?.importSource,
                                            importPage = existingTransaction?.importPage,
                                            importRowIndex = existingTransaction?.importRowIndex,
                                            importRawLine = existingTransaction?.importRawLine
                                        )
                                    )
                                }
                            }
                        },
                        enabled = !isSaving,
                        shape = PlumbRadius.ControlShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.brand,
                            contentColor = c.brandInk
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(PlumbDimens.ButtonHeight)
                            .testTag("save_txn_button")
                    ) {
                        if (isSaving) {
                            PlumbFinanceLoader(
                                variant = PlumbLoaderVariant.RUPEE_COIN,
                                size = PlumbLoaderSize.Inline,
                                tint = c.brandInk,
                                secondaryTint = c.brandInk.copy(alpha = 0.55f),
                                contentDescription = "Saving entry"
                            )
                        } else {
                            Text(saveText, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        ) {
            // Plumb 3-segment Entry Type Switcher (Expense · Income · Transfer)
            PlumbSegmentedControl(
                items = EntryType.entries,
                selectedItem = entryType,
                labelFor = { it.label },
                onSelect = { type ->
                    entryType = type
                    category = when (type) {
                        EntryType.EXPENSE -> if (category in FinTrackConstants.EXPENSE_CATEGORIES) category else FinTrackConstants.EXPENSE_CATEGORIES[1]
                        EntryType.INCOME -> if (category in FinTrackConstants.INCOME_CATEGORIES) category else FinTrackConstants.INCOME_CATEGORIES.first()
                        EntryType.TRANSFER -> "Transfer"
                    }
                },
                itemTestTag = { "entry_type_${it.name.lowercase()}" }
            )

            // Import shortcuts on the + sheet (PDF statement, SMS, CSV/Text)
            if (!isEditing && (onOpenPdfImport != null || onOpenSmsImport != null || onOpenBulkImport != null)) {
                Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)) {
                    SheetLabel("Import from")
                    PlumbChipFlowRow {
                        if (onOpenPdfImport != null) {
                            PlumbChip(
                                label = "Bank statement (PDF)",
                                selected = false,
                                subtle = true,
                                modifier = Modifier.testTag("add_sheet_import_pdf_chip"),
                                onClick = onOpenPdfImport
                            )
                        }
                        if (onOpenSmsImport != null) {
                            PlumbChip(
                                label = "SMS",
                                selected = false,
                                subtle = true,
                                modifier = Modifier.testTag("add_sheet_import_sms_chip"),
                                onClick = onOpenSmsImport
                            )
                        }
                        if (onOpenBulkImport != null) {
                            PlumbChip(
                                label = "CSV / Text",
                                selected = false,
                                subtle = true,
                                modifier = Modifier.testTag("add_sheet_import_csv_chip"),
                                onClick = onOpenBulkImport
                            )
                        }
                    }
                }
            }

            // Quick Fill from Recent Chips (when adding new)
            if (!isEditing && recentTemplates.isNotEmpty()) {
                val templates = remember(recentTemplates) {
                    recentTemplates.distinctBy { it.merchant.lowercase(Locale.US) }.take(5)
                }
                PlumbChipFlowRow {
                    templates.forEach { tpl ->
                        PlumbChip(
                            label = "${tpl.merchant} · ${formatMoneyDisplay(tpl.amount, currencySymbol)}",
                            selected = false,
                            subtle = true,
                            onClick = {
                                entryType = tpl.entryType()
                                merchant = tpl.merchant
                                amountText = String.format(Locale.US, "%.0f", tpl.amount)
                                category = tpl.category
                                categoryManuallyPicked = true
                                paymentMethod = tpl.paymentMethod
                            }
                        )
                    }
                }
            }

            // Amount Input (Plumb .money.big with tabular numerals)
            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    val cleaned = raw.filter { it.isDigit() || it == '.' }
                    if (cleaned.count { it == '.' } <= 1) {
                        amountText = cleaned.take(12)
                        validationError = null
                    }
                },
                label = { Text("Amount ($currencySymbol)") },
                placeholder = { Text("0.00") },
                prefix = {
                    Text(
                        text = "$currencySymbol ",
                        style = MaterialTheme.typography.titleLarge,
                        color = c.inkSecondary
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.displaySmall,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = plumbOutlinedTextFieldColors(),
                shape = PlumbRadius.ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("txn_amount_input")
            )

            // Amount Nudges (+₹50, +₹100, +₹500, +₹1,000)
            PlumbChipFlowRow {
                listOf(50.0, 100.0, 500.0, 1000.0).forEach { step ->
                    PlumbChip(
                        label = "+${formatMoneyDisplay(step, currencySymbol)}",
                        selected = false,
                        onClick = {
                            val cur = amountText.toDoubleOrNull() ?: 0.0
                            amountText = String.format(Locale.US, "%.0f", cur + step)
                            validationError = null
                        }
                    )
                }
            }

            // Merchant / Title (with Smart Auto-Rule & Keyword Category Suggestion)
            OutlinedTextField(
                value = merchant,
                onValueChange = { next ->
                    merchant = next.take(100)
                    validationError = null
                    if (!categoryManuallyPicked && next.trim().length >= 3 && entryType != EntryType.TRANSFER) {
                        val suggested = IndiaSmsParser.suggestCategory(entryType, next, "", autoRules)
                        if (suggested in availableCategories) {
                            category = suggested
                        }
                    }
                },
                label = {
                    Text(
                        when (entryType) {
                            EntryType.INCOME -> "Source or payer"
                            EntryType.TRANSFER -> "Transfer description"
                            EntryType.EXPENSE -> "Merchant or description"
                        }
                    )
                },
                placeholder = {
                    Text(
                        when (entryType) {
                            EntryType.INCOME -> "e.g. Monthly Salary, Freelance Client"
                            EntryType.TRANSFER -> "e.g. Savings Vault, Credit Card Bill"
                            EntryType.EXPENSE -> "e.g. DMart, Third Wave Coffee, Rent"
                        }
                    )
                },
                singleLine = true,
                colors = plumbOutlinedTextFieldColors(),
                shape = PlumbRadius.ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("txn_merchant_input")
            )

            // Category Chips (Plumb .chips)
            if (availableCategories.size > 1) {
                SheetLabel("Category")
                PlumbChipFlowRow {
                    availableCategories.forEach { cat ->
                        val selected = category.equals(cat, ignoreCase = true)
                        val interaction = rememberPressInteractionSource()
                        Row(
                            modifier = Modifier
                                .plumbPressScale(interaction, pressedScale = 0.96f)
                                .clip(PlumbRadius.PillShape)
                                .background(if (selected) c.brand else c.field)
                                .border(
                                    BorderStroke(PlumbDimens.Border, if (selected) c.brand else c.lineStrong.copy(alpha = 0.55f)),
                                    PlumbRadius.PillShape
                                )
                                .clickable(
                                    interactionSource = interaction,
                                    indication = LocalIndication.current
                                ) {
                                    category = cat
                                    categoryManuallyPicked = true
                                }
                                .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                        ) {
                            if (!selected) {
                                CategoryDot(category = cat, size = 8.dp)
                            }
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) c.brandInk else c.ink,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Payment Method Chips
            SheetLabel("Account / payment method")
            PlumbChipFlowRow {
                FinTrackConstants.PAYMENT_METHODS.forEach { method ->
                    PlumbChip(
                        label = method,
                        selected = paymentMethod == method,
                        onClick = { paymentMethod = method }
                    )
                }
            }

            // Interactive Date & Time Picker Row
            SheetLabel("Date & time")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                val dateInteraction = rememberPressInteractionSource()
                Row(
                    modifier = Modifier
                        .weight(1.25f)
                        .heightIn(min = PlumbDimens.TouchTarget)
                        .plumbPressScale(dateInteraction, pressedScale = 0.98f)
                        .clip(PlumbRadius.ControlShape)
                        .background(c.field)
                        .border(BorderStroke(PlumbDimens.Border, c.lineStrong.copy(alpha = 0.65f)), PlumbRadius.ControlShape)
                        .clickable(
                            interactionSource = dateInteraction,
                            indication = LocalIndication.current
                        ) { showDatePicker = true }
                        .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs)
                        .testTag("txn_date_picker_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = "Select date",
                        tint = c.brand,
                        modifier = Modifier.size(PlumbIcon.Md)
                    )
                    Column {
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = c.ink
                        )
                        Text(
                            text = FinTrackConstants.monthDisplayName(monthKey),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkSecondary
                        )
                    }
                }

                val timeInteraction = rememberPressInteractionSource()
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = PlumbDimens.TouchTarget)
                        .plumbPressScale(timeInteraction, pressedScale = 0.98f)
                        .clip(PlumbRadius.ControlShape)
                        .background(c.field)
                        .border(BorderStroke(PlumbDimens.Border, c.lineStrong.copy(alpha = 0.65f)), PlumbRadius.ControlShape)
                        .clickable(
                            interactionSource = timeInteraction,
                            indication = LocalIndication.current
                        ) { showTimePicker = true }
                        .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs)
                        .testTag("txn_time_picker_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = "Select time",
                        tint = c.brand,
                        modifier = Modifier.size(PlumbIcon.Md)
                    )
                    Column {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = c.ink
                        )
                        Text(
                            text = "Tap to edit",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkSecondary
                        )
                    }
                }
            }

            // Transfer From / To Account Selectors
            if (entryType == EntryType.TRANSFER && accounts.isNotEmpty()) {
                SheetLabel("From account")
                PlumbChipFlowRow {
                    accounts.forEach { a ->
                        val sel = fromAccountId == a.id
                        PlumbChip(
                            label = a.name,
                            selected = sel,
                            onClick = { fromAccountId = if (sel) null else a.id }
                        )
                    }
                }
                SheetLabel("To account")
                PlumbChipFlowRow {
                    accounts.forEach { a ->
                        val sel = toAccountId == a.id
                        PlumbChip(
                            label = a.name,
                            selected = sel,
                            onClick = { toAccountId = if (sel) null else a.id }
                        )
                    }
                }
            }

            // Indian Tax Tag Chips (None, 80C, 80D, NPS, HRA, Business)
            if (entryType == EntryType.EXPENSE && showTaxTag) {
                SheetLabel("Tax tag (Indian FY)")
                PlumbChipFlowRow {
                    (listOf("") + FinTrackConstants.TAX_TAGS).forEach { tag ->
                        PlumbChip(
                            label = if (tag.isEmpty()) "None" else tag,
                            selected = selectedTaxTag.equals(tag, true),
                            onClick = { selectedTaxTag = tag }
                        )
                    }
                }
            }

            // Reimbursable Claim Selector
            if (entryType == EntryType.EXPENSE && showReimbursable) {
                SheetLabel("Reimbursable / office claim")
                PlumbChipFlowRow {
                    listOf("" to "None", "pending" to "Pending claim", "claimed" to "Claimed").forEach { (valKey, lbl) ->
                        PlumbChip(
                            label = lbl,
                            selected = reimbStatus.equals(valKey, true),
                            onClick = { reimbStatus = valKey }
                        )
                    }
                }
            }

            // Recurring Toggle
            if (showRecurring) {
                PlumbCard(
                    modifier = Modifier.fillMaxWidth(),
                    backgroundColor = c.field
                ) {
                    PlumbSwitchRow(
                        title = "Recurring monthly",
                        subtitle = "Pin in Budgets & Subscription Radar",
                        checked = recurring,
                        onCheckedChange = { recurring = it }
                    )
                }
            }

            // Optional Note
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(300) },
                label = { Text("Note (optional)") },
                placeholder = { Text("Receipt ref, memo, or UPI details…") },
                minLines = 2,
                maxLines = 3,
                colors = plumbOutlinedTextFieldColors(),
                shape = PlumbRadius.ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("txn_note_input")
            )

            // Statement Provenance (for transactions imported from a PDF bank statement)
            if (existingTransaction != null &&
                (!existingTransaction.importSource.isNullOrBlank() ||
                    existingTransaction.importPage != null ||
                    !existingTransaction.importRawLine.isNullOrBlank())
            ) {
                PlumbCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("txn_provenance_card"),
                    backgroundColor = c.field
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(PlumbSpace.Md),
                        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                    ) {
                        Text(
                            text = "Statement provenance",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.brand
                        )
                        val locParts = buildList {
                            existingTransaction.importSource?.takeIf { it.isNotBlank() }?.let { add(it) }
                            existingTransaction.importPage?.let { add("Page $it") }
                            existingTransaction.importRowIndex?.let { add("Row $it") }
                        }
                        if (locParts.isNotEmpty()) {
                            Text(
                                text = locParts.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkSecondary
                            )
                        }
                        existingTransaction.importRawLine?.takeIf { it.isNotBlank() }?.let { rawLine ->
                            Text(
                                text = rawLine,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = c.inkSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val localCal = remember(occurredAtMillis) {
            Calendar.getInstance().apply { timeInMillis = occurredAtMillis }
        }
        val initialUtcDateMillis = remember(occurredAtMillis) {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(
                    localCal.get(Calendar.YEAR),
                    localCal.get(Calendar.MONTH),
                    localCal.get(Calendar.DAY_OF_MONTH)
                )
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialUtcDateMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedUtcMillis = datePickerState.selectedDateMillis
                        if (selectedUtcMillis != null) {
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = selectedUtcMillis
                            }
                            val mergedLocal = Calendar.getInstance().apply {
                                timeInMillis = occurredAtMillis
                                set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            }
                            val updatedMillis = mergedLocal.timeInMillis
                            val updatedParts = FinTrackConstants.formatDateTimeParts(updatedMillis)
                            occurredAtMillis = updatedMillis
                            monthKey = updatedParts.monthKey
                            dateLabel = updatedParts.dateLabel
                            timeLabel = updatedParts.timeLabel
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("txn_date_picker_confirm")
                ) {
                    Text("Confirm", color = c.brand, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = c.inkSecondary)
                }
            },
            colors = DatePickerDefaults.colors(containerColor = c.surface)
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = c.surface,
                    titleContentColor = c.ink,
                    headlineContentColor = c.ink,
                    selectedDayContainerColor = c.brand,
                    selectedDayContentColor = c.brandInk,
                    todayContentColor = c.brand,
                    todayDateBorderColor = c.brand
                )
            )
        }
    }

    if (showTimePicker) {
        val localCal = remember(occurredAtMillis) {
            Calendar.getInstance().apply { timeInMillis = occurredAtMillis }
        }
        val timePickerState = rememberTimePickerState(
            initialHour = localCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = localCal.get(Calendar.MINUTE),
            is24Hour = false
        )
        PlumbAlertDialog(
            onDismissRequest = { showTimePicker = false },
            shape = PlumbRadius.CardShape,
            title = {
                Text(
                    text = "Select time",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.ink
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(
                        state = timePickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = c.bg,
                            selectorColor = c.brand,
                            containerColor = c.surface,
                            periodSelectorBorderColor = c.lineStrong,
                            periodSelectorSelectedContainerColor = c.noteBg,
                            periodSelectorSelectedContentColor = c.brand,
                            timeSelectorSelectedContainerColor = c.noteBg,
                            timeSelectorSelectedContentColor = c.brand,
                            timeSelectorUnselectedContainerColor = c.bg,
                            timeSelectorUnselectedContentColor = c.ink
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val mergedLocal = Calendar.getInstance().apply {
                            timeInMillis = occurredAtMillis
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        val updatedMillis = mergedLocal.timeInMillis
                        val updatedParts = FinTrackConstants.formatDateTimeParts(updatedMillis)
                        occurredAtMillis = updatedMillis
                        monthKey = updatedParts.monthKey
                        dateLabel = updatedParts.dateLabel
                        timeLabel = updatedParts.timeLabel
                        showTimePicker = false
                    },
                    modifier = Modifier.testTag("txn_time_picker_confirm")
                ) {
                    Text("Confirm", color = c.brand, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel", color = c.inkSecondary)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthSelectorSheet(
    selectedMonthKey: String,
    monthOptions: List<Pair<String, String>>,
    onSelectMonth: (String) -> Unit,
    onJumpCurrentMonth: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = "Jump to month",
                    trailingContent = {
                        TextButton(
                            onClick = {
                                onJumpCurrentMonth()
                                onDismiss()
                            }
                        ) {
                            Text("This month", color = c.brand, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                )
            }
        ) {
            monthOptions.forEach { (key, label) ->
                val selected = key == selectedMonthKey
                PlumbCard(
                    onClick = {
                        onSelectMonth(key)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    backgroundColor = if (selected) c.noteBg else c.field,
                    borderColor = if (selected) c.brand else c.line
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = PlumbDimens.TouchTarget)
                            .padding(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) c.brand else c.ink
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Selected",
                                tint = c.brand,
                                modifier = Modifier.size(PlumbIcon.Md)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryLimitDialog(
    row: CategoryBudgetRow,
    currencySymbol: String,
    isSaving: Boolean,
    onSaveLimit: (Double?) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    var limitText by remember(row) {
        mutableStateOf(
            if (row.limitAmount != null && row.limitAmount > 0.0) {
                String.format(Locale.US, "%.0f", row.limitAmount)
            } else ""
        )
    }

    PlumbAlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = PlumbRadius.CardShape,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                CategoryDot(category = row.category, size = 12.dp)
                Text(
                    text = "${row.category} limit",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.ink
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
                Text(
                    text = "Set a monthly cap for ${row.category}. Leave empty to remove the limit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.inkSecondary
                )
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() || it == '.' }
                        if (clean.count { it == '.' } <= 1) limitText = clean
                    },
                    label = { Text("Monthly limit ($currencySymbol)") },
                    prefix = { Text("$currencySymbol ", color = c.inkSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = plumbOutlinedTextFieldColors(),
                    shape = PlumbRadius.ControlShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_limit_input")
                )
            }
        },
        confirmButton = {
            PlumbPrimaryButton(
                text = "Save",
                onClick = {
                    val parsed = limitText.toDoubleOrNull()
                    onSaveLimit(if (parsed != null && parsed > 0.0) parsed else null)
                },
                enabled = !isSaving,
                compact = true
            )
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)) {
                if (row.limitAmount != null) {
                    TextButton(
                        onClick = { onSaveLimit(null) },
                        enabled = !isSaving
                    ) {
                        Text("Remove", color = c.bad)
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSaving
                ) {
                    Text("Cancel", color = c.inkSecondary)
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditGoalSheet(
    existingGoal: SavingsGoal?,
    currencySymbol: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (SavingsGoal) -> Unit,
    onDelete: ((SavingsGoal) -> Unit)? = null
) {
    val c = PlumbTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = existingGoal != null
    var name by remember(existingGoal) { mutableStateOf(existingGoal?.name ?: "") }
    var targetText by remember(existingGoal) {
        mutableStateOf(
            if (existingGoal != null) String.format(Locale.US, "%.0f", existingGoal.targetAmount) else ""
        )
    }
    var savedText by remember(existingGoal) {
        mutableStateOf(
            if (existingGoal != null) String.format(Locale.US, "%.0f", existingGoal.savedAmount) else "0"
        )
    }
    var deadline by remember(existingGoal) { mutableStateOf(existingGoal?.deadline ?: "") }
    var monthlyTargetText by remember(existingGoal) {
        mutableStateOf(existingGoal?.monthlyTarget?.let { String.format(Locale.US, "%.0f", it) } ?: "")
    }
    var error by remember { mutableStateOf<String?>(null) }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = if (isEditing) "Edit savings goal" else "New savings goal",
                    onClose = onDismiss
                )
            },
            footer = {
                if (error != null) {
                    Text(text = error ?: "", style = MaterialTheme.typography.bodySmall, color = c.bad)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isEditing && onDelete != null) {
                        val existing = existingGoal
                        OutlinedButton(
                            onClick = { onDelete(existing) },
                            enabled = !isSaving,
                            shape = PlumbRadius.ControlShape,
                            border = BorderStroke(PlumbDimens.Border, c.bad),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = c.bad),
                            modifier = Modifier.height(PlumbDimens.ButtonHeight)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete goal",
                                modifier = Modifier.size(PlumbIcon.Md)
                            )
                        }
                    }
                    PlumbPrimaryButton(
                        text = if (isEditing) "Save goal" else "Create goal",
                        onClick = {
                            val trimmed = name.trim()
                            val target = targetText.toDoubleOrNull()
                            val saved = savedText.toDoubleOrNull() ?: 0.0
                            when {
                                trimmed.isEmpty() -> error = "Please enter a goal name."
                                target == null || target <= 0.0 -> error = "Target must be greater than ${currencySymbol}0."
                                saved < 0.0 -> error = "Saved amount cannot be negative."
                                else -> onSave(
                                    SavingsGoal(
                                        id = existingGoal?.id ?: "",
                                        userId = existingGoal?.userId ?: "",
                                        name = trimmed,
                                        targetAmount = target,
                                        savedAmount = saved,
                                        deadline = deadline.trim().takeIf { it.isNotEmpty() },
                                        monthlyTarget = monthlyTargetText.toDoubleOrNull()?.takeIf { it > 0.0 }
                                    )
                                )
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_goal_button")
                    )
                }
            }
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(80); error = null },
                label = { Text("Goal name") },
                placeholder = { Text("e.g. Emergency Fund, New Laptop, Goa Trip") },
                singleLine = true,
                colors = plumbOutlinedTextFieldColors(),
                shape = PlumbRadius.ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() || it == '.' }
                        if (clean.count { it == '.' } <= 1) { targetText = clean; error = null }
                    },
                    label = { Text("Target ($currencySymbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = plumbOutlinedTextFieldColors(),
                    shape = PlumbRadius.ControlShape,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("goal_target_input")
                )
                OutlinedTextField(
                    value = savedText,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() || it == '.' }
                        if (clean.count { it == '.' } <= 1) { savedText = clean; error = null }
                    },
                    label = { Text("Saved ($currencySymbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = plumbOutlinedTextFieldColors(),
                    shape = PlumbRadius.ControlShape,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("goal_saved_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                OutlinedTextField(
                    value = deadline,
                    onValueChange = { deadline = it.take(20) },
                    label = { Text("Target date (YYYY-MM-DD)") },
                    placeholder = { Text("2027-06-30") },
                    singleLine = true,
                    colors = plumbOutlinedTextFieldColors(),
                    shape = PlumbRadius.ControlShape,
                    modifier = Modifier.weight(1.2f)
                )
                OutlinedTextField(
                    value = monthlyTargetText,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() || it == '.' }
                        if (clean.count { it == '.' } <= 1) monthlyTargetText = clean
                    },
                    label = { Text("Monthly ($currencySymbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = plumbOutlinedTextFieldColors(),
                    shape = PlumbRadius.ControlShape,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun GoalTransferDialog(
    goals: List<SavingsGoal>,
    initialFromGoal: SavingsGoal,
    currencySymbol: String,
    isSaving: Boolean,
    onConfirmTransfer: (SavingsGoal, SavingsGoal, Double) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val destinations = remember(goals, initialFromGoal) { goals.filter { it.id != initialFromGoal.id } }
    var targetGoal by remember(destinations) { mutableStateOf(destinations.firstOrNull()) }
    var amountText by remember { mutableStateOf("") }

    PlumbAlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = PlumbRadius.CardShape,
        title = {
            Text("Transfer from ${initialFromGoal.name}", style = MaterialTheme.typography.titleLarge, color = c.ink)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
                Text(
                    text = "Available: ${formatMoneyDisplay(initialFromGoal.savedAmount, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.inkSecondary
                )
                Text("Destination goal", style = MaterialTheme.typography.labelMedium, color = c.ink)
                PlumbChipFlowRow {
                    destinations.forEach { g ->
                        PlumbChip(
                            label = g.name,
                            selected = targetGoal?.id == g.id,
                            onClick = { targetGoal = g }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Amount ($currencySymbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = plumbOutlinedTextFieldColors(),
                    shape = PlumbRadius.ControlShape,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            PlumbPrimaryButton(
                text = "Transfer",
                onClick = {
                    val dest = targetGoal
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (dest != null && amt > 0.0 && amt <= initialFromGoal.savedAmount) {
                        onConfirmTransfer(initialFromGoal, dest, amt)
                    }
                },
                enabled = !isSaving && targetGoal != null && (amountText.toDoubleOrNull() ?: 0.0).let { it > 0.0 && it <= initialFromGoal.savedAmount },
                compact = true
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.inkSecondary) }
        }
    )
}

@Composable
fun CustomMixDialog(
    initialNeeds: Int,
    initialWants: Int,
    initialSaved: Int,
    isSaving: Boolean,
    onSaveMix: (Int, Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    var needsText by remember { mutableStateOf(initialNeeds.toString()) }
    var wantsText by remember { mutableStateOf(initialWants.toString()) }
    var savedText by remember { mutableStateOf(initialSaved.toString()) }

    val n = needsText.toIntOrNull() ?: 0
    val w = wantsText.toIntOrNull() ?: 0
    val s = savedText.toIntOrNull() ?: 0
    val sum = n + w + s

    PlumbAlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = PlumbRadius.CardShape,
        title = {
            Text("Customize Balance Split", style = MaterialTheme.typography.titleLarge, color = c.ink)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
                PlumbChipFlowRow {
                    listOf(Triple(50, 30, 20), Triple(60, 20, 20), Triple(70, 20, 10)).forEach { (pn, pw, ps) ->
                        PlumbChip(
                            label = "$pn/$pw/$ps",
                            selected = n == pn && w == pw && s == ps,
                            onClick = {
                                needsText = pn.toString()
                                wantsText = pw.toString()
                                savedText = ps.toString()
                            }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)) {
                    OutlinedTextField(
                        value = needsText,
                        onValueChange = { needsText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Needs %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = plumbOutlinedTextFieldColors(),
                        shape = PlumbRadius.ControlShape,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = wantsText,
                        onValueChange = { wantsText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Wants %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = plumbOutlinedTextFieldColors(),
                        shape = PlumbRadius.ControlShape,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = savedText,
                        onValueChange = { savedText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Saved %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = plumbOutlinedTextFieldColors(),
                        shape = PlumbRadius.ControlShape,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = if (sum == 100) "Total: 100% (valid)" else "Total: $sum% (must equal 100%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (sum == 100) c.good else c.bad
                )
            }
        },
        confirmButton = {
            PlumbPrimaryButton(
                text = "Save split",
                onClick = { onSaveMix(n, w, s) },
                enabled = !isSaving && sum == 100,
                compact = true
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.inkSecondary) }
        }
    )
}

@Composable
fun FundGoalDialog(
    goal: SavingsGoal,
    isDeposit: Boolean,
    currencySymbol: String,
    isSaving: Boolean,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    var amountText by remember { mutableStateOf("") }
    val presets = listOf(500.0, 1000.0, 2500.0, 5000.0)

    PlumbAlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = PlumbRadius.CardShape,
        title = {
            Text(
                text = if (isDeposit) "Add money to ${goal.name}" else "Withdraw from ${goal.name}",
                style = MaterialTheme.typography.titleLarge,
                color = c.ink
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
                Text(
                    text = "Current balance: ${formatMoneyDisplay(goal.savedAmount, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.inkSecondary
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() || it == '.' }
                        if (clean.count { it == '.' } <= 1) amountText = clean
                    },
                    label = { Text("Amount ($currencySymbol)") },
                    prefix = { Text("$currencySymbol ", color = c.inkSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = plumbOutlinedTextFieldColors(),
                    shape = PlumbRadius.ControlShape,
                    modifier = Modifier.fillMaxWidth()
                )
                PlumbChipFlowRow {
                    presets.forEach { amt ->
                        PlumbChip(
                            label = "+${formatMoneyDisplay(amt, currencySymbol)}",
                            selected = false,
                            onClick = { amountText = String.format(Locale.US, "%.0f", amt) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            PlumbPrimaryButton(
                text = if (isDeposit) "Add" else "Withdraw",
                onClick = {
                    val parsed = amountText.toDoubleOrNull()
                    if (parsed != null && parsed > 0.0) {
                        onConfirm(if (isDeposit) parsed else -parsed)
                    }
                },
                enabled = !isSaving && (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
                compact = true
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel", color = c.inkSecondary)
            }
        }
    )
}

@Composable
fun DeleteTransactionDialog(
    transaction: Transaction,
    currencySymbol: String = "₹",
    isSaving: Boolean,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    PlumbAlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = PlumbRadius.CardShape,
        title = {
            Text(
                text = "Delete entry?",
                style = MaterialTheme.typography.titleLarge,
                color = c.ink
            )
        },
        text = {
            Text(
                text = "Remove ${transaction.merchant} (${formatMoneyDisplay(transaction.amount, currencySymbol)}) from your ledger? This cannot be undone.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.inkSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = !isSaving,
                shape = PlumbRadius.ControlShape,
                colors = ButtonDefaults.buttonColors(containerColor = c.bad, contentColor = c.badInk),
                modifier = Modifier
                    .height(PlumbDimens.CompactButtonHeight)
                    .testTag("confirm_delete_txn_button")
            ) {
                if (isSaving) {
                    PlumbFinanceLoader(
                        variant = PlumbLoaderVariant.RUPEE_COIN,
                        size = PlumbLoaderSize.Inline,
                        tint = c.badInk,
                        secondaryTint = c.badInk.copy(alpha = 0.55f),
                        contentDescription = "Deleting entry"
                    )
                } else {
                    Text("Delete", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel", color = c.inkSecondary)
            }
        }
    )
}

@Composable
fun ClearSampleDataDialog(
    sampleCount: Int,
    isSaving: Boolean,
    onConfirmClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    PlumbAlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = PlumbRadius.CardShape,
        title = {
            Text(
                text = "Clear sample data?",
                style = MaterialTheme.typography.titleLarge,
                color = c.ink
            )
        },
        text = {
            Text(
                text = "This removes $sampleCount pre-loaded sample items (starter entries, limits, and goals). Any entries, limits, or goals you added yourself will stay untouched.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.inkSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmClear,
                enabled = !isSaving,
                shape = PlumbRadius.ControlShape,
                colors = ButtonDefaults.buttonColors(containerColor = c.bad, contentColor = c.badInk),
                modifier = Modifier
                    .height(PlumbDimens.CompactButtonHeight)
                    .testTag("confirm_clear_sample_button")
            ) {
                if (isSaving) {
                    PlumbFinanceLoader(
                        variant = PlumbLoaderVariant.RUPEE_COIN,
                        size = PlumbLoaderSize.Inline,
                        tint = c.badInk,
                        secondaryTint = c.badInk.copy(alpha = 0.55f),
                        contentDescription = "Clearing sample data"
                    )
                } else {
                    Text("Clear sample data", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel", color = c.inkSecondary)
            }
        }
    )
}

@Composable
internal fun SheetLabel(text: String) {
    val c = PlumbTheme.colors
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = c.ink
    )
}

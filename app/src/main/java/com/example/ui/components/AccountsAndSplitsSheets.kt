package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Account
import com.example.data.AccountKind
import com.example.data.FinTrackConstants
import com.example.data.SplitIou
import com.example.domain.GroupPayer
import com.example.domain.IndiaFinanceEngine
import com.example.domain.IndiaSmsParser
import com.example.domain.QrCodeEncoder
import com.example.domain.SplitSummaryItem
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.viewmodel.FinTrackDashboardData
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsNetWorthSheet(
    data: FinTrackDashboardData,
    privacyBlur: Boolean,
    isSaving: Boolean,
    onSaveAccount: (String?, Account, () -> Unit) -> Unit,
    onDeleteAccount: (Account, () -> Unit) -> Unit,
    onPayCardBill: (Account, Account?, Double, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val currency = data.profile.currencySymbol
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAccountEditor by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var payingCard by remember { mutableStateOf<Account?>(null) }

    val nw = data.netWorth
    val bankAccounts = remember(data.accounts) { data.accounts.filter { it.kind == "bank" || it.kind == "cash" } }
    val urgentAlerts = remember(nw.investmentSummary.alerts) {
        nw.investmentSummary.alerts.filter { it.status == "matured" || it.status == "soon" }
    }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = "Accounts & Net Worth",
                    subtitle = "Banks, FD/RD/PPF/Gold, credit cards & loans",
                    onClose = onDismiss
                )
            },
            footer = {
                PlumbPrimaryButton(
                    text = "Add account / card / investment",
                    leadingIcon = Icons.Outlined.Add,
                    onClick = {
                        editingAccount = null
                        showAccountEditor = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_account_button")
                )
            }
        ) {
            // Net Worth Hero Card
            PlumbCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = PlumbRadius.Card,
                backgroundColor = c.noteBg,
                borderColor = c.noteLine
            ) {
                Column(
                    modifier = Modifier.padding(PlumbSpace.Md),
                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                ) {
                    Text("Net Worth", style = MaterialTheme.typography.labelSmall, color = c.brand)
                    PrivacyAmountText(
                        amount = abs(nw.netWorth),
                        currencySymbol = currency,
                        privacyBlur = privacyBlur,
                        signedPrefix = if (nw.netWorth < 0) "−" else "",
                        style = MaterialTheme.typography.displayMedium,
                        color = if (nw.netWorth >= 0) c.ink else c.bad
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Assets", style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
                            PrivacyAmountText(
                                amount = nw.totalAssets,
                                currencySymbol = currency,
                                privacyBlur = privacyBlur,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.good
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Liabilities", style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
                            PrivacyAmountText(
                                amount = nw.totalLiabilities,
                                currencySymbol = currency,
                                privacyBlur = privacyBlur,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (nw.totalLiabilities > 0) c.bad else c.ink
                            )
                        }
                        if (nw.investmentSummary.goldTotal > 0.0) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Gold Holdings", style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
                                PrivacyAmountText(
                                    amount = nw.investmentSummary.goldTotal,
                                    currencySymbol = currency,
                                    privacyBlur = privacyBlur,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.warn
                                )
                            }
                        }
                    }
                }
            }

            // Maturity Alerts Banner
            if (urgentAlerts.isNotEmpty()) {
                PlumbBanner(isWarn = true) {
                    with(rowScope) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                        ) {
                            Text(
                                text = "Investment maturity alert",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink
                            )
                            urgentAlerts.take(2).forEach { a ->
                                val msg = if (a.status == "matured") {
                                    "${a.name} (${a.subkind}) matured on ${a.maturityDate}"
                                } else {
                                    "${a.name} (${a.subkind}) matures in ${a.daysLeft}d (${a.maturityDate})"
                                }
                                Text(msg, style = MaterialTheme.typography.bodySmall, color = c.inkSecondary)
                            }
                        }
                    }
                }
            }

            // Account Cards
            if (data.accounts.isEmpty()) {
                PlumbEmptyState(
                    icon = Icons.Outlined.CreditCard,
                    title = "",
                    message = "Add your bank accounts, credit cards, FDs, gold, or loans to track net worth & card utilization."
                )
            } else {
                data.accounts.forEach { acct ->
                    val kind = AccountKind.fromKey(acct.kind)
                    val effBal = acct.effectiveBalance()
                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PlumbRadius.Card
                    ) {
                        Column(
                            modifier = Modifier.padding(PlumbSpace.Md),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                                    ) {
                                        Text(
                                            text = acct.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = c.ink
                                        )
                                        PlumbTinyBadge(
                                            text = acct.subkind?.takeIf { it.isNotBlank() } ?: kind.label,
                                            bg = c.noteBg,
                                            border = c.noteLine,
                                            fg = c.brand
                                        )
                                    }
                                    if (kind == AccountKind.INVEST) {
                                        val details = buildList {
                                            acct.interestRate?.let { add("${String.format(Locale.US, "%.1f", it)}% p.a.") }
                                            acct.maturityDate?.takeIf { it.isNotBlank() }?.let { add("Matures $it") }
                                            if (acct.subkind.equals("Gold", true) && (acct.grams ?: 0.0) > 0.0) {
                                                add("${acct.grams}g × ${formatMoneyDisplay(acct.ratePerGram ?: 0.0, currency)}/g")
                                            }
                                        }.joinToString(" · ")
                                        if (details.isNotEmpty()) {
                                            Text(details, style = MaterialTheme.typography.bodySmall, color = c.inkSecondary)
                                        }
                                    }
                                }
                                PrivacyAmountText(
                                    amount = abs(effBal),
                                    currencySymbol = currency,
                                    privacyBlur = privacyBlur,
                                    signedPrefix = if (kind.isLiability && effBal > 0) "−" else "",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (kind.isLiability) c.bad else c.good
                                )
                            }

                            // Credit Card Utilization & Due Day
                            if (kind == AccountKind.CARD) {
                                val stats = IndiaFinanceEngine.calcCardStats(
                                    balance = acct.balance,
                                    creditLimit = acct.creditLimit,
                                    stmtDay = acct.stmtDay,
                                    dueDay = acct.dueDay
                                )
                                if ((acct.creditLimit ?: 0.0) > 0.0) {
                                    val barCol = if (stats.utilPct >= 50.0) c.bad else if (stats.highUtil) c.warnFill else c.brand
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Utilization ${stats.utilPct}% of ${formatMoneyDisplay(acct.creditLimit ?: 0.0, currency, privacyBlur)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (stats.highUtil) c.warn else c.inkSecondary
                                        )
                                        if (stats.dueLabel.isNotBlank()) {
                                            Text(
                                                text = stats.dueLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = when (stats.status) {
                                                    "overdue" -> c.bad
                                                    "soon" -> c.warn
                                                    else -> c.good
                                                }
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(PlumbRadius.PillShape)
                                            .background(c.track)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((stats.utilPct / 100.0).toFloat().coerceIn(0f, 1f))
                                                .height(6.dp)
                                                .clip(PlumbRadius.PillShape)
                                                .background(barCol)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (kind == AccountKind.CARD && acct.balance > 0.0) {
                                    PlumbSecondaryButton(
                                        text = "Pay bill",
                                        leadingIcon = Icons.Outlined.CreditCard,
                                        accent = true,
                                        compact = true,
                                        onClick = { payingCard = acct }
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = {
                                        editingAccount = acct
                                        showAccountEditor = true
                                    },
                                    modifier = Modifier.size(PlumbDimens.TouchTarget)
                                ) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = "Edit account",
                                        tint = c.inkSecondary,
                                        modifier = Modifier.size(PlumbIcon.Md)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteAccount(acct) {} },
                                    modifier = Modifier.size(PlumbDimens.TouchTarget)
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete account",
                                        tint = c.bad,
                                        modifier = Modifier.size(PlumbIcon.Md)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAccountEditor) {
        AddEditAccountDialog(
            existing = editingAccount,
            currency = currency,
            isSaving = isSaving,
            onSave = { acct ->
                onSaveAccount(editingAccount?.id, acct) {
                    showAccountEditor = false
                    editingAccount = null
                }
            },
            onDismiss = {
                showAccountEditor = false
                editingAccount = null
            }
        )
    }

    val cardToPay = payingCard
    if (cardToPay != null) {
        PayCardBillDialog(
            card = cardToPay,
            banks = bankAccounts,
            currency = currency,
            isSaving = isSaving,
            onConfirm = { bank, amt ->
                onPayCardBill(cardToPay, bank, amt) { payingCard = null }
            },
            onDismiss = { payingCard = null }
        )
    }
}

@Composable
private fun AddEditAccountDialog(
    existing: Account?,
    currency: String,
    isSaving: Boolean,
    onSave: (Account) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var kind by remember(existing) { mutableStateOf(AccountKind.fromKey(existing?.kind)) }
    var balanceText by remember(existing) { mutableStateOf(existing?.balance?.let { String.format(Locale.US, "%.0f", it) } ?: "") }
    var creditLimitText by remember(existing) { mutableStateOf(existing?.creditLimit?.let { String.format(Locale.US, "%.0f", it) } ?: "") }
    var stmtDayText by remember(existing) { mutableStateOf(existing?.stmtDay?.toString() ?: "") }
    var dueDayText by remember(existing) { mutableStateOf(existing?.dueDay?.toString() ?: "") }
    var subkind by remember(existing) { mutableStateOf(existing?.subkind ?: "FD") }
    var rateText by remember(existing) { mutableStateOf(existing?.interestRate?.toString() ?: "") }
    var maturityText by remember(existing) { mutableStateOf(existing?.maturityDate ?: "") }
    var gramsText by remember(existing) { mutableStateOf(existing?.grams?.toString() ?: "") }
    var rpgText by remember(existing) { mutableStateOf(existing?.ratePerGram?.toString() ?: "") }

    PlumbAlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = PlumbRadius.CardShape,
        title = {
            Text(
                text = if (existing == null) "Add Account" else "Edit Account",
                style = MaterialTheme.typography.titleLarge,
                color = c.ink
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
            ) {
                PlumbChipFlowRow {
                    AccountKind.entries.forEach { k ->
                        PlumbChip(
                            label = k.label,
                            selected = kind == k,
                            onClick = { kind = k }
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Account name") },
                    placeholder = { Text("e.g. HDFC Savings, SBI FD") },
                    singleLine = true,
                    shape = PlumbRadius.ControlShape,
                    colors = plumbOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { raw -> balanceText = raw.filter { it.isDigit() || it == '.' } },
                    label = { Text(if (kind.isLiability) "Current balance owed ($currency)" else "Current balance ($currency)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = PlumbRadius.ControlShape,
                    colors = plumbOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (kind == AccountKind.CARD) {
                    OutlinedTextField(
                        value = creditLimitText,
                        onValueChange = { creditLimitText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Credit limit ($currency)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = PlumbRadius.ControlShape,
                        colors = plumbOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)) {
                        OutlinedTextField(
                            value = stmtDayText,
                            onValueChange = { stmtDayText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Stmt day (1-31)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = PlumbRadius.ControlShape,
                            colors = plumbOutlinedTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dueDayText,
                            onValueChange = { dueDayText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Due day (1-31)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = PlumbRadius.ControlShape,
                            colors = plumbOutlinedTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (kind == AccountKind.INVEST) {
                    PlumbChipFlowRow {
                        FinTrackConstants.INVEST_SUBKINDS.forEach { sk ->
                            PlumbChip(
                                label = sk,
                                selected = subkind == sk,
                                onClick = { subkind = sk }
                            )
                        }
                    }
                    if (subkind.equals("Gold", true)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)) {
                            OutlinedTextField(
                                value = gramsText,
                                onValueChange = { gramsText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("Grams") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = PlumbRadius.ControlShape,
                                colors = plumbOutlinedTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = rpgText,
                                onValueChange = { rpgText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("Rate / gram") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = PlumbRadius.ControlShape,
                                colors = plumbOutlinedTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)) {
                            OutlinedTextField(
                                value = rateText,
                                onValueChange = { rateText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("Rate % p.a.") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = PlumbRadius.ControlShape,
                                colors = plumbOutlinedTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = maturityText,
                                onValueChange = { maturityText = it.take(10) },
                                label = { Text("Maturity YYYY-MM-DD") },
                                singleLine = true,
                                shape = PlumbRadius.ControlShape,
                                colors = plumbOutlinedTextFieldColors(),
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            PlumbPrimaryButton(
                text = "Save",
                compact = true,
                enabled = !isSaving && name.isNotBlank(),
                onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isNotEmpty()) {
                        val grams = gramsText.toDoubleOrNull()?.takeIf { it > 0.0 }
                        val rpg = rpgText.toDoubleOrNull()?.takeIf { it > 0.0 }
                        val rawBal = balanceText.toDoubleOrNull() ?: 0.0
                        val computedBal = if (kind == AccountKind.INVEST && subkind.equals("Gold", true) && grams != null && rpg != null) {
                            grams * rpg
                        } else rawBal
                        onSave(
                            Account(
                                id = existing?.id ?: "",
                                name = cleanName,
                                kind = kind.key,
                                balance = computedBal,
                                creditLimit = if (kind == AccountKind.CARD) creditLimitText.toDoubleOrNull()?.takeIf { it > 0.0 } else null,
                                stmtDay = if (kind == AccountKind.CARD) stmtDayText.toIntOrNull()?.takeIf { it in 1..31 } else null,
                                dueDay = if (kind == AccountKind.CARD) dueDayText.toIntOrNull()?.takeIf { it in 1..31 } else null,
                                subkind = if (kind == AccountKind.INVEST) subkind else null,
                                interestRate = if (kind == AccountKind.INVEST) rateText.toDoubleOrNull()?.takeIf { it > 0.0 } else null,
                                maturityDate = if (kind == AccountKind.INVEST) maturityText.trim().takeIf { it.isNotEmpty() } else null,
                                grams = if (kind == AccountKind.INVEST && subkind.equals("Gold", true)) grams else null,
                                ratePerGram = if (kind == AccountKind.INVEST && subkind.equals("Gold", true)) rpg else null
                            )
                        )
                    }
                }
            )
        },
        dismissButton = {
            PlumbSecondaryButton(
                text = "Cancel",
                compact = true,
                onClick = onDismiss
            )
        }
    )
}

@Composable
private fun PayCardBillDialog(
    card: Account,
    banks: List<Account>,
    currency: String,
    isSaving: Boolean,
    onConfirm: (Account?, Double) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    var selectedBank by remember(banks) { mutableStateOf(banks.firstOrNull()) }
    var amountText by remember(card) { mutableStateOf(String.format(Locale.US, "%.0f", card.balance)) }

    PlumbAlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = PlumbRadius.CardShape,
        title = {
            Text(
                text = "Pay ${card.name} bill",
                style = MaterialTheme.typography.titleLarge,
                color = c.ink
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
                Text(
                    text = "Creates a self-transfer entry and updates your card & bank balances.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.inkSecondary
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Payment amount ($currency)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = PlumbRadius.ControlShape,
                    colors = plumbOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (banks.isNotEmpty()) {
                    PlumbLabeledChipGroup(label = "Pay from account") {
                        banks.forEach { b ->
                            PlumbChip(
                                label = b.name,
                                selected = selectedBank?.id == b.id,
                                onClick = { selectedBank = b }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            PlumbPrimaryButton(
                text = "Pay now",
                compact = true,
                enabled = !isSaving && (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (amt != null && amt > 0.0) onConfirm(selectedBank, amt)
                }
            )
        },
        dismissButton = {
            PlumbSecondaryButton(
                text = "Cancel",
                compact = true,
                onClick = onDismiss
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitsAndIousSheet(
    data: FinTrackDashboardData,
    privacyBlur: Boolean,
    isSaving: Boolean,
    onAddSplit: (SplitIou, () -> Unit) -> Unit,
    onSaveGroupSplits: (List<SplitIou>, () -> Unit) -> Unit,
    onSettleSplit: (SplitIou, Boolean) -> Unit,
    onUpdateUpiId: (String, () -> Unit) -> Unit,
    onShareWhatsApp: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val currency = data.profile.currencySymbol
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var subTab by remember { mutableIntStateOf(0) } // 0 = Open IOUs, 1 = Quick Split, 2 = Group / Trip
    var qrRequest by remember { mutableStateOf<Triple<Double, String, String>?>(null) } // amount, note, label

    // Open IOU form states
    var who by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf("owed") }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var logSettlementToLedger by remember { mutableStateOf(true) }

    // Quick Equal Splitter states
    var quickBillText by remember { mutableStateOf("") }
    var quickPeopleText by remember { mutableStateOf("2") }
    var quickNote by remember { mutableStateOf("Dinner split") }

    // Group / Trip Splitter states
    val groupPayers = remember {
        mutableStateListOf(
            "You" to "2400",
            "Rohan" to "1200",
            "Meera" to "0"
        )
    }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = "Splits, IOUs & UPI QR",
                    subtitle = "Track shared bills, trip settlements & offline UPI QR",
                    onClose = onDismiss
                )
            }
        ) {
            // Summary Strip
            PlumbCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = PlumbRadius.Card,
                backgroundColor = c.noteBg,
                borderColor = c.noteLine
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(PlumbSpace.Md),
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Owed to you", style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
                        PrivacyAmountText(
                            amount = data.splitsSummary.owedToYou,
                            currencySymbol = currency,
                            privacyBlur = privacyBlur,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.good
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("You owe", style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
                        PrivacyAmountText(
                            amount = data.splitsSummary.youOwe,
                            currencySymbol = currency,
                            privacyBlur = privacyBlur,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.bad
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Net", style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
                        val net = data.splitsSummary.netBalance
                        PrivacyAmountText(
                            amount = abs(net),
                            currencySymbol = currency,
                            privacyBlur = privacyBlur,
                            signedPrefix = if (net > 0) "+" else if (net < 0) "−" else "",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (net >= 0) c.good else c.bad
                        )
                    }
                }
            }

            // Mode switcher
            PlumbSegmentedControl(
                items = listOf(0, 1, 2),
                selectedItem = subTab,
                labelFor = { idx ->
                    when (idx) {
                        0 -> "Open IOUs"
                        1 -> "Quick Split"
                        else -> "Group / Trip"
                    }
                },
                onSelect = { subTab = it }
            )

            when (subTab) {
                0 -> {
                    // Add IOU inline card
                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PlumbRadius.Card
                    ) {
                        Column(
                            modifier = Modifier.padding(PlumbSpace.Md),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                        ) {
                            PlumbSegmentedControl(
                                items = listOf("owed", "owe"),
                                selectedItem = direction,
                                labelFor = { dir -> if (dir == "owed") "They owe me" else "I owe them" },
                                onSelect = { direction = it }
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)) {
                                OutlinedTextField(
                                    value = who,
                                    onValueChange = { who = it.take(40) },
                                    label = { Text("Person") },
                                    singleLine = true,
                                    shape = PlumbRadius.ControlShape,
                                    colors = plumbOutlinedTextFieldColors(),
                                    modifier = Modifier.weight(1.2f)
                                )
                                OutlinedTextField(
                                    value = amountText,
                                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                    label = { Text("Amount ($currency)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = PlumbRadius.ControlShape,
                                    colors = plumbOutlinedTextFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = noteText,
                                onValueChange = { noteText = it.take(100) },
                                label = { Text("Note (optional)") },
                                singleLine = true,
                                shape = PlumbRadius.ControlShape,
                                colors = plumbOutlinedTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            PlumbPrimaryButton(
                                text = "Add Split / IOU",
                                enabled = !isSaving && who.isNotBlank() && (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
                                onClick = {
                                    val amt = amountText.toDoubleOrNull() ?: 0.0
                                    if (who.isNotBlank() && amt > 0.0) {
                                        onAddSplit(
                                            SplitIou(
                                                who = who.trim(),
                                                direction = direction,
                                                amount = amt,
                                                dateStr = IndiaFinanceEngine.todayIsoDate(),
                                                note = noteText.trim().takeIf { it.isNotEmpty() }
                                            )
                                        ) {
                                            who = ""
                                            amountText = ""
                                            noteText = ""
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Settle-to-ledger toggle & WhatsApp share
                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PlumbRadius.Card
                    ) {
                        Column {
                            PlumbSwitchRow(
                                title = "Log settled IOU to ledger",
                                checked = logSettlementToLedger,
                                onCheckedChange = { logSettlementToLedger = it },
                                showDivider = data.splits.isNotEmpty()
                            )
                            if (data.splits.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Sm),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    PlumbSecondaryButton(
                                        text = "WhatsApp",
                                        leadingIcon = Icons.Outlined.Share,
                                        compact = true,
                                        onClick = {
                                            val msg = IndiaFinanceEngine.formatWhatsAppSplits(
                                                splits = data.splits.map { SplitSummaryItem(it.who, it.direction, it.amount, it.note) },
                                                currencySymbol = currency,
                                                upiId = data.profile.upiId
                                            )
                                            onShareWhatsApp(msg)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Active splits list
                    if (data.splits.isEmpty()) {
                        PlumbEmptyState(
                            icon = Icons.Outlined.CheckCircle,
                            title = "All settled!",
                            message = "No open IOUs right now."
                        )
                    } else {
                        data.splits.forEach { sp ->
                            val isOwed = sp.direction == "owed"
                            PlumbCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = PlumbRadius.Card
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(PlumbSpace.Md),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                                    ) {
                                        Text(
                                            text = if (isOwed) "${sp.who} owes you" else "You owe ${sp.who}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = c.ink
                                        )
                                        if (!sp.note.isNullOrBlank()) {
                                            Text(sp.note, style = MaterialTheme.typography.bodySmall, color = c.inkSecondary)
                                        }
                                        PrivacyAmountText(
                                            amount = sp.amount,
                                            currencySymbol = currency,
                                            privacyBlur = privacyBlur,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (isOwed) c.good else c.bad
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isOwed) {
                                            IconButton(
                                                onClick = { qrRequest = Triple(sp.amount, sp.note ?: "Split with ${sp.who}", "Request from ${sp.who}") },
                                                modifier = Modifier.size(PlumbDimens.TouchTarget)
                                            ) {
                                                Icon(
                                                    Icons.Outlined.QrCode2,
                                                    contentDescription = "Show UPI QR",
                                                    tint = c.brand,
                                                    modifier = Modifier.size(PlumbIcon.Lg)
                                                )
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { onSettleSplit(sp, logSettlementToLedger) },
                                            shape = PlumbRadius.ControlShape,
                                            border = BorderStroke(PlumbDimens.Border, c.good),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = c.good),
                                            contentPadding = PaddingValues(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs),
                                            modifier = Modifier.height(PlumbDimens.CompactButtonHeight)
                                        ) {
                                            Icon(
                                                Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(PlumbIcon.Sm)
                                            )
                                            Spacer(modifier = Modifier.width(PlumbSpace.Xxs))
                                            Text("Settled", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Quick Equal Bill Splitter
                    val total = quickBillText.toDoubleOrNull() ?: 0.0
                    val count = (quickPeopleText.toIntOrNull() ?: 2).coerceAtLeast(1)
                    val each = if (total > 0.0) total / count else 0.0

                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PlumbRadius.Card
                    ) {
                        Column(
                            modifier = Modifier.padding(PlumbSpace.Md),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)) {
                                OutlinedTextField(
                                    value = quickBillText,
                                    onValueChange = { quickBillText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                    label = { Text("Total Bill ($currency)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = PlumbRadius.ControlShape,
                                    colors = plumbOutlinedTextFieldColors(),
                                    modifier = Modifier.weight(1.4f)
                                )
                                OutlinedTextField(
                                    value = quickPeopleText,
                                    onValueChange = { quickPeopleText = it.filter(Char::isDigit).take(2) },
                                    label = { Text("People") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = PlumbRadius.ControlShape,
                                    colors = plumbOutlinedTextFieldColors(),
                                    modifier = Modifier.weight(0.8f)
                                )
                            }
                            OutlinedTextField(
                                value = quickNote,
                                onValueChange = { quickNote = it.take(60) },
                                label = { Text("Note for UPI request") },
                                singleLine = true,
                                shape = PlumbRadius.ControlShape,
                                colors = plumbOutlinedTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Each person pays", style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
                                    Text(
                                        text = formatMoneyDisplay(each, currency),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = c.brand
                                    )
                                }
                                PlumbPrimaryButton(
                                    text = "Show UPI QR",
                                    leadingIcon = Icons.Outlined.QrCode2,
                                    enabled = each > 0.0,
                                    compact = true,
                                    onClick = { qrRequest = Triple(each, quickNote.ifBlank { "Bill split" }, "UPI QR · Per person share") }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    // Group / Trip Minimal-Transfers Calculator
                    val settlement = remember(groupPayers.toList()) {
                        IndiaFinanceEngine.computeGroupSettlements(
                            groupPayers.map { (n, amt) -> GroupPayer(n, amt.toDoubleOrNull() ?: 0.0) }
                        )
                    }
                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PlumbRadius.Card
                    ) {
                        Column(
                            modifier = Modifier.padding(PlumbSpace.Md),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                        ) {
                            Text(
                                text = "Trip / Group Payers",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink
                            )
                            groupPayers.forEachIndexed { idx, (pName, pAmt) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = pName,
                                        onValueChange = { groupPayers[idx] = it.take(30) to pAmt },
                                        label = { Text("Name") },
                                        singleLine = true,
                                        shape = PlumbRadius.ControlShape,
                                        colors = plumbOutlinedTextFieldColors(),
                                        modifier = Modifier.weight(1.2f)
                                    )
                                    OutlinedTextField(
                                        value = pAmt,
                                        onValueChange = { raw -> groupPayers[idx] = pName to raw.filter { ch -> ch.isDigit() || ch == '.' } },
                                        label = { Text("Paid ($currency)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = PlumbRadius.ControlShape,
                                        colors = plumbOutlinedTextFieldColors(),
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (groupPayers.size > 2) {
                                        IconButton(
                                            onClick = { groupPayers.removeAt(idx) },
                                            modifier = Modifier.size(PlumbDimens.TouchTarget)
                                        ) {
                                            Icon(
                                                Icons.Outlined.Close,
                                                contentDescription = "Remove member",
                                                tint = c.inkSecondary,
                                                modifier = Modifier.size(PlumbIcon.Md)
                                            )
                                        }
                                    }
                                }
                            }
                            PlumbSecondaryButton(
                                text = "Add person",
                                leadingIcon = Icons.Outlined.Add,
                                accent = true,
                                compact = true,
                                onClick = { groupPayers.add("Friend ${groupPayers.size + 1}" to "0") }
                            )
                        }
                    }

                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PlumbRadius.Card,
                        backgroundColor = c.noteBg,
                        borderColor = c.noteLine
                    ) {
                        Column(
                            modifier = Modifier.padding(PlumbSpace.Md),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                        ) {
                            Text(
                                text = "Total ${formatMoneyDisplay(settlement.total, currency)} · ${formatMoneyDisplay(settlement.perPersonShare, currency)} each",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.brand
                            )
                            if (settlement.transfers.isEmpty()) {
                                Text("Everyone is already settled up!", style = MaterialTheme.typography.bodySmall, color = c.inkSecondary)
                            } else {
                                settlement.transfers.forEach { tr ->
                                    Text(
                                        text = "• ${tr.from} pays ${tr.to} ${formatMoneyDisplay(tr.amount, currency)}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = c.ink
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    PlumbPrimaryButton(
                                        text = "Save to Splits",
                                        enabled = !isSaving,
                                        compact = true,
                                        onClick = {
                                            val today = IndiaFinanceEngine.todayIsoDate()
                                            val newSplits = settlement.transfers.map { tr ->
                                                val isYouCreditor = tr.to.equals("You", true)
                                                SplitIou(
                                                    who = if (isYouCreditor) tr.from else "${tr.from} → ${tr.to}",
                                                    direction = if (isYouCreditor) "owed" else if (tr.from.equals("You", true)) "owe" else "owed",
                                                    amount = tr.amount,
                                                    dateStr = today,
                                                    note = "Group trip settlement"
                                                )
                                            }
                                            onSaveGroupSplits(newSplits) { subTab = 0 }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    PlumbSecondaryButton(
                                        text = "Share",
                                        leadingIcon = Icons.Outlined.Share,
                                        compact = true,
                                        onClick = {
                                            val summary = buildString {
                                                appendLine("*Group Trip Settlement*")
                                                appendLine("Total: ${formatMoneyDisplay(settlement.total, currency)} (${formatMoneyDisplay(settlement.perPersonShare, currency)} each)")
                                                settlement.transfers.forEach { tr ->
                                                    appendLine("• ${tr.from} pays ${tr.to} ${formatMoneyDisplay(tr.amount, currency)}")
                                                }
                                            }
                                            onShareWhatsApp(summary)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val qrData = qrRequest
    if (qrData != null) {
        UpiQrDialog(
            currentUpiId = data.profile.upiId.orEmpty(),
            amount = qrData.first,
            note = qrData.second,
            title = qrData.third,
            payeeName = data.profile.displayName,
            currency = currency,
            onSaveUpiId = onUpdateUpiId,
            onDismiss = { qrRequest = null }
        )
    }
}

@Composable
private fun UpiQrDialog(
    currentUpiId: String,
    amount: Double,
    note: String,
    title: String,
    payeeName: String,
    currency: String,
    onSaveUpiId: (String, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    var upiInput by remember(currentUpiId) { mutableStateOf(currentUpiId) }
    val uriResult = remember(upiInput, amount, note, payeeName) {
        runCatching { IndiaSmsParser.makeUpiPayUri(upiInput, payeeName, amount, note) }
    }
    val qrMatrix = remember(uriResult) {
        uriResult.getOrNull()?.let { QrCodeEncoder.encode(it) }
    }

    PlumbAlertDialog(
        onDismissRequest = onDismiss,
        shape = PlumbRadius.CardShape,
        title = {
            Text(title, style = MaterialTheme.typography.titleLarge, color = c.ink)
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (qrMatrix != null) {
                    Box(
                        modifier = Modifier
                            .size(210.dp)
                            .clip(PlumbRadius.CardShape)
                            .background(Color.White)
                            .border(BorderStroke(PlumbDimens.Border, c.line), PlumbRadius.CardShape)
                            .padding(PlumbSpace.Md),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(182.dp)) {
                            val n = qrMatrix.size
                            val cell = size.width / n.toFloat()
                            for (r in 0 until n) {
                                for (col in 0 until n) {
                                    if (qrMatrix[r][col]) {
                                        drawRect(
                                            color = Color.Black,
                                            topLeft = Offset(col * cell, r * cell),
                                            size = Size(cell + 0.5f, cell + 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = "${formatMoneyDisplay(amount, currency)} · $upiInput",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = c.ink
                    )
                    Text(
                        text = "Scan with GPay, PhonePe, Paytm, or BHIM (works offline).",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary
                    )
                } else {
                    Text(
                        text = "Enter your UPI ID (e.g. name@okicici) to generate a scannable payment QR.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary
                    )
                }

                OutlinedTextField(
                    value = upiInput,
                    onValueChange = { upiInput = it.trim().take(80) },
                    label = { Text("Your Payee UPI ID") },
                    placeholder = { Text("yourname@okhdfcbank") },
                    singleLine = true,
                    shape = PlumbRadius.ControlShape,
                    colors = plumbOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (upiInput != currentUpiId && uriResult.isSuccess) {
                    PlumbSecondaryButton(
                        text = "Save UPI ID to profile",
                        accent = true,
                        compact = true,
                        onClick = { onSaveUpiId(upiInput) {} }
                    )
                }
            }
        },
        confirmButton = {
            PlumbPrimaryButton(
                text = "Done",
                compact = true,
                onClick = onDismiss
            )
        }
    )
}

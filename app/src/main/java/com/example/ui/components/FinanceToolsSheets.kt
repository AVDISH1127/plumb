package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.IndiaFinanceEngine
import com.example.domain.IndianTaxInput
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.viewmodel.FinTrackDashboardData
import com.example.viewmodel.HealthScoreSummary
import com.example.viewmodel.NetWorthSummary
import java.util.Locale
import kotlin.math.abs

enum class ToolkitTab(val label: String) {
    TAX("Tax Planner"),
    EMI("EMI & Loan"),
    SIP("SIP"),
    DEPOSITS("FD / RD / PPF"),
    RUNWAY("Runway")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinancialToolkitSheet(
    data: FinTrackDashboardData,
    initialTab: ToolkitTab = ToolkitTab.TAX,
    currencySymbol: String = "₹",
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = "Financial Toolkit",
                    subtitle = "Indian tax planner & wealth calculators",
                    onClose = onDismiss
                )
            }
        ) {
            // Tab Pills
            PlumbChipFlowRow(
                modifier = Modifier.testTag("toolkit_tab_chips")
            ) {
                ToolkitTab.entries.forEach { tab ->
                    PlumbChip(
                        label = tab.label,
                        selected = tab == activeTab,
                        onClick = { activeTab = tab },
                        modifier = Modifier.testTag("toolkit_tab_${tab.name.lowercase()}")
                    )
                }
            }

            when (activeTab) {
                ToolkitTab.TAX -> IndianTaxPlannerTab(data = data, currency = currencySymbol)
                ToolkitTab.EMI -> EmiCalculatorTab(currency = currencySymbol)
                ToolkitTab.SIP -> SipCalculatorTab(currency = currencySymbol)
                ToolkitTab.DEPOSITS -> DepositsCalculatorTab(currency = currencySymbol)
                ToolkitTab.RUNWAY -> RunwayCalculatorTab(netWorth = data.netWorth, currency = currencySymbol)
            }
        }
    }
}

@Composable
private fun IndianTaxPlannerTab(
    data: FinTrackDashboardData,
    currency: String
) {
    val c = PlumbTheme.colors
    val fy = data.fyTaxSummary
    var grossText by remember(fy) { mutableStateOf(String.format(Locale.US, "%.0f", fy.estimatedAnnualIncome)) }
    var sec80CText by remember(fy) { mutableStateOf(String.format(Locale.US, "%.0f", fy.sec80C)) }
    var sec80DText by remember(fy) { mutableStateOf(String.format(Locale.US, "%.0f", fy.sec80D)) }
    var npsText by remember(fy) { mutableStateOf(String.format(Locale.US, "%.0f", fy.nps)) }
    var rentText by remember(fy) { mutableStateOf(String.format(Locale.US, "%.0f", fy.hra)) }
    var basicText by remember(fy) {
        mutableStateOf(String.format(Locale.US, "%.0f", fy.estimatedAnnualIncome * 0.45))
    }
    var hraRecText by remember(fy) {
        mutableStateOf(String.format(Locale.US, "%.0f", fy.estimatedAnnualIncome * 0.18))
    }
    var isMetro by remember { mutableStateOf(true) }

    val taxResult = remember(grossText, sec80CText, sec80DText, npsText, rentText, basicText, hraRecText, isMetro) {
        IndiaFinanceEngine.calcIndianTax(
            IndianTaxInput(
                grossIncome = grossText.toDoubleOrNull() ?: 0.0,
                basicSalary = basicText.toDoubleOrNull() ?: 0.0,
                hraReceived = hraRecText.toDoubleOrNull() ?: 0.0,
                rentPaid = rentText.toDoubleOrNull() ?: 0.0,
                isMetro = isMetro,
                sec80C = sec80CText.toDoubleOrNull() ?: 0.0,
                sec80D = sec80DText.toDoubleOrNull() ?: 0.0,
                nps80CCD1B = npsText.toDoubleOrNull() ?: 0.0
            )
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
        // Recommendation Hero Card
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${fy.fyLabel} · New vs Old Regime",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = c.brand
                    )
                    PlumbTinyBadge(
                        text = when (taxResult.betterRegime) {
                            "new" -> "New wins"
                            "old" -> "Old wins"
                            else -> "Equal"
                        },
                        bg = c.surface,
                        border = c.brand,
                        fg = c.brand
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    ToolkitMetricBox(
                        label = "New Regime Tax",
                        value = formatMoneyDisplay(taxResult.newTax.toDouble(), currency),
                        sub = "${taxResult.newEffectivePct}% eff · ₹75k std ded",
                        highlight = taxResult.betterRegime == "new",
                        modifier = Modifier.weight(1f)
                    )
                    ToolkitMetricBox(
                        label = "Old Regime Tax",
                        value = formatMoneyDisplay(taxResult.oldTax.toDouble(), currency),
                        sub = "${taxResult.oldEffectivePct}% eff · HRA ${formatMoneyDisplay(taxResult.hraExemption.toDouble(), currency)}",
                        highlight = taxResult.betterRegime == "old",
                        modifier = Modifier.weight(1f)
                    )
                }

                if (taxResult.savings > 0L) {
                    val winner = if (taxResult.betterRegime == "new") "New Regime" else "Old Regime"
                    Text(
                        text = "$winner saves you ${formatMoneyDisplay(taxResult.savings.toDouble(), currency)} this financial year (incl. 4% cess & 87A rebate up to ₹12L under New Regime).",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.ink
                    )
                } else {
                    Text(
                        text = "Both regimes result in the exact same tax liability for these inputs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary
                    )
                }
            }
        }

        // FY Tagged Deductions Progress
        PlumbCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = PlumbRadius.Card
        ) {
            Column(
                modifier = Modifier.padding(PlumbSpace.Md),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                Text(
                    text = "Tagged in your ledger (${fy.fyLabel})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.ink
                )
                TaxDeductionBar("Section 80C", sec80CText.toDoubleOrNull() ?: 0.0, 150_000.0, currency)
                TaxDeductionBar("Section 80D", sec80DText.toDoubleOrNull() ?: 0.0, 100_000.0, currency)
                TaxDeductionBar("NPS 80CCD(1B)", npsText.toDoubleOrNull() ?: 0.0, 50_000.0, currency)
                if (fy.business > 0.0) {
                    Text(
                        text = "Business expenses tagged: ${formatMoneyDisplay(fy.business, currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkSecondary
                    )
                }
            }
        }

        // Inputs
        NumericInputField("Annual Gross Income ($currency)", grossText) { grossText = it }
        Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs), modifier = Modifier.fillMaxWidth()) {
            NumericInputField("Sec 80C (max 1.5L)", sec80CText, Modifier.weight(1f)) { sec80CText = it }
            NumericInputField("Sec 80D (Health)", sec80DText, Modifier.weight(1f)) { sec80DText = it }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs), modifier = Modifier.fillMaxWidth()) {
            NumericInputField("NPS 80CCD(1B)", npsText, Modifier.weight(1f)) { npsText = it }
            NumericInputField("Annual Rent Paid", rentText, Modifier.weight(1f)) { rentText = it }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs), modifier = Modifier.fillMaxWidth()) {
            NumericInputField("Basic Salary / yr", basicText, Modifier.weight(1f)) { basicText = it }
            NumericInputField("HRA Received / yr", hraRecText, Modifier.weight(1f)) { hraRecText = it }
        }
        PlumbCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = PlumbRadius.Card
        ) {
            PlumbSwitchRow(
                title = "Metro city (50% basic HRA cap)",
                checked = isMetro,
                onCheckedChange = { isMetro = it }
            )
        }
    }
}

@Composable
private fun TaxDeductionBar(label: String, used: Double, cap: Double, currency: String) {
    val c = PlumbTheme.colors
    val pct = (used / cap).toFloat().coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
            Text(
                text = "${formatMoneyDisplay(used, currency)} / ${IndiaFinanceEngine.formatCompact(cap, currency)}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = c.ink
            )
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
                    .fillMaxWidth(pct)
                    .height(6.dp)
                    .clip(PlumbRadius.PillShape)
                    .background(if (used >= cap) c.good else c.brand)
            )
        }
    }
}

@Composable
private fun EmiCalculatorTab(currency: String) {
    val c = PlumbTheme.colors
    var principalText by remember { mutableStateOf("1000000") }
    var rateText by remember { mutableStateOf("8.75") }
    var monthsText by remember { mutableStateOf("60") }
    var extraText by remember { mutableStateOf("2000") }

    val result = remember(principalText, rateText, monthsText, extraText) {
        IndiaFinanceEngine.calcEmi(
            principal = principalText.toDoubleOrNull() ?: 0.0,
            annualRatePct = rateText.toDoubleOrNull() ?: 0.0,
            months = monthsText.toIntOrNull() ?: 12,
            extraMonthly = extraText.toDoubleOrNull() ?: 0.0
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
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
                Text("Monthly EMI", style = MaterialTheme.typography.labelSmall, color = c.brand)
                Text(
                    text = formatMoneyDisplay(result.monthlyEmi, currency),
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.ink
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)) {
                    ToolkitMetricBox("Total Interest", formatMoneyDisplay(result.totalInterest, currency), "", false, Modifier.weight(1f))
                    ToolkitMetricBox("Total Payable", formatMoneyDisplay(result.totalPayable, currency), "", false, Modifier.weight(1f))
                }
                if (result.monthsSavedWithExtra > 0 || result.interestSavedWithExtra > 1.0) {
                    Text(
                        text = "Paying +${formatMoneyDisplay(extraText.toDoubleOrNull() ?: 0.0, currency)}/mo finishes ${result.monthsSavedWithExtra} months early and saves ${formatMoneyDisplay(result.interestSavedWithExtra, currency)} in interest.",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = c.good
                    )
                }
            }
        }
        NumericInputField("Loan Principal ($currency)", principalText) { principalText = it }
        Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs), modifier = Modifier.fillMaxWidth()) {
            NumericInputField("Interest Rate (% p.a.)", rateText, Modifier.weight(1f)) { rateText = it }
            NumericInputField("Tenure (months)", monthsText, Modifier.weight(1f)) { monthsText = it }
        }
        NumericInputField("Extra Monthly Prepayment ($currency)", extraText) { extraText = it }
    }
}

@Composable
private fun SipCalculatorTab(currency: String) {
    val c = PlumbTheme.colors
    var monthlyText by remember { mutableStateOf("10000") }
    var rateText by remember { mutableStateOf("12") }
    var yearsText by remember { mutableStateOf("10") }

    val result = remember(monthlyText, rateText, yearsText) {
        IndiaFinanceEngine.calcSip(
            monthlyAmount = monthlyText.toDoubleOrNull() ?: 0.0,
            annualReturnPct = rateText.toDoubleOrNull() ?: 0.0,
            years = yearsText.toIntOrNull() ?: 1
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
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
                Text("Projected Corpus", style = MaterialTheme.typography.labelSmall, color = c.brand)
                Text(
                    text = formatMoneyDisplay(result.totalCorpus, currency),
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.ink
                )
                val investedPct = if (result.totalCorpus > 0.0) (result.invested / result.totalCorpus).toFloat().coerceIn(0.05f, 0.95f) else 0.5f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PlumbSpace.Xs)
                        .clip(PlumbRadius.PillShape)
                        .background(c.track)
                ) {
                    Box(modifier = Modifier.weight(investedPct).height(PlumbSpace.Xs).background(c.brand))
                    Box(modifier = Modifier.weight(1f - investedPct).height(PlumbSpace.Xs).background(c.good))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)) {
                    ToolkitMetricBox("Total Invested", formatMoneyDisplay(result.invested, currency), "", false, Modifier.weight(1f))
                    ToolkitMetricBox("Est. Wealth Gain", formatMoneyDisplay(result.estimatedReturns, currency), "", true, Modifier.weight(1f))
                }
            }
        }
        NumericInputField("Monthly SIP ($currency)", monthlyText) { monthlyText = it }
        Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs), modifier = Modifier.fillMaxWidth()) {
            NumericInputField("Expected Return (% p.a.)", rateText, Modifier.weight(1f)) { rateText = it }
            NumericInputField("Duration (years)", yearsText, Modifier.weight(1f)) { yearsText = it }
        }
    }
}

@Composable
private fun DepositsCalculatorTab(currency: String) {
    val c = PlumbTheme.colors
    var mode by remember { mutableIntStateOf(0) } // 0 = FD, 1 = RD, 2 = PPF
    var amountText by remember { mutableStateOf("100000") }
    var rateText by remember { mutableStateOf("7.1") }
    var durationText by remember { mutableStateOf("5") }

    val modes = remember {
        listOf(
            "FD" to Triple("100000", "7.1", "5"),
            "RD" to Triple("5000", "6.8", "3"),
            "PPF" to Triple("150000", "7.1", "15")
        )
    }

    val result = remember(mode, amountText, rateText, durationText) {
        val amt = amountText.toDoubleOrNull() ?: 0.0
        val rate = rateText.toDoubleOrNull() ?: 0.0
        val dur = durationText.toDoubleOrNull() ?: 1.0
        when (mode) {
            0 -> IndiaFinanceEngine.calcFdMaturity(amt, rate, dur)
            1 -> IndiaFinanceEngine.calcRdMaturity(amt, rate, (dur * 12).toInt().coerceAtLeast(1))
            else -> IndiaFinanceEngine.calcPpfMaturity(amt, rate, dur.toInt().coerceAtLeast(1))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
        PlumbSegmentedControl(
            items = listOf(0, 1, 2),
            selectedItem = mode,
            labelFor = { idx -> modes[idx].first },
            onSelect = { idx ->
                mode = idx
                val defaults = modes[idx].second
                amountText = defaults.first
                rateText = defaults.second
                durationText = defaults.third
            }
        )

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
                    text = when (mode) {
                        0 -> "FD Maturity Value (Quarterly compounding)"
                        1 -> "RD Maturity Value (Quarterly compounding)"
                        else -> "PPF Maturity Value (Tax-free EEE)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = c.brand
                )
                Text(
                    text = formatMoneyDisplay(result.maturity.toDouble(), currency),
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.ink
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)) {
                    ToolkitMetricBox("Invested", formatMoneyDisplay(result.invested.toDouble(), currency), "", false, Modifier.weight(1f))
                    ToolkitMetricBox("Interest Earned", formatMoneyDisplay(result.interest.toDouble(), currency), "", true, Modifier.weight(1f))
                }
            }
        }

        val amountLabel = when (mode) {
            0 -> "Lump Sum Deposit ($currency)"
            1 -> "Monthly RD Deposit ($currency)"
            else -> "Yearly PPF Contribution ($currency)"
        }
        NumericInputField(amountLabel, amountText) { amountText = it }
        Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs), modifier = Modifier.fillMaxWidth()) {
            NumericInputField("Interest Rate (% p.a.)", rateText, Modifier.weight(1f)) { rateText = it }
            NumericInputField("Tenure (years)", durationText, Modifier.weight(1f)) { durationText = it }
        }
    }
}

@Composable
private fun RunwayCalculatorTab(netWorth: NetWorthSummary, currency: String) {
    val c = PlumbTheme.colors
    var liquidText by remember(netWorth.liquidCash) {
        mutableStateOf(String.format(Locale.US, "%.0f", netWorth.liquidCash.coerceAtLeast(0.0)))
    }
    var burnText by remember(netWorth.avgMonthlyBurn) {
        mutableStateOf(String.format(Locale.US, "%.0f", netWorth.avgMonthlyBurn.coerceAtLeast(1000.0)))
    }
    var targetMonths by remember { mutableIntStateOf(6) }

    val liquid = liquidText.toDoubleOrNull() ?: 0.0
    val burn = (burnText.toDoubleOrNull() ?: 1.0).coerceAtLeast(1.0)
    val monthsCovered = liquid / burn
    val targetCorpus = burn * targetMonths
    val gap = targetCorpus - liquid

    Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
        PlumbCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = PlumbRadius.Card,
            backgroundColor = if (monthsCovered >= targetMonths) c.noteBg else c.warnBg,
            borderColor = if (monthsCovered >= targetMonths) c.noteLine else c.warnLine
        ) {
            Column(
                modifier = Modifier.padding(PlumbSpace.Md),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                Text("Emergency Runway", style = MaterialTheme.typography.labelSmall, color = c.brand)
                Text(
                    text = String.format(Locale.US, "%.1f months", monthsCovered),
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.ink
                )
                Text(
                    text = if (gap <= 0.0) {
                        "You exceed your $targetMonths-month target by ${formatMoneyDisplay(abs(gap), currency)}."
                    } else {
                        "Add ${formatMoneyDisplay(gap, currency)} to liquid savings to reach $targetMonths months of runway (${formatMoneyDisplay(targetCorpus, currency)})."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.ink
                )
            }
        }

        NumericInputField("Liquid Cash & Bank Savings ($currency)", liquidText) { liquidText = it }
        NumericInputField("Monthly Essential Expenses ($currency)", burnText) { burnText = it }

        PlumbLabeledChipGroup(label = "Target Runway") {
            listOf(3, 6, 9, 12).forEach { m ->
                PlumbChip(
                    label = "${m} mo",
                    selected = targetMonths == m,
                    onClick = { targetMonths = m }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthScoreDetailSheet(
    health: HealthScoreSummary,
    netWorth: NetWorthSummary,
    currencySymbol: String,
    privacyBlur: Boolean,
    onOpenToolkitRunway: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = "Financial Health · ${health.totalScore}/100",
                    subtitle = "4-pillar breakdown (${health.label})",
                    onClose = onDismiss
                )
            },
            footer = {
                PlumbPrimaryButton(
                    text = "Open Emergency Runway Calculator",
                    onClick = {
                        onDismiss()
                        onOpenToolkitRunway()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        ) {
            HealthPillarDetailCard(
                title = "1. Savings Rate",
                points = health.savingsPoints,
                detail = "Saving ${health.savingsRatePercent}% of monthly income. Target 25%+ for full 25 points.",
                color = c.good
            )
            HealthPillarDetailCard(
                title = "2. Budget Discipline",
                points = health.budgetPoints,
                detail = "${health.budgetDisciplinePercent}% discipline score based on spending vs monthly budget.",
                color = c.brand
            )
            HealthPillarDetailCard(
                title = "3. Savings Goals Progress",
                points = health.goalPoints,
                detail = "${health.goalProgressPercent}% average completion across your active savings goals.",
                color = c.brand
            )
            HealthPillarDetailCard(
                title = "4. Emergency Runway",
                points = health.runwayPoints,
                detail = "${String.format(Locale.US, "%.1f", health.runwayMonths)} months covered (${formatMoneyDisplay(netWorth.liquidCash, currencySymbol, privacyBlur)} liquid cash). Aim for 6 months.",
                color = if (health.runwayMonths >= 6.0) c.good else c.warn
            )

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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                    ) {
                        Text("Safe-to-spend today", style = MaterialTheme.typography.titleSmall, color = c.ink)
                        Text(
                            text = "Remaining budget split evenly across days left this month.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(PlumbSpace.Xs))
                    PrivacyAmountText(
                        amount = health.dailySafeToSpend,
                        currencySymbol = currencySymbol,
                        privacyBlur = privacyBlur,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.brand
                    )
                }
            }
        }
    }
}

@Composable
private fun HealthPillarDetailCard(title: String, points: Int, detail: String, color: Color) {
    val c = PlumbTheme.colors
    PlumbCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = PlumbRadius.Card
    ) {
        Column(
            modifier = Modifier.padding(PlumbSpace.Md),
            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                Text("$points / 25", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = color)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PlumbSpace.Xs)
                    .clip(PlumbRadius.PillShape)
                    .background(c.track)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((points / 25f).coerceIn(0f, 1f))
                        .height(PlumbSpace.Xs)
                        .clip(PlumbRadius.PillShape)
                        .background(color)
                )
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = c.inkSecondary)
        }
    }
}

@Composable
private fun ToolkitMetricBox(
    label: String,
    value: String,
    sub: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    Column(
        modifier = modifier
            .clip(PlumbRadius.ControlShape)
            .background(if (c.isGlassSurface) c.glassSurface else c.surface)
            .border(
                BorderStroke(
                    if (highlight) 1.5.dp else PlumbDimens.Border,
                    if (highlight) c.brand else if (c.isGlassSurface) c.glassBorder else c.line
                ),
                PlumbRadius.ControlShape
            )
            .padding(PlumbSpace.Sm),
        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (highlight) c.brand else c.ink
        )
        if (sub.isNotBlank()) {
            Text(sub, style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
        }
    }
}

@Composable
private fun NumericInputField(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            val cleaned = raw.filter { it.isDigit() || it == '.' }
            if (cleaned.count { it == '.' } <= 1) onChange(cleaned.take(12))
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = PlumbRadius.ControlShape,
        colors = plumbOutlinedTextFieldColors(),
        modifier = modifier
    )
}

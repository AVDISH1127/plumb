package com.example.data

import android.content.Context
import android.content.SharedPreferences

/**
 * User profile personas that automatically allot only the features relevant to each lifestyle,
 * plus a Custom option for users with specific needs.
 */
enum class UserPersona(
    val id: String,
    val title: String,
    val subtitle: String,
    val highlightTag: String,
    val defaultToggles: FeatureToggles
) {
    HOMEMAKER(
        id = "homemaker",
        title = "Home & Family",
        subtitle = "Household budgets, bills, groceries & family goals without work reimbursements or tax clutter.",
        highlightTag = "No claims · No tax · No friend splits",
        defaultToggles = FeatureToggles(
            quickSpotlight = true,
            pulseInsights = true,
            healthScore = true,
            accountsNetWorth = true,
            splitsAndQr = false,
            taxAndCalculators = false,
            chartsAndHeatmap = true,
            merchantsAndGoals = true,
            balanceMix = true,
            subscriptionRadar = true,
            reimbursementClaims = false,
            importAndAutoRules = true,
            batchSelect = false,
            pdfAndBackup = true,
            themeStudio = true
        )
    ),
    SALARIED(
        id = "salaried",
        title = "Salaried Employee",
        subtitle = "Salary pace, Indian tax regime planner, SIPs & work reimbursements — without friend splitting.",
        highlightTag = "Tax & Claims ON · Friend splits OFF",
        defaultToggles = FeatureToggles(
            quickSpotlight = true,
            pulseInsights = true,
            healthScore = true,
            accountsNetWorth = true,
            splitsAndQr = false,
            taxAndCalculators = true,
            chartsAndHeatmap = true,
            merchantsAndGoals = true,
            balanceMix = true,
            subscriptionRadar = true,
            reimbursementClaims = true,
            importAndAutoRules = true,
            batchSelect = true,
            pdfAndBackup = true,
            themeStudio = true
        )
    ),
    STUDENT(
        id = "student",
        title = "Student & Roommates",
        subtitle = "Monthly allowance pace, friend splits & UPI QR, subscriptions & simple charts.",
        highlightTag = "Splits & QR ON · Tax & Claims OFF",
        defaultToggles = FeatureToggles(
            quickSpotlight = true,
            pulseInsights = true,
            healthScore = false,
            accountsNetWorth = false,
            splitsAndQr = true,
            taxAndCalculators = false,
            chartsAndHeatmap = true,
            merchantsAndGoals = true,
            balanceMix = false,
            subscriptionRadar = true,
            reimbursementClaims = false,
            importAndAutoRules = true,
            batchSelect = false,
            pdfAndBackup = false,
            themeStudio = true
        )
    ),
    FREELANCER(
        id = "freelancer",
        title = "Freelancer / Business",
        subtitle = "Client claims, business tax tags, net worth, PDF statements, batch editing & smart rules.",
        highlightTag = "Tax, Claims, PDF & Batch ON",
        defaultToggles = FeatureToggles(
            quickSpotlight = true,
            pulseInsights = true,
            healthScore = true,
            accountsNetWorth = true,
            splitsAndQr = false,
            taxAndCalculators = true,
            chartsAndHeatmap = true,
            merchantsAndGoals = true,
            balanceMix = true,
            subscriptionRadar = true,
            reimbursementClaims = true,
            importAndAutoRules = true,
            batchSelect = true,
            pdfAndBackup = true,
            themeStudio = true
        )
    ),
    EVERYTHING(
        id = "everything",
        title = "Power User (All Features)",
        subtitle = "Every Plumb v3 module enabled — SMS Capture, Net Worth, Splits & QR, Tax, Calculators, Claims & PDFs.",
        highlightTag = "All 16 modules enabled",
        defaultToggles = FeatureToggles.AllEnabled
    ),
    CUSTOM(
        id = "custom",
        title = "Custom Needs",
        subtitle = "Hand-pick exactly which features you want enabled and change them anytime in Settings.",
        highlightTag = "Pick your own modules",
        defaultToggles = FeatureToggles.AllEnabled
    );

    companion object {
        fun fromId(id: String?): UserPersona =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: EVERYTHING
    }
}

/**
 * User-configurable feature toggles persisted locally via SharedPreferences.
 */
data class FeatureToggles(
    val quickSpotlight: Boolean = true,
    val pulseInsights: Boolean = true,
    val healthScore: Boolean = true,
    val accountsNetWorth: Boolean = true,
    val splitsAndQr: Boolean = true,
    val taxAndCalculators: Boolean = true,
    val chartsAndHeatmap: Boolean = true,
    val merchantsAndGoals: Boolean = true,
    val balanceMix: Boolean = true,
    val subscriptionRadar: Boolean = true,
    val reimbursementClaims: Boolean = true,
    val importAndAutoRules: Boolean = true,
    val batchSelect: Boolean = true,
    val pdfAndBackup: Boolean = true,
    val themeStudio: Boolean = true,
    val smsCapture: Boolean = true
) {
    val enabledCount: Int
        get() = listOf(
            quickSpotlight,
            pulseInsights,
            healthScore,
            accountsNetWorth,
            splitsAndQr,
            taxAndCalculators,
            chartsAndHeatmap,
            merchantsAndGoals,
            balanceMix,
            subscriptionRadar,
            reimbursementClaims,
            importAndAutoRules,
            batchSelect,
            pdfAndBackup,
            themeStudio,
            smsCapture
        ).count { it }

    companion object {
        const val TOTAL_FEATURES: Int = 16

        val AllEnabled = FeatureToggles()

        val Minimal = FeatureToggles(
            quickSpotlight = false,
            pulseInsights = false,
            healthScore = false,
            accountsNetWorth = false,
            splitsAndQr = false,
            taxAndCalculators = false,
            chartsAndHeatmap = true,
            merchantsAndGoals = false,
            balanceMix = false,
            subscriptionRadar = false,
            reimbursementClaims = false,
            importAndAutoRules = false,
            batchSelect = false,
            pdfAndBackup = false,
            themeStudio = false,
            smsCapture = false
        )
    }
}

enum class FeatureKey(
    val prefKey: String,
    val title: String,
    val description: String
) {
    QUICK_SPOTLIGHT(
        "feat_quick_spotlight",
        "Quick Spotlight & Tools Strip",
        "Header quick-search bar, natural-language entry & Overview tools strip"
    ),
    PULSE_INSIGHTS(
        "feat_pulse_insights",
        "Pulse Insights",
        "Month-over-month spend delta, savings rate & daily average strip"
    ),
    HEALTH_SCORE(
        "feat_health_score",
        "Financial Health Score",
        "4-pillar health score card, safe-to-spend & runway breakdown"
    ),
    ACCOUNTS_NET_WORTH(
        "feat_accounts_net_worth",
        "Accounts & Net Worth",
        "Bank accounts, credit cards, investments & net worth tracker"
    ),
    SPLITS_AND_QR(
        "feat_splits_and_qr",
        "Splits, IOUs & UPI QR",
        "Shared bills, group trip splitter, WhatsApp reminders & offline UPI QR"
    ),
    TAX_AND_CALCULATORS(
        "feat_tax_and_calculators",
        "Tax Planner & Calculators",
        "Indian FY Old vs New regime planner, EMI, SIP, FD/RD & runway tools"
    ),
    CHARTS_AND_HEATMAP(
        "feat_charts_and_heatmap",
        "Charts & Spending Heatmap",
        "Category donut, cumulative spend curve, daily heatmap & 6-month bars"
    ),
    MERCHANTS_AND_GOALS(
        "feat_merchants_and_goals",
        "Top Merchants & Savings Goals",
        "Top merchants leaderboard, savings goals & goal-to-goal transfers"
    ),
    BALANCE_MIX(
        "feat_balance_mix",
        "50 / 30 / 20 Balance Mix",
        "Customizable Needs / Wants / Saved income allocation bar in Budgets"
    ),
    SUBSCRIPTION_RADAR(
        "feat_subscription_radar",
        "Subscription Radar & Recurring",
        "Automatic recurring charge detector & recurring bill quick-log"
    ),
    REIMBURSEMENT_CLAIMS(
        "feat_reimbursement_claims",
        "Reimbursement Claims",
        "Pending work/expense claims banner, status tags & claims CSV export"
    ),
    IMPORT_AND_AUTO_RULES(
        "feat_import_and_auto_rules",
        "SMS/CSV Import & Auto-Rules",
        "Bulk bank SMS / CSV importer and smart keyword categorization rules"
    ),
    BATCH_SELECT(
        "feat_batch_select",
        "Batch Select & Bulk Actions",
        "Multi-select entries in Activity to move categories or delete in bulk"
    ),
    PDF_AND_BACKUP(
        "feat_pdf_and_backup",
        "PDF Reports & JSON Backup",
        "Print-ready PDF statement generator and full JSON backup & restore"
    ),
    THEME_STUDIO(
        "feat_theme_studio",
        "Theme Studio & Accent Palettes",
        "6 custom color accents and quick Theme Studio header button"
    ),
    SMS_CAPTURE(
        "feat_sms_capture",
        "SMS capture",
        "Parse Indian bank, card & UPI alerts on-device with a private review queue"
    )
}

fun FeatureToggles.isEnabled(key: FeatureKey): Boolean = when (key) {
    FeatureKey.QUICK_SPOTLIGHT -> quickSpotlight
    FeatureKey.PULSE_INSIGHTS -> pulseInsights
    FeatureKey.HEALTH_SCORE -> healthScore
    FeatureKey.ACCOUNTS_NET_WORTH -> accountsNetWorth
    FeatureKey.SPLITS_AND_QR -> splitsAndQr
    FeatureKey.TAX_AND_CALCULATORS -> taxAndCalculators
    FeatureKey.CHARTS_AND_HEATMAP -> chartsAndHeatmap
    FeatureKey.MERCHANTS_AND_GOALS -> merchantsAndGoals
    FeatureKey.BALANCE_MIX -> balanceMix
    FeatureKey.SUBSCRIPTION_RADAR -> subscriptionRadar
    FeatureKey.REIMBURSEMENT_CLAIMS -> reimbursementClaims
    FeatureKey.IMPORT_AND_AUTO_RULES -> importAndAutoRules
    FeatureKey.BATCH_SELECT -> batchSelect
    FeatureKey.PDF_AND_BACKUP -> pdfAndBackup
    FeatureKey.THEME_STUDIO -> themeStudio
    FeatureKey.SMS_CAPTURE -> smsCapture
}

fun FeatureToggles.withToggle(key: FeatureKey, enabled: Boolean): FeatureToggles = when (key) {
    FeatureKey.QUICK_SPOTLIGHT -> copy(quickSpotlight = enabled)
    FeatureKey.PULSE_INSIGHTS -> copy(pulseInsights = enabled)
    FeatureKey.HEALTH_SCORE -> copy(healthScore = enabled)
    FeatureKey.ACCOUNTS_NET_WORTH -> copy(accountsNetWorth = enabled)
    FeatureKey.SPLITS_AND_QR -> copy(splitsAndQr = enabled)
    FeatureKey.TAX_AND_CALCULATORS -> copy(taxAndCalculators = enabled)
    FeatureKey.CHARTS_AND_HEATMAP -> copy(chartsAndHeatmap = enabled)
    FeatureKey.MERCHANTS_AND_GOALS -> copy(merchantsAndGoals = enabled)
    FeatureKey.BALANCE_MIX -> copy(balanceMix = enabled)
    FeatureKey.SUBSCRIPTION_RADAR -> copy(subscriptionRadar = enabled)
    FeatureKey.REIMBURSEMENT_CLAIMS -> copy(reimbursementClaims = enabled)
    FeatureKey.IMPORT_AND_AUTO_RULES -> copy(importAndAutoRules = enabled)
    FeatureKey.BATCH_SELECT -> copy(batchSelect = enabled)
    FeatureKey.PDF_AND_BACKUP -> copy(pdfAndBackup = enabled)
    FeatureKey.THEME_STUDIO -> copy(themeStudio = enabled)
    FeatureKey.SMS_CAPTURE -> copy(smsCapture = enabled)
}

const val DISABLED_MODULE_MESSAGE = "This module is off. Turn it on in Settings > Features & Modules."

sealed interface ModuleAccessResult {
    data object Allowed : ModuleAccessResult
    data class Disabled(
        val key: FeatureKey,
        val message: String = DISABLED_MODULE_MESSAGE
    ) : ModuleAccessResult
}

/**
 * Resolves whether a shortcut, Spotlight jump, or deep link can open a module.
 * Never throws; returns [ModuleAccessResult.Disabled] when the module is switched off.
 */
fun FeatureToggles.resolveModuleAccess(key: FeatureKey): ModuleAccessResult =
    if (isEnabled(key)) ModuleAccessResult.Allowed else ModuleAccessResult.Disabled(key)

/**
 * Resolves the effective [FeatureToggles] for a persona selection.
 * Presets prefill their canonical module set; [UserPersona.CUSTOM] preserves the user's explicit switches.
 */
fun resolvePersonaToggles(
    persona: UserPersona,
    customSelection: FeatureToggles
): FeatureToggles = if (persona == UserPersona.CUSTOM) customSelection else persona.defaultToggles

class FeatureTogglesStore internal constructor(
    private val prefs: SharedPreferences
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    fun hasCompletedSetup(userId: String): Boolean =
        prefs.getBoolean("${KEY_SETUP_PREFIX}$userId", false)

    fun loadPersona(userId: String): UserPersona =
        UserPersona.fromId(prefs.getString("${KEY_PERSONA_PREFIX}$userId", UserPersona.EVERYTHING.id))

    fun load(userId: String): FeatureToggles = FeatureToggles(
        quickSpotlight = prefs.getBoolean("${userId}_${FeatureKey.QUICK_SPOTLIGHT.prefKey}", true),
        pulseInsights = prefs.getBoolean("${userId}_${FeatureKey.PULSE_INSIGHTS.prefKey}", true),
        healthScore = prefs.getBoolean("${userId}_${FeatureKey.HEALTH_SCORE.prefKey}", true),
        accountsNetWorth = prefs.getBoolean("${userId}_${FeatureKey.ACCOUNTS_NET_WORTH.prefKey}", true),
        splitsAndQr = prefs.getBoolean("${userId}_${FeatureKey.SPLITS_AND_QR.prefKey}", true),
        taxAndCalculators = prefs.getBoolean("${userId}_${FeatureKey.TAX_AND_CALCULATORS.prefKey}", true),
        chartsAndHeatmap = prefs.getBoolean("${userId}_${FeatureKey.CHARTS_AND_HEATMAP.prefKey}", true),
        merchantsAndGoals = prefs.getBoolean("${userId}_${FeatureKey.MERCHANTS_AND_GOALS.prefKey}", true),
        balanceMix = prefs.getBoolean("${userId}_${FeatureKey.BALANCE_MIX.prefKey}", true),
        subscriptionRadar = prefs.getBoolean("${userId}_${FeatureKey.SUBSCRIPTION_RADAR.prefKey}", true),
        reimbursementClaims = prefs.getBoolean("${userId}_${FeatureKey.REIMBURSEMENT_CLAIMS.prefKey}", true),
        importAndAutoRules = prefs.getBoolean("${userId}_${FeatureKey.IMPORT_AND_AUTO_RULES.prefKey}", true),
        batchSelect = prefs.getBoolean("${userId}_${FeatureKey.BATCH_SELECT.prefKey}", true),
        pdfAndBackup = prefs.getBoolean("${userId}_${FeatureKey.PDF_AND_BACKUP.prefKey}", true),
        themeStudio = prefs.getBoolean("${userId}_${FeatureKey.THEME_STUDIO.prefKey}", true),
        smsCapture = prefs.getBoolean("${userId}_${FeatureKey.SMS_CAPTURE.prefKey}", true)
    )

    fun save(userId: String, persona: UserPersona, toggles: FeatureToggles, markSetupComplete: Boolean = true) {
        prefs.edit().apply {
            putString("${KEY_PERSONA_PREFIX}$userId", persona.id)
            if (markSetupComplete) {
                putBoolean("${KEY_SETUP_PREFIX}$userId", true)
            }
            FeatureKey.entries.forEach { key ->
                putBoolean("${userId}_${key.prefKey}", toggles.isEnabled(key))
            }
        }.apply()
    }

    companion object {
        private const val PREFS_NAME = "plumb_feature_toggles"
        private const val KEY_PERSONA_PREFIX = "persona_"
        private const val KEY_SETUP_PREFIX = "setup_done_"
    }
}

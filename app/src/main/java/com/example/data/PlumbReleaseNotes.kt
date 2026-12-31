package com.example.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Structured, extensible release notes model powering both the once-per-upgrade
 * What's New modal and the Settings -> About -> What's New sheet.
 */
enum class ReleaseIconKind {
    MOTION,
    HAPTICS,
    RELEASE_NOTES,
    CLOUD_SYNC,
    SHIELD,
    WALLET,
    IMPORT,
    ANALYTICS
}

data class PlumbReleaseHighlight(
    val icon: ReleaseIconKind,
    val title: String,
    val detail: String
)

data class PlumbReleaseEntry(
    val versionCode: Int,
    val versionLabel: String,
    val releaseDate: String,
    val headline: String,
    val isCurrent: Boolean = false,
    val highlights: List<PlumbReleaseHighlight>
)

object PlumbReleaseCatalog {
    val entries: List<PlumbReleaseEntry> = listOf(
        PlumbReleaseEntry(
            versionCode = 5,
            versionLabel = "v1.0.0-beta.1 · Build 5",
            releaseDate = "Dec 2026",
            headline = "Public preview release candidate (non-debuggable)",
            isCurrent = true,
            highlights = listOf(
                PlumbReleaseHighlight(
                    icon = ReleaseIconKind.SHIELD,
                    title = "Release-hardened preview build",
                    detail = "Built non-debuggable with debug PDF fixtures stripped, release auth logging redacted, and Supabase session tokens excluded from Android cloud backup."
                ),
                PlumbReleaseHighlight(
                    icon = ReleaseIconKind.MOTION,
                    title = "Includes full v4 upgrade set",
                    detail = "Brings finance-themed loading animations, reduced-motion support, save confirmation & optional feedback tones, What's New history, and opt-in month-end spending comparison."
                )
            )
        ),
        PlumbReleaseEntry(
            versionCode = 4,
            versionLabel = "v1.0 · Build 4",
            releaseDate = "Dec 2026",
            headline = "Original finance motion, crisp feedback & release history",
            isCurrent = false,
            highlights = listOf(
                PlumbReleaseHighlight(
                    icon = ReleaseIconKind.MOTION,
                    title = "Finance-themed loading language",
                    detail = "Lightweight rupee coin, wallet, cloud sync, receipt, and chart micro-loaders replace generic spinners only during real async work — with full reduced-motion and lifecycle support."
                ),
                PlumbReleaseHighlight(
                    icon = ReleaseIconKind.HAPTICS,
                    title = "Save confirmation & optional feedback",
                    detail = "A brief non-blocking rupee-check confirmation animates when an entry saves, paired with tasteful haptics and an optional short non-musical UI tone that respects Silent and DND."
                ),
                PlumbReleaseHighlight(
                    icon = ReleaseIconKind.ANALYTICS,
                    title = "Month-end spending comparison",
                    detail = "Opt-in local notification on the 1st morning comparing completed month true expenses (excluding income and transfers) vs the prior month, with lock-screen privacy by default."
                ),
                PlumbReleaseHighlight(
                    icon = ReleaseIconKind.RELEASE_NOTES,
                    title = "Once-per-upgrade What's New",
                    detail = "Scannable release cards appear once after an app upgrade and remain browsable anytime in Settings without touching your ledger."
                )
            )
        ),
        PlumbReleaseEntry(
            versionCode = 3,
            versionLabel = "v1.0 · Build 3",
            releaseDate = "Dec 2026",
            headline = "Corrected Supabase publishable key for cloud sync",
            highlights = listOf(
                PlumbReleaseHighlight(
                    icon = ReleaseIconKind.CLOUD_SYNC,
                    title = "Verified cloud sync configuration",
                    detail = "Embedded the corrected Supabase publishable client key alongside the preserved signing certificate for seamless in-place upgrades."
                )
            )
        ),
        PlumbReleaseEntry(
            versionCode = 2,
            versionLabel = "v1.0 · Build 2",
            releaseDate = "Dec 2026",
            headline = "Cloud sync readiness & config verification",
            highlights = listOf(
                PlumbReleaseHighlight(
                    icon = ReleaseIconKind.SHIELD,
                    title = "Enabled Google sync link control",
                    detail = "Activated local BuildConfig wiring for Supabase sync and added automated checks confirming Google link readiness."
                )
            )
        ),
        PlumbReleaseEntry(
            versionCode = 1,
            versionLabel = "v1.0 · Build 1",
            releaseDate = "Dec 2026",
            headline = "Initial native Plumb Android release",
            highlights = listOf(
                PlumbReleaseHighlight(
                    icon = ReleaseIconKind.WALLET,
                    title = "Overview, Activity, Budgets & Accounts",
                    detail = "Full personal finance ledger with pace score, 50/30/20 mix, savings goals, accounts, credit utilization, splits, and offline UPI QR."
                ),
                PlumbReleaseHighlight(
                    icon = ReleaseIconKind.IMPORT,
                    title = "PDF statement & SMS review imports",
                    detail = "Local PDF statement parsing, smart auto-rules, and opt-in SMS review inbox with duplicate detection."
                ),
                PlumbReleaseHighlight(
                    icon = ReleaseIconKind.ANALYTICS,
                    title = "Tax Planner, PDF reports & backups",
                    detail = "Indian FY tax regime comparison, SIP/EMI/FD calculators, native PDF statements, and JSON backups."
                )
            )
        )
    )

    fun currentRelease(currentVersionCode: Int): PlumbReleaseEntry =
        entries.firstOrNull { it.versionCode == currentVersionCode } ?: entries.first()
}

/**
 * Pure upgrade check and SharedPreferences persistence for last-seen versionCode.
 */
object PlumbReleasePolicy {
    fun shouldShowWhatsNew(lastSeenVersionCode: Int, currentVersionCode: Int): Boolean =
        currentVersionCode > 0 && lastSeenVersionCode < currentVersionCode
}

class PlumbReleaseStore internal constructor(
    private val prefs: SharedPreferences
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    fun lastSeenVersionCode(): Int = prefs.getInt(KEY_LAST_SEEN_VERSION_CODE, 0)

    fun shouldShowFor(currentVersionCode: Int): Boolean =
        PlumbReleasePolicy.shouldShowWhatsNew(lastSeenVersionCode(), currentVersionCode)

    fun markVersionSeen(versionCode: Int) {
        if (versionCode > lastSeenVersionCode()) {
            prefs.edit().putInt(KEY_LAST_SEEN_VERSION_CODE, versionCode).apply()
        }
    }

    companion object {
        internal const val PREFS_NAME = "plumb_release_prefs_v1"
        internal const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
    }
}

package com.example.sms

import com.example.data.EntryType
import com.example.data.FinTrackConstants
import com.example.data.Transaction

enum class SmsDirection(val label: String) {
    DEBIT("Debit"),
    CREDIT("Credit")
}

enum class SmsInstrument(val label: String) {
    UPI("UPI"),
    CARD("Card"),
    NETBANKING("Netbanking"),
    ATM("ATM"),
    AUTOPAY("AutoPay"),
    SALARY("Salary"),
    WALLET("Wallet"),
    BNPL("BNPL"),
    BANK("Bank")
}

/**
 * Structured transaction draft extracted on-device from an Indian bank, card, or UPI SMS alert.
 * Intentionally holds NO raw SMS body — raw text is discarded immediately after parsing.
 */
data class SmsParsedDraft(
    val id: String,
    val fingerprint: String,
    val amount: Double,
    val direction: SmsDirection,
    val entryType: EntryType,
    val merchant: String,
    val bankName: String,
    val instrument: SmsInstrument,
    val last4: String? = null,
    val reference: String? = null,
    val balance: Double? = null,
    val timestampMillis: Long,
    val calendarDayIso: String,
    val suggestedCategory: String,
    val categoryConfidence: Float,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun sourceSummary(): String = buildString {
        append(bankName)
        append(" · ")
        append(instrument.label)
        if (!last4.isNullOrBlank()) {
            append(" · ••")
            append(last4)
        }
    }

    fun paymentMethodLabel(): String = when {
        instrument == SmsInstrument.UPI && bankName in UPI_APP_NAMES -> "UPI · $bankName"
        instrument == SmsInstrument.UPI && !last4.isNullOrBlank() -> "UPI · $bankName *$last4"
        instrument == SmsInstrument.UPI -> "UPI · $bankName"
        instrument == SmsInstrument.CARD && !last4.isNullOrBlank() -> "$bankName Card *$last4"
        instrument == SmsInstrument.CARD -> "$bankName Card"
        !last4.isNullOrBlank() -> "$bankName *$last4"
        else -> bankName
    }

    fun toLedgerTransaction(userId: String = ""): Transaction {
        val parts = FinTrackConstants.formatDateTimeParts(timestampMillis)
        val statusTag = when (entryType) {
            EntryType.INCOME -> "Income"
            EntryType.TRANSFER -> "Transfer"
            EntryType.EXPENSE -> if (instrument == SmsInstrument.AUTOPAY) "Recurring" else "Cleared"
        }
        val cleanCategory = when (entryType) {
            EntryType.TRANSFER -> "Transfer"
            EntryType.INCOME -> if (suggestedCategory in FinTrackConstants.INCOME_CATEGORIES) {
                suggestedCategory
            } else {
                "Other income"
            }
            EntryType.EXPENSE -> suggestedCategory.ifBlank { "Other" }
        }
        val structuredNote = buildList {
            add("From SMS · ${sourceSummary()}")
            reference?.takeIf { it.isNotBlank() }?.let { add("Ref $it") }
        }.joinToString(" · ")

        return Transaction(
            id = "",
            userId = userId,
            merchant = merchant.ifBlank { "Bank transaction" },
            amount = amount,
            category = cleanCategory,
            paymentMethod = paymentMethodLabel(),
            statusTag = statusTag,
            monthKey = parts.monthKey,
            dateLabel = parts.dateLabel,
            timeLabel = parts.timeLabel,
            occurredAtMillis = timestampMillis,
            recurring = instrument == SmsInstrument.AUTOPAY,
            note = structuredNote,
            refNumber = reference?.takeIf { it.isNotBlank() }
        )
    }

    companion object {
        private val UPI_APP_NAMES = setOf("Google Pay", "PhonePe", "Paytm", "BHIM", "Amazon Pay")
    }
}

data class SmsEnqueueResult(
    val added: List<SmsParsedDraft>,
    val skippedDuplicates: Int
)

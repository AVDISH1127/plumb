package com.example.sms

import com.example.data.AutoRule
import com.example.data.EntryType
import com.example.data.FinTrackConstants
import com.example.data.Transaction
import com.example.domain.IndiaFinanceEngine
import com.example.domain.IndiaSmsParser
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Pure, on-device Indian bank, card, UPI, wallet, and BNPL SMS parser.
 * Never logs, persists, or retains the raw SMS string.
 */
object SmsCaptureParser {

    private val NON_TXN_HARD_REJECT_RE = Regex(
        """\b(?:otp|one[\s\-]*time[\s\-]*pass(?:word|code)|verification\s*code|auth(?:entication)?\s*code|do\s+not\s+share|never\s+share|secret\s+code|m-?pin|t-?pin|cvv\b|valid\s+for\s+\d+\s*(?:min|sec))\b""",
        RegexOption.IGNORE_CASE
    )

    private val KYC_REJECT_RE = Regex(
        """\b(?:re-?kyc|video\s*kyc|complete\s+(?:your\s+)?kyc|update\s+(?:your\s+)?(?:kyc|pan|aadhaar|mobile|email)|kyc\s+(?:is\s+)?(?:pending|due|expired|required))\b""",
        RegexOption.IGNORE_CASE
    )

    private val PROMO_REJECT_RE = Regex(
        """\b(?:pre[\-\s]?approved|apply\s+now|hurry|limited\s+(?:time|period)\s+offer|exclusive\s+offer|instant\s+(?:personal\s+)?loan|upgrade\s+your\s+card|use\s+code|promo\s*code|coupon\s*code|click\s+here\s+to\s+avail|congratulations!?\s+you\s+(?:are\s+)?eligible|flat\s+\d+%\s+off|up\s*to\s+\d+%\s+(?:off|cashback)|get\s+(?:rs\.?|inr|₹)\s*\d+\s*(?:off|cashback|bonus|voucher)|win\s+(?:rs\.?|inr|₹))\b""",
        RegexOption.IGNORE_CASE
    )

    private val FAILED_REJECT_RE = Regex(
        """\b(?:transaction\s+(?:has\s+)?(?:failed|been\s+declined|was\s+declined)|(?:payment|txn)\s+(?:failed|declined|unsuccessful|rejected)|could\s+not\s+be\s+processed|insufficient\s+(?:balance|funds)|declined\s+due\s+to|cannot\s+be\s+processed)\b""",
        RegexOption.IGNORE_CASE
    )

    private val BILL_DUE_REMINDER_RE = Regex(
        """\b(?:is\s+due\s+on|due\s+date|due\s+by|minimum\s+(?:amount\s+)?due|total\s+(?:amount\s+)?due|min\.?\s*amt\.?\s*due|statement\s+(?:for|is)\s+(?:ready|generated)|please\s+pay\s+(?:before|by)|kindly\s+pay|will\s+be\s+(?:auto[\-\s]?)?debited|to\s+be\s+(?:auto[\-\s]?)?debited|scheduled\s+(?:for|to\s+be)\s+(?:auto[\-\s]?)?debit|maintain\s+sufficient\s+balance|payment\s+reminder|upcoming\s+(?:emi|bill|mandate|autopay)|bill\s+of\s+(?:rs\.?|inr|₹)[^.;\n]{1,40}\bis\s+due)\b""",
        RegexOption.IGNORE_CASE
    )

    private val DEBIT_VERB_RE = Regex(
        """\b(?:auto[\-\s]?debited|debited(?:\s+(?:for|by|with))?|spent|spending|withdrawn|paid|sent|charged|deducted|used\s+for|thank\s+you\s+for\s+using|purchase\s+of|mandate\s+executed|transferred\s+to|debit\s+of)\b""",
        RegexOption.IGNORE_CASE
    )

    private val CREDIT_VERB_RE = Regex(
        """\b(?:credited(?:\s+(?:with|by|for))?|received|refund(?:ed)?|reversed|reversal\s+of|deposited|cashback\s+(?:of|credited)|credit\s+of)\b""",
        RegexOption.IGNORE_CASE
    )

    private val BALANCE_CLAUSE_RE = Regex(
        """(?:^|[.;,\s])((?:Avl\.?\s*(?:Bal(?:ance)?|Lmt|Limit)|Avail(?:able)?\s*(?:Bal(?:ance)?|Lmt|Limit)|Clear\s*Bal(?:ance)?|Ledger\s*Bal(?:ance)?|Total\s*(?:Bal(?:ance)?|Limit)|Curr(?:ent)?\s*Bal(?:ance)?|Bal(?:ance)?\s*[:\-]|Updated\s+Bal(?:ance)?|Remaining\s+(?:Bal(?:ance)?|Limit))(?:\s*(?:is|of|:|\-))?\s*(?:(?:Rs\.?|INR|₹)\s*)?(?:[0-9]{1,3}(?:,[0-9]{2,3})+(?:\.\d{1,2})?|[0-9]+(?:\.\d{1,2})?)(?:\s*(?:INR|Rs\.?))?)""",
        RegexOption.IGNORE_CASE
    )

    private val CURRENCY_AMOUNT_RE = Regex(
        """(?:^|[\s(:;,\-])(?:Rs\.?|INR|₹)\s*([0-9]{1,3}(?:,[0-9]{2,3})+(?:\.\d{1,2})?|[0-9]+(?:\.\d{1,2})?)(?!\d)""",
        RegexOption.IGNORE_CASE
    )

    private val TRAILING_CURRENCY_AMOUNT_RE = Regex(
        """\b([0-9]{1,3}(?:,[0-9]{2,3})+(?:\.\d{1,2})?|[0-9]+(?:\.\d{1,2})?)\s*(?:INR|Rs\.?)\b""",
        RegexOption.IGNORE_CASE
    )

    private val SALARY_RE = Regex("""\b(?:salary|payroll|stipend|wages?)\b""", RegexOption.IGNORE_CASE)
    private val AUTOPAY_RE = Regex(
        """\b(?:autopay|auto[\-\s]?pay|auto[\-\s]?debit|standing\s+instruction|e[\-\s]?mandate|upi\s+mandate|nach|si\s+hub|recurring\s+(?:payment|mandate))\b""",
        RegexOption.IGNORE_CASE
    )
    private val ATM_RE = Regex("""\b(?:atm(?:\s+wdl|\s+cash)?|cash\s+w(?:ith)?d(?:rawa)?l|nfs\s+cash)\b""", RegexOption.IGNORE_CASE)
    private val UPI_RE = Regex("""\b(?:upi|vpa|gpay|google\s*pay|phonepe|paytm\s*upi|bhim|p2m|p2a|p2p)\b|[a-zA-Z0-9._\-]{2,}@[a-zA-Z]{2,}""", RegexOption.IGNORE_CASE)
    private val CARD_RE = Regex(
        """\b(?:credit\s*card|debit\s*card|cc\s*(?:xx|\*\*|ending|\d{4})|dc\s*(?:xx|\*\*|ending|\d{4})|card\s*(?:no\.?|ending|xx|\*\*|\*|\d{4})|amex|american\s+express|onecard|mastercard|visa|rupay\s+card|pos\s+txn|avl\.?\s*(?:lmt|limit)|available\s+limit)\b""",
        RegexOption.IGNORE_CASE
    )
    private val BNPL_RE = Regex("""\b(?:simpl|lazypay|postpe|slice\s+(?:borrow|mini|pay)|pay\s*later|bnpl)\b""", RegexOption.IGNORE_CASE)
    private val WALLET_RE = Regex("""\b(?:wallet|amazon\s+pay\s+balance|paytm\s+wallet|phonepe\s+wallet|mobikwik)\b""", RegexOption.IGNORE_CASE)
    private val NETBANKING_RE = Regex("""\b(?:neft|imps|rtgs|net\s*banking|netbanking)\b""", RegexOption.IGNORE_CASE)

    private val BANK_PATTERNS: List<Pair<String, Regex>> = listOf(
        "HDFC Bank" to Regex("""\b(?:hdfc\s*bank|hdfcbk|hdfc)\b""", RegexOption.IGNORE_CASE),
        "ICICI Bank" to Regex("""\b(?:icici\s*bank|icicib|icici)\b""", RegexOption.IGNORE_CASE),
        "SBI" to Regex("""\b(?:state\s+bank\s+of\s+india|sbi\s*card|sbiupi|sbipsg|sbibnk|sbi)\b""", RegexOption.IGNORE_CASE),
        "Axis Bank" to Regex("""\b(?:axis\s*bank|axisbk|axis)\b""", RegexOption.IGNORE_CASE),
        "Kotak Mahindra" to Regex("""\b(?:kotak\s*(?:mahindra)?\s*bank|kotakb|kotak)\b""", RegexOption.IGNORE_CASE),
        "IDFC FIRST Bank" to Regex("""\b(?:idfc\s*first(?:\s*bank)?|idfcfb|idfc)\b""", RegexOption.IGNORE_CASE),
        "AU Small Finance" to Regex("""\b(?:au\s*small\s*finance|au\s*bank|aubank|aubnk)\b""", RegexOption.IGNORE_CASE),
        "Federal Bank" to Regex("""\b(?:federal\s*bank|fedbnk|federal|fi\s+money|jupiter\s+federal)\b""", RegexOption.IGNORE_CASE),
        "Yes Bank" to Regex("""\b(?:yes\s*bank|yesbnk)\b""", RegexOption.IGNORE_CASE),
        "RBL Bank" to Regex("""\b(?:rbl\s*bank|rblbnk|rbl)\b""", RegexOption.IGNORE_CASE),
        "IndusInd Bank" to Regex("""\b(?:indusind\s*bank|indusb|indusind)\b""", RegexOption.IGNORE_CASE),
        "Bank of Baroda" to Regex("""\b(?:bank\s+of\s+baroda|bob\s*(?:bank|card|txn)|bobtxn|bob)\b""", RegexOption.IGNORE_CASE),
        "Canara Bank" to Regex("""\b(?:canara\s*bank|canbnk|canara)\b""", RegexOption.IGNORE_CASE),
        "Union Bank" to Regex("""\b(?:union\s*bank(?:\s+of\s+india)?|unionb)\b""", RegexOption.IGNORE_CASE),
        "IDBI Bank" to Regex("""\b(?:idbi\s*bank|idbibk|idbi)\b""", RegexOption.IGNORE_CASE),
        "Punjab National Bank" to Regex("""\b(?:punjab\s+national\s*bank|pnbsms|pnb)\b""", RegexOption.IGNORE_CASE),
        "Bandhan Bank" to Regex("""\b(?:bandhan\s*bank|bandhn|bandhan)\b""", RegexOption.IGNORE_CASE),
        "DBS Bank" to Regex("""\b(?:dbs\s*bank|digibank|dbsbk|dbs)\b""", RegexOption.IGNORE_CASE),
        "Standard Chartered" to Regex("""\b(?:standard\s*chartered|sc\s*bank|scbank|scb)\b""", RegexOption.IGNORE_CASE),
        "American Express" to Regex("""\b(?:american\s*express|amexin|amex)\b""", RegexOption.IGNORE_CASE),
        "OneCard" to Regex("""\b(?:onecard|one\s*card|onecar)\b""", RegexOption.IGNORE_CASE),
        "Slice" to Regex("""\b(?:slice\s*(?:card|pay|upi|mini)?|slicei)\b""", RegexOption.IGNORE_CASE),
        "CRED" to Regex("""\b(?:cred\s*(?:pay|club|upi)?|credcl)\b""", RegexOption.IGNORE_CASE),
        "Google Pay" to Regex("""\b(?:google\s*pay|gpay|gpayin)\b""", RegexOption.IGNORE_CASE),
        "PhonePe" to Regex("""\b(?:phonepe|phonpe)\b""", RegexOption.IGNORE_CASE),
        "Paytm" to Regex("""\b(?:paytm(?:\s+payments\s+bank)?|paytmb)\b""", RegexOption.IGNORE_CASE),
        "BHIM" to Regex("""\b(?:bhim(?:\s*upi)?|bhimup)\b""", RegexOption.IGNORE_CASE),
        "Amazon Pay" to Regex("""\b(?:amazon\s*pay|amzpay)\b""", RegexOption.IGNORE_CASE),
        "Simpl" to Regex("""\b(?:simpl\s*pay|simpl)\b""", RegexOption.IGNORE_CASE),
        "LazyPay" to Regex("""\b(?:lazypay|lazy\s*pay)\b""", RegexOption.IGNORE_CASE),
        "MobiKwik" to Regex("""\b(?:mobikwik)\b""", RegexOption.IGNORE_CASE)
    )

    private val VPA_BANK_FALLBACK_PATTERNS: List<Pair<String, Regex>> = listOf(
        "HDFC Bank" to Regex("""@okhdfcbank\b""", RegexOption.IGNORE_CASE),
        "ICICI Bank" to Regex("""@(?:okicici|icici)\b""", RegexOption.IGNORE_CASE),
        "SBI" to Regex("""@(?:oksbi|sbi)\b""", RegexOption.IGNORE_CASE),
        "Axis Bank" to Regex("""@(?:okaxis|axl)\b""", RegexOption.IGNORE_CASE),
        "Kotak Mahindra" to Regex("""@kotak\b""", RegexOption.IGNORE_CASE),
        "Yes Bank" to Regex("""@ybl\b""", RegexOption.IGNORE_CASE),
        "Paytm" to Regex("""@paytm\b""", RegexOption.IGNORE_CASE),
        "Amazon Pay" to Regex("""@apl\b""", RegexOption.IGNORE_CASE)
    )

    private val MONTHS = mapOf(
        "jan" to 1, "january" to 1, "feb" to 2, "february" to 2,
        "mar" to 3, "march" to 3, "apr" to 4, "april" to 4,
        "may" to 5, "jun" to 6, "june" to 6, "jul" to 7, "july" to 7,
        "aug" to 8, "august" to 8, "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10, "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12
    )
    private const val MON_PAT = "jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?"

    private val EXTRA_CATEGORY_RULES: List<Pair<String, Regex>> = listOf(
        "Housing" to Regex("""\b(?:rent|nobroker[a-z]*|mygate[a-z]*|adda|society\s+maintenance|house\s+rent|flat\s+rent|pg\s+rent|landlord)\b""", RegexOption.IGNORE_CASE),
        "Education" to Regex("""\b(?:udemy[a-z]*|coursera[a-z]*|byju[a-z]*|unacademy[a-z]*|upgrad[a-z]*|tuition|school\s+fee|college\s+fee|exam\s+fee|books?|kindle|audible)\b""", RegexOption.IGNORE_CASE),
        "Groceries" to Regex("""\b(?:bigbasket[a-z]*|blinkit[a-z]*|zepto[a-z]*|instamart[a-z]*|dmart[a-z]*|d-mart|jiomart[a-z]*|reliance\s*(?:fresh|smart)|more\s*retail|licious[a-z]*|country\s*delight|milk\s*basket|dunzo[a-z]*|kirana|supermarket|grocery|groceries|dairy)\b""", RegexOption.IGNORE_CASE),
        "Food out" to Regex("""\b(?:swiggy[a-z]*|zomato[a-z]*|dominos?|domino'?s|mcdonald[a-z]*|kfc|starbucks[a-z]*|third\s*wave|blue\s*tokai|haldiram[a-z]*|barbeque|subway|burger\s*king|chaayos|chai\s*point|faasos|behrouz|eatfit|box8|pizza\s*hut|cafe|coffee|restaurant|dining|biryani|bakery)\b""", RegexOption.IGNORE_CASE),
        "Transport" to Regex("""\b(?:uber[a-z]*|ola(?:cabs|electric|auto|money)?|rapido[a-z]*|blusmart[a-z]*|metro|dmrc|bmrc|irctc[a-z]*|redbus[a-z]*|makemytrip[a-z]*|goibibo[a-z]*|yatra|cleartrip|indigo|air\s*india|vistara|akasa|spicejet|fastag[a-z]*|toll|fuel|petrol|diesel|hpcl|bpcl|iocl|indian\s*oil|bharat\s*petroleum|shell|parking)\b""", RegexOption.IGNORE_CASE),
        "Health" to Regex("""\b(?:apollo[a-z]*|medplus[a-z]*|pharmeasy[a-z]*|netmeds[a-z]*|1mg|tata\s*1mg|practo[a-z]*|dr\s*lal|thyrocare|pathlabs?|pharmacy|chemist|hospital|clinic|doctor|dentist|gym|cult\.?fit)\b""", RegexOption.IGNORE_CASE),
        "Bills" to Regex("""\b(?:airtel[a-z]*|jio(?:fiber|pay|postpaid|prepaid)?|vodafone|vi\s*(?:postpaid|prepaid)?|bsnl|act\s*fibernet|hathway|tata\s*play|dish\s*tv|d2h|electricity|tata\s*power|bescom|msedcl|mseb|adani\s*electricity|torrent\s*power|cesc|mahavitaran|indane|hp\s*gas|bharat\s*gas|mahanagar\s*gas|igl|broadband|wifi|recharge|insurance|lic|policybazaar|emi|loan|bbps|utility)\b""", RegexOption.IGNORE_CASE),
        "Shopping" to Regex("""\b(?:amazon(?!\s*pay\s*(?:wallet|load))|flipkart[a-z]*|myntra[a-z]*|ajio[a-z]*|nykaa[a-z]*|meesho[a-z]*|zudio|westside|lifestyle|croma|reliance\s*digital|vijay\s*sales|pantaloons|max\s*fashion|tata\s*cliq|firstcry|decathlon|ikea|uniqlo|zara|h&m|apple\s*store|lenskart[a-z]*|mamaearth[a-z]*)\b""", RegexOption.IGNORE_CASE),
        "Fun" to Regex("""\b(?:bookmyshow[a-z]*|pvr|inox|cinepolis|netflix[a-z]*|spotify[a-z]*|hotstar[a-z]*|jiohotstar[a-z]*|disney|prime\s*video|sonyliv|zee5|jiocinema|youtube\s*premium|steam|playstation|xbox|google\s*play|apple\.com/bill)\b""", RegexOption.IGNORE_CASE)
    )

    /**
     * Parse a single raw SMS message into a structured [SmsParsedDraft], or return `null`
     * for non-transactions (OTPs, promos, KYC, bill-due reminders, failed txns, or unclear alerts).
     * The raw text is never stored or logged.
     */
    fun parse(
        rawSms: String,
        senderHeader: String? = null,
        receivedAtMillis: Long = System.currentTimeMillis(),
        autoRules: List<AutoRule> = emptyList(),
        existingTransactions: List<Transaction> = emptyList()
    ): SmsParsedDraft? {
        val text = rawSms.replace(Regex("\\s+"), " ").trim()
        if (text.length < 10) return null

        // 1. Hard non-transaction rejections
        if (NON_TXN_HARD_REJECT_RE.containsMatchIn(text)) return null
        if (KYC_REJECT_RE.containsMatchIn(text)) return null
        if (FAILED_REJECT_RE.containsMatchIn(text)) return null
        if (PROMO_REJECT_RE.containsMatchIn(text)) return null

        // Bill-due / upcoming mandate / statement reminders without completed debit/credit
        if (BILL_DUE_REMINDER_RE.containsMatchIn(text)) {
            val cleanedFuture = text
                .replace(Regex("""\b(?:will|to|scheduled\s+to)\s+be\s+(?:auto[\-\s]?)?debited\b""", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("""\bauto[\-\s]?debit\s+(?:of|for)\b""", RegexOption.IGNORE_CASE), " ")
            val hasCompletedDebit = Regex("""\b(?:has\s+been\s+debited|is\s+debited|was\s+debited|successfully\s+paid|paid\s+(?:rs\.?|inr|₹)|spent\s+(?:rs\.?|inr|₹))\b""", RegexOption.IGNORE_CASE)
                .containsMatchIn(cleanedFuture)
            if (!hasCompletedDebit) return null
        }

        // 2. Determine direction (must have clear debit or credit signal)
        val direction = detectDirection(text) ?: return null

        // 3. Extract balance first, then strip balance clauses to extract exact transaction amount
        val balance = extractBalance(text)
        val amount = extractTransactionAmount(text) ?: return null
        if (amount <= 0.0 || amount > 50_000_000.0) return null

        // 4. Structured metadata
        val bankName = detectBankOrApp(text, senderHeader)
        val instrument = detectInstrument(text, direction, bankName)
        val last4 = extractLast4(text)
        val reference = extractReference(text)
        val (timestampMillis, calendarDayIso) = extractTimestampAndDay(text, receivedAtMillis)
        val entryType = determineEntryType(text, direction, instrument)
        val merchant = extractMerchant(text, direction, entryType, instrument, bankName)

        // 5. Category suggestion + confidence
        val (category, confidence) = suggestCategoryWithConfidence(
            entryType = entryType,
            merchant = merchant,
            contextHints = "$bankName ${instrument.label} $merchant",
            autoRules = autoRules,
            existingTransactions = existingTransactions
        )

        // 6. Dedupe fingerprint (direction + amount + reference/last4 + calendar day)
        val fingerprint = buildFingerprint(
            direction = direction,
            amount = amount,
            reference = reference,
            last4 = last4,
            calendarDayIso = calendarDayIso
        )

        return SmsParsedDraft(
            id = "smsdraft_${fingerprint.hashCode().toUInt().toString(16)}",
            fingerprint = fingerprint,
            amount = amount,
            direction = direction,
            entryType = entryType,
            merchant = merchant,
            bankName = bankName,
            instrument = instrument,
            last4 = last4,
            reference = reference,
            balance = balance,
            timestampMillis = timestampMillis,
            calendarDayIso = calendarDayIso,
            suggestedCategory = category,
            categoryConfidence = confidence,
            createdAtMillis = receivedAtMillis
        )
    }

    /**
     * Parses one or more SMS messages separated by blank lines or newlines.
     * Non-transaction lines are ignored. Deduplicates within the same batch by fingerprint.
     */
    fun parseBatch(
        rawBatchText: String,
        receivedAtMillis: Long = System.currentTimeMillis(),
        autoRules: List<AutoRule> = emptyList(),
        existingTransactions: List<Transaction> = emptyList()
    ): List<SmsParsedDraft> {
        val trimmed = rawBatchText.trim()
        if (trimmed.isEmpty()) return emptyList()

        val blocks = splitBatchMessages(trimmed)
        val seenFingerprints = HashSet<String>()
        val results = mutableListOf<SmsParsedDraft>()

        blocks.forEach { block ->
            val draft = parse(
                rawSms = block,
                senderHeader = null,
                receivedAtMillis = receivedAtMillis,
                autoRules = autoRules,
                existingTransactions = existingTransactions
            )
            if (draft != null && seenFingerprints.add(draft.fingerprint)) {
                results.add(draft)
            }
        }
        return results
    }

    fun buildFingerprint(
        direction: SmsDirection,
        amount: Double,
        reference: String?,
        last4: String?,
        calendarDayIso: String
    ): String {
        val normAmt = String.format(Locale.US, "%.2f", amount)
        val cleanRef = reference?.trim()?.uppercase(Locale.US)?.replace(Regex("[^A-Z0-9]"), "").orEmpty()
        val cleanLast4 = last4?.trim()?.filter { it.isDigit() }?.takeLast(4).orEmpty()
        val idPart = when {
            cleanRef.isNotEmpty() -> "ref:$cleanRef"
            cleanLast4.length == 4 -> "last4:$cleanLast4"
            else -> "none"
        }
        return "${direction.name}|$normAmt|$idPart|$calendarDayIso"
    }

    /**
     * Checks whether a parsed draft looks like a duplicate of an already-saved ledger transaction.
     */
    fun findExistingDuplicateWarning(
        draft: SmsParsedDraft,
        existingTransactions: List<Transaction>
    ): String? {
        val draftRef = draft.reference?.trim().orEmpty()
        if (draftRef.isNotEmpty()) {
            existingTransactions.firstOrNull { tx ->
                !tx.refNumber.isNullOrBlank() && tx.refNumber.trim().equals(draftRef, ignoreCase = true)
            }?.let { match ->
                return "Possible duplicate of ${match.merchant} (Ref $draftRef)"
            }
        }

        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val match = existingTransactions.firstOrNull { tx ->
            val txDay = dayFmt.format(Date(tx.occurredAtMillis))
            val sameDay = txDay == draft.calendarDayIso
            val sameAmount = abs(tx.amount - draft.amount) < 0.01
            val sameDirection = when (draft.direction) {
                SmsDirection.CREDIT -> tx.statusTag.equals("Income", ignoreCase = true) ||
                    tx.category in FinTrackConstants.INCOME_CATEGORIES
                SmsDirection.DEBIT -> !tx.statusTag.equals("Income", ignoreCase = true) &&
                    tx.category !in FinTrackConstants.INCOME_CATEGORIES
            }
            sameDay && sameAmount && sameDirection
        } ?: return null

        return "Possible duplicate of ${match.merchant} on ${match.dateLabel}"
    }

    private fun detectDirection(text: String): SmsDirection? {
        // ICICI/SBI/Axis alerts say: "Acct XX1234 debited for Rs 500; SWIGGY credited."
        val cleaned = if (DEBIT_VERB_RE.containsMatchIn(text)) {
            text.replace(Regex("""[;,]\s*[^;.,\n]{1,60}?\bcredited\b""", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("""\band\s+credited\s+to\b[^.;\n]*""", RegexOption.IGNORE_CASE), " ")
        } else {
            text
        }

        // Reject standalone future-tense debit phrasing
        val withoutFuture = cleaned.replace(
            Regex("""\b(?:will|to|shall)\s+be\s+(?:auto[\-\s]?)?debited\b""", RegexOption.IGNORE_CASE),
            " "
        )

        val debitMatch = DEBIT_VERB_RE.find(withoutFuture)
        val creditMatch = CREDIT_VERB_RE.find(withoutFuture)
        if (debitMatch == null && creditMatch == null) return null

        // Refund / reversal explicitly indicates money coming back -> CREDIT
        if (Regex("""\b(?:refund(?:ed)?|reversed|reversal\s+of|cashback\s+(?:credited|received))\b""", RegexOption.IGNORE_CASE)
                .containsMatchIn(withoutFuture)
        ) {
            return SmsDirection.CREDIT
        }

        if (debitMatch != null && creditMatch == null) return SmsDirection.DEBIT
        if (creditMatch != null && debitMatch == null) return SmsDirection.CREDIT
        return if (debitMatch!!.range.first <= creditMatch!!.range.first) SmsDirection.DEBIT else SmsDirection.CREDIT
    }

    private fun extractBalance(text: String): Double? {
        val m = BALANCE_CLAUSE_RE.find(text) ?: return null
        val clause = m.groupValues[1]
        val amtMatch = CURRENCY_AMOUNT_RE.find(clause)
            ?: TRAILING_CURRENCY_AMOUNT_RE.find(clause)
            ?: Regex("""[:\-]\s*([0-9]{1,3}(?:,[0-9]{2,3})+(?:\.\d{1,2})?|[0-9]+(?:\.\d{1,2})?)(?!\d)""").find(clause)
            ?: return null
        return amtMatch.groupValues[1].replace(",", "").toDoubleOrNull()
    }

    private fun extractTransactionAmount(text: String): Double? {
        val stripped = text.replace(BALANCE_CLAUSE_RE, " ")
        for (m in CURRENCY_AMOUNT_RE.findAll(stripped)) {
            val v = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: continue
            if (v > 0.0) return v
        }
        for (m in TRAILING_CURRENCY_AMOUNT_RE.findAll(stripped)) {
            val v = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: continue
            if (v > 0.0) return v
        }
        return null
    }

    private fun detectBankOrApp(text: String, senderHeader: String?): String {
        val header = senderHeader.orEmpty()
        if (header.isNotBlank()) {
            BANK_PATTERNS.firstOrNull { (_, rx) -> rx.containsMatchIn(header) }?.let { return it.first }
        }
        val withoutVpas = text.replace(Regex("""[a-zA-Z0-9._\-]+@[a-zA-Z0-9.\-]+"""), " ")
        BANK_PATTERNS.firstOrNull { (_, rx) -> rx.containsMatchIn(withoutVpas) }?.let { return it.first }
        VPA_BANK_FALLBACK_PATTERNS.firstOrNull { (_, rx) -> rx.containsMatchIn(text) }?.let { return it.first }
        return "Bank Alert"
    }

    private fun detectInstrument(text: String, direction: SmsDirection, bankName: String): SmsInstrument {
        return when {
            direction == SmsDirection.CREDIT && SALARY_RE.containsMatchIn(text) -> SmsInstrument.SALARY
            AUTOPAY_RE.containsMatchIn(text) -> SmsInstrument.AUTOPAY
            ATM_RE.containsMatchIn(text) -> SmsInstrument.ATM
            BNPL_RE.containsMatchIn(text) || bankName in setOf("Simpl", "LazyPay") -> SmsInstrument.BNPL
            WALLET_RE.containsMatchIn(text) || bankName == "MobiKwik" -> SmsInstrument.WALLET
            CARD_RE.containsMatchIn(text) || bankName in setOf("American Express", "OneCard") -> SmsInstrument.CARD
            UPI_RE.containsMatchIn(text) || bankName in setOf("Google Pay", "PhonePe", "Paytm", "BHIM", "Amazon Pay") -> SmsInstrument.UPI
            NETBANKING_RE.containsMatchIn(text) -> SmsInstrument.NETBANKING
            else -> SmsInstrument.BANK
        }
    }

    private fun determineEntryType(text: String, direction: SmsDirection, instrument: SmsInstrument): EntryType {
        if (direction == SmsDirection.CREDIT) return EntryType.INCOME
        if (instrument == SmsInstrument.ATM) return EntryType.TRANSFER
        val isExplicitSelfTransfer = Regex(
            """\b(?:self[\s\-]?transfer|own\s+(?:a/c|acct|account)|credit\s*card\s+bill|cc\s+bill|card\s+bill\s+payment|wallet\s+(?:load|top[\-\s]?up|reload)|(?:loaded|added)\s+(?:money\s+)?to\s+(?:your\s+)?(?:paytm|phonepe|amazon\s+pay|mobikwik)?\s*wallet|transfer(?:red)?\s+to\s+own)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(text)
        if (isExplicitSelfTransfer) return EntryType.TRANSFER
        return EntryType.EXPENSE
    }

    private fun extractLast4(text: String): String? {
        val stripped = text.replace(BALANCE_CLAUSE_RE, " ")
        val patterns = listOf(
            Regex("""\b(?:a/c|acct|account|ac)\s*(?:no\.?|number)?\s*(?:ending(?:\s+with)?|is)?\s*[:.\-#*\s]*(?:[xX*.]{0,10})(\d{4})\b""", RegexOption.IGNORE_CASE),
            Regex("""\b(?:credit\s+|debit\s+)?card\s*(?:no\.?|number|ending(?:\s+with)?)?\s*[:.\-#*\s]*(?:[xX*.]{0,10})(\d{4})\b""", RegexOption.IGNORE_CASE),
            Regex("""\bending(?:\s+with)?\s*[:.\-#*\s]*(\d{4})\b""", RegexOption.IGNORE_CASE),
            Regex("""(?:^|[\s\-/(])(?:XX+|X|\*\*+|\*|\.{2,3})(\d{4})\b""")
        )
        for (rx in patterns) {
            val found = rx.find(stripped)?.groupValues?.getOrNull(1)
            if (!found.isNullOrBlank() && found.length == 4) return found
        }
        return null
    }

    private fun extractReference(text: String): String? {
        val patterns = listOf(
            Regex("""\b(?:UPI\s*Ref(?:\s*No\.?)?|Ref(?:erence)?\s*(?:No\.?|ID|#)?|RRN|UTR(?:\s*No\.?)?|Txn\s*ID|Transaction\s*ID)(?:\s*[:#\-]|\s+is)?\s*([A-Z0-9]{6,24})\b""", RegexOption.IGNORE_CASE),
            Regex("""\bUPI\s*[:/]\s*(?:P2[AMP]\s*/\s*)?(\d{10,16})\b""", RegexOption.IGNORE_CASE),
            Regex("""\b(?:IMPS|NEFT|RTGS)\s*[:/\-]\s*([A-Z0-9]{8,22})\b""", RegexOption.IGNORE_CASE),
            Regex("""\b(\d{12})\b""")
        )
        patterns.forEachIndexed { idx, rx ->
            val m = rx.find(text) ?: return@forEachIndexed
            val v = m.groupValues[1].trim()
            if (idx == 0 && !v.any { it.isDigit() }) return@forEachIndexed
            if (v.length >= 6) return v
        }
        return null
    }

    private fun extractMerchant(
        text: String,
        direction: SmsDirection,
        entryType: EntryType,
        instrument: SmsInstrument,
        bankName: String
    ): String {
        // 1. Explicit UPI handle (with optional "VPA" keyword and optional name in parentheses)
        Regex("""\b(?:to|from|towards)\s+(?:VPA\s+)?([a-zA-Z0-9._\-]+@[a-zA-Z0-9.\-]+)(?:\s*\(([^)]+)\))?""", RegexOption.IGNORE_CASE)
            .find(text)?.let { m ->
                val vpa = m.groupValues[1].trim()
                val paren = m.groupValues.getOrNull(2)?.takeIf {
                    it.isNotBlank() && !Regex("""\b(?:ref|rrn|upi|txn)\b""", RegexOption.IGNORE_CASE).containsMatchIn(it)
                }?.let { cleanMerchant(it) }.orEmpty()
                return (if (paren.isNotEmpty()) paren else formatVpaOrMerchant(vpa)).take(60)
            }

        // 2. ICICI/bank style "; MERCHANT credited"
        Regex(""";\s*([^;.\n]{2,60}?)\s+\bcredited\b""", RegexOption.IGNORE_CASE)
            .find(text)?.let { m ->
                val c = cleanMerchant(m.groupValues[1])
                if (c.isNotEmpty() && !isAccountPhrase(c)) return formatVpaOrMerchant(c)
            }

        // 3. "Info: UPI/P2M/123456789012/SWIGGY" or "Info: NEFT/ACME CORP"
        Regex("""\bInfo\s*[:\-]\s*([^\n.;]+)""", RegexOption.IGNORE_CASE)
            .find(text)?.let { m ->
                val parts = cleanMerchant(m.groupValues[1]).split("/").map { it.trim() }.filter { part ->
                    part.isNotEmpty() && !Regex("""^(?:UPI|P2M|P2A|P2P|NEFT|IMPS|RTGS|DR|CR|TXN|UTR|REF|BIL|INFT|\d{6,}|X+\d+)$""", RegexOption.IGNORE_CASE).matches(part)
                }
                val candidate = cleanMerchant(parts.lastOrNull().orEmpty())
                if (candidate.isNotEmpty() && !isAccountPhrase(candidate)) return formatVpaOrMerchant(candidate)
            }

        // 4. SBI style "trf to MERCHANT Refno ..."
        Regex("""\btrf\s+(?:to|from)\s+([A-Za-z0-9@&'._*\-\s]{2,55}?)(?=\s+\bRef|\s+\bUPI|\s+\bAvl|\s+\bon\s+\d|[.;\n]|$)""", RegexOption.IGNORE_CASE)
            .find(text)?.let { m ->
                val c = cleanMerchant(m.groupValues[1])
                if (c.isNotEmpty() && !isAccountPhrase(c)) return formatVpaOrMerchant(c)
            }

        // 5. "at MERCHANT" (card POS / online spends)
        Regex("""\bat\s+([A-Za-z0-9][A-Za-z0-9@&'._*\-/\s]{1,60}?)(?=\s+\bon\s+\d|\s+\bvia\b|\s+\busing\b|\s+\bRef\b|\s+\bRRN\b|\s+\bUTR\b|\s+\bUPI\b|\s+\bAvl\b|\s+\bAvail\b|[.;\n]|$)""", RegexOption.IGNORE_CASE)
            .findAll(text).forEach { m ->
                val c = cleanMerchant(m.groupValues[1])
                if (c.isNotEmpty() && !Regex("""^\d{1,2}:\d{2}""").containsMatchIn(c) && !isAccountPhrase(c)) {
                    return formatVpaOrMerchant(c)
                }
            }

        // 6. "towards / to / from MERCHANT"
        Regex("""\b(?:towards|paid\s+to|sent\s+to|transferred\s+to|received\s+from|to|from)\s+(?:VPA\s+)?([A-Za-z0-9@][A-Za-z0-9@&'._*\-\s]{1,60}?)(?=\s+\bon\s+\d|\s+\bvia\b|\s+\busing\b|\s+\bRef\b|\s+\bRRN\b|\s+\bUTR\b|\s+\bUPI\b|\s+\bAvl\b|\s+\bAvail\b|[.;\n]|$)""", RegexOption.IGNORE_CASE)
            .findAll(text).forEach { m ->
                val c = cleanMerchant(m.groupValues[1])
                if (c.isNotEmpty() && !isAccountPhrase(c) && !isBankNameOnly(c, bankName)) {
                    return formatVpaOrMerchant(c)
                }
            }

        // 7. Standalone UPI handle anywhere in SMS
        Regex("""\b([a-zA-Z0-9._\-]{2,}@[a-zA-Z0-9.\-]{2,})\b""").find(text)?.let { m ->
            return formatVpaOrMerchant(m.groupValues[1])
        }

        return when {
            entryType == EntryType.TRANSFER && instrument == SmsInstrument.ATM -> "ATM cash withdrawal"
            entryType == EntryType.TRANSFER -> "Account transfer"
            direction == SmsDirection.CREDIT && instrument == SmsInstrument.SALARY -> "Salary"
            direction == SmsDirection.CREDIT && text.contains("refund", true) -> "Refund"
            direction == SmsDirection.CREDIT && text.contains("cashback", true) -> "Cashback"
            direction == SmsDirection.CREDIT -> "$bankName credit"
            else -> "$bankName transaction"
        }
    }

    private fun cleanMerchant(raw: String): String {
        return raw
            .replace(Regex("""\b(?:UPI\s*Ref|Ref(?:erence)?\s*(?:No\.?|ID)?|Refno|RRN|UTR|Txn\s*ID|Transaction\s*ID)\b.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:Avl\.?\s*(?:Bal|Lmt|Limit)|Avail(?:able)?\s*(?:Bal|Limit)|Not\s*you\??|Call\s+\d+|If\s+not\s+done|SMS\s+BLOCK).*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:via\s+(?:UPI|NEFT|IMPS|RTGS|Google\s*Pay|GPay|PhonePe|Paytm|BHIM)|using\s+.*|by\s+(?:UPI|NEFT|IMPS))\b.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+\bon\s+\d{1,2}[\s\-/].*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[()\[\];:.,\-*]+$"""), "")
            .replace(Regex("""^[()\[\];:.,\-*\s]+"""), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
            .take(60)
    }

    private fun formatVpaOrMerchant(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.contains("@") && !trimmed.contains(" ")) {
            return trimmed
        }
        return trimmed
    }

    private fun isAccountPhrase(s: String): Boolean {
        return Regex(
            """^(?:your\s+|own\s+|my\s+)?(?:hdfc|sbi|icici|axis|kotak|yes|pnb|bob|idfc|indusind|federal|rbl|canara|union|idbi|bandhan|dbs|au|standard\s+chartered|amex|onecard|slice)?\s*(?:first\s+|small\s+finance\s+|mahindra\s+)?(?:bank\s+)?(?:a/c|acct|account|ac|card|credit\s+card|debit\s+card|savings\s+a/c|wallet)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(s)
    }

    private fun isBankNameOnly(candidate: String, bankName: String): Boolean {
        val norm = candidate.lowercase(Locale.US).trim()
        if (norm == bankName.lowercase(Locale.US)) return true
        return Regex("""^(?:your|own|a/c|acct|account|card|upi|bank)\b""", RegexOption.IGNORE_CASE).containsMatchIn(norm)
    }

    private fun suggestCategoryWithConfidence(
        entryType: EntryType,
        merchant: String,
        contextHints: String,
        autoRules: List<AutoRule>,
        existingTransactions: List<Transaction>
    ): Pair<String, Float> {
        if (entryType == EntryType.TRANSFER) return "Transfer" to 0.90f

        val hay = "$merchant $contextHints".lowercase(Locale.US)

        // 1. User's smart auto-rules (highest confidence)
        autoRules.firstOrNull { rule ->
            val kw = rule.keyword.trim().lowercase(Locale.US)
            kw.isNotEmpty() && hay.contains(kw)
        }?.let { return it.category to 0.95f }

        // 2. Existing ledger merchant history match
        val normMerchant = merchant.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
        if (normMerchant.length >= 3) {
            val historicalCategory = existingTransactions
                .filter { tx ->
                    val txNorm = tx.merchant.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
                    txNorm.length >= 3 && (txNorm.contains(normMerchant) || normMerchant.contains(txNorm))
                }
                .groupingBy { it.category }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
            if (!historicalCategory.isNullOrBlank()) {
                val compatible = when (entryType) {
                    EntryType.INCOME -> historicalCategory in FinTrackConstants.INCOME_CATEGORIES
                    EntryType.EXPENSE -> historicalCategory !in FinTrackConstants.INCOME_CATEGORIES && historicalCategory != "Transfer"
                    EntryType.TRANSFER -> true
                }
                if (compatible) return historicalCategory to 0.90f
            }
        }

        if (entryType == EntryType.INCOME) {
            return if (SALARY_RE.containsMatchIn(hay)) "Salary" to 0.92f else "Other income" to 0.55f
        }

        // 3. Built-in merchant/category rules (existing app rules + housing/education extensions)
        EXTRA_CATEGORY_RULES.firstOrNull { (_, rx) -> rx.containsMatchIn(merchant) }?.let {
            return it.first to 0.85f
        }
        val fallbackFromExisting = IndiaSmsParser.suggestCategory(entryType, merchant, contextHints, autoRules)
        if (fallbackFromExisting != "Other") {
            return fallbackFromExisting to 0.78f
        }
        EXTRA_CATEGORY_RULES.firstOrNull { (_, rx) -> rx.containsMatchIn(contextHints) }?.let {
            return it.first to 0.72f
        }

        return "Other" to 0.40f
    }

    private fun extractTimestampAndDay(text: String, fallbackMillis: Long): Pair<Long, String> {
        val fallbackCal = Calendar.getInstance().apply { timeInMillis = fallbackMillis }
        val fallbackDay = String.format(
            Locale.US,
            "%04d-%02d-%02d",
            fallbackCal.get(Calendar.YEAR),
            fallbackCal.get(Calendar.MONTH) + 1,
            fallbackCal.get(Calendar.DAY_OF_MONTH)
        )

        val parsedDay = parseSmsDateIso(text, fallbackCal.get(Calendar.YEAR)) ?: fallbackDay
        val parsedTime = parseSmsTime(text)

        val parts = parsedDay.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: fallbackCal.get(Calendar.YEAR)
        val m = parts.getOrNull(1)?.toIntOrNull() ?: (fallbackCal.get(Calendar.MONTH) + 1)
        val d = parts.getOrNull(2)?.toIntOrNull() ?: fallbackCal.get(Calendar.DAY_OF_MONTH)

        val cal = Calendar.getInstance().apply {
            timeInMillis = fallbackMillis
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m - 1)
            set(Calendar.DAY_OF_MONTH, d)
            if (parsedTime != null) {
                set(Calendar.HOUR_OF_DAY, parsedTime.first)
                set(Calendar.MINUTE, parsedTime.second)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
        return cal.timeInMillis to parsedDay
    }

    private fun parseSmsDateIso(text: String, refYear: Int): String? {
        Regex("""\b(20\d{2})[/\-](\d{1,2})[/\-](\d{1,2})\b""").find(text)?.let { m ->
            toYmd(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())?.let { return it }
        }
        Regex("""\b(\d{1,2})[\s\-/]($MON_PAT)[\s\-/,]*(\d{2,4})\b""", RegexOption.IGNORE_CASE).find(text)?.let { m ->
            val mon = MONTHS[m.groupValues[2].lowercase(Locale.US)]
            if (mon != null) toYmd(m.groupValues[3].toInt(), mon, m.groupValues[1].toInt())?.let { return it }
        }
        Regex("""\b(\d{1,2})($MON_PAT)(\d{2,4})\b""", RegexOption.IGNORE_CASE).find(text)?.let { m ->
            val mon = MONTHS[m.groupValues[2].lowercase(Locale.US)]
            if (mon != null) toYmd(m.groupValues[3].toInt(), mon, m.groupValues[1].toInt())?.let { return it }
        }
        Regex("""\b(\d{1,2})[/\-.](\d{1,2})[/\-.](\d{2,4})\b""").find(text)?.let { m ->
            val d = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val yr = m.groupValues[3].toInt()
            (toYmd(yr, mo, d) ?: toYmd(yr, d, mo))?.let { return it }
        }
        Regex("""\b(\d{1,2})\s+($MON_PAT)\b""", RegexOption.IGNORE_CASE).find(text)?.let { m ->
            val mon = MONTHS[m.groupValues[2].lowercase(Locale.US)]
            if (mon != null) toYmd(refYear, mon, m.groupValues[1].toInt())?.let { return it }
        }
        return null
    }

    private fun parseSmsTime(text: String): Pair<Int, Int>? {
        Regex("""\b(\d{1,2}):(\d{2})(?::\d{2})?\s*(AM|PM)\b""", RegexOption.IGNORE_CASE).find(text)?.let { m ->
            var h = m.groupValues[1].toIntOrNull() ?: return null
            val min = m.groupValues[2].toIntOrNull() ?: return null
            val ampm = m.groupValues[3].uppercase(Locale.US)
            if (h !in 1..12 || min !in 0..59) return null
            if (ampm == "PM" && h < 12) h += 12
            if (ampm == "AM" && h == 12) h = 0
            return h to min
        }
        Regex("""\b([01]?\d|2[0-3]):([0-5]\d)(?::[0-5]\d)?\b""").find(text)?.let { m ->
            val h = m.groupValues[1].toIntOrNull() ?: return null
            val min = m.groupValues[2].toIntOrNull() ?: return null
            return h to min
        }
        return null
    }

    private fun toYmd(yearRaw: Int, month: Int, day: Int): String? {
        val y = if (yearRaw < 100) yearRaw + 2000 else yearRaw
        if (y !in 1990..2100 || month !in 1..12 || day !in 1..31) return null
        val s = String.format(Locale.US, "%04d-%02d-%02d", y, month, day)
        return if (IndiaFinanceEngine.parseYmd(s) != null) s else null
    }

    private fun splitBatchMessages(rawText: String): List<String> {
        val paragraphs = rawText.replace("\r\n", "\n").split(Regex("""\n\s*\n+"""))
        val chunks = mutableListOf<String>()
        paragraphs.forEach { para ->
            val lines = para.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) return@forEach
            var buf = ""
            lines.forEach { line ->
                val lineStartsAlert = looksLikeStandaloneAlert(line)
                val bufStartsAlert = buf.isNotEmpty() && looksLikeStandaloneAlert(buf)
                when {
                    buf.isEmpty() -> buf = line
                    bufStartsAlert && lineStartsAlert -> {
                        chunks.add(buf)
                        buf = line
                    }
                    else -> buf = "$buf $line"
                }
            }
            if (buf.isNotEmpty()) chunks.add(buf)
        }
        return chunks
    }

    private fun looksLikeStandaloneAlert(line: String): Boolean {
        val hasAmount = CURRENCY_AMOUNT_RE.containsMatchIn(line) || TRAILING_CURRENCY_AMOUNT_RE.containsMatchIn(line)
        val hasDirection = DEBIT_VERB_RE.containsMatchIn(line) || CREDIT_VERB_RE.containsMatchIn(line)
        return hasAmount && hasDirection
    }
}

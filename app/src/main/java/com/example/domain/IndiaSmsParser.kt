package com.example.domain

import com.example.data.AutoRule
import com.example.data.EntryType
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

data class ParsedImportRow(
    val id: String,
    val type: EntryType,
    val amount: Double,
    val category: String,
    val dateIso: String,
    val merchant: String,
    val paymentMethod: String,
    val refNumber: String,
    val rawLine: String,
    val isPossibleDuplicate: Boolean = false,
    val selected: Boolean = true
)

data class QuickCommandParse(
    val type: EntryType,
    val amount: Double,
    val merchant: String,
    val category: String
)

object IndiaSmsParser {

    private val SELF_TRANSFER_RE = Regex(
        """\b(?:CRED|BBPS|CREDIT\s+CARD\s+(?:BILL|PAYMENT|PMT|DUES?)|CC\s+(?:BILL|PAYMENT|PMT)|(?:IMPS|NEFT|RTGS|UPI)\s*[/\-:\s]\s*SELF|SELF(?:\s+(?:TRANSFER|A/C|ACCT|ACCOUNT))?|TO\s+OWN(?:\s+(?:A/C|ACCT|ACCOUNT))?|OWN\s+(?:A/C|ACCT|ACCOUNT)|ATM\s*(?:WDL|WITHDRAWAL|CASH)|CASH\s+(?:WITHDRAWAL|WDL)|WALLET\s*(?:TOP[\s\-]?UP|LOAD|RELOAD)|PAYTM\s+WALLET|PHONEPE\s+WALLET|AMAZON\s+PAY\s+(?:WALLET|LOAD)|MOBIKWIK\s+(?:WALLET|TOP[\s\-]?UP|LOAD))\b""",
        RegexOption.IGNORE_CASE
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

    private val CAT_RULES: List<Pair<String, Regex>> = listOf(
        "Groceries" to Regex("""\b(bigbasket|big\s*basket|blinkit|zepto|instamart|dmart|d-mart|jiomart|jio\s*mart|nature'?s\s*basket|reliance\s*(?:fresh|smart)|more\s*retail|licious|country\s*delight|groceries|grocery|kirana|supermarket|vegetables?|fruits?|milk|dairy)\b""", RegexOption.IGNORE_CASE),
        "Food out" to Regex("""\b(swiggy|zomato|dominos|domino'?s|mcdonald'?s?|kfc|starbucks|haldiram'?s?|barbeque|subway|burger\s*king|chaayos|chai\s*point|faasos|behrouz|eatfit|box8|pizza\s*hut|baskin|cafe|coffee|chai|tea\s*stall|tea|restaurant|dining|biryani|bakery|lunch|dinner|breakfast|snacks?|dhaba|canteen|mess)\b""", RegexOption.IGNORE_CASE),
        "Transport" to Regex("""\b(uber|ola|rapido|blusmart|namma\s*metro|metro|dmrc|irctc|redbus|makemytrip|goibibo|yatra|indigo|air\s*india|vistara|akasa|spicejet|fastag|toll|fuel|petrol|diesel|hpcl|bpcl|iocl|indian\s*oil|bharat\s*petroleum|shell|parking|rickshaw|auto|cab|taxi|bus|train|flight)\b""", RegexOption.IGNORE_CASE),
        "Health" to Regex("""\b(apollo|medplus|pharmeasy|netmeds|1mg|tata\s*1mg|practo|dr\s*lal|pathlabs?|diagnostics?|pharmacy|chemist|medicine|medical|hospital|clinic|doctor|dentist|gym|cult\.?fit|checkup|health)\b""", RegexOption.IGNORE_CASE),
        "Bills" to Regex("""\b(airtel|jio|vodafone|vi\s*(?:postpaid|prepaid|recharge)?|bsnl|act\s*fibernet|hathway|tata\s*play|dish\s*tv|d2h|electricity|tata\s*power|bescom|msedcl|mseb|adani\s*electricity|torrent\s*power|cesc|mahavitaran|indane|hp\s*gas|bharat\s*gas|mahanagar\s*gas|igl|water\s*bill|broadband|wifi|wi-fi|recharge|insurance|lic|policybazaar|emi|loan|rent|maintenance|gas\s*bill|phone\s*bill|utility|bank\s*charges|annual\s*fee|sms\s*alert)\b""", RegexOption.IGNORE_CASE),
        "Shopping" to Regex("""\b(amazon|flipkart|myntra|ajio|nykaa|meesho|zudio|westside|lifestyle|croma|reliance\s*digital|vijay\s*sales|pantaloons|max\s*fashion|tata\s*cliq|firstcry|decathlon|ikea|uniqlo|zara|h&m|apple\s*store|clothes|apparel|shoes|electronics|shopping)\b""", RegexOption.IGNORE_CASE),
        "Fun" to Regex("""\b(bookmyshow|pvr|inox|cinepolis|netflix|spotify|hotstar|jiohotstar|disney|prime\s*video|sonyliv|zee5|jiocinema|youtube|steam|playstation|xbox|google\s*play|play\s*store|movie|movies|concert|gaming|game|club|party|outing)\b""", RegexOption.IGNORE_CASE)
    )

    private val SALARY_RE = Regex("""\b(salary|payroll|stipend|wages?)\b""", RegexOption.IGNORE_CASE)
    private val EXPENSE_VERB_RE = Regex("""\b(debited\s+for|debited|spent|paid|withdrawn|sent|charged)\b""", RegexOption.IGNORE_CASE)
    private val INCOME_VERB_RE = Regex("""\b(credited|received|deposited|refund|cashback)\b""", RegexOption.IGNORE_CASE)
    private val PROMO_RE = Regex("""\b(get|win|upto|up\s+to|flat|avail|offer|discount|coupon|pre[\-\s]?approved|eligible|apply\s+now|hurry|limited\s+period)\b""", RegexOption.IGNORE_CASE)
    private val ACCOUNT_CUE_RE = Regex("""\b(a/c|acct|account|card|upi|vpa|ref|rrn|utr|hdfc|sbi|icici|axis|kotak|yes\s*bank|pnb|bob|bank\s+of\s+baroda|idfc|indusind|federal|imps|neft|rtgs|bbps|wallet)\b""", RegexOption.IGNORE_CASE)
    private val VPA_RE = Regex("""^[a-zA-Z0-9._\-]{2,}@[a-zA-Z0-9.\-]{2,}$""")

    fun isSelfTransferNote(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        return SELF_TRANSFER_RE.containsMatchIn(text.trim())
    }

    fun suggestCategory(
        type: EntryType,
        merchant: String,
        rawContext: String = "",
        autoRules: List<AutoRule> = emptyList()
    ): String {
        if (type == EntryType.TRANSFER) return "Transfer"
        val hay = "$merchant $rawContext".lowercase(Locale.US)
        // Custom smart auto-rules take top priority
        autoRules.firstOrNull { rule ->
            val kw = rule.keyword.trim().lowercase(Locale.US)
            kw.isNotEmpty() && hay.contains(kw)
        }?.let { return it.category }

        if (type == EntryType.INCOME) {
            return if (SALARY_RE.containsMatchIn(hay)) "Salary" else "Other income"
        }
        CAT_RULES.firstOrNull { (_, rx) -> rx.containsMatchIn(merchant) }?.let { return it.first }
        CAT_RULES.firstOrNull { (_, rx) -> rx.containsMatchIn(rawContext) }?.let { return it.first }
        return "Other"
    }

    fun makeUpiPayUri(pa: String, pn: String? = null, amount: Double? = null, note: String? = null): String {
        val cleanPa = pa.trim()
        require(VPA_RE.matches(cleanPa)) { "Enter a valid UPI ID like name@okicici." }
        val parts = mutableListOf("pa=$cleanPa")
        pn?.trim()?.takeIf { it.isNotEmpty() }?.let {
            parts.add("pn=${URLEncoder.encode(it, "UTF-8").replace("+", "%20")}")
        }
        if (amount != null && amount > 0.0) {
            parts.add("am=${String.format(Locale.US, "%.2f", amount)}")
        }
        parts.add("cu=INR")
        note?.trim()?.takeIf { it.isNotEmpty() }?.let {
            parts.add("tn=${URLEncoder.encode(it, "UTF-8").replace("+", "%20")}")
        }
        return "upi://pay?${parts.joinToString("&")}"
    }

    /** Parse Quick Spotlight commands like "coffee 180", "+freelance 5000", "dmart 2450". */
    fun parseQuickCommand(input: String, autoRules: List<AutoRule> = emptyList()): QuickCommandParse? {
        val trimmed = input.trim()
        if (trimmed.length < 3) return null
        val isIncome = trimmed.startsWith("+")
        val body = trimmed.removePrefix("+").removePrefix("-").trim()
        val matchEnd = Regex("""^(.+?)\s+(?:₹|rs\.?|inr)?\s*([0-9][0-9,]*(?:\.\d{1,2})?)$""", RegexOption.IGNORE_CASE).matchEntire(body)
        val matchStart = Regex("""^(?:₹|rs\.?|inr)?\s*([0-9][0-9,]*(?:\.\d{1,2})?)\s+(.+)$""", RegexOption.IGNORE_CASE).matchEntire(body)

        val (merchantRaw, amtStr) = when {
            matchEnd != null -> matchEnd.groupValues[1].trim() to matchEnd.groupValues[2]
            matchStart != null -> matchStart.groupValues[2].trim() to matchStart.groupValues[1]
            else -> return null
        }
        val amt = amtStr.replace(",", "").toDoubleOrNull() ?: return null
        if (amt <= 0.0 || amt > 10_000_000.0 || merchantRaw.isBlank()) return null

        val type = when {
            isIncome -> EntryType.INCOME
            isSelfTransferNote(merchantRaw) -> EntryType.TRANSFER
            else -> EntryType.EXPENSE
        }
        val merchant = merchantRaw.replaceFirstChar { it.titlecase(Locale.getDefault()) }.take(80)
        val cat = suggestCategory(type, merchant, body, autoRules)
        return QuickCommandParse(type = type, amount = amt, merchant = merchant, category = cat)
    }

    /** Parse pasted Indian bank/UPI/card SMS messages OR simple text/CSV lists. */
    fun parseBulkInput(
        rawText: String,
        autoRules: List<AutoRule> = emptyList(),
        existingSignatures: Set<String> = emptySet(),
        fallbackDateIso: String = IndiaFinanceEngine.todayIsoDate()
    ): List<ParsedImportRow> {
        val smsRows = parseIndianSms(rawText, autoRules, existingSignatures, fallbackDateIso)
        if (smsRows.isNotEmpty()) return smsRows
        return parseTextOrCsvList(rawText, autoRules, existingSignatures, fallbackDateIso)
    }

    fun parseIndianSms(
        rawText: String,
        autoRules: List<AutoRule> = emptyList(),
        existingSignatures: Set<String> = emptySet(),
        fallbackDateIso: String = IndiaFinanceEngine.todayIsoDate()
    ): List<ParsedImportRow> {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return emptyList()
        val chunks = splitSmsBlocks(trimmed)
        val out = mutableListOf<ParsedImportRow>()

        chunks.forEachIndexed { idx, chunk ->
            val raw = chunk.replace(Regex("\\s+"), " ").trim()
            val amt = extractAmount(raw)
            if (amt <= 0.0) return@forEachIndexed
            val type = determineType(raw) ?: return@forEachIndexed
            val dateIso = parseSmsDate(raw, fallbackDateIso)
            val ref = extractRef(raw)
            val acctHint = extractAcctHint(raw)
            val merchant = extractMerchant(raw, type)
            val cat = suggestCategory(type, merchant, raw, autoRules)
            val pm = when {
                acctHint.isNotEmpty() && raw.contains("card", true) -> "Card *$acctHint"
                acctHint.isNotEmpty() -> "A/c *$acctHint"
                raw.contains("upi", true) -> "UPI"
                else -> "Bank SMS"
            }
            val sig = buildSignature(dateIso, amt, merchant, ref)
            val isDup = existingSignatures.contains(sig) || (ref.isNotEmpty() && existingSignatures.contains("ref:$ref"))
            out.add(
                ParsedImportRow(
                    id = "sms_${idx}_${System.nanoTime()}",
                    type = type,
                    amount = amt,
                    category = cat,
                    dateIso = dateIso,
                    merchant = merchant,
                    paymentMethod = pm,
                    refNumber = ref,
                    rawLine = raw,
                    isPossibleDuplicate = isDup,
                    selected = !isDup
                )
            )
        }
        return out
    }

    fun parseTextOrCsvList(
        rawText: String,
        autoRules: List<AutoRule> = emptyList(),
        existingSignatures: Set<String> = emptySet(),
        fallbackDateIso: String = IndiaFinanceEngine.todayIsoDate()
    ): List<ParsedImportRow> {
        val lines = rawText.replace("\r\n", "\n").split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        val out = mutableListOf<ParsedImportRow>()

        lines.forEachIndexed { idx, line ->
            // Skip CSV header rows
            if (idx == 0 && line.contains(",") && line.lowercase(Locale.US).let { it.contains("amount") || it.contains("merchant") || it.contains("date") }) {
                return@forEachIndexed
            }

            if (line.contains(",")) {
                val cols = parseCsvLine(line)
                if (cols.size >= 2) {
                    var amt = 0.0
                    var dateIso = fallbackDateIso
                    var merchant = ""
                    var explicitType: EntryType? = null
                    cols.forEach { cell ->
                        val c = cell.trim()
                        val d = parseSmsDate(c, "")
                        val parsedNum = c.replace(Regex("[₹$,\\s]"), "").toDoubleOrNull()
                        when {
                            d.isNotEmpty() -> dateIso = d
                            c.equals("income", true) || c.equals("credit", true) -> explicitType = EntryType.INCOME
                            c.equals("transfer", true) -> explicitType = EntryType.TRANSFER
                            c.equals("expense", true) || c.equals("debit", true) -> explicitType = EntryType.EXPENSE
                            parsedNum != null && abs(parsedNum) > 0.0 && amt == 0.0 -> {
                                if (parsedNum < 0) explicitType = EntryType.EXPENSE
                                amt = abs(parsedNum)
                            }
                            merchant.isEmpty() && c.length >= 2 && parsedNum == null -> merchant = c
                        }
                    }
                    if (amt > 0.0) {
                        val safeMerchant = merchant.ifBlank { "Imported entry" }.take(80)
                        val type = explicitType ?: if (isSelfTransferNote(safeMerchant)) EntryType.TRANSFER else EntryType.EXPENSE
                        val cat = suggestCategory(type, safeMerchant, line, autoRules)
                        val sig = buildSignature(dateIso, amt, safeMerchant, "")
                        val isDup = existingSignatures.contains(sig)
                        out.add(
                            ParsedImportRow(
                                id = "csv_${idx}_${System.nanoTime()}",
                                type = type,
                                amount = amt,
                                category = cat,
                                dateIso = dateIso,
                                merchant = safeMerchant,
                                paymentMethod = "CSV Import",
                                refNumber = "",
                                rawLine = line,
                                isPossibleDuplicate = isDup,
                                selected = !isDup
                            )
                        )
                        return@forEachIndexed
                    }
                }
            }

            // Simple text line like "Milk 60" or "Salary +52000" or "2026-03-14 Swiggy 420"
            val dateInLine = parseSmsDate(line, "")
            val dateIso = dateInLine.ifEmpty { fallbackDateIso }
            val stripped = if (dateInLine.isNotEmpty()) {
                line.replace(Regex("""\b\d{4}[/\-]\d{1,2}[/\-]\d{1,2}\b"""), "").trim()
            } else line

            val numMatch = Regex("""([+-]?)\s*(?:₹|rs\.?|inr)?\s*([0-9][0-9,]*(?:\.\d{1,2})?)\s*$""", RegexOption.IGNORE_CASE).find(stripped)
            if (numMatch != null) {
                val sign = numMatch.groupValues[1]
                val amt = numMatch.groupValues[2].replace(",", "").toDoubleOrNull() ?: 0.0
                val desc = stripped.substring(0, numMatch.range.first).trim().trimEnd('-', ':').trim()
                if (amt > 0.0 && desc.isNotEmpty()) {
                    val type = when {
                        sign == "+" || SALARY_RE.containsMatchIn(desc) -> EntryType.INCOME
                        isSelfTransferNote(desc) -> EntryType.TRANSFER
                        else -> EntryType.EXPENSE
                    }
                    val cat = suggestCategory(type, desc, stripped, autoRules)
                    val sig = buildSignature(dateIso, amt, desc, "")
                    val isDup = existingSignatures.contains(sig)
                    out.add(
                        ParsedImportRow(
                            id = "txt_${idx}_${System.nanoTime()}",
                            type = type,
                            amount = amt,
                            category = cat,
                            dateIso = dateIso,
                            merchant = desc.take(80),
                            paymentMethod = "Quick Import",
                            refNumber = "",
                            rawLine = line,
                            isPossibleDuplicate = isDup,
                            selected = !isDup
                        )
                    )
                }
            }
        }
        return out
    }

    fun buildSignature(dateIso: String, amount: Double, merchant: String, ref: String): String {
        if (ref.isNotBlank()) return "ref:${ref.trim()}"
        val norm = merchant.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "").take(16)
        return "$dateIso|${String.format(Locale.US, "%.2f", amount)}|$norm"
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(sb.toString())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        result.add(sb.toString())
        return result
    }

    private fun stripBalanceClauses(text: String): String {
        return text.replace(
            Regex("""(?:^|[.;,\s])(?:Avl\.?\s*(?:Bal(?:ance)?|Lmt|Limit)|Avail(?:able)?\s*(?:Bal(?:ance)?|Lmt|Limit)|Clear\s*Bal(?:ance)?|Ledger\s*Bal(?:ance)?|Total\s*(?:Bal(?:ance)?|Limit)|Curr(?:ent)?\s*Bal(?:ance)?|Bal(?:ance)?\s*:)[^.;\n]*""", RegexOption.IGNORE_CASE),
            " "
        )
    }

    private fun extractAmount(text: String): Double {
        val cleaned = stripBalanceClauses(text)
        val re = Regex("""(?:^|[\s(:;,\-])(?:Rs\.?|INR|₹)\s*([0-9][0-9,]*(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
        for (m in re.findAll(cleaned)) {
            val v = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: continue
            if (v > 0.0 && v <= 10_000_000.0) return v
        }
        return 0.0
    }

    private fun determineType(line: String): EntryType? {
        if (isSelfTransferNote(line)) return EntryType.TRANSFER
        val withoutPayeeCredit = if (EXPENSE_VERB_RE.containsMatchIn(line)) {
            line.replace(Regex("""[;,]\s*[^;.,\n]{1,60}?\bcredited\b""", RegexOption.IGNORE_CASE), " ")
        } else line

        val expM = EXPENSE_VERB_RE.find(withoutPayeeCredit)
        val incM = INCOME_VERB_RE.find(withoutPayeeCredit)
        if (expM == null && incM == null) return null

        if (expM == null && incM != null && Regex("""^(?:refund|cashback)$""", RegexOption.IGNORE_CASE).matches(incM.groupValues[1])) {
            val hasBankVerb = Regex("""\b(credited|received|deposited|processed)\b""", RegexOption.IGNORE_CASE).containsMatchIn(withoutPayeeCredit)
            if (!hasBankVerb && PROMO_RE.containsMatchIn(line) && !ACCOUNT_CUE_RE.containsMatchIn(line)) return null
        }
        if (incM != null && expM == null) return EntryType.INCOME
        if (expM != null && incM == null) return EntryType.EXPENSE
        return if (expM!!.range.first <= incM!!.range.first) EntryType.EXPENSE else EntryType.INCOME
    }

    private fun extractRef(text: String): String {
        val patterns = listOf(
            Regex("""\b(?:UPI\s*Ref(?:\s*No\.?)?|Ref(?:erence)?\s*(?:No\.?|ID|#)?|RRN|UTR(?:\s*No\.?)?|Txn\s*ID|Transaction\s*ID)(?:\s*[:#\-]|\s+is)?\s*([A-Z0-9]{6,24})\b""", RegexOption.IGNORE_CASE),
            Regex("""\bUPI\s*[:/]\s*(?:P2[AMP]\s*/\s*)?(\d{12})\b""", RegexOption.IGNORE_CASE),
            Regex("""\b(\d{12})\b""")
        )
        patterns.forEachIndexed { i, rx ->
            val m = rx.find(text)
            if (m != null) {
                val v = m.groupValues[1].trim()
                if (i == 0 && !v.any { it.isDigit() }) return@forEachIndexed
                return v
            }
        }
        return ""
    }

    private fun extractAcctHint(text: String): String {
        val cleaned = stripBalanceClauses(text)
        val patterns = listOf(
            Regex("""\b(?:a/c|acct|account|ac)\s*(?:no\.?|number)?\s*(?:ending(?:\s+with)?|is)?\s*[:.\-#*\s]*(?:[xX*.]{1,8})(\d{4})\b""", RegexOption.IGNORE_CASE),
            Regex("""\b(?:credit\s+|debit\s+)?card\s*(?:no\.?|number|ending(?:\s+with)?)?\s*[:.\-#*\s]*(?:[xX*.]{0,8})(\d{4})\b""", RegexOption.IGNORE_CASE),
            Regex("""(?:^|[\s\-])(?:XX+|X|\*\*+|\*|\.{3})(\d{4})\b""")
        )
        for (rx in patterns) {
            rx.find(cleaned)?.groupValues?.getOrNull(1)?.let { if (it.isNotEmpty()) return it }
        }
        return ""
    }

    private fun cleanPayee(raw: String): String {
        return raw
            .replace(Regex("""\b(?:UPI\s*Ref|Ref\s*(?:No\.?|ID)?|RRN|UTR|Txn\s*ID|Transaction\s*ID)\b.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:Avl\.?\s*(?:Bal|Lmt)|Avail(?:able)?\s*(?:Bal|Limit)|Not\s*you\??|Call\s+\d+|If\s+not\s+done).*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:via\s+(?:UPI|NEFT|IMPS|RTGS|Google\s*Pay|GPay|PhonePe|Paytm|BHIM)|using\s+.*|by\s+(?:UPI|NEFT|IMPS))\b.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+\bon\s+\d{1,2}[\s\-/].*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[()\[\];:.,\-*]+$"""), "")
            .replace(Regex("""^[()\[\];:.,\-*\s]+"""), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
            .take(60)
    }

    private fun isAccountPhrase(s: String): Boolean {
        return Regex("""^(?:your\s+)?(?:hdfc|sbi|icici|axis|kotak|yes|pnb|bob|idfc|indusind|federal)?\s*(?:bank\s+)?(?:a/c|acct|account|ac|card|credit\s+card|debit\s+card)\b""", RegexOption.IGNORE_CASE)
            .containsMatchIn(s)
    }

    private fun extractMerchant(line: String, type: EntryType): String {
        Regex("""\b(?:to|from)\s+VPA\s+([a-zA-Z0-9._\-]+@[a-zA-Z0-9.\-]+)(?:\s*\(([^)]+)\))?""", RegexOption.IGNORE_CASE)
            .find(line)?.let { m ->
                val paren = m.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() && !Regex("""\b(?:ref|rrn|upi|txn)\b""", RegexOption.IGNORE_CASE).containsMatchIn(it) }
                val cleanParen = paren?.let { cleanPayee(it) }.orEmpty()
                return (if (cleanParen.isNotEmpty()) "$cleanParen (${m.groupValues[1]})" else m.groupValues[1]).take(60)
            }
        Regex(""";\s*([^;.\n]{2,60}?)\s+\bcredited\b""", RegexOption.IGNORE_CASE)
            .find(line)?.let { m ->
                val c = cleanPayee(m.groupValues[1])
                if (c.isNotEmpty() && !isAccountPhrase(c)) return c
            }
        Regex("""\bInfo\s*[:\-]\s*([^\n.;]+)""", RegexOption.IGNORE_CASE)
            .find(line)?.let { m ->
                val parts = cleanPayee(m.groupValues[1]).split("/").map { it.trim() }.filter {
                    it.isNotEmpty() && !Regex("""^(?:UPI|P2M|P2A|P2P|NEFT|IMPS|RTGS|DR|CR|TXN|UTR|REF|\d{6,}|X+\d+)$""", RegexOption.IGNORE_CASE).matches(it)
                }
                val c = cleanPayee(parts.joinToString(" "))
                if (c.isNotEmpty() && !isAccountPhrase(c)) return c
            }
        Regex("""\bat\s+([A-Za-z][A-Za-z0-9&'._*\-/\s]{1,60}?)(?=\s+\bon\s+\d|\s+\bvia\b|\s+\bRef\b|\s+\bRRN\b|\s+\bUPI\b|\s+\bAvl\b|[.;\n]|$)""", RegexOption.IGNORE_CASE)
            .findAll(line).forEach { m ->
                val c = cleanPayee(m.groupValues[1])
                if (c.isNotEmpty() && !Regex("""^\d{1,2}:\d{2}""").containsMatchIn(c) && !isAccountPhrase(c)) return c
            }
        Regex("""\b(?:to|towards|from)\s+(?:VPA\s+)?([A-Za-z0-9@][A-Za-z0-9@&'._*\-\s]{1,60}?)(?=\s+\bon\s+\d|\s+\bvia\b|\s+\bRef\b|\s+\bRRN\b|\s+\bUPI\b|\s+\bAvl\b|[.;\n]|$)""", RegexOption.IGNORE_CASE)
            .findAll(line).forEach { m ->
                val c = cleanPayee(m.groupValues[1])
                if (c.isNotEmpty() && !isAccountPhrase(c) && !Regex("""^(?:your|own|a/c|acct)\b""", RegexOption.IGNORE_CASE).containsMatchIn(c)) return c
            }

        return when (type) {
            EntryType.TRANSFER -> when {
                Regex("""\b(?:ATM|CASH\s+WDL|CASH\s+WITHDRAWAL)\b""", RegexOption.IGNORE_CASE).containsMatchIn(line) -> "ATM cash withdrawal"
                Regex("""\b(?:CREDIT\s+CARD|CC\s+BILL|CRED|BBPS)\b""", RegexOption.IGNORE_CASE).containsMatchIn(line) -> "Credit card bill payment"
                Regex("""\bWALLET\b""", RegexOption.IGNORE_CASE).containsMatchIn(line) -> "Wallet top-up"
                else -> "Self transfer"
            }
            EntryType.INCOME -> when {
                SALARY_RE.containsMatchIn(line) -> "Salary"
                line.contains("cashback", true) -> "Cashback"
                line.contains("refund", true) -> "Refund"
                else -> "Bank credit"
            }
            EntryType.EXPENSE -> "Bank transaction"
        }
    }

    private fun parseSmsDate(text: String, fallbackIso: String): String {
        val refYear = fallbackIso.take(4).toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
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
        return fallbackIso
    }

    private fun toYmd(yearRaw: Int, month: Int, day: Int): String? {
        val y = if (yearRaw < 100) yearRaw + 2000 else yearRaw
        if (y !in 1990..2100 || month !in 1..12 || day !in 1..31) return null
        val s = String.format(Locale.US, "%04d-%02d-%02d", y, month, day)
        return if (IndiaFinanceEngine.parseYmd(s) != null) s else null
    }

    private fun looksLikeTxnStart(line: String): Boolean {
        val hasAmt = Regex("""(?:Rs\.?|INR|₹)\s*[0-9][0-9,]*""", RegexOption.IGNORE_CASE).containsMatchIn(line)
        val hasVerb = EXPENSE_VERB_RE.containsMatchIn(line) || INCOME_VERB_RE.containsMatchIn(line)
        return hasAmt && hasVerb
    }

    private fun looksLikeContinuation(line: String): Boolean {
        return Regex("""\b(?:ref|rrn|utr|upi|vpa|info|avl|avail|bal|not\s+you|call|a/c|acct|account|card|credited|debited|towards|from|to|at|on)\b""", RegexOption.IGNORE_CASE)
            .containsMatchIn(line)
    }

    private fun splitSmsBlocks(text: String): List<String> {
        val paragraphs = text.replace("\r\n", "\n").split(Regex("""\n\s*\n+"""))
        val chunks = mutableListOf<String>()
        paragraphs.forEach { para ->
            val lines = para.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            var buf = ""
            lines.forEach { l ->
                if (buf.isEmpty()) {
                    buf = l
                } else if (looksLikeTxnStart(buf)) {
                    if (looksLikeTxnStart(l) || !looksLikeContinuation(l)) {
                        chunks.add(buf)
                        buf = l
                    } else {
                        buf += " $l"
                    }
                } else if (looksLikeTxnStart(l) && !ACCOUNT_CUE_RE.containsMatchIn(buf)) {
                    buf = l
                } else {
                    buf += " $l"
                }
            }
            if (buf.isNotEmpty()) chunks.add(buf)
        }
        return chunks
    }
}

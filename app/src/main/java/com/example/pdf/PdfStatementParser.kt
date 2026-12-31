package com.example.pdf

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.Account
import com.example.data.AutoRule
import com.example.data.EntryType
import com.example.data.Transaction
import com.example.domain.IndiaSmsParser
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.CancellationException
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.StringWriter
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Arrays
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object PdfStatementParser {

    const val MAX_PDF_BYTES: Int = 25 * 1024 * 1024

    private data class WordToken(
        val pageNumber: Int,
        val text: String,
        val leftX: Float,
        val rightX: Float,
        val baselineY: Float,
        val fontSize: Float
    ) {
        val centerX: Float get() = (leftX + rightX) * 0.5f
    }

    private data class VisualLine(
        val pageNumber: Int,
        val baselineY: Float,
        val tokens: List<WordToken>
    ) {
        val fullText: String
            get() = tokens.joinToString(" ") { it.text }.trim()
    }

    private data class DetectedColumn(
        val role: StatementColumnRole,
        val label: String,
        val labelLeftX: Float,
        val labelRightX: Float
    ) {
        val labelCenterX: Float get() = (labelLeftX + labelRightX) * 0.5f
    }

    private data class PageTableHeader(
        val headerTopY: Float,
        val headerBottomY: Float,
        val columns: List<DetectedColumn>
    )

    private data class ParsedAmount(
        val value: BigDecimal,
        val isDebitSuffix: Boolean,
        val isCreditSuffix: Boolean,
        val isNegative: Boolean
    )

    private data class ExtractedRowCandidate(
        val pageNumber: Int,
        val anchorLineIndex: Int,
        val dateIso: String,
        val dateDisplay: String,
        val reference: String,
        val remarksLines: MutableList<String>,
        val rawLines: MutableList<String>,
        val debitAmount: BigDecimal?,
        val creditAmount: BigDecimal?,
        val singleAmount: ParsedAmount?,
        val balanceAmount: BigDecimal?,
        val balanceIsOverdrawn: Boolean
    )

    private class PositionCollectingStripper : PDFTextStripper() {
        val tokensByPage = linkedMapOf<Int, MutableList<WordToken>>()

        init {
            sortByPosition = true
        }

        override fun writeString(string: String, textPositions: MutableList<TextPosition>) {
            if (textPositions.isEmpty()) return
            val pageNum = currentPageNo
            val pageTokens = tokensByPage.getOrPut(pageNum) { mutableListOf() }

            var buf = StringBuilder()
            var startX = 0f
            var endX = 0f
            var anchorY = 0f
            var maxFont = 0f

            fun flush() {
                val word = buf.toString().trim()
                if (word.isNotEmpty()) {
                    pageTokens.add(
                        WordToken(
                            pageNumber = pageNum,
                            text = word,
                            leftX = startX,
                            rightX = endX,
                            baselineY = anchorY,
                            fontSize = if (maxFont > 0f) maxFont else 9f
                        )
                    )
                }
                buf = StringBuilder()
                maxFont = 0f
            }

            for (tp in textPositions) {
                val u = tp.unicode ?: continue
                if (u.isBlank()) {
                    flush()
                    continue
                }
                val x = tp.xDirAdj
                val w = tp.widthDirAdj.coerceAtLeast(0.5f)
                val y = tp.yDirAdj
                val fs = tp.fontSizeInPt.coerceAtLeast(4f)
                val spaceGap = maxOf(tp.widthOfSpace * 0.45f, fs * 0.24f, 1.5f)

                if (buf.isEmpty()) {
                    startX = x
                    endX = x + w
                    anchorY = y
                    maxFont = fs
                    buf.append(u)
                } else {
                    val gap = x - endX
                    val yDiff = abs(y - anchorY)
                    if (gap < -1.5f || gap > spaceGap || yDiff > 2.8f) {
                        flush()
                        startX = x
                        endX = x + w
                        anchorY = y
                        maxFont = fs
                        buf.append(u)
                    } else {
                        buf.append(u)
                        endX = maxOf(endX, x + w)
                        maxFont = maxOf(maxFont, fs)
                    }
                }
            }
            flush()
        }
    }

    private val DATE_PATTERNS = listOf(
        "dd-MM-yyyy",
        "dd/MM/yyyy",
        "d-M-yyyy",
        "d/M/yyyy",
        "dd-MMM-yyyy",
        "d-MMM-yyyy",
        "dd MMM yyyy",
        "d MMM yyyy",
        "yyyy-MM-dd",
        "dd-MM-yy",
        "dd/MM/yy"
    )

    private val IFSC_RE = Regex("""\b([A-Z]{4}0[A-Z0-9]{6})\b""")
    private val ACCOUNT_MASKED_RE = Regex("""(?:A/c|Account)\s*(?:No\.?|Number)?\s*[:\-]?\s*([X*0-9]{4,20})""", RegexOption.IGNORE_CASE)
    private val CUSTOMER_ID_RE = Regex("""Customer\s*(?:/\s*CIF)?\s*ID\s*[:\-]?\s*([A-Z0-9\-]+)""", RegexOption.IGNORE_CASE)
    private val ACCOUNT_TYPE_RE = Regex("""Account\s*Type\s*[:\-]?\s*([A-Za-z0-9 &/\-]+)""", RegexOption.IGNORE_CASE)
    private val ACCOUNT_NAME_RE = Regex("""Account\s*Name\s*[:\-]?\s*([A-Za-z0-9 .&\-]+)""", RegexOption.IGNORE_CASE)
    private val CURRENCY_RE = Regex("""Currency\s*[:\-]?\s*([A-Z]{3})""", RegexOption.IGNORE_CASE)
    private val STMT_DATE_RE = Regex("""Statement\s*Date\s*[:\-]?\s*([0-9A-Za-z\-/ ,]+)""", RegexOption.IGNORE_CASE)
    private val STMT_PERIOD_RE = Regex("""Statement\s*Period\s*[:\-]?\s*(.+)""", RegexOption.IGNORE_CASE)

    private val FOOTER_LINE_RE = Regex(
        """^(?:Page\s+\d+(?:\s+of\s+\d+)?|This\s+is\s+a\s+computer[\-\s]generated.*|System[\-\s]generated\s+statement.*|End\s+of\s+statement.*|Please\s+verify\s+your\s+statement.*)$""",
        RegexOption.IGNORE_CASE
    )
    private val SUMMARY_OPENING_RE = Regex("""\bOpening\s+Balance\b""", RegexOption.IGNORE_CASE)
    private val SUMMARY_CLOSING_RE = Regex("""\bClosing\s+Balance\b""", RegexOption.IGNORE_CASE)
    private val SUMMARY_TOTAL_RE = Regex("""^(?:Total|Grand\s+Total|Statement\s+Total)\b""", RegexOption.IGNORE_CASE)

    private val AMOUNT_TOKEN_RE = Regex(
        """^[+\-]?\s*(?:₹|Rs\.?|INR)?\s*\(?[0-9][0-9,]*(?:\.\d{1,4})?\)?\s*(?:\(?\s*(?:Dr|Cr)\s*\)?)?$""",
        RegexOption.IGNORE_CASE
    )
    private val DR_CR_SUFFIX_ONLY_RE = Regex("""^\(?\s*(?:Dr|Cr)\s*\)?$""", RegexOption.IGNORE_CASE)

    /**
     * Reads a document URI into an in-memory [ByteArray] (never writes a temp file)
     * and collects display name and size via SAF metadata.
     */
    fun readUriBytesAndMeta(context: Context, uri: Uri): Pair<PdfFileMetadata, ByteArray> {
        val resolver = context.contentResolver
        var displayName = "Statement.pdf"
        var queriedSize = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    queriedSize = cursor.getLong(sizeIdx)
                }
            }
        }
        if (queriedSize > MAX_PDF_BYTES.toLong()) {
            throw IllegalStateException("This PDF is larger than 25 MB. Export a shorter statement period first.")
        }
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream(minOf(queriedSize.coerceAtLeast(16 * 1024L).toInt(), 256 * 1024))
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > MAX_PDF_BYTES) {
                    throw IllegalStateException("This PDF is larger than 25 MB. Export a shorter statement period first.")
                }
                out.write(buf, 0, n)
            }
            out.toByteArray()
        } ?: throw IllegalStateException("Unable to read selected PDF.")
        val finalSize = if (queriedSize > 0L) queriedSize else bytes.size.toLong()
        return PdfFileMetadata(displayName = displayName, sizeBytes = finalSize) to bytes
    }

    /**
     * Parses a PDF bank statement entirely in memory.
     * Any [password] array passed in is zeroed out immediately in `finally`.
     */
    fun parsePdfBytes(
        context: Context?,
        bytes: ByteArray,
        fileMeta: PdfFileMetadata,
        password: CharArray? = null,
        manualMapping: BankColumnMapping? = null,
        rememberedMappingProvider: ((String) -> BankColumnMapping?)? = null,
        existingTransactions: List<Transaction> = emptyList(),
        selectedAccount: Account? = null,
        autoRules: List<AutoRule> = emptyList()
    ): PdfLoadResult {
        if (bytes.isEmpty()) {
            return PdfLoadResult.Error(fileMeta, "The selected PDF file is empty.")
        }
        if (bytes.size > MAX_PDF_BYTES) {
            return PdfLoadResult.Error(
                fileMeta,
                "This PDF is larger than 25 MB. Export a shorter statement period to read it on-device."
            )
        }

        val attemptedPassword = password != null && password.isNotEmpty()
        var doc: PDDocument? = null
        try {
            if (context != null) {
                PDFBoxResourceLoader.init(context.applicationContext ?: context)
            }
            val memSetting = MemoryUsageSetting.setupMainMemoryOnly(MAX_PDF_BYTES.toLong())
            doc = try {
                if (password != null && password.isNotEmpty()) {
                    PDDocument.load(ByteArrayInputStream(bytes), String(password), memSetting)
                } else {
                    PDDocument.load(ByteArrayInputStream(bytes), memSetting)
                }
            } catch (_: InvalidPasswordException) {
                return if (attemptedPassword) {
                    PdfLoadResult.WrongPassword(fileMeta)
                } else {
                    PdfLoadResult.PasswordRequired(fileMeta)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                return PdfLoadResult.Error(
                    fileMeta,
                    "Could not open this PDF file (${t.localizedMessage ?: t.javaClass.simpleName})."
                )
            }

            if (doc.numberOfPages <= 0) {
                return PdfLoadResult.ScannedOrEmpty(
                    fileMeta,
                    "This PDF has no pages. Please choose a valid bank statement PDF."
                )
            }

            val stripper = PositionCollectingStripper()
            stripper.startPage = 1
            stripper.endPage = doc.numberOfPages
            stripper.writeText(doc, StringWriter())

            val pagesLines = (1..doc.numberOfPages).associateWith { page ->
                groupIntoVisualLines(page, stripper.tokensByPage[page].orEmpty())
            }
            val totalTokens = pagesLines.values.sumOf { lines -> lines.sumOf { it.tokens.size } }
            if (totalTokens == 0) {
                return PdfLoadResult.ScannedOrEmpty(
                    fileMeta,
                    "This looks like a scanned image PDF with no selectable text, so Plumb cannot read transactions from it. Enter entries manually or paste SMS / CSV text instead."
                )
            }

            // Detect per-page headers first
            val headersByPage = mutableMapOf<Int, PageTableHeader?>()
            for (page in 1..doc.numberOfPages) {
                headersByPage[page] = detectPageHeader(pagesLines[page].orEmpty())
            }

            val page1Lines = pagesLines[1].orEmpty()
            val page1Header = headersByPage[1]
            val statementMeta = extractStatementHeaderMetadata(
                headerLines = if (page1Header != null) {
                    page1Lines.filter { it.baselineY < page1Header.headerTopY - 1f }
                } else {
                    page1Lines.take(20)
                }
            )
            val bankKey = resolveBankKey(statementMeta)
            val effectiveManual = manualMapping ?: rememberedMappingProvider?.invoke(bankKey)

            // If no header row was found on page 1 and no manual/remembered mapping has column splits,
            // inspect date-containing rows to either prompt column mapping or detect scanned image.
            val firstDetectedHeader = headersByPage.values.firstOrNull { it != null }
            if (firstDetectedHeader == null && effectiveManual == null) {
                val dateLines = pagesLines.values.flatten().filter { line ->
                    line.tokens.any { parseStatementDate(it.text) != null }
                }
                if (dateLines.isEmpty()) {
                    return PdfLoadResult.ScannedOrEmpty(
                        fileMeta,
                        "This PDF looks like a scanned image or lacks readable transaction rows, so it cannot be imported automatically. Use manual entry or paste SMS / CSV text instead."
                    )
                }
                val bucketSamples = buildSampleColumnsFromLines(dateLines.take(6))
                if (bucketSamples.isEmpty()) {
                    return PdfLoadResult.ScannedOrEmpty(
                        fileMeta,
                        "No date-and-amount transaction rows could be read from this PDF. It may be a scanned image."
                    )
                }
                val colCount = bucketSamples.maxOf { it.cells.size }
                val suggested = BankColumnMapping(
                    bankKey = bankKey,
                    profileId = statementMeta.profileId,
                    columnCount = colCount,
                    rolesByIndex = defaultRolesForColumnCount(colCount),
                    hasHeaderRow = false
                )
                return PdfLoadResult.NeedsColumnMapping(
                    fileMeta = fileMeta,
                    detectedBankKey = bankKey,
                    header = statementMeta,
                    columnHeaders = (1..colCount).map { "Column $it" },
                    sampleRows = bucketSamples,
                    suggestedMapping = suggested
                )
            }

            // If user explicitly supplied a manual mapping for a statement that HAD a header,
            // or for one without headers, parse accordingly.
            val candidates = mutableListOf<ExtractedRowCandidate>()
            var printedOpening: BigDecimal? = null
            var printedClosing: BigDecimal? = null
            var printedTotalDebit: BigDecimal? = null
            var printedTotalCredit: BigDecimal? = null

            var activeColumns: List<DetectedColumn>? = firstDetectedHeader?.columns
            var usedMapping: BankColumnMapping? = effectiveManual

            for (page in 1..doc.numberOfPages) {
                val rawLines = pagesLines[page].orEmpty()
                val pageHeader = headersByPage[page]
                val columnsForPage: List<DetectedColumn> = when {
                    effectiveManual != null && pageHeader != null && effectiveManual.rolesByIndex.size == pageHeader.columns.size -> {
                        pageHeader.columns.mapIndexed { idx, detected ->
                            detected.copy(role = effectiveManual.rolesByIndex[idx])
                        }
                    }
                    pageHeader != null -> {
                        activeColumns = pageHeader.columns
                        pageHeader.columns
                    }
                    effectiveManual != null -> {
                        synthesizeColumnsFromLines(rawLines, effectiveManual)
                    }
                    activeColumns != null -> activeColumns
                    else -> emptyList()
                }
                if (columnsForPage.isEmpty()) continue
                if (usedMapping == null) {
                    usedMapping = BankColumnMapping(
                        bankKey = bankKey,
                        profileId = statementMeta.profileId,
                        columnCount = columnsForPage.size,
                        rolesByIndex = columnsForPage.map { it.role },
                        hasHeaderRow = pageHeader != null
                    )
                }

                val bodyTopY = pageHeader?.headerBottomY?.plus(2f) ?: -1f
                val pageLinesClean = mutableListOf<VisualLine>()
                for (line in rawLines) {
                    if (bodyTopY > 0f && line.baselineY <= bodyTopY) continue
                    val fullText = line.fullText
                    if (fullText.isBlank()) continue
                    if (FOOTER_LINE_RE.matches(fullText)) continue
                    // Summary lines captured for reconciliation & excluded from transaction stream
                    when {
                        SUMMARY_OPENING_RE.containsMatchIn(fullText) -> {
                            extractBalanceFromSummaryLine(line)?.let { printedOpening = it }
                            continue
                        }
                        SUMMARY_CLOSING_RE.containsMatchIn(fullText) -> {
                            extractBalanceFromSummaryLine(line)?.let { printedClosing = it }
                            continue
                        }
                        SUMMARY_TOTAL_RE.containsMatchIn(fullText) -> {
                            val totals = extractTotalsFromSummaryLine(line, columnsForPage)
                            if (totals.first != null) printedTotalDebit = totals.first
                            if (totals.second != null) printedTotalCredit = totals.second
                            continue
                        }
                    }
                    pageLinesClean.add(line)
                }

                val pageRows = extractRowsFromPage(page, pageLinesClean, columnsForPage)
                candidates.addAll(pageRows)
            }

            if (candidates.isEmpty()) {
                return PdfLoadResult.ScannedOrEmpty(
                    fileMeta,
                    "No date-and-amount transaction rows were found. This PDF may be a scanned image or an unsupported format — try manual entry or paste SMS / CSV text instead."
                )
            }

            // Build drafts & verify running balance chain strictly in BigDecimal
            val builtDrafts = mutableListOf<PdfStatementDraft>()
            var totalDebit = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            var totalCredit = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            val chainBreaks = mutableListOf<BalanceChainBreak>()
            val reconciliationIssues = mutableListOf<String>()

            var prevSignedBalance: BigDecimal? = null
            var derivedOpening: BigDecimal? = null
            var closingBalance: BigDecimal? = null

            candidates.forEachIndexed { idx, row ->
                val rowNum = idx + 1
                val isDebit: Boolean
                val amt: BigDecimal
                when {
                    row.debitAmount != null && row.debitAmount > BigDecimal.ZERO -> {
                        isDebit = true
                        amt = row.debitAmount.setScale(2, RoundingMode.HALF_UP)
                    }
                    row.creditAmount != null && row.creditAmount > BigDecimal.ZERO -> {
                        isDebit = false
                        amt = row.creditAmount.setScale(2, RoundingMode.HALF_UP)
                    }
                    row.singleAmount != null && row.singleAmount.value > BigDecimal.ZERO -> {
                        isDebit = when {
                            row.singleAmount.isCreditSuffix -> false
                            row.singleAmount.isDebitSuffix || row.singleAmount.isNegative -> true
                            else -> true
                        }
                        amt = row.singleAmount.value.setScale(2, RoundingMode.HALF_UP)
                    }
                    else -> return@forEachIndexed
                }

                val stmtDebit = if (isDebit) amt else BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                val stmtCredit = if (!isDebit) amt else BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                totalDebit = totalDebit.add(stmtDebit)
                totalCredit = totalCredit.add(stmtCredit)

                val fullNarration = joinNarrationLines(row.remarksLines)
                val rawCombined = row.rawLines.joinToString(" | ").replace(Regex("\\s+"), " ").trim()
                val direction = when {
                    !isDebit -> EntryType.INCOME
                    IndiaSmsParser.isSelfTransferNote("$fullNarration ${row.reference}") -> EntryType.TRANSFER
                    else -> EntryType.EXPENSE
                }
                val merchant = extractMerchantFromNarration(fullNarration, row.reference, direction)
                val category = IndiaSmsParser.suggestCategory(direction, merchant, fullNarration, autoRules)

                val signedBal = row.balanceAmount?.let { b ->
                    val scaled = b.setScale(2, RoundingMode.HALF_UP)
                    if (row.balanceIsOverdrawn && scaled.signum() > 0) scaled.negate() else scaled
                }

                var rowBreak: BalanceChainBreak? = null
                val previousBal = prevSignedBalance
                if (idx == 0 && signedBal != null) {
                    derivedOpening = signedBal.subtract(stmtCredit).add(stmtDebit).setScale(2, RoundingMode.HALF_UP)
                } else if (previousBal != null && signedBal != null) {
                    val expected = previousBal.subtract(stmtDebit).add(stmtCredit).setScale(2, RoundingMode.HALF_UP)
                    if (expected.compareTo(signedBal) != 0) {
                        val b = BalanceChainBreak(
                            rowIndex = rowNum,
                            pageNumber = row.pageNumber,
                            expectedBalance = expected,
                            actualBalance = signedBal
                        )
                        rowBreak = b
                        chainBreaks.add(b)
                    }
                }
                if (signedBal != null) {
                    prevSignedBalance = signedBal
                    closingBalance = signedBal
                }

                builtDrafts.add(
                    PdfStatementDraft(
                        id = "pdf_${row.pageNumber}_$rowNum",
                        pageNumber = row.pageNumber,
                        rowIndex = rowNum,
                        rawStatementLine = rawCombined,
                        dateIso = row.dateIso,
                        dateDisplay = row.dateDisplay,
                        narration = fullNarration.ifBlank { merchant },
                        merchant = merchant,
                        reference = row.reference,
                        amount = amt,
                        direction = direction,
                        statementDebit = stmtDebit,
                        statementCredit = stmtCredit,
                        balanceAfter = signedBal,
                        balanceIsOverdrawn = row.balanceIsOverdrawn || (signedBal != null && signedBal.signum() < 0),
                        category = category,
                        balanceBreak = rowBreak,
                        duplicateMatch = null,
                        decision = DraftDecision.ACCEPT
                    )
                )
            }

            if (builtDrafts.isEmpty()) {
                return PdfLoadResult.ScannedOrEmpty(
                    fileMeta,
                    "No valid debit or credit transactions could be extracted from this PDF."
                )
            }

            val pOpen = printedOpening
            val dOpen = derivedOpening
            if (pOpen != null && dOpen != null && pOpen.compareTo(dOpen) != 0) {
                reconciliationIssues.add(
                    "Printed opening balance (${formatIndianAmount(pOpen)}) disagrees with derived opening (${formatIndianAmount(dOpen)})."
                )
            }
            val pClose = printedClosing
            val cBal = closingBalance
            if (pClose != null && cBal != null && pClose.compareTo(cBal) != 0) {
                reconciliationIssues.add(
                    "Printed closing balance (${formatIndianAmount(pClose)}) disagrees with final row balance (${formatIndianAmount(cBal)})."
                )
            }
            val pDebit = printedTotalDebit
            if (pDebit != null && pDebit.compareTo(totalDebit) != 0) {
                reconciliationIssues.add(
                    "Printed total debit (${formatIndianAmount(pDebit)}) disagrees with summed debits (${formatIndianAmount(totalDebit)})."
                )
            }
            val pCredit = printedTotalCredit
            if (pCredit != null && pCredit.compareTo(totalCredit) != 0) {
                reconciliationIssues.add(
                    "Printed total credit (${formatIndianAmount(pCredit)}) disagrees with summed credits (${formatIndianAmount(totalCredit)})."
                )
            }

            val withDuplicates = applyDuplicateDetection(builtDrafts, existingTransactions, selectedAccount)

            val summary = PdfStatementSummary(
                header = statementMeta,
                totalPages = doc.numberOfPages,
                transactionCount = withDuplicates.size,
                derivedOpeningBalance = derivedOpening,
                printedOpeningBalance = printedOpening,
                closingBalance = closingBalance,
                printedClosingBalance = printedClosing,
                totalDebit = totalDebit.setScale(2, RoundingMode.HALF_UP),
                printedTotalDebit = printedTotalDebit,
                totalCredit = totalCredit.setScale(2, RoundingMode.HALF_UP),
                printedTotalCredit = printedTotalCredit,
                chainBreaks = chainBreaks,
                reconciliationIssues = reconciliationIssues
            )

            return PdfLoadResult.Parsed(
                ParsedPdfStatement(
                    fileMeta = fileMeta,
                    summary = summary,
                    drafts = withDuplicates,
                    usedMapping = usedMapping ?: BankColumnMapping(
                        bankKey = bankKey,
                        profileId = statementMeta.profileId,
                        columnCount = 6,
                        rolesByIndex = listOf(
                            StatementColumnRole.DATE,
                            StatementColumnRole.REFERENCE,
                            StatementColumnRole.REMARKS,
                            StatementColumnRole.DEBIT,
                            StatementColumnRole.CREDIT,
                            StatementColumnRole.BALANCE
                        )
                    )
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            return PdfLoadResult.Error(
                fileMeta,
                "Could not read this PDF (${t.localizedMessage ?: t.javaClass.simpleName})."
            )
        } finally {
            if (password != null) {
                Arrays.fill(password, '\u0000')
            }
            runCatching { doc?.close() }
        }
    }

    /**
     * Re-evaluates duplicate matches cleanly when the user switches the target Account in the review queue,
     * preserving manual user decisions on non-reclassified items when desired.
     */
    fun applyDuplicateDetection(
        drafts: List<PdfStatementDraft>,
        existingTransactions: List<Transaction>,
        selectedAccount: Account?
    ): List<PdfStatementDraft> {
        val relevantExisting = existingTransactions.filter { tx ->
            if (selectedAccount == null) {
                true
            } else {
                // Compare against transactions on the selected account OR unlinked transactions (e.g. SMS/manual)
                val acctId = tx.fromAccountId?.takeIf { it.isNotBlank() }
                val toId = tx.toAccountId?.takeIf { it.isNotBlank() }
                (acctId == null && toId == null) ||
                    acctId == selectedAccount.id ||
                    toId == selectedAccount.id ||
                    tx.paymentMethod.contains(selectedAccount.name, ignoreCase = true)
            }
        }

        val existingByRef = mutableMapOf<String, Transaction>()
        val existingIndexed = relevantExisting.map { tx ->
            val ref = tx.refNumber?.trim().orEmpty()
            if (ref.isNotBlank()) {
                existingByRef[ref.lowercase(Locale.US)] = tx
            }
            val iso = millisToIso(tx.occurredAtMillis)
            val amt = BigDecimal.valueOf(tx.amount).setScale(2, RoundingMode.HALF_UP)
            val normNarration = normalizeNarrationForDup("${tx.merchant} ${tx.note.orEmpty()}")
            Triple(tx, Triple(iso, amt, normNarration), tx.statusTag)
        }

        return drafts.map { draft ->
            if (draft.decision == DraftDecision.DISCARDED) return@map draft
            var match: PdfDuplicateMatch? = null

            val cleanRef = draft.reference.trim().lowercase(Locale.US)
            if (cleanRef.isNotBlank()) {
                val refHit = existingByRef[cleanRef] ?: run {
                    // Also check 12-digit UPI ref inside narration
                    val narrationUpiRef = Regex("""\b(\d{10,16})\b""").find(draft.narration)?.groupValues?.getOrNull(1)
                    if (narrationUpiRef != null) existingByRef[narrationUpiRef] else null
                }
                if (refHit != null) {
                    match = PdfDuplicateMatch(
                        existingTransactionId = refHit.id,
                        matchedReason = "Same reference #${refHit.refNumber}",
                        existingMerchant = refHit.merchant,
                        existingDateLabel = refHit.dateLabel
                    )
                }
            }

            if (match == null) {
                val draftNorm = normalizeNarrationForDup("${draft.narration} ${draft.merchant}")
                for ((tx, keyTriple, statusTag) in existingIndexed) {
                    val (txIso, txAmt, txNorm) = keyTriple
                    if (txIso != draft.dateIso) continue
                    if (txAmt.compareTo(draft.amount) != 0) continue
                    val txIsIncome = statusTag.equals("Income", ignoreCase = true)
                    val draftIsIncome = draft.direction == EntryType.INCOME
                    if (txIsIncome != draftIsIncome) continue

                    if (areNarrationsSimilar(draftNorm, txNorm)) {
                        match = PdfDuplicateMatch(
                            existingTransactionId = tx.id,
                            matchedReason = "Same date, amount & narration matches \"${tx.merchant}\"",
                            existingMerchant = tx.merchant,
                            existingDateLabel = tx.dateLabel
                        )
                        break
                    }
                }
            }

            val nextDecision = when {
                match != null && draft.duplicateMatch == null -> DraftDecision.SKIP
                match == null && draft.duplicateMatch != null && draft.decision == DraftDecision.SKIP -> DraftDecision.ACCEPT
                else -> draft.decision
            }
            draft.copy(duplicateMatch = match, decision = nextDecision)
        }
    }

    private fun groupIntoVisualLines(pageNumber: Int, rawTokens: List<WordToken>): List<VisualLine> {
        if (rawTokens.isEmpty()) return emptyList()
        val sorted = rawTokens.sortedWith(compareBy<WordToken> { it.baselineY }.thenBy { it.leftX })
        val fontSizes = sorted.map { it.fontSize }.sorted()
        val medianFs = fontSizes[fontSizes.size / 2]
        val yTol = (medianFs * 0.42f).coerceIn(2.2f, 3.8f)

        val lines = mutableListOf<VisualLine>()
        var currentTokens = mutableListOf<WordToken>()
        var anchorY = sorted.first().baselineY

        for (tok in sorted) {
            if (currentTokens.isEmpty()) {
                currentTokens.add(tok)
                anchorY = tok.baselineY
            } else if (abs(tok.baselineY - anchorY) <= yTol) {
                currentTokens.add(tok)
            } else {
                lines.add(
                    VisualLine(
                        pageNumber = pageNumber,
                        baselineY = anchorY,
                        tokens = coalesceAmountSuffixTokens(currentTokens.sortedBy { it.leftX })
                    )
                )
                currentTokens = mutableListOf(tok)
                anchorY = tok.baselineY
            }
        }
        if (currentTokens.isNotEmpty()) {
            lines.add(
                VisualLine(
                    pageNumber = pageNumber,
                    baselineY = anchorY,
                    tokens = coalesceAmountSuffixTokens(currentTokens.sortedBy { it.leftX })
                )
            )
        }
        return lines
    }

    /**
     * Merges trailing "Dr" / "Cr" / "(Dr)" / "(Cr)" tokens right next to a numeric token
     * so "899.00 (Dr)" or "1,040.00 Cr" parses cleanly as a single amount cell.
     */
    private fun coalesceAmountSuffixTokens(tokens: List<WordToken>): List<WordToken> {
        if (tokens.size < 2) return tokens
        val out = mutableListOf<WordToken>()
        var i = 0
        while (i < tokens.size) {
            val cur = tokens[i]
            if (i + 1 < tokens.size) {
                val nxt = tokens[i + 1]
                val gap = nxt.leftX - cur.rightX
                if (gap in -2f..14f && DR_CR_SUFFIX_ONLY_RE.matches(nxt.text) && AMOUNT_TOKEN_RE.matches(cur.text)) {
                    out.add(
                        cur.copy(
                            text = "${cur.text} ${nxt.text}",
                            rightX = maxOf(cur.rightX, nxt.rightX)
                        )
                    )
                    i += 2
                    continue
                }
            }
            out.add(cur)
            i++
        }
        return out
    }

    private fun detectPageHeader(lines: List<VisualLine>): PageTableHeader? {
        for (i in lines.indices) {
            val line = lines[i]
            val single = parseHeaderCandidate(listOf(line))
            if (single != null) return single

            if (i + 1 < lines.size) {
                val next = lines[i + 1]
                if (next.baselineY - line.baselineY in 1f..20f) {
                    val combined = parseHeaderCandidate(listOf(line, next))
                    if (combined != null) return combined
                }
            }
        }
        return null
    }

    private val HEADER_STARTER_WORDS = setOf(
        "transaction", "txn", "tran", "value", "post", "posting",
        "date", "id", "ref", "reference", "utr", "chq", "cheque",
        "remark", "remarks", "narration", "particular", "particulars", "description", "detail", "details",
        "debit", "withdrawal", "withdrawals", "dr",
        "credit", "deposit", "deposits", "cr",
        "balance", "bal", "closing",
        "amount", "amt"
    )

    private fun parseHeaderCandidate(candidateLines: List<VisualLine>): PageTableHeader? {
        val allTokens = candidateLines.flatMap { it.tokens }.sortedBy { it.leftX }
        if (allTokens.size < 3) return null
        val medianFs = allTokens.map { it.fontSize }.sorted()[allTokens.size / 2]
        val gapSplit = maxOf(medianFs * 0.65f, 4.5f)

        // Group tokens into horizontal header cells
        val rawCells = mutableListOf<MutableList<WordToken>>()
        for (tok in allTokens) {
            val lastCell = rawCells.lastOrNull()
            if (lastCell == null) {
                rawCells.add(mutableListOf(tok))
            } else {
                val prevRight = lastCell.maxOf { it.rightX }
                val prevLeft = lastCell.minOf { it.leftX }
                val overlapsVerticallyStacked = candidateLines.size > 1 &&
                    tok.leftX <= prevRight + 4f && tok.rightX >= prevLeft - 4f
                val horizontalGap = tok.leftX - prevRight
                if (overlapsVerticallyStacked || horizontalGap <= gapSplit) {
                    lastCell.add(tok)
                } else {
                    rawCells.add(mutableListOf(tok))
                }
            }
        }

        val cells = rawCells.flatMap { cellTokens ->
            splitMergedHeaderCell(cellTokens)
        }

        val detected = mutableListOf<DetectedColumn>()
        for (cellTokens in cells) {
            val sortedCell = cellTokens.sortedWith(compareBy<WordToken> { it.baselineY }.thenBy { it.leftX })
            val label = sortedCell.joinToString(" ") { it.text }.trim()
            val role = classifyHeaderLabel(label)
            if (role != StatementColumnRole.IGNORE) {
                detected.add(
                    DetectedColumn(
                        role = role,
                        label = label,
                        labelLeftX = cellTokens.minOf { it.leftX },
                        labelRightX = cellTokens.maxOf { it.rightX }
                    )
                )
            }
        }

        val roles = detected.map { it.role }.toSet()
        val hasDate = StatementColumnRole.DATE in roles
        val hasAmountLike = StatementColumnRole.DEBIT in roles ||
            StatementColumnRole.CREDIT in roles ||
            StatementColumnRole.AMOUNT in roles ||
            StatementColumnRole.BALANCE in roles
        if (!hasDate || !hasAmountLike || detected.size < 3) return null

        val topY = candidateLines.minOf { it.baselineY }
        val bottomY = candidateLines.maxOf { it.baselineY }
        return PageTableHeader(
            headerTopY = topY,
            headerBottomY = bottomY,
            columns = detected.sortedBy { it.labelCenterX }
        )
    }

    private fun splitMergedHeaderCell(cellTokens: List<WordToken>): List<List<WordToken>> {
        if (cellTokens.size <= 1) return listOf(cellTokens)
        val minY = cellTokens.minOf { it.baselineY }
        val maxY = cellTokens.maxOf { it.baselineY }
        // Multi-line header stacks sharing X belong together unless horizontally disjoint
        if (maxY - minY > 4.2f) {
            val byXBand = mutableListOf<MutableList<WordToken>>()
            for (tok in cellTokens.sortedBy { it.leftX }) {
                val last = byXBand.lastOrNull()
                if (last == null) {
                    byXBand.add(mutableListOf(tok))
                } else {
                    val lastLeft = last.minOf { it.leftX }
                    val lastRight = last.maxOf { it.rightX }
                    if (tok.leftX <= lastRight + 3.0f && tok.rightX >= lastLeft - 3.0f) {
                        last.add(tok)
                    } else {
                        byXBand.add(mutableListOf(tok))
                    }
                }
            }
            if (byXBand.size > 1) {
                return byXBand.flatMap { band ->
                    if (band.maxOf { it.baselineY } - band.minOf { it.baselineY } <= 4.2f) {
                        splitHorizontalHeaderTokens(band.sortedBy { it.leftX })
                    } else {
                        listOf(band)
                    }
                }
            }
            return listOf(cellTokens)
        }
        return splitHorizontalHeaderTokens(cellTokens.sortedBy { it.leftX })
    }

    private fun splitHorizontalHeaderTokens(sorted: List<WordToken>): List<List<WordToken>> {
        if (sorted.size <= 1) return listOf(sorted)
        val out = mutableListOf<MutableList<WordToken>>()
        var cur = mutableListOf<WordToken>()
        for (i in sorted.indices) {
            val tok = sorted[i]
            if (cur.isEmpty()) {
                cur.add(tok)
                continue
            }
            val curRole = classifyHeaderLabel(cur.joinToString(" ") { it.text })
            val cleanWord = tok.text.replace(Regex("""[^A-Za-z]"""), "").lowercase(Locale.US)
            val shouldSplit = if (curRole != StatementColumnRole.IGNORE && cleanWord in HEADER_STARTER_WORDS) {
                when (cleanWord) {
                    "amount", "amt" -> curRole !in setOf(
                        StatementColumnRole.DEBIT,
                        StatementColumnRole.CREDIT,
                        StatementColumnRole.BALANCE,
                        StatementColumnRole.AMOUNT
                    )
                    "date" -> curRole != StatementColumnRole.DATE
                    "id", "ref", "reference", "utr", "chq", "cheque" -> curRole != StatementColumnRole.REFERENCE
                    "remark", "remarks", "narration", "particular", "particulars", "description", "detail", "details" ->
                        curRole != StatementColumnRole.REMARKS
                    "debit", "withdrawal", "withdrawals", "dr" -> curRole != StatementColumnRole.DEBIT
                    "credit", "deposit", "deposits", "cr" -> curRole != StatementColumnRole.CREDIT
                    "balance", "bal", "closing" -> curRole != StatementColumnRole.BALANCE
                    else -> true // e.g. "Transaction" / "Txn" / "Tran" / "Value" starting a next column
                }
            } else {
                false
            }
            if (shouldSplit) {
                out.add(cur)
                cur = mutableListOf(tok)
            } else {
                cur.add(tok)
            }
        }
        if (cur.isNotEmpty()) out.add(cur)
        return out
    }

    private fun classifyHeaderLabel(rawLabel: String): StatementColumnRole {
        val clean = rawLabel
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace("₹", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .lowercase(Locale.US)
        return when {
            clean == "date" ||
                clean.contains("transaction date") ||
                clean.contains("txn date") ||
                clean.contains("tran date") ||
                clean.contains("value date") ||
                clean.contains("post date") -> StatementColumnRole.DATE

            clean.contains("transaction id") ||
                clean.contains("txn id") ||
                clean.contains("tran id") ||
                clean.contains("ref") ||
                clean.contains("utr") ||
                clean.contains("chq") ||
                clean.contains("cheque") -> StatementColumnRole.REFERENCE

            clean.contains("remark") ||
                clean.contains("narration") ||
                clean.contains("particular") ||
                clean.contains("description") ||
                clean.contains("detail") -> StatementColumnRole.REMARKS

            clean.contains("debit") ||
                clean.contains("withdraw") ||
                clean == "dr" ||
                clean.startsWith("dr ") -> StatementColumnRole.DEBIT

            clean.contains("credit") ||
                clean.contains("deposit") ||
                clean == "cr" ||
                clean.startsWith("cr ") -> StatementColumnRole.CREDIT

            clean.contains("balance") ||
                clean == "bal" -> StatementColumnRole.BALANCE

            clean.contains("amount") -> StatementColumnRole.AMOUNT
            else -> StatementColumnRole.IGNORE
        }
    }

    private fun extractRowsFromPage(
        pageNumber: Int,
        lines: List<VisualLine>,
        columns: List<DetectedColumn>
    ): List<ExtractedRowCandidate> {
        if (lines.isEmpty() || columns.isEmpty()) return emptyList()

        // Find anchor lines (lines with a valid date in the DATE column AND at least one amount/balance)
        val anchorIndices = mutableListOf<Int>()
        val anchorDates = mutableMapOf<Int, Pair<String, String>>()
        val anchorAmounts = mutableMapOf<Int, ParsedRowCells>()

        lines.forEachIndexed { idx, line ->
            val cells = bucketLineIntoColumns(line, columns)
            val dateText = cells.textFor(StatementColumnRole.DATE)
            val parsedDate = parseStatementDate(dateText)
                ?: parseStatementDate(line.tokens.firstOrNull()?.text.orEmpty().takeIf {
                    (columns.firstOrNull { c -> c.role == StatementColumnRole.DATE }?.let { dc ->
                        line.tokens.first().leftX <= dc.labelRightX + 32f
                    } == true)
                }.orEmpty())

            if (parsedDate != null) {
                val debitAmt = parseIndianAmount(cells.textFor(StatementColumnRole.DEBIT))
                val creditAmt = parseIndianAmount(cells.textFor(StatementColumnRole.CREDIT))
                val singleAmt = parseIndianAmount(cells.textFor(StatementColumnRole.AMOUNT))
                val balAmt = parseIndianAmount(cells.textFor(StatementColumnRole.BALANCE))
                if (debitAmt != null || creditAmt != null || singleAmt != null || balAmt != null) {
                    anchorIndices.add(idx)
                    anchorDates[idx] = parsedDate
                    anchorAmounts[idx] = cells
                }
            }
        }

        if (anchorIndices.isEmpty()) return emptyList()

        // Assign every non-anchor line on the page to its NEAREST anchor line by baselineY distance
        // (Trap 1: vertically centered remarks where line 1 is above and line 2 is below the anchor line)
        val linesByAnchor = linkedMapOf<Int, MutableList<Pair<VisualLine, ParsedRowCells>>>()
        anchorIndices.forEach { aIdx ->
            linesByAnchor[aIdx] = mutableListOf()
        }

        lines.forEachIndexed { idx, line ->
            if (idx in anchorAmounts) {
                linesByAnchor[idx]?.add(line to anchorAmounts[idx]!!)
            } else {
                var bestAnchorIdx = -1
                var bestDist = Float.MAX_VALUE
                for (aIdx in anchorIndices) {
                    val d = abs(line.baselineY - lines[aIdx].baselineY)
                    if (d < bestDist) {
                        bestDist = d
                        bestAnchorIdx = aIdx
                    }
                }
                if (bestAnchorIdx >= 0 && bestDist <= 48f) {
                    val cells = bucketLineIntoColumns(line, columns)
                    linesByAnchor[bestAnchorIdx]?.add(line to cells)
                }
            }
        }

        val out = mutableListOf<ExtractedRowCandidate>()
        for (aIdx in anchorIndices) {
            val group = linesByAnchor[aIdx].orEmpty().sortedBy { it.first.baselineY }
            val anchorCells = anchorAmounts[aIdx]!!
            val (dateIso, dateDisplay) = anchorDates[aIdx]!!

            val debitParsed = parseIndianAmount(anchorCells.textFor(StatementColumnRole.DEBIT))
            val creditParsed = parseIndianAmount(anchorCells.textFor(StatementColumnRole.CREDIT))
            val singleParsed = parseIndianAmount(anchorCells.textFor(StatementColumnRole.AMOUNT))
            val balParsed = parseIndianAmount(anchorCells.textFor(StatementColumnRole.BALANCE))

            val ref = group.mapNotNull { (_, c) ->
                c.textFor(StatementColumnRole.REFERENCE).takeIf { it.isNotBlank() }
            }.joinToString(" ").trim()

            val remarksLines = group.mapNotNull { (visLine, c) ->
                val rem = c.textFor(StatementColumnRole.REMARKS).trim()
                rem.takeIf { it.isNotEmpty() } ?: run {
                    // If columns weren't strict and this non-anchor line only contains remark text
                    if (visLine !== lines[aIdx] && c.hasNoNumericCells()) {
                        visLine.fullText.takeIf { it.isNotBlank() }
                    } else null
                }
            }.toMutableList()

            val rawLines = group.map { it.first.fullText }.toMutableList()

            out.add(
                ExtractedRowCandidate(
                    pageNumber = pageNumber,
                    anchorLineIndex = aIdx,
                    dateIso = dateIso,
                    dateDisplay = dateDisplay,
                    reference = ref,
                    remarksLines = remarksLines,
                    rawLines = rawLines,
                    debitAmount = debitParsed?.value,
                    creditAmount = creditParsed?.value,
                    singleAmount = singleParsed,
                    balanceAmount = balParsed?.value,
                    balanceIsOverdrawn = (balParsed?.isDebitSuffix == true) || (balParsed?.isNegative == true)
                )
            )
        }
        return out
    }

    private class ParsedRowCells {
        private val buckets = mutableMapOf<StatementColumnRole, MutableList<WordToken>>()

        fun add(role: StatementColumnRole, tok: WordToken) {
            buckets.getOrPut(role) { mutableListOf() }.add(tok)
        }

        fun textFor(role: StatementColumnRole): String =
            buckets[role]?.sortedBy { it.leftX }?.joinToString(" ") { it.text }?.trim().orEmpty()

        fun hasNoNumericCells(): Boolean {
            return textFor(StatementColumnRole.DEBIT).isBlank() &&
                textFor(StatementColumnRole.CREDIT).isBlank() &&
                textFor(StatementColumnRole.BALANCE).isBlank() &&
                textFor(StatementColumnRole.AMOUNT).isBlank()
        }
    }

    private fun bucketLineIntoColumns(
        line: VisualLine,
        columns: List<DetectedColumn>
    ): ParsedRowCells {
        val cells = ParsedRowCells()
        val orderedCols = columns.sortedBy { it.labelCenterX }
        val numericRoles = setOf(
            StatementColumnRole.DEBIT,
            StatementColumnRole.CREDIT,
            StatementColumnRole.BALANCE,
            StatementColumnRole.AMOUNT
        )
        val numericCols = orderedCols.filter { it.role in numericRoles }
        val firstNumericStart = numericCols.minOfOrNull { it.labelLeftX } ?: Float.MAX_VALUE

        for (tok in line.tokens) {
            val tokIsAmountLike = AMOUNT_TOKEN_RE.matches(tok.text.trim())
            if (tokIsAmountLike && numericCols.isNotEmpty() && tok.rightX >= firstNumericStart - 22f) {
                // Match against numeric columns using weighted proximity of centerX and rightX
                val bestNumeric = numericCols.minByOrNull { col ->
                    val centerDist = abs(tok.centerX - col.labelCenterX)
                    val rightDist = abs(tok.rightX - col.labelRightX)
                    0.5f * centerDist + 0.5f * rightDist
                }
                if (bestNumeric != null) {
                    cells.add(bestNumeric.role, tok)
                    continue
                }
            }

            // General spatial column assignment for left-aligned text & non-amount tokens
            var assignedRole: StatementColumnRole? = null
            for (i in orderedCols.indices) {
                val cur = orderedCols[i]
                val next = orderedCols.getOrNull(i + 1)
                val rightBoundary = when {
                    next == null -> Float.MAX_VALUE
                    cur.role == StatementColumnRole.REMARKS && next.role in numericRoles ->
                        maxOf(cur.labelLeftX + 12f, next.labelLeftX - 18f)
                    next.role in numericRoles -> maxOf(cur.labelLeftX + 12f, next.labelLeftX - 10f)
                    else -> maxOf(cur.labelLeftX + 12f, next.labelLeftX - 6f)
                }
                if (tok.leftX < rightBoundary || i == orderedCols.lastIndex) {
                    assignedRole = cur.role
                    break
                }
            }
            if (assignedRole != null && assignedRole != StatementColumnRole.IGNORE) {
                cells.add(assignedRole, tok)
            }
        }
        return cells
    }

    private fun extractBalanceFromSummaryLine(line: VisualLine): BigDecimal? {
        for (tok in line.tokens.asReversed()) {
            val parsed = parseIndianAmount(tok.text)
            if (parsed != null) {
                return if (parsed.isDebitSuffix || parsed.isNegative) parsed.value.negate() else parsed.value
            }
        }
        return null
    }

    private fun extractTotalsFromSummaryLine(
        line: VisualLine,
        columns: List<DetectedColumn>
    ): Pair<BigDecimal?, BigDecimal?> {
        val cells = bucketLineIntoColumns(line, columns)
        val debit = parseIndianAmount(cells.textFor(StatementColumnRole.DEBIT))?.value
        val credit = parseIndianAmount(cells.textFor(StatementColumnRole.CREDIT))?.value
        return debit to credit
    }

    private fun extractStatementHeaderMetadata(headerLines: List<VisualLine>): StatementHeaderMetadata {
        val fullText = headerLines.joinToString("\n") { it.fullText }
        val ifsc = IFSC_RE.find(fullText)?.groupValues?.getOrNull(1)

        val (profileId, detectedBank) = when {
            fullText.contains("Union Bank of India", ignoreCase = true) ||
                ifsc?.startsWith("UBIN", ignoreCase = true) == true ->
                BankProfileId.UNION_BANK_OF_INDIA to "Union Bank of India"
            fullText.contains("HDFC Bank", ignoreCase = true) || ifsc?.startsWith("HDFC") == true ->
                BankProfileId.GENERIC to "HDFC Bank"
            fullText.contains("ICICI Bank", ignoreCase = true) || ifsc?.startsWith("ICIC") == true ->
                BankProfileId.GENERIC to "ICICI Bank"
            fullText.contains("State Bank of India", ignoreCase = true) || ifsc?.startsWith("SBIN") == true ->
                BankProfileId.GENERIC to "State Bank of India"
            fullText.contains("Axis Bank", ignoreCase = true) || ifsc?.startsWith("UTIB") == true ->
                BankProfileId.GENERIC to "Axis Bank"
            fullText.contains("Kotak", ignoreCase = true) || ifsc?.startsWith("KKBK") == true ->
                BankProfileId.GENERIC to "Kotak Mahindra Bank"
            else -> BankProfileId.GENERIC to "Bank Statement"
        }

        val acctMasked = ACCOUNT_MASKED_RE.find(fullText)?.groupValues?.getOrNull(1)?.trim()
        val last4 = acctMasked?.filter { it.isDigit() }?.takeLast(4)?.takeIf { it.length == 4 }
        val custId = CUSTOMER_ID_RE.find(fullText)?.groupValues?.getOrNull(1)?.trim()
        val acctType = ACCOUNT_TYPE_RE.find(fullText)?.groupValues?.getOrNull(1)?.trim()
        val acctName = ACCOUNT_NAME_RE.find(fullText)?.groupValues?.getOrNull(1)?.trim()
        val currency = CURRENCY_RE.find(fullText)?.groupValues?.getOrNull(1)?.trim()
        val stmtDate = STMT_DATE_RE.find(fullText)?.groupValues?.getOrNull(1)?.trim()
        val stmtPeriod = STMT_PERIOD_RE.find(fullText)?.groupValues?.getOrNull(1)?.trim()

        // Extract left-side customer name heuristic (first line under bank name if not containing key-value colon)
        val customerName = headerLines.firstOrNull { line ->
            val t = line.fullText
            !t.contains("Union Bank", ignoreCase = true) &&
                !t.contains("Statement", ignoreCase = true) &&
                !t.contains("Customer", ignoreCase = true) &&
                !t.contains("Account", ignoreCase = true) &&
                !t.contains("IFSC", ignoreCase = true) &&
                t.length in 3..48
        }?.let { line ->
            // Take left half tokens in case two-column header puts right column on same baseline
            val pageMid = 290f
            line.tokens.filter { it.leftX < pageMid }.joinToString(" ") { it.text }.trim()
        }?.takeIf { it.isNotBlank() && !it.contains(":") }

        return StatementHeaderMetadata(
            bankName = detectedBank,
            profileId = profileId,
            customerName = customerName,
            customerId = custId,
            accountType = acctType,
            accountName = acctName,
            accountNumberMasked = acctMasked,
            accountLast4 = last4,
            currency = currency,
            ifsc = ifsc,
            statementDate = stmtDate,
            statementPeriod = stmtPeriod
        )
    }

    private fun resolveBankKey(meta: StatementHeaderMetadata): String {
        val raw = when {
            !meta.ifsc.isNullOrBlank() -> meta.ifsc.take(4)
            meta.bankName.isNotBlank() -> meta.bankName
            else -> "generic"
        }
        return BankProfileStore.normalizeBankKey(raw).ifBlank { "generic" }
    }

    private fun buildSampleColumnsFromLines(lines: List<VisualLine>): List<RawColumnSampleRow> {
        if (lines.isEmpty()) return emptyList()
        val rows = lines.map { line ->
            val cells = mutableListOf<String>()
            var cur = StringBuilder()
            var prevRight = -1f
            for (tok in line.tokens) {
                if (prevRight < 0f) {
                    cur.append(tok.text)
                    prevRight = tok.rightX
                } else if (tok.leftX - prevRight > 12f) {
                    cells.add(cur.toString().trim())
                    cur = StringBuilder(tok.text)
                    prevRight = tok.rightX
                } else {
                    cur.append(" ").append(tok.text)
                    prevRight = maxOf(prevRight, tok.rightX)
                }
            }
            if (cur.isNotEmpty()) cells.add(cur.toString().trim())
            RawColumnSampleRow(pageNumber = line.pageNumber, cells = cells, rawLine = line.fullText)
        }
        return rows.filter { it.cells.size >= 2 }
    }

    private fun synthesizeColumnsFromLines(
        lines: List<VisualLine>,
        mapping: BankColumnMapping
    ): List<DetectedColumn> {
        val sampleLine = lines.firstOrNull { line ->
            line.tokens.any { parseStatementDate(it.text) != null }
        } ?: return emptyList()

        val cells = mutableListOf<MutableList<WordToken>>()
        for (tok in sampleLine.tokens) {
            val last = cells.lastOrNull()
            if (last == null || tok.leftX - last.maxOf { it.rightX } > 12f) {
                cells.add(mutableListOf(tok))
            } else {
                last.add(tok)
            }
        }
        return mapping.rolesByIndex.mapIndexed { idx, role ->
            val cellToks = cells.getOrNull(idx)
            val fallbackLeft = idx * 85f + 30f
            DetectedColumn(
                role = role,
                label = role.label,
                labelLeftX = cellToks?.minOfOrNull { it.leftX } ?: fallbackLeft,
                labelRightX = cellToks?.maxOfOrNull { it.rightX } ?: (fallbackLeft + 70f)
            )
        }
    }

    private fun defaultRolesForColumnCount(count: Int): List<StatementColumnRole> {
        return when (count) {
            6 -> listOf(
                StatementColumnRole.DATE,
                StatementColumnRole.REFERENCE,
                StatementColumnRole.REMARKS,
                StatementColumnRole.DEBIT,
                StatementColumnRole.CREDIT,
                StatementColumnRole.BALANCE
            )
            5 -> listOf(
                StatementColumnRole.DATE,
                StatementColumnRole.REMARKS,
                StatementColumnRole.DEBIT,
                StatementColumnRole.CREDIT,
                StatementColumnRole.BALANCE
            )
            4 -> listOf(
                StatementColumnRole.DATE,
                StatementColumnRole.REMARKS,
                StatementColumnRole.AMOUNT,
                StatementColumnRole.BALANCE
            )
            else -> List(count) { idx ->
                when (idx) {
                    0 -> StatementColumnRole.DATE
                    1 -> StatementColumnRole.REMARKS
                    count - 1 -> StatementColumnRole.BALANCE
                    count - 2 -> StatementColumnRole.AMOUNT
                    else -> StatementColumnRole.IGNORE
                }
            }
        }
    }

    fun parseStatementDate(raw: String): Pair<String, String>? {
        val clean = raw.trim().replace(Regex("\\s+"), " ")
        if (clean.length < 6 || clean.length > 20) return null
        val outIso = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outDisp = SimpleDateFormat("dd MMM yyyy", Locale.US)
        for (pattern in DATE_PATTERNS) {
            val fmt = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
            val parsed = runCatching { fmt.parse(clean) }.getOrNull() ?: continue
            // Reject implausible years (< 1990 or > 2099)
            val cal = Calendar.getInstance(Locale.US).apply { time = parsed }
            val yr = cal.get(Calendar.YEAR)
            if (yr in 1990..2099) {
                return outIso.format(parsed) to outDisp.format(parsed)
            }
        }
        return null
    }

    private fun parseIndianAmount(raw: String): ParsedAmount? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null

        var working = trimmed
            .replace("₹", "")
            .replace(Regex("""\b(?:Rs\.?|INR)\b""", RegexOption.IGNORE_CASE), "")
            .trim()

        var isDebit = false
        var isCredit = false
        var isNeg = false

        val suffixMatch = Regex("""(?:\(\s*(Dr|Cr)\s*\)|\b(Dr|Cr))$""", RegexOption.IGNORE_CASE).find(working)
        if (suffixMatch != null) {
            val tag = (suffixMatch.groupValues[1].ifBlank { suffixMatch.groupValues[2] }).uppercase(Locale.US)
            if (tag == "DR") isDebit = true
            if (tag == "CR") isCredit = true
            working = working.removeRange(suffixMatch.range).trim()
        }

        if (working.startsWith("(") && working.endsWith(")")) {
            isNeg = true
            working = working.removePrefix("(").removeSuffix(")").trim()
        }
        if (working.startsWith("-")) {
            isNeg = true
            working = working.removePrefix("-").trim()
        } else if (working.startsWith("+")) {
            working = working.removePrefix("+").trim()
        }

        val noCommas = working.replace(",", "").replace(" ", "")
        if (!Regex("""^\d+(?:\.\d{1,4})?$""").matches(noCommas)) return null

        val bd = runCatching { BigDecimal(noCommas).setScale(2, RoundingMode.HALF_UP) }.getOrNull() ?: return null
        return ParsedAmount(
            value = bd,
            isDebitSuffix = isDebit,
            isCreditSuffix = isCredit,
            isNegative = isNeg
        )
    }

    private fun joinNarrationLines(lines: List<String>): String {
        if (lines.isEmpty()) return ""
        val sb = StringBuilder()
        for (rawLine in lines) {
            val clean = rawLine.trim()
            if (clean.isEmpty()) continue
            if (sb.isEmpty()) {
                sb.append(clean)
            } else if (clean.startsWith("/")) {
                sb.append(clean)
            } else {
                sb.append(" ").append(clean)
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun extractMerchantFromNarration(
        narration: String,
        reference: String,
        direction: EntryType
    ): String {
        if (narration.isBlank()) {
            return if (reference.isNotBlank()) "Txn $reference" else "Bank Entry"
        }
        // UPIAB/633568231975/CR/TANMAY S/UBIN/marathetanmay4 -> "Tanmay S"
        val upiSlash = Regex(
            """^UPI[A-Z]*/\d{6,16}/(?:CR|DR)/([^/]+)(?:/[A-Z]{4}/([^/\s]+))?""",
            RegexOption.IGNORE_CASE
        ).find(narration.trim())
        if (upiSlash != null) {
            val payee = upiSlash.groupValues[1].trim()
            if (payee.isNotBlank()) {
                return payee.lowercase(Locale.US)
                    .split(Regex("\\s+"))
                    .joinToString(" ") { w -> w.replaceFirstChar { it.titlecase(Locale.US) } }
                    .take(80)
            }
        }
        // UPI/123456789/Swiggy/... or NEFT/REF/PAYEE NAME
        val slashParts = narration.split("/").map { it.trim() }.filter { it.isNotBlank() }
        if (slashParts.size >= 3) {
            val meaningful = slashParts.firstOrNull { seg ->
                !seg.equals("UPI", true) &&
                    !seg.equals("UPIAB", true) &&
                    !seg.equals("UPIAR", true) &&
                    !seg.equals("NEFT", true) &&
                    !seg.equals("IMPS", true) &&
                    !seg.equals("RTGS", true) &&
                    !seg.equals("CR", true) &&
                    !seg.equals("DR", true) &&
                    !Regex("""^\d+$""").matches(seg) &&
                    !Regex("""^[A-Z]{4}$""").matches(seg) &&
                    !seg.contains("@") &&
                    seg.length >= 2
            }
            if (!meaningful.isNullOrBlank()) {
                return meaningful.lowercase(Locale.US)
                    .split(Regex("\\s+"))
                    .joinToString(" ") { w -> w.replaceFirstChar { it.titlecase(Locale.US) } }
                    .take(80)
            }
        }
        val cleaned = narration
            .replace(Regex("""\b(?:UPI|IMPS|NEFT|RTGS|POS|ATM)\b""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""/\d{6,}/?"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned.ifBlank {
            if (direction == EntryType.INCOME) "Bank Credit" else "Bank Debit"
        }.take(80)
    }

    private fun normalizeNarrationForDup(raw: String): Set<String> {
        val stripped = raw
            .lowercase(Locale.US)
            .replace(Regex("""upi[a-z]*/\d{6,16}/(?:cr|dr)/?"""), " ")
            .replace(Regex("""\b\d{8,18}\b"""), " ")
            .replace(Regex("""@[a-z0-9.\-]+"""), " ")
            .replace(Regex("""[^a-z0-9\s]"""), " ")
        val stop = setOf(
            "upi", "upiab", "upiar", "neft", "imps", "rtgs", "cr", "dr",
            "ubin", "hdfc", "icic", "sbin", "utib", "vpa", "to", "from",
            "towards", "payment", "pay", "ref", "in", "order", "online", "pvt", "ltd", "india"
        )
        return stripped.split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.length >= 2 && it !in stop }
            .toSet()
    }

    private fun areNarrationsSimilar(a: Set<String>, b: Set<String>): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        val intersection = a.intersect(b)
        if (intersection.isEmpty()) return false
        val union = a.union(b)
        val jaccard = intersection.size.toDouble() / union.size.toDouble()
        val containment = intersection.size.toDouble() / minOf(a.size, b.size).toDouble()
        return jaccard >= 0.40 || containment >= 0.60 || intersection.any { it.length >= 5 }
    }

    private fun millisToIso(millis: Long): String {
        val cal = Calendar.getInstance(Locale.US).apply { timeInMillis = millis }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatIndianAmount(amount: BigDecimal, currencySymbol: String = "₹"): String {
        val negative = amount.signum() < 0
        val absVal = amount.abs().setScale(2, RoundingMode.HALF_UP)
        val intPart = absVal.toBigInteger().toString()
        val decPart = absVal.toPlainString().substringAfter('.', "00").padEnd(2, '0').take(2)

        val groupedInt = if (intPart.length <= 3) {
            intPart
        } else {
            val last3 = intPart.takeLast(3)
            val rest = intPart.dropLast(3)
            val sb = StringBuilder()
            var idx = rest.length
            while (idx > 0) {
                val start = (idx - 2).coerceAtLeast(0)
                if (sb.isNotEmpty()) sb.insert(0, ",")
                sb.insert(0, rest.substring(start, idx))
                idx = start
            }
            "$sb,$last3"
        }
        val prefix = if (negative) "-$currencySymbol" else currencySymbol
        return "$prefix$groupedInt.$decPart"
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.2f MB", mb)
    }

    @Suppress("UNUSED")
    private fun unusedFormatterRef(): DecimalFormat =
        DecimalFormat("#,##,##0.00", DecimalFormatSymbols(Locale.US))
}

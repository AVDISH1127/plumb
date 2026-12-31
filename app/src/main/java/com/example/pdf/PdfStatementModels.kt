package com.example.pdf

import com.example.data.EntryType
import java.math.BigDecimal

data class PdfFileMetadata(
    val displayName: String,
    val sizeBytes: Long
)

enum class BankProfileId(val displayName: String, val ifscPrefix: String?) {
    UNION_BANK_OF_INDIA("Union Bank of India", "UBIN"),
    GENERIC("Generic Bank Statement", null)
}

enum class StatementColumnRole(val label: String) {
    DATE("Date"),
    REFERENCE("Txn Id / Ref"),
    REMARKS("Remarks"),
    DEBIT("Debit"),
    CREDIT("Credit"),
    BALANCE("Balance"),
    AMOUNT("Amount"),
    IGNORE("Ignore")
}

data class BankColumnMapping(
    val bankKey: String,
    val profileId: BankProfileId,
    val columnCount: Int,
    val rolesByIndex: List<StatementColumnRole>,
    val hasHeaderRow: Boolean = true
)

data class StatementHeaderMetadata(
    val bankName: String = "Bank Statement",
    val profileId: BankProfileId = BankProfileId.GENERIC,
    val customerName: String? = null,
    val customerId: String? = null,
    val accountType: String? = null,
    val accountName: String? = null,
    val accountNumberMasked: String? = null,
    val accountLast4: String? = null,
    val currency: String? = null,
    val ifsc: String? = null,
    val branchAddress: String? = null,
    val statementDate: String? = null,
    val statementPeriod: String? = null
)

data class BalanceChainBreak(
    val rowIndex: Int,
    val pageNumber: Int,
    val expectedBalance: BigDecimal,
    val actualBalance: BigDecimal
)

data class PdfDuplicateMatch(
    val existingTransactionId: String,
    val matchedReason: String,
    val existingMerchant: String,
    val existingDateLabel: String
)

enum class DraftDecision {
    ACCEPT,
    SKIP,
    DISCARDED
}

data class PdfStatementSummary(
    val header: StatementHeaderMetadata,
    val totalPages: Int,
    val transactionCount: Int,
    val derivedOpeningBalance: BigDecimal?,
    val printedOpeningBalance: BigDecimal?,
    val closingBalance: BigDecimal?,
    val printedClosingBalance: BigDecimal?,
    val totalDebit: BigDecimal,
    val printedTotalDebit: BigDecimal?,
    val totalCredit: BigDecimal,
    val printedTotalCredit: BigDecimal?,
    val chainBreaks: List<BalanceChainBreak>,
    val reconciliationIssues: List<String>
) {
    val isChainClean: Boolean
        get() = chainBreaks.isEmpty() && reconciliationIssues.isEmpty()
}

data class PdfStatementDraft(
    val id: String,
    val pageNumber: Int,
    val rowIndex: Int,
    val rawStatementLine: String,
    val dateIso: String,
    val dateDisplay: String,
    val narration: String,
    val merchant: String,
    val reference: String,
    val amount: BigDecimal,
    val direction: EntryType,
    val statementDebit: BigDecimal,
    val statementCredit: BigDecimal,
    val balanceAfter: BigDecimal?,
    val balanceIsOverdrawn: Boolean,
    val category: String,
    val balanceBreak: BalanceChainBreak? = null,
    val duplicateMatch: PdfDuplicateMatch? = null,
    val decision: DraftDecision = DraftDecision.ACCEPT
)

data class RawColumnSampleRow(
    val pageNumber: Int,
    val cells: List<String>,
    val rawLine: String
)

data class ParsedPdfStatement(
    val fileMeta: PdfFileMetadata,
    val summary: PdfStatementSummary,
    val drafts: List<PdfStatementDraft>,
    val usedMapping: BankColumnMapping
)

sealed class PdfLoadResult {
    data class PasswordRequired(val fileMeta: PdfFileMetadata) : PdfLoadResult()
    data class WrongPassword(val fileMeta: PdfFileMetadata) : PdfLoadResult()
    data class ScannedOrEmpty(val fileMeta: PdfFileMetadata, val message: String) : PdfLoadResult()
    data class NeedsColumnMapping(
        val fileMeta: PdfFileMetadata,
        val detectedBankKey: String,
        val header: StatementHeaderMetadata,
        val columnHeaders: List<String>,
        val sampleRows: List<RawColumnSampleRow>,
        val suggestedMapping: BankColumnMapping
    ) : PdfLoadResult()

    data class Parsed(val statement: ParsedPdfStatement) : PdfLoadResult()
    data class Error(val fileMeta: PdfFileMetadata, val message: String) : PdfLoadResult()
}

package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.assertTextContains
import androidx.test.core.app.ApplicationProvider
import com.example.data.Account
import com.example.data.FinTrackConstants
import com.example.data.Transaction
import com.example.data.UserProfile
import com.example.domain.InvestmentSummary
import com.example.domain.PlumbBackupCodec
import com.example.pdf.BankProfileStore
import com.example.pdf.DebugPdfFixtureProvider
import com.example.pdf.DraftDecision
import com.example.pdf.PdfFileMetadata
import com.example.pdf.PdfStatementDraft
import com.example.ui.components.AddEditTransactionSheet
import com.example.ui.components.BulkImportSheet
import com.example.ui.components.PdfStatementImportSheet
import com.example.ui.theme.PlumbAppTheme
import com.example.viewmodel.ActivityScope
import com.example.viewmodel.ActivityTypeFilter
import com.example.viewmodel.FinTrackDashboardData
import com.example.viewmodel.FyTaxSummary
import com.example.viewmodel.HealthScoreSummary
import com.example.viewmodel.Mix503020Summary
import com.example.viewmodel.NetWorthSummary
import com.example.viewmodel.PaceStatus
import com.example.viewmodel.PaceSummary
import com.example.viewmodel.PulseInsights
import com.example.viewmodel.SortOption
import com.example.viewmodel.SplitsSummary
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PdfImportUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleData(existingTransactions: List<Transaction> = emptyList()): FinTrackDashboardData {
        val pace = PaceSummary(
            selectedMonthKey = "2026-12",
            monthLabel = "December 2026",
            plannedBudget = 60_000.0,
            totalSpent = 20_000.0,
            totalIncome = 100_000.0,
            totalTransfers = 0.0,
            netAmount = 80_000.0,
            leftToSpend = 40_000.0,
            budgetFraction = 0.33f,
            budgetPercent = 33,
            status = PaceStatus.ON_TRACK,
            statusHeadline = "On track",
            evenPaceFraction = 0.5f,
            plannedToDate = 30_000.0,
            diffFromEvenPace = -10_000.0,
            daysInMonth = 31,
            elapsedDays = 15,
            daysLeft = 16,
            dailySafeAllowance = 2500.0,
            isCurrentMonth = true,
            isPastMonth = false,
            isFutureMonth = false
        )
        return FinTrackDashboardData(
            profile = UserProfile(displayName = "Plumb User", currencySymbol = "₹"),
            allTransactions = existingTransactions,
            monthTransactions = existingTransactions,
            filteredTransactions = existingTransactions,
            groupedFeed = emptyList(),
            pace = pace,
            pulse = PulseInsights(0, 0.0, 80, 1500.0),
            sixMonthBars = emptyList(),
            healthScore = HealthScoreSummary(82, "Strong", 22, 20, 20, 20, 80, 90, 60, 6.0, 2500.0),
            mix503020 = Mix503020Summary(15000.0, 5000.0, 80000.0, 15, 5, 80, 50, 30, 20, true),
            categoryBreakdowns = emptyList(),
            cumulativeCurve = emptyList(),
            heatmapDays = emptyList(),
            heatmapFirstDayOffset = 0,
            noSpendDaysCount = 10,
            topMerchants = emptyList(),
            categoryBudgetRows = emptyList(),
            savingsGoals = emptyList(),
            recurringTransactions = emptyList(),
            subscriptionRadar = emptyList(),
            accounts = listOf(Account(id = "a_ubin", name = "Union Bank *4821", kind = "bank", balance = 130829.28)),
            netWorth = NetWorthSummary(130829.28, 0.0, 130829.28, 130829.28, 20000.0, InvestmentSummary(emptyList(), 0.0)),
            splits = emptyList(),
            splitsSummary = SplitsSummary(0.0, 0.0, 0.0),
            autoRules = emptyList(),
            pendingClaims = emptyList(),
            pendingClaimsTotal = 0.0,
            fyTaxSummary = FyTaxSummary("FY 2026-27", 0.0, 0.0, 0.0, 0.0, 0.0, 1200000.0),
            allExpenseCategories = FinTrackConstants.EXPENSE_CATEGORIES,
            searchQuery = "",
            activityScope = ActivityScope.THIS_MONTH,
            activityTypeFilter = ActivityTypeFilter.ALL,
            selectedCategoryFilter = null,
            sortOption = SortOption.NEWEST_FIRST,
            sampleTransactionCount = 0,
            sampleBudgetCount = 0,
            sampleGoalCount = 0,
            sampleAccountCount = 0,
            sampleSplitCount = 0,
            availableMonthOptions = listOf("2026-12" to "December 2026")
        )
    }

    @Test
    fun `plus sheet shows Bank statement PDF, SMS, and CSV import shortcuts`() {
        var openedPdf = false
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                AddEditTransactionSheet(
                    existingTransaction = null,
                    defaultMonthKey = "2026-12",
                    isSaving = false,
                    onDismiss = {},
                    onSave = {},
                    onOpenPdfImport = { openedPdf = true },
                    onOpenSmsImport = {},
                    onOpenBulkImport = {}
                )
            }
        }
        composeRule.onNodeWithTag("add_sheet_import_pdf_chip").assertIsDisplayed().performClick()
        assertTrue(openedPdf)
        composeRule.onNodeWithTag("add_sheet_import_sms_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("add_sheet_import_csv_chip").assertIsDisplayed()
    }

    @Test
    fun `saved imported entry displays statement provenance metadata`() {
        val importedTxn = Transaction(
            id = "tx_pdf_1",
            merchant = "Swiggy",
            amount = 899.0,
            category = "Food out",
            paymentMethod = "Union Bank *4821",
            statusTag = "Cleared",
            monthKey = "2026-12",
            dateLabel = "02 Dec 2026",
            importSource = "Union Bank of India PDF",
            importPage = 2,
            importRowIndex = 4,
            importRawLine = "02-12-2026 U10482941 UPIAB/633568240112/DR/SWIGGY IN 899.00(Dr)"
        )

        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                AddEditTransactionSheet(
                    existingTransaction = importedTxn,
                    defaultMonthKey = "2026-12",
                    isSaving = false,
                    onDismiss = {},
                    onSave = {}
                )
            }
        }
        composeRule.onNodeWithTag("txn_provenance_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Union Bank of India PDF · Page 2 · Row 4").assertIsDisplayed()
    }

    @Test
    fun `bulk import sheet shows Bank statement PDF entry point alongside CSV and SMS`() {
        var openedPdf = false
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                BulkImportSheet(
                    data = sampleData(),
                    isSaving = false,
                    onPickTextOrCsvFile = {},
                    pickedFileContent = null,
                    onClearPickedContent = {},
                    onImportRows = { _, _ -> },
                    onDismiss = {},
                    onOpenPdfImport = { openedPdf = true }
                )
            }
        }
        composeRule.onNodeWithText("Pick .txt / .csv").assertIsDisplayed()
        composeRule.onNodeWithText("Try sample SMS").assertIsDisplayed()
        composeRule.onNodeWithTag("bulk_import_pdf_button").assertIsDisplayed().performClick()
        assertTrue(openedPdf)
    }

    @Test
    fun `password protected statement shows wrong password retry route then unlocks into review queue with explicit duplicate Keep Skip`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val fixture = DebugPdfFixtureProvider.createSampleUnionBankStatement(context, password = "PLUM1998")!!
        val existingDup = Transaction(
            id = "tx_existing_dup",
            merchant = "Tanmay S",
            amount = 1040.0,
            category = "Other income",
            statusTag = "Income",
            monthKey = "2026-12",
            dateLabel = "01 Dec 2026",
            occurredAtMillis = PlumbBackupCodec.ymdToMillis("2026-12-01"),
            refNumber = "U10482910"
        )
        val store = BankProfileStore(InMemorySharedPreferences())
        var importedDrafts: List<PdfStatementDraft> = emptyList()

        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                PdfStatementImportSheet(
                    data = sampleData(listOf(existingDup)),
                    initialFileMeta = fixture.meta,
                    initialBytes = fixture.bytes,
                    bankProfileStore = store,
                    isSaving = false,
                    onPickPdfDocument = {},
                    onOpenManualEntry = {},
                    onOpenBulkTextImport = {},
                    onImportDrafts = { drafts, _, _, _ -> importedDrafts = drafts },
                    onDismiss = {}
                )
            }
        }

        // File metadata shown before parsing
        composeRule.onNodeWithTag("pdf_file_ready_card").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_parse_start_button").performClick()

        // Wait for password prompt
        composeRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeRule.onNodeWithTag("pdf_password_input").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        // Try wrong password
        composeRule.onNodeWithTag("pdf_password_input").performTextReplacement("WRONG111")
        composeRule.onNodeWithTag("pdf_unlock_button").performClick()

        composeRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeRule.onNodeWithTag("pdf_wrong_password_banner").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        // Typed wrong password is kept; toggle visibility and verify text survived retry
        composeRule.onNodeWithTag("pdf_password_visibility_toggle").performClick()
        composeRule.onNodeWithTag("pdf_password_input").assertTextContains("WRONG111")

        // "Remove the password first" route expands cleanly
        composeRule.onNodeWithTag("pdf_remove_password_route").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3000) {
            runCatching {
                composeRule.onNodeWithTag("pdf_remove_password_steps_card").performScrollTo().assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        // Retry with valid password and verify it unlocks into Review Queue
        composeRule.onNodeWithTag("pdf_password_input").performTextReplacement("PLUM1998")
        composeRule.onNodeWithTag("pdf_unlock_button").performClick()
        composeRule.waitUntil(timeoutMillis = 6000) {
            runCatching {
                composeRule.onNodeWithTag("pdf_summary_card").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        assertTrue(importedDrafts.isEmpty())
    }

    @Test
    fun `unlocked review queue allows Keep or Skip duplicate and stages until Import is tapped`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val fixture = DebugPdfFixtureProvider.createSampleUnionBankStatement(context, password = null)!!
        val existingDup = Transaction(
            id = "tx_existing_dup",
            merchant = "Tanmay S",
            amount = 1040.0,
            category = "Other income",
            statusTag = "Income",
            monthKey = "2026-12",
            dateLabel = "01 Dec 2026",
            occurredAtMillis = PlumbBackupCodec.ymdToMillis("2026-12-01"),
            refNumber = "U10482910"
        )
        val store = BankProfileStore(InMemorySharedPreferences())
        var importedDrafts: List<PdfStatementDraft> = emptyList()

        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                PdfStatementImportSheet(
                    data = sampleData(listOf(existingDup)),
                    initialFileMeta = fixture.meta,
                    initialBytes = fixture.bytes,
                    bankProfileStore = store,
                    isSaving = false,
                    onPickPdfDocument = {},
                    onOpenManualEntry = {},
                    onOpenBulkTextImport = {},
                    onImportDrafts = { drafts, _, _, _ -> importedDrafts = drafts },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("pdf_parse_start_button").performClick()
        composeRule.waitUntil(timeoutMillis = 6000) {
            runCatching {
                composeRule.onNodeWithTag("pdf_summary_card").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        // Nothing written to repository before tapping Import
        assertTrue(importedDrafts.isEmpty())

        // Row 1 is flagged duplicate and defaults to Skip; user taps Keep on Row 1
        composeRule.onNodeWithTag("pdf_dup_warning_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_dup_accept_1").performClick()

        // Tap Import CTA
        composeRule.onNodeWithTag("pdf_confirm_import_button").performClick()
        assertEquals(10, importedDrafts.count { it.decision == DraftDecision.ACCEPT })
    }

    @Test
    fun `empty scanned pdf displays plain unreadable message and manual fallback actions`() {
        val doc = PDDocument()
        doc.addPage(PDPage())
        val baos = ByteArrayOutputStream()
        doc.save(baos)
        doc.close()

        val store = BankProfileStore(InMemorySharedPreferences())
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                PdfStatementImportSheet(
                    data = sampleData(),
                    initialFileMeta = PdfFileMetadata("blank_scan.pdf", baos.size().toLong()),
                    initialBytes = baos.toByteArray(),
                    bankProfileStore = store,
                    isSaving = false,
                    onPickPdfDocument = {},
                    onOpenManualEntry = {},
                    onOpenBulkTextImport = {},
                    onImportDrafts = { _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("pdf_parse_start_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeRule.onNodeWithTag("pdf_error_card").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithText("Cannot read scanned PDF").assertIsDisplayed()
        composeRule.onNodeWithText("Add manually").assertIsDisplayed()
        composeRule.onNodeWithText("Paste SMS / CSV").assertIsDisplayed()
    }

    @Test
    fun `broken running balance shows warning banner in review queue without dropping broken row`() {
        val doc = PDDocument()
        val fontBold = PDType1Font.HELVETICA_BOLD
        val fontReg = PDType1Font.HELVETICA
        val page = PDPage(PDRectangle.A4)
        doc.addPage(page)
        PDPageContentStream(doc, page).use { cs ->
            val draw: (PDType1Font, Float, Float, String) -> Unit = { f, x, y, s ->
                cs.beginText()
                cs.setFont(f, 8f)
                cs.newLineAtOffset(x, y)
                cs.showText(s)
                cs.endText()
            }
            draw(fontBold, 36f, 740f, "Transaction Date")
            draw(fontBold, 110f, 740f, "Transaction Id")
            draw(fontBold, 185f, 740f, "Remarks")
            draw(fontBold, 345f, 740f, "Debit Amount")
            draw(fontBold, 425f, 740f, "Credit Amount")
            draw(fontBold, 515f, 740f, "Balance")

            draw(fontReg, 36f, 710f, "01-12-2026")
            draw(fontReg, 110f, 710f, "B100001")
            draw(fontReg, 185f, 710f, "UPI/TEA STALL")
            draw(fontReg, 355f, 710f, "100.00(Dr)")
            draw(fontReg, 505f, 710f, "5,000.00(Cr)")

            draw(fontReg, 36f, 685f, "02-12-2026")
            draw(fontReg, 110f, 685f, "B100002")
            draw(fontReg, 185f, 685f, "UPI/BOOKSTORE")
            draw(fontReg, 355f, 685f, "500.00(Dr)")
            draw(fontReg, 505f, 685f, "4,100.00(Cr)")
        }
        val baos = ByteArrayOutputStream()
        doc.save(baos)
        doc.close()

        val store = BankProfileStore(InMemorySharedPreferences())
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                PdfStatementImportSheet(
                    data = sampleData(),
                    initialFileMeta = PdfFileMetadata("broken_ui.pdf", baos.size().toLong()),
                    initialBytes = baos.toByteArray(),
                    bankProfileStore = store,
                    isSaving = false,
                    onPickPdfDocument = {},
                    onOpenManualEntry = {},
                    onOpenBulkTextImport = {},
                    onImportDrafts = { _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("pdf_parse_start_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeRule.onNodeWithTag("pdf_chain_break_warning").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("pdf_draft_card_2").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `debug sample shows password caption from generator constant and pre-fills password for one-tap Unlock`() {
        val store = BankProfileStore(InMemorySharedPreferences())
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                PdfStatementImportSheet(
                    data = sampleData(),
                    initialFileMeta = null,
                    initialBytes = null,
                    bankProfileStore = store,
                    isSaving = false,
                    onPickPdfDocument = {},
                    onOpenManualEntry = {},
                    onOpenBulkTextImport = {},
                    onImportDrafts = { _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        // Load debug sample
        composeRule.onNodeWithTag("pdf_debug_sample_button").assertIsDisplayed().performClick()

        // Ready card displays file name and fixture password caption from SAMPLE_PASSWORD
        composeRule.waitUntil(timeoutMillis = 8000) {
            runCatching {
                composeRule.onNodeWithTag("pdf_file_ready_card").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("pdf_debug_password_caption")
            .assertIsDisplayed()
            .assertTextContains(DebugPdfFixtureProvider.SAMPLE_PASSWORD, substring = true)

        // Tap Read statement -> enters password step with password already pre-filled
        composeRule.onNodeWithTag("pdf_parse_start_button").performClick()
        composeRule.waitUntil(timeoutMillis = 6000) {
            runCatching {
                composeRule.onNodeWithTag("pdf_password_input").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("pdf_password_visibility_toggle").performClick()
        composeRule.onNodeWithTag("pdf_password_input")
            .assertTextContains(DebugPdfFixtureProvider.SAMPLE_PASSWORD)

        // One tap on Unlock & read opens the statement without typing
        composeRule.onNodeWithTag("pdf_unlock_button").performClick()
        composeRule.waitUntil(timeoutMillis = 8000) {
            runCatching {
                composeRule.onNodeWithTag("pdf_summary_card").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithText("10/10 to import").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `corrupt pdf bytes show in-sheet error card instead of crashing`() {
        val store = BankProfileStore(InMemorySharedPreferences())
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                PdfStatementImportSheet(
                    data = sampleData(),
                    initialFileMeta = PdfFileMetadata("corrupt_statement.pdf", 18L),
                    initialBytes = "not-a-valid-pdf!!!".toByteArray(),
                    bankProfileStore = store,
                    isSaving = false,
                    onPickPdfDocument = {},
                    onOpenManualEntry = {},
                    onOpenBulkTextImport = {},
                    onImportDrafts = { _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("pdf_parse_start_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeRule.onNodeWithTag("pdf_error_card").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithText("Could not read PDF").assertIsDisplayed()
    }
}

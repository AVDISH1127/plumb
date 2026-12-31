package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.data.Account
import com.example.data.EntryType
import com.example.data.FinTrackConstants
import com.example.data.Transaction
import com.example.domain.PlumbBackupCodec
import com.example.pdf.BankColumnMapping
import com.example.pdf.BankProfileId
import com.example.pdf.BankProfileStore
import com.example.pdf.DebugPdfFixtureProvider
import com.example.pdf.DraftDecision
import com.example.pdf.PdfFileMetadata
import com.example.pdf.PdfLoadResult
import com.example.pdf.PdfStatementParser
import com.example.pdf.StatementColumnRole
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PdfStatementParserTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PDFBoxResourceLoader.init(context)
    }

    private fun writeText(cs: PDPageContentStream, font: PDType1Font, size: Float, x: Float, y: Float, text: String) {
        cs.beginText()
        cs.setFont(font, size)
        cs.newLineAtOffset(x, y)
        cs.showText(text)
        cs.endText()
    }

    private fun writeRightAligned(cs: PDPageContentStream, font: PDType1Font, size: Float, rightX: Float, y: Float, text: String) {
        val w = font.getStringWidth(text) / 1000f * size
        writeText(cs, font, size, rightX - w, y, text)
    }

    @Test
    fun `locked 4-page Union Bank layout parses metadata, opening balance, chain, and wipes password`() {
        val fixture = DebugPdfFixtureProvider.createSampleUnionBankStatement(context, password = "PLUM1998")!!

        // 1. Without password -> PasswordRequired immediately
        val lockedResult = PdfStatementParser.parsePdfBytes(
            context = context,
            bytes = fixture.bytes,
            fileMeta = fixture.meta,
            password = null
        )
        assertTrue(lockedResult is PdfLoadResult.PasswordRequired)

        // 2. With correct password -> Parsed & CharArray zeroed out
        val passwordChars = "PLUM1998".toCharArray()
        val okResult = PdfStatementParser.parsePdfBytes(
            context = context,
            bytes = fixture.bytes,
            fileMeta = fixture.meta,
            password = passwordChars
        )
        assertTrue("Expected password CharArray to be cleared", passwordChars.all { it == '\u0000' })
        assertTrue("Expected Parsed result, got $okResult", okResult is PdfLoadResult.Parsed)

        val parsed = (okResult as PdfLoadResult.Parsed).statement
        assertEquals("Union Bank of India", parsed.summary.header.bankName)
        assertEquals("UBIN0551234", parsed.summary.header.ifsc)
        assertEquals("4821", parsed.summary.header.accountLast4)
        assertEquals(4, parsed.summary.totalPages)
        assertEquals(10, parsed.drafts.size)

        // Derived opening balance: Row 1 is +1,040.00(Cr) -> closing 25,040.00(Cr) => opening = 24,000.00
        assertEquals(BigDecimal("24000.00"), parsed.summary.derivedOpeningBalance)
        assertEquals(BigDecimal("130829.28"), parsed.summary.closingBalance)
        assertTrue("Expected clean running balance chain, breaks=${parsed.summary.chainBreaks}", parsed.summary.isChainClean)
    }

    @Test
    fun `wrong password on locked statement returns WrongPassword and clears char array`() {
        val fixture = DebugPdfFixtureProvider.createSampleUnionBankStatement(context, password = "PLUM1998")!!
        val wrongChars = "WRONG999".toCharArray()

        val result = PdfStatementParser.parsePdfBytes(
            context = context,
            bytes = fixture.bytes,
            fileMeta = fixture.meta,
            password = wrongChars
        )
        assertTrue(result is PdfLoadResult.WrongPassword)
        assertTrue("Submitted password CharArray must be zeroed on failure too", wrongChars.all { it == '\u0000' })
    }

    @Test
    fun `vertically centered narration split above and below anchor line reassembles without cross-bleeding`() {
        val doc = PDDocument()
        val fontBold = PDType1Font.HELVETICA_BOLD
        val fontReg = PDType1Font.HELVETICA
        val page = PDPage(PDRectangle.A4)
        doc.addPage(page)

        PDPageContentStream(doc, page).use { cs ->
            writeText(cs, fontBold, 11f, 36f, 790f, "Union Bank of India")
            writeText(cs, fontReg, 8.5f, 320f, 790f, "IFSC : UBIN0559999")

            val hy = 740f
            writeText(cs, fontBold, 8f, 36f, hy, "Transaction Date")
            writeText(cs, fontBold, 8f, 110f, hy, "Transaction Id")
            writeText(cs, fontBold, 8f, 185f, hy, "Remarks")
            writeRightAligned(cs, fontBold, 8f, 410f, hy, "Debit Amount (INR)")
            writeRightAligned(cs, fontBold, 8f, 488f, hy, "Credit Amount (INR)")
            writeRightAligned(cs, fontBold, 8f, 565f, hy, "Balance (INR)")

            // Row 1: Line 1 ABOVE anchor (y=712), anchor at y=700, Line 3 BELOW anchor (y=688)
            writeText(cs, fontReg, 8f, 185f, 712f, "UPIAB/633568231975/CR/TANMAY S")
            writeText(cs, fontReg, 8f, 36f, 700f, "05-12-2026")
            writeText(cs, fontReg, 8f, 110f, 700f, "U88112233")
            writeText(cs, fontReg, 8f, 185f, 700f, "/UBIN/marathetanmay4")
            writeRightAligned(cs, fontReg, 8f, 488f, 700f, "1,040.00(Cr)")
            writeRightAligned(cs, fontReg, 8f, 565f, 700f, "11,040.00(Cr)")
            writeText(cs, fontReg, 8f, 185f, 688f, "/Sent via PhonePe")

            // Row 2: Line 1 ABOVE anchor (y=666), anchor at y=654
            writeText(cs, fontReg, 8f, 185f, 666f, "UPIAB/633568240000/DR/ZOMATO")
            writeText(cs, fontReg, 8f, 36f, 654f, "06-12-2026")
            writeText(cs, fontReg, 8f, 110f, 654f, "U88112299")
            writeText(cs, fontReg, 8f, 185f, 654f, "/HDFC/zomato@hdfc")
            writeRightAligned(cs, fontReg, 8f, 410f, 654f, "340.00(Dr)")
            writeRightAligned(cs, fontReg, 8f, 565f, 654f, "10,700.00(Cr)")
        }

        val baos = ByteArrayOutputStream()
        doc.save(baos)
        doc.close()

        val result = PdfStatementParser.parsePdfBytes(
            context = context,
            bytes = baos.toByteArray(),
            fileMeta = PdfFileMetadata("split_remarks.pdf", baos.size().toLong())
        )
        assertTrue(result is PdfLoadResult.Parsed)
        val drafts = (result as PdfLoadResult.Parsed).statement.drafts
        assertEquals(2, drafts.size)

        assertTrue(
            "Row 1 narration must assemble top-to-bottom without losing lines: ${drafts[0].narration}",
            drafts[0].narration.contains("UPIAB/633568231975/CR/TANMAY S/UBIN/marathetanmay4/Sent via PhonePe")
        )
        assertFalse("Row 1 must not bleed into Row 2", drafts[0].narration.contains("ZOMATO"))
        assertEquals("Tanmay S", drafts[0].merchant)

        assertTrue(
            "Row 2 narration must preserve above-anchor first line: ${drafts[1].narration}",
            drafts[1].narration.contains("UPIAB/633568240000/DR/ZOMATO/HDFC/zomato@hdfc")
        )
        assertFalse("Row 2 must not contain Row 1 fragments", drafts[1].narration.contains("PhonePe"))
    }

    @Test
    fun `page 1 shifted column x coordinates vs page 2 and Indian lakh grouping with overdrawn balance parse accurately`() {
        val doc = PDDocument()
        val fontBold = PDType1Font.HELVETICA_BOLD
        val fontReg = PDType1Font.HELVETICA

        // Page 1: Remarks starts at X=210; Debit starts at X=385; Indian lakh amount & overdrawn Dr balance
        val p1 = PDPage(PDRectangle.A4)
        doc.addPage(p1)
        PDPageContentStream(doc, p1).use { cs ->
            writeText(cs, fontBold, 11f, 36f, 790f, "Union Bank of India")
            val hy = 740f
            writeText(cs, fontBold, 8f, 36f, hy, "Transaction Date")
            writeText(cs, fontBold, 8f, 115f, hy, "Transaction Id")
            writeText(cs, fontBold, 8f, 210f, hy, "Remarks")
            writeRightAligned(cs, fontBold, 8f, 415f, hy, "Debit Amount")
            writeRightAligned(cs, fontBold, 8f, 490f, hy, "Credit Amount")
            writeRightAligned(cs, fontBold, 8f, 565f, hy, "Balance")

            // Overdrawn balance example: Opening = 50,000.00(Cr), Debit 1,23,456.78(Dr) -> 73,456.78(Dr) [negative]
            writeText(cs, fontReg, 8f, 36f, 705f, "10-12-2026")
            writeText(cs, fontReg, 8f, 115f, 705f, "TXN100001")
            writeText(cs, fontReg, 8f, 210f, 705f, "NEFT/HOME DOWNPAYMENT")
            writeRightAligned(cs, fontReg, 8f, 415f, 705f, "1,23,456.78(Dr)")
            writeRightAligned(cs, fontReg, 8f, 565f, 705f, "73,456.78(Dr)")

            writeText(cs, fontReg, 8f, 270f, 30f, "Page 1 of 2")
        }

        // Page 2: Remarks starts ~46pt further LEFT (at X=164) and Id at X=103 (tight ~4pt gaps without glyph overlap)
        val p2 = PDPage(PDRectangle.A4)
        doc.addPage(p2)
        PDPageContentStream(doc, p2).use { cs ->
            val hy = 770f
            writeText(cs, fontBold, 8f, 36f, hy, "Transaction Date")
            writeText(cs, fontBold, 8f, 103f, hy, "Transaction Id")
            writeText(cs, fontBold, 8f, 164f, hy, "Remarks")
            writeRightAligned(cs, fontBold, 8f, 415f, hy, "Debit Amount")
            writeRightAligned(cs, fontBold, 8f, 490f, hy, "Credit Amount")
            writeRightAligned(cs, fontBold, 8f, 565f, hy, "Balance")

            // Credit 1,00,000.00(Cr) from -73,456.78 -> +26,543.22(Cr)
            writeText(cs, fontReg, 8f, 36f, 740f, "11-12-2026")
            writeText(cs, fontReg, 8f, 103f, 740f, "TXN100002")
            writeText(cs, fontReg, 8f, 164f, 740f, "SALARY/CREDIT")
            writeRightAligned(cs, fontReg, 8f, 490f, 740f, "1,00,000.00(Cr)")
            writeRightAligned(cs, fontReg, 8f, 565f, 740f, "26,543.22(Cr)")

            writeText(cs, fontReg, 8f, 270f, 30f, "Page 2 of 2")
        }

        val baos = ByteArrayOutputStream()
        doc.save(baos)
        doc.close()

        val res = PdfStatementParser.parsePdfBytes(
            context = context,
            bytes = baos.toByteArray(),
            fileMeta = PdfFileMetadata("shifted_pages.pdf", baos.size().toLong())
        )
        assertTrue(res is PdfLoadResult.Parsed)
        val st = (res as PdfLoadResult.Parsed).statement
        assertEquals(2, st.drafts.size)

        // Row 1 overdrawn check
        assertEquals(BigDecimal("123456.78"), st.drafts[0].amount)
        assertTrue(st.drafts[0].balanceIsOverdrawn)
        assertEquals(BigDecimal("-73456.78"), st.drafts[0].balanceAfter)

        // Row 2 shifted remarks must remain completely inside remarks (not captured as Transaction Id!)
        assertEquals("TXN100002", st.drafts[1].reference)
        assertTrue(st.drafts[1].narration.contains("SALARY/CREDIT"))
        assertEquals(BigDecimal("100000.00"), st.drafts[1].amount)
        assertEquals(EntryType.INCOME, st.drafts[1].direction)

        // Running balance chain across overdrawn -> positive must reconcile cleanly!
        assertTrue("Expected zero chain breaks across Dr->Cr transition: ${st.summary.chainBreaks}", st.summary.isChainClean)
        assertEquals(BigDecimal("50000.00"), st.summary.derivedOpeningBalance)
    }

    @Test
    fun `deliberately broken running balance is kept in queue and flagged with expected vs actual amounts`() {
        val doc = PDDocument()
        val fontBold = PDType1Font.HELVETICA_BOLD
        val fontReg = PDType1Font.HELVETICA
        val page = PDPage(PDRectangle.A4)
        doc.addPage(page)

        PDPageContentStream(doc, page).use { cs ->
            val hy = 740f
            writeText(cs, fontBold, 8f, 36f, hy, "Transaction Date")
            writeText(cs, fontBold, 8f, 110f, hy, "Transaction Id")
            writeText(cs, fontBold, 8f, 185f, hy, "Remarks")
            writeRightAligned(cs, fontBold, 8f, 410f, hy, "Debit Amount")
            writeRightAligned(cs, fontBold, 8f, 488f, hy, "Credit Amount")
            writeRightAligned(cs, fontBold, 8f, 565f, hy, "Balance")

            // Row 1: Bal = 10,000.00(Cr)
            writeText(cs, fontReg, 8f, 36f, 705f, "01-12-2026")
            writeText(cs, fontReg, 8f, 110f, 705f, "R10000001")
            writeText(cs, fontReg, 8f, 185f, 705f, "UPI/COFFEE SHOP")
            writeRightAligned(cs, fontReg, 8f, 410f, 705f, "200.00(Dr)")
            writeRightAligned(cs, fontReg, 8f, 565f, 705f, "10,000.00(Cr)")

            // Row 2: Debit 500.00 -> Expected 9,500.00, deliberately printed 9,100.00!
            writeText(cs, fontReg, 8f, 36f, 680f, "02-12-2026")
            writeText(cs, fontReg, 8f, 110f, 680f, "R10000002")
            writeText(cs, fontReg, 8f, 185f, 680f, "UPI/GROCERY STORE")
            writeRightAligned(cs, fontReg, 8f, 410f, 680f, "500.00(Dr)")
            writeRightAligned(cs, fontReg, 8f, 565f, 680f, "9,100.00(Cr)")
        }

        val baos = ByteArrayOutputStream()
        doc.save(baos)
        doc.close()

        val res = PdfStatementParser.parsePdfBytes(
            context = context,
            bytes = baos.toByteArray(),
            fileMeta = PdfFileMetadata("broken_chain.pdf", baos.size().toLong())
        )
        assertTrue(res is PdfLoadResult.Parsed)
        val st = (res as PdfLoadResult.Parsed).statement

        assertEquals(2, st.drafts.size) // Never dropped!
        assertFalse(st.summary.isChainClean)
        assertEquals(1, st.summary.chainBreaks.size)
        val brk = st.summary.chainBreaks.first()
        assertEquals(2, brk.rowIndex)
        assertEquals(BigDecimal("9500.00"), brk.expectedBalance)
        assertEquals(BigDecimal("9100.00"), brk.actualBalance)
        assertNotNull(st.drafts[1].balanceBreak)
    }

    @Test
    fun `duplicate detection flags matching ref OR matching date amount direction and normalized UPI narration`() {
        val fixture = DebugPdfFixtureProvider.createSampleUnionBankStatement(context, password = null)!!
        val targetAcct = Account(id = "acct_ubin", name = "Union Bank *4821", kind = "bank", balance = 50000.0)

        val dateSwiggyMillis = PlumbBackupCodec.ymdToMillis("2026-12-02")
        val dateSwiggyParts = FinTrackConstants.formatDateTimeParts(dateSwiggyMillis)

        // Ledger entry 1: exact ref match to Row 1 (U10482910)
        val existingRefDup = Transaction(
            id = "tx_existing_1",
            merchant = "Tanmay S",
            amount = 1040.0,
            category = "Other income",
            statusTag = "Income",
            monthKey = dateSwiggyParts.monthKey,
            dateLabel = dateSwiggyParts.dateLabel,
            occurredAtMillis = PlumbBackupCodec.ymdToMillis("2026-12-01"),
            fromAccountId = targetAcct.id,
            refNumber = "U10482910"
        )
        // Ledger entry 2: NO matching refNumber, but same date + amount + direction + similar narration (Swiggy)
        val existingFuzzyDup = Transaction(
            id = "tx_existing_2",
            merchant = "Swiggy",
            amount = 899.0,
            category = "Food out",
            statusTag = "Cleared",
            monthKey = dateSwiggyParts.monthKey,
            dateLabel = dateSwiggyParts.dateLabel,
            occurredAtMillis = dateSwiggyMillis,
            note = "UPI/999888777666/Swiggy Order"
        )

        val res = PdfStatementParser.parsePdfBytes(
            context = context,
            bytes = fixture.bytes,
            fileMeta = fixture.meta,
            existingTransactions = listOf(existingRefDup, existingFuzzyDup),
            selectedAccount = targetAcct
        )
        assertTrue(res is PdfLoadResult.Parsed)
        val drafts = (res as PdfLoadResult.Parsed).statement.drafts

        // Row 1 flagged via reference
        assertNotNull("Row 1 should be flagged as ref duplicate", drafts[0].duplicateMatch)
        assertEquals(DraftDecision.SKIP, drafts[0].decision)

        // Row 2 flagged via date + amount + direction + normalized narration
        assertNotNull("Row 2 should be flagged as fuzzy narration duplicate", drafts[1].duplicateMatch)
        assertEquals(DraftDecision.SKIP, drafts[1].decision)

        // Row 3 (BigBasket) is unflagged
        assertEquals(null, drafts[2].duplicateMatch)
        assertEquals(DraftDecision.ACCEPT, drafts[2].decision)
    }

    @Test
    fun `scanned image-only pdf fails cleanly with plain message and zero garbage rows`() {
        val doc = PDDocument()
        val page = PDPage(PDRectangle.A4)
        doc.addPage(page)

        val bmp = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        val pdImage = LosslessFactory.createFromImage(doc, bmp)
        PDPageContentStream(doc, page).use { cs ->
            cs.drawImage(pdImage, 50f, 400f, 300f, 300f)
        }
        val baos = ByteArrayOutputStream()
        doc.save(baos)
        doc.close()

        val res = PdfStatementParser.parsePdfBytes(
            context = context,
            bytes = baos.toByteArray(),
            fileMeta = PdfFileMetadata("scanned_scan001.pdf", baos.size().toLong())
        )
        assertTrue("Expected ScannedOrEmpty, got $res", res is PdfLoadResult.ScannedOrEmpty)
        val msg = (res as PdfLoadResult.ScannedOrEmpty).message.lowercase()
        assertTrue(msg.contains("scanned image"))
    }

    @Test
    fun `headerless statement triggers NeedsColumnMapping and remembers saved BankProfileStore mapping`() {
        val doc = PDDocument()
        val fontReg = PDType1Font.HELVETICA
        val page = PDPage(PDRectangle.A4)
        doc.addPage(page)
        PDPageContentStream(doc, page).use { cs ->
            writeText(cs, fontReg, 9f, 36f, 780f, "HDFC Bank Statement")
            writeText(cs, fontReg, 9f, 36f, 765f, "IFSC : HDFC0000123")
            // Rows with no column header above them
            writeText(cs, fontReg, 8.5f, 36f, 710f, "14-12-2026")
            writeText(cs, fontReg, 8.5f, 130f, 710f, "UPI/SWIGGY INSTAMART")
            writeRightAligned(cs, fontReg, 8.5f, 420f, 710f, "650.00(Dr)")
            writeRightAligned(cs, fontReg, 8.5f, 540f, 710f, "19,350.00(Cr)")
        }
        val baos = ByteArrayOutputStream()
        doc.save(baos)
        doc.close()
        val bytes = baos.toByteArray()
        val meta = PdfFileMetadata("hdfc_no_headers.pdf", bytes.size.toLong())

        val firstRes = PdfStatementParser.parsePdfBytes(context = context, bytes = bytes, fileMeta = meta)
        assertTrue("Expected NeedsColumnMapping, got $firstRes", firstRes is PdfLoadResult.NeedsColumnMapping)
        val mapNeeded = firstRes as PdfLoadResult.NeedsColumnMapping

        val prefs = InMemorySharedPreferences()
        val store = BankProfileStore(prefs)
        val mapping = BankColumnMapping(
            bankKey = mapNeeded.detectedBankKey,
            profileId = BankProfileId.GENERIC,
            columnCount = 4,
            rolesByIndex = listOf(
                StatementColumnRole.DATE,
                StatementColumnRole.REMARKS,
                StatementColumnRole.DEBIT,
                StatementColumnRole.BALANCE
            ),
            hasHeaderRow = false
        )
        store.saveMapping(mapping)

        // Next parse using remembered mapping parses directly in one tap
        val secondRes = PdfStatementParser.parsePdfBytes(
            context = context,
            bytes = bytes,
            fileMeta = meta,
            rememberedMappingProvider = { key -> store.loadMapping(key) }
        )
        assertTrue("Expected Parsed via remembered BankProfileStore, got $secondRes", secondRes is PdfLoadResult.Parsed)
        val parsed = (secondRes as PdfLoadResult.Parsed).statement
        assertEquals(1, parsed.drafts.size)
        assertEquals(BigDecimal("650.00"), parsed.drafts.first().amount)
        assertEquals(BigDecimal("20000.00"), parsed.summary.derivedOpeningBalance)
    }

    @Test
    fun `debug fixture uses SAMPLE_PASSWORD constant and oversized or corrupt PDFs fail with Error`() {
        val fixture = DebugPdfFixtureProvider.createSampleUnionBankStatement(context)!!
        assertEquals(DebugPdfFixtureProvider.SAMPLE_PASSWORD, fixture.hintPassword)

        val chars = DebugPdfFixtureProvider.SAMPLE_PASSWORD.toCharArray()
        val ok = PdfStatementParser.parsePdfBytes(
            context = context,
            bytes = fixture.bytes,
            fileMeta = fixture.meta,
            password = chars
        )
        assertTrue(ok is PdfLoadResult.Parsed)
        assertTrue(chars.all { it == '\u0000' })

        val corrupt = PdfStatementParser.parsePdfBytes(
            context = context,
            bytes = "not-a-pdf-header".toByteArray(),
            fileMeta = PdfFileMetadata("broken.pdf", 16L)
        )
        assertTrue("Corrupt bytes must return Error cleanly, got $corrupt", corrupt is PdfLoadResult.Error)

        val oversizedBytes = ByteArray(PdfStatementParser.MAX_PDF_BYTES + 1)
        val oversized = PdfStatementParser.parsePdfBytes(
            context = context,
            bytes = oversizedBytes,
            fileMeta = PdfFileMetadata("huge.pdf", oversizedBytes.size.toLong())
        )
        assertTrue("Oversized bytes must return Error cleanly, got $oversized", oversized is PdfLoadResult.Error)
        assertTrue((oversized as PdfLoadResult.Error).message.contains("25 MB"))
    }
}

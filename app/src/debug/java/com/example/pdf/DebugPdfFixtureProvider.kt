package com.example.pdf

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.components.PlumbSecondaryButton
import com.example.ui.theme.PlumbTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Debug-build-only synthetic Union Bank of India statement generator and UI helpers.
 * All fixture password constants, sample loader button, caption, and password pre-fill live
 * strictly inside `src/debug` so release builds never contain or display them.
 */
object DebugPdfFixtureProvider {

    const val SAMPLE_PASSWORD: String = "PLUM1998"

    data class DebugStatementFixture(
        val meta: PdfFileMetadata,
        val bytes: ByteArray,
        val hintPassword: String
    )

    private data class SyntheticRow(
        val date: String,
        val txnId: String,
        val remarkLines: List<String>,
        val debit: String,
        val credit: String,
        val balance: String
    )

    @Composable
    fun SampleLoaderButton(
        enabled: Boolean,
        coroutineScope: CoroutineScope,
        onStartLoading: () -> Unit,
        onLoaded: (DebugStatementFixture) -> Unit,
        onError: (String) -> Unit,
        modifier: Modifier = Modifier
    ) {
        val context = LocalContext.current
        PlumbSecondaryButton(
            text = "Load sample Union Bank PDF (Debug)",
            compact = true,
            enabled = enabled,
            onClick = {
                onStartLoading()
                coroutineScope.launch {
                    try {
                        val fixture = withContext(Dispatchers.Default) {
                            createSampleUnionBankStatement(context)
                        }
                        if (fixture == null || fixture.bytes.isEmpty()) {
                            onError("Sample PDF could not be prepared.")
                        } else {
                            onLoaded(fixture)
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        onError(
                            "Could not prepare the sample PDF (${t.localizedMessage ?: t.javaClass.simpleName})."
                        )
                    }
                }
            },
            modifier = modifier
                .fillMaxWidth()
                .testTag("pdf_debug_sample_button")
        )
    }

    @Composable
    fun SamplePasswordCaption(
        visible: Boolean,
        modifier: Modifier = Modifier
    ) {
        if (!visible) return
        val c = PlumbTheme.colors
        Text(
            text = "Sample password: $SAMPLE_PASSWORD",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = c.brand,
            modifier = modifier.testTag("pdf_debug_password_caption")
        )
    }

    fun copySamplePasswordCharsIfEnabled(isSampleLoaded: Boolean): CharArray {
        return if (isSampleLoaded) SAMPLE_PASSWORD.toCharArray() else CharArray(0)
    }

    fun createSampleUnionBankStatement(
        context: Context? = null,
        password: String? = SAMPLE_PASSWORD
    ): DebugStatementFixture? {
        if (context != null) {
            PDFBoxResourceLoader.init(context.applicationContext ?: context)
        }
        val rows = listOf(
            SyntheticRow(
                "01-12-2026", "U10482910",
                listOf("UPIAB/633568231975/CR/TANMAY S", "/UBIN/marathetanmay4"),
                "", "1,040.00(Cr)", "25,040.00(Cr)"
            ),
            SyntheticRow(
                "02-12-2026", "U10482941",
                listOf("UPIAB/633568240112/DR/SWIGGY IN", "/HDFC/swiggy@hdfcbank"),
                "899.00(Dr)", "", "24,141.00(Cr)"
            ),
            SyntheticRow(
                "03-12-2026", "U10482998",
                listOf("UPIAB/633568249900/DR/BIGBASKET", "/ICIC/bigbasket@icici", "/Weekly groceries"),
                "900.00(Dr)", "", "23,241.00(Cr)"
            ),
            SyntheticRow(
                "04-12-2026", "U10483044",
                listOf("NEFT/SAL/ACME INDIA PVT LTD", "/Payroll Dec 2026"),
                "", "1,23,456.78(Cr)", "1,46,697.78(Cr)"
            ),
            SyntheticRow(
                "06-12-2026", "U10483110",
                listOf("UPIAB/633568301122/DR/UBER INDIA", "/AXIS/uber@axisbank"),
                "420.50(Dr)", "", "1,46,277.28(Cr)"
            ),
            SyntheticRow(
                "07-12-2026", "U10483199",
                listOf("UPIAB/633568310045/DR/CRED CLUB", "/Credit card bill"),
                "12,500.00(Dr)", "", "1,33,777.28(Cr)"
            ),
            SyntheticRow(
                "09-12-2026", "U10483250",
                listOf("UPIAB/633568329981/DR/AIRTEL POST", "/SBIN/airtel@sbi"),
                "799.00(Dr)", "", "1,32,978.28(Cr)"
            ),
            SyntheticRow(
                "11-12-2026", "U10483302",
                listOf("UPIAB/633568350011/DR/APOLLO PHARM", "/HDFC/apolloph@hdfc"),
                "1,150.00(Dr)", "", "1,31,828.28(Cr)"
            ),
            SyntheticRow(
                "12-12-2026", "U10483344",
                listOf("UPIAB/633568361100/DR/AMAZON PAY", "/ICIC/amazon@icici"),
                "3,499.00(Dr)", "", "1,28,329.28(Cr)"
            ),
            SyntheticRow(
                "14-12-2026", "U10483410",
                listOf("UPIAB/633568399012/CR/ROHAN K", "/UBIN/rohan@ubin"),
                "", "2,500.00(Cr)", "1,30,829.28(Cr)"
            )
        )

        val chunks = rows.chunked(3) // 4 pages matching the 4-page layout
        val doc = PDDocument()
        try {
            val fontBold = PDType1Font.HELVETICA_BOLD
            val fontReg = PDType1Font.HELVETICA
            val totalPages = chunks.size

            chunks.forEachIndexed { pageIdx, pageRows ->
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { cs ->
                    val pageH = PDRectangle.A4.height
                    var topY = pageH - 42f

                    if (pageIdx == 0) {
                        // Union Bank of India Header Block
                        writeText(cs, fontBold, 12f, 36f, topY, "Union Bank of India")
                        writeText(cs, fontReg, 8.5f, 320f, topY, "Customer/CIF ID : 884120934")
                        topY -= 14f
                        writeText(cs, fontReg, 8.5f, 36f, topY, "PLUMB DEMO USER")
                        writeText(cs, fontReg, 8.5f, 320f, topY, "Account Type : Savings Account")
                        topY -= 12f
                        writeText(cs, fontReg, 8.5f, 36f, topY, "12 MG Road, Pune 411001")
                        writeText(cs, fontReg, 8.5f, 320f, topY, "Account Name : PLUMB DEMO USER")
                        topY -= 12f
                        writeText(cs, fontReg, 8.5f, 36f, topY, "Mobile : XXXXXX4321   Email : pl***@example.com")
                        writeText(cs, fontReg, 8.5f, 320f, topY, "Account Number : XXXXXXXX4821")
                        topY -= 12f
                        writeText(cs, fontReg, 8.5f, 320f, topY, "Currency : INR   IFSC : UBIN0551234")
                        topY -= 12f
                        writeText(cs, fontReg, 8.5f, 320f, topY, "Branch Address : Deccan Gymkhana, Pune")
                        topY -= 18f
                        writeText(cs, fontBold, 8.5f, 36f, topY, "Statement Date : 15-12-2026")
                        writeText(cs, fontBold, 8.5f, 240f, topY, "Statement Period : 01-12-2026 to 15-12-2026")
                        topY -= 24f
                    } else {
                        writeText(cs, fontBold, 10f, 36f, topY, "Union Bank of India - Account Statement")
                        topY -= 20f
                    }

                    // Page 1 vs Page 2-4 intentionally shift Transaction Id & Remarks X left to replicate multi-page layout shift
                    val xDate = 36f
                    val xId = if (pageIdx == 0) 112f else 102f
                    val xRemarks = if (pageIdx == 0) 188f else 162f
                    val xDebitRight = 408f
                    val xCreditRight = 486f
                    val xBalRight = 566f

                    writeText(cs, fontBold, 8f, xDate, topY, "Transaction Date")
                    writeText(cs, fontBold, 8f, xId, topY, "Transaction Id")
                    writeText(cs, fontBold, 8f, xRemarks, topY, "Remarks")
                    writeRightAligned(cs, fontBold, 8f, xDebitRight, topY, "Debit Amount (INR)")
                    writeRightAligned(cs, fontBold, 8f, xCreditRight, topY, "Credit Amount (INR)")
                    writeRightAligned(cs, fontBold, 8f, xBalRight, topY, "Balance (INR)")
                    topY -= 20f

                    // Render rows with vertically centered remarks (first remark line ABOVE date/amount anchor)
                    for (r in pageRows) {
                        val remCount = r.remarkLines.size
                        val rowBaseY = topY - 12f
                        r.remarkLines.forEachIndexed { rIdx, remText ->
                            val yLine = when {
                                remCount == 1 -> rowBaseY
                                rIdx == 0 -> rowBaseY + 11f
                                rIdx == 1 -> rowBaseY
                                else -> rowBaseY - 11f * (rIdx - 1)
                            }
                            writeText(cs, fontReg, 8f, xRemarks, yLine, remText)
                        }
                        writeText(cs, fontReg, 8f, xDate, rowBaseY, r.date)
                        writeText(cs, fontReg, 8f, xId, rowBaseY, r.txnId)
                        if (r.debit.isNotBlank()) writeRightAligned(cs, fontReg, 8f, xDebitRight, rowBaseY, r.debit)
                        if (r.credit.isNotBlank()) writeRightAligned(cs, fontReg, 8f, xCreditRight, rowBaseY, r.credit)
                        writeRightAligned(cs, fontReg, 8f, xBalRight, rowBaseY, r.balance)

                        topY -= (18f + (remCount * 11f))
                    }

                    // Centred footer
                    val footer = "Page ${pageIdx + 1} of $totalPages"
                    val fWidth = fontReg.getStringWidth(footer) / 1000f * 8f
                    writeText(cs, fontReg, 8f, (PDRectangle.A4.width - fWidth) * 0.5f, 30f, footer)
                }
            }

            if (!password.isNullOrEmpty()) {
                val ap = AccessPermission()
                val spp = StandardProtectionPolicy(password, password, ap).apply {
                    encryptionKeyLength = 128
                }
                doc.protect(spp)
            }

            val baos = ByteArrayOutputStream(16 * 1024)
            doc.save(baos)
            val bytes = baos.toByteArray()
            return DebugStatementFixture(
                meta = PdfFileMetadata("UnionBank_Dec2026_Sample.pdf", bytes.size.toLong()),
                bytes = bytes,
                hintPassword = password.orEmpty()
            )
        } finally {
            runCatching { doc.close() }
        }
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
}

package com.example

import com.example.data.AutoRule
import com.example.data.EntryType
import com.example.data.FeatureKey
import com.example.data.FeatureToggles
import com.example.data.ModuleAccessResult
import com.example.data.Transaction
import com.example.data.resolveModuleAccess
import com.example.data.withToggle
import com.example.sms.SmsCaptureParser
import com.example.sms.SmsDirection
import com.example.sms.SmsInstrument
import com.example.sms.SmsReviewQueueStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SmsCaptureParserTest {

    private val fixedNowMillis: Long = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 15, 14, 30, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private data class BankSmsCase(
        val label: String,
        val rawSms: String,
        val senderHeader: String? = null,
        val expectedAmount: Double,
        val expectedDirection: SmsDirection,
        val expectedBank: String,
        val expectedInstrument: SmsInstrument,
        val expectedLast4: String? = null,
        val expectedRef: String? = null,
        val expectedBalance: Double? = null,
        val expectedMerchantContains: String,
        val expectedCategory: String? = null
    )

    @Test
    fun `parses 30 real-world Indian bank, card, UPI, wallet, and BNPL SMS formats accurately`() {
        val cases = listOf(
            // 1. HDFC Bank UPI
            BankSmsCase(
                label = "HDFC Bank UPI",
                rawSms = "Sent Rs.480.00 from HDFC Bank A/c XX4321 to VPA swiggy@okhdfcbank on 15-12-26. UPI Ref 432156789012. Avl Bal Rs.24,520.50",
                expectedAmount = 480.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "HDFC Bank",
                expectedInstrument = SmsInstrument.UPI,
                expectedLast4 = "4321",
                expectedRef = "432156789012",
                expectedBalance = 24520.50,
                expectedMerchantContains = "swiggy",
                expectedCategory = "Food out"
            ),
            // 2. ICICI Bank UPI (with "; MERCHANT credited" pattern)
            BankSmsCase(
                label = "ICICI Bank UPI",
                rawSms = "ICICI Bank Acct XX8901 debited for Rs 1,234.56 on 14-Dec-26; ZOMATO MEDIA credited. UPI:435012345678. Avl Bal INR 52,100.00.",
                expectedAmount = 1234.56,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "ICICI Bank",
                expectedInstrument = SmsInstrument.UPI,
                expectedLast4 = "8901",
                expectedRef = "435012345678",
                expectedBalance = 52100.0,
                expectedMerchantContains = "ZOMATO",
                expectedCategory = "Food out"
            ),
            // 3. SBI UPI trf to
            BankSmsCase(
                label = "SBI UPI",
                rawSms = "Dear UPI user A/C X5678 debited by 649.00 INR on date 13Dec26 trf to BIGBASKET Refno 434900112233. If not u call SBI.",
                expectedAmount = 649.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "SBI",
                expectedInstrument = SmsInstrument.UPI,
                expectedLast4 = "5678",
                expectedRef = "434900112233",
                expectedMerchantContains = "BIGBASKET",
                expectedCategory = "Groceries"
            ),
            // 4. Axis Bank Info: UPI/P2M
            BankSmsCase(
                label = "Axis Bank UPI Info",
                rawSms = "INR 1234 debited from Axis Bank A/c no. XX7712 on 12-12-2026 19:20:11. Info: UPI/P2M/434899887766/BLINKIT. Avl Bal INR 1,18,450.25",
                expectedAmount = 1234.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "Axis Bank",
                expectedInstrument = SmsInstrument.UPI,
                expectedLast4 = "7712",
                expectedRef = "434899887766",
                expectedBalance = 118450.25,
                expectedMerchantContains = "BLINKIT",
                expectedCategory = "Groceries"
            ),
            // 5. Kotak Mahindra Bank UPI with lakh balance
            BankSmsCase(
                label = "Kotak UPI",
                rawSms = "Sent Rs.2,499.00 from Kotak Bank AC X3344 to uberindia@okaxis on 11-12-26. UPI Ref 434711223344. Avl Bal Rs.1,25,000.00",
                expectedAmount = 2499.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "Kotak Mahindra",
                expectedInstrument = SmsInstrument.UPI,
                expectedLast4 = "3344",
                expectedRef = "434711223344",
                expectedBalance = 125000.0,
                expectedMerchantContains = "uberindia",
                expectedCategory = "Transport"
            ),
            // 6. IDFC FIRST Bank Credit Card
            BankSmsCase(
                label = "IDFC FIRST Card",
                rawSms = "Thank you for spending INR 3,850.00 on your IDFC FIRST Bank Credit Card ending 9087 at AMAZON INDIA on 10-Dec-2026. Avl Limit: INR 1,46,150.00.",
                expectedAmount = 3850.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "IDFC FIRST Bank",
                expectedInstrument = SmsInstrument.CARD,
                expectedLast4 = "9087",
                expectedBalance = 146150.0,
                expectedMerchantContains = "AMAZON",
                expectedCategory = "Shopping"
            ),
            // 7. AU Small Finance Bank Card
            BankSmsCase(
                label = "AU Small Finance Card",
                rawSms = "Rs.920.00 spent on AU Small Finance Bank Credit Card XX6543 at APOLLO PHARMACY on 10-12-2026. Avl Limit Rs.84,080.00.",
                expectedAmount = 920.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "AU Small Finance",
                expectedInstrument = SmsInstrument.CARD,
                expectedLast4 = "6543",
                expectedBalance = 84080.0,
                expectedMerchantContains = "APOLLO",
                expectedCategory = "Health"
            ),
            // 8. Federal Bank Debit
            BankSmsCase(
                label = "Federal Bank UPI",
                rawSms = "Rs 315.50 debited via UPI from Federal Bank A/c **2211 to VPA starbucks@okicici (Starbucks Coffee) on 09-Dec-26. Ref No 434512345678.",
                expectedAmount = 315.50,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "Federal Bank",
                expectedInstrument = SmsInstrument.UPI,
                expectedLast4 = "2211",
                expectedRef = "434512345678",
                expectedMerchantContains = "Starbucks",
                expectedCategory = "Food out"
            ),
            // 9. Yes Bank Credit Card
            BankSmsCase(
                label = "Yes Bank Card",
                rawSms = "INR 1,599.00 spent on YES BANK Credit Card ending 4455 at BOOKMYSHOW on 08-12-2026 20:15. Avl Limit INR 98,401.00.",
                expectedAmount = 1599.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "Yes Bank",
                expectedInstrument = SmsInstrument.CARD,
                expectedLast4 = "4455",
                expectedBalance = 98401.0,
                expectedMerchantContains = "BOOKMYSHOW",
                expectedCategory = "Fun"
            ),
            // 10. RBL Bank Credit Card
            BankSmsCase(
                label = "RBL Bank Card",
                rawSms = "Your RBL Bank Credit Card **7890 was charged Rs.4,200.00 at MYNTRA on 08-Dec-26. Avl Lmt Rs.70,800.00.",
                expectedAmount = 4200.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "RBL Bank",
                expectedInstrument = SmsInstrument.CARD,
                expectedLast4 = "7890",
                expectedBalance = 70800.0,
                expectedMerchantContains = "MYNTRA",
                expectedCategory = "Shopping"
            ),
            // 11. IndusInd Bank AutoPay
            BankSmsCase(
                label = "IndusInd AutoPay",
                rawSms = "IndusInd Bank: Rs.649.00 auto-debited from A/c XX1122 towards NETFLIX INDIA on 07-12-2026 via UPI Mandate. Ref: 434300998877. Avl Bal Rs.31,200.00.",
                expectedAmount = 649.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "IndusInd Bank",
                expectedInstrument = SmsInstrument.AUTOPAY,
                expectedLast4 = "1122",
                expectedRef = "434300998877",
                expectedBalance = 31200.0,
                expectedMerchantContains = "NETFLIX",
                expectedCategory = "Fun"
            ),
            // 12. Bank of Baroda ATM withdrawal
            BankSmsCase(
                label = "Bank of Baroda ATM",
                rawSms = "Rs.5,000.00 withdrawn at ATM from Bank of Baroda A/c XX3090 on 06-12-2026. Ref 434299001122. Avl Bal Rs.45,000.00.",
                expectedAmount = 5000.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "Bank of Baroda",
                expectedInstrument = SmsInstrument.ATM,
                expectedLast4 = "3090",
                expectedRef = "434299001122",
                expectedBalance = 45000.0,
                expectedMerchantContains = "ATM",
                expectedCategory = "Transfer"
            ),
            // 13. Canara Bank NEFT Credit (Salary with lakh separator)
            BankSmsCase(
                label = "Canara Bank Salary",
                rawSms = "Your Canara Bank A/c XX9988 is credited with INR 1,45,000.00 on 01-Dec-2026 towards SALARY from ACME TECH SOLUTIONS. UTR: CNRB26335001122. Avl Bal INR 2,15,400.00.",
                expectedAmount = 145000.0,
                expectedDirection = SmsDirection.CREDIT,
                expectedBank = "Canara Bank",
                expectedInstrument = SmsInstrument.SALARY,
                expectedLast4 = "9988",
                expectedRef = "CNRB26335001122",
                expectedBalance = 215400.0,
                expectedMerchantContains = "SALARY",
                expectedCategory = "Salary"
            ),
            // 14. Union Bank IMPS Debit
            BankSmsCase(
                label = "Union Bank IMPS",
                rawSms = "Union Bank of India: A/c XX6677 debited by Rs.22,000.00 on 05-12-26 via IMPS to NOBROKER RENT. Ref: 434155667788. Avl Bal Rs.63,000.00.",
                expectedAmount = 22000.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "Union Bank",
                expectedInstrument = SmsInstrument.NETBANKING,
                expectedLast4 = "6677",
                expectedRef = "434155667788",
                expectedBalance = 63000.0,
                expectedMerchantContains = "NOBROKER",
                expectedCategory = "Housing"
            ),
            // 15. IDBI Bank Debit
            BankSmsCase(
                label = "IDBI Bank Bills",
                rawSms = "IDBI Bank: Rs 1,890.00 debited from A/c XX5511 towards TATA POWER ELECTRICITY on 05-12-2026. Ref No 434100223344. Avl Bal Rs 18,400.00.",
                expectedAmount = 1890.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "IDBI Bank",
                expectedInstrument = SmsInstrument.BANK,
                expectedLast4 = "5511",
                expectedRef = "434100223344",
                expectedBalance = 18400.0,
                expectedMerchantContains = "TATA POWER",
                expectedCategory = "Bills"
            ),
            // 16. Punjab National Bank UPI
            BankSmsCase(
                label = "PNB UPI",
                rawSms = "A/c XX4411 debited by Rs.799.00 on 04-12-2026 towards AIRTEL BROADBAND via UPI. Ref: 434011223344. Avl Bal Rs.19,200.00 - PNB.",
                expectedAmount = 799.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "Punjab National Bank",
                expectedInstrument = SmsInstrument.UPI,
                expectedLast4 = "4411",
                expectedRef = "434011223344",
                expectedBalance = 19200.0,
                expectedMerchantContains = "AIRTEL",
                expectedCategory = "Bills"
            ),
            // 17. Bandhan Bank UPI
            BankSmsCase(
                label = "Bandhan Bank UPI",
                rawSms = "Bandhan Bank: INR 425.00 debited from A/c XX8833 on 04-Dec-26 to VPA dmartsales@okicici. UPI Ref 434099887766. Avl Bal INR 14,500.00.",
                expectedAmount = 425.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "Bandhan Bank",
                expectedInstrument = SmsInstrument.UPI,
                expectedLast4 = "8833",
                expectedRef = "434099887766",
                expectedBalance = 14500.0,
                expectedMerchantContains = "dmartsales",
                expectedCategory = "Groceries"
            ),
            // 18. DBS Bank / Digibank Debit Card
            BankSmsCase(
                label = "DBS Digibank Card",
                rawSms = "DBS Bank: You spent ₹2,150.00 on your Debit Card ending 3322 at INDIAN OIL PETROL on 03-12-2026. Avl Bal ₹42,300.00.",
                expectedAmount = 2150.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "DBS Bank",
                expectedInstrument = SmsInstrument.CARD,
                expectedLast4 = "3322",
                expectedBalance = 42300.0,
                expectedMerchantContains = "INDIAN OIL",
                expectedCategory = "Transport"
            ),
            // 19. Standard Chartered Credit Card
            BankSmsCase(
                label = "Standard Chartered Card",
                rawSms = "Thank you for using Standard Chartered Credit Card XX1209 for INR 6,499.00 at CROMA ELECTRONICS on 03-Dec-26. Avl Limit INR 1,93,501.00.",
                expectedAmount = 6499.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "Standard Chartered",
                expectedInstrument = SmsInstrument.CARD,
                expectedLast4 = "1209",
                expectedBalance = 193501.0,
                expectedMerchantContains = "CROMA",
                expectedCategory = "Shopping"
            ),
            // 20. American Express
            BankSmsCase(
                label = "Amex Card",
                rawSms = "You've spent INR 8,950.00 on your Amex Card ending 1004 at INDIGO AIRLINES on 02-Dec-2026. Avl Limit INR 2,40,000.00.",
                expectedAmount = 8950.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "American Express",
                expectedInstrument = SmsInstrument.CARD,
                expectedLast4 = "1004",
                expectedBalance = 240000.0,
                expectedMerchantContains = "INDIGO",
                expectedCategory = "Transport"
            ),
            // 21. OneCard
            BankSmsCase(
                label = "OneCard",
                rawSms = "Alert: Rs.1,199.00 spent on OneCard ending 7744 at UDEMY COURSES on 02-12-2026. Avl Limit Rs.58,801.00.",
                expectedAmount = 1199.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "OneCard",
                expectedInstrument = SmsInstrument.CARD,
                expectedLast4 = "7744",
                expectedBalance = 58801.0,
                expectedMerchantContains = "UDEMY",
                expectedCategory = "Education"
            ),
            // 22. Slice
            BankSmsCase(
                label = "Slice UPI",
                rawSms = "Paid ₹260.00 via Slice UPI to zepto@okhdfcbank on 02-Dec-26. Ref: 433811223344.",
                expectedAmount = 260.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "Slice",
                expectedInstrument = SmsInstrument.UPI,
                expectedRef = "433811223344",
                expectedMerchantContains = "zepto",
                expectedCategory = "Groceries"
            ),
            // 23. CRED Pay
            BankSmsCase(
                label = "CRED Pay",
                rawSms = "Paid ₹1,450.00 via CRED Pay to BLUE TOKAI COFFEE on 01-12-2026. Ref No 433712345678.",
                expectedAmount = 1450.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "CRED",
                expectedInstrument = SmsInstrument.BANK,
                expectedRef = "433712345678",
                expectedMerchantContains = "BLUE TOKAI",
                expectedCategory = "Food out"
            ),
            // 24. Google Pay
            BankSmsCase(
                label = "Google Pay",
                rawSms = "Paid ₹340.00 to THIRD WAVE COFFEE via Google Pay UPI on 15-Dec-26. UPI Ref 435100112233.",
                expectedAmount = 340.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "Google Pay",
                expectedInstrument = SmsInstrument.UPI,
                expectedRef = "435100112233",
                expectedMerchantContains = "THIRD WAVE",
                expectedCategory = "Food out"
            ),
            // 25. PhonePe
            BankSmsCase(
                label = "PhonePe",
                rawSms = "PhonePe: Paid Rs.550.00 to RAPIDO CABS via UPI. Ref: 435122334455 on 15-12-2026.",
                expectedAmount = 550.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "PhonePe",
                expectedInstrument = SmsInstrument.UPI,
                expectedRef = "435122334455",
                expectedMerchantContains = "RAPIDO",
                expectedCategory = "Transport"
            ),
            // 26. Paytm Wallet
            BankSmsCase(
                label = "Paytm Wallet",
                rawSms = "Paid Rs.180.00 at DELHI METRO using Paytm Wallet on 14-12-2026. Txn ID 998877665544. Avl Bal Rs.820.00.",
                expectedAmount = 180.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "Paytm",
                expectedInstrument = SmsInstrument.WALLET,
                expectedRef = "998877665544",
                expectedBalance = 820.0,
                expectedMerchantContains = "DELHI METRO",
                expectedCategory = "Transport"
            ),
            // 27. BHIM UPI Received Credit
            BankSmsCase(
                label = "BHIM Credit",
                rawSms = "BHIM UPI: Received Rs.2,500.00 from rahul.sharma@okicici on 14-Dec-26. Ref: 435099112233.",
                expectedAmount = 2500.0,
                expectedDirection = SmsDirection.CREDIT,
                expectedBank = "BHIM",
                expectedInstrument = SmsInstrument.UPI,
                expectedRef = "435099112233",
                expectedMerchantContains = "rahul.sharma@okicici",
                expectedCategory = "Other income"
            ),
            // 28. Amazon Pay Balance Refund
            BankSmsCase(
                label = "Amazon Pay Refund",
                rawSms = "Amazon Pay: Refund of Rs.899.00 credited to your Amazon Pay Balance on 13-12-2026. Ref: AMZ987654321. Avl Bal Rs.1,499.00.",
                expectedAmount = 899.0,
                expectedDirection = SmsDirection.CREDIT,
                expectedBank = "Amazon Pay",
                expectedInstrument = SmsInstrument.WALLET,
                expectedRef = "AMZ987654321",
                expectedBalance = 1499.0,
                expectedMerchantContains = "Refund",
                expectedCategory = "Other income"
            ),
            // 29. Simpl BNPL
            BankSmsCase(
                label = "Simpl BNPL",
                rawSms = "Simpl: Rs.412.00 paid at ZOMATO via Simpl Pay Later on 13-Dec-26. Ref: SMP12345678.",
                expectedAmount = 412.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "Simpl",
                expectedInstrument = SmsInstrument.BNPL,
                expectedRef = "SMP12345678",
                expectedMerchantContains = "ZOMATO",
                expectedCategory = "Food out"
            ),
            // 30. LazyPay BNPL
            BankSmsCase(
                label = "LazyPay BNPL",
                rawSms = "LazyPay: Rs.740.00 spent at SWIGGY INSTAMART via LazyPay on 12-12-2026. Txn ID LP87654321.",
                expectedAmount = 740.0,
                expectedDirection = SmsDirection.DEBIT,
                expectedBank = "LazyPay",
                expectedInstrument = SmsInstrument.BNPL,
                expectedRef = "LP87654321",
                expectedMerchantContains = "SWIGGY",
                expectedCategory = "Groceries"
            )
        )

        assertTrue("Expected at least 20 real-world sample cases", cases.size >= 20)

        cases.forEach { tc ->
            val draft = SmsCaptureParser.parse(
                rawSms = tc.rawSms,
                senderHeader = tc.senderHeader,
                receivedAtMillis = fixedNowMillis
            )
            assertNotNull("[${tc.label}] should parse to a draft", draft)
            draft!!
            assertEquals("[${tc.label}] amount mismatch", tc.expectedAmount, draft.amount, 0.001)
            assertEquals("[${tc.label}] direction mismatch", tc.expectedDirection, draft.direction)
            assertEquals("[${tc.label}] bank mismatch", tc.expectedBank, draft.bankName)
            assertEquals("[${tc.label}] instrument mismatch", tc.expectedInstrument, draft.instrument)
            if (tc.expectedLast4 != null) {
                assertEquals("[${tc.label}] last4 mismatch", tc.expectedLast4, draft.last4)
            }
            if (tc.expectedRef != null) {
                assertEquals("[${tc.label}] ref mismatch", tc.expectedRef, draft.reference)
            }
            if (tc.expectedBalance != null) {
                assertNotNull("[${tc.label}] balance should be parsed", draft.balance)
                assertEquals("[${tc.label}] balance mismatch", tc.expectedBalance, draft.balance!!, 0.001)
            }
            assertTrue(
                "[${tc.label}] merchant '${draft.merchant}' should contain '${tc.expectedMerchantContains}'",
                draft.merchant.contains(tc.expectedMerchantContains, ignoreCase = true)
            )
            if (tc.expectedCategory != null) {
                assertEquals("[${tc.label}] category mismatch", tc.expectedCategory, draft.suggestedCategory)
            }
            assertTrue("[${tc.label}] confidence must be in (0, 1]", draft.categoryConfidence in 0.1f..1.0f)
            assertTrue("[${tc.label}] calendarDayIso should be YYYY-MM-DD", Regex("""^\d{4}-\d{2}-\d{2}$""").matches(draft.calendarDayIso))
        }
    }

    @Test
    fun `rejects non-transaction SMS alerts including OTP, promos, KYC, bill-due reminders, failed txns, and incomplete text`() {
        val negativeSamples = listOf(
            "OTP" to "Your OTP is 482910 for Rs.2,499.00 transaction on HDFC Bank Card XX1234. Do not share with anyone.",
            "One-time password" to "839201 is your one-time password to pay INR 1,200.00 at Amazon. Valid for 5 min.",
            "Do not share secret" to "Dear customer, Rs.5,000 txn code 992211. Never share this verification code with anyone.",
            "Promo offer" to "Congratulations! You are eligible for a pre-approved instant personal loan of Rs.5,00,000 from HDFC Bank. Apply now!",
            "Cashback promo" to "Hurry! Limited time offer: Get Rs.500 cashback on your ICICI Credit Card. Use code SAVE500.",
            "KYC update" to "Dear Customer, your Re-KYC is pending for SBI A/c XX4321. Update your KYC immediately to avoid restrictions.",
            "Bill-due reminder" to "Reminder: Your HDFC Credit Card XX1234 statement is generated. Total amount due is Rs.18,450.00. Due date 25-Dec-26. Kindly pay before due date.",
            "Upcoming auto-debit" to "Your EMI of Rs.12,500.00 will be auto-debited on 20-Dec-26. Maintain sufficient balance in A/c XX9900.",
            "Failed transaction" to "Your transaction of Rs.950.00 at SWIGGY using Axis Card XX5544 has failed due to insufficient balance.",
            "Amount without direction" to "HDFC Bank: Avl Bal in your A/c XX4321 is Rs.42,100.00 as on 15-Dec-26.",
            "Direction without amount" to "Thank you! Your card ending 1234 was debited at Starbucks today."
        )

        negativeSamples.forEach { (label, sms) ->
            val result = SmsCaptureParser.parse(sms, receivedAtMillis = fixedNowMillis)
            assertNull("Negative case [$label] must return null", result)
        }
    }

    @Test
    fun `category suggestion respects AutoRule and historical ledger merchant priority with confidence`() {
        val autoRules = listOf(
            AutoRule(id = "r1", keyword = "greenleaf", category = "Health")
        )
        val existingLedger = listOf(
            Transaction(
                id = "tx_hist_1",
                merchant = "Sharma Kirana Store",
                amount = 650.0,
                category = "Groceries",
                occurredAtMillis = fixedNowMillis
            )
        )

        val autoRuleDraft = SmsCaptureParser.parse(
            rawSms = "Rs.1,200.00 debited from HDFC Bank A/c XX1234 to GREENLEAF STUDIO on 15-Dec-26. Ref 435100000001.",
            receivedAtMillis = fixedNowMillis,
            autoRules = autoRules,
            existingTransactions = existingLedger
        )
        assertNotNull(autoRuleDraft)
        assertEquals("Health", autoRuleDraft!!.suggestedCategory)
        assertEquals(0.95f, autoRuleDraft.categoryConfidence, 0.001f)

        val historyDraft = SmsCaptureParser.parse(
            rawSms = "Rs.320.00 debited from SBI A/c XX5678 to SHARMA KIRANA STORE on 15-Dec-26. Ref 435100000002.",
            receivedAtMillis = fixedNowMillis,
            autoRules = autoRules,
            existingTransactions = existingLedger
        )
        assertNotNull(historyDraft)
        assertEquals("Groceries", historyDraft!!.suggestedCategory)
        assertEquals(0.90f, historyDraft.categoryConfidence, 0.001f)

        val unknownDraft = SmsCaptureParser.parse(
            rawSms = "Rs.750.00 debited from Axis Bank A/c XX9900 to VIKRAM TRADERS on 15-Dec-26. Ref 435100000003.",
            receivedAtMillis = fixedNowMillis
        )
        assertNotNull(unknownDraft)
        assertEquals("Other", unknownDraft!!.suggestedCategory)
        assertTrue(unknownDraft.categoryConfidence <= 0.5f)
    }

    @Test
    fun `dedupe fingerprint drops repeats, review accept and discard persist cleanly, and raw SMS text is never stored`() {
        val prefs = InMemorySharedPreferences()
        val store = SmsReviewQueueStore(prefs)
        val scope = "guest_main"

        val secretRawSms1 = "Sent Rs.480.00 from HDFC Bank A/c XX4321 to VPA swiggy@okhdfcbank on 15-12-26. UPI Ref 432156789012. SECRET_RAW_MARKER_ALPHA"
        val secretRawSms2 = "INR 1,599.00 spent on YES BANK Credit Card ending 4455 at BOOKMYSHOW on 15-12-2026. SECRET_RAW_MARKER_BETA"

        val d1 = SmsCaptureParser.parse(secretRawSms1, receivedAtMillis = fixedNowMillis)!!
        val d1Duplicate = SmsCaptureParser.parse(
            "HDFC Bank: Rs 480 debited from A/c XX4321 to swiggy@okhdfcbank on 15-Dec-26 Ref 432156789012.",
            receivedAtMillis = fixedNowMillis
        )!!
        val d2 = SmsCaptureParser.parse(secretRawSms2, receivedAtMillis = fixedNowMillis)!!

        // Identical direction + amount + ref + calendar day -> identical fingerprint
        assertEquals(d1.fingerprint, d1Duplicate.fingerprint)
        assertTrue(d1.fingerprint.startsWith("DEBIT|480.00|ref:432156789012|2026-12-15"))
        // Card alert without ref falls back to last4
        assertEquals("DEBIT|1599.00|last4:4455|2026-12-15", d2.fingerprint)

        // Enqueue d1 + duplicate d1Duplicate + d2 -> only 2 added, 1 skipped
        val res1 = store.enqueueDrafts(scope, listOf(d1, d1Duplicate, d2))
        assertEquals(2, res1.added.size)
        assertEquals(1, res1.skippedDuplicates)
        assertEquals(2, store.loadPendingDrafts(scope).size)

        // Verify raw SMS strings NEVER exist in SharedPreferences
        val dumpedPrefs = prefs.all.values.joinToString("\n") { it.toString() }
        assertFalse("Raw SMS marker must never be persisted", dumpedPrefs.contains("SECRET_RAW_MARKER_ALPHA"))
        assertFalse("Raw SMS marker must never be persisted", dumpedPrefs.contains("SECRET_RAW_MARKER_BETA"))
        assertFalse("Raw SMS sentence must never be persisted", dumpedPrefs.contains("Sent Rs.480.00 from HDFC"))

        // Accept d1 -> disappears from queue and won't be re-queued if seen again
        val accepted = store.acceptDraft(scope, d1.id)
        assertNotNull(accepted)
        assertEquals(1, store.loadPendingDrafts(scope).size)
        assertTrue(store.isKnownFingerprint(scope, d1.fingerprint))

        val ledgerTx = accepted!!.toLedgerTransaction(userId = "u1")
        assertEquals(480.0, ledgerTx.amount, 0.001)
        assertEquals("Food out", ledgerTx.category)
        assertEquals("432156789012", ledgerTx.refNumber)
        assertFalse("Ledger note must never contain raw SMS", ledgerTx.note.orEmpty().contains("SECRET_RAW_MARKER"))

        // Re-enqueueing accepted d1 is dropped
        val reAddAccepted = store.enqueueDrafts(scope, listOf(d1Duplicate))
        assertEquals(0, reAddAccepted.added.size)
        assertEquals(1, reAddAccepted.skippedDuplicates)

        // Discard d2 -> disappears from queue and is never re-suggested for same fingerprint
        assertTrue(store.discardDraft(scope, d2.id))
        assertEquals(0, store.loadPendingDrafts(scope).size)
        assertTrue(store.isKnownFingerprint(scope, d2.fingerprint))

        val reAddDiscarded = store.enqueueDrafts(scope, listOf(d2))
        assertEquals(0, reAddDiscarded.added.size)
        assertEquals(1, reAddDiscarded.skippedDuplicates)
        assertEquals(0, store.loadPendingDrafts(scope).size)
    }

    @Test
    fun `acceptAll drains review queue and duplicate warning detects matching ledger entries`() {
        val store = SmsReviewQueueStore(InMemorySharedPreferences())
        val scope = "guest_main"

        val batchText = """
            Sent Rs.250.00 from HDFC Bank A/c XX4321 to VPA zomato@okhdfcbank on 15-12-26. UPI Ref 435111111111.
            Your OTP is 123456. Do not share with anyone.
            Rs.999.00 spent on OneCard ending 7744 at NETFLIX on 15-12-2026.
            Sent Rs.250.00 from HDFC Bank A/c XX4321 to VPA zomato@okhdfcbank on 15-12-26. UPI Ref 435111111111.
        """.trimIndent()

        val drafts = SmsCaptureParser.parseBatch(batchText, receivedAtMillis = fixedNowMillis)
        assertEquals("Batch should parse 2 unique txns and skip OTP + repeat", 2, drafts.size)

        store.enqueueDrafts(scope, drafts)
        assertEquals(2, store.loadPendingDrafts(scope).size)

        val acceptedAll = store.acceptAll(scope)
        assertEquals(2, acceptedAll.size)
        assertEquals(0, store.loadPendingDrafts(scope).size)

        // Duplicate warning against existing ledger entry (by ref and by same-day amount)
        val existingTx = acceptedAll.first().toLedgerTransaction()
        val refDupWarning = SmsCaptureParser.findExistingDuplicateWarning(acceptedAll.first(), listOf(existingTx))
        assertNotNull("Expected duplicate warning by ref", refDupWarning)

        val amountDayTx = acceptedAll.last().toLedgerTransaction().copy(refNumber = null)
        val dayAmountWarning = SmsCaptureParser.findExistingDuplicateWarning(acceptedAll.last(), listOf(amountDayTx))
        assertNotNull("Expected duplicate warning by same day + amount", dayAmountWarning)
    }

    @Test
    fun `SMS capture module is enabled by default and disabling blocks deep link access cleanly`() {
        assertTrue(FeatureToggles.AllEnabled.smsCapture)
        assertEquals(ModuleAccessResult.Allowed, FeatureToggles.AllEnabled.resolveModuleAccess(FeatureKey.SMS_CAPTURE))

        val disabledToggles = FeatureToggles.AllEnabled.withToggle(FeatureKey.SMS_CAPTURE, false)
        assertFalse(disabledToggles.smsCapture)
        val access = disabledToggles.resolveModuleAccess(FeatureKey.SMS_CAPTURE)
        assertTrue(access is ModuleAccessResult.Disabled)
        assertEquals(
            "This module is off. Turn it on in Settings > Features & Modules.",
            (access as ModuleAccessResult.Disabled).message
        )
    }
}

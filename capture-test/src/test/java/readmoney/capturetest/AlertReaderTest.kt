package readmoney.capturetest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sample wording is made up to resemble common alert styles. Replace with real masked samples. */
class AlertReaderTest {
    private fun check(text: String, outcome: Outcome, paise: Long? = null, dir: Direction? = null) {
        val r = AlertReader.read(text)
        assertEquals(text, outcome, r.outcome)
        if (paise != null) assertEquals(text, paise, r.amountPaise)
        if (dir != null) assertEquals(text, dir, r.direction)
    }

    @Test fun `reads payments going out`() {
        check("Sent Rs.40.00 From HDFC Bank A/C *1234 To TEA SHOP On 15/12/26 Ref 634912345678 Not You? Call 18001234567", Outcome.PAYMENT, 4000, Direction.OUT)
        check("ICICI Bank Acct XX123 debited for Rs 1,250.50 on 15-Dec-26; SWIGGY credited. UPI:634912345678.", Outcome.PAYMENT, 125050, Direction.OUT)
        check("Dear UPI user A/C X1234 debited by 40.0 on date 15Dec26 trf to RAVI Refno 634912345678", Outcome.PAYMENT, 4000, Direction.OUT)
        check("INR 2,499 spent using Card XX1234 on 15-Dec-26 at AMAZON. Avl Limit: INR 1,20,000", Outcome.PAYMENT, 249900, Direction.OUT)
        check("You paid ₹320 to Swiggy", Outcome.PAYMENT, 32000, Direction.OUT)
    }

    @Test fun `reads payments coming in`() {
        check("Rs.500.00 credited to a/c XX1234 on 15-12-26 by a/c linked to VPA ravi@ybl (UPI Ref No 634912345678)", Outcome.PAYMENT, 50000, Direction.IN)
        check("Priya paid you ₹280", Outcome.PAYMENT, 28000, Direction.IN)
        check("Refund of Rs 199 received in your account", Outcome.PAYMENT, 19900, Direction.IN)
    }

    @Test fun `does not mistake a balance for the payment`() {
        check("Avl Bal Rs 90,000.00. Rs 150 debited from A/c XX12", Outcome.PAYMENT, 15000)
        check("Available balance in A/c XX12 is Rs 90,000.00", Outcome.NOT_PAYMENT)
        // Money moved but only the balance is readable, so this must show up as a gap in the results.
        check("A/c XX12 debited at TEA SHOP. Avl Bal Rs 90,000.00", Outcome.NO_AMOUNT)
    }

    @Test fun `keeps debit alerts that only mention OTP`() {
        check("Rs 450 debited from A/c XX1234 at SHOP. Never share your OTP or PIN with anyone.", Outcome.PAYMENT, 45000)
        check("Rs 450 debited from A/c XX1234. Never share OTP. If not you, call 18001234", Outcome.PAYMENT, 45000)
    }

    @Test fun `spots one-time codes`() {
        for (t in listOf(
            "123456 is your OTP for login. Do not share it.",
            "OTP is 482913 for txn of Rs.500 at AMAZON",
            "OTP for transaction of Rs. 1,500.00 at AMAZON on card XX12 is 482913",
            "Your one-time password: 4829",
            "Use verification code 998877 to sign in",
        )) check(t, Outcome.CODE)
    }

    @Test fun `rejects things that are not completed payments`() {
        for (t in listOf(
            "Ravi has requested ₹500 from you",
            "Rs 1,999 will be debited on 20-Dec for NETFLIX",
            "Your payment of Rs 300 to SHOP failed",
            "Card bill: total due Rs 8,000, due date 20 Dec",
            "Win up to ₹500 on your next payment",
        )) check(t, Outcome.NOT_PAYMENT)
    }

    @Test fun `reports a cut-off preview as having no amount`() {
        check("View: Account update for your HDFC Bank A/c\nDear Customer, your account has been debit", Outcome.NO_AMOUNT)
    }

    @Test fun `finds the reference number`() {
        assertEquals("634912345678", AlertReader.read("Sent Rs.40 To X Ref 634912345678").reference)
        assertEquals("634912345678", AlertReader.read("Rs 40 credited (UPI Ref No 634912345678)").reference)
        assertNull(AlertReader.read("You paid ₹320 to Swiggy").reference)
    }

    @Test fun `converts money exactly`() {
        assertEquals(125050L, AlertReader.toPaise("1,250.5"))
        assertEquals(1L, AlertReader.toPaise("0.01"))
        assertNull(AlertReader.toPaise("0"))
        assertNull(AlertReader.toPaise("abc"))
        assertEquals("₹1,24,500.50", rupees(12450050))
        assertEquals("₹40", rupees(4000))
    }

    @Test fun `treats network variants of a bank header as one sender`() {
        assertEquals("hdfcbk", Senders.key("VM-HDFCBK-S"))
        assertEquals(Senders.key("AD-HDFCBK"), Senders.key("JD-HDFCBK-S"))
        assertEquals("mum", Senders.key(" Mum "))
    }

    @Test fun `only business names may be kept before approval`() {
        assertTrue(Senders.looksLikeBusiness("VM-HDFCBK-S"))
        assertTrue(Senders.looksLikeBusiness("ICICI Bank"))
        assertFalse(Senders.looksLikeBusiness("Mum"))
        assertFalse(Senders.looksLikeBusiness("+91 98765 43210"))
    }

    @Test fun `masks identifiers but keeps amounts`() {
        assertEquals(
            "Sent Rs.1,250.00 From A/C *XXXX To [id] Ref XXXXXXXXXXXX [link]",
            Masker.mask("Sent Rs.1,250.00 From A/C *1234 To ravi@ybl Ref 634912345678 https://bank.in/x"),
        )
    }

    // Wording modelled on public samples of Kotak, IOB and HDFC alerts. All details are made up.

    @Test fun `reads Kotak alerts`() {
        check("Sent Rs.51.00 from XXXXXX1234 to TEST PERSON on 15/12/2026. UPI ref no. 634912345678. Not you? Tap https://example.com/x to report -Kotak", Outcome.PAYMENT, 5100, Direction.OUT)
        check("Received Rs.250.00 in your Kotak Bank AC X1234 from test@upi on 15-12-26.UPI Ref 634912345678. Not you, https://example.com/x", Outcome.PAYMENT, 25000, Direction.IN)
    }

    @Test fun `reads a UPI payment made with a Kotak RuPay credit card`() {
        val text = "INR 20 spent on Kotak Credit Card x1234 on 15-DEC-2026 at UPI-634912345678-TEST SHOP. Avl limit INR 73733.02 Fraud? https://example.com/x"
        check(text, Outcome.PAYMENT, 2000, Direction.OUT)
        assertEquals("634912345678", AlertReader.read(text).reference)
    }

    @Test fun `treats cashback sent to your account as money in`() {
        check("Cashback of Rs.50.00 has been sent to your Kotak Bank A/c x1234. Credited on 15-12-26. UPI Ref 634912345678", Outcome.PAYMENT, 5000, Direction.IN)
    }

    @Test fun `reads Indian Overseas Bank alerts`() {
        check("Your a/c no. XXXXX12 is credited by Rs.906.00 on 2026-12-15 17, from TEST PERSON-test@upi(UPI Ref no 634912345678).Payer Remark - Lunch -IOB", Outcome.PAYMENT, 90600, Direction.IN)
        check("Your a/c no. XXXXX12 debited for payee TEST SHOP for Rs.40.00 on 2026-12-15 (UPI Ref no 634912345678). If not done by you, call your bank -IOB", Outcome.PAYMENT, 4000, Direction.OUT)
        check("Rs.10000.00 Debited to SB-xxx1234 AcBal:42274.60 [UPI/634912345678] TEST SHOP", Outcome.PAYMENT, 1000000, Direction.OUT)
    }

    @Test fun `reads HDFC debit card and net banking alerts`() {
        check("Spent Rs.572.25 On HDFC Bank Card 1234 At TEST CAFE On 2026-12-15:08:26:20.Not You? To Block+Reissue Call 18001234567", Outcome.PAYMENT, 57225, Direction.OUT)
        check("Payment Successful! Rs. 12345.67 from A/c ****1234 to TEST SHOP via HDFC Bank NetBanking. Not you?Call 18001234567", Outcome.PAYMENT, 1234567, Direction.OUT)
    }

    @Test fun `a failed payment stays failed even when it names a successful one`() {
        check("Payment unsuccessful! Rs. 300 from A/c ****1234 to TEST SHOP", Outcome.NOT_PAYMENT)
    }

    @Test fun `knows every app used for payments`() {
        assertEquals(Channel.UPI, Senders.channel("com.google.android.apps.nbu.paisa.user"))
        assertEquals(Channel.UPI, Senders.channel("net.one97.paytm"))
        assertEquals(Channel.UPI, Senders.channel("com.samsung.android.spay"))
    }

    @Test fun `offers bank apps without approving each alert title`() {
        for (pkg in listOf("com.kotak.bank.mobile", "com.hdfcbank.android.now", "com.iob.iobconnect")) {
            assertEquals("Bank app", Senders.channel(pkg).label)
            assertTrue(pkg in Senders.suggestedApps)
            assertFalse(Senders.needsSenderApproval(pkg))
        }
        assertTrue(Senders.needsSenderApproval("com.samsung.android.messaging"))
        assertTrue(Senders.needsSenderApproval("com.google.android.gm"))
    }

    @Test fun `reads a bank fee as money out`() {
        check("Low Balance Alert! Rs.350.50 +GST charged for low balance in your HDFC Bank A/c X1234. Balance as of NOV-26 Rs.1200.00 Maintain Rs.10000 to avoid charges", Outcome.PAYMENT, 35050, Direction.OUT)
    }

    @Test fun `does not count a fee that has not been taken`() {
        check("Rs 500 will be charged if your balance stays below Rs 10000", Outcome.NOT_PAYMENT)
        check("Low Balance Alert! Balance in A/c X1234 is Rs.1200.00. Maintain Rs.10000 to avoid charges", Outcome.NOT_PAYMENT)
    }
}

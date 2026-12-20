package me.amitportfolio.readmoney.core

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every alert here is made up. The wording follows public samples of each bank's alerts. */
class AlertReaderTest {
    private fun sms(text: String, sender: String = "AD-HDFCBK-S") = AlertReader.read(text, Channel.SMS, sender)
    private fun kotak(text: String) = sms(text, "VM-KOTAKB-S")
    private fun iob(text: String) = sms(text, "VM-IOBCHN-S")
    private fun app(text: String, name: String = "com.google.android.apps.nbu.paisa.user") = AlertReader.read(text, Senders.channel(name), "", name)

    private fun payment(r: Reading, paise: Long, flow: Flow, shop: String? = null, digits: String? = null, reference: String? = null) {
        assertEquals(Outcome.PAYMENT, r.outcome)
        assertEquals(paise, r.amountMinor)
        assertEquals(flow, r.flow)
        assertEquals(shop, r.shop)
        assertEquals(digits, r.digits)
        assertEquals(reference, r.reference)
    }

    private val severalLines = "Sent Rs.1.00\nFrom HDFC Bank A/C *1234\nTo SOME SHOP\nOn 15/12/26\nRef 000000000001\nNot You?\nCall 18000000000/SMS BLOCK UPI to 7300000000"

    @Test fun readsAnAlertWrittenOnSeveralLines() {
        val r = sms(severalLines, "AD-HDFCBK-T")
        payment(r, 100, Flow.OUT, "SOME SHOP", "1234", "000000000001")
        assertEquals(LocalDate.of(2026, 12, 15), r.date)
        assertEquals(PaymentMethod.UPI, r.method)
        assertEquals(Confidence.HIGH, r.confidence)
    }

    @Test fun readsHdfcAlerts() {
        payment(sms("Sent Rs.40.00 From HDFC Bank A/C *1234 To TEA SHOP On 15/12/26 Ref 634912345678 Not You? Call 18001234567"), 4_000, Flow.OUT, "TEA SHOP", "1234", "634912345678")
        val card = sms("Spent Rs.572.25 On HDFC Bank Card 1234 At TEST CAFE On 2026-12-15:08:26:20.Not You? To Block+Reissue Call 18001234567")
        payment(card, 57_225, Flow.OUT, "TEST CAFE", "1234")
        assertEquals(LocalTime.of(8, 26, 20), card.time)
        assertEquals(PaymentMethod.CARD, card.method)
        assertEquals(CardKind.DEBIT, card.card)
        payment(sms("Payment Successful! Rs. 12345.67 from A/c ****1234 to TEST SHOP via HDFC Bank NetBanking. Not you?Call 18001234567"), 1_234_567, Flow.OUT, "TEST SHOP", "1234")
        payment(sms("Credit Alert!\nRs.500.00 credited to HDFC Bank A/c XX1234 on 15-12-26 from VPA test.person@ybl (UPI 634912345678)"), 50_000, Flow.IN, "test.person@ybl", "1234", "634912345678")
    }

    @Test fun readsKotakAlerts() {
        payment(kotak("Sent Rs.51.00 from XXXXXX1234 to TEST PERSON on 15/12/2026. UPI ref no. 634912345678. Not you? Tap https://example.com/x to report -Kotak"), 5_100, Flow.OUT, "TEST PERSON", "1234", "634912345678")
        payment(kotak("Sent Rs.280.00 from Kotak Bank AC X1234 to priya.s@sample on 15-12-26.UPI Ref 634912345678."), 28_000, Flow.OUT, "priya.s@sample", "1234", "634912345678")
        payment(kotak("Received Rs.250.00 in your Kotak Bank AC X1234 from test@upi on 15-12-26.UPI Ref 634912345678. Not you, https://example.com/x"), 25_000, Flow.IN, "test@upi", "1234", "634912345678")
        val upi = kotak("INR 20 spent on Kotak Credit Card x1234 on 15-DEC-2026 at UPI-634912345678-TEST SHOP. Avl limit INR 73733.02 Fraud? https://example.com/x")
        payment(upi, 2_000, Flow.OUT, "TEST SHOP", "1234", "634912345678")
        assertEquals(PaymentMethod.UPI, upi.method)
        assertEquals(CardKind.CREDIT, upi.card)
        val swipe = kotak("Rs.335.00 spent via Kotak Credit Card XX1234 at NTB on 15-Dec-26.")
        payment(swipe, 33_500, Flow.OUT, "NTB", "1234")
        assertEquals(LocalDate.of(2026, 12, 15), swipe.date)
        assertEquals(Confidence.HIGH, swipe.confidence)
        payment(kotak("Cashback of Rs.50.00 has been sent to your Kotak Bank A/c x1234. Credited on 15-12-26. UPI Ref 634912345678"), 5_000, Flow.IN, null, "1234", "634912345678")
    }

    @Test fun readsIndianOverseasBankAlerts() {
        val came = iob("Your a/c no. XXXXX12 is credited by Rs.906.00 on 2026-12-15 17, from TEST PERSON-test@upi(UPI Ref no 634912345678).Payer Remark - Lunch -IOB")
        payment(came, 90_600, Flow.IN, "TEST PERSON", "12", "634912345678")
        assertEquals("test@upi", came.handle)
        payment(iob("Your a/c no. XXXXX12 debited for payee TEST SHOP for Rs.40.00 on 2026-12-15 (UPI Ref no 634912345678). If not done by you, call your bank -IOB"), 4_000, Flow.OUT, "TEST SHOP", "12", "634912345678")
        payment(iob("Rs.10000.00 Debited to SB-xxx1234 AcBal:42274.60 [UPI/634912345678] TEST SHOP"), 1_000_000, Flow.OUT, "TEST SHOP", "1234", "634912345678")
    }

    @Test fun readsPaymentApps() {
        val paid = app("₹220.00 paid to Nandini Tiffins")
        payment(paid, 22_000, Flow.OUT, "Nandini Tiffins")
        assertEquals(PaidWith.GOOGLE_PAY, paid.paidWith)
        assertEquals(PaymentMethod.UPI, paid.method)
        payment(app("You paid ₹320 to Swiggy", "net.one97.paytm"), 32_000, Flow.OUT, "Swiggy")
        payment(app("Priya S. paid you ₹280"), 28_000, Flow.IN, "Priya S.")
        assertEquals("No account or reference, so it needs a look", Confidence.MEDIUM, paid.confidence)
    }

    @Test fun aWordingNobodyHasSeenIsNeverHighConfidence() {
        val r = sms("ICICI Bank Acct XX123 debited for Rs 1,250.50 on 15-Dec-26; SWIGGY credited. UPI:634912345678.", "ICICI Bank")
        payment(r, 125_050, Flow.OUT, "SWIGGY", "123", "634912345678")
        assertEquals(Confidence.MEDIUM, r.confidence)
        assertEquals(Confidence.MEDIUM, sms("Dear UPI user A/C X1234 debited by 40.0 on date 15Dec26 trf to RAVI Refno 634912345678").confidence)
    }

    @Test fun findsTheShopAfterOtherWords() {
        assertEquals("CORNER STORE", kotak("Rs.20.00 debited from Kotak Bank AC X1234 towards CORNER STORE. UPI Ref 634912345678").shop)
    }

    @Test fun refundsCashAndCardBillsAreNotOrdinaryPayments() {
        val refund = sms("Refund of Rs 199 received in your HDFC Bank A/c XX1234 from TEST SHOP on 15-12-26")
        payment(refund, 19_900, Flow.IN, "TEST SHOP", "1234")
        assertTrue(refund.isRefund)
        assertEquals(PaymentMethod.ATM, sms("Rs.2000 withdrawn from HDFC Bank A/c XX1234 at ATM MAIN ROAD on 15-12-26").method)
        assertTrue(kotak("Payment of Rs.4,000.00 received on your Kotak Credit Card XX1234 on 15-Dec-26").isCardBill)
        assertFalse(refund.isCardBill)
    }

    @Test fun foreignMoneyKeepsItsOwnCurrency() {
        val r = kotak("USD 12.50 spent on Kotak Credit Card x1234 on 15-DEC-2026 at TEST STORE. Avl limit INR 73733.02")
        payment(r, 1_250, Flow.OUT, "TEST STORE", "1234")
        assertEquals("USD", r.currency)
        assertEquals("Yen has no smaller unit", 500L, kotak("JPY 500 spent on Kotak Credit Card x1234 on 15-DEC-2026 at TEST STORE.").amountMinor)
        assertEquals("INR", sms(severalLines).currency)
    }

    @Test fun doesNotMistakeABalanceForThePayment() {
        assertEquals(15_000L, sms("Avl Bal Rs 90,000.00. Rs 150 debited from A/c XX12").amountMinor)
        assertEquals(Ignored.BALANCE, sms("Available balance in A/c XX12 is Rs 90,000.00").ignored)
        val missing = sms("A/c XX12 debited at TEA SHOP. Avl Bal Rs 90,000.00")
        assertEquals("Money moved, but the amount is not there", Confidence.LOW, missing.confidence)
        assertEquals(Outcome.PAYMENT, missing.outcome)
        assertNull(missing.amountMinor)
    }

    @Test fun aCutOffEmailNeedsALook() {
        val r = AlertReader.read("View: Account update for your HDFC Bank A/c\nYour account has been debited", Channel.EMAIL, "HDFC Bank InstaAlerts")
        assertEquals(Outcome.PAYMENT, r.outcome)
        assertEquals(Confidence.LOW, r.confidence)
    }

    @Test fun spotsOneTimeCodes() {
        for (t in listOf(
            "123456 is your OTP for login. Do not share it.", "OTP is 482913 for txn of Rs.500 at AMAZON", "OTP for transaction of Rs. 1,500.00 at AMAZON on card XX12 is 482913",
            "Your one-time password: 4829", "Use verification code 998877 to sign in",
        )) assertEquals(t, Outcome.CODE, sms(t).outcome)
        for (t in listOf("Rs 450 debited from A/c XX1234 at SHOP. Never share your OTP or PIN with anyone.", "Rs 450 debited from A/c XX1234. Never share OTP. If not you, call 18001234")) {
            assertEquals(t, Outcome.PAYMENT, sms(t).outcome)
        }
    }

    @Test fun rejectsWhatIsNotACompletedPayment() {
        for ((t, why) in listOf(
            "Ravi has requested ₹500 from you" to Ignored.REQUEST,
            "Rs 1,999 will be debited on 20-Dec for NETFLIX" to Ignored.UPCOMING,
            "Your payment of Rs 300 to SHOP failed" to Ignored.FAILED,
            "Payment unsuccessful! Rs. 300 from A/c ****1234 to TEST SHOP" to Ignored.FAILED,
            "Card bill: total due Rs 8,000, due date 20 Dec" to Ignored.UPCOMING,
            "Win up to ₹500 on your next payment" to Ignored.OFFER,
            "Rs 500 will be charged if your balance stays below Rs 10000" to Ignored.UPCOMING,
            "Low Balance Alert! Balance in A/c X1234 is Rs.1200.00. Maintain Rs.10000 to avoid charges" to Ignored.BALANCE,
            "Your new debit card is on its way" to Ignored.OTHER,
        )) {
            assertEquals(t, Outcome.IGNORED, sms(t).outcome)
            assertEquals(t, why, sms(t).ignored)
        }
    }

    /** Dropping one of these would lose a real payment without a word. */
    @Test fun wordsAfterACompletedPaymentDoNotHideIt() {
        for (t in listOf(
            "Rs.250.00 debited from your Kotak Bank a/c X1234 on 16-12-26 to TEST SHOP. If you did not request this, call 18000000000",
            "INR 250.00 debited from A/c XX1234 towards TEST SHOP on 16-12-26. Not requested by you? SMS BLOCK",
            "Rs.250.00 debited from a/c X1234 to TEST SHOP on 16-12-26. Win rewards on your next spend",
            "Rs.250.00 spent on card XX1234 at TEST SHOP on 16-12-26. Total amount due Rs.900.00",
            "Your a/c X1234 is debited with Rs.250.00 on 16-12-26. Not requested by you? Call 18000000000",
        )) {
            val r = kotak(t)
            assertEquals(t, Outcome.PAYMENT, r.outcome)
            assertEquals(t, Confidence.MEDIUM, r.confidence)
            assertEquals(t, 25_000L, r.amountMinor)
            assertEquals(t, Flow.OUT, r.flow)
        }
    }

    @Test fun wordsAfterMoneyCameInDoNotHideIt() {
        val r = kotak("Your a/c X1234 is credited with Rs.250.00 on 16-12-26. Win rewards with our new card")
        assertEquals(Outcome.PAYMENT, r.outcome)
        assertEquals(Confidence.MEDIUM, r.confidence)
        assertEquals(Flow.IN, r.flow)
    }

    @Test fun requestsAndOffersThatNameAnAccountAreStillRejected() {
        for ((t, why) in listOf(
            "TEST FRIEND has requested Rs.250.00 from you. On approval Rs.250.00 will be debited from a/c X1234" to Ignored.REQUEST,
            "TEST FRIEND has requested Rs.250.00. Once approved it is debited from a/c X1234" to Ignored.REQUEST,
            "Rs.250.00 will be auto-debited from a/c X1234 on 20-12-26 for TEST SHOP" to Ignored.UPCOMING,
            "Rs.250.00 to be debited from a/c X1234, due on 20-12-26" to Ignored.UPCOMING,
            "Offer! Rs.250.00 back for every Rs.1000 spent on card XX1234" to Ignored.OFFER,
        )) {
            assertEquals(t, Outcome.IGNORED, kotak(t).outcome)
            assertEquals(t, why, kotak(t).ignored)
        }
    }

    @Test fun aShopWithATemptingNameIsStillAPayment() {
        payment(sms("Sent Rs.40.00\nFrom HDFC Bank A/C *1234\nTo WIN OFFER MART\nOn 15/12/26\nRef 634912345678"), 4_000, Flow.OUT, "WIN OFFER MART", "1234", "634912345678")
    }

    @Test fun readsABankFeeAsMoneyOut() {
        val r = sms("Low Balance Alert! Rs.350.50 +GST charged for low balance in your HDFC Bank A/c X1234. Balance as of NOV-26 Rs.1200.00 Maintain Rs.10000 to avoid charges")
        assertEquals(35_050L, r.amountMinor)
        assertEquals(Flow.OUT, r.flow)
    }

    @Test fun approvesABankWhateverTheOperatorAndRoute() {
        for (s in listOf("AD-HDFCBK-T", "VM-HDFCBK-S", "JD-HDFCBK", "HDFCBK", "vm-kotakb-s", "VK-KOTAKD-T", "Kotak Mahindra Bank", "AX-IOBCHN-S")) assertTrue(s, Senders.key(s) in Senders.banks)
        for (s in listOf("Mum", "+91 98765 43210", "AD-HDFCBN-T", "HDFC", "X-HDFCBK-T", "AD-HDFCBK-T fake", "")) assertFalse(s, Senders.key(s) in Senders.banks)
        assertNotEquals(Senders.key("AD-HDFCBK-T"), Senders.key("AD-KOTAKB-T"))
    }

    @Test fun onlyNamesThatLookLikeABusinessAreOffered() {
        assertTrue(Senders.looksLikeBusiness("VM-ICICIT-S"))
        assertTrue(Senders.looksLikeBusiness("ICICI Bank"))
        assertFalse(Senders.looksLikeBusiness("Mum"))
        assertFalse(Senders.looksLikeBusiness("+91 98765 43210"))
    }

    @Test fun appsThatCarryPrivateMessagesNeedEachSenderApproved() {
        for (pkg in listOf("com.samsung.android.messaging", "com.google.android.apps.messaging", "com.google.android.gm")) assertTrue(pkg, Senders.channel(pkg).needsSender)
        for (pkg in listOf("com.kotak.bank.mobile", "com.hdfcbank.android.now", "com.iob.iobconnect", "net.one97.paytm", "com.samsung.android.spay")) assertFalse(pkg, Senders.channel(pkg).needsSender)
        assertEquals(Channel.OTHER, Senders.channel("com.whatsapp"))
    }

    @Test fun convertsMoneyExactly() {
        assertEquals(125_050L, AlertReader.minor("1,250.5", 2))
        assertEquals(1L, AlertReader.minor("0.01", 2))
        assertNull(AlertReader.minor("0", 2))
    }
}

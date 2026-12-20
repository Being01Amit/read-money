package me.amitportfolio.readmoney.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import me.amitportfolio.readmoney.core.CalendarRules
import me.amitportfolio.readmoney.core.Channel
import me.amitportfolio.readmoney.core.PaidWith
import me.amitportfolio.readmoney.core.PaymentLine
import me.amitportfolio.readmoney.core.PaymentStatus
import me.amitportfolio.readmoney.core.PaymentType
import me.amitportfolio.readmoney.core.Period
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val MESSAGES = "com.google.android.apps.messaging"
private const val GOOGLE_PAY = "com.google.android.apps.nbu.paisa.user"
private const val GMAIL = "com.google.android.gm"

/** From an alert to a stored payment. All alerts are made up. */
@RunWith(AndroidJUnit4::class)
class CaptureTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "capture-test.db"
    private val zone = ZoneId.systemDefault()
    private var now = at(12, 0)
    private val clock = object : Clock() {
        override fun getZone() = this@CaptureTest.zone
        override fun withZone(zone: ZoneId?) = this
        override fun instant(): Instant = Instant.ofEpochMilli(now)
    }
    private lateinit var repository: Repository
    private val capture get() = repository.capture

    private fun at(hour: Int, minute: Int, day: Int = 15) = LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Before fun open() = runBlocking {
        context.deleteDatabase(name)
        repository = Repository(ReadMoneyDatabase.open(context, ByteArray(32) { 1 }, name), clock)
        repository.prepare()
    }

    @After fun close() {
        repository.close()
        context.deleteDatabase(name)
    }

    private fun hdfc(amount: String = "40.00", shop: String = "TEA SHOP", ref: String = "634912345678", day: String = "15/12/26") = "Sent Rs.$amount\nFrom HDFC Bank A/C *1234\nTo $shop\nOn $day\nRef $ref"

    private fun sms(text: String, time: Long = now, sender: String = "AD-HDFCBK-T", key: String = "n1", ownTime: Boolean = true, hidden: Boolean = false) = runBlocking {
        capture.receive(Incoming(Channel.SMS, MESSAGES, sender, text, key, time.takeIf { ownTime }, time, hidden))
    }

    private fun googlePay(text: String, time: Long = now) = runBlocking { capture.receive(Incoming(Channel.UPI, GOOGLE_PAY, "", text, "g$time", null, time)) }
    private fun inbox(id: Long, text: String, time: Long = now, sender: String = "AD-HDFCBK-T") = Incoming(Channel.SMS, null, sender, text, null, time, time, inboxId = id)

    private fun payments(): List<PaymentLine> = runBlocking { repository.linesBetween(LocalDate.of(2020, 1, 1), LocalDate.of(2030, 1, 1)).first() }
    private fun stored() = runBlocking { repository.snapshot(CalendarRules()) }
    private fun alerts(): List<CapturedAlert> = runBlocking { capture.allAlerts() }
    private fun reviews(): List<Review> = runBlocking { capture.reviews().first() }
    private fun spent() = runBlocking { repository.report(CalendarRules().custom(Period(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15)), LocalDate.of(2026, 12, 15))).first().spent }

    @Test fun aPaymentAlertBecomesAPayment() {
        assertEquals(Received.SAVED, sms(hdfc()))
        val p = payments().single()
        assertEquals(4_000L, p.amountMinor)
        assertEquals("Tea Shop", p.merchantName)
        assertEquals("hdfc-bank", p.accountId)
        assertEquals(UNCATEGORISED, p.categoryId)
        assertEquals(PaymentStatus.CONFIRMED, p.status)
        assertEquals(now, p.occurredAt.toEpochMilli())
        assertEquals("634912345678", stored().payments.single().referenceNumber)
        assertEquals(AlertOutcome.SAVED, alerts().single().outcome)
        assertTrue(reviews().isEmpty())
    }

    @Test fun privateMessagesLeaveNoTrace() {
        assertEquals(Received.NOT_APPROVED, sms("Dinner at 8? I paid Rs 500 already", sender = "Mum"))
        assertEquals(Received.NOT_APPROVED, sms("Rs.500 paid to Findable Shop", sender = "+91 98765 43210"))
        assertEquals(Received.NOT_APPROVED, runBlocking { capture.receive(Incoming(Channel.OTHER, "com.whatsapp", "AD-HDFCBK-T", hdfc(), "w", null, now)) })
        assertTrue(payments().isEmpty())
        assertTrue(alerts().isEmpty())
        assertTrue(runBlocking { capture.senders().first() }.none { it.state == SenderState.WAITING })
    }

    @Test fun aNewBankIsOfferedByNameOnly() = runBlocking {
        assertEquals(Received.NOT_APPROVED, sms("Rs 450 debited from A/c XX1234 at SHOP", sender = "VM-ICICIT-S"))
        assertEquals("An offer is no reason to ask", Received.NOT_APPROVED, sms("Win up to Rs 500 today", sender = "VM-SHOPPY-P"))
        val waiting = capture.senders().first().filter { it.state == SenderState.WAITING }
        assertEquals(listOf("ICICIT"), waiting.map { it.name })
        assertTrue(alerts().isEmpty())
        capture.decide(waiting.single(), approve = true)
        assertEquals(Received.SAVED, sms("Rs 450 debited from A/c XX1234 at SHOP", sender = "AD-ICICIT-T"))
        capture.decide(waiting.single(), approve = false)
        assertEquals(Received.NOT_APPROVED, sms("Rs 460 debited from A/c XX1234 at SHOP", sender = "AD-ICICIT-T"))
        assertTrue("It is not asked about again", capture.senders().first().none { it.state == SenderState.WAITING })
    }

    @Test fun anAppThatIsSwitchedOffIsNotRead() {
        runBlocking { capture.setApp(MESSAGES, false) }
        assertEquals(Received.NOT_APPROVED, sms(hdfc()))
        assertTrue(alerts().isEmpty())
    }

    @Test fun aOneTimeCodeIsCountedButItsTextIsNot() {
        assertEquals(Received.IGNORED, sms("482913 is your OTP for txn of Rs.500 at AMAZON"))
        sms("482913 is your OTP for txn of Rs.500 at AMAZON")
        val alert = alerts().single()
        assertNull(alert.body)
        assertNull("The code could be guessed from this", alert.textHash)
        assertTrue(payments().isEmpty())
    }

    @Test fun hiddenAlertsAreCounted() = runBlocking {
        assertEquals(Received.HIDDEN, sms("Sensitive notification content hidden", sender = "", hidden = true))
        assertEquals(1, capture.hiddenSince(now - 1).first())
        assertNull(alerts().single().body)
    }

    @Test fun theSameAlertAgainCountsOnce() {
        sms(hdfc())
        assertEquals(Received.SEEN_BEFORE, sms(hdfc()))
        assertEquals("Shown again with a new time", Received.SEEN_BEFORE, sms(hdfc(), time = now + 60_000, ownTime = false))
        assertEquals(1, payments().size)
        assertEquals(1, alerts().size)
    }

    @Test fun alertsArrivingTogetherAreHandledOneAtATime() {
        runBlocking { List(8) { i -> async(kotlinx.coroutines.Dispatchers.Default) { capture.receive(Incoming(if (i % 2 == 0) Channel.SMS else Channel.EMAIL, if (i % 2 == 0) MESSAGES else GMAIL, if (i % 2 == 0) "AD-HDFCBK-T" else "Kotak Mahindra Bank", hdfc(), "k$i", now + i, now + i)) } }.awaitAll() }
        assertEquals(1, payments().size)
    }

    @Test fun smsAppAndEmailMakeOnePaymentInAnyOrder() {
        val email = { runBlocking { capture.receive(Incoming(Channel.EMAIL, GMAIL, "Kotak Mahindra Bank", "Rs.40.00 has been debited from A/c XX1234 to TEA SHOP. UPI Ref 634912345678", "e", null, at(15, 0))) } }
        val jobs = listOf<() -> Any>({ sms(hdfc()) }, { googlePay("₹40.00 paid to Tea Shop", now + 60_000) }, { email() })
        for (order in listOf(listOf(0, 1, 2), listOf(2, 0, 1), listOf(1, 0, 2))) {
            close(); open()
            order.forEach { jobs[it]() }
            assertEquals("$order", 1, payments().size)
            assertEquals("$order", 3, alerts().count { it.paymentId == payments().single().id })
            assertEquals("$order", PaidWith.GOOGLE_PAY, payments().single().paidWith)
            assertEquals("$order", PaymentStatus.CONFIRMED, payments().single().status)
        }
    }

    @Test fun twoRealPaymentsBothStay() {
        val text = "Rs.20.00 spent via Kotak Credit Card XX1234 at NTB on 15-Dec-26."
        sms(text, sender = "VM-KOTAKB-S")
        now += 4 * 60_000
        sms(text, sender = "VM-KOTAKB-S")
        assertEquals(2, payments().size)
        assertEquals(4_000L, spent())
        assertEquals(1, reviews().size)
        assertEquals("kotak-card", payments().first().accountId)
    }

    @Test fun aCardAlertSentTwiceCountsOnce() = runBlocking {
        val text = "Spent Rs.572.25 On HDFC Bank Card 1234 At TEST CAFE On 2026-12-15:11:26:20.Not You? To Block Call 18001234567"
        val past = listOf(inbox(1, text, at(11, 27)), inbox(2, "$text.", at(11, 30)))
        assertEquals(1, capture.look(past).new)
        assertEquals(1, capture.bringIn(past))
        assertEquals(57_225L, spent())
        assertTrue(reviews().isEmpty())
    }

    @Test fun aPaymentYouTypedInIsHeldUntilYouChoose() = runBlocking {
        val typed = repository.save(Draft(amountMinor = 4_000, accountId = "hdfc-bank", categoryId = "food", shop = "Tea", occurredAt = Instant.ofEpochMilli(at(9, 0))))
        assertEquals(Received.HELD, sms(hdfc()))
        assertEquals(4_000L, spent())
        val review = reviews().single() as Review.OfPayment
        assertEquals(typed, review.other!!.id)
        capture.samePayment(review.line.id)
        assertEquals(listOf(typed), payments().map { it.id })
        assertEquals("food", payments().single().categoryId)
        assertEquals("Tea", payments().single().merchantName)
        assertEquals(typed, alerts().single().paymentId)
        assertEquals("634912345678", stored().payments.single().referenceNumber)
    }

    @Test fun orTheyAreTwoPayments() = runBlocking {
        repository.save(Draft(amountMinor = 4_000, accountId = "hdfc-bank", occurredAt = Instant.ofEpochMilli(at(9, 0))))
        sms(hdfc())
        capture.confirm(reviews().single().id)
        assertEquals(8_000L, spent())
        assertTrue(reviews().isEmpty())
    }

    @Test fun yourEditsAlwaysWin() = runBlocking {
        sms(hdfc())
        val id = payments().single().id
        repository.save(repository.draft(id)!!.copy(categoryId = "bills", shop = "My name for it", accountId = null, amountMinor = 4_100), id)
        capture.receive(Incoming(Channel.EMAIL, GMAIL, "Kotak Mahindra Bank", "Rs.40.00 debited from A/c XX1234 to TEA SHOP. UPI Ref 634912345678", "e", null, now + 60_000))
        val p = payments().single()
        assertEquals("bills", p.categoryId)
        assertEquals("My name for it", p.merchantName)
        assertEquals(4_100L, p.amountMinor)
        assertNull(p.accountId)
    }

    @Test fun aDeletedPaymentStaysDeleted() = runBlocking {
        sms(hdfc())
        repository.delete(payments().single().id)
        capture.receive(Incoming(Channel.EMAIL, GMAIL, "Kotak Mahindra Bank", "Rs.40.00 debited from A/c XX1234 to TEA SHOP. UPI Ref 634912345678", "e", null, now + 60_000))
        assertTrue(payments().isEmpty())
    }

    @Test fun notAPaymentCanBeUndone() = runBlocking {
        sms(hdfc())
        val id = payments().single().id
        capture.notAPayment(id)
        assertTrue(payments().isEmpty())
        assertEquals(Received.SEEN_BEFORE, sms(hdfc()))
        capture.undoNotAPayment(id)
        assertEquals(1, payments().size)
        assertEquals(AlertOutcome.SAVED, alerts().single().outcome)
    }

    @Test fun aLearntCategoryIsUsedNextTime() = runBlocking {
        sms(hdfc())
        val line = payments().single()
        repository.learn(line.merchantId!!, "food")
        sms(hdfc(amount = "55.00", ref = "634912349999"), time = now + 60_000)
        assertEquals("food", payments().first { it.amountMinor == 5_500L }.categoryId)
        assertEquals("Only from now on", UNCATEGORISED, payments().first { it.amountMinor == 4_000L }.categoryId)
        sms(hdfc(amount = "300.00", shop = "SWIGGY", ref = "634912348888"), time = now + 120_000)
        assertEquals("food", payments().first { it.amountMinor == 30_000L }.categoryId)
    }

    @Test fun aShopCodeCanBeGivenItsName() = runBlocking {
        sms("Rs.335.00 spent via Kotak Credit Card XX1234 at NTB on 15-Dec-26.", sender = "VM-KOTAKB-S")
        capture.nameShop(payments().single().id, "New Town Bakery")
        sms("Rs.90.00 spent via Kotak Credit Card XX1234 at NTB on 15-Dec-26.", time = now + 3_600_000, sender = "VM-KOTAKB-S")
        assertEquals(setOf("New Town Bakery"), payments().map { it.merchantName }.toSet())
    }

    @Test fun moneyBetweenYourAccountsIsSuggestedAsAMove() = runBlocking {
        sms(hdfc(amount = "500.00", shop = "TEST PERSON"))
        sms("Received Rs.500.00 in your Kotak Bank AC X9999 from test@upi on 15-12-26.UPI Ref 634912345678.", time = now + 30_000, sender = "VM-KOTAKB-S")
        val review = reviews().single() as Review.OfPayment
        assertEquals(ReviewReason.MOVE, review.reason)
        capture.isMove(review.line.id)
        val move = payments().single()
        assertEquals(PaymentType.TRANSFER, move.type)
        assertEquals("hdfc-bank", move.accountId)
        assertEquals("kotak-bank", move.counterAccountId)
        assertEquals(0L, spent())
        assertEquals(2, alerts().count { it.paymentId == move.id })
    }

    @Test fun cashFromAMachineIsAMoveToCash() {
        sms("Rs.2000 withdrawn from HDFC Bank A/c XX1234 at ATM MAIN ROAD on 15-12-26")
        val p = payments().single()
        assertEquals(PaymentType.TRANSFER, p.type)
        assertEquals(CASH, p.counterAccountId)
        assertEquals(0L, spent())
    }

    @Test fun aRefundFindsItsPayment() = runBlocking {
        sms(hdfc(amount = "199.00", shop = "TEST SHOP"), time = at(10, 0))
        val bought = payments().single().id
        sms("Refund of Rs 199 received in your HDFC Bank A/c XX1234 from TEST SHOP on 15-12-26", time = at(11, 30))
        val refund = payments().first { it.type == PaymentType.REFUND }
        assertEquals(0L, spent())
        assertEquals(listOf(bought), repository.refundChoices(refund.id).map { it.id })
        repository.linkRefund(refund.id, bought)
        assertEquals(bought, repository.linked(refund.id).first().original?.id)
        assertEquals(listOf(refund.id), repository.linked(bought).first().refunds.map { it.id })
    }

    @Test fun foreignMoneyWaitsForItsRupeeAmount() = runBlocking {
        assertEquals(Received.HELD, sms("USD 12.50 spent on Kotak Credit Card x1234 on 15-DEC-2026 at TEST STORE. Avl limit INR 73733.02", sender = "VM-KOTAKB-S"))
        assertEquals(0L, spent())
        val line = payments().single()
        assertEquals("USD", line.currencyCode)
        repository.save(repository.draft(line.id)!!.copy(categoryId = "shopping"), line.id)
        assertEquals("Choosing a category does not release it", PaymentStatus.HELD, payments().single().status)
        repository.save(repository.draft(line.id)!!.copy(amountMinor = 105_000), line.id)
        val p = stored().payments.single()
        assertEquals(105_000L, p.amountMinor)
        assertEquals("INR", p.currencyCode)
        assertEquals(1_250L, p.originalAmountMinor)
        assertEquals("USD", p.originalCurrencyCode)
        assertEquals(105_000L, spent())
    }

    @Test fun anAlertWithoutAnAmountWaitsForYou() = runBlocking {
        assertEquals(Received.NEEDS_INPUT, sms("A/c XX1234 debited at TEA SHOP. Avl Bal Rs 90,000.00"))
        assertTrue(payments().isEmpty())
        val review = reviews().single() as Review.OfAlert
        capture.enterAmount(review.id, 7_000)
        assertEquals(7_000L, payments().single().amountMinor)
        assertEquals("Tea Shop", payments().single().merchantName)
        assertTrue(reviews().isEmpty())
    }

    @Test fun whatWasNotUnderstoodIsReadAgainByBetterRules() = runBlocking {
        val old = CapturedAlert("a", "f", Channel.SMS, MESSAGES, "HDFCBK", postedAt = now, receivedAt = now, body = hdfc(), outcome = AlertOutcome.NEEDS_INPUT, readerVersion = 0)
        capture.put(old)
        capture.put(old.copy(id = "b", fingerprint = "g", body = hdfc(amount = "41.00", ref = "634912340000"), outcome = AlertOutcome.NEW))
        capture.resume()
        assertEquals(setOf(4_000L, 4_100L), payments().map { it.amountMinor }.toSet())
        capture.resume()
        assertEquals(2, payments().size)
    }

    @Test fun oldAlertTextIsClearedAndThePaymentStays() = runBlocking {
        sms(hdfc())
        now += 89L * 86_400_000
        capture.clearText(90)
        assertNotNull(alerts().single().body)
        now += 2L * 86_400_000
        capture.clearText(90)
        assertNull(alerts().single().body)
        assertEquals(1, payments().size)
        assertEquals("Still recognised", Received.SEEN_BEFORE, sms(hdfc(), time = at(12, 0)))
    }

    @Test fun pastMessagesAreCountedThenSavedOnce() = runBlocking {
        sms(hdfc(), time = at(12, 0))
        val past = listOf(
            inbox(1, hdfc(amount = "10.00", ref = "634900000001", day = "01/11/26"), LocalDateTime.of(2026, 11, 1, 10, 0).atZone(zone).toInstant().toEpochMilli()),
            inbox(2, "482913 is your OTP for login", at(9, 0)),
            inbox(3, "Win up to Rs 500", at(9, 0)),
            inbox(4, hdfc(), at(12, 0) + 3_000),
            inbox(5, hdfc(amount = "99.00", ref = "634900000005"), at(13, 0), sender = "Mum"),
        )
        val found = capture.look(past)
        assertEquals(1, found.new)
        assertEquals(1, found.already)
        assertEquals("Looking saves nothing", 1, payments().size)
        assertEquals(1, capture.bringIn(past))
        assertEquals(0, capture.bringIn(past))
        assertEquals(2, payments().size)
        assertEquals("2026-11-01", payments().last().localDate.toString())
        assertEquals("Codes and offers from the past are not kept", 2, alerts().size)
        assertEquals(0, capture.look(past).new)
    }

    @Test fun equalPastMessagesWithoutAReferenceAreNotMixedUp() = runBlocking {
        val text = "Rs.20.00 spent via Kotak Credit Card XX1234 at NTB on 15-Dec-26."
        sms(text, time = at(12, 0), sender = "VM-KOTAKB-S")
        val past = listOf(inbox(7, text, at(12, 0), "VM-KOTAKB-S"), inbox(8, text, at(12, 5), "VM-KOTAKB-S"))
        assertEquals(1, capture.look(past).new)
        capture.bringIn(past)
        capture.bringIn(past)
        assertEquals(2, payments().size)
        assertEquals("The notification for an imported message", Received.SEEN_BEFORE, sms(text, time = at(12, 5), sender = "VM-KOTAKB-S", key = "late"))
        assertEquals("And again after reconnecting", Received.SEEN_BEFORE, sms(text, time = at(12, 5), sender = "VM-KOTAKB-S", key = "late"))
        assertEquals(2, payments().size)
    }

    @Test fun aBackupRemembersAlertsWithoutTheirText() = runBlocking {
        sms(hdfc())
        val snapshot = stored()
        assertTrue(snapshot.alerts.all { it.body == null })
        repository.replaceAll(snapshot)
        assertEquals(0, capture.bringIn(listOf(inbox(44, hdfc(), now + 2_000))))
        assertEquals(1, payments().size)
        assertEquals("An older backup keeps the approved senders", true, runBlocking { repository.replaceAll(snapshot.copy(alerts = emptyList(), apps = emptyList(), senders = emptyList())); capture.senders().first().isNotEmpty() })
    }
}

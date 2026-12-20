package me.amitportfolio.readmoney.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** The table "Detecting duplicates" in section 6 of the exploration document, row by row. */
class MatchingTest {
    private val day = LocalDate.of(2026, 12, 15)
    private val noon = 1_797_000_000_000L
    private fun minutes(n: Int) = noon + n * 60_000L

    private fun sms(id: String = "", ref: String? = "634912345678", at: Long = noon, flow: Flow = Flow.OUT, account: String? = "hdfc", amount: Long = 22_000, from: Set<Channel> = setOf(Channel.SMS), typed: Boolean = false, deleted: Boolean = false, exact: Boolean = true, on: LocalDate = day) =
        Seen(id, flow, amount, "INR", at, exact, on, ref, account, from, typed, deleted)

    private fun match(new: Seen, vararg known: Seen) = match(new, known.toList())

    @Test fun nothingSimilarIsNew() {
        assertEquals(Match.New, match(sms()))
        assertEquals(Match.New, match(sms(), sms("a", ref = "1", amount = 100)))
    }

    @Test fun theSameReferenceIsTheSamePayment() {
        assertEquals(Match.Same("a"), match(sms(at = minutes(300), from = setOf(Channel.EMAIL)), sms("a")))
        assertEquals("A deleted payment does not come back", Match.Same("a"), match(sms(from = setOf(Channel.EMAIL)), sms("a", deleted = true)))
    }

    @Test fun theSameReferenceBetweenYourAccountsIsAMove() {
        assertEquals(Match.Move("a"), match(sms(flow = Flow.IN, account = "kotak"), sms("a")))
        assertEquals("One account is not known, so it can't be said", Match.New, match(sms(flow = Flow.IN, account = null), sms("a")))
        assertEquals("Money back to the same account is not a move", Match.New, match(sms(flow = Flow.IN), sms("a")))
    }

    @Test fun moneyOutAndInWithoutReferencesMayBeAMove() {
        assertEquals(Match.Move("a"), match(sms(ref = null, flow = Flow.IN, account = "kotak", at = minutes(2)), sms("a")))
        assertEquals(Match.New, match(sms(ref = null, flow = Flow.IN, account = "kotak", at = minutes(60)), sms("a")))
        assertEquals("Two references that differ", Match.New, match(sms(ref = "999999999999", flow = Flow.IN, account = "kotak"), sms("a")))
    }

    @Test fun differentReferencesAreDifferentPayments() {
        assertEquals(Match.New, match(sms(ref = "999999999999", at = minutes(1), from = setOf(Channel.UPI)), sms("a")))
    }

    @Test fun anotherKindOfAlertWithoutAReferenceIsTheSamePayment() {
        assertEquals(Match.Same("a"), match(sms(ref = null, at = minutes(2), from = setOf(Channel.UPI), account = null), sms("a")))
        assertEquals(Match.New, match(sms(ref = null, at = minutes(11), from = setOf(Channel.UPI), account = null), sms("a")))
        assertEquals("From another account", Match.New, match(sms(ref = null, from = setOf(Channel.UPI), account = "kotak"), sms("a")))
    }

    @Test fun anAlertWithOnlyADateIsComparedByDay() {
        assertEquals(Match.Same("a"), match(sms(ref = null, at = minutes(300), exact = false, from = setOf(Channel.EMAIL)), sms("a")))
        assertEquals(Match.New, match(sms(ref = null, at = minutes(1500), exact = false, on = day.plusDays(1), from = setOf(Channel.EMAIL)), sms("a")))
    }

    @Test fun severalPossibleMatchesWaitForYou() {
        assertEquals(Match.Ask("a"), match(sms(ref = null, from = setOf(Channel.UPI), account = null), sms("a"), sms("b", ref = "999999999999", at = minutes(3))))
    }

    @Test fun twoEqualAlertsOfOneKindAreTwoPayments() {
        assertEquals(Match.Twice("a"), match(sms(ref = null, at = minutes(5)), sms("a", ref = null)))
        assertEquals(Match.New, match(sms(ref = null, at = minutes(5)), sms("a", ref = null, deleted = true)))
    }

    @Test fun theSameSecondInTheTextIsTheSamePayment() {
        val first = sms("a", ref = null).copy(timed = true)
        assertEquals("A bank may send one alert twice", Match.Same("a"), match(sms(ref = null).copy(timed = true), first))
        assertEquals(Match.Twice("a"), match(sms(ref = null, at = noon + 1_000).copy(timed = true), first))
        assertEquals("The time the alert came says less", Match.Twice("a"), match(sms(ref = null), first))
    }

    @Test fun aPaymentYouTypedInIsAskedAbout() {
        assertEquals(Match.Ask("a"), match(sms(at = minutes(200)), sms("a", ref = null, typed = true, from = emptySet())))
        assertEquals(Match.New, match(sms(at = minutes(200)), sms("a", ref = null, typed = true, from = emptySet(), deleted = true)))
        assertEquals("Another day", Match.New, match(sms(), sms("a", ref = null, typed = true, from = emptySet(), on = day.minusDays(1))))
    }

    @Test fun anotherCurrencyNeverMatches() {
        assertEquals(Match.New, match(sms(), sms("a").copy(currency = "USD")))
    }

    @Test fun shopNamesAreMadeReadable() {
        assertEquals("Highway Fuels", shopName("HIGHWAY FUELS"))
        assertEquals("NTB", shopName("NTB"))
        assertEquals("Nandini Tiffins", shopName("Nandini Tiffins"))
        assertEquals("priya.s@sample", shopName("priya.s@sample"))
        assertEquals("A B Stores", shopName("A B STORES"))
    }

    @Test fun aFewWellKnownShopsHaveACategory() {
        assertEquals("food", usualCategory("SWIGGY LTD"))
        assertEquals("travel", usualCategory("Uber India"))
        assertEquals(null, usualCategory("Priya S."))
        assertEquals("Only whole words count", null, usualCategory("Exuberant"))
    }
}

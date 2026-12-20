package me.amitportfolio.readmoney.core

import java.io.File
import java.time.LocalDate
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.amitportfolio.readmoney.core.Ledger.money
import me.amitportfolio.readmoney.core.Ledger.text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportTest {
    private val calendar = CalendarRules()
    private val ranges = mapOf(
        "Day" to calendar.range(PeriodKind.DAY, Ledger.today, Ledger.today),
        "Week" to calendar.range(PeriodKind.WEEK, Ledger.today, Ledger.today),
        "Month" to calendar.range(PeriodKind.MONTH, Ledger.today, Ledger.today),
        "Custom" to calendar.custom(Period(LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-10")), Ledger.today),
    )

    private fun report(range: ReportRange) = report(Ledger.lines, range)

    @Test fun theSampleAppUsesTheSameLedgerAsTheDesign() =
        assertEquals(File("../docs/design/sample-ledger.json").readText(), File("src/debug/assets/sample-ledger.json").readText())

    @Test fun everyTotalMatchesTheLedger() = ranges.forEach { (name, range) ->
        val want = Ledger.figures(name)
        val got = report(range)
        assertEquals(name, want.text("from"), range.shown.from.toString())
        assertEquals(name, want.text("to"), range.shown.to.toString())
        assertEquals(name, want.text("compareFrom"), range.compare.from.toString())
        assertEquals(name, want.text("compareTo"), range.compare.to.toString())
        assertEquals(name, want.money("spent"), got.spent)
        assertEquals(name, want.money("received"), got.received)
        assertEquals(name, want.money("net"), got.net)
        assertEquals(name, want.money("previousSpent"), got.previousSpent)
        assertEquals(name, want.money("previousReceived"), got.previousReceived)
        assertEquals(name, want.money("change"), got.change)
        assertEquals(name, want["payments"]!!.jsonPrimitive.int, got.payments)
        val review = want["needsReview"]!!.jsonObject
        assertEquals(name, review["count"]!!.jsonPrimitive.int, got.unreviewed)
        assertEquals(name, review.money("amount"), got.unreviewedSpent)
    }

    @Test fun everyGroupMatchesTheLedger() = ranges.forEach { (name, range) ->
        val got = report(range)
        for ((key, groups) in listOf("categories" to got.categories, "accounts" to got.accounts, "apps" to got.apps)) {
            val want = Ledger.figures(name)[key]!!.jsonArray.map { it.jsonObject }
                .filter { it["payments"]!!.jsonPrimitive.int > 0 || it.money("spent") != 0L || it.money("received") != 0L || (it["previous"] != null && it.money("previous") != 0L) }
            val byName = groups.associateBy { it.name }
            for (w in want) {
                val label = "$name $key ${w.text("name")}"
                val g = checkNotNull(byName[w.text("name")]) { "$label is missing" }
                assertEquals(label, w["payments"]!!.jsonPrimitive.int, g.payments)
                assertEquals(label, w.money("spent"), g.spent)
                assertEquals(label, w.money("refunds"), g.refunds)
                assertEquals(label, w.money("usual"), g.usual)
                assertEquals(label, w["share"]!!.jsonPrimitive.int, g.share)
                if (key != "categories") assertEquals(label, w.money("received"), g.received)
                if (key == "categories") assertEquals(label, w.money("previous"), g.previous)
            }
            assertEquals("$name $key adds up", got.spent, groups.sumOf { it.spent })
            assertEquals("$name $key shares", 100, groups.sumOf { it.share })
        }
    }

    @Test fun everyDayMatchesTheLedger() = ranges.forEach { (name, range) ->
        val got = report(range)
        for ((key, days) in listOf("days" to got.days, "previousDays" to got.previousDays)) {
            val want = Ledger.figures(name)[key]!!.jsonArray.map { it.jsonObject }
            assertEquals(want.map { it.text("date") }, days.map { it.date.toString() })
            assertEquals(want.map { it.money("spent") }, days.map { it.spent })
            assertEquals(want.map { it.money("received") }, days.map { it.received })
        }
    }

    @Test fun theLargestPaymentsAndTheAppMatrixMatch() = ranges.forEach { (name, range) ->
        val got = report(range)
        val want = Ledger.figures(name)["largest"]!!.jsonArray.map { it.jsonObject }
        assertEquals(want.map { it.text("merchant") to it.money("amount") }, got.largest.map { it.merchantName to it.amountMinor })
        for (row in Ledger.figures(name)["appByAccount"]!!.jsonArray.map { it.jsonObject }) {
            val app = PaidWith.entries.first { it.label == row.text("app") }
            for (account in row.keys - "app") {
                assertEquals("$name $app $account", row[account]!!.jsonPrimitive.int, got.appUse[app to account] ?: 0)
            }
        }
    }

    @Test fun movesBetweenOwnAccountsAreReportedButNotCounted() {
        val month = report(ranges.getValue("Month"))
        assertEquals(3, month.moves)
        assertEquals(1_840_000L, month.moved)
    }

    @Test fun theWorkedExampleInTheExplorationDocument() {
        fun line(id: String, rupees: Long, type: PaymentType) = Ledger.lines.first().copy(id = id, amountMinor = rupees * 100, type = type, localDate = Ledger.today)
        val lines = listOf(
            line("salary", 50_000, PaymentType.INCOME), line("groceries", 1_200, PaymentType.EXPENSE), line("lunch", 300, PaymentType.EXPENSE),
            line("refund", 200, PaymentType.REFUND), line("savings", 5_000, PaymentType.TRANSFER), line("atm", 2_000, PaymentType.TRANSFER), line("card", 8_000, PaymentType.TRANSFER),
        )
        val got = report(lines, calendar.range(PeriodKind.DAY, Ledger.today, Ledger.today))
        assertEquals(130_000L, got.spent)
        assertEquals(5_000_000L, got.received)
        assertEquals(4_870_000L, got.net)
    }

    @Test fun anEmptyPeriodIsAllZeroes() {
        val got = report(emptyList(), ranges.getValue("Month"))
        assertEquals(0L, got.spent)
        assertTrue(got.categories.isEmpty())
        assertEquals(15, got.days.size)
    }

    @Test fun aRefundInAQuietMonthMakesSpendingNegativeWithoutBreakingShares() {
        val refund = Ledger.lines.first { it.type == PaymentType.REFUND }.copy(localDate = Ledger.today)
        val got = report(listOf(refund), calendar.range(PeriodKind.DAY, Ledger.today, Ledger.today))
        assertEquals(-refund.amountMinor, got.spent)
        assertEquals(listOf(0), got.categories.map { it.share })
    }
}

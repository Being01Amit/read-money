package me.amitportfolio.readmoney.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RunningTotalTest {
    private val calendar = CalendarRules()
    private val month = calendar.range(PeriodKind.MONTH, Ledger.today, Ledger.today)
    private val total = runningTotal(Ledger.lines, month)!!

    @Test fun bothMonthsEndAtTheLedgersTotals() {
        assertEquals(15, total.now.size)
        assertEquals(30, total.before.size)
        assertEquals(3_038_000L, total.now.last())
        assertEquals(2_969_200L, total.before[14])
        assertEquals(3_988_700L, total.before.last())
        assertEquals(report(Ledger.lines, month).spent, total.now.last())
    }

    @Test fun theSentenceNamesBothDays() =
        assertEquals("₹30,380 by 15 December, ₹688 more than by 15 November", runningText(total, 14, Ledger.today))

    @Test fun aLongerMonthIsComparedWithTheEndOfTheShorterOne() {
        val lines = listOf("2026-11-30" to 100L, "2026-12-31" to 300L).map { (day, amount) -> Ledger.lines.first().copy(type = PaymentType.EXPENSE, status = PaymentStatus.CONFIRMED, amountMinor = amount * 100, localDate = LocalDate.parse(day)) }
        val end = LocalDate.parse("2026-12-31")
        val whole = runningTotal(lines, calendar.range(PeriodKind.MONTH, end, end))!!
        assertEquals("₹300 by 31 December, ₹200 more than by 30 November", runningText(whole, 30, end))
    }

    @Test fun thereIsNoneWithoutAMonthToCompareWith() {
        assertNull(runningTotal(Ledger.lines, calendar.range(PeriodKind.MONTH, LocalDate.parse("2026-11-10"), Ledger.today)))
        assertNull(runningTotal(Ledger.lines, calendar.range(PeriodKind.WEEK, Ledger.today, Ledger.today)))
    }
}

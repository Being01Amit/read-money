package me.amitportfolio.readmoney.core

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodsTest {
    private fun d(text: String) = LocalDate.parse(text)
    private fun p(from: String, to: String) = Period(d(from), d(to))
    private val rules = CalendarRules()

    @Test fun aFinishedMonthIsComparedWithTheWholeMonthBefore() {
        val r = rules.range(PeriodKind.MONTH, d("2026-11-10"), d("2026-12-15"))
        assertEquals(p("2026-11-01", "2026-11-30"), r.shown)
        assertEquals(p("2026-10-01", "2026-10-31"), r.compare)
        assertFalse(r.unfinished)
    }

    @Test fun anUnfinishedMonthStopsAtTheLastDayOfAShorterMonth() {
        val r = rules.range(PeriodKind.MONTH, d("2027-03-30"), d("2027-03-30"))
        assertEquals(p("2027-03-01", "2027-03-30"), r.shown)
        assertEquals(p("2027-02-01", "2027-02-28"), r.compare)
        assertTrue(r.unfinished)
    }

    @Test fun leapYears() {
        assertEquals(d("2028-02-29"), rules.range(PeriodKind.MONTH, d("2028-02-10"), d("2028-06-01")).shown.to)
        assertEquals(p("2028-02-01", "2028-02-29"), rules.range(PeriodKind.MONTH, d("2028-03-29"), d("2028-03-29")).compare)
    }

    @Test fun theYearEndIsNotSpecial() {
        val r = rules.range(PeriodKind.WEEK, d("2027-01-01"), d("2027-01-01"))
        assertEquals(p("2026-12-28", "2027-01-01"), r.shown)
        assertEquals(p("2026-12-21", "2026-12-25"), r.compare)
    }

    @Test fun weeksCanStartOnSunday() {
        val r = CalendarRules(weekStart = DayOfWeek.SUNDAY).range(PeriodKind.WEEK, d("2026-12-15"), d("2026-12-31"))
        assertEquals(p("2026-12-13", "2026-12-19"), r.shown)
    }

    @Test fun monthsCanStartOnSalaryDay() {
        val salary = CalendarRules(monthStart = 25)
        assertEquals(p("2026-11-25", "2026-12-15"), salary.range(PeriodKind.MONTH, d("2026-12-15"), d("2026-12-15")).shown)
        assertEquals(p("2026-12-25", "2027-01-24"), salary.range(PeriodKind.MONTH, d("2026-12-25"), d("2027-06-01")).shown)
        assertEquals(p("2026-10-25", "2026-11-14"), salary.range(PeriodKind.MONTH, d("2026-12-15"), d("2026-12-15")).compare)
    }

    @Test fun steppingMovesByWholePeriods() {
        val today = d("2026-12-15")
        val month = rules.range(PeriodKind.MONTH, today, today)
        assertEquals(p("2026-11-01", "2026-11-30"), rules.earlier(month, today).shown)
        assertEquals(month, rules.later(rules.earlier(month, today), today))
        val day = rules.range(PeriodKind.DAY, today, today)
        assertEquals(d("2026-12-14"), rules.earlier(day, today).shown.from)
    }
}

package me.amitportfolio.readmoney.core

import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WordsTest {
    private val today = LocalDate.parse("2026-12-15")
    private fun d(text: String) = LocalDate.parse(text)

    @Test fun amountsUseIndianGrouping() {
        assertEquals("₹0", rupees(0))
        assertEquals("₹45", rupees(4_500))
        assertEquals("₹1,650", rupees(165_000))
        assertEquals("₹1,24,500", rupees(12_450_000))
        assertEquals("₹1,00,00,000", rupees(1_000_000_000))
        assertEquals("₹1,250.50", rupees(125_050))
        assertEquals("₹0.05", rupees(5))
        assertEquals("−₹920", rupees(-92_000))
        assertEquals("+₹62,770", signedRupees(6_277_000))
        assertEquals("−₹920", signedRupees(-92_000))
        assertEquals("₹0", signedRupees(0))
    }

    @Test fun typedAmountsBecomeWholePaise() {
        assertEquals(6_000L, TypedAmount("60").paise)
        assertEquals(6_050L, TypedAmount("60.5").paise)
        assertEquals(5L, TypedAmount(".05").paise)
        assertEquals(0L, TypedAmount("").paise)
        assertEquals("₹1,250.5", TypedAmount("1250.5").shown)
        assertEquals("₹60.", TypedAmount("60.").shown)
        assertEquals("₹0.05", TypedAmount(".05").shown)
        assertEquals("₹0", TypedAmount("").shown)
    }

    @Test fun theKeypadIgnoresWhatMakesNoSense() {
        var a = TypedAmount("")
        for (key in "001.2345.6") a = a.press(key)
        assertEquals("1.23", a.text)
        assertEquals("1.2", a.erase().text)
        assertEquals("", TypedAmount("1").erase().text)
        assertEquals("999999999", "99999999999".fold(TypedAmount("")) { x, k -> x.press(k) }.text)
    }

    @Test fun amountsFromSearchText() {
        assertEquals("1650", searchedRupees("₹1,650"))
        assertEquals("1650.5", searchedRupees("1650.5"))
        assertNull(searchedRupees("Highway"))
        assertNull(searchedRupees("shop 7"))
    }

    @Test fun days() {
        assertEquals("Today, Tuesday 15 December", dayName(today, today))
        assertEquals("Yesterday, Monday 14 December", dayName(d("2026-12-14"), today))
        assertEquals("Sunday 13 December", dayName(d("2026-12-13"), today))
        assertEquals("Wednesday 31 December 2025", dayName(d("2025-12-31"), today))
    }

    @Test fun periods() {
        assertEquals("1–15 December", periodName(Period(d("2026-12-01"), d("2026-12-15")), today))
        assertEquals("1–15 December 2026", periodName(Period(d("2026-12-01"), d("2026-12-15")), today, withYear = true))
        assertEquals("November 2026", periodName(Period(d("2026-11-01"), d("2026-11-30")), today, withYear = true))
        assertEquals("November", periodName(Period(d("2026-11-01"), d("2026-11-30")), today))
        assertEquals("30 November–6 December", periodName(Period(d("2026-11-30"), d("2026-12-06")), today))
        assertEquals("28 December 2025–3 January 2026", periodName(Period(d("2025-12-28"), d("2026-01-03")), today))
        assertEquals("15 December", periodName(Period(today, today), today))
        assertEquals("December 2025", periodName(Period(d("2025-12-01"), d("2025-12-31")), today))
    }

    @Test fun comparisons() {
        val month = CalendarRules().range(PeriodKind.MONTH, today, today)
        assertEquals("₹688 more than 1–15 November", comparison(3_038_000, 2_969_200, true, month, today))
        assertEquals("₹100 less than 1–15 November", comparison(10_000, 20_000, true, month, today))
        assertEquals("The same as 1–15 November", comparison(10_000, 10_000, true, month, today))
        assertEquals("Nothing was recorded on 1–15 November to compare with", comparison(10_000, 0, false, month, today))
        val november = CalendarRules().range(PeriodKind.MONTH, d("2026-11-05"), today)
        assertEquals("Nothing was recorded in October to compare with", comparison(10_000, 0, false, november, today))
        val day = CalendarRules().range(PeriodKind.DAY, today, today)
        assertEquals("₹1,220 less than yesterday", comparison(92_000, 214_000, true, day, today))
        val week = CalendarRules().range(PeriodKind.WEEK, today, today)
        assertEquals("₹1,475 more than last Monday and Tuesday", comparison(306_000, 158_500, true, week, today))
    }

    @Test fun digitsDoNotFollowThePhoneLanguage() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("hi-IN-u-nu-deva"))
            assertEquals("09:05", timeName(LocalTime.of(9, 5)))
            assertEquals("₹1,250.05", rupees(125_005))
            assertEquals("Today, Tuesday 15 December", dayName(today, today))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test fun counts() {
        assertEquals("1 payment", payments(1))
        assertEquals("12 payments", payments(12))
        assertEquals("1,234 payments", payments(1_234))
    }
}

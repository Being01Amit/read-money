package me.amitportfolio.readmoney.core

import java.time.LocalDate

/** Spending added up day by day, beside the whole month before it. Amounts are whole paise. */
data class RunningTotal(
    val from: LocalDate,
    /** Up to today. */
    val now: List<Long>, val beforeFrom: LocalDate, val before: List<Long>
) {
    /** The day of the earlier month that day [i] is compared with. A shorter month ends on its last day. */
    fun dayBefore(i: Int): Int = minOf(i, before.lastIndex)
    val most: Long get() = maxOf(now.max(), before.max(), 0)
}

/** Only for a month with something to compare with. [lines] must hold both months. */
fun runningTotal(lines: List<PaymentLine>, range: ReportRange): RunningTotal? {
    if (range.kind != PeriodKind.MONTH) return null
    if (lines.none { it.localDate in range.compare && it.status != PaymentStatus.HELD && it.type != PaymentType.TRANSFER }) return null
    val before = Period(range.compare.from, range.full.from.minusDays(1))
    val added = { period: Period ->
        dayFigures(
            lines,
            period
        ).runningFold(0L) { sum, day -> sum + day.spent }.drop(1)
    }
    return RunningTotal(range.full.from, added(range.shown), before.from, added(before))
}

/** "₹30,380 by 15 December, ₹688 more than by 15 November" */
fun runningText(total: RunningTotal, i: Int, today: LocalDate): String {
    val day = { date: LocalDate -> periodName(Period(date, date), today) }
    val change = total.now[i] - total.before[total.dayBefore(i)]
    val then = day(total.beforeFrom.plusDays(total.dayBefore(i).toLong()))
    return "${rupees(total.now[i])} by ${day(total.from.plusDays(i.toLong()))}, " + when {
        change > 0 -> "${rupees(change)} more than by $then"
        change < 0 -> "${rupees(-change)} less than by $then"
        else -> "the same as by $then"
    }
}

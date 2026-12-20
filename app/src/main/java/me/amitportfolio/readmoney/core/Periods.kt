package me.amitportfolio.readmoney.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

enum class PeriodKind(val label: String) { DAY("Day"), WEEK("Week"), MONTH("Month"), CUSTOM("Custom") }

/** Both days are included. */
data class Period(val from: LocalDate, val to: LocalDate) {
    val days: Int get() = ChronoUnit.DAYS.between(from, to).toInt() + 1
    val isWholeMonth: Boolean
        get() = from.dayOfMonth == 1 && to == YearMonth.from(from).atEndOfMonth()

    operator fun contains(day: LocalDate) = day in from..to
    fun dates(): List<LocalDate> = List(days) { from.plusDays(it.toLong()) }
}

data class ReportRange(
    val kind: PeriodKind,
    /** The whole day, week or month. */
    val full: Period,
    /** The part that has happened so far. */
    val shown: Period,
    /** The same number of days in the period before. */
    val compare: Period,
) {
    val unfinished: Boolean get() = shown.to < full.to
}

/** Where weeks and months begin. Both can be changed in Settings. */
data class CalendarRules(val weekStart: DayOfWeek = DayOfWeek.MONDAY, val monthStart: Int = 1) {

    fun range(kind: PeriodKind, day: LocalDate, today: LocalDate): ReportRange {
        val full = full(kind, day)
        return range(kind, full, full(kind, full.from.minusDays(1)), today)
    }

    /** Chosen dates are compared with the same number of days just before them. */
    fun custom(period: Period, today: LocalDate): ReportRange =
        range(
            PeriodKind.CUSTOM,
            period,
            Period(period.from.minusDays(period.days.toLong()), period.from.minusDays(1)),
            today
        )

    fun earlier(range: ReportRange, today: LocalDate): ReportRange =
        if (range.kind == PeriodKind.CUSTOM) custom(range.compare, today) else range(
            range.kind,
            range.full.from.minusDays(1),
            today
        )

    fun later(range: ReportRange, today: LocalDate): ReportRange {
        val next = range.full.to.plusDays(1)
        return if (range.kind == PeriodKind.CUSTOM) custom(
            Period(
                next,
                range.full.to.plusDays(range.full.days.toLong())
            ), today
        ) else range(range.kind, next, today)
    }

    private fun full(kind: PeriodKind, day: LocalDate): Period = when (kind) {
        PeriodKind.WEEK -> day.with(TemporalAdjusters.previousOrSame(weekStart))
            .let { Period(it, it.plusDays(6)) }

        PeriodKind.MONTH -> {
            val month = YearMonth.from(day)
                .let { if (day.dayOfMonth < monthStart) it.minusMonths(1) else it }
            Period(month.atDay(monthStart), month.plusMonths(1).atDay(monthStart).minusDays(1))
        }

        PeriodKind.DAY, PeriodKind.CUSTOM -> Period(day, day)
    }

    private fun range(
        kind: PeriodKind,
        full: Period,
        before: Period,
        today: LocalDate
    ): ReportRange {
        if (today !in full || today == full.to) return ReportRange(kind, full, full, before)
        val shown = Period(full.from, today)
        // A shorter month before this one simply ends on its last day.
        val sameDays = before.from.plusDays(shown.days - 1L)
        return ReportRange(kind, full, shown, Period(before.from, minOf(sameDays, before.to)))
    }
}

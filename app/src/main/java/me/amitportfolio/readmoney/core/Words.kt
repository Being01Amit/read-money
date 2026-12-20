package me.amitportfolio.readmoney.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// Amounts, dates and counts as the screens say them. Months and days are in English, like the rest of the app.

private const val MINUS = "−"
private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)
private val weekdayDayMonth = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
private val weekday = DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH)
private val month = DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)
private val shortDayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

/** ₹1,24,500 or ₹1,250.50. Paise are shown only when there are some. */
fun rupees(paise: Long): String {
    val value = Math.abs(paise)
    val part = value % 100
    return (if (paise < 0) MINUS else "") + "₹" + grouped(value / 100) + if (part == 0L) "" else ".%02d".format(
        Locale.ROOT,
        part
    )
}

/** Rupees, or another currency with its code, such as "USD 12.50". */
fun money(minor: Long, currency: String): String {
    if (currency == "INR") return rupees(minor)
    return currency + " " + java.math.BigDecimal.valueOf(minor, decimals(currency)).toPlainString()
}

/** The same with a plus sign for money in. */
fun signedRupees(paise: Long): String = if (paise > 0) "+" + rupees(paise) else rupees(paise)

/** Indian grouping: the last three digits, then pairs. */
private fun grouped(whole: Long): String {
    val digits = whole.toString()
    if (digits.length <= 3) return digits
    val head = digits.dropLast(3)
    val pairs = head.reversed().chunked(2).joinToString(",").reversed()
    return pairs + "," + digits.takeLast(3)
}

/** An amount while it is being typed. */
@JvmInline
value class TypedAmount(val text: String) {
    val paise: Long
        get() {
            val (whole, part) = text.split('.', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            return (whole.toLongOrNull() ?: 0) * 100 + (part.padEnd(2, '0').toLongOrNull() ?: 0)
        }

    val shown: String
        get() {
            val (whole, part) = text.split('.', limit = 2).let { it[0] to it.getOrNull(1) }
            return "₹" + grouped(whole.toLongOrNull() ?: 0) + if (part == null) "" else ".$part"
        }

    fun press(key: Char): TypedAmount = when {
        key == '.' -> if ('.' in text) this else TypedAmount("$text.")
        !key.isDigit() -> this
        '.' in text -> if (text.substringAfter('.').length >= 2) this else TypedAmount(text + key)
        text == "0" -> TypedAmount(key.toString())
        text.length >= 9 -> this
        else -> TypedAmount(text + key)
    }.let {
        if (it.text.startsWith("0") && it.text.length > 1 && it.text[1] != '.') TypedAmount(
            it.text.drop(
                1
            )
        ) else it
    }

    fun erase() = TypedAmount(text.dropLast(1))

    companion object {
        fun of(paise: Long) = TypedAmount(
            (paise / 100).toString() + if (paise % 100 == 0L) "" else ".%02d".format(
                Locale.ROOT,
                paise % 100
            )
        )
    }
}

/** The number in a search such as "₹1,650", or null when it is not an amount. */
fun searchedRupees(text: String): String? =
    text.trim().removePrefix("₹").replace(",", "").trim()
        .takeIf { Regex("""\d{1,9}(\.\d{1,2})?""").matches(it) }

fun payments(count: Int): String =
    grouped(count.toLong()) + if (count == 1) " payment" else " payments"

fun dayName(day: LocalDate, today: LocalDate): String {
    val name = day.format(weekdayDayMonth) + if (day.year == today.year) "" else " ${day.year}"
    return when (day) {
        today -> "Today, $name"
        today.minusDays(1) -> "Yesterday, $name"
        else -> name
    }
}

/** "9 Dec", with the year only when it is another one. */
fun shortDay(day: LocalDate, today: LocalDate): String =
    day.format(shortDayMonth) + if (day.year == today.year) "" else " ${day.year}"

/** "09:05". The digits stay the same whatever language the phone uses. */
fun timeName(time: LocalTime): String = "%02d:%02d".format(Locale.ROOT, time.hour, time.minute)

fun weekdayName(day: LocalDate): String = day.format(weekday)

fun monthName(day: LocalDate): String = "${day.format(month)} ${day.year}"

fun periodName(period: Period, today: LocalDate, withYear: Boolean = false): String {
    val (from, to) = period
    val year = if (withYear || to.year != today.year) " ${to.year}" else ""
    return when {
        from == to -> from.format(dayMonth) + year
        period.isWholeMonth -> from.format(month) + year
        from.year != to.year -> "${from.format(dayMonth)} ${from.year}–${to.format(dayMonth)} ${to.year}"
        from.month == to.month -> "${from.dayOfMonth}–${to.format(dayMonth)}$year"
        else -> "${from.format(dayMonth)}–${to.format(dayMonth)}$year"
    }
}

/** "1–15 Dec", for labels beside bars. */
fun shortPeriod(period: Period, today: LocalDate): String = when {
    period.from == period.to -> shortDay(period.from, today)
    period.isWholeMonth -> period.from.format(
        DateTimeFormatter.ofPattern(
            "MMM",
            Locale.ENGLISH
        )
    ) + if (period.from.year == today.year) "" else " ${period.from.year}"

    period.from.month == period.to.month && period.from.year == period.to.year -> "${period.from.dayOfMonth}–${
        shortDay(
            period.to,
            today
        )
    }"

    else -> "${shortDay(period.from, today)}–${shortDay(period.to, today)}"
}

/** A short name for the days compared with, as in "than yesterday" or "than 1–15 November". */
fun comparedWith(range: ReportRange, today: LocalDate): String {
    val (from, to) = range.compare
    return when {
        range.kind == PeriodKind.DAY && from == today.minusDays(1) -> "yesterday"
        range.kind == PeriodKind.DAY -> from.format(weekdayDayMonth)
        range.kind == PeriodKind.WEEK && range.unfinished -> when (range.compare.days) {
            1 -> "last ${from.format(weekday)}"
            2 -> "last ${from.format(weekday)} and ${to.format(weekday)}"
            else -> "last ${from.format(weekday)} to ${to.format(weekday)}"
        }

        else -> periodName(range.compare, today)
    }
}

/** Differences are always in rupees with the days named, never a bare percentage. */
fun comparison(
    now: Long,
    before: Long,
    hasBefore: Boolean,
    range: ReportRange,
    today: LocalDate
): String {
    val other = comparedWith(range, today)
    if (!hasBefore) {
        val at = when {
            other == "yesterday" || other.startsWith("last ") -> other
            range.compare.isWholeMonth -> "in $other"
            else -> "on $other"
        }
        return "Nothing was recorded $at to compare with"
    }
    val change = now - before
    return when {
        change > 0 -> "${rupees(change)} more than $other"
        change < 0 -> "${rupees(-change)} less than $other"
        else -> "The same as $other"
    }
}
